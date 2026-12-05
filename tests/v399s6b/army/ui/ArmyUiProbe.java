package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import sun.misc.Unsafe;

/**
 * v400 军队调拨整屏面板界面回归（JVM 离线，ArmyDesk400 / ArmyData400 / ArmyLayout400 / ArmyView400 / Army400 以及它碰到的规则类都是候选 DEX 里的真实类，
 * 世界对象用真实类搭；只有图形、屏幕尺寸、贸易面板、命令台离开流程是替身）：
 *  1. 四种屏幕下池 / 集团军 / 将领三种视图的所有可点区域不小于 48 dp、互不重叠、按钮与条目净距不小于 8 dp、不出安全区；放不下时 openPool 返回 false；
 *  2. 与外交、法律、贸易面板互斥；命令台打开时 openPool / openCreate 返回 false，openFromDesk 先离开命令台；
 *  3. 打开时触控、滚轮、返回键全部被拦截，返回键关闭；回合、国家、存档对象变化或屏幕变小后关闭；
 *  4. 勾选多个师调入、全部调入只补到上限、超编调入两次确认并显示预览、3 秒过期、点别处取消、SLOT_MS 防连点；
 *  5. 解散两次确认、任命将领的价格确认与扣点、卸任；
 *  6. 80 个师时滚动与拖动；缓存键不变时绘制与命中不重新取数，写入后只取数一次。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class ArmyUiProbe {
    private static final String PACKAGE = ArmyUiProbe.class.getPackageName() + ".";
    private static final SpriteBatch BATCH = new SpriteBatch();
    private static final int ME = 1;
    private static final int TURN = 100;
    static final int[][] SCREENS = {{1280, 720, 200, 0, 0}, {1920, 1080, 263, 0, 0}, {2400, 1080, 275, 0, 0},
            {2340, 1080, 300, 132, 66}, {1920, 1080, 275, 0, 0}, {2400, 1080, 300, 0, 0}, {2656, 1220, 275, 150, 0}, {2656, 1220, 300, 150, 0}};
    private static int checks;

    private static final class DataFiles implements Files {
        final Map<String, String> internal = new HashMap<>();

        DataFiles(Path assets) throws Exception {
            for (String name : List.of("generals.json", "formation_rules.json")) {
                internal.put("frontline/" + name, java.nio.file.Files.readString(assets.resolve("frontline").resolve(name)));
            }
        }

        @Override
        public FileHandle getFileHandle(String path, FileType type) {
            Map<String, String> contents = type == FileType.Internal ? internal : Map.of();
            return new FileHandle(path, type) {
                @Override public boolean exists() { return contents.containsKey(path); }
                @Override public long lastModified() { return 0; }
                @Override public long length() { return contents.getOrDefault(path, "").length(); }

                @Override
                public String readString(String charset) {
                    if (!exists()) throw new IllegalArgumentException(path);
                    return contents.get(path);
                }
            };
        }

        @Override public FileHandle classpath(String path) { return getFileHandle(path, FileType.Classpath); }
        @Override public FileHandle internal(String path) { return getFileHandle(path, FileType.Internal); }
        @Override public FileHandle external(String path) { return getFileHandle(path, FileType.External); }
        @Override public FileHandle absolute(String path) { return getFileHandle(path, FileType.Absolute); }
        @Override public FileHandle local(String path) { return getFileHandle(path, FileType.Local); }
        @Override public String getExternalStoragePath() { return ""; }
        @Override public boolean isExternalStorageAvailable() { return true; }
        @Override public String getLocalStoragePath() { return ""; }
        @Override public boolean isLocalStorageAvailable() { return true; }
    }

    private static void expect(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static void eq(Object expected, Object actual, String message) {
        checks++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + "：期望 " + expected + "，实际 " + actual);
        }
    }

    // ------------------------------------------------------------------ 反射

    private static Field field(Class<?> owner, String name) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static <T> T allocate(Class<T> owner) throws Exception {
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        return owner.cast(unsafe.allocateInstance(owner));
    }

    private static Object construct(Class<?> owner) throws Exception {
        Constructor<?> c = owner.getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }

    // ------------------------------------------------------------------ 世界（真实类）

    private static DivisionModel.State st;
    private static long nextDiv;
    private static final int SEA = 8;

    private static void screen(int w, int h, float density, int left, int top) {
        CFG.GAME_WIDTH = w;
        CFG.GAME_HEIGHT = h;
        CFG.DENSITY = density;
        CFG.TEXT_HEIGHT = Math.round(14 * density);
        CFG.PADDING = Math.round(2.5f * density);
        AoCGame.LEFT = left;
        AoCGame.RIGHT = left / 2;
        AoCGame.TOP = top;
        AoCGame.BOTTOM = top / 2;
    }

    private static Civilization civilization(int id) throws Exception {
        Civilization civ = allocate(Civilization.class);
        Save_Civ_GameData data = new Save_Civ_GameData();
        data.sCivTag = id == ME ? "ger" : "ui_" + id;
        field(Civilization.class, "civGameData").set(civ, data);
        field(Civilization.class, "iCivID").setInt(civ, id);
        field(Civilization.class, "lProvinces").set(civ, new ArrayList<Integer>());
        return civ;
    }

    private static Province province(int index) throws Exception {
        Province p = allocate(Province.class);
        field(Province.class, "seaProvince").setBoolean(p, index == SEA);
        Save_Provinces_GameData d = new Save_Provinces_GameData();
        d.wastelandLevel = -1;
        field(Province.class, "saveProvinceData").set(p, d);
        return p;
    }

    private static void world() throws Exception {
        ArmyDesk400.dispose();
        DipDesk400.dispose();
        LawDesk400.dispose();
        TradeDesk400.open = false;
        TradeDesk400.onClose = null;
        TradeDesk400.closes = 0;
        SlotStrip.leaves = 0;
        HudInput399s.cancels = 0;
        ArmyDesk.panel = null;
        ArmyDesk.slot = 0L;
        ((Set<Long>) field(ArmyDesk.class, "picks").get(null)).clear();
        Army378.detail = 0L;
        List<Civilization> civs = new ArrayList<>();
        for (int id = 0; id <= 3; id++) civs.add(civilization(id));
        Game game = allocate(Game.class);
        field(Game.class, "lCivs").set(game, civs);
        field(Game.class, "iCivsSize").setInt(game, civs.size());
        List<Province> provinces = new ArrayList<>();
        for (int i = 0; i < 10; i++) provinces.add(province(i));
        field(Game.class, "lProvinces").set(game, provinces);
        field(Game.class, "iProvincesSize").setInt(game, provinces.size());
        Player player = allocate(Player.class);
        Save_Player_GameData saved = new Save_Player_GameData();
        saved.iCivID = ME;
        field(Player.class, "savePlayer").set(player, saved);
        field(Game.class, "lPlayers").set(game, new ArrayList<>(List.of(player)));
        CFG.game = game;
        CFG.map = allocate(AoCMap.class);
        field(AoCMap.class, "sMAP_TAGS").set(CFG.map, List.of("Earth"));
        CFG.PLAYER_TURNID = 0;
        CFG.SPECTATOR_MODE = false;
        FrontRoster.player = ME;
        Game_Action action = allocate(Game_Action.class);
        Class<?> states = Class.forName(PACKAGE + "Game_Action$TurnStates");
        field(Game_Action.class, "activeTurnAction").set(action, field(states, "INPUT_ORDERS").get(null));
        CFG.gameAction = action;
        Game_Calendar.TURN_ID = TURN;
        field(DivisionRuntime.class, "game").set(null, game);
        st = (DivisionModel.State) construct(DivisionModel.State.class);
        civs.get(ME).civGameData.divisionState = st;
        FieldTouch.notes.clear();
        Army400.done = "";
        nextDiv = 100;
        Generals.HIRED.clear();
        PoliticalPower.set(ME, 100000);
        Generals.CATALOG.clear();
        Generals.BY_ID.clear();
        CatalogFilesAuthority.loadGenerals(Gdx.files.internal("frontline/generals.json").readString("UTF-8"));
        Generals.loaded = true;
        field(Class.forName(PACKAGE + "ScenarioCatalogs399s"), "generalScope").set(null, ScenarioRules399s.scope());
        Generals.resetSession();
        ArmySlots.sync(st);
        screen(2400, 1080, 2.75f, 0, 0);
    }

    private static DivisionModel.Template template;

    private static long div(int province, int men) throws Exception {
        DivisionModel.Division d = (DivisionModel.Division) construct(DivisionModel.Division.class);
        d.id = nextDiv++;
        d.name = "第" + d.id + "师";
        d.men = men;
        d.province = province;
        if (template == null) {
            template = (DivisionModel.Template) construct(DivisionModel.Template.class);
            template.name = "步兵师";
        }
        d.template = template;
        st.divisions.add(d);
        return d.id;
    }

    /** 往集团军 slot（0 为未编池）放 n 个师。 */
    private static List<Long> fill(long slot, int n) throws Exception {
        List<Long> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            long id = div(1 + i % 5, 10000);
            if (slot != 0) st.armyMembers.put(Long.valueOf(id), Long.valueOf(slot));
            out.add(Long.valueOf(id));
        }
        ArmySlots.changed(st);
        return out;
    }

    private static long army() {
        return Create379a.empty(st);
    }

    // ------------------------------------------------------------------ 触控

    private static DipLayout400.Hot hot(int id, int arg) {
        for (DipLayout400.Hot h : ArmyDesk400.layout().hots) if (h.id == id && h.arg == arg) return h;
        return null;
    }

    private static DipLayout400.Hot opHot(int code) {
        for (int i = 0; i < ArmyDesk400.ops.size(); i++) {
            if (ArmyDesk400.ops.get(i).code == code) return hot(ArmyLayout400.HOT_OP, i);
        }
        for (int i = 0; i < ArmyDesk400.acts.size(); i++) {
            if (ArmyDesk400.acts.get(i).code == code) return hot(ArmyLayout400.HOT_ACT, i);
        }
        return null;
    }

    private static void tap(DipLayout400.Hot h) {
        expect(h != null, "找不到要点的区域");
        int x = h.x + h.w / 2;
        int y = h.y + h.h / 2;
        ArmyDesk400.draw(BATCH);
        ArmyDesk400.down(x, y, 0, 0);
        ArmyDesk400.up(x, y, 0, 0);
    }

    private static void tapOp(int code) {
        DipLayout400.Hot h = opHot(code);
        expect(h != null, "找不到按钮 code=" + code + " ops=" + labels(ArmyDesk400.ops));
        tap(h);
    }

    private static String labels(List<ArmyData400.Op> list) {
        StringBuilder sb = new StringBuilder();
        for (ArmyData400.Op o : list) sb.append(o.label).append('|');
        return sb.toString();
    }

    private static ArmyData400.Op op(int code) {
        for (ArmyData400.Op o : ArmyDesk400.ops) if (o.code == code) return o;
        for (ArmyData400.Op o : ArmyDesk400.acts) if (o.code == code) return o;
        return null;
    }

    private static void age(String name, long ms) throws Exception {
        Field f = field(ArmyDesk400.class, name);
        f.setLong(null, f.getLong(null) - ms);
    }

    private static void entryFor(long slot) {
        for (int i = 0; i < ArmyDesk400.entries.size(); i++) {
            ArmyData400.Entry e = ArmyDesk400.entries.get(i);
            if (e.kind == ArmyData400.ENTRY_ARMY && e.slot == slot) {
                tap(hot(ArmyLayout400.HOT_ENTRY, i));
                return;
            }
        }
        throw new AssertionError("左栏没有集团军 " + slot);
    }

    private static void rowsFor(int divisions) {
        int n = 0;
        for (int i = 0; i < ArmyDesk400.rows.size(); i++) {
            ArmyData400.Row r = ArmyDesk400.rows.get(i);
            if (r.kind == ArmyData400.ROW_DIV && r.usable && n < divisions) {
                DipLayout400.Hot h = hot(ArmyLayout400.HOT_ROW, i);
                expect(h != null, "师行 " + i + " 在屏幕上");
                tap(h);
                n++;
            }
        }
        eq(divisions, n, "点选的师行数");
    }

    private static int rowsKind(int kind) {
        int n = 0;
        for (ArmyData400.Row r : ArmyDesk400.rows) if (r.kind == kind) n++;
        return n;
    }

    // ------------------------------------------------------------------ 1. 布局

    private static void geometry(String tag) {
        ArmyLayout400.Layout l = ArmyDesk400.layout();
        List<DipLayout400.Hot> hots = l.hots;
        expect(!hots.isEmpty(), tag + " 有可点区域");
        expect(l.statsW <= 0 || ArmyView400.statsFit(ArmyDesk400.stats(), l.statsW).length() > 0 || CFG.frontTextWidth("未编 9") > l.statsW, tag + " 统计文字整段显示或整段隐藏");
        for (DipLayout400.Hot h : hots) {
            String t = tag + " 区域 id=" + h.id + " arg=" + h.arg;
            expect(h.w >= l.dp48 && h.h >= l.dp48, t + " 不小于 48dp：" + h.w + "x" + h.h + " 阈值 " + l.dp48);
            expect(h.x >= l.x0 && h.y >= l.y0 && h.x + h.w <= l.x1 && h.y + h.h <= l.y1, t + " 不出安全区");
            if (h.id == ArmyLayout400.HOT_ACT || h.id == ArmyLayout400.HOT_OP) {
                List<ArmyData400.Op> list = h.id == ArmyLayout400.HOT_ACT ? ArmyDesk400.acts : ArmyDesk400.ops;
                ArmyData400.Op o = list.get(h.arg);
                expect(CFG.frontTextWidth(o.label) <= h.w - 4, t + " 按钮文字不被截断：" + o.label + " " + CFG.frontTextWidth(o.label) + ">" + (h.w - 4));
            }
        }
        for (int i = 0; i < hots.size(); i++) {
            for (int j = i + 1; j < hots.size(); j++) {
                DipLayout400.Hot a = hots.get(i);
                DipLayout400.Hot b = hots.get(j);
                int gx = Math.max(b.x - (a.x + a.w), a.x - (b.x + b.w));
                int gy = Math.max(b.y - (a.y + a.h), a.y - (b.y + b.h));
                int gap = Math.max(gx, gy);
                String t = tag + " 区域 (" + a.id + "," + a.arg + ") 与 (" + b.id + "," + b.arg + ")";
                expect(gap >= 0, t + " 不重叠");
                boolean rows = a.id == ArmyLayout400.HOT_ROW && b.id == ArmyLayout400.HOT_ROW;
                if (!rows) expect(gap >= l.dp8, t + " 净距不小于 8dp：" + gap);
            }
        }
    }

    private static int opened_count;

    private static void layoutScreens() throws Exception {
        for (int[] s : SCREENS) {
            world();
            screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
            long a = army();
            long b = army();
            fill(a, 12);
            fill(b, 3);
            fill(0, 9);
            String tag = s[0] + "x" + s[1];
            tag = tag + "@" + s[2] / 100f;
            boolean fits = ArmyDesk400.fits(ArmyData400.build(ME), ArmyDesk400.params());
            boolean opened = ArmyDesk400.openPool();
            eq(fits, opened, tag + " 能否打开与 fits 一致");
            expect(opened, tag + " 必须能打开面板");
            opened_count++;
            ArmyDesk400.draw(BATCH);
            ArmyLayout400.Layout pl = ArmyDesk400.layout();
            expect(pl.visibleRows >= 3 && pl.visibleEntries >= 2, tag + " 池视图行数不足 rows=" + pl.visibleRows + " entries=" + pl.visibleEntries);
            System.out.println("屏幕 " + tag + " 池视图 师行 " + pl.visibleRows + " 左栏集团军条目 " + pl.visibleEntries + "（外加未编师、新建两个固定行）");
            geometry(tag + " 池视图");
            entryFor(a);
            ArmyDesk400.draw(BATCH);
            geometry(tag + " 集团军视图");
            ArmyLayout400.Layout al = ArmyDesk400.layout();
            expect(al.visibleRows >= 3 && al.visibleEntries >= 2, tag + " 集团军视图行数不足 rows=" + al.visibleRows);
            System.out.println("          集团军视图 师行 " + al.visibleRows + " 左栏条目 " + al.visibleEntries);
            rowsFor(2);
            tapOp(ArmyData400.ACT_APPOINT);
            ArmyDesk400.draw(BATCH);
            geometry(tag + " 将领视图");
            ArmyLayout400.Layout gl = ArmyDesk400.layout();
            expect(gl.visibleRows >= 3 && gl.visibleEntries >= 2, tag + " 将领视图行数不足 rows=" + gl.visibleRows);
            System.out.println("          将领视图 师行 " + gl.visibleRows + " 左栏条目 " + gl.visibleEntries);
            expect(rowsKind(ArmyData400.ROW_GENERAL) >= 2, tag + " 将领视图有候选将领行");
            tapOp(ArmyData400.ACT_BACK);
            ArmyDesk400.close();
        }
        expect(opened_count == SCREENS.length, "全部参考屏幕都能打开面板：" + opened_count);
        // 屏幕放不下：回落旧行为
        world();
        screen(480, 270, 1.0f, 0, 0);
        fill(0, 3);
        army();
        expect(!ArmyDesk400.openPool(), "太小的屏幕 openPool 返回 false");
        expect(!ArmyDesk400.open, "太小的屏幕面板没有打开");
        expect(!ArmyDesk400.openCreate(), "太小的屏幕 openCreate 返回 false");
    }

    // ------------------------------------------------------------------ 2. 互斥与入口

    private static void exclusion() throws Exception {
        world();
        army();
        fill(0, 3);
        // 贸易面板打开时，Army 打开会先关它
        TradeDesk400.open = true;
        expect(ArmyDesk400.openPool(), "贸易面板打开时仍能打开军队面板");
        expect(!TradeDesk400.open && TradeDesk400.closes == 1, "打开军队面板先关闭贸易面板");
        // 反向：别的整屏面板打开前调 exclusive 会关掉军队面板
        ArmyDesk400.exclusive();
        expect(!ArmyDesk400.open, "ArmyDesk400.exclusive 关闭军队面板");
        // 外交与法律面板：它们的 open 标志置位时，军队面板打开会关掉它们（真实 exclusive）
        for (String name : List.of("DipDesk400", "LawDesk400")) {
            Class<?> c = Class.forName(PACKAGE + name);
            Field open = field(c, "open");
            open.setBoolean(null, true);
            try {
                expect(ArmyDesk400.openPool(), name + " 打开时仍能打开军队面板");
                expect(!open.getBoolean(null), "打开军队面板先关闭 " + name);
            } catch (RuntimeException | LinkageError error) {
                throw new AssertionError(name + " 的 exclusive 抛出：" + error, error);
            } finally {
                open.setBoolean(null, false);
                ArmyDesk400.close();
            }
        }
        // 命令台打开时：openPool / openCreate 返回 false，保持旧行为；openFromDesk 先离开命令台
        ArmyDesk.panel = allocate(DivisionUi.Panel.class);
        expect(!ArmyDesk400.openPool(), "命令台打开时 openPool 返回 false");
        expect(!ArmyDesk400.openCreate(), "命令台打开时 openCreate 返回 false");
        expect(!ArmyDesk400.open, "命令台打开时面板不打开");
        expect(!ArmyDesk400.show(0L, false), "命令台打开时 show 返回 false");
        long a = Army400.armies(st).get(0);
        ArmyDesk.slot = a;
        ArmyDesk400.openFromDesk(ArmyDesk.slot);
        expect(SlotStrip.leaves == 1 && ArmyDesk.panel == null, "openFromDesk 先离开命令台");
        expect(ArmyDesk400.open && ArmyDesk400.selected == a, "openFromDesk 定位到命令台当前的集团军");
        ArmyDesk400.close();
        // 命令台菜单与详情卡入口
        ArmyDesk.panel = allocate(DivisionUi.Panel.class);
        ArmyDesk.slot = a;
        Army378.detail = 0L;
        ArmyDesk400.desk().run();
        expect(ArmyDesk400.open && !(ArmyDesk.panel != null), "命令台菜单回调打开面板并离开命令台");
        ArmyDesk400.close();
        ArmyDesk.panel = allocate(DivisionUi.Panel.class);
        Army378.detail = a;
        ArmyDesk400.openFromDetail();
        expect(ArmyDesk400.open && ArmyDesk400.selected == a, "详情卡入口定位到详情的集团军");
        eq(0L, Army378.detail, "面板打开后关闭详情卡");
        ArmyDesk400.close();
        // 命令台打开且屏幕放不下：命令台保持原样，只提示
        ArmyDesk.panel = allocate(DivisionUi.Panel.class);
        screen(480, 270, 1.0f, 0, 0);
        int leaves = SlotStrip.leaves;
        FieldTouch.notes.clear();
        ArmyDesk400.openFromDesk(a);
        expect(ArmyDesk.panel != null && SlotStrip.leaves == leaves && !ArmyDesk400.open, "放不下时命令台保持原样");
        expect(FieldTouch.last() != null && FieldTouch.last().contains("屏幕空间不足"), "放不下时给出提示");
        ArmyDesk.panel = null;
        // 新建入口聚焦
        screen(2400, 1080, 2.75f, 0, 0);
        expect(ArmyDesk400.openCreate(), "openCreate 打开");
        expect(ArmyDesk400.focusNew && ArmyDesk400.selected == Army400.POOL, "openCreate 聚焦新建");
        expect(ArmyDesk400.liveNotice() != null, "openCreate 给出新建提示");
        ArmyDesk400.close();
    }

    // ------------------------------------------------------------------ 3. 输入拦截与关闭

    private static void input() throws Exception {
        world();
        army();
        fill(0, 3);
        expect(!ArmyDesk400.down(10, 10, 0, 0) && !ArmyDesk400.up(10, 10, 0, 0), "面板关闭时不拦截触控");
        expect(!ArmyDesk400.scrolled(1f) && !ArmyDesk400.keyDown(30) && !ArmyDesk400.keyUp(30), "面板关闭时不拦截滚轮与按键");
        int cancels = HudInput399s.cancels;
        expect(ArmyDesk400.openPool(), "打开");
        expect(HudInput399s.cancels == cancels + 1, "打开后清一次地图手势");
        expect(ArmyDesk400.down(5, 5, 0, 0) && ArmyDesk400.move(6, 6, 0) && ArmyDesk400.up(5, 5, 0, 0), "打开时拦截触控（含面板外的点）");
        expect(ArmyDesk400.down(5, 5, 1, 0) && ArmyDesk400.up(5, 5, 1, 0), "第二指也被拦截");
        expect(ArmyDesk400.down(5, 5, 0, 1) && ArmyDesk400.up(5, 5, 0, 1), "鼠标右键也被拦截");
        expect(ArmyDesk400.scrolled(1f) && ArmyDesk400.scrolled(-1f), "打开时拦截滚轮");
        expect(ArmyDesk400.keyDown(30) && ArmyDesk400.keyUp(30), "打开时拦截普通按键");
        expect(!ArmyDesk400.keyDown(24) && !ArmyDesk400.keyUp(25), "音量键放行给系统");
        expect(ArmyDesk400.open, "拦截后面板仍打开");
        expect(ArmyDesk400.keyDown(ArmyDesk400.KEY_BACK), "返回键按下被拦截");
        expect(ArmyDesk400.keyUp(ArmyDesk400.KEY_BACK) && !ArmyDesk400.open, "返回键抬起关闭面板");
        // 面板打开时按下、关闭后才抬起：抬起仍被吞掉
        expect(ArmyDesk400.openPool(), "再次打开");
        ArmyDesk400.down(5, 5, 0, 0);
        ArmyDesk400.close();
        expect(ArmyDesk400.up(5, 5, 0, 0), "关闭后抬起仍被吞掉一次");
        expect(!ArmyDesk400.up(5, 5, 0, 0), "只吞一次");
        // 点关闭按钮
        expect(ArmyDesk400.openPool(), "再次打开");
        ArmyDesk400.draw(BATCH);
        tap(hot(ArmyLayout400.HOT_CLOSE, 0));
        expect(!ArmyDesk400.open, "点关闭按钮关闭面板");
        // 回合变化：下次绘制关闭
        expect(ArmyDesk400.openPool(), "再次打开");
        Game_Calendar.TURN_ID++;
        ArmyDesk400.draw(BATCH);
        expect(!ArmyDesk400.open, "回合变化后关闭");
        Game_Calendar.TURN_ID = TURN;
        // 本国变化
        expect(ArmyDesk400.openPool(), "再次打开");
        FrontRoster.player = 2;
        ArmyDesk400.draw(BATCH);
        expect(!ArmyDesk400.open, "本国变化后关闭");
        FrontRoster.player = ME;
        // 存档对象变化
        expect(ArmyDesk400.openPool(), "再次打开");
        Object old = CFG.game;
        CFG.game = allocate(Game.class);
        ArmyDesk400.draw(BATCH);
        expect(!ArmyDesk400.open, "存档对象变化后关闭");
        CFG.game = (Game) old;
        // 命令台被打开：关闭
        expect(ArmyDesk400.openPool(), "再次打开");
        ArmyDesk.panel = allocate(DivisionUi.Panel.class);
        ArmyDesk400.draw(BATCH);
        expect(!ArmyDesk400.open, "命令台打开后军队面板关闭");
        ArmyDesk.panel = null;
        // 屏幕变小：关闭并提示
        expect(ArmyDesk400.openPool(), "再次打开");
        screen(480, 270, 1.0f, 0, 0);
        FieldTouch.notes.clear();
        ArmyDesk400.draw(BATCH);
        expect(!ArmyDesk400.open && FieldTouch.last() != null && FieldTouch.last().contains("屏幕空间不足"), "屏幕变小后关闭并提示");
        screen(2400, 1080, 2.75f, 0, 0);
        // 观战：能看，写入被拒
        CFG.SPECTATOR_MODE = true;
        expect(ArmyDesk400.openPool(), "观战时能打开查看");
        ArmyDesk400.draw(BATCH);
        expect(!op(ArmyData400.OP_MOVE).enabled || ArmyDesk400.ops.isEmpty(), "观战时调入按钮不可用");
        ArmyDesk400.close();
        CFG.SPECTATOR_MODE = false;
    }

    // ------------------------------------------------------------------ 4. 调入、超编

    private static int count(long slot) {
        return Army400.count(st, slot);
    }

    private static void moving() throws Exception {
        world();
        int limit = Army400.limit();
        long a = army();
        long b = army();
        fill(a, limit - 3);
        List<Long> pool = fill(0, 10);
        expect(ArmyDesk400.openPool(), "打开");
        ArmyDesk400.draw(BATCH);
        eq(10, rowsKind(ArmyData400.ROW_DIV), "池里 10 个师行");
        // 没选目标：调入已选不可用，点它只给原因
        ArmyData400.Op move = op(ArmyData400.OP_MOVE);
        expect(!move.enabled && move.reason != null, "没选目标时调入已选不可用");
        tapOp(ArmyData400.OP_MOVE);
        expect(ArmyDesk400.liveNotice() != null, "点不可用按钮给出原因");
        eq(0, count(b), "不可用按钮不写入");
        // 选目标：点目标按钮轮换，直到目标是 a
        for (int i = 0; i < 4 && ArmyDesk400.target != a; i++) tapOp(ArmyData400.OP_TARGET);
        eq(a, ArmyDesk400.target, "目标轮换到 A");
        // 勾选 2 个师：调入已选 -> 立即执行（不超编）
        rowsFor(2);
        eq(2, ArmyDesk400.checked.size(), "勾选 2 个师");
        tapOp(ArmyData400.OP_MOVE);
        eq(limit - 1, count(a), "调入已选 2 个师");
        eq(8, Army400.pool(ME).size(), "池剩 8 个师");
        expect(Army400.done.startsWith("已编入 "), "写入提示：" + Army400.done);
        expect(ArmyDesk400.checked.isEmpty(), "写入后清掉已调入的勾选");
        // SLOT_MS：同一位置 0.7 秒内再点被忽略
        rowsFor(1);
        DipLayout400.Hot h = opHot(ArmyData400.OP_MOVE);
        tap(h);
        eq(limit - 1, count(a), "防连点：0.7 秒内同位置再点忽略");
        age("slotAt", ArmyDesk400.SLOT_MS + 1);
        tapOp(ArmyData400.OP_MOVE);
        eq(limit, count(a), "过了 SLOT_MS 可以再点");
        // 全部调入：只补到上限（此时已满编，不可用）
        ArmyData400.Op all = op(ArmyData400.OP_ALL);
        expect(!all.enabled && all.reason != null && all.reason.contains("超编调入"), "满编时全部调入不可用并指向超编调入：" + all.reason);
        // 换 B：全部调入到 B（B 空，limit 大于池里剩余师数时全调入；否则只补到上限）
        for (int i = 0; i < 4 && ArmyDesk400.target != b; i++) tapOp(ArmyData400.OP_TARGET);
        eq(b, ArmyDesk400.target, "目标轮换到 B");
        int rest = Army400.pool(ME).size();
        age("slotAt", 5000L);
        tapOp(ArmyData400.OP_ALL);
        eq(Math.min(limit, rest), count(b), "全部调入补到上限但不超编");
        // 超编调入：A 已满编，池里还有师
        int left = Army400.pool(ME).size();
        if (left > 0) {
            for (int i = 0; i < 4 && ArmyDesk400.target != a; i++) tapOp(ArmyData400.OP_TARGET);
            age("slotAt", 5000L);
            ArmyData400.Op over = op(ArmyData400.OP_OVER);
            expect(over.enabled && over.confirm != null, "满编目标的超编调入可用且要确认");
            expect(over.after != null && over.after.contains("编制 " + limit), "超编调入预览带编制：" + over.after);
            int before = count(a);
            tapOp(ArmyData400.OP_OVER);
            eq(before, count(a), "第一次点超编调入只进入确认态");
            expect(ArmyDesk400.confirming(op(ArmyData400.OP_OVER)), "进入确认态");
            // 点别处取消
            ArmyDesk400.draw(BATCH);
            ArmyLayout400.Layout l = ArmyDesk400.layout();
            ArmyDesk400.down(l.x0 + 1, l.y0 + 1, 0, 0);
            ArmyDesk400.up(l.x0 + 1, l.y0 + 1, 0, 0);
            expect(!ArmyDesk400.confirmLive(), "点别处取消确认");
            tapOp(ArmyData400.OP_OVER);
            age("confirmAt", 3001L);
            expect(!ArmyDesk400.confirmLive(), "3 秒后确认过期");
            tapOp(ArmyData400.OP_OVER);
            eq(before, count(a), "过期后再点只重新进入确认态");
            tapOp(ArmyData400.OP_OVER);
            expect(count(a) > before, "确认态内再点一次才写入：" + before + " -> " + count(a));
            expect(count(a) > limit, "超编后师数超过上限");
            expect(!Army400.status(count(a)).isEmpty(), "超编有状态文字");
        }
        eq(null, Army382Undo.token(), "无撤销令牌");
    }

    private static void disbandAndAppoint() throws Exception {
        world();
        long a = army();
        long b = army();
        List<Long> members = fill(a, 4);
        fill(b, 2);
        expect(ArmyDesk400.openPool(), "打开");
        entryFor(a);
        ArmyDesk400.draw(BATCH);
        // 解散：两次确认
        ArmyData400.Op disband = op(ArmyData400.ACT_DISBAND);
        expect(disband.enabled && disband.confirm != null, "解散需要确认");
        tapOp(ArmyData400.ACT_DISBAND);
        expect(st.armySlots.containsKey(Long.valueOf(a)), "第一次点解散只进入确认态");
        tapOp(ArmyData400.ACT_DISBAND);
        expect(!st.armySlots.containsKey(Long.valueOf(a)), "第二次点解散执行");
        eq(Army400.POOL, ArmyDesk400.selected, "解散后回到未编池");
        expect(Army400.pool(ME).containsAll(members), "师回到未编池");
        // 任命
        entryFor(b);
        age("slotAt", 5000L);
        tapOp(ArmyData400.ACT_APPOINT);
        expect(ArmyDesk400.generalsMode, "进入将领视图");
        int pp = PoliticalPower.get(ME);
        int gi = -1;
        for (int i = 0; i < ArmyDesk400.rows.size(); i++) {
            if (ArmyDesk400.rows.get(i).kind == ArmyData400.ROW_GENERAL && ArmyDesk400.rows.get(i).usable) {
                gi = i;
                break;
            }
        }
        expect(gi >= 0, "有可点的将领行");
        tap(hot(ArmyLayout400.HOT_ROW, gi));
        expect(ArmyDesk400.pickGeneral != null, "点选将领");
        Generals.General g = Generals.get(ArmyDesk400.pickGeneral);
        int price = Army400.appointPrice(ME, g);
        expect(price > 0, "首次聘用有价格");
        ArmyData400.Op appoint = op(ArmyData400.OP_APPOINT);
        expect(appoint.enabled && appoint.confirm != null && appoint.cost != null && appoint.cost.contains(Army400.pp(price)),
                "任命按钮显示价格并要确认：" + appoint.cost);
        tapOp(ArmyData400.OP_APPOINT);
        eq("", Army400.generalId(st, b), "第一次点任命只进入确认态");
        eq(pp, PoliticalPower.get(ME), "第一次点任命不扣点");
        tapOp(ArmyData400.OP_APPOINT);
        eq(g.id, Army400.generalId(st, b), "第二次点任命写入");
        eq(pp - price, PoliticalPower.get(ME), "首次聘用扣点 = 价格");
        expect(!ArmyDesk400.generalsMode, "任命后回到师列表");
        // 卸任
        age("slotAt", 5000L);
        tapOp(ArmyData400.ACT_APPOINT);
        age("slotAt", 5000L);
        tapOp(ArmyData400.ACT_UNAPPOINT);
        eq("", Army400.generalId(st, b), "卸任写入空串");
        eq(pp - price, PoliticalPower.get(ME), "卸任不退点");
        // 新建
        age("slotAt", 5000L);
        int armies = Army400.armies(st).size();
        ArmyDesk400.draw(BATCH);
        tap(hot(ArmyLayout400.HOT_ENTRY, ArmyLayout400.ARG_NEW));
        eq(armies + 1, Army400.armies(st).size(), "点新建多一个集团军");
        expect(FieldTouch.last() != null && FieldTouch.last().contains("可在右栏调入师团") && !FieldTouch.last().contains("框选"),
                "面板内新建用自己的提示覆盖旧提示：" + FieldTouch.last());
        expect(ArmyDesk400.liveNotice() != null && ArmyDesk400.liveNotice().contains("可在右栏调入师团"), "面板提示条同样显示");
        expect(ArmyDesk400.target != 0 && st.armySlots.containsKey(Long.valueOf(ArmyDesk400.target)), "新建的集团军成为调入目标");
        eq(null, Army382Undo.token(), "无撤销令牌");
    }

    // ------------------------------------------------------------------ 6. 滚动与缓存

    private static void scrolling() throws Exception {
        world();
        long a = army();
        fill(0, 80);
        expect(ArmyDesk400.openPool(), "打开");
        ArmyDesk400.draw(BATCH);
        eq(80, rowsKind(ArmyData400.ROW_DIV), "80 个师行");
        int max = ArmyDesk400.maxScroll();
        expect(max > 0, "80 个师需要滚动：maxScroll=" + max);
        ArmyLayout400.Layout l = ArmyDesk400.layout();
        expect(l.visibleRows > 0 && l.visibleRows < 80, "只显示一部分行：" + l.visibleRows);
        int last = -1;
        for (int i = 0; i < max + 20; i++) {
            ArmyDesk400.scrolled(1f);
            ArmyDesk400.draw(BATCH);
            expect(ArmyDesk400.rowScroll <= max, "滚轮不超过 maxScroll");
            expect(ArmyDesk400.rowScroll >= last, "向下滚动单调");
            last = ArmyDesk400.rowScroll;
        }
        eq(max, ArmyDesk400.rowScroll, "滚到底");
        // 最后一行可点
        l = ArmyDesk400.layout();
        DipLayout400.Hot lastRow = hot(ArmyLayout400.HOT_ROW, 79);
        expect(lastRow != null, "滚到底后最后一行在屏幕上");
        tap(lastRow);
        expect(ArmyDesk400.checked.contains(Long.valueOf(Army400.pool(ME).get(79))), "点中最后一行勾选了对应的师");
        for (int i = 0; i < max + 20; i++) ArmyDesk400.scrolled(-1f);
        eq(0, ArmyDesk400.rowScroll, "滚回顶");
        // 拖动滚动：向上拖 = 向下滚
        ArmyDesk400.draw(BATCH);
        l = ArmyDesk400.layout();
        int x = l.rightX + l.rightW / 2;
        int y = l.rowsY + l.rowsH - 10;
        ArmyDesk400.down(x, y, 0, 0);
        ArmyDesk400.move(x, y - (l.rowH + l.dp8) * 3 - 5, 0);
        ArmyDesk400.up(x, y - (l.rowH + l.dp8) * 3 - 5, 0, 0);
        expect(ArmyDesk400.rowScroll >= 2, "拖动滚动行表：" + ArmyDesk400.rowScroll);
        expect(ArmyDesk400.checked.size() == 1, "拖动不会勾选行");
        // 缓存键不变时不重新取数
        ArmyDesk400.draw(BATCH);
        int builds = ArmyDesk400.builds;
        for (int i = 0; i < 20; i++) {
            ArmyDesk400.draw(BATCH);
            ArmyDesk400.layout();
        }
        eq(builds, ArmyDesk400.builds, "数据没变时绘制不重新取数");
        // 外部改动成员表：下次绘制只重建一次
        Long first = Army400.pool(ME).get(0);
        st.armyMembers.put(first, Long.valueOf(a));
        ArmySlots.changed(st);
        ArmyDesk400.draw(BATCH);
        eq(builds + 1, ArmyDesk400.builds, "数据变化后只重建一次");
        ArmyDesk400.draw(BATCH);
        ArmyDesk400.draw(BATCH);
        eq(builds + 1, ArmyDesk400.builds, "重建后不再重复取数");
        eq(79, rowsKind(ArmyData400.ROW_DIV), "池里少了一个师行");
        // 勾选的师被别处调走：不会误调
        Long gone = Army400.pool(ME).get(1);
        ArmyDesk400.checked.add(gone);
        st.armyMembers.put(gone, Long.valueOf(a));
        ArmySlots.changed(st);
        ArmyDesk400.draw(BATCH);
        for (int i = 0; i < 4 && ArmyDesk400.target != a; i++) tapOp(ArmyData400.OP_TARGET);
        int before = count(a);
        ArmyDesk400.checked.clear();
        ArmyDesk400.checked.add(gone);
        tapOp(ArmyData400.OP_MOVE);
        eq(before, count(a), "已被别处调走的师不会再被调入");
    }

    public static void main(String[] args) throws Exception {
        Gdx.files = new DataFiles(Path.of(args[0]));
        layoutScreens();
        exclusion();
        input();
        moving();
        disbandAndAppoint();
        scrolling();
        System.out.println("PASS ArmyUiProbe " + checks + " 项断言");
    }
}
