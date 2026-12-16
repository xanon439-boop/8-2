package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

// Substitute the world, textures, bitmap font and GPU. All panel layout, clipping
// decisions, chart calculations and menu element drawing come from the DEX.
class CFG {
    static Color COLOR_TEXT_MODIFIER_NEGATIVE, COLOR_TEXT_MODIFIER_NEUTRAL,
            COLOR_TEXT_MODIFIER_POSITIVE, COLOR_TEXT_NUM_OF_PROVINCES;
    static boolean SPECTATOR_MODE = true, LOGS = true, LANDSCAPE = true;
    static Game game = new Game();
    static MenuManager menuManager;
    static BitmapFont fontMain;
    static int GAME_WIDTH, GAME_HEIGHT, PADDING, TEXT_HEIGHT, BUTTON_HEIGHT, PLAYER_TURNID, slidePosX, slidePosY;
    static float GUI_SCALE = 1f;
    static boolean isAndroid() { return true; }
    static boolean isIOS() { return false; }
    static int frontTextWidth(String s) {
        float scale = fontMain.getData().scaleX;
        return Math.round(Overview.g.getFontMetrics(Overview.font).stringWidth(s) * scale);
    }
    static void setRender_3(boolean b) {}
    static int getActiveCivInfo() { return game.active; }
    static void exceptionStack(Throwable t) { throw new AssertionError(t); }
}
class TextMetrics {
    static GlyphLayout layout() {
        return new GlyphLayout() {
            public void setText(BitmapFont font, CharSequence text) { width = CFG.frontTextWidth(text.toString()); }
        };
    }
}
class TestFont extends BitmapFont {
    static final BitmapFontData data = new BitmapFontData();
    static final Color ink = new Color();
    Mark shadow;
    public GlyphLayout draw(Batch batch, CharSequence text, float px, float py) {
        // The game uses a negative vertical axis. Match CFG.drawTextWithShadow,
        // recording one logical label for each shadow/foreground pair.
        int x = Math.round(px), y = -Math.round(py);
        String s = text.toString();
        batch.setColor(ink);
        Graphics2D g = Overview.g;
        int h = Math.round(CFG.TEXT_HEIGHT * data.scaleY);
        g.setFont(Overview.font.deriveFont(CFG.TEXT_HEIGHT * data.scaleX));
        FontMetrics fm = g.getFontMetrics();
        Mark mark = new Mark(x, y, fm.stringWidth(s), h, Color.rgba8888(ink), s);
        if (shadow == null) {
            assert ink.a < .8f : "missing shadow";
            shadow = mark;
        } else {
            assert s.equals(shadow.text) && shadow.x == x - 1 && shadow.y == y + 1 : "misplaced shadow";
            assert ink.a > .9f && shadow.width == mark.width && shadow.height == mark.height;
            assert shadow.rgba == Color.rgba8888(ink.r * .2f, ink.g * .2f, ink.b * .2f, ink.a * .7f);
            shadow = null;
            if (Overview.failText) throw new UnsupportedOperationException("text");
            Overview.labels.add(mark);
        }
        g.setColor(Overview.color(ink));
        g.drawString(s, x, y + (h - fm.getHeight()) / 2 + fm.getAscent());
        return null;
    }
    public BitmapFontData getData() { return data; }
    public Color getColor() { return ink; }
    public void setColor(Color c) { ink.set(c); }
    public void setColor(float r, float g, float b, float a) { ink.set(r, g, b, a); }
}
class TestBatch extends SpriteBatch {
    Color tint;
    float packed;
    public void setColor(Color c) { tint.set(c); packed = c.toFloatBits(); }
    public Color getColor() { return tint; }
    public boolean isDrawing() { return true; }
    public float getPackedColor() { return packed; }
    public void setPackedColor(float v) { packed = v; Color.abgr8888ToColor(tint, v); }
}
class ImageManager {
    static Image getImage(int index) {
        return new Image(index == Images.pix255_255_255 ? 1 : 2 * CFG.TEXT_HEIGHT, 0);
    }
}
class Image {
    final int height, flag;
    Image(int height, int flag) { this.height = height; this.flag = flag; }
    int getHeight() { return height; }
    int getWidth() { return flag == 0 ? height : height * 3 / 2; }
    void draw(SpriteBatch batch, int x, int y, int w, int h) {
        // Image.smali draw(IIII) sends y+h, then draw(IIIIIIFFFIIIIZZ)
        // maps to -(y+h)-iHeight. The top edge in screen space is y+iHeight.
        y += getHeight();
        Graphics2D g = Overview.g;
        Color tint = batch.getColor();
        Overview.images.add(new Mark(x, y, w, h, Color.rgba8888(tint), flag == 0 ? null : "flag" + flag));
        if (flag == 0) {
            g.setColor(Overview.color(tint));
            g.fillRect(x, y, w, h);
        } else {
            assert Color.WHITE.equals(tint) : "tinted flag";
            if (Overview.failFlag) throw new UnsupportedOperationException("flag");
            // Fictional tricolour test textures, scaled to the game's draw rectangle.
            int[] stripes = {CFG.game.getCiv(flag).rgb, 0xF7EDCC, 0x203C54};
            for (int i = 0; i < stripes.length; i++) {
                g.setColor(new java.awt.Color(stripes[i]));
                if ((flag & 1) == 0) g.fillRect(x, y + i*h/3, w, (i+1)*h/3 - i*h/3);
                else g.fillRect(x + i*w/3, y, (i+1)*w/3 - i*w/3, h);
            }
        }
    }
}
class AoCGame { static int LEFT; }
class Game {
    int active = 4;
    final Civilization[] civs = new Civilization[5];
    final Province[] provinces = new Province[Overview.NAMES.length];
    Game() { for (int i = 1; i < civs.length; i++) civs[i] = new Civilization(i); }
    int getPlayersSize() { return 1; }
    Player getPlayer(int id) { assert id == 0; return new Player(); }
    int getCivsSize() { return civs.length; }
    Civilization getCiv(int id) { assert id > 0 && id == active : "read unrelated country " + id; return civs[id]; }
    int getProvincesSize() { return provinces.length; }
    Province getProvince(int id) { return provinces[id]; }
}
class Player { int getCivID() { return CFG.game.active; } }
class Civilization {
    static final String[] NAMES = {"", "岚川共和国", "北山王国", "新生联合诸州共和国", "海岬共和国"};
    final int id, rgb;
    final Image flag;
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();

    Civilization(int n) {
        id = n;
        rgb = n == 4 ? 0x52AC83 : 0xD37754;
        flag = n == 1 ? null : new Image(24 + 8 * (n % 4), n);
        Save_Civ_GameData d = civGameData;
        d.sCivName = NAMES[n];
        d.iR = (short)(rgb >> 16);
        d.iG = (short)((rgb >> 8) & 255);
        d.iB = (short)(rgb & 255);
        d.divisionState = null;
        d.industry = null;
        if (n == 4 || n == 3) populate(d);
        // Exercise zero, nearly empty, nearly full, and unavailable coverage.
        if (n == 3) d.industry.equipmentStock = new double[]{0, .43, 226.5732};
    }
    @SuppressWarnings("unchecked")
    static void populate(Save_Civ_GameData d) {
        DivisionModel$State state = d.divisionState = new DivisionModel$State();
        DivisionModel$Template template = new DivisionModel$Template();
        // 11,700 men at full strength. Main equipment needs per division
        // are 1,000 / 48 / 35 / 50. No main requirement for support gear.
        template.line = new int[]{0,0,0,0,0,0,0,0,0,2,2,3,4};
        for (int i = 0; i < 20; i++) {
            DivisionModel$Division div = new DivisionModel$Division();
            div.id = i + 1;
            div.template = template;
            double ratio = i < 8 ? 1 : i < 16 ? .8 : .4;
            div.men = (int)Math.round(11700 * ratio);
            div.equipment = new double[]{1000 * ratio, 48 * ratio, 35 * ratio, 50 * ratio, 0, 0};
            if (i < 4) div.equipment[0] *= .5;
            if (i < 6) div.equipment[1] *= .25;
            if (i >= 4 && i < 8) div.equipment[2] *= .5;
            if (i >= 4 && i < 9) div.equipment[3] *= .2;
            div.supplyShortage = i < 14 ? 0 : i - 13;
            div.stability = 54 + i * 2;
            div.moving = i < 5;
            div.exercising = i >= 16;
            div.exercisePaused = i == 18;
            state.divisions.add(div);
        }
        for (int i = 0; i < 3; i++) state.recruits.add(new DivisionModel$Recruit());
        for (int i = 0; i < 7; i++) {
            DivisionModel$Order order = new DivisionModel$Order();
            order.combatSuspended = i < 2;
            state.orders.add(order);
        }
        for (int i = 0; i < 5; i++) {
            BattlePlans$Plan plan = new BattlePlans$Plan();
            plan.enabled = i < 4;
            plan.holdUntilWar = i == 1 || i == 4;
            state.battlePlans.add(plan);
        }
        d.industry = new IndustryRules$Country();
        d.industry.equipmentReady = true;
        d.industry.equipmentStock = new double[]{4720, 527, 133, 81, 840, 4567};
        d.industry.equipmentOutput = new double[]{306, 68, 27, 14, 35, 777};
        CampaignTrade$Result trade = d.industry.materialResult = new CampaignTrade$Result(137);
        trade.importFactories = 7;
        trade.exportFactories = 4;
        NavalRules$SavedState navy = d.industry.persistedNaval = new NavalRules$SavedState();
        navy.reserve = new int[]{2, 4, 7, 2};
        navy.dockDue = 143; // Legacy extension in addition to current projects.
        navy.dockProjects = new java.util.HashMap<Integer, Integer>();
        navy.dockProjects.put(0, 2);
        navy.dockProjects.put(1, 1);
        navy.dockPaused = java.util.Collections.singleton(1);
        navy.voyages = new ArrayList<SeaMap$Voyage>();
        for (int i = 0; i < 5; i++) {
            SeaMap$Voyage voyage = new SeaMap$Voyage();
            voyage.home = i < 2;
            voyage.fuelWaiting231 = i == 2;
            navy.voyages.add(voyage);
        }
    }
    int getNumOfProvinces() { return id == 4 ? 8 : id == 1 ? 1 : 0; }
    int getProvinceID(int index) {
        assert index >= 0 && index < getNumOfProvinces();
        return id == 1 ? 1 : index == 0 ? 0 : index + 1;
    }
    int getCivID() { return id; }
    String getCivName() { return NAMES[id]; }
    boolean getFlag_IsNull() { return flag == null; }
    Image getFlag() { assert flag != null : "missing flag"; return flag; }
}
class PopExport320 { static void maybe() {} }

class Mark extends Rectangle {
    final String text;
    final int rgba;
    Mark(int x, int y, int w, int h, int rgba, String text) {
        super(x, y, w, h);
        this.rgba = rgba;
        this.text = text;
    }
}

public class Overview {
    static final List<Mark> labels = new ArrayList<Mark>();
    static final List<Mark> images = new ArrayList<Mark>();
    static final Color INK = new Color(.13421f, .5928f, .43218f, .6251f);
    static final Color TINT = new Color(.19741f, .2867f, .7431f, .57324f);
    static final int TRACK = 0x36444EFF;
    static final int[] FILLS = {0x84B6CEFF, 0xCAB276FF, 0x7ABAA2FF};
    static final String[] EQUIPMENT = {"步兵装备", "火炮", "运输车辆", "装甲车辆", "支援器材"};
    static final String[] CAPTIONS = {"兵员到位", "装备达标", "补给正常", "储备覆盖", "民厂完好", "军厂完好"};
    static Graphics2D g;
    static Font font;
    static boolean failText, failFlag;
    static TestBatch batch;

    static java.awt.Color color(Color c) { return new java.awt.Color(c.r, c.g, c.b, c.a); }

    static Object unsafe;
    static <T> T blank(Class<T> type) throws Exception {
        return type.cast(unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type));
    }

    static void control(int province, int id) throws Exception {
        Province_Army army = blank(Province_Army.class);
        Field f = Province_Army.class.getDeclaredField("iCivID");
        f.setAccessible(true);
        f.setInt(army, id);
        CFG.game.provinces[province].saveProvinceData.lArmies = java.util.Collections.singletonList(army);
    }

    @SuppressWarnings("unchecked")
    static void project(Research$State science, int i, String title, int work, double progress) {
        Research$Project project = new Research$Project();
        project.n = new FocusTrees$Node();
        project.n.id = science.running[i];
        project.n.name = title;
        project.work = work;
        Research.catalog.put(project.n.id, project);
        science.progress.put(project.n.id, progress);
    }

    static void domestic(Save_Civ_GameData d) {
        d.partyPolitics184 = new PartyPolitics$State(
                new String[]{"reform", "union", "local", "green"}, new int[]{372, 436, 125, 67});
        d.partyPolitics184.incumbent = "union";
        d.partyPolitics184.banned = java.util.Collections.emptySet();

        Research$State science = d.researchProjects = new Research$State();
        science.slots = 4;
        science.running = new String[]{"rail", "ore", "grid", "radar", null};
        String[] names = {"高速电气铁路", "精矿分离", "区域电网", "海岸雷达"};
        int[] work = {100, 200, 100, 200};
        double[] progress = {92, 130, 60, 70};
        for (int i = 0; i < science.slots; i++) project(science, i, names[i], work[i], progress[i]);

        IndustryRules$Country industry = d.industry;
        industry.initialized = true;
        industry.shortageTurns = 3;
        industry.consumerOutputPenalty = .12;
        industry.rationTurns = 6;
        industry.overtimeTurns = 2;
        industry.embargo345 = new java.util.HashSet<Integer>(java.util.Arrays.asList(1, 2));
        industry.attache345 = new java.util.HashSet<Integer>(java.util.Collections.singleton(3));

        d.systemWarHistoryInitialized = true;
        d.systemWarRecoveryTurn = 137;
        d.systemPeaceBurden = 18.4f;
        d.frontlinePrisoners = 7390;
        d.frontlineCaptured = 2145;
        WarHistory$Entry north = new WarHistory$Entry(), south = new WarHistory$Entry();
        north.army = 23560;
        north.civilian = 6870;
        south.army = 12300;
        south.civilian = 3400;
        java.util.HashMap<Integer, WarHistory$Entry> wars = new java.util.HashMap<Integer, WarHistory$Entry>();
        wars.put(1, north);
        wars.put(2, south);
        d.systemWars = wars;
    }

    // Total population weight is 100 in the selected country. Province 1
    // belongs to another country and has more extreme values in every column.
    static final String[] NAMES = {"海岬城", "外港新城及岚川西部海岸群岛联合自治管理区",
            "北湾港", "望海", "银松", "南原", "岚溪", "云岛", "赤松岭"};
    static final String LONG_TITLE = "低温环境下北方港口和山区铁路联运调度系统研究";
    static final int[] POP = {20, 40, 13, 9, 12, 9, 15, 12, 10};
    static final float[] HAPPY = {.72f, .01f, .284f, .5f, .83f, .48f, .71f, .66f, .41f};
    static final float[] RISK = {.07f, .99f, .38f, .21f, .07f, .12f, .16f, .19f, .687f};
    static final int[] JOBS = {0, 1, 1, 1, 2, 3, 1, 0, 1};

    @SuppressWarnings("unchecked")
    static void site(int i) throws Exception {
        int owner = i == 1 ? 1 : 4;
        Province p = CFG.game.provinces[i] = blank(Province.class);
        Field name = Province.class.getDeclaredField("sProvinceName");
        name.setAccessible(true);
        name.set(p, NAMES[i]);
        Save_Provinces_GameData save = p.saveProvinceData = blank(Save_Provinces_GameData.class);
        control(i, owner);
        save.fHappiness = HAPPY[i];
        save.fRevolutionaryRisk = RISK[i];
        save.oPopulation = new Province_Population();
        Field pop = Province_Population.class.getDeclaredField("iPopulation");
        pop.setAccessible(true);
        pop.setInt(save.oPopulation, POP[i] * 100000);

        IndustryRules$Site site = blank(IndustryRules$Site.class);
        site.controller = owner == 4 ? 1 : 4; // Deliberately stale.
        site.province = i;
        site.factories = new ArrayList<IndustryRules$Factory>();
        // Across eight controlled provinces: 8/10 civil, 5/8 military intact.
        int civil = i == 1 ? 10 : i < 3 ? 2 : 1;
        int military = i == 1 ? 8 : 1;
        for (int j = 0; j < civil + military; j++) {
            IndustryRules$Factory factory = new IndustryRules$Factory(j >= civil);
            boolean damaged = j >= civil ? i == 2 || i == 5 || i == 7 : i == 3 || i == 6 || (i == 1 && j >= 2);
            factory.health = damaged ? .4 : 1.0;
            site.factories.add(factory);
        }
        site.slots = site.factories.size() + (i == 2 || i == 7 ? 0 : 3);
        site.job = new IndustryRules$Job(JOBS[i], owner, 1, i + 1L);
        IndustryRules.INDEX.put(i, site);
    }

    static void setup() throws Exception {
        // Avoid constructing the entire window stack, map and GL context.
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        unsafe = f.get(null);
        CFG.menuManager = blank(MenuManager.class);
        CFG.fontMain = blank(TestFont.class);
        batch = blank(TestBatch.class);
        batch.tint = new Color();
        Images.pix255_255_255 = 1;
        IndustryRules.indexedGame = CFG.game;
        domestic(CFG.game.civs[4].civGameData);
        Research$State research = CFG.game.civs[1].civGameData.researchProjects = new Research$State();
        research.slots = 1;
        research.running = new String[]{"port"};
        project(research, 0, LONG_TITLE, 200, 65);
        for (int i = 0; i < NAMES.length; i++) site(i);
    }

    static void begin() {
        labels.clear();
        images.clear();
        batch.setColor(TINT);
        CFG.fontMain.setColor(INK);
        TestFont.data.setScale(1.35f, 1.65f);
    }

    static boolean exact(Color a, Color b) {
        return a.r == b.r && a.g == b.g && a.b == b.b && a.a == b.a;
    }

    static void checkState() {
        assert batch.getPackedColor() == TINT.toFloatBits() : "batch color leak";
        assert exact(TINT, batch.getColor()) : "batch channels changed";
        assert TestFont.data.scaleX == 1.35f && TestFont.data.scaleY == 1.65f : "font scale leak";
        assert exact(INK, CFG.fontMain.getColor()) : "font color leak";
        assert ((TestFont)CFG.fontMain).shadow == null : "missing foreground";
    }

    static void checkLabels(int left, int width) {
        assert !labels.isEmpty() : "empty panel";
        for (Mark a : labels) {
            assert a.width > 0 && a.height > 0 && a.x >= left && a.x + a.width <= left + width
                    : "overflow " + a.text + a;
            for (Mark b : labels) assert a == b || !a.intersects(b) : "overlap " + a.text + a + b.text + b;
        }
    }

    static void checkFlag(Civilization civ) {
        boolean found = false;
        for (Mark image : images) {
            if (image.text != null) {
                assert civ.flag != null && image.text.equals("flag" + civ.id);
                found = true;
            } else if (civ.flag == null && image.rgba == (civ.rgb << 8 | 255)
                    && image.width >= CFG.TEXT_HEIGHT && image.height >= CFG.TEXT_HEIGHT / 2) {
                found = true;
            } else continue;
            for (Mark label : labels) assert !image.intersects(label) : "flag over " + label.text;
        }
        assert found : "no flag or fallback for " + civ.id;
    }

    // Independent expected per-mille values for the twenty-division fixture.
    static final int[] READY = {800, 550, 700, 195, 800, 625};
    static final int[] COVERAGE = {728, 1000, 586, 195, -1};

    static void bar(int x, int end, int value, int color, String text) {
        Mark track = null, fill = null;
        for (Mark image : images) {
            if (image.x < x || image.x >= end) continue;
            if (image.rgba == TRACK) { assert track == null; track = image; }
            if (image.rgba == color) { assert fill == null; fill = image; }
        }
        if (value < 0) {
            assert track == null && fill == null : text;
            return;
        }
        assert track != null && track.width > (end - x) / 2 && track.x + track.width <= end : text;
        int expected = (int)Math.round(value * (double)track.width / 1000.0);
        if (value > 0 && value < 1000) expected = Math.max(1, Math.min(expected, track.width - 1));
        if (expected == 0) assert fill == null : text;
        else assert fill != null && track.contains(fill) && fill.width == expected
                && fill.x == track.x && fill.y == track.y && fill.height == track.height
                : text + " expected " + expected + " got " + fill;
        int above = 0;
        for (Mark label : labels) {
            if (label.x < x || label.x >= end) continue;
            assert label.y + label.height <= track.y : "bar over " + label.text + label + track;
            above++;
        }
        assert above == (text.startsWith("进度最高") ? 3 : 2) : text;
    }

    static final int[] PARTY = {0x74C5ABFF, 0xE08F79FF, 0x879BACFF};

    static void support(int width) {
        Mark[] parts = new Mark[3];
        for (Mark image : images) {
            for (int i = 0; i < 3; i++) {
                if (image.rgba != PARTY[i]) continue;
                assert parts[i] == null;
                parts[i] = image;
            }
        }
        assert labels.size() == 3 || labels.size() == 6;
        for (int i = 0; i < parts.length; i++) {
            Mark p = parts[i];
            assert p != null : "missing party segment " + i;
            if (i > 0) assert p.x == parts[i-1].x + parts[i-1].width;
            assert p.y == parts[0].y && p.height == parts[0].height;
            for (Mark label : labels) assert !label.intersects(p) : label.text;
        }
        int span = parts[2].x + parts[2].width - parts[0].x;
        assert span > width / 2;
        assert parts[0].width == Math.round(span * .436f);
        assert parts[0].width + parts[1].width == Math.round(span * .808f);
    }

    static void checkSplit(int left, int right, int width) {
        checkSplit(left, right, width, Integer.toString(left), Integer.toString(right));
    }

    static void checkSplit(int left, int right, int width, String first, String second) {
        Mark low = null, ready = null;
        for (Mark image : images) {
            if (image.rgba == 0xE2AB86FF) { assert low == null; low = image; }
            if (image.rgba == 0x91B5B1FF) { assert ready == null; ready = image; }
        }
        if (left < 0) {
            assert low == null && ready == null : "unused category";
            return;
        }
        assert low != null && ready != null;
        assert labels.size() == 4;
        assert labels.get(1).rgba == low.rgba && labels.get(3).rgba == ready.rgba;
        assert labels.get(1).text.equals(first) && labels.get(3).text.equals(second);
        assert low.x + low.width == ready.x && low.y == ready.y && low.height == ready.height;
        int whole = low.width + ready.width;
        assert whole > width / 2 && low.width == Math.round((double)whole * left / (left + right));
        for (Mark label : labels) assert label.y + label.height <= low.y : "split over " + label.text;
    }

    static void checkPair(int pair, int width, int a, int b) {
        assert labels.size() == 4 : labels.size();
        for (int column = 0; column < 2; column++) {
            int metric = pair * 2 + column;
            int value = column == 0 ? a : b;
            String caption = labels.get(column * 2).text;
            assert caption.equals(CAPTIONS[metric]) || caption.equals(CAPTIONS[metric].substring(0, 2)) : caption;
            String number = labels.get(column * 2 + 1).text;
            assert number.endsWith("%") : number;
            double percent = Double.parseDouble(number.substring(0, number.length() - 1));
            assert Math.abs(percent * 10 - value) <= 5 : caption + " got " + number;
            bar(column == 0 ? 0 : width / 2, column == 0 ? width / 2 : width, value, FILLS[pair], caption);
        }
    }

    static void checkRow(MenuElement row) {
        begin();
        row.draw(batch, 0, -row.getPosY(), false, true);
        checkState();
        checkLabels(0, row.getWidth());
        Rectangle bounds = new Rectangle(0, 0, row.getWidth(), row.getHeight());
        for (Mark image : images) assert bounds.contains(image) : "image outside " + row.getText() + image;
        for (Mark label : labels) assert bounds.contains(label) : "text outside " + label.text + label;
    }

    static void checkRows(SliderMenu menu) {
        int pairs = 0, equipment = 0, split = 0;
        int[] below = {4, 6, 4, 5, -1};
        int[] order = {2, 0, 1};
        int additional = 0;
        StringBuilder details = new StringBuilder();
        for (int i = 0; i < menu.getMenuElementsSize(); i++) {
            MenuElement row = menu.getMenuElement(i);
            checkRow(row);
            String text = row.getText();
            details.append(text).append('\n');
            if (i == 0) {
                checkFlag(CFG.game.getCiv(4));
                failFlag = true;
                try {
                    row.draw(batch, 0, 0, false, true);
                    throw new AssertionError("flag fault did not propagate");
                } catch (UnsupportedOperationException expected) {
                    assert "flag".equals(expected.getMessage());
                    checkState();
                } finally {
                    failFlag = false;
                }
            }
            if (pairs < 3 && text.startsWith(CAPTIONS[order[pairs] * 2])) {
                int pair = order[pairs++];
                checkPair(pair, row.getWidth(), READY[pair * 2], READY[pair * 2 + 1]);
            }
            if (text.startsWith("执政党") && text.contains("最大在野")) {
                support(row.getWidth());
                additional++;
            }
            if (text.startsWith("在研总进度") || text.startsWith("进度最高")) {
                bar(0, row.getWidth(), text.startsWith("在研总进度") ? 587 : 920, 0x80B4DEFF, text);
                additional++;
            }
            if (text.startsWith("新建民厂")) {
                checkSplit(2, 4, row.getWidth());
                additional++;
            }
            if (text.startsWith("军队伤亡") && text.contains("%")) {
                checkSplit(35860, 10270, row.getWidth(), "77.7%", "22.3%");
                additional++;
            }
            if (text.startsWith("未达标师")) {
                assert text.contains("  达标师 ") : text;
                int low = below[split++];
                checkSplit(low, 20 - low, row.getWidth());
            }
            if (equipment < EQUIPMENT.length && text.startsWith(EQUIPMENT[equipment])) {
                assert labels.size() == 2 : text;
                int value = COVERAGE[equipment++];
                assert text.contains("需用师数 " + (value < 0 ? 0 : 20)) : text;
                if (value < 0) assert text.contains("无主装需求") : text;
                bar(0, row.getWidth(), value, FILLS[1], text);
            }
        }
        assert additional == 5 : "missing domestic, research or war chart: " + additional;
        for (String part : new String[]{"朝野", "43.6%", "37.2%", "19.2%", "6.4", "北湾港", "赤松岭",
                "28.4%", "68.7%", "32%", "高速电气铁路", "58.7%", "92%", "缺槽待建 2", "民转军 1", "军转民 1",
                "连续短缺 3", "军工减产 12%", "配给剩余 6", "加班剩余 2", "战报记录 2", "5245", "对外禁运 2", "派驻武官 1",
                "仍缺 111 件", "陆军战备", "85%", "28%", "待补兵员 46800", "当前命令 7",
                "贸易与海运", "137", "航行记录 5", "预备舰艇 15", "船坞扩建 3"})
            assert details.indexOf(part) >= 0 : part;
        assert details.indexOf(NAMES[1]) < 0 && details.indexOf(LONG_TITLE) < 0;
        assert pairs == 3 && equipment == 5 && split == 5
                : "missing charts " + pairs + "/" + equipment + "/" + split;
    }

    static SliderMenu open(int selected) {
        CFG.game.active = selected;
        begin();
        SliderMenu menu = new Menu_InGame_FlagAction_Bot_Left();
        checkState();
        menu.setVisible(true);
        assert CFG.game.active == selected;
        if (selected > 0) assert menu.getMenuElement(0).getText().startsWith(Civilization.NAMES[selected]);
        for (int i = 0; i < menu.getMenuElementsSize(); i++) {
            String text = menu.getMenuElement(i).getText();
            for (int id = 1; id < CFG.game.getCivsSize(); id++)
                assert selected == id || !text.contains(Civilization.NAMES[id]) : text;
        }
        return menu;
    }

    static void factories(SliderMenu menu, int civil, int military) {
        for (int i = 0; i < menu.getMenuElementsSize(); i++) {
            MenuElement row = menu.getMenuElement(i);
            if (!row.getText().startsWith(CAPTIONS[4])) continue;
            checkRow(row);
            checkPair(2, row.getWidth(), civil, military);
            return;
        }
        throw new AssertionError("factory chart missing");
    }

    static void switches(SliderMenu original) throws Exception {
        SliderMenu other = open(1);
        checkRow(other.getMenuElement(0));
        checkFlag(CFG.game.getCiv(1));
        int names = 0;
        for (int i = 1; i < other.getMenuElementsSize(); i++) {
            MenuElement row = other.getMenuElement(i);
            checkRow(row);
            String text = row.getText();
            assert !text.contains("高速电气铁路") && !text.contains("北湾港") && !text.contains("赤松岭");
            String title = text.contains(NAMES[1]) ? NAMES[1] : text.contains(LONG_TITLE) ? LONG_TITLE : null;
            if (title != null) {
                boolean visible = false;
                for (Mark label : labels) if (label.text.startsWith(title.substring(0, 2))) visible = true;
                assert visible : "long name lost: " + text;
                names++;
            }
        }
        assert names == 3 : "missing names: " + names;
        factories(other, 200, 1000);
        SliderMenu noData = open(2);
        for (int i = 0; i < noData.getMenuElementsSize(); i++) {
            checkRow(noData.getMenuElement(i));
            for (Mark m : images) assert m.rgba != TRACK;
        }
        SliderMenu limits = open(3);
        int[] edges = {0, 1, 999, -1, -1};
        int item = 0;
        for (int i = 0; i < limits.getMenuElementsSize(); i++) {
            MenuElement row = limits.getMenuElement(i);
            checkRow(row);
            if (item < EQUIPMENT.length && row.getText().startsWith(EQUIPMENT[item]))
                bar(0, row.getWidth(), edges[item++], FILLS[1], row.getText());
        }
        assert item == 5;
        SliderMenu none = open(0);
        assert none.getMenuElementsSize() == 1 && !none.getScrollableY();
        assert none.getMenuElement(0).getText().contains("请先在地图上选择国家");
        checkRow(none.getMenuElement(0));
        none.updateMenuElements_IsInView_XY();
        assert none.getMenuElement(0).getIsInView() : "selection prompt was culled";
        begin();
        none.drawMenuElements(batch, 0, 0, false);
        checkState();
        assert labels.size() == 1 && labels.get(0).text.contains("选择国家") : "invisible selection prompt";
        control(1, 4);
        factories(open(4), 500, 813);
        factories(original, 800, 625); // The existing snapshot remains immutable.
        control(1, 1);
        factories(open(4), 800, 625);
    }

    static BufferedImage canvas(int width, int height) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return img;
    }

    // Draw a single full-height chrome behind the original rows, using their
    // native coordinates. No viewport resizes, stitched clips or world updates.
    static void full(File dir, SliderMenu menu, int height) throws Exception {
        BufferedImage img = canvas(menu.getWidth(), height);
        // SliderMenu.setHeight normally clamps to the actual game screen.
        SliderMenu frame = new SliderMenu() {
            protected int getWidth() { return menu.getWidth(); }
            protected int getHeight() { return height; }
        };
        GameUiPolish399s9.drawFlagBotLeftChrome(frame, batch, -frame.getPosX(), -frame.getPosY());
        begin();
        int end = 0;
        for (int i = 0; i < menu.getMenuElementsSize(); i++) {
            MenuElement row = menu.getMenuElement(i);
            assert row.getPosY() == end;
            row.draw(batch, 0, 0, false, true);
            checkState();
            end += row.getHeight();
        }
        assert end == height;
        checkLabels(0, menu.getWidth());
        g.dispose();
        ImageIO.write(img, "png", new File(dir, "1440-full.png"));
        System.out.println("1440-full.png panel=" + menu.getWidth() + "x" + height
                + " rows=" + menu.getMenuElementsSize());
    }

    static void render(File dir, int[] geometry) throws Exception {
        CFG.GAME_WIDTH = geometry[0];
        CFG.GAME_HEIGHT = geometry[1];
        CFG.TEXT_HEIGHT = geometry[2];
        CFG.PADDING = geometry[3];
        CFG.BUTTON_HEIGHT = 2 * CFG.TEXT_HEIGHT + CFG.PADDING;
        font = new Font("Noto Sans CJK SC", Font.PLAIN, CFG.TEXT_HEIGHT);
        assert font.canDisplayUpTo("海岬共和国") == -1 : "install Noto Sans CJK SC";
        g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        // Keep an unrelated civilization view ID throughout spectator selection.
        Menu_InGame_CivilizationView.iCivID = 3;
        SliderMenu menu = open(4);
        int count = menu.getMenuElementsSize();
        assert count > 30 : "row count " + count;
        checkRows(menu);
        switches(menu);
        MenuElement last = menu.getMenuElement(count - 1);
        int travel = last.getPosY() + last.getHeight() - menu.getHeight();
        assert travel > 0 && menu.getScrollableY();
        g.dispose();
        if (CFG.GAME_WIDTH == 1440) full(dir, menu, travel + menu.getHeight());
        for (int n = 0; n < 3; n++) {
            BufferedImage img = canvas(menu.getWidth(), menu.getHeight());
            g.translate(-menu.getPosX(), -menu.getPosY());
            int offset = travel * n / 2;
            menu.setMenuPosYNow399s9(menu.getPosY() - offset);
            menu.updateMenuElements_IsInView_XY();
            assert menu.getMenuPosY() == menu.getPosY() - offset;
            if (n == 0) assert menu.getMenuElement(0).getIsInView();
            if (n == 2) assert last.getIsInView();
            GameUiPolish399s9.drawFlagBotLeftChrome(menu, batch, 0, 0);
            // Isolate chart state from the existing frame's packed-colour restore.
            begin();
            menu.drawMenuElements(batch, 0, 0, false);
            checkState();
            checkLabels(menu.getPosX(), menu.getWidth());
            int bars = 0;
            for (Mark image : images) if (image.rgba == TRACK || image.rgba == PARTY[0] || image.rgba == 0xE2AB86FF) bars++;
            if (n == 0) assert bars > 0 : "no opening chart";
            String name = CFG.GAME_WIDTH + "-" + n + ".png";
            System.out.println(name + " panel=" + menu.getWidth() + "x" + menu.getHeight()
                    + " offset=" + offset + " labels=" + labels.size() + " tracks=" + bars);
            ImageIO.write(img, "png", new File(dir, name));

            failText = true;
            try {
                menu.drawMenuElements(batch, 0, 0, false);
                throw new AssertionError("text fault did not propagate");
            } catch (UnsupportedOperationException expected) {
                assert "text".equals(expected.getMessage());
                checkState();
            } finally {
                failText = false;
            }
            g.dispose();
        }
    }

    public static void main(String[] args) throws Exception {
        setup();
        for (int[] geometry : new int[][]{{1440,776,23,7}, {720,360,16,4}, {480,270,21,4},
                {2400,1080,34,10}, {1024,600,20,6}}) render(new File(args[0]), geometry);
        System.out.println("PASS selection, control transfers, missing data, domestic and military charts, flags, labels and render state");
    }
}
