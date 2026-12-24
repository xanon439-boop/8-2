package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * v400 外交整屏面板回归（JVM 离线，Dip345 / Dip400 / DipDesk400 等为候选 DEX 里的真实类，世界对象为替身）：
 *  1. 四种屏幕下所有可点区域不小于 48 dp、互不重叠、间距不小于 8 dp、不出安全区，放不下时面板拒绝打开；
 *  2. 武官、召回、禁运、解禁、支持政党：面板与 Dip345 旧回调（真实匿名类）的写入逐项一致；
 *  3. 保障独立、租借赠装备、志愿军、原材料贸易的判定与执行（含扣点、关系、集合写入、冷却）；
 *  4. 二次确认：第一次不执行、3 秒过期、点别处取消、拖动取消、重复点击只执行一次；
 *  5. 与贸易面板互斥，打开时触控、滚轮、返回键全部被拦截；
 *  6. 顶部 HUD“外交”页签直达面板（回到上次国家、放不下回落旧菜单）、头部紧张度与志愿军、“总览 ›”按钮。
 */
public final class DipProbe {
    private static final SpriteBatch BATCH = new SpriteBatch();

    private static void expect(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void eq(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) throw new AssertionError(message + "：期望 " + expected + "，实际 " + actual);
    }

    // ------------------------------------------------------------------ 夹具

    static void screen(int w, int h, float density, int left, int top) {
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

    /** 本国 1；2 邻国（和平）；3 邻国且在打仗（与 5 交战）；4 盟友；5 远国；6 附庸（未接触）；7 名字特别长。 */
    static void world() {
        DipDesk400.dispose();
        TradeDesk400.open = false;
        Game.WAR.clear();
        Game.ALLY.clear();
        Game.GUARANTEE.clear();
        Game.REL.clear();
        Game.met.clear();
        Game.setGuaranteeFails = false;
        TradeDesk400.failEnter = false;
        Equipment.failStock = false;
        DiplomaticIntel.fail = false;
        CFG.FOG_OF_WAR = 0;
        CFG.game = new Game();
        CFG.activeCiv = 3;
        FrontRoster.player = 1;
        Game_Calendar.TURN_ID = 100;
        Game.WAR.add(Game.key(3, 5));
        CFG.game.getCiv(3).war = true;
        CFG.game.getCiv(5).war = true;
        Game.ALLY.add(Game.key(1, 4));
        PoliticalPower.PP.clear();
        PoliticalPower.set(1, 1000);
        Equipment.STOCK.clear();
        Equipment.STOCK.put(10L, 10.0);
        Equipment.STOCK.put(11L, 5.0);
        Equipment.STOCK.put(13L, 3.0);
        Vol340.limit = 3;
        Vol340.roomValue = 2;
        Vol340.involved = false;
        Vol340.sent = 0;
        Vol340.recalled = 0;
        Vol340.abroadValue = 1;
        WorldTension.value = 42.4f;
        Vol340.calls.clear();
        Vol343.count = 1;
        Vol343.entered = 0;
        DivisionRuntime.STATES.clear();
        FieldTouch.notes.clear();
        DivisionTouch.ready = true;
        for (int id : new int[] {2, 3, 5}) CFG.game.getCiv(id).party = new PartyPolitics$State();
        Draw.clear();
    }

    static int row(String key) {
        for (int i = 0; i < DipDesk400.rows.size(); i++) if (DipDesk400.rows.get(i).key.equals(key)) return i;
        return -1;
    }

    static int btn(String key, int code) {
        int r = row(key);
        expect(r >= 0, "缺少行 " + key);
        List<DipData400.Btn> list = DipDesk400.rows.get(r).buttons;
        for (int i = 0; i < list.size(); i++) if (list.get(i).code == code) return i;
        throw new AssertionError("行 " + key + " 缺少按钮 " + code);
    }

    static DipData400.Btn button(String key, int code) {
        return DipDesk400.rows.get(row(key)).buttons.get(btn(key, code));
    }

    /** 模拟有意的第二下：确认态里连续两次点按之间让时间过去一点（快速连点的保护另有专门用例 doubleTap）。 */
    static void settle() {
        if (DipDesk400.confirmLive()) DipDesk400.confirmAt -= DipDesk400.CONFIRM_GUARD_MS + 10;
    }

    static void press(String key, int code) {
        settle();
        DipDesk400.press(row(key), btn(key, code));
    }

    /** 点一次，花点数的需要点两次。 */
    static void click(String key, int code) {
        DipData400.Btn b = button(key, code);
        press(key, code);
        if (b.confirm != null && b.enabled) press(key, code);
    }

    static String lastNote() {
        return DipDesk400.liveNotice();
    }

    static DipLayout400.Hot hot(int id, int arg, int arg2) {
        for (DipLayout400.Hot h : DipDesk400.layout().hots) if (h.id == id && h.arg == arg && h.arg2 == arg2) return h;
        return null;
    }

    /** 让某个按钮所在行可见并返回命中区。 */
    static DipLayout400.Hot reveal(String key, int code) {
        int r = row(key);
        int b = btn(key, code);
        DipLayout400.Layout l = DipDesk400.layout();
        DipDesk400.rowScroll = Math.max(0, Math.min(r, DipDesk400.rows.size() - l.visibleRows));
        DipLayout400.Hot h = hot(DipLayout400.HOT_BUTTON, r, b);
        expect(h != null, "按钮不可见 " + key + ":" + code);
        return h;
    }

    static void tap(DipLayout400.Hot h) {
        settle();
        int x = h.x + h.w / 2;
        int y = h.y + h.h / 2;
        expect(DipDesk400.down(x, y, 0, 0), "面板打开时按下必须被吞");
        expect(DipDesk400.up(x, y, 0, 0), "面板打开时抬起必须被吞");
    }

    static String snapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("pp=").append(PoliticalPower.get(1)).append(" dip=").append(CFG.game.getCiv(1).diplomacy);
        for (int t = 2; t <= 5; t++) {
            sb.append(" rel").append(t).append('=').append(CFG.game.getCivRelation_OfCivB(1, t)).append('/')
                    .append(CFG.game.getCivRelation_OfCivB(t, 1));
        }
        IndustryRules.Country c = CFG.game.getCiv(1).civGameData.industry;
        sb.append(" att=").append(c.attache345 == null ? "-" : new java.util.TreeSet<>(c.attache345));
        sb.append(" emb=").append(c.embargo345 == null ? "-" : new java.util.TreeSet<>(c.embargo345));
        sb.append(" party=").append(c.partyTurn345 == null ? "-" : new java.util.TreeMap<>(c.partyTurn345));
        for (int t : new int[] {2, 3}) {
            sb.append(" shares").append(t).append('=').append(Arrays.toString(CFG.game.getCiv(t).party.shares));
        }
        sb.append(" orders1=").append(c.materialOrders == null ? "-" : new java.util.TreeSet<>(c.materialOrders.keySet()));
        IndustryRules.Country d = CFG.game.getCiv(2).civGameData.industry;
        sb.append(" orders2=").append(d.materialOrders == null ? "-" : new java.util.TreeSet<>(d.materialOrders.keySet()));
        sb.append(" gua=").append(new java.util.TreeMap<>(Game.GUARANTEE));
        sb.append(" stock=");
        for (int civ = 1; civ <= 3; civ += 2) for (int k = 0; k < 6; k++) sb.append((int) Equipment.stock(civ, k)).append(',');
        return sb.toString();
    }

    static Object legacy(int index, int me, int t) throws Exception {
        Class<?> type = Class.forName(Dip345.class.getName() + "$" + index);
        Constructor<?> c = type.getDeclaredConstructor(int.class, int.class);
        c.setAccessible(true);
        Runnable r = (Runnable) c.newInstance(me, t);
        r.run();
        return r;
    }

    static void legacyParty(int me, int t, int pick) throws Exception {
        String pkg = Dip345.class.getName();
        Class<?> type = Class.forName(pkg + "$12");
        Class<?> ctxType = Class.forName(pkg + "$Context");
        Constructor<?> cc = ctxType.getDeclaredConstructor();
        cc.setAccessible(true);
        Object ctx = cc.newInstance();
        Constructor<?> c = type.getDeclaredConstructor(List.class, ctxType, int.class, int.class,
                PartyPolitics$State.class, String[].class);
        c.setAccessible(true);
        PartyPolitics$State st = CFG.game.getCiv(t).party;
        Object choose = c.newInstance(Arrays.asList(0, 1, 2), ctx, me, t, st, st.parties.clone());
        java.lang.reflect.Method m = type.getDeclaredMethod("choose", int.class);
        m.setAccessible(true);
        m.invoke(choose, pick);
    }

    // ------------------------------------------------------------------ 1. 布局

    static final int[][] SCREENS = {{1280, 720, 200, 0, 0}, {1920, 1080, 263, 0, 0}, {2400, 1080, 275, 0, 0},
            {2340, 1080, 300, 132, 66}};

    static void checkGeometry(DipLayout400.Layout l, String tag) {
        int d8 = l.dp8;
        int d48 = l.dp48;
        List<DipLayout400.Hot> hs = l.hots;
        expect(!hs.isEmpty(), tag + " 没有可点区域");
        for (DipLayout400.Hot h : hs) {
            expect(h.w >= d48 && h.h >= d48, tag + " 可点区域不足 48 dp：" + h.id + " " + h.w + "x" + h.h + " < " + d48);
            expect(h.x >= l.x0 && h.y >= l.y0 && h.x + h.w <= l.x1 && h.y + h.h <= l.y1, tag + " 可点区域出了安全区 " + h.id);
            expect(h.x >= AoCGame.LEFT && h.x + h.w <= CFG.GAME_WIDTH - AoCGame.RIGHT, tag + " 压到左右安全区");
            expect(h.y >= AoCGame.TOP && h.y + h.h <= CFG.GAME_HEIGHT - AoCGame.BOTTOM, tag + " 压到上下安全区");
        }
        for (int i = 0; i < hs.size(); i++) {
            for (int j = i + 1; j < hs.size(); j++) {
                DipLayout400.Hot a = hs.get(i);
                DipLayout400.Hot b = hs.get(j);
                int dx = Math.max(b.x - (a.x + a.w), a.x - (b.x + b.w));
                int dy = Math.max(b.y - (a.y + a.h), a.y - (b.y + b.h));
                expect(Math.max(dx, dy) >= d8, tag + " 相邻目标间距不足 8 dp：" + a.id + "/" + a.arg + "/" + a.arg2 + " 与 "
                        + b.id + "/" + b.arg + "/" + b.arg2 + " dx=" + dx + " dy=" + dy + " dp8=" + d8);
            }
        }
    }

    static void checkDraw(String tag) {
        Draw.clear();
        DipDesk400.draw(BATCH);
        expect(DipDesk400.open, tag + " 绘制后面板被关闭");
        DipLayout400.Layout l = DipDesk400.layout();
        expect(Draw.rects.size() > 5, tag + " 没有绘制矩形");
        int flags = 0;
        for (DipLayout400.Hot h : l.hots) {
            if (h.id != DipLayout400.HOT_COUNTRY) continue;
            boolean inside = false;
            for (int[] im : Draw.images) {
                if (im[0] < h.x || im[0] + im[2] > h.x + h.w) continue;
                if (im[1] >= h.y && im[1] + im[3] <= h.y + h.h) inside = true;
            }
            expect(inside, tag + " 国旗没有落在所属国家行内 行" + h.arg);
            flags++;
        }
        expect(flags == 0 || Draw.images.size() >= flags, tag + " 国旗数量不对");
        for (int[] im : Draw.images) {
            boolean owned = false;
            for (DipLayout400.Hot h : l.hots) {
                if (h.id == DipLayout400.HOT_COUNTRY && im[1] >= h.y && im[1] + im[3] <= h.y + h.h) owned = true;
            }
            expect(owned, tag + " 国旗跨行或落在行外 " + Arrays.toString(im));
        }
        for (int i = 1; i < Draw.rects.size(); i++) {
            int[] r = Draw.rects.get(i);
            expect(r[0] >= l.x0 - 1 && r[1] >= l.y0 - 1 && r[0] + r[2] <= l.x1 + 1 && r[1] + r[3] <= l.y1 + 1,
                    tag + " 绘制矩形出了安全区 " + Arrays.toString(r));
        }
        for (Object[] t : Draw.texts) {
            int x = (Integer) t[1];
            int y = (Integer) t[2];
            int w = (Integer) t[3];
            int h = (Integer) t[4];
            expect(x >= l.x0 - 1 && y >= l.y0 - 1 && x + w <= l.x1 + 1 && y + h <= l.y1 + 1,
                    tag + " 文字框出了安全区 " + t[0] + " " + x + "," + y + "," + w + "," + h);
        }
    }

    /** 行动表每一可见行：名称和代价都不被截断，列不越过自己这一行的按钮；绘制出的字串就是完整字串。 */
    static void checkFit(String tag) {
        DipLayout400.Layout l = DipDesk400.layout();
        List<DipData400.Item> rows = DipDesk400.rows;
        DipView400.Cols c = DipView400.columns(l, rows);
        int shown = Math.min(l.visibleRows, rows.size() - l.rowFirst);
        for (int k = 0; k < shown; k++) {
            int index = l.rowFirst + k;
            DipData400.Item it = rows.get(index);
            int limit = DipView400.limit(l, index);
            expect(c.tx + c.aW <= c.bx && c.bx + c.bW <= limit, tag + " 文字列越过本行按钮 " + it.key);
            expect(CFG.frontTextWidth(it.cost) <= c.bW, tag + " 代价被截断 " + it.key + " " + it.cost);
            expect(CFG.frontTextWidth(it.name) <= c.aW, tag + " 名称被截断 " + it.key + " " + it.name);
            boolean costDrawn = it.cost.isEmpty();
            boolean nameDrawn = false;
            for (Object[] t : Draw.texts) {
                costDrawn |= t[0].equals(it.cost);
                nameDrawn |= t[0].equals(it.name);
            }
            expect(costDrawn && nameDrawn, tag + " 名称或代价没有完整绘制 " + it.key);
            if (l.lines >= 3 && !it.status.isEmpty() && CFG.frontTextWidth(it.status) <= limit - c.tx) {
                boolean statusDrawn = false;
                for (Object[] t : Draw.texts) {
                    if (!t[0].equals(it.status)) continue;
                    int ty = (Integer) t[2];
                    int ry = l.rowY(k);
                    statusDrawn |= ty >= ry && ty + CFG.TEXT_HEIGHT <= ry + l.rowH;
                }
                expect(statusDrawn, tag + " 状态原因没有完整画在本行内 " + it.key + " " + it.status);
            }
        }
    }

    static void layoutSuite() {
        for (int[] s : SCREENS) {
            for (int target : new int[] {2, 3, 4, 5, 7}) {
                world();
                screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
                String tag = s[0] + "x" + s[1] + "@" + s[2] + " 目标" + target;
                expect(DipDesk400.open(target), tag + " 面板应能打开");
                expect(DipDesk400.target == target, tag + " 应选中目标国");
                // 装备库存多一些、政党列表展开，行数最多
                Equipment.STOCK.put(12L, 4.0);
                Equipment.STOCK.put(14L, 4.0);
                Equipment.STOCK.put(15L, 9.0);
                DipDesk400.partyOpen = Dip400.party(target) != null;
                DipDesk400.refreshAll();
                DipLayout400.Layout l = DipDesk400.layout();
                int maxRow = Math.max(0, DipDesk400.rows.size() - l.visibleRows);
                int maxCountry = Math.max(0, DipDesk400.countries.size() - l.visibleCountries);
                for (int rs = 0; rs <= maxRow; rs++) {
                    DipDesk400.rowScroll = rs;
                    DipDesk400.countryScroll = Math.min(rs, maxCountry);
                    checkGeometry(DipDesk400.layout(), tag + " 滚动 " + rs);
                    checkDraw(tag + " 滚动 " + rs);
                    checkFit(tag + " 滚动 " + rs);
                }
                expect(DipDesk400.layout().visibleRows >= 3, tag + " 行动表至少 3 行");
                if (target == 2) System.out.println("ok " + tag + " 行动行字数行 " + DipDesk400.layout().lines
                        + " 可见 " + DipDesk400.layout().visibleRows);
            }
        }
        // 放不下：横向 480x270 的小屏
        world();
        screen(640, 360, 2f, 0, 0);
        expect(!DipDesk400.open(3) && !DipDesk400.open, "小屏上面板应拒绝打开，回落到原菜单");
        screen(1280, 400, 2f, 0, 0);
        expect(!DipLayout400.usable(DipDesk400.params()) || DipDesk400.layout().visibleRows >= 3, "矮屏要么拒绝要么至少 3 行");
        // 打开后屏幕变小：面板关闭，不留死区
        world();
        screen(1280, 720, 2f, 0, 0);
        expect(DipDesk400.open(3), "先能打开");
        screen(640, 360, 2f, 0, 0);
        expect(DipDesk400.down(10, 10, 0, 0) && !DipDesk400.open, "屏幕变小后面板自动关闭并吞掉这次按下");
        expect(DipDesk400.up(10, 10, 0, 0), "关闭后同一指针的抬起仍被吞");
        expect(!DipDesk400.down(10, 10, 0, 0), "关闭后触控放行给地图");
        System.out.println("ok 四种屏幕布局：≥48dp、不重叠、间距≥8dp、不出安全区，小屏回落");
    }

    // ------------------------------------------------------------------ 2. 与旧回调一致

    static void parity() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        // 派武官 / 召回
        world();
        legacy(8, 1, 3);
        String viaLegacy = snapshot();
        world();
        expect(DipDesk400.open(3), "打开");
        click("attache", DipData400.ACT_ATTACHE);
        eq(viaLegacy, snapshot(), "派武官：面板与旧回调写入一致");
        expect(viaLegacy.contains("att=[3]") && viaLegacy.contains("pp=750") && viaLegacy.contains("rel3=10.0/10.0"), "派武官：25 PP、关系+10：" + viaLegacy);
        world();
        legacy(8, 1, 3);
        legacy(7, 1, 3);
        viaLegacy = snapshot();
        world();
        DipDesk400.open(3);
        click("attache", DipData400.ACT_ATTACHE);
        expect(DipDesk400.rows.get(row("attache")).name.contains("武官已驻在"), "派驻后显示已驻");
        click("attache", DipData400.ACT_ATTACHE_RECALL);
        eq(viaLegacy, snapshot(), "召回武官：面板与旧回调一致");
        // 武官点数不足：旧回调与面板都不扣不写
        world();
        PoliticalPower.set(1, 249);
        legacy(8, 1, 3);
        viaLegacy = snapshot();
        world();
        PoliticalPower.set(1, 249);
        DipDesk400.open(3);
        click("attache", DipData400.ACT_ATTACHE);
        eq(viaLegacy, snapshot(), "武官点数不足：都不写");
        expect(lastNote().contains("政治点数不足"), "武官点数不足有提示 " + lastNote());
        // 禁运 / 解禁（含取消双方合同）
        for (int act = 0; act < 2; act++) {
            world();
            fillOrders();
            if (act == 1) {
                legacy(10, 1, 2);
                fillOrders();
            }
            legacy(act == 0 ? 10 : 9, 1, 2);
            viaLegacy = snapshot();
            world();
            fillOrders();
            DipDesk400.open(2);
            if (act == 1) {
                click("embargo", DipData400.ACT_EMBARGO);
                fillOrders();
            }
            click("embargo", act == 0 ? DipData400.ACT_EMBARGO : DipData400.ACT_LIFT);
            eq(viaLegacy, snapshot(), act == 0 ? "禁运：面板与旧回调一致" : "解禁：面板与旧回调一致");
        }
        expect(viaLegacy.contains("emb=-") || viaLegacy.contains("emb=[]"), "解禁后禁运集合为空 " + viaLegacy);
        world();
        fillOrders();
        DipDesk400.open(2);
        click("embargo", DipData400.ACT_EMBARGO);
        expect(snapshot().contains("orders1=[]") && snapshot().contains("orders2=[]") && snapshot().contains("pp=500")
                && snapshot().contains("rel2=-20.0/-20.0"), "禁运：50 PP、关系−20、合同取消 " + snapshot());
        expect(lastNote().contains("取消了 2 份原材料合同"), "禁运提示合同份数 " + lastNote());
        world();
        PoliticalPower.set(1, 499);
        DipDesk400.open(2);
        click("embargo", DipData400.ACT_EMBARGO);
        expect(snapshot().contains("pp=499") && snapshot().contains("emb=-"), "禁运 49.9 PP 不执行");
        world();
        DipDesk400.open(4);
        expect(!button("embargo", DipData400.ACT_EMBARGO).enabled, "不能对盟友禁运");
        eq("不能对盟友禁运", button("embargo", DipData400.ACT_EMBARGO).reason, "盟友禁运原因");
        // 支持政党：非执政党（关系 −5）与执政党（关系不变）
        for (int pick = 1; pick >= 0; pick--) {
            world();
            CFG.activeCiv = 2;
            legacyParty(1, 2, pick);
            viaLegacy = snapshot();
            world();
            DipDesk400.open(2);
            click("party", DipData400.ACT_PARTY_TOGGLE);
            expect(row("party" + pick) > 0, "政党列表展开");
            click("party" + pick, DipData400.ACT_PARTY_PICK);
            eq(viaLegacy, snapshot(), "支持政党 " + pick + "：面板与旧回调一致");
            expect(viaLegacy.contains("pp=500") && viaLegacy.contains("party={2=100}"), "支持政党扣 50 PP 并记冷却回合 " + viaLegacy);
            expect(pick == 1 ? viaLegacy.contains("rel2=-5.0/-5.0") : viaLegacy.contains("rel2=0.0/0.0"), "非执政党关系−5 " + viaLegacy);
            expect(button("party", DipData400.ACT_PARTY_TOGGLE).reason != null && !button("party", DipData400.ACT_PARTY_TOGGLE).enabled,
                    "冷却中不能再支持");
            expect(DipDesk400.rows.get(row("party")).cool.contains("冷却 6 回合"), "显示剩余冷却 " + DipDesk400.rows.get(row("party")).cool);
        }
        // 冷却结束后可再支持
        Game_Calendar.TURN_ID = 106;
        DipDesk400.dispose();
        System.out.println("ok 武官、召回、禁运、解禁、支持政党：面板与旧回调逐项一致");
    }

    static void fillOrders() {
        IndustryRules.Country a = CFG.game.getCiv(1).civGameData.industry;
        IndustryRules.Country b = CFG.game.getCiv(2).civGameData.industry;
        a.materialOrders = new HashMap<>(Map.of("T2", new int[] {1, 0, 0, 0, 0, 0}));
        b.materialOrders = new HashMap<>(Map.of("T1", new int[] {1, 0, 0, 0, 0, 0}));
    }

    // ------------------------------------------------------------------ 3. 二次确认

    /** 快速双击不会跳过二次确认：第二下与第一下间隔不到 CONFIRM_GUARD_MS 被忽略，确认态保留。 */
    static void doubleTap() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        DipDesk400.open(2);
        DipLayout400.Hot h = reveal("embargo", DipData400.ACT_EMBARGO);
        int x = h.x + h.w / 2;
        int y = h.y + h.h / 2;
        int pp = PoliticalPower.get(1);
        for (int i = 0; i < 2; i++) {
            DipDesk400.down(x, y, 0, 0);
            DipDesk400.up(x, y, 0, 0);
        }
        eq(pp, PoliticalPower.get(1), "快速双击：第二下被忽略，没有花点数");
        expect(DipDesk400.confirmLive() && DipDesk400.confirming("embargo", button("embargo", DipData400.ACT_EMBARGO)), "快速双击后确认态仍在");
        DipDesk400.confirmAt -= DipDesk400.CONFIRM_GUARD_MS - 100;
        DipDesk400.down(x, y, 0, 0);
        DipDesk400.up(x, y, 0, 0);
        eq(pp, PoliticalPower.get(1), "间隔不到 350 ms 的第二下仍被忽略");
        DipDesk400.confirmAt -= 200;
        DipDesk400.down(x, y, 0, 0);
        DipDesk400.up(x, y, 0, 0);
        expect(PoliticalPower.get(1) < pp, "间隔足够的第二下才执行");
        DipDesk400.dispose();
        System.out.println("ok 快速双击不跳过二次确认");
    }

    static void confirmation() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        DipDesk400.open(2);
        DipLayout400.Hot h = reveal("embargo", DipData400.ACT_EMBARGO);
        tap(h);
        eq(1000, PoliticalPower.get(1), "第一次点按不扣点数");
        expect(DipDesk400.confirmLive() && DipDesk400.confirming("embargo", button("embargo", DipData400.ACT_EMBARGO)), "进入确认态");
        Draw.clear();
        DipDesk400.draw(BATCH);
        boolean label = false, status = false, line2 = false;
        for (Object[] t : Draw.texts) {
            String s = (String) t[0];
            label |= s.equals("再点一次确认");
            status |= s.startsWith("再点一次确认：禁运该国");
            line2 |= s.startsWith("· 50");
        }
        eq("再点一次确认：禁运该国，断双方原料贸易，花费 50 PP；点别处取消", DipView400.status(), "底部确认提示：动作说明与代价分开");
        expect(label && line2 && status, "按钮变“再点一次确认 · 代价”，底部提示条同步");
        // 3 秒过期
        DipDesk400.confirmAt -= DipDesk400.CONFIRM_MS + 10;
        expect(!DipDesk400.confirmLive(), "3 秒后确认过期");
        tap(reveal("embargo", DipData400.ACT_EMBARGO));
        eq(1000, PoliticalPower.get(1), "过期后再点只是重新进入确认");
        expect(DipDesk400.confirmLive(), "重新进入确认");
        // 点别处取消
        DipLayout400.Hot country = hot(DipLayout400.HOT_COUNTRY, 0, 0);
        tap(country);
        expect(!DipDesk400.confirmLive(), "点别处取消确认");
        DipDesk400.select(2);
        // 拖动取消，不执行
        h = reveal("embargo", DipData400.ACT_EMBARGO);
        tap(h);
        int x = h.x + h.w / 2, y = h.y + h.h / 2;
        DipDesk400.down(x, y, 0, 0);
        DipDesk400.move(x, y - 4 * DipDesk400.layout().dp8, 0);
        DipDesk400.up(x, y - 4 * DipDesk400.layout().dp8, 0, 0);
        eq(1000, PoliticalPower.get(1), "拖动不执行");
        expect(!DipDesk400.confirmLive(), "拖动取消确认");
        // 连点两下执行一次，第三下不重复扣点
        h = reveal("embargo", DipData400.ACT_EMBARGO);
        tap(h);
        h = reveal("embargo", DipData400.ACT_EMBARGO);
        tap(h);
        eq(500, PoliticalPower.get(1), "确认后扣 50 PP");
        expect(Dip345.embargoed(1, 2), "确认后禁运生效");
        DipDesk400.slotAt -= DipDesk400.SLOT_MS + 10;
        h = reveal("embargo", DipData400.ACT_LIFT);
        tap(h);
        expect(Dip345.embargoed(1, 2) && DipDesk400.confirmLive(), "解禁也要两次确认，第一次只进入确认态");
        tap(h);
        expect(!Dip345.embargoed(1, 2), "解禁二次确认后生效");
        eq(500, PoliticalPower.get(1), "解禁不扣点");
        // 取消事件（系统取消）清掉确认
        DipDesk400.dispose();
        DipDesk400.open(2);
        tap(reveal("embargo", DipData400.ACT_EMBARGO));
        expect(DipDesk400.confirmLive(), "再次进入确认");
        expect(DipDesk400.cancel(0), "取消事件被吞");
        expect(!DipDesk400.confirmLive(), "系统取消清掉确认");
        System.out.println("ok 二次确认：首次不执行、3 秒过期、点别处/拖动/取消清除、解禁同样需要确认");
    }

    // ------------------------------------------------------------------ 4. 租借赠装备

    static void lend() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        Equipment.STOCK.put(15L, 40.0);
        DipDesk400.open(3);
        expect(row("eq0") > 0 && row("eq1") > 0 && row("eq3") > 0 && row("eq5") > 0 && row("eq2") < 0 && row("eq4") < 0,
                "只列出库存不少于 1 件的装备类");
        press("eq0", DipData400.ACT_EQ_PLUS);
        press("eq0", DipData400.ACT_EQ_PLUS);
        press("lend", DipData400.ACT_EQ_GAP);
        eq("[0, 5, 0, 3, 0, 0]", Arrays.toString(DipDesk400.qty), "标题行“按缺口”一键按缺口和库存填各类");
        press("eq0", DipData400.ACT_EQ_PLUS);
        press("eq0", DipData400.ACT_EQ_PLUS);
        press("eq3", DipData400.ACT_EQ_ALL);
        press("eq5", DipData400.ACT_EQ_PLUS);
        press("eq0", DipData400.ACT_EQ_MINUS);
        eq("[1, 5, 0, 3, 0, 1]", Arrays.toString(DipDesk400.qty), "步进、缺口、全部、减一");
        expect(DipDesk400.rows.get(row("eq1")).cost.equals("缺口 7"), "显示对方缺口");
        eq("缺口 7", DipDesk400.rows.get(row("eq1")).cost, "缺口列");
        // 缺口 7 大于库存 5：取库存
        DipData400.Btn send = button("lend", DipData400.ACT_LEND_SEND);
        expect(send.enabled && send.confirm.equals("赠送 10 件装备，库存转出不可退回") && send.cost == null
                && "赠送 10 件".equals(send.sure) && row("lendSend") < 0, "赠送按钮在标题行，带二次确认、件数，免费动作没有代价");
        expect(!DipView400.status().contains("花费"), "未进入确认态时不出现花费");
        press("lend", DipData400.ACT_LEND_SEND);
        eq(10, (int) Equipment.stock(1, 0), "第一次点按不转出");
        eq("再点一次确认：赠送 10 件装备，库存转出不可退回；点别处取消", DipView400.status(), "赠送确认提示不含“花费”");
        press("lend", DipData400.ACT_LEND_SEND);
        eq("9,0,0,0,0,39,1,5,0,3,0,1", stocks(), "逐类写入：本国扣、对方加");
        expect(lastNote().equals("已向 战国乙 赠送 10 件装备"), "赠送提示 " + lastNote());
        eq("[0, 0, 0, 0, 0, 0]", Arrays.toString(DipDesk400.qty), "赠送后数量清零");
        // 库存变化：整笔拒绝，其他类也不写
        press("eq0", DipData400.ACT_EQ_ALL);
        press("eq5", DipData400.ACT_EQ_ALL);
        Equipment.STOCK.put(10L, 0.0);
        String before = stocks();
        click("lend", DipData400.ACT_LEND_SEND);
        expect(lastNote().startsWith("库存或外交条件已变化"), "库存变化拒绝 " + lastNote());
        eq(before, stocks(), "拒绝时任何一类都不写（包括库存仍够的燃油）");
        // 交战对象：不可赠送
        world();
        Game.WAR.add(Game.key(1, 5));
        DipDesk400.open(5);
        expect(!button("lend", DipData400.ACT_LEND_CLEAR).enabled || DipDesk400.rows.get(row("lend")).tone == DipData400.TONE_BAD,
                "交战对象不可赠送");
        expect(!button("lend", DipData400.ACT_LEND_SEND).enabled && "两国正在交战".equals(button("lend", DipData400.ACT_LEND_SEND).reason),
                "交战赠送原因");
        // 未接触对象
        world();
        DipDesk400.open(6);
        eq("尚未与该国接触", button("lend", DipData400.ACT_LEND_SEND).reason, "未接触原因");
        // 库存变化：赠送前 1 件变 0，不选数量时不可点
        world();
        DipDesk400.open(3);
        expect(!button("lend", DipData400.ACT_LEND_SEND).enabled, "未选数量不可赠送");
        System.out.println("ok 租借赠装备：逐类写入、缺口/全部/步进、库存变化整笔拒绝、交战与未接触不可用");
    }

    static String stocks() {
        StringBuilder sb = new StringBuilder();
        for (int civ : new int[] {1, 3}) for (int k = 0; k < 6; k++) sb.append((int) Equipment.stock(civ, k)).append(k == 5 && civ == 3 ? "" : ",");
        return sb.toString();
    }

    // ------------------------------------------------------------------ 5. 保障独立

    static void guarantee() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        DipDesk400.open(5);
        expect(button("guarantee", DipData400.ACT_GUARANTEE).enabled, "远国可保障");
        click("guarantee", DipData400.ACT_GUARANTEE);
        eq(15, CFG.game.getCiv(1).diplomacy, "保障扣 0.5 外交点");
        eq(120, CFG.game.getGuarantee(1, 5), "保障期限 = guaranteeTurns");
        expect(DipDesk400.rows.get(row("guarantee")).status.equals("保障中") && DipDesk400.rows.get(row("guarantee")).cool.equals("剩 120 回合"), "显示剩余");
        expect(!button("guarantee", DipData400.ACT_GUARANTEE).enabled && "当前保障已超过一次完整期限".equals(button("guarantee", DipData400.ACT_GUARANTEE).reason), "已满期限不能再延长");
        Game.GUARANTEE.put(Game.key(1, 5), 50);
        DipDesk400.refreshAll();
        expect(button("guarantee", DipData400.ACT_GUARANTEE).enabled, "未满期限可延长");
        click("guarantee", DipData400.ACT_GUARANTEE);
        eq(120, CFG.game.getGuarantee(1, 5), "延长到一次完整期限");
        eq(10, CFG.game.getCiv(1).diplomacy, "延长再扣 0.5");
        click("guarantee", DipData400.ACT_GUARANTEE_REVOKE);
        eq(0, CFG.game.getGuarantee(1, 5), "撤销保障");
        eq(10, CFG.game.getCiv(1).diplomacy, "撤销不退点也不扣点");
        // 各项禁止条件
        String[][] cases = new String[4][];
        world();
        DipDesk400.open(4);
        eq("对方已经是你的盟友", button("guarantee", DipData400.ACT_GUARANTEE).reason, "盟友");
        world();
        DipDesk400.open(3);
        CFG.game.getCiv(1).diplomacy = 4;
        DipDesk400.refreshAll();
        eq("需要 0.5 外交点", button("guarantee", DipData400.ACT_GUARANTEE).reason, "外交点不足 0.5");
        world();
        CFG.game.getCiv(5).puppetOf = 2;
        DipDesk400.open(5);
        eq("两个国家都必须拥有独立地位", button("guarantee", DipData400.ACT_GUARANTEE).reason, "对方是附庸");
        world();
        CFG.game.getCiv(1).puppetOf = 2;
        DipDesk400.open(5);
        eq("两个国家都必须拥有独立地位", button("guarantee", DipData400.ACT_GUARANTEE).reason, "本国是附庸");
        world();
        Game.WAR.add(Game.key(1, 5));
        DipDesk400.open(5);
        eq("交战期间无法保障对方", button("guarantee", DipData400.ACT_GUARANTEE).reason, "交战");
        world();
        DipDesk400.open(6);
        eq("尚未与该国接触", button("guarantee", DipData400.ACT_GUARANTEE).reason, "未接触");
        world();
        DipDesk400.open(5);
        Game.setGuaranteeFails = true;
        click("guarantee", DipData400.ACT_GUARANTEE);
        eq(20, CFG.game.getCiv(1).diplomacy, "设置失败不扣外交点");
        System.out.println("ok 保障独立：条件与 guaranteeBlock 一致，扣 0.5 外交点，延长与撤销");
    }

    // ------------------------------------------------------------------ 6. 志愿军与贸易

    static void volunteers() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        DipDesk400.open(3);
        expect(button("vol", DipData400.ACT_VOL_SEND).enabled && button("vol", DipData400.ACT_VOL_SEND).param == 1, "默认派 1 个师");
        press("vol", DipData400.ACT_VOL_PLUS);
        eq(2, button("vol", DipData400.ACT_VOL_SEND).param, "步进到 2");
        expect(!button("vol", DipData400.ACT_VOL_PLUS).enabled, "不超过可派上限");
        press("vol", DipData400.ACT_VOL_MINUS);
        press("vol", DipData400.ACT_VOL_PLUS);
        press("vol", DipData400.ACT_VOL_SEND);
        eq("[send 2]", Vol340.calls.toString(), "派出调用 Vol340.send(me,t,n)");
        expect(lastNote().startsWith("已派出 2 个师"), "派出提示 " + lastNote());
        // 已派：召回 / 指挥 / 换手
        DivisionModel$Division d = new DivisionModel$Division();
        d.volunteerFrom340 = 1;
        d.volunteerTransit343 = 2;
        DivisionRuntime.state(3).divisions.add(d);
        DipDesk400.refreshAll();
        expect(DipDesk400.rows.get(row("volAt")).status.contains("在途 1"), "显示在途 " + DipDesk400.rows.get(row("volAt")).status);
        press("volAt", DipData400.ACT_VOL_RECALL);
        expect(Vol340.calls.contains("recall") && lastNote().startsWith("已召回 1 个师"), "召回");
        press("volAt", DipData400.ACT_VOL_SELF);
        expect(Vol340.calls.contains("self false"), "指挥中点换手交给对方");
        Vol343.count = 0;
        DipDesk400.refreshAll();
        expect(DipDesk400.rows.get(row("volAt")).buttons.get(btn("volAt", DipData400.ACT_VOL_SELF)).label.equals("收回"), "收回指挥权");
        press("volAt", DipData400.ACT_VOL_SELF);
        expect(Vol340.calls.contains("self true"), "收回指挥权");
        Vol343.count = 1;
        DipDesk400.refreshAll();
        press("volAt", DipData400.ACT_VOL_COMMAND);
        expect(!DipDesk400.open && Vol343.entered == 3, "指挥模式先关面板再进入");
        // 不能派的原因
        world();
        Vol340.limit = 0;
        DipDesk400.open(3);
        eq("本国不足 20 个师", button("vol", DipData400.ACT_VOL_SEND).reason, "师数不足");
        world();
        DipDesk400.open(2);
        eq("对方没有在打仗", button("vol", DipData400.ACT_VOL_SEND).reason, "对方未参战");
        world();
        Game.WAR.add(Game.key(1, 3));
        DipDesk400.open(3);
        eq("两国正在交战", button("vol", DipData400.ACT_VOL_SEND).reason, "交战");
        world();
        Vol340.roomValue = 0;
        DipDesk400.open(3);
        expect(button("vol", DipData400.ACT_VOL_SEND).reason.startsWith("已达上限"), "已达上限");
        System.out.println("ok 志愿军：步进派出、召回、指挥模式、换手与全部不可派原因");
    }

    static void trade() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        DipDesk400.open(2);
        press("trade", DipData400.ACT_TRADE);
        expect(!DipDesk400.open && TradeDesk400.open && TradeDesk400.desk != null, "贸易按钮先关外交面板再打开贸易面板");
        Runnable back = Top397w.origins.get(TradeDesk400.desk);
        expect(back != null, "贸易面板登记了返回入口");
        TradeDesk400.open = false;
        back.run();
        expect(DipDesk400.open && DipDesk400.target == 2, "从贸易返回时回到该国的外交面板");
        // 互斥：贸易面板打开时外交面板不能同时存在
        DipDesk400.open(3);
        TradeDesk400.enter(new CampaignTrade$Desk(null));
        expect(!DipDesk400.open && TradeDesk400.open, "打开贸易面板时外交面板被关闭");
        expect(DipDesk400.down(5, 5, 0, 0) == false, "外交面板关闭后不吞触控（贸易面板自己吞）");
        TradeDesk400.open = true;
        expect(DipDesk400.open(3) && !TradeDesk400.open && DipDesk400.open, "打开外交面板时贸易面板被关闭");
        // 禁运时贸易不可用
        world();
        Dip345.relation(1, 2, 0);
        CFG.game.getCiv(1).civGameData.industry.embargo345 = new HashSet<>(Arrays.asList(2));
        DipDesk400.open(2);
        eq("两国之间有禁运", button("trade", DipData400.ACT_TRADE).reason, "禁运时不能贸易");
        press("trade", DipData400.ACT_TRADE);
        expect(DipDesk400.open && !TradeDesk400.open, "不可用时点按只提示原因");
        // 贸易 Desk 无效
        world();
        DipDesk400.open(2);
        DivisionTouch.ready = false;
        press("trade", DipData400.ACT_TRADE);
        expect(DipDesk400.open && !TradeDesk400.open, "非下令阶段不能打开贸易");
        System.out.println("ok 原材料贸易入口、返回与面板互斥");
    }

    // ------------------------------------------------------------------ 7. 拦截

    static void modal() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        expect(!DipDesk400.down(100, 100, 0, 0) && !DipDesk400.move(100, 100, 0) && !DipDesk400.up(100, 100, 0, 0)
                && !DipDesk400.scrolled(1f) && !DipDesk400.keyDown(29) && !DipDesk400.keyUp(29) && !DipDesk400.modal(),
                "关闭时全部放行");
        DipDesk400.open(3);
        expect(DipDesk400.modal(), "打开时 modal");
        expect(DipDesk400.down(100, 100, 0, 0) && DipDesk400.move(120, 120, 0) && DipDesk400.up(120, 120, 0, 0), "地图区域触控被吞");
        expect(DipDesk400.down(100, 100, 1, 0) && DipDesk400.up(100, 100, 1, 0), "第二指也被吞");
        expect(DipDesk400.down(100, 100, 0, 1) && DipDesk400.up(100, 100, 0, 1), "鼠标右键也被吞");
        expect(DipDesk400.scrolled(1f) && DipDesk400.scrolled(-1f), "滚轮被吞");
        expect(DipDesk400.keyDown(29) && DipDesk400.keyUp(29), "普通按键被吞");
        expect(!DipDesk400.keyDown(24) && !DipDesk400.keyUp(25) && !DipDesk400.keyDown(26), "音量键与电源键放行");
        expect(DipDesk400.cancel(1), "第二指取消不重置主指针");
        // 在面板内按下后面板被关：同一指针的抬起仍被吞，不穿透到地图
        DipDesk400.down(100, 100, 0, 0);
        DipDesk400.close();
        expect(DipDesk400.up(100, 100, 0, 0) && !DipDesk400.up(100, 100, 0, 0), "关闭后抬起只吞一次");
        // 返回键
        DipDesk400.open(3);
        expect(DipDesk400.keyDown(4), "返回键按下被吞");
        expect(DipDesk400.keyUp(4) && !DipDesk400.open, "返回键抬起关闭面板");
        // 关闭按钮
        DipDesk400.open(3);
        tap(hot(DipLayout400.HOT_CLOSE, 0, 0));
        expect(!DipDesk400.open, "关闭按钮");
        // 回合或存档变化：下一次输入关闭
        DipDesk400.open(3);
        Game_Calendar.TURN_ID++;
        DipDesk400.down(100, 100, 0, 0);
        expect(!DipDesk400.open, "回合变化后面板关闭");
        world();
        DipDesk400.open(3);
        FrontRoster.player = 2;
        DipDesk400.draw(BATCH);
        expect(!DipDesk400.open, "当前下令国家变了面板关闭");
        // 观战或非下令阶段打不开
        world();
        FrontRoster.player = -1;
        expect(!DipDesk400.open(3) && FieldTouch.last().equals("现在不能进行外交操作"), "非下令阶段不能打开");
        // 选国家、排序、筛选
        world();
        screen(2400, 1080, 2.75f, 0, 0);
        DipDesk400.open(5);
        eq(5, DipDesk400.target, "选中目标");
        expect(DipDesk400.countries.get(0).neighbor, "默认排序：接壤优先");
        tap(hot(DipLayout400.HOT_FILTER, 0, 0));
        eq(1, DipDesk400.filterMode, "筛选切到邻国");
        expect(DipDesk400.countries.size() == 2 && DipDesk400.countries.get(0).neighbor, "邻国筛选 " + DipDesk400.countries.size());
        tap(hot(DipLayout400.HOT_FILTER, 0, 0));
        tap(hot(DipLayout400.HOT_FILTER, 0, 0));
        tap(hot(DipLayout400.HOT_FILTER, 0, 0));
        eq(0, DipDesk400.filterMode, "筛选循环回全部");
        tap(hot(DipLayout400.HOT_SORT, 0, 0));
        eq(1, DipDesk400.sortMode, "排序切到关系");
        tap(hot(DipLayout400.HOT_COUNTRY, 1, 0));
        expect(DipDesk400.target == DipDesk400.countries.get(1).civ, "点国家行选中");
        // 选国家后数量与确认态重置
        DipDesk400.qty[0] = 3;
        DipDesk400.select(2);
        eq(0, DipDesk400.qty[0], "换国家后赠送数量清零");
        System.out.println("ok 拦截：触控、滚轮、按键、第二指、关闭后抬起；返回键、回合变化、排序与筛选");
    }

    // ------------------------------------------------------------------ 8. 审查修复

    static void fixes() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        // P1-2：召回武官与解禁和动作按钮同位，连点三次不会“执行后紧接着撤销”
        world();
        DipDesk400.open(3);
        DipLayout400.Hot h = reveal("attache", DipData400.ACT_ATTACHE);
        tap(h);
        tap(h);
        expect(Dip345.attache(1, 3), "第二下确认后派驻");
        tap(h);
        expect(Dip345.attache(1, 3) && !DipDesk400.confirmLive(), "第三下落在同一位置，0.7 秒内被忽略，不会立刻召回");
        eq(750, PoliticalPower.get(1), "派驻只扣一次");
        DipDesk400.slotAt -= DipDesk400.SLOT_MS + 10;
        h = reveal("attache", DipData400.ACT_ATTACHE_RECALL);
        tap(h);
        expect(Dip345.attache(1, 3) && DipDesk400.confirmLive(), "召回武官第一次点只进入确认态");
        eq("再点一次确认：召回武官，放弃已投入的 25 PP；点别处取消", DipView400.status(), "召回确认写明后果");
        Draw.clear();
        DipDesk400.draw(BATCH);
        boolean second = false;
        for (Object[] t : Draw.texts) second |= "· 召回武官".equals(t[0]);
        expect(second, "召回确认态按钮第二行写动作而不是“花费”");
        tap(h);
        expect(!Dip345.attache(1, 3), "召回第二次点才执行");
        // 解禁同理
        world();
        DipDesk400.open(2);
        h = reveal("embargo", DipData400.ACT_EMBARGO);
        tap(h);
        tap(h);
        expect(Dip345.embargoed(1, 2), "禁运生效");
        tap(h);
        expect(Dip345.embargoed(1, 2) && !DipDesk400.confirmLive(), "三连点不会紧接着解禁");
        DipDesk400.slotAt -= DipDesk400.SLOT_MS + 10;
        tap(h);
        expect(Dip345.embargoed(1, 2), "过了冷却第一下仍只是确认");
        eq("再点一次确认：解除禁运，禁运作废，已付的 50 PP 不退；点别处取消", DipView400.status(), "解禁确认写明后果");
        tap(h);
        expect(!Dip345.embargoed(1, 2), "解禁第二次点才执行");
        // 步进按钮不受 0.7 秒限制（只是改数量，不是执行动作）
        world();
        DipDesk400.open(3);
        h = reveal("eq0", DipData400.ACT_EQ_PLUS);
        tap(h);
        tap(h);
        eq(2, DipDesk400.qty[0], "步进可以连点");

        // P2-1：免费动作与付费动作用不同模板
        world();
        DipDesk400.open(5);
        press("guarantee", DipData400.ACT_GUARANTEE);
        eq("再点一次确认：保障对方独立，花费 0.5 外交点；点别处取消", DipView400.status(), "付费模板");
        DipDesk400.select(5);
        Game.GUARANTEE.put(Game.key(1, 5), 50);
        DipDesk400.refreshAll();
        press("guarantee", DipData400.ACT_GUARANTEE_REVOKE);
        eq("再点一次确认：撤销保障，已投入的 0.5 外交点不退；点别处取消", DipView400.status(), "撤销保障不出现“花费 撤销保障”");

        // P2-2：展开政党后，政党子行滚进视野
        world();
        screen(1280, 720, 2f, 0, 0);
        DipDesk400.open(2);
        DipDesk400.rowScroll = 0;
        press("party", DipData400.ACT_PARTY_TOGGLE);
        DipLayout400.Layout l = DipDesk400.layout();
        int sub = row("party0");
        expect(sub >= 0 && sub >= l.rowFirst && sub < l.rowFirst + l.visibleRows && row("party") >= l.rowFirst,
                "展开政党后新增的政党子行可见：sub=" + sub + " first=" + l.rowFirst + " vis=" + l.visibleRows);
        // 租借的赠送按钮在标题行，滚到租借那一行就能点
        DipDesk400.rowScroll = row("lend");
        expect(hot(DipLayout400.HOT_BUTTON, row("lend"), btn("lend", DipData400.ACT_LEND_SEND)) != null, "赠送按钮随标题行出现");
        screen(2400, 1080, 2.75f, 0, 0);

        // P2-3：开始拖动后按下态清除
        world();
        DipDesk400.open(3);
        h = reveal("embargo", DipData400.ACT_EMBARGO);
        int x = h.x + h.w / 2, y = h.y + h.h / 2;
        DipDesk400.down(x, y, 0, 0);
        expect(DipDesk400.pressed != null, "按下时有按下态");
        DipDesk400.move(x, y - 4 * DipDesk400.layout().dp8, 0);
        expect(DipDesk400.pressed == null, "拖动后按下态消失");
        DipDesk400.up(x, y - 4 * DipDesk400.layout().dp8, 0, 0);

        // P2-4：从本国入口打开时改选并说明；亡国同理
        world();
        FieldTouch.notes.clear();
        expect(DipDesk400.open(1) && DipDesk400.target != 1, "本国入口改选第一个国家");
        expect(DipView400.status().contains("本国不能对自己外交") && DipView400.status().contains("已改选"), "底部提示说明改选原因 " + DipView400.status());
        world();
        CFG.game.getCiv(5).provinces = 0;
        expect(DipDesk400.open(5) && DipDesk400.target != 5 && DipView400.status().contains("该国已不存在"), "亡国入口说明原因");

        // P2-5：show 成功后调用取消链
        world();
        int before = TradeDesk400.cancels;
        expect(DipDesk400.open(3), "打开");
        expect(TradeDesk400.cancels == before + 1, "打开后走了 HudInput399s.cancel 取消链");
        before = TradeDesk400.cancels;
        expect(!DipDesk400.open(3) || TradeDesk400.cancels == before + 1, "重复打开同样取消");

        // P2-6：对亡国目标仍能召回武官、解禁，旧回调行为与原 smali 一致
        world();
        CFG.game.getCiv(1).civGameData.industry.attache345 = new HashSet<>(Arrays.asList(5));
        CFG.game.getCiv(1).civGameData.industry.embargo345 = new HashSet<>(Arrays.asList(5));
        CFG.game.getCiv(5).provinces = 0;
        expect(Dip400.doRecallAttache(1, 5) == null, "亡国目标可召回武官");
        expect(Dip400.doLift(1, 5) == null, "亡国目标可解禁");
        expect(!Dip345.attache(1, 5) && !Dip345.embargoed(1, 5), "记录已移除");
        eq("当前没有派驻武官", Dip400.doRecallAttache(1, 5), "记录不存在时不成功");
        CFG.game.getCiv(1).civGameData.industry.attache345 = new HashSet<>(Arrays.asList(5));
        CFG.game.getCiv(1).civGameData.industry.embargo345 = new HashSet<>(Arrays.asList(5));
        legacy(7, 1, 5);
        legacy(9, 1, 5);
        expect(!Dip345.attache(1, 5) && !Dip345.embargoed(1, 5), "旧回调 $7、$9 对亡国目标同样移除");
        expect(Dip400.doAttache(1, 5) != null && Dip400.doEmbargo(1, 5) != null, "亡国目标仍不能新派武官、新禁运");

        // P2-7：接触判断出错时按“没有接触”处理
        world();
        DiplomaticIntel.fail = true;
        expect(!Dip400.known(1, 2), "known 出错返回 false");
        DiplomaticIntel.fail = false;

        // P2-8：库存读取出错不抛异常
        world();
        Equipment.failStock = true;
        String why = Dip400.doLend(1, 3, new int[] {1, 0, 0, 0, 0, 0});
        Equipment.failStock = false;
        expect(why != null && why.startsWith("库存或外交条件已变化"), "库存读取失败整笔拒绝 " + why);

        // P2-9：贸易面板打不开时回到外交面板
        world();
        DipDesk400.open(2);
        TradeDesk400.failEnter = true;
        press("trade", DipData400.ACT_TRADE);
        expect(DipDesk400.open && DipDesk400.target == 2 && !TradeDesk400.open, "贸易打不开时回到该国的外交面板");
        TradeDesk400.failEnter = false;
        System.out.println("ok 审查修复：防连点与二次确认、确认文案、政党滚动、拖动按下态、入口改选、取消链、亡国召回解禁、容错、贸易失败返回");
    }

    // ------------------------------------------------------------------ 主流程

    // ------------------------------------------------------------------ 7. 顶部 HUD“外交”页签直达面板与总览按钮

    /**
     * Dept314.diplomacy(I)V 的两步：先试面板，打不开再走旧菜单（Dept314 在宿主里是只带 name 的替身，
     * 真实方法体由 check_dex.py 核对：openTab 在前、Vol340.diplomacy 在后且各一次）。
     */
    static void tab(int self) {
        if (!DipDesk400.openTab(self)) Vol340.diplomacy(self);
    }

    static void hudTab() {
        screen(2400, 1080, 2.75f, 0, 0);
        // 第一次：没有上次的国家，落到列表第一项；不走旧菜单
        world();
        tab(1);
        expect(DipDesk400.open && DipDesk400.target == DipDesk400.countries.get(0).civ && Vol340.calls.isEmpty(),
                "外交页签：无上次国家时打开面板并选第一项，不调用旧菜单");
        // 记住上次选的国家：选 5、关闭、再从页签进来仍是 5（关闭不清 last400）
        DipDesk400.select(5);
        eq(5, DipDesk400.last400, "select 写入 last400");
        DipDesk400.close();
        eq(5, DipDesk400.last400, "close 不清 last400");
        tab(1);
        expect(DipDesk400.open && DipDesk400.target == 5 && Vol340.calls.isEmpty(), "外交页签：回到上次的国家");
        // 面板内换国家，last400 跟着走
        DipDesk400.select(4);
        eq(4, DipDesk400.last400, "换国家后 last400 更新");
        DipDesk400.select(0);
        eq(4, DipDesk400.last400, "select(0) 不写 last400");
        // 上次的国家就是本国：当作没有，落第一项且没有“本国不能对自己外交”的提示
        world();
        DipDesk400.last400 = 1;
        tab(1);
        expect(DipDesk400.open && DipDesk400.target == DipDesk400.countries.get(0).civ && DipDesk400.target != 1,
                "外交页签：上次国家是本国时回落第一项");
        expect(DipDesk400.liveNotice() == null, "回落第一项不带“本国不能对自己外交”提示");
        // 上次的国家已不存在：回落第一项
        world();
        DipDesk400.last400 = 99;
        tab(1);
        expect(DipDesk400.open && DipDesk400.target > 0 && DipDesk400.target != 99 && Vol340.calls.isEmpty(),
                "外交页签：上次国家已失效时回落第一项");
        // 屏幕放不下：回落旧的三行菜单，面板不打开
        world();
        screen(640, 360, 2f, 0, 0);
        DipDesk400.last400 = 3;
        tab(1);
        expect(!DipDesk400.open && Vol340.calls.equals(java.util.Arrays.asList("diplomacy 1")), "外交页签：屏幕放不下时回落旧菜单 " + Vol340.calls);
        // 非下令阶段：面板拒绝打开，同样回落旧菜单
        world();
        screen(2400, 1080, 2.75f, 0, 0);
        FrontRoster.player = -1;
        tab(1);
        expect(!DipDesk400.open && Vol340.calls.equals(java.util.Arrays.asList("diplomacy 1")), "外交页签：无法打开时回落旧菜单");
        // dispose 清零
        world();
        DipDesk400.open(5);
        DipDesk400.dispose();
        eq(0, DipDesk400.last400, "dispose 清零 last400");

        // 头部文本
        world();
        String text = DipData400.points(1);
        expect(text.startsWith("政治点 ") && text.contains(" · 外交点 "), "头部保留原有文案 " + text);
        expect(text.contains(" · 世界紧张度 42%"), "头部含世界紧张度（四舍五入取整）" + text);
        expect(text.endsWith(" · 志愿军 1/3"), "有名额时志愿军放在最后 " + text);
        Vol340.limit = 0;
        text = DipData400.points(1);
        expect(text.endsWith("世界紧张度 42%") && !text.contains("志愿军"), "没有志愿军名额时不写这一段 " + text);
        WorldTension.value = 7.5f;
        expect(DipData400.points(1).contains("世界紧张度 8%"), "紧张度 7.5 四舍五入为 8");
        Vol340.limit = 3;
        WorldTension.value = 42.4f;
        screen(2400, 1080, 2.75f, 0, 0);
        DipDesk400.open(3);
        Draw.clear();
        DipDesk400.draw(BATCH);
        String expected = DipView400.fit(DipData400.points(1), DipDesk400.layout().statsW);
        boolean header = false;
        for (Object[] t : Draw.texts) header |= expected.equals(t[0]);
        expect(header && expected.startsWith("政治点 ") && expected.contains("世界紧张度"),
                "头部绘制 fit 之后的点数文案，优先级高的在前（宿主的字宽按整字号估算，窄时只截尾）：" + expected);

        // 总览按钮：位置、尺寸、不压坏布局；点击后关闭面板并打开旧菜单
        for (int[] s : SCREENS) {
            world();
            screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
            String tag = s[0] + "x" + s[1] + "@" + s[2];
            expect(DipDesk400.open(3), tag + " 面板应能打开");
            DipLayout400.Layout l = DipDesk400.layout();
            DipLayout400.Hot ov = hot(DipLayout400.HOT_OVERVIEW, 0, 0);
            DipLayout400.Hot close = hot(DipLayout400.HOT_CLOSE, 0, 0);
            expect(ov != null && close != null, tag + " 总览按钮存在");
            eq(Math.max(l.dp48, DipLayout400.dp(s[2] / 100f, 88)), ov.w, tag + " 总览按钮宽 88 dp（不小于 48 dp）");
            eq(close.x - l.dp8, ov.x + ov.w, tag + " 总览按钮在关闭左侧，间距 8 dp");
            expect(ov.y == close.y && ov.h == close.h, tag + " 总览与关闭同高同行");
            expect(l.statsW >= DipLayout400.dp(s[2] / 100f, 120) && l.statsX + l.statsW <= ov.x - l.dp8 + 1,
                    tag + " 点数文字区不压到总览按钮 statsW=" + l.statsW);
            expect(DipLayout400.usable(DipDesk400.params()), tag + " usable 仍成立");
            checkGeometry(l, tag + " 含总览按钮");
            checkDraw(tag + " 含总览按钮");
            Draw.clear();
            DipDesk400.draw(BATCH);
            boolean label = false;
            for (Object[] t : Draw.texts) label |= "总览 ›".equals(t[0]);
            expect(label, tag + " 绘制出“总览 ›”");
        }
        world();
        screen(2400, 1080, 2.75f, 0, 0);
        DipDesk400.open(3);
        tap(hot(DipLayout400.HOT_OVERVIEW, 0, 0));
        expect(!DipDesk400.open && Vol340.calls.equals(java.util.Arrays.asList("diplomacy 1")), "点总览：关闭面板并打开旧菜单 " + Vol340.calls);
        eq(3, DipDesk400.last400, "点总览不清 last400");
        System.out.println("ok 外交页签直达面板、头部紧张度与志愿军、总览按钮");
    }

    public static void main(String[] args) throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        layoutSuite();
        parity();
        doubleTap();
        confirmation();
        lend();
        guarantee();
        volunteers();
        trade();
        modal();
        fixes();
        hudTab();
        System.out.println("PASS DipProbe");
    }
}
