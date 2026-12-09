package age.of.civilizations2.jakowski.lukasz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * 预览渲染：真实的栏布局与方块绘制代码（CountrySpirits/View、SpiritLayout400s7、SpiritTile400s7）画到 Java2D 画布，
 * 说明框按真实文案（SpiritHover400s7.text）用 Java2D 示意画出。字体、图标图片、面板背景都是占位，
 * 不是游戏里的 libGDX 渲染（离线环境没有 GL）；只用来看布局、配色与文案，不代表像素级效果。
 */
final class SpiritPreview {
    private SpiritPreview() {}

    static BufferedImage icon(int seed) {
        BufferedImage im = new BufferedImage(41, 42, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color a = Color.getHSBColor((seed * 0.17f) % 1f, 0.45f, 0.55f);
        g.setPaint(new java.awt.GradientPaint(0, 0, a, 41, 42, a.darker().darker()));
        g.fillRoundRect(1, 1, 39, 40, 8, 8);
        g.setColor(new Color(0.95f, 0.85f, 0.5f));
        g.setStroke(new BasicStroke(2f));
        g.drawOval(10, 10, 21, 21);
        g.fillOval(18, 18, 6, 6);
        g.dispose();
        return im;
    }

    static BufferedImage badge(String name) {
        BufferedImage im = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int h = Math.abs(name.hashCode()) % 360;
        g.setColor(Color.getHSBColor(h / 360f, 0.55f, 0.9f));
        g.fillOval(1, 1, 14, 14);
        g.setColor(new Color(0, 0, 0, 120));
        g.drawOval(1, 1, 14, 14);
        g.dispose();
        return im;
    }

    /** 占位图标：probe_icon_*.png 与 UI/H/icons 的角标名都能“找到”，其余走首字方块。 */
    static final class Loader implements SpiritIcons400s7.Loader {
        @Override
        public Object national(String path) {
            String n = path.substring(path.lastIndexOf('/') + 1);
            if (n.startsWith("probe_icon_")) return new Image(icon(Integer.parseInt(n.replaceAll("\\D", ""))));
            return null;
        }

        @Override
        public Object ui(String name) {
            for (String c : SpiritIcons400s7.CATEGORIES) if (c.equals(name)) return new Image(badge(name));
            return null;
        }
    }

    static BufferedImage crop(BufferedImage src, int x, int y, int w, int h, String title) {
        x = Math.max(0, x);
        y = Math.max(0, y);
        w = Math.min(w, src.getWidth() - x);
        h = Math.min(h, src.getHeight() - y);
        int bar = 26;
        BufferedImage out = new BufferedImage(Math.max(w, 900), h + bar, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0.06f, 0.06f, 0.07f));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.drawImage(src.getSubimage(x, y, w, h), 0, bar, null);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(Canvas.font(14f));
        g.setColor(new Color(0.8f, 0.8f, 0.8f));
        g.drawString(title, 6, 18);
        g.dispose();
        return out;
    }

    static void strip(String dir, SpiritProbe.Screen s, int count, String file, int scroll) throws Exception {
        SpiritIcons400s7.loader = new Loader();
        SpiritIcons400s7.clear();
        CountrySpirits.View v = SpiritProbe.mount(s, count);
        if (scroll > 0 && v.getScrollableY()) v.scrollTo(scroll == Integer.MAX_VALUE ? v.maxScroll() : scroll);
        Canvas.begin(s.w, s.h);
        v.draw(new com.badlogic.gdx.graphics.g2d.SpriteBatch(), 0, 0, false);
        SpiritLayout400s7.Layout l = SpiritLayout400s7.shown;
        int inset = SpiritLayout400s7.inset();
        int top = v.getPosY() - l.header - 14;
        int bottom = v.getPosY() + v.getHeight() + 14;
        String note = "示意（离线宿主，真实布局代码）" + s.name + " 精神" + count + "个 栏高" + CountrySpirits.stripHeight()
                + " 面板宽CIV_INFO_MENU_WIDTH=" + CFG.CIV_INFO_MENU_WIDTH + "(栏宽" + v.getWidth() + ") T=" + l.tile + " 列" + l.cols + " 可视行" + l.rows + (l.modern ? "" : " 回退旧版式")
                + (scroll > 0 ? " 已滚动" : "");
        BufferedImage img = crop(Canvas.img, v.getPosX() - 16, top, v.getWidth() + 32, bottom - top, note);
        ImageIO.write(img, "png", new File(dir, file));
        System.out.println("预览：" + file);
    }

    static final Pattern TAG = Pattern.compile("#([0-9A-Fa-f]{6})/(.*?)%stop");

    static void hover(String dir, CivBonus_GameData b, String file, String note) throws Exception {
        String[] lines = SpiritHover400s7.text(b).split("\n");
        int px = 22;
        Font font = Canvas.font(px);
        BufferedImage probe = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g0 = probe.createGraphics();
        g0.setFont(font);
        int maxW = 0;
        List<String[]> parsed = new ArrayList<String[]>();
        for (String line : lines) {
            Matcher m = TAG.matcher(line);
            if (m.find()) {
                parsed.add(new String[] {m.group(1), m.group(2)});
                maxW = Math.max(maxW, g0.getFontMetrics().stringWidth(m.group(2)));
            }
        }
        g0.dispose();
        int lh = px + 8, pad = 18;
        int w = maxW + 2 * pad, h = parsed.size() * lh + 2 * pad - 2;
        BufferedImage img = new BufferedImage(Math.max(w + 40, 520), h + 70, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0.20f, 0.22f, 0.20f));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        g.setColor(new Color(0.8f, 0.8f, 0.8f));
        g.setFont(Canvas.font(14f));
        g.drawString("示意（说明框文案为真实输出，框体与字体为占位；游戏内由 CFG_Zetvl.wrapLineColorElementHover 排版）" + note, 6, 18);
        g.setColor(new Color(0.07f, 0.08f, 0.08f, 0.96f));
        g.fillRect(20, 34, w, h);
        g.setColor(new Color(0.72f, 0.60f, 0.36f));
        g.drawRect(20, 34, w, h);
        g.setFont(font);
        int y = 34 + pad + px - 4;
        for (String[] p : parsed) {
            if (p[1].startsWith("-----")) {
                g.setColor(new Color(Integer.parseInt(p[0], 16)));
                g.drawLine(20 + pad, y - px / 2, 20 + w - pad, y - px / 2);
            } else {
                g.setColor(new Color(Integer.parseInt(p[0], 16)));
                g.drawString(p[1], 20 + pad, y);
            }
            y += lh;
        }
        g.dispose();
        ImageIO.write(img, "png", new File(dir, file));
        System.out.println("预览：" + file);
    }

    static void render(String dir) throws Exception {
        new File(dir).mkdirs();
        System.setProperty("java.awt.headless", "true");
        strip(dir, SpiritProbe.SCREENS[0], 7, "preview_strip_2400x1080.png", 0);
        strip(dir, SpiritProbe.SCREENS[1], 7, "preview_strip_1280x720.png", 0);
        strip(dir, SpiritProbe.SCREENS[1], 3, "preview_strip_1280x720_3.png", 0);
        strip(dir, SpiritProbe.SCREENS[1], 20, "preview_strip_1280x720_20scrolled.png", Integer.MAX_VALUE);
        strip(dir, SpiritProbe.SCREENS[2], 7, "preview_strip_1920x1080.png", 0);
        strip(dir, SpiritProbe.TABLET, 20, "preview_strip_tablet_2rows.png", 0);
        strip(dir, SpiritProbe.TINY, 7, "preview_strip_small_fallback.png", 0);
        strip(dir, SpiritProbe.SMALL, 7, "preview_strip_800x360.png", 0);
        strip(dir, SpiritProbe.SCREENS[1], 0, "preview_strip_empty.png", 0);
        List<java.util.Map<String, String>> blocks = SpiritProbe.blocks(System.getProperty("aoc.root") + "/tests/v399s7/kr_spirits.txt");
        for (java.util.Map<String, String> block : blocks) {
            String tag = block.get("sTag");
            if (tag.equals("kr_GER_march_to_april")) hover(dir, SpiritProbe.fromBlock(block), "preview_hover_real_kr.png", "：KR 真实精神 三月通往四月");
            if (tag.equals("syn_upkeep_bad")) hover(dir, SpiritProbe.fromBlock(block), "preview_hover_full.png", "：合成示例（含维护、来源、回合、截止）");
            if (tag.equals("syn_inactive")) hover(dir, SpiritProbe.fromBlock(block), "preview_hover_inactive.png", "：合成示例（未生效）");
        }
    }
}
