package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

public class CommandBarProbe {
    static final Color TINT = new Color(.18765f, .45219f, .93754f, .74327f);
    static final Color INK = new Color(.23456f, .75321f, .89876f, .83831f);
    static final List<Rectangle> buttons = new ArrayList<Rectangle>();
    static BarBatch batch;
    static boolean updated;
    static final String[] STAGES = {"选中部队", "画前线", "计划就绪", "正在执行", "编辑进攻线", "调兵后"};
    static final String[] KEYS = {"画前线", "保存前线", "执行本线", "暂停本线", "保存并执行", "撤销调兵"};
    static final List<String> labels = new ArrayList<String>();
    static final int PAPER = 0x1b282e;
    static int meshes, glyphs, fail;
    static boolean faulted;
    static class PaintFault extends Error {}

    static <T> T blank(Class<T> type) throws Exception {
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object unsafe = f.get(null);
        return type.cast(unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type));
    }

    static Rectangle mesh() {
        assert updated && glyphs == 2 * meshes;
        if (fail == 1) {
            faulted = true;
            throw new IllegalStateException("mesh");
        }
        return buttons.get(meshes++);
    }

    static void glyph(String text, Rectangle area) {
        int key = glyphs++ / 2;
        if (key < buttons.size()) {
            Rectangle r = buttons.get(key);
            assert r.contains(area) && area.height >= 12 : text + area + r;
            if (updated) {
                if (r.height == Army378.bh) assert BarBatch.badge != null : "missing icon " + text;
                if (BarBatch.badge != null) assert !BarBatch.badge.intersects(area) : "icon over " + text;
            }
        } else {
            for (Rectangle r : buttons) assert !r.intersects(area) : "hint overlaps " + r;
        }
        if (glyphs % 2 == 1) labels.add(text);
        else assert text.equals(labels.get(key));
        if ((fail == 2 && glyphs == 2) || (fail == 3 && key == buttons.size())) {
            faulted = true;
            throw new PaintFault();
        }
    }

    static void reset(int fault) {
        labels.clear();
        glyphs = meshes = 0;
        faulted = false;
        fail = fault;
        batch.setColor(TINT);
        CFG.fontMain.setColor(INK);
        BarFont.data.setScale(1f);
    }

    static void state(float sx, float sy) {
        assert batch.getPackedColor() == TINT.toFloatBits() : "packed tint";
        exact(batch.getColor(), TINT);
        exact(BarFont.ink, INK);
        assert BarFont.data.scaleX == sx && BarFont.data.scaleY == sy;
    }

    static void exact(Color a, Color b) {
        assert a.r == b.r && a.g == b.g && a.b == b.b && a.a == b.a : "colour leak " + a + " / " + b;
    }

    static void prepare(int scene) {
        ArmyDesk.game = CFG.game;
        ArmyDesk.turn = Game_Calendar.TURN_ID;
        ArmyDesk.c = 1;
        ArmyDesk.slot = 3;
        ArmyDesk.mode = scene == 1 ? 1 : scene == 4 ? 2 : 0;
        ArmyDesk.s = new DivisionModel.State();
        ArmyDesk.line = null;
        if (scene >= 2) {
            BattlePlans.Plan plan = ArmyDesk.line = new BattlePlans.Plan();
            plan.armySlot = ArmyDesk.slot;
            plan.id = 4;
            plan.front.add(15);
            plan.goals.add(21);
            plan.units.add(12L);
            plan.enabled = scene == 3 || scene == 4;
            ArmyDesk.s.battlePlans.add(plan);
            if (scene == 5) {
                ArmyDesk.undoState = ArmyDesk.s;
                ArmyDesk.undoTurn = ArmyDesk.turn;
                ArmyDesk.undoDest = plan;
            }
        }
        Army378.beginFrame();
        Army378.dockTop = CFG.GAME_HEIGHT - 80;
        Army378.prepareDesk();
        assert Army378.bn > 0;
        buttons.clear();
        for (int i = 0; i < Army378.bn; i++)
            buttons.add(new Rectangle(Army378.bx[i], Army378.by[i], Army378.bw[i], Army378.bh));
    }

    static void check(int scene, BufferedImage screen) {
        assert Army378.inputReady() && Army378.bn == buttons.size();
        assert glyphs == labels.size() * 2 && labels.size() >= buttons.size();
        assert meshes == (updated ? buttons.size() : 0);
        assert labels.contains(KEYS[scene]);
        if (scene == 1) assert labels.contains("撤销");
        if (scene == 4) assert labels.contains("保存并暂停");
        if (ArmyDesk.mode == 0) assert labels.contains("返回");
        boolean wrapped = false;
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < Army378.bn; i++) {
            Rectangle r = buttons.get(i);
            wrapped |= r.y != buttons.get(0).y;
            assert new Rectangle(CFG.GAME_WIDTH, CFG.GAME_HEIGHT).contains(r);
            for (Rectangle other : buttons) assert r == other || !r.intersects(other);
            String action = Army378.paintedLabel(i);
            assert action.equals(Army378.actionLabel(i));
            String shown = action.equals("返回地图") ? "返回" : action;
            assert shown.equals(labels.get(i)) : action + " rendered as " + labels.get(i);
            // The bright brass tabs distinguish each primary key, including the
            // pause variant. A press turns the tabs white, checked separately.
            if (updated && Army378.pressed < 0) {
                String primary = scene == 4 ? "保存并暂停" : scene == 5 ? "执行本线" : KEYS[scene];
                int top = screen.getRGB(r.x + r.width / 2, r.y + 1);
                assert (top == 0xffffe3a2) == primary.equals(shown) : "primary " + shown;
            }
            // Touch rectangles include the top and left pixels and exclude right and bottom.
            for (int x : new int[]{-1, 0, r.width/2, r.width-1, r.width})
                for (int y : new int[]{-1, 0, r.height/2, r.height-1, r.height}) {
                    int px = x + r.x, py = y + r.y;
                    assert Army378.hit(px, py) == (r.contains(px, py) ? i : -1) : r + " " + px + "," + py;
                }
            line.append(" ").append(Army378.actionKey(i)).append("/").append(action)
                    .append("@").append(r.x).append(",").append(r.y).append(",")
                    .append(r.width).append(",").append(r.height);
        }
        if (scene == 5) assert wrapped == (CFG.GAME_WIDTH < 1280) : "unexpected wrapping";
        System.out.println(CFG.GAME_WIDTH + " " + STAGES[scene] + line + " " + labels);
    }

    static void faults() {
        for (int fault = 1; fault <= 3; fault++) {
            prepare(1);
            reset(fault);
            BarFont.data.setScale(1.125f, 1.375f);
            try {
                Army378.draw(batch);
                assert fault == 1 && !Army378.inputReady() && Army378.bn == 0;
            } catch (PaintFault expected) {
                assert fault > 1;
            }
            assert faulted;
            state(1.125f, 1.375f);
        }
    }

    // ArmyDesk uses uniform widths when the floating strip cannot be published.
    // Call the installed box renderer directly at the same integer cell boundaries.
    static void fallback() {
        for (int scene : new int[]{1, 4, 5}) {
            prepare(scene);
            int n = ArmyDesk.buttons(), w = ArmyDesk.w(), h = ArmyDesk.h();
            buttons.clear();
            reset(0);
            BarFont.data.setScale(1.125f, 1.375f);
            for (int i = 0; i < n; i++) {
                int x = w * i / n, cell = w * (i+1) / n - x;
                buttons.add(new Rectangle(x, 0, cell - 1, h - 1));
                String label = ArmyDesk.action(i);
                Color color = ArmyDesk.drawing() && i == 2 ? ArmyDesk.bar : ArmyDesk.base;
                CommandBar399s25.box(batch, x, 0, cell, h, color, label);
                state(1.125f, 1.375f);
                assert label.equals(labels.get(i));
            }
            assert meshes == n && glyphs == 2 * n;
            reset(2);
            try {
                Rectangle r = buttons.get(0);
                CommandBar399s25.box(batch, r.x, r.y, r.width + 1, r.height + 1, ArmyDesk.base, ArmyDesk.action(0));
                throw new AssertionError("box swallowed text fault");
            } catch (PaintFault expected) {
                assert faulted;
                state(1f, 1f);
            }
        }
    }

    // Leave too little vertical space above the dock for Army378. The desk
    // itself chooses the fallback, routes its own taps and selects its colours.
    static void desk(boolean idle, boolean pan) {
        prepare(0);
        ArmyDesk.mode = idle ? 0 : 3;
        ArmyDesk.idle = ArmyDesk.roster = idle;
        ArmyDesk.pan = pan;
        ArmyDesk.dirty = false;
        Army378.beginFrame();
        Army378.dockTop = CFG.BUTTON_HEIGHT;
        int n = ArmyDesk.buttons(), w = ArmyDesk.w(), h = ArmyDesk.h(), top = ArmyDesk.toolY();
        assert n == 4 && top >= 0;
        buttons.clear();
        for (int i = 0; i < n; i++) {
            int x = i * w / n;
            buttons.add(new Rectangle(x, top, (i+1) * w / n - x - 1, h - 1));
        }
        BarBatch.g.dispose();
        BufferedImage screen = new BufferedImage(w, CFG.GAME_HEIGHT, BufferedImage.TYPE_INT_RGB);
        BarBatch.g = screen.createGraphics();
        reset(0);
        CampaignSkin.mask = CampaignSkin.count = 0;
        ArmyDesk.draw(batch);
        assert Army378.bn == 0 && !Army378.inputReady();
        assert ArmyDesk.toolY() == top;
        assert meshes == (updated ? n : 0) && CampaignSkin.count == (updated ? 0 : n);
        exact(batch.getColor(), TINT);
        int mask = CampaignSkin.mask;
        for (int i = 0; i < n; i++) {
            Rectangle r = buttons.get(i);
            assert ArmyDesk.action(i).equals(labels.get(i));
            if (updated && screen.getRGB(r.x + r.width/2, r.y+1) == 0xffffe3a2) mask |= 1 << i;
        }
        assert mask == (idle ? 8 : pan ? 12 : 4) : "desk highlight " + mask;
        assert labels.get(3).equals(idle ? "一键补满" : pan ? "继续划线" : "移动地图");
        int x = w*3/4;
        SeaMap.message = null;
        // Cross a cell edge or release one pixel outside the vertical range.
        // Neither gesture may execute the third or fourth action.
        for (int[] release : new int[][]{{x-1, top}, {x, top-1}, {x, top+h}}) {
            int y = Math.min(top+h-1, Math.max(top, release[1]));
            assert ArmyDesk.down(x, y, 0) && ArmyDesk.held == 1;
            assert ArmyDesk.up(release[0], release[1], 0) && ArmyDesk.held == 0;
            assert ArmyDesk.pan == pan && ArmyDesk.idle == idle && SeaMap.message == null;
        }
        assert ArmyDesk.down(x, top, 0) && ArmyDesk.held == 1;
        assert ArmyDesk.up(x, top, 0) && ArmyDesk.held == 0;
        if (idle) assert "没有可编入的空闲师".equals(SeaMap.message) : SeaMap.message;
        else assert ArmyDesk.pan != pan && ArmyDesk.resumeStroke == pan;
        System.out.println(w + " desk " + top + " " + mask + " " + labels.subList(0,n));
        ArmyDesk.idle = ArmyDesk.roster = ArmyDesk.pan = ArmyDesk.resumeStroke = false;
    }

    static BufferedImage render(int scene, int pressed) {
        prepare(scene);
        Army378.pressed = pressed;
        BarBatch.g.dispose();
        BufferedImage screen = new BufferedImage(CFG.GAME_WIDTH, CFG.GAME_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = BarBatch.g = screen.createGraphics();
        g.setColor(new java.awt.Color(PAPER));
        g.fillRect(0, 0, screen.getWidth(), screen.getHeight());
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        reset(0);
        Army378.draw(batch);
        if (updated) state(1f, 1f);
        check(scene, screen);
        Rectangle bound = new Rectangle(buttons.get(0));
        for (Rectangle r : buttons) bound.add(r);
        // Preserve the exact DEX spacing and any row wraps; crop out the separate hint.
        return screen.getSubimage(bound.x, bound.y, bound.width, bound.height);
    }

    static void describe(Graphics2D g, int rgb, String label, int x, int y, int size, boolean bold) {
        g.setColor(new java.awt.Color(rgb));
        g.setFont(new Font("Noto Sans CJK SC", bold ? Font.BOLD : Font.PLAIN, size));
        g.drawString(label, x, y);
    }

    static BufferedImage sheet(BufferedImage[] rows) {
        int width = 0, height = 100;
        for (BufferedImage row : rows) {
            width = Math.max(width, row.getWidth());
            height += row.getHeight() + 34;
        }
        width += 240;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new java.awt.Color(PAPER));
        g.fillRect(0, 0, width, height);
        describe(g, 0xfaedcf, "陆军指挥栏", 38, 53, 30, true);
        String tag = "v399s" + (updated ? 25 : 24) + "     /     " + CFG.GAME_WIDTH + " × "
                + CFG.GAME_HEIGHT + "     /     离线预览";
        int length = g.getFontMetrics(BarFont.base.deriveFont(16f)).stringWidth(tag);
        describe(g, 0xabbfc4, tag, width - length - 38, 51, 16, false);
        int y = 80;
        for (int i = 0; i < rows.length; i++) {
            g.setColor(new java.awt.Color(i == 0 ? 0xb0986c : 0x34454b));
            g.drawLine(38, y, width - 38, y);
            int mid = y + 17 + rows[i].getHeight() / 2;
            describe(g, 0xd5b778, "0" + (i + 1), 39, mid + 6, 16, true);
            describe(g, 0xe5e8e3, STAGES[i], 78, mid + 7, 19, false);
            g.drawImage(rows[i], 202, y + 17, null);
            y += rows[i].getHeight() + 34;
        }
        g.dispose();
        return img;
    }

    public static void main(String[] args) throws Exception {
        updated = args[1].equals("25");
        CFG.fontMain = blank(BarFont.class);
        batch = blank(BarBatch.class);
        batch.tint = new Color();
        ArmyDesk.panel = blank(DivisionUi.Panel.class);
        CFG.TEXT_HEIGHT = 20;
        CFG.PADDING = 6;
        CFG.BUTTON_HEIGHT = CFG.TEXT_HEIGHT * 2 + CFG.PADDING;
        Touch399s6b.densityOverride = 1.25f;
        BarFont.base = new Font("Noto Sans CJK SC", Font.PLAIN, CFG.TEXT_HEIGHT);
        assert BarFont.base.canDisplayUpTo("陆军指挥栏") == -1 : "Install Noto Sans CJK SC";
        BarBatch.g = new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB).createGraphics();
        for (int width : new int[]{1280, 720, 640}) {
            CFG.GAME_WIDTH = width;
            CFG.GAME_HEIGHT = width == 1280 ? 588 : 360;
            BufferedImage[] rows = new BufferedImage[STAGES.length];
            for (int scene = 0; scene < STAGES.length; scene++) rows[scene] = render(scene, -1);
            String name = "commandbar-s" + args[1] + "-" + width + ".png";
            ImageIO.write(sheet(rows), "png", new File(args[0], name));
            BufferedImage down = render(0, 1);
            int diff = 0;
            for (int y = 0; y < down.getHeight(); y++)
                for (int x = 0; x < down.getWidth(); x++)
                    if (down.getRGB(x,y) != rows[0].getRGB(x,y)) {
                        assert buttons.get(1).contains(x + buttons.get(0).x, y + buttons.get(0).y);
                        diff++;
                    }
            if (updated) {
                assert diff > 100 : "no pressed state";
                faults();
                fallback();
            }
            desk(false, false);
            desk(false, true);
            desk(true, false);
        }
        BarBatch.g.dispose();
    }
}
