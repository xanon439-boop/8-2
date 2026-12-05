package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import sun.misc.Unsafe;

/**
 * 贸易整屏面板回归（JVM 离线，使用真实的 Trade339、CampaignTrade、Law341、TradeLaw399s 与 TradeBudget399s）。
 *  1. 四种屏幕下所有可点区域不小于 48 dp、互不重叠、不出屏、避开安全区；
 *  2. “+/−”、法案卡片、预算控件、自动贸易开关写入的状态与旧菜单回调一致；
 *  3. 面板打开时触控、滚轮和返回键全部被拦截，关闭后原样放行；
 *  4. 绘制不越界，绘制失败时回落到原菜单；
 *  5. 第二轮：通知区、屏幕变化回落、法案页探测、法案二次确认、第二指取消、滚动条与“更多”菜单。
 */
public final class DeskProbe {
    private static final int BUYER = 1;
    private static final int STEEL = 0;
    private static final int TURN = 100;
    private static final int PRICE = 1500;
    private static final int[] SELLERS = {2, 3, 4, 5, 6};
    private static final String[] KEYS = {"", "ID1", "ID2", "ID3", "ID4", "ID5", "ID6"};
    private static final String[] TAGS = {"", "T1", "T2", "T3", "T4", "T5", "T6"};
    private static final int[] DOMESTIC = {0, 100, 120, 90, 60, 150, 0};
    private static CampaignTrade.Market market;
    private static Object desk;
    private static Class<?> deskType;
    private static boolean failNextPreview;
    private static final LinkedBlockingQueue<Runnable> POSTS = new LinkedBlockingQueue<>();

    // ------------------------------------------------------------------ 反射小工具

    private static void set(Class<?> type, Object target, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object get(Class<?> type, Object target, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    private static void expect(boolean check, String failure) {
        if (!check) throw new AssertionError(failure);
    }

    private static boolean latestNotice(String part) throws Exception {
        var feed = (List<?>) get(Ui394.class, null, "feed");
        if (feed.isEmpty()) return false;
        Object item = feed.get(0);
        return ((String) get(item.getClass(), item, "original")).contains(part);
    }

    // ------------------------------------------------------------------ 夹具

    private static CampaignTrade.Result result(int turn, int domestic, int imported, int exported) {
        var result = new CampaignTrade.Result(turn);
        result.domestic[STEEL] = domestic;
        result.fixedSteel = domestic;
        result.imports[STEEL] = imported;
        result.exports[STEEL] = exported;
        result.demand[STEEL] = 5;
        return result;
    }

    private static void reserve(CampaignTrade.Result result, int nation) throws Exception {
        var migration = Class.forName(CampaignTrade.class.getPackageName() + ".TradeMarket399s");
        var reserve = migration.getDeclaredMethod("reserve", CampaignTrade.Result.class, int.class);
        reserve.setAccessible(true);
        reserve.invoke(null, result, nation);
    }

    private static void pinPreview() throws Exception {
        set(CampaignTrade.class, null, "preview", market);
        set(CampaignTrade.class, null, "previewGame", CFG.game);
        set(CampaignTrade.class, null, "previewTurn", Game_Calendar.TURN_ID);
    }

    /** 供 PreviewBridge 在预览被清空后重新注入同一份市场。 */
    public static void seedPreviewIfInvalidated() {
        try {
            var cached = CampaignTrade.class.getDeclaredField("preview");
            cached.setAccessible(true);
            if (market != null && cached.get(null) == null) {
                if (failNextPreview) {
                    failNextPreview = false;
                    throw new IllegalStateException("模拟预测重算失败");
                }
                pinPreview();
            }
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static IndustryRules.Country country(int nation) {
        return CFG.game.getCiv(nation).civGameData.industry;
    }

    /** 每次都从零重建：买方 + 五个卖家（其中 6 号没有余量，5 号没有航线）。 */
    private static void fresh() throws Exception {
        TradeDesk400.close();
        failNextPreview = false;
        MenuSurface.fail = false;
        for (int i = 1; i < CFG.game.getCivsSize(); i++) CFG.game.getCiv(i).civGameData.industry = new IndustryRules.Country();
        Game.WAR.clear();
        Game_Calendar.TURN_ID = TURN;
        AoCGame.LEFT = AoCGame.RIGHT = AoCGame.TOP = AoCGame.BOTTOM = 0;
        var memory = Unsafe.class.getDeclaredField("theUnsafe");
        memory.setAccessible(true);
        market = (CampaignTrade.Market) ((Unsafe) memory.get(null)).allocateInstance(CampaignTrade.Market.class);
        int n = CFG.game.getCivsSize();
        var results = new CampaignTrade.Result[n];
        var countries = new IndustryRules.Country[n];
        var tags = new HashMap<String, Integer>();
        var identities = new HashMap<String, Integer>();
        var cache = new HashMap<String, Object>();
        for (int i = 1; i < n; i++) {
            countries[i] = country(i);
            CampaignTrade.Result actual = i == BUYER ? result(TURN, 100, 27, 20) : result(TURN, DOMESTIC[i], 0, 16);
            if (i == BUYER) actual.demand[STEEL] = 80;
            var preview = i == BUYER ? actual : result(TURN + 1, DOMESTIC[i], 0, 16);
            reserve(actual, i);
            if (preview != actual) reserve(preview, i);
            countries[i].materialResult = actual;
            results[i] = preview;
            countries[i].tradeIdentity = KEYS[i];
            tags.put(TAGS[i], i);
            identities.put(KEYS[i], i);
            if (i != BUYER) cache.put(BUYER + "/" + i + "/false/", i == 5 ? null : TradeRoutes.LAND);
        }
        var type = CampaignTrade.Market.class;
        set(type, market, "game", CFG.game);
        set(type, market, "turn", TURN + 1);
        set(type, market, "results", results);
        set(type, market, "countries", countries);
        set(type, market, "marketKeys", KEYS);
        set(type, market, "countryTags", TAGS);
        set(type, market, "tags", tags);
        set(type, market, "identities", identities);
        int[] factories = new int[n];
        java.util.Arrays.fill(factories, 20);
        factories[0] = 0;
        set(type, market, "factories", factories);
        set(type, market, "initialFactories", factories.clone());
        set(type, market, "ships", new int[n]);
        set(type, market, "routeCache", cache);
        var routes = ((Unsafe) memory.get(null)).allocateInstance(TradeRoutes.class);
        set(TradeRoutes.class, routes, "portRoom", new HashMap<>());
        set(type, market, "routes", routes);
        set(type, market, "openOrders", Map.of());
        set(type, market, "locked", new java.util.BitSet());
        set(type, market, "receiptZones", Map.of());
        pinPreview();
        deskType = Class.forName(CampaignTrade.class.getName() + "$Desk");
        var constructor = deskType.getDeclaredConstructor(IndustryUi.Panel.class);
        constructor.setAccessible(true);
        desk = constructor.newInstance((Object) null);
        TradeDesk400.subpage = 0;
        TradeDesk400.open = false;
        TradeDesk400.tab = 0;
        TradeDesk400.sortMode = 0;
        TradeDesk400.scroll = 0;
        CFG.toast.message = null;
        PoliticalPower.set(BUYER, 0);
        CFG.game.getCiv(BUYER).civGameData.iEconomyLaw = 0;
        CFG.game.getCiv(BUYER).war = false;
    }

    private static void screen(int w, int h, float density, int left, int right) {
        CFG.GAME_WIDTH = w;
        CFG.GAME_HEIGHT = h;
        CFG.DENSITY = density;
        CFG.TEXT_HEIGHT = Math.round(14 * density);
        CFG.PADDING = Math.round(2.5f * density);
        AoCGame.LEFT = left;
        AoCGame.RIGHT = right;
    }

    private static void enter() throws Exception {
        Method m = TradeDesk400.class.getDeclaredMethod("enter", deskType);
        m.setAccessible(true);
        m.invoke(null, desk);
        expect(TradeDesk400.open, "面板应当打开");
    }

    private static int[] orders(int seller) throws Exception {
        Object key = market.key(seller);
        return (int[]) call(desk, "existing", new Class<?>[] {String.class}, key);
    }

    private static String snapshot() throws Exception {
        var c = country(BUYER);
        var sb = new StringBuilder();
        for (int s : SELLERS) {
            int[] o = orders(s);
            sb.append(s).append('=').append(o == null ? "-" : java.util.Arrays.toString(o)).append(';');
        }
        sb.append("manual=").append(c.tradeManual323).append(";noauto=").append(c.tradeNoAuto324)
                .append(";budget=").append(c.autoImportBudgetPlusOne399s)
                .append(";law=").append(c.tradeLaw341).append(";pp=").append(PoliticalPower.get(BUYER))
                .append(";names=").append(c.materialOrderNames);
        return sb.toString();
    }

    // ------------------------------------------------------------------ 触控

    private static TradeDeskLayout400.Hot find(int id, int arg) {
        for (var h : TradeDesk400.layout().hots) if (h.id == id && h.arg == arg) return h;
        throw new AssertionError("布局里没有可点区域 " + id + "/" + arg);
    }

    private static void tap(TradeDeskLayout400.Hot h) {
        int x = h.x + h.w / 2;
        int y = h.y + h.h / 2;
        expect(TradeDesk400.down(x, y, 0), "按下被面板接收");
        expect(TradeDesk400.up(x, y, 0), "抬起被面板接收");
    }

    private static int rowOf(int seller) {
        for (int i = 0; i < TradeDesk400.sellers.size(); i++) if (TradeDesk400.sellers.get(i).civ == seller) return i;
        throw new AssertionError("卖家表里没有 " + seller);
    }

    private static void ensureVisible(int index) {
        var layout = TradeDesk400.layout();
        while (index < layout.firstRow || index >= layout.firstRow + layout.visibleRows) {
            TradeDesk400.scroll = index < layout.firstRow ? index : index - layout.visibleRows + 1;
            layout = TradeDesk400.layout();
        }
    }

    private static void tapRow(int id, int seller) {
        int index = rowOf(seller);
        ensureVisible(index);
        tap(find(id, index));
    }

    // ------------------------------------------------------------------ 1. 布局

    private static final float[][] SCREENS = {
        {1280, 720, 2f, 0, 0}, {1920, 1080, 2.625f, 0, 0}, {2400, 1080, 2.75f, 0, 0}, {2340, 1080, 3f, 132, 66},
        {1000, 900, 2f, 0, 0}
    };

    /**
     * 允许回落紧凑工作台的屏幕，必须在此逐个列出：宽 x 高 @ 密度。
     * 1000×900@2 的概况卡（8 dp 间距）放不下 9 项数字，按设计回落；其余屏幕一律要求整屏可用。
     */
    private static final float[][] FALLBACK_SCREENS = {{1000, 900, 2f}};

    private static boolean fallbackScreen(float[] s) {
        for (float[] f : FALLBACK_SCREENS) if (f[0] == s[0] && f[1] == s[1] && f[2] == s[2]) return true;
        return false;
    }

    private static void layoutChecks() {
        int checked = 0;
        for (float[] s : SCREENS) {
            for (int tab : new int[] {0, 5, TradeDeskLayout400.LAW_TAB}) {
                for (int rows : new int[] {0, 3, 12}) {
                    for (int scroll : new int[] {0, 4, 99}) {
                        var p = new TradeDeskLayout400.Params();
                        p.width = (int) s[0];
                        p.height = (int) s[1];
                        p.density = s[2];
                        p.left = (int) s[3];
                        p.right = (int) s[4];
                        p.textHeight = Math.round(14 * s[2]);
                        p.padding = Math.round(2.5f * s[2]);
                        p.tab = tab;
                        p.rowCount = rows;
                        p.scroll = scroll;
                        if (fallbackScreen(s)) {
                            expect(!TradeDeskLayout400.usable(p), "列入回落名单的屏幕应回落紧凑工作台 " + s[0] + "x" + s[1]);
                            continue;
                        }
                        expect(TradeDeskLayout400.usable(p), "屏幕应当能放下面板 " + s[0] + "x" + s[1]);
                        var l = TradeDeskLayout400.compute(p);
                        hotRules(p, l, s);
                        checked += l.hots.size();
                    }
                }
            }
        }
        var tiny = new TradeDeskLayout400.Params();
        tiny.width = 800;
        tiny.height = 300;
        tiny.density = 2f;
        expect(!TradeDeskLayout400.usable(tiny), "放不下时必须回落到旧菜单");
        var squat = tiny.copy();
        squat.width = 1000;
        squat.height = 600;
        expect(!TradeDeskLayout400.usable(squat), "窄而矮的屏幕放不下两行卖家，同样回落到旧菜单");
        var narrow = tiny.copy();
        narrow.width = 1000;
        narrow.height = 900;
        narrow.textHeight = 28;
        narrow.padding = 5;
        expect(!TradeDeskLayout400.usable(narrow) && fallbackScreen(new float[] {1000, 900, 2f}),
                "1000×900@2 的概况卡放不下 9 项数字，按设计回落紧凑工作台（8 dp 间距仅用于整屏布局）");
        System.out.println("布局：" + checked + " 个可点区域全部合格");
    }

    private static void hotRules(TradeDeskLayout400.Params p, TradeDeskLayout400.Layout l, float[] s) {
        int dp48 = TradeDeskLayout400.dp(p.density, 48);
        int dp8 = TradeDeskLayout400.dp(p.density, 8);
        String where = s[0] + "x" + s[1] + " tab " + p.tab + " rows " + p.rowCount + " scroll " + p.scroll;
        int minX = p.left;
        int maxX = p.width - p.right;
        for (int i = 0; i < l.hots.size(); i++) {
            var a = l.hots.get(i);
            expect(a.w >= dp48 && a.h >= dp48, "点击区小于 48 dp：" + a.id + "/" + a.arg + " " + a.w + "x" + a.h + " " + where);
            expect(a.x >= minX && a.x + a.w <= maxX && a.y >= p.top && a.y + a.h <= p.height - p.bottom,
                    "点击区出了安全区：" + a.id + "/" + a.arg + " " + where);
            for (int j = i + 1; j < l.hots.size(); j++) {
                var b = l.hots.get(j);
                boolean overlapX = a.x < b.x + b.w && b.x < a.x + a.w;
                boolean overlapY = a.y < b.y + b.h && b.y < a.y + a.h;
                expect(!(overlapX && overlapY), "点击区重叠：" + a.id + "/" + a.arg + " 与 " + b.id + "/" + b.arg + " " + where);
                int gapX = Math.max(b.x - (a.x + a.w), a.x - (b.x + b.w));
                int gapY = Math.max(b.y - (a.y + a.h), a.y - (b.y + b.h));
                if (overlapY) expect(gapX >= dp8, "横向间距小于 8 dp：" + a.id + "/" + a.arg + " 与 " + b.id + "/" + b.arg + " " + where);
                if (overlapX) expect(gapY >= dp8, "纵向间距小于 8 dp：" + a.id + "/" + a.arg + " 与 " + b.id + "/" + b.arg + " " + where);
            }
        }
        expect(l.noticeW >= TradeDeskLayout400.dp(p.density, TradeDeskLayout400.NOTICE_MIN_DP)
                && l.noticeH >= TradeDeskLayout400.NOTICE_LINES * (p.textHeight + p.padding)
                && l.noticeY >= l.bodyY + l.bodyH, "通知区放得下两行并在主区之下 " + where);
        if (p.tab == TradeDeskLayout400.LAW_TAB) {
            for (var h : l.hots) {
                if (h.id == TradeDeskLayout400.HOT_LAW) expect(h.y + h.h <= l.bodyY + l.bodyH, "法案卡盖到底栏 " + where);
            }
        }
        if (p.tab != TradeDeskLayout400.LAW_TAB) {
            expect(l.sbW >= TradeDeskLayout400.dp(p.density, 8), "滚动条至少 8 dp 宽 " + where);
            if (p.rowCount > l.visibleRows) {
                expect(l.thumbH > 0 && l.thumbY >= l.sbY && l.thumbY + l.thumbH <= l.sbY + l.sbH, "滑块在轨道内 " + where);
                for (var h : l.hots) {
                    if (h.id == TradeDeskLayout400.HOT_PLUS) expect(h.x + h.w <= l.sbX, "加号不压滚动条 " + where);
                }
            } else {
                expect(l.thumbH == 0, "不需要滚动时没有滑块 " + where);
            }
            expect(l.visibleRows >= 2, "至少能看到两行卖家 " + where + " 实际 " + l.visibleRows);
            expect(l.nameW >= dp48, "国名列太窄 " + where);
            expect(l.cardY >= l.bodyY && l.cardY + l.cardH <= l.footY, "概况卡出了主区 " + where);
            expect(l.statsH >= 0, where);
            int rows = Math.min(l.visibleRows, Math.max(0, p.rowCount - l.firstRow));
            long plus = l.hots.stream().filter(h -> h.id == TradeDeskLayout400.HOT_PLUS).count();
            expect(plus == rows, "加号数量应等于可见行数 " + where);
            expect(l.listY + rows * l.rowStep - l.dp8 <= l.tableY + l.tableH, "卖家行出了表格 " + where);
        }
    }

    // ------------------------------------------------------------------ 2. 写入与旧菜单一致

    private static int menuRow(String fragment) {
        for (int i = 0; i < OrderMenu.rows.size(); i++) if (OrderMenu.rows.get(i).contains(fragment)) return i;
        throw new AssertionError("菜单里没有 «" + fragment + "»：" + OrderMenu.rows);
    }

    private static void menuClick(String fragment) {
        int i = menuRow(fragment);
        expect(OrderMenu.clickable.get(i), "菜单项不可点：" + fragment);
        OrderMenu.onPick.choose(i);
    }

    private static void menuClickExact(String label) {
        for (int i = 0; i < OrderMenu.rows.size(); i++) {
            if (OrderMenu.rows.get(i).equals(label)) {
                OrderMenu.onPick.choose(i);
                return;
            }
        }
        throw new AssertionError("菜单里没有 " + label);
    }

    private static void ordersAndAvailability() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        enter();
        tapRow(TradeDeskLayout400.HOT_PLUS, 2);
        tapRow(TradeDeskLayout400.HOT_PLUS, 2);
        tapRow(TradeDeskLayout400.HOT_PLUS, 3);
        tapRow(TradeDeskLayout400.HOT_MINUS, 2);
        expect(orders(2)[STEEL] == 1 && orders(3)[STEEL] == 1, "真实工单按供应方分别结算");
        expect(TradeDesk400.sellers.get(rowOf(2)).mine == 1 && TradeDesk400.sellers.get(rowOf(3)).mine == 1,
                "面板刷新后显示新的批数");
        tapRow(TradeDeskLayout400.HOT_MINUS, 2);
        tapRow(TradeDeskLayout400.HOT_MINUS, 3);
        expect(orders(2) == null && orders(3) == null, "取消到零后真实工单消失");

        Game.WAR.add((long) BUYER * 100 + 3);
        TradeDesk400.rebuild(true);
        var warRow = TradeDesk400.sellers.get(rowOf(3));
        expect(!warRow.canPlus && "战争中".equals(warRow.reason) && !warRow.tradable, "战争国灰显并写明原因");
        String before = snapshot();
        tapRow(TradeDeskLayout400.HOT_PLUS, 3);
        expect(before.equals(snapshot()) && TradeDesk400.liveNotice().contains("不可交易"), "战争期间拒绝增加");
        var noRoute = TradeDesk400.sellers.get(rowOf(5));
        expect(!noRoute.canPlus && noRoute.route == 0 && "无陆路或海路".equals(noRoute.reason), "无航线的国家灰显");
        expect(TradeDesk400.sellers.stream().noneMatch(r -> r.civ == 6), "没有余量也没有订单的国家不列出");
    }

    private static void budgetParity() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        var field = IndustryRules.Country.class.getDeclaredField("autoImportBudgetPlusOne399s");
        field.setAccessible(true);
        List<Integer> expected = List.of(20, 21, 26, 21, 1, 2, 0);
        // 面板：步进按钮和滑条
        fresh();
        enter();
        List<Integer> panel = new ArrayList<>();
        tap(find(TradeDeskLayout400.HOT_BUDGET_MINUS, 0));
        panel.add(field.getInt(country(BUYER)));
        tap(find(TradeDeskLayout400.HOT_BUDGET_PLUS, 0));
        panel.add(field.getInt(country(BUYER)));
        // 增加 5 座 / 减少 5 座：步进键各点五次
        for (int i = 0; i < 5; i++) tap(find(TradeDeskLayout400.HOT_BUDGET_PLUS, 0));
        panel.add(field.getInt(country(BUYER)));
        for (int i = 0; i < 5; i++) tap(find(TradeDeskLayout400.HOT_BUDGET_MINUS, 0));
        panel.add(field.getInt(country(BUYER)));
        sliderTo(0);
        panel.add(field.getInt(country(BUYER)));
        tap(find(TradeDeskLayout400.HOT_BUDGET_PLUS, 0));
        panel.add(field.getInt(country(BUYER)));
        sliderTo(TradeDesk400.snap.budgetMax + 1);
        panel.add(field.getInt(country(BUYER)));
        expect(expected.equals(panel), "预算写入应保留独立的零座和不限：" + panel);
        // 滑条拖动过程只预览，松手才写入
        sliderTo(7, false);
        expect(field.getInt(country(BUYER)) == 0, "拖动中不写入");
        expect(TradeDesk400.sliderPos == 7, "拖动中滑条预览");
        endSlider(7);
        expect(field.getInt(country(BUYER)) == 8, "松手后写入 7 座");
        System.out.println("预算写入：" + panel);
    }

    private static int current() throws Exception {
        Method m = TradeBudget399s.class.getDeclaredMethod("current", deskType);
        m.setAccessible(true);
        return (Integer) m.invoke(null, desk);
    }

    private static int sliderX(int pos) {
        var l = TradeDesk400.layout();
        int steps = TradeDesk400.snap.budgetMax + 1;
        return l.sliderCenter(pos, steps);
    }

    private static void sliderTo(int pos) {
        sliderTo(pos, true);
    }

    private static void sliderTo(int pos, boolean release) {
        var l = TradeDesk400.layout();
        int y = l.sliderY + l.sliderH / 2;
        expect(TradeDesk400.down(l.sliderX + 3, y, 0), "按下滑条");
        TradeDesk400.move(sliderX(pos), y, 0);
        expect(TradeDesk400.sliderPos == pos, "滑条落在 " + pos + "，实际 " + TradeDesk400.sliderPos);
        if (release) endSlider(pos);
    }

    private static void endSlider(int pos) {
        var l = TradeDesk400.layout();
        TradeDesk400.up(sliderX(pos), l.sliderY + l.sliderH / 2, 0);
    }

    private static void lawParity() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        var nation = CFG.game.getCiv(BUYER);
        // 满足条件：部分动员、150 PP 以上 → 有限出口
        fresh();
        nation.civGameData.iEconomyLaw = 1;
        PoliticalPower.set(BUYER, 2 * PRICE);
        Law341.tradeMenu(BUYER, () -> {});
        OrderMenu.onPick.choose(menuRow("有限出口"));
        String legacy = snapshot() + ";turn=" + country(BUYER).tradeLawTurn341;
        fresh();
        nation.civGameData.iEconomyLaw = 1;
        PoliticalPower.set(BUYER, 2 * PRICE);
        enter();
        TradeDesk400.tab = TradeDeskLayout400.LAW_TAB;
        TradeDesk400.rebuild(false);
        tap(find(TradeDeskLayout400.HOT_LAW, 2));
        expect(country(BUYER).tradeLaw341 != 2 && TradeDesk400.confirmLaw == 2
                && PoliticalPower.get(BUYER) == 2 * PRICE, "第一次点按只进入确认，不颁布也不扣点");
        tap(find(TradeDeskLayout400.HOT_LAW, 2));
        String panel = snapshot() + ";turn=" + country(BUYER).tradeLawTurn341;
        expect(legacy.equals(panel), "换法写入必须一致\n" + legacy + "\n" + panel);
        expect(TradeDesk400.snap.laws.get(2).current && TradeDesk400.snap.lawHead.contains("有限出口"), "当前法案高亮");

        // 不满足条件：封闭经济需要战争
        String[] reasons = {"政治点数不足，需要 150 PP", "需要处于战争", "需要战时动员或总动员"};
        for (int scenario = 0; scenario < 3; scenario++) {
            fresh();
            nation.civGameData.iEconomyLaw = scenario == 1 ? 2 : 0;
            nation.war = scenario == 2;
            PoliticalPower.set(BUYER, scenario == 0 ? PRICE - 1 : 2 * PRICE);
            int law = scenario == 0 ? 1 : 3;
            Law341.tradeMenu(BUYER, () -> {});
            expect(OrderMenu.rows.get(law + 2).contains(reasons[scenario]), "独立法案菜单列出真实拒绝原因");
            OrderMenu.onPick.choose(law + 2);
            String stateLegacy = snapshot();
            fresh();
            nation.civGameData.iEconomyLaw = scenario == 1 ? 2 : 0;
            nation.war = scenario == 2;
            PoliticalPower.set(BUYER, scenario == 0 ? PRICE - 1 : 2 * PRICE);
            enter();
            TradeDesk400.tab = TradeDeskLayout400.LAW_TAB;
            TradeDesk400.rebuild(false);
            var card = TradeDesk400.snap.laws.get(law);
            tap(find(TradeDeskLayout400.HOT_LAW, law));
            expect(TradeDesk400.confirmLaw == -1, "条件不满足时不进入确认状态");
            expect(stateLegacy.equals(snapshot()), "场景 " + scenario + " 的状态必须一致\n" + stateLegacy + "\n" + snapshot());
            expect(reasons[scenario].equals(card.reason) && reasons[scenario].equals(TradeDesk400.liveNotice()),
                    "灰显法案卡片与底栏均显示相同原因：" + reasons[scenario]);
        }
        // 当前法案再点一次不扣点数
        fresh();
        PoliticalPower.set(BUYER, 2 * PRICE);
        enter();
        TradeDesk400.tab = TradeDeskLayout400.LAW_TAB;
        TradeDesk400.rebuild(false);
        int law0 = country(BUYER).tradeLaw341;
        tap(find(TradeDeskLayout400.HOT_LAW, law0));
        tap(find(TradeDeskLayout400.HOT_LAW, law0));
        expect(TradeDesk400.confirmLaw == -1 && "已是当前贸易法".equals(TradeDesk400.liveNotice()), "当前法案不进入确认");
        expect(PoliticalPower.get(BUYER) == 2 * PRICE && country(BUYER).tradeLaw341 == law0, "点当前法案不扣政治点");
        System.out.println("贸易法：卡片点击与旧菜单的状态和提示一致");
    }

    private static void autoControls() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        enter();
        expect(!country(BUYER).tradeManual323, "默认自动贸易开启");
        tap(find(TradeDeskLayout400.HOT_AUTO, 0));
        expect(country(BUYER).tradeManual323, "关闭自动贸易");
        int mask = country(BUYER).tradeNoAuto324;
        tap(find(TradeDeskLayout400.HOT_AUTO_RESOURCE, 0));
        expect(country(BUYER).tradeNoAuto324 == mask, "总开关关闭时不改每种资源偏好");
        tap(find(TradeDeskLayout400.HOT_AUTO, 0));
        tap(find(TradeDeskLayout400.HOT_AUTO_RESOURCE, 0));
        expect(!country(BUYER).tradeManual323 && country(BUYER).tradeNoAuto324 == (mask ^ 1), "恢复自动贸易，可只关闭钢铁");
    }

    // ------------------------------------------------------------------ 3. 拦截

    private static void blocking() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        expect(!TradeDesk400.down(5, 5, 0) && !TradeDesk400.move(5, 5, 0) && !TradeDesk400.up(5, 5, 0)
                && !TradeDesk400.cancel(0) && !TradeDesk400.scrolled(1f) && !TradeDesk400.keyDown(4)
                && !TradeDesk400.keyUp(4), "面板关闭时一切放行");
        enter();
        int[][] points = {{0, 0}, {5, 5}, {1200, 540}, {2399, 1079}, {-5, 3000}, {2300, 20}};
        for (int[] p : points) {
            expect(TradeDesk400.down(p[0], p[1], 0), "打开时按下被吞：" + p[0] + "," + p[1]);
            expect(TradeDesk400.move(p[0] + 3, p[1] + 3, 0) && TradeDesk400.up(p[0], p[1], 0), "移动与抬起被吞");
            expect(TradeDesk400.open, "点空白处不会关闭面板");
        }
        expect(TradeDesk400.down(700, 500, 1) && TradeDesk400.move(701, 501, 1) && TradeDesk400.up(700, 500, 1), "第二指被吞");
        expect(TradeDesk400.scrolled(-1f) && TradeDesk400.cancel(0) && TradeDesk400.keyDown(4) && TradeDesk400.keyDown(131),
                "滚轮、取消和返回键按下被吞");
        expect(TradeDesk400.keyDown(66) && TradeDesk400.keyUp(66)
                && TradeDesk400.keyDown(131) && TradeDesk400.keyUp(131) && TradeDesk400.open, "游戏快捷键被挡，F1 不关面板");
        expect(!TradeDesk400.keyDown(24) && !TradeDesk400.keyUp(24), "音量键仍交给系统");
        // 抬起没有对应按下（例如打开面板的那一次点击）不产生操作
        String before = snapshot();
        expect(TradeDesk400.up(5, 5, 0), "孤立抬起被吞");
        expect(before.equals(snapshot()), "孤立抬起不写入");
        // 拖动滚动后抬起不触发行内按钮
        var l = TradeDesk400.layout();
        var plus = find(TradeDeskLayout400.HOT_PLUS, 0);
        int x = plus.x + plus.w / 2;
        int y = plus.y + plus.h / 2;
        TradeDesk400.down(x, y, 0);
        TradeDesk400.move(x, y - 3 * l.rowStep, 0);
        TradeDesk400.up(x, y - 3 * l.rowStep, 0);
        expect(before.equals(snapshot()), "拖动不会误触加号");
        TradeDesk400.scroll = 0;
        // 返回键关闭面板，随后放行
        expect(TradeDesk400.keyUp(111) && !TradeDesk400.open, "真实 ESC 键码关闭面板");
        expect(!TradeDesk400.down(5, 5, 0), "关闭后触控放行给地图");
        // 关闭按钮
        enter();
        tap(find(TradeDeskLayout400.HOT_CLOSE, 0));
        expect(!TradeDesk400.open, "关闭按钮关闭面板");
        // 桌面失效：回合变化后面板自行关闭并吞掉这一次触控
        enter();
        Game_Calendar.TURN_ID++;
        expect(TradeDesk400.down(5, 5, 0) && !TradeDesk400.open, "过期的面板自行关闭");
        Game_Calendar.TURN_ID--;
        System.out.println("拦截：触控、滚轮、返回键、第二指与过期处理正确");
    }

    // ------------------------------------------------------------------ 4. 绘制与回落

    private static void drawing() throws Exception {
        for (float[] s : SCREENS) {
            if (fallbackScreen(s)) continue;
            screen((int) s[0], (int) s[1], s[2], (int) s[3], (int) s[4]);
            for (int tab = 0; tab < TradeDeskLayout400.TABS; tab++) {
                fresh();
                screen((int) s[0], (int) s[1], s[2], (int) s[3], (int) s[4]);
                enter();
                TradeDesk400.tab = tab;
                TradeDesk400.rebuild(false);
                Draw.clear();
                TradeDesk400.draw(new SpriteBatch());
                expect(TradeDesk400.open && !TradeDesk400.pendingReturn, "正常绘制不应回落");
                expect(!Draw.texts.isEmpty() && !Draw.rects.isEmpty(), "面板应当画出内容");
                for (int[] r : Draw.rects) {
                    expect(r[0] >= 0 && r[1] >= 0 && r[0] + r[2] <= CFG.GAME_WIDTH && r[1] + r[3] <= CFG.GAME_HEIGHT,
                            "矩形出屏 " + java.util.Arrays.toString(r) + " " + s[0] + "x" + s[1] + " tab " + tab);
                }
                for (Object[] t : Draw.texts) {
                    int x = (Integer) t[1];
                    int w = (Integer) t[3];
                    expect(x >= 0 && x + w <= CFG.GAME_WIDTH - (int) s[4] + 1 && w > 0, "文字出屏 " + t[0] + " " + x + "+" + w
                            + " " + s[0] + "x" + s[1] + " tab " + tab);
                }
                if (tab == 0) {
                    expect(texts("钢铁 · 卖家"), "表头写明原料");
                    expect(TradeDesk400.layout().visibleRows < 3 || texts("一个名字特别特别长的远方联合王国"), "长国名交给 UiLayout 截断 " + s[0] + "x" + s[1] + " rows "
                            + TradeDesk400.sellers.size() + " visible " + TradeDesk400.layout().visibleRows + " " + TradeDesk400.order());
                    expect(texts("战争中") || TradeDesk400.sellers.stream().noneMatch(r -> r.war), "灰显行写出原因");
                    expect(TradeDesk400.layout().statsH < CFG.TEXT_HEIGHT + CFG.PADDING || texts("本国概况 · 钢铁"), "概况卡标题");
                    expect(TradeDesk400.layout().statsH < (CFG.TEXT_HEIGHT + CFG.PADDING) * 4 || texts("国产可用"), "概况卡数值");
                }
                if (tab == TradeDeskLayout400.LAW_TAB) expect(texts("封闭经济") && texts("条件："), "四张法案卡");
            }
        }
        // 旧账：本期没有法定出口账时显示“—（旧账）”
        fresh();
        screen(2400, 1080, 2.75f, 0, 0);
        var legacyBuyer = result(TURN, 100, 27, 20);
        legacyBuyer.demand[STEEL] = 80;
        country(BUYER).materialResult = legacyBuyer;
        market.results[BUYER] = legacyBuyer;
        enter();
        Draw.clear();
        TradeDesk400.draw(new SpriteBatch());
        expect(TradeDesk400.snap.figures[STEEL].reserved < 0 && texts("—（旧账）"), "旧账显示 —（旧账）");
        for (int kind = 1; kind <= 3; kind++) {
            fresh();
            enter();
            OrderMenu.active = null;
            Draw.bomb = kind;
            try {
                TradeDesk400.draw(new SpriteBatch());
            } finally {
                Draw.bomb = 0;
            }
            expect(TradeDesk400.open && TradeDesk400.pendingReturn && OrderMenu.active == null,
                    "绘制异常在绘制结束后返回入口");
            Draw.clear();
            TradeDesk400.draw(new SpriteBatch());
            expect(Draw.rects.isEmpty() && Draw.texts.isEmpty(), "故障期间不继续绘制");
            expect(TradeDesk400.down(700, 500, 0), "返回前的首个触控由面板消费");
            expect(!TradeDesk400.open && !TradeDesk400.pendingReturn && OrderMenu.active == null
                    && latestNotice("暂时无法绘制"), "故障返回入口并显示诊断");
            expect(TradeDesk400.move(700, 505, 0) && TradeDesk400.up(700, 505, 0), "保护同手势剩余事件");
            expect(!TradeDesk400.down(5, 5, 0) && !TradeDesk400.up(5, 5, 0), "下一手势归还地图");
        }
        System.out.println("绘制：七个标签、四种屏幕与三类故障的安全返回");
    }

    private static boolean texts(String fragment) {
        for (Object[] t : Draw.texts) if (String.valueOf(t[0]).contains(fragment)) return true;
        return false;
    }

    // ------------------------------------------------------------------ 5. 排序、滚动与入口

    private static void sortingAndScroll() throws Exception {
        screen(1280, 720, 2f, 0, 0);
        fresh();
        enter();
        List<Integer> byVolume = new ArrayList<>();
        for (var r : TradeDesk400.sellers) byVolume.add(r.civ);
        // 可出口量由大到小，国家 4 无航线灰显排最后
        for (int i = 1; i < TradeDesk400.sellers.size(); i++) {
            var a = TradeDesk400.sellers.get(i - 1);
            var b = TradeDesk400.sellers.get(i);
            expect(a.tradable == b.tradable ? a.offered >= b.offered : a.tradable, "按可出口量排序 " + byVolume);
        }
        tap(find(TradeDeskLayout400.HOT_SORT_INFLUENCE, 0));
        for (int i = 1; i < TradeDesk400.sellers.size(); i++) {
            var a = TradeDesk400.sellers.get(i - 1);
            var b = TradeDesk400.sellers.get(i);
            expect(a.tradable == b.tradable ? a.influence >= b.influence : a.tradable, "按影响力排序");
        }
        expect(TradeDesk400.sortMode == 1, "排序方式已切换");
        // 写入后行序不跳位
        List<Integer> order = new ArrayList<>(TradeDesk400.order());
        tapRow(TradeDeskLayout400.HOT_PLUS, order.get(order.size() - 1) == 5 ? order.get(0) : order.get(order.size() - 1));
        expect(order.equals(TradeDesk400.order()), "写入后行序保持不变 " + order + " / " + TradeDesk400.order());
        // 竖向拖动滚动
        var l = TradeDesk400.layout();
        int total = TradeDesk400.sellers.size();
        expect(total > l.visibleRows, "720p 下卖家多于可见行，才需要滚动");
        int x = l.nameX + 10;
        int y = l.listY + l.rowStep * 2;
        TradeDesk400.down(x, y, 0);
        TradeDesk400.move(x, y - l.rowStep, 0);
        TradeDesk400.up(x, y - l.rowStep, 0);
        expect(TradeDesk400.scroll == 1, "向上拖一行，列表前进一行：" + TradeDesk400.scroll);
        TradeDesk400.scrolled(10f);
        TradeDesk400.scrolled(10f);
        TradeDesk400.scrolled(10f);
        expect(TradeDesk400.scroll == total - l.visibleRows, "滚动不会越过末行");
        TradeDesk400.scroll = 0;
        // 标签切换复位滚动并换表
        tap(find(TradeDeskLayout400.HOT_TAB, 1));
        expect(TradeDesk400.tab == 1 && TradeDesk400.scroll == 0, "切到石油标签");
        // “更多”：三个独立功能，返回同一新版面板
        for (String entry : new String[] {"炼油厂", "按国家浏览"}) {
            tap(find(TradeDeskLayout400.HOT_FOOT, 0));
            expect(!TradeDesk400.open && "贸易 · 更多".equals(OrderMenu.title) && OrderMenu.rows.size() == 3, "更多菜单：" + OrderMenu.title);
            expect(OrderMenu.rows.equals(List.of("炼油厂", "按国家浏览", "高级")), "更多菜单的三项：" + OrderMenu.rows);
            OrderMenu.back.run();
            expect(TradeDesk400.open, "更多菜单返回后回到面板");
            tap(find(TradeDeskLayout400.HOT_FOOT, 0));
            menuClickExact(entry);
            expect(!TradeDesk400.open && OrderMenu.title.contains(entry), entry + " 仍是原菜单：" + OrderMenu.title);
            OrderMenu.back.run();
            expect(TradeDesk400.open, entry + " 返回后回到面板");
        }
        tap(find(TradeDeskLayout400.HOT_FOOT, 0));
        menuClickExact("高级");
        expect(!TradeDesk400.open && OrderMenu.rows.stream().anyMatch(row -> row.contains("进口工单")), "高级保留订单");
        OrderMenu.back.run();
        expect(TradeDesk400.open, "高级返回同一新版工作台");
        System.out.println("排序、滚动、标签和三个独立功能入口正确");
    }

    private static void figures() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        enter();
        var f = TradeDesk400.snap.figures[STEEL];
        expect(f.domestic == 100 && f.demand == 80 && f.imports == 27 && f.exports == 20 && f.reserved == 50 && f.home == 50,
                "面板取数与旧页同一份账：" + f.domestic + "/" + f.demand + "/" + f.imports + "/" + f.exports + "/" + f.reserved + "/" + f.home);
        expect(TradeDesk400.snap.net[STEEL] == -3, "钢铁净值 -3（产 50 + 进 27 - 需 80）：" + TradeDesk400.snap.net[STEEL]);
        System.out.println("取数：产 100 · 需 80 · 进口 27 · 法定出口 50 · 实际出口 20 · 国产可用 50（净 -3）");
    }

    // ------------------------------------------------------------------ 6. 第二轮：通知区、屏幕变化、法案确认、滚动条

    private static String footerText() {
        var l = TradeDesk400.layout();
        StringBuilder all = new StringBuilder();
        for (Object[] t : Draw.texts) {
            int y = (Integer) t[2];
            if (y >= l.noticeY && y < l.noticeY + l.noticeH) {
                int x = (Integer) t[1];
                int w = (Integer) t[3];
                if (x + w <= l.noticeX) continue; // “更多”按钮上的字
                expect(x >= l.noticeX && x + w <= l.noticeX + l.noticeW, "通知文字出了通知区 " + t[0]);
                all.append(t[0]);
            }
        }
        return all.toString();
    }

    private static void draw() {
        Draw.clear();
        TradeDesk400.draw(new SpriteBatch());
    }

    /** 窄屏（472–512 dp）也要把完整的拒绝原因、额度提示和确认提示放进最多两行的通知区。 */
    private static void noticeBar() throws Exception {
        String longest = "";
        for (String law : Law341.TRADE) if (law.length() > longest.length()) longest = law;
        String[] samples = {
            "供应国当前不可交易 · 可以减少或取消旧工单",
            "工单已更新 · 下回合生效\n新增额度 1200，当前最多预计到货 1200",
            "工单已更新 · 下回合生效 · 新增额度 1200，当前最多预计到货 1200",
            "需要部分动员、战时动员或总动员", "需要战时动员或总动员", "政治点数不足，需要 150 PP",
            "再点一次「" + longest + "」颁布，花费 150 政治点；点别处取消",
            "操作没有完成，请重试", "贸易数据已过期，请重新打开"
        };
        int checked = 0;
        for (int widthDp = 472; widthDp <= 512; widthDp += 8) {
            for (float density : new float[] {2f, 2.75f, 3f}) {
                for (int heightDp : new int[] {640, 360}) {
                    int w = Math.round(widthDp * density);
                    int h = Math.round(heightDp * density);
                    fresh();
                    screen(w, h, density, 0, 0);
                    var p = TradeDesk400.params();
                    p.width = w;
                    p.height = h;
                    boolean usable = TradeDeskLayout400.usable(p);
                    if (!usable) {
                        // 放不下时必须走旧菜单，而不是画一个被截断的面板
                        expect(heightDp == 360, "竖屏 " + widthDp + "dp 应当放得下：" + h);
                        continue;
                    }
                    enter();
                    var l = TradeDesk400.layout();
                    for (String s : samples) {
                        TradeDesk400.notice(s);
                        int width = l.noticeW - l.dp8;
                        expect(TradeDeskView400.wrap(s, width).size() <= TradeDeskLayout400.NOTICE_LINES,
                                "通知超过两行：" + s + " 宽 " + widthDp + "dp x" + density);
                        draw();
                        String shown = footerText();
                        expect(shown.equals(s.replace("\n", "")), "通知应完整显示：" + s + " / " + shown);
                        checked++;
                    }
                    TradeDesk400.close();
                }
            }
        }
        expect(checked > 0, "窄屏通知用例不应为空");
        System.out.println("通知区：472–512 dp 窄屏共 " + checked + " 次，最多两行且完整显示");
    }

    private static void screenChange() throws Exception {
        fresh();
        screen(2400, 1080, 2.75f, 0, 0);
        enter();
        draw();
        expect(!Draw.texts.isEmpty() && !TradeDesk400.layout().compact, "正常屏幕保持整屏");
        screen(1280, 720, 2f, 0, 0);
        draw();
        expect(TradeDesk400.open && !TradeDesk400.layout().compact, "640×360dp 保持整屏");
        screen(800, 420, 2f, 0, 0);
        draw();
        expect(TradeDesk400.open && TradeDesk400.layout().compact && !Draw.texts.isEmpty(), "缩小进入可操作的紧凑工作台");
        tap(find(TradeDeskLayout400.HOT_COMPACT_PAGE, 0));
        expect(find(TradeDeskLayout400.HOT_AUTO, 0).w > 0, "紧凑页能切自动贸易");
        screen(2400, 1080, 2.75f, 0, 0);
        draw();
        expect(TradeDesk400.open && !TradeDesk400.layout().compact, "放大返回常规布局");
        System.out.println("屏幕变化：常规与紧凑布局切换");
    }

    private static void lawProbe() throws Exception {
        int fails = 0;
        int lawOnly = 0;
        int ok = 0;
        for (int widthDp = 472; widthDp <= 1100; widthDp += 12) {
            for (int heightDp = 260; heightDp <= 440; heightDp += 6) {
                for (float density : new float[] {2f, 3f}) {
                    var p = new TradeDeskLayout400.Params();
                    p.width = Math.round(widthDp * density);
                    p.height = Math.round(heightDp * density);
                    p.density = density;
                    p.textHeight = Math.round(14 * density);
                    p.padding = Math.round(2.5f * density);
                    boolean usable = TradeDeskLayout400.usable(p);
                    var q = p.copy();
                    q.tab = TradeDeskLayout400.LAW_TAB;
                    var law = TradeDeskLayout400.compute(q);
                    int touch = law.dp48;
                    boolean lawFine = true;
                    for (var h : law.hots) {
                        if (h.id != TradeDeskLayout400.HOT_LAW) continue;
                        if (h.h < touch || h.y + h.h > law.bodyY + law.bodyH) lawFine = false;
                    }
                    if (usable) {
                        expect(lawFine, "usable 通过时法案卡必须不盖底栏 " + widthDp + "x" + heightDp + " d" + density);
                        ok++;
                    } else if (!lawFine) {
                        lawOnly++;
                    } else {
                        fails++;
                    }
                }
            }
        }
        expect(ok > 0 && lawOnly > 0, "扫描应当既有通过也有仅因法案页被拒的尺寸：" + ok + "/" + lawOnly);
        System.out.println("法案页探测：通过 " + ok + "，因法案页被拒 " + lawOnly + "，其他原因被拒 " + fails);
    }

    private static void lawConfirm() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        var nation = CFG.game.getCiv(BUYER);
        fresh();
        nation.civGameData.iEconomyLaw = 1;
        PoliticalPower.set(BUYER, 2 * PRICE);
        enter();
        TradeDesk400.tab = TradeDeskLayout400.LAW_TAB;
        TradeDesk400.rebuild(false);
        int before = country(BUYER).tradeLaw341;
        // 第一次：进入确认，高亮，通知说明，不写入
        tap(find(TradeDeskLayout400.HOT_LAW, 2));
        expect(TradeDesk400.confirmLaw == 2 && country(BUYER).tradeLaw341 == before && PoliticalPower.get(BUYER) == 2 * PRICE, "第一次点按只进确认");
        draw();
        expect(texts("再点一次颁布 · 150 政治点") && footerText().contains("再点一次「"), "卡片高亮并在通知区说明：" + footerText());
        // 点别处取消：点标签（回到法案页）、点空白
        tap(find(TradeDeskLayout400.HOT_TAB, TradeDeskLayout400.LAW_TAB));
        expect(TradeDesk400.confirmLaw == -1, "点别处取消确认");
        tap(find(TradeDeskLayout400.HOT_LAW, 2));
        expect(TradeDesk400.confirmLaw == 2, "重新进入确认");
        TradeDesk400.down(3, 3, 0);
        TradeDesk400.up(3, 3, 0);
        expect(TradeDesk400.confirmLaw == -1 && country(BUYER).tradeLaw341 == before, "点空白处取消，仍未写入");
        // 换一张卡：确认转移，不颁布
        tap(find(TradeDeskLayout400.HOT_LAW, 2));
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(TradeDesk400.confirmLaw == 1 && country(BUYER).tradeLaw341 == before, "换卡后确认转移");
        // 3 秒超时：过期后的第二次点按只是重新进入确认
        TradeDesk400.confirmAt -= TradeDesk400.CONFIRM_MS + 100;
        draw();
        expect(!TradeDesk400.confirmLive() && !texts("再点一次颁布"), "超时后确认失效，卡片恢复");
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(TradeDesk400.confirmLaw == 1 && country(BUYER).tradeLaw341 == before && PoliticalPower.get(BUYER) == 2 * PRICE,
                "超时后再点只是重新确认");
        // 3 秒内第二次：颁布，扣 150 PP
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(country(BUYER).tradeLaw341 == 1 && PoliticalPower.get(BUYER) == PRICE && TradeDesk400.confirmLaw == -1, "确认后颁布并扣点");
        // 政治点不足：直接给原因，不进入确认
        fresh();
        PoliticalPower.set(BUYER, PRICE - 1);
        enter();
        TradeDesk400.tab = TradeDeskLayout400.LAW_TAB;
        TradeDesk400.rebuild(false);
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(TradeDesk400.confirmLaw == -1 && "政治点数不足，需要 150 PP".equals(TradeDesk400.liveNotice()), "点数不足不进入确认并给原因");
        draw();
        expect(footerText().contains("政治点数不足"), "原因显示在通知区");
        System.out.println("法案确认：二次点按、点别处取消、3 秒超时、条件不足均正确");
    }

    private static void cancelPointer() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        enter();
        var plus = find(TradeDeskLayout400.HOT_PLUS, 0);
        int x = plus.x + plus.w / 2;
        int y = plus.y + plus.h / 2;
        String before = snapshot();
        // 第二指的取消不能打断主指针
        TradeDesk400.down(x, y, 0);
        TradeDesk400.cancel(1);
        TradeDesk400.up(x, y, 0);
        expect(!before.equals(snapshot()), "第二指取消后主指针的点按照常生效");
        // 主指针的取消清掉手势
        fresh();
        enter();
        before = snapshot();
        TradeDesk400.down(x, y, 0);
        TradeDesk400.cancel(0);
        TradeDesk400.up(x, y, 0);
        expect(before.equals(snapshot()) && TradeDesk400.pressed == null, "主指针取消后不再触发按钮");
        System.out.println("取消：只有 0 号指针会重置手势");
    }

    private static void scrollbar() throws Exception {
        screen(1280, 720, 2f, 0, 0);
        fresh();
        enter();
        var l = TradeDesk400.layout();
        int total = TradeDesk400.sellers.size();
        expect(total > l.visibleRows && l.thumbH > 0, "720p 需要滚动，有滑块");
        expect(l.sbW >= TradeDeskLayout400.dp(2f, 8), "滚动条不窄于 8 dp");
        draw();
        expect(texts("第 1–" + l.visibleRows + " / 共 " + total), "表头写明范围：第 1–" + l.visibleRows + " / 共 " + total);
        // 拖滑块到底
        int x = l.sbX + l.sbW / 2;
        expect(TradeDesk400.down(x, l.thumbY + l.thumbH / 2, 0), "按住滑块");
        TradeDesk400.move(x, l.sbY + l.sbH - 1, 0);
        expect(TradeDesk400.scroll == total - l.visibleRows, "滑块拖到底：" + TradeDesk400.scroll);
        TradeDesk400.up(x, l.sbY + l.sbH - 1, 0);
        l = TradeDesk400.layout();
        expect(l.thumbY + l.thumbH <= l.sbY + l.sbH && l.thumbY > l.sbY, "滑块随之下移");
        draw();
        expect(texts("第 " + (total - l.visibleRows + 1) + "–" + total + " / 共 " + total), "表头范围随滚动更新");
        // 轨道热区比轨道宽：左侧间距内按下也能抓住
        TradeDesk400.down(l.sbX - l.dp8 / 2, l.sbY + 1, 0);
        expect(TradeDesk400.scroll == 0, "点轨道上端跳到首行");
        TradeDesk400.up(l.sbX - l.dp8 / 2, l.sbY + 1, 0);
        // 滚动条上拖动不会误触加减
        String before = snapshot();
        TradeDesk400.down(x, l.sbY + 5, 0);
        TradeDesk400.up(x, l.sbY + 5, 0);
        expect(before.equals(snapshot()), "点滚动条不写入订单");
        System.out.println("滚动条：宽 " + l.sbW + "px，可拖动，表头显示 第 n–m / 共 k");
    }

    private static void resizeBeforeRelease() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        enter();
        sliderTo(7, false);
        String before = snapshot();
        screen(1280, 720, 2f, 0, 0);
        endSlider(7);
        expect(before.equals(snapshot()) && TradeDesk400.sliderPos == -1,
                "新布局第一帧绘制前的旧滑条抬起不能写入");
        expect(TradeDesk400.open && !TradeDesk400.pendingReturn, "仍放得下时保持打开");
        sliderTo(7);
        expect(country(BUYER).autoImportBudgetPlusOne399s == 8, "新布局的下一次滑条可正常提交");
    }

    private static void confirmDeskScope() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        PoliticalPower.set(BUYER, 2 * PRICE);
        enter();
        tap(find(TradeDeskLayout400.HOT_TAB, TradeDeskLayout400.LAW_TAB));
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(TradeDesk400.confirmLaw == 1, "初次点按进入确认");
        var constructor = deskType.getDeclaredConstructor(IndustryUi.Panel.class);
        constructor.setAccessible(true);
        desk = constructor.newInstance((Object) null);
        enter();
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(TradeDesk400.confirmLaw == 1 && country(BUYER).tradeLaw341 != 1
                && PoliticalPower.get(BUYER) == 2 * PRICE, "重新进入贸易时不得承接旧确认");
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(country(BUYER).tradeLaw341 == 1 && PoliticalPower.get(BUYER) == PRICE, "新面板独立完成两次确认");
    }

    private static void releaseAfterWheel() throws Exception {
        screen(1280, 720, 2f, 0, 0);
        fresh();
        enter();
        var first = find(TradeDeskLayout400.HOT_PLUS, 0);
        int x = first.x + first.w / 2;
        int y = first.y + first.h / 2;
        String before = snapshot();
        TradeDesk400.down(x, y, 0);
        TradeDesk400.scrolled(1f);
        expect(TradeDesk400.scroll == 1, "滚轮切换了同坐标下的供应国");
        TradeDesk400.up(x, y, 0);
        expect(before.equals(snapshot()), "滚轮移动订单行后不得给另一供应国下单");
    }

    private static void adjustedInputs() throws Exception {
        screen(1280, 720, 2f, 0, 0);
        fresh();
        enter();
        var plus = find(TradeDeskLayout400.HOT_PLUS, 0);
        int x = plus.x + plus.w / 2;
        int y = plus.y + plus.h / 2;
        String before = snapshot();
        expect(TradeDesk400.down(x, y, 0, 1) && TradeDesk400.up(x, y, 0, 1), "右键由面板吞掉");
        expect(TradeDesk400.down(x, y, 0, 2) && TradeDesk400.up(x, y, 0, 2), "中键由面板吞掉");
        expect(before.equals(snapshot()), "右键和中键不能下单");
        TradeDesk400.down(x, y, 0);
        TradeDesk400.cancelInteraction();
        TradeDesk400.up(x, y, 0);
        expect(before.equals(snapshot()), "系统取消不能产生订单");
        TradeDesk400.down(x, y, 1);
        TradeDesk400.down(x, y, 0);
        TradeDesk400.close();
        expect(TradeDesk400.desk == null && TradeDesk400.snap == null && TradeDesk400.sellers.isEmpty()
                && TradeDesk400.order().isEmpty(), "关闭释放世界、结算账和派生列表");
        expect(TradeDesk400.move(x, y, 1) && TradeDesk400.up(x, y, 1) && TradeDesk400.cancel(0), "已吞掉的手势仍由面板结束");
        expect(!TradeDesk400.up(x, y, 0) && !TradeDesk400.up(x, y, 1), "下一独立手势交还地图");
    }

    private static void freshTradeActions() throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        fresh();
        enter();
        tapRow(TradeDeskLayout400.HOT_PLUS, 2);
        Game.WAR.add((long) 2 * 100 + BUYER);
        tapRow(TradeDeskLayout400.HOT_PLUS, 2);
        expect(orders(2)[STEEL] == 1, "反向战争在显示后变化也不能再下单");
        tapRow(TradeDeskLayout400.HOT_MINUS, 2);
        expect(orders(2) == null, "战争期间仍可取消预约");

        fresh();
        enter();
        call(desk, "save", new Class<?>[] {String.class, int.class, int.class}, KEYS[2], STEEL, CampaignTrade.MAX_LOTS);
        TradeDesk400.rebuild(true);
        tapRow(TradeDeskLayout400.HOT_PLUS, 2);
        expect(orders(2)[STEEL] == CampaignTrade.MAX_LOTS, "达到旧版上限不能再加");
        call(desk, "save", new Class<?>[] {String.class, int.class, int.class}, KEYS[2], STEEL, -CampaignTrade.MAX_LOTS - 2);
        TradeDesk400.rebuild(true);
        tapRow(TradeDeskLayout400.HOT_MINUS, 2);
        expect(orders(2)[STEEL] == -CampaignTrade.MAX_LOTS - 1, "允许减历史超界单并保留暂停符号");
        country(BUYER).materialPaused = true;
        country(BUYER).tradeManual323 = true;
        TradeDesk400.rebuild(true);
        draw();
        expect(texts("进口已暂停"), "面板显示真实的全国进口暂停");
        tap(find(TradeDeskLayout400.HOT_AUTO, 0));
        expect(!country(BUYER).materialPaused && country(BUYER).tradeManual323, "恢复进口保留自动贸易偏好");

        sliderTo(7, false);
        failNextPreview = true;
        endSlider(7);
        expect(country(BUYER).autoImportBudgetPlusOne399s == 8 && TradeDesk400.pendingReturn, "预览失败在已写入之后");
        TradeDesk400.up(2, 2, 1);
        expect(!TradeDesk400.open && latestNotice("修改已保存"), "保留预算并明确告知已保存");
    }

    private static void compactControlsAndRedraw() throws Exception {
        screen(592, 550, 1f, 0, 0);
        fresh();
        int before = CFG.redraws;
        enter();
        expect(CFG.redraws > before, "面板打开唤醒按需渲染");
        draw();
        expect(texts("卖方甲"), "临界宽度仍能识别国名");
        CFG.footerMeasures = 0;
        draw();
        expect(CFG.footerMeasures == 0, "不重复测相同底栏行宽");

        screen(1280, 720, 2f, 0, 0);
        draw();
        var l = TradeDesk400.layout();
        int steps = TradeDesk400.snap.budgetMax + 1;
        int x = l.sliderCenter(steps, steps);
        int y = l.sliderY + l.sliderH / 2;
        TradeDesk400.down(x, y, 0);
        TradeDesk400.up(x, y, 0);
        expect(country(BUYER).autoImportBudgetPlusOne399s == 0, "点不限旋钮中心保持不限");
        sliderTo(0);
        expect(country(BUYER).autoImportBudgetPlusOne399s == 1, "滑条可达显式零座");
        sliderTo(steps);
        expect(country(BUYER).autoImportBudgetPlusOne399s == 0, "滑条可回到不限");
        TradeDesk400.scrolled(1);
        l = TradeDesk400.layout();
        expect(l.sbX + l.sbW - l.sbTouchX >= l.dp48, "滚动条触区至少 48 dp");
        x = l.sbX + l.sbW / 2;
        TradeDesk400.down(x, l.thumbY, 0);
        expect(TradeDesk400.scroll == 1, "抓住滑块上沿不会跳回首行");
        TradeDesk400.up(x, l.thumbY, 0);

        tap(find(TradeDeskLayout400.HOT_TAB, TradeDeskLayout400.LAW_TAB));
        PoliticalPower.set(BUYER, PRICE);
        POSTS.clear();
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        before = CFG.redraws;
        Runnable expiry = POSTS.poll(4200, TimeUnit.MILLISECONDS);
        expect(expiry != null, "不持续绘制时确认到期仍唤醒");
        expiry.run();
        expect(!TradeDesk400.confirmLive() && CFG.redraws == before + 1, "确认到期只请求一次重绘");
        before = CFG.redraws;
        TradeDesk400.close();
        expect(CFG.redraws == before + 1, "面板关闭也唤醒按需渲染");
    }

    private static void compactWorkflowsAndDispose() throws Exception {
        screen(640, 360, 2f, 0, 0);
        fresh();
        enter();
        draw();
        expect(TradeDesk400.layout().compact && texts("卖方甲"), "320×180dp 可辨认供应国");
        tapRow(TradeDeskLayout400.HOT_PLUS, 2);
        expect(orders(2)[STEEL] == 1, "紧凑卖家页能下真实工单");
        tap(find(TradeDeskLayout400.HOT_COMPACT_PAGE, 0));
        tap(find(TradeDeskLayout400.HOT_AUTO, 0));
        tap(find(TradeDeskLayout400.HOT_COMPACT_SORT, 0));
        expect(country(BUYER).tradeManual323 && TradeDesk400.sortMode == 1, "短屏可自动控制和排序");
        tap(find(TradeDeskLayout400.HOT_COMPACT_PAGE, 0));
        sliderTo(5);
        expect(country(BUYER).autoImportBudgetPlusOne399s == 6, "紧凑预算页可写入");
        tap(find(TradeDeskLayout400.HOT_COMPACT_PAGE, 0));
        draw();
        expect(texts("期初库存"), "紧凑概况第一页（6b21a37 起九项数值从期初库存起排）");
        tap(find(TradeDeskLayout400.HOT_COMPACT_FIGURE, 0));
        draw();
        expect(!texts("期初库存"), "紧凑概况可翻页");
        tap(find(TradeDeskLayout400.HOT_COMPACT_PAGE, 0));
        draw();
        expect(texts("影响力") && texts("1民工最多"), "紧凑报价仍有影响力、民工换量");
        tap(find(TradeDeskLayout400.HOT_TAB, TradeDeskLayout400.LAW_TAB));
        tap(find(TradeDeskLayout400.HOT_COMPACT_PAGE, 0));
        PoliticalPower.set(BUYER, PRICE);
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(TradeDesk400.confirmLaw == 1, "紧凑法案仍需确认");
        tap(find(TradeDeskLayout400.HOT_LAW, 1));
        expect(country(BUYER).tradeLaw341 == 1 && PoliticalPower.get(BUYER) == 0, "紧凑法案走真实政治点流程");
        TradeDesk400.down(12, 12, 1);
        TradeDesk400.dispose();
        expect(TradeDesk400.desk == null && TradeDesk400.snap == null
                && get(TradeDesk400.class, null, "expiryTimer") == null, "dispose 释放战役和时间任务");
        expect(!TradeDesk400.up(12, 12, 1), "dispose 同时清理输入捕获");
    }

    // ------------------------------------------------------------------ 7. 到货说明：实到、瓶颈、本项民工、默认提示

    private static void seedArrival(int arrived, int hereLots, int allLots) throws Exception {
        for (CampaignTrade.Result r : new CampaignTrade.Result[] {country(BUYER).materialResult, market.results[BUYER]}) {
            if (r == null) continue;
            r.deliveries.put(KEYS[2], new int[Res322.N]);
            r.deliveries.get(KEYS[2])[STEEL] = arrived;
            r.importLotsByMaterial[STEEL] = hereLots;
            r.importFactories = allLots;
        }
    }

    /** 4 批订单 + 账页只到 4：mode 0 默认（民工充足）、1 民工用尽、2 预测账页、3 战争卖家、4 附庸卖家且民工用尽、5 新订单无账、6 上期已结算无到货、7 上期已结算无到货且民工用尽、8 他项有到货本项无到货、9 上期暂停本回合恢复。 */
    private static TradeDeskData400.Seller arrivalCase(int[] sc, int mode) throws Exception {
        fresh();
        CFG.game.getCiv(2).puppetOf = 0;
        screen(sc[0], sc[1], sc[2] / 100f, 0, 0);
        enter();
        for (int i = 0; i < 4; i++) tapRow(TradeDeskLayout400.HOT_PLUS, 2);
        expect(orders(2)[STEEL] == 4, "四批订单");
        if (mode == 5) {
            // 账页里没有该卖家的整行记录
        } else if (mode == 6 || mode == 7) {
            // 账页存在且上期开盘有 4 批订单，但 deliveries 里没有该卖家记录
            int[] opened = new int[Res322.N];
            opened[STEEL] = 4;
            country(BUYER).materialResult.ordersAtOpening399s4 = new HashMap<>(Map.of(KEYS[2], opened));
        } else if (mode == 8) {
            // 同一卖家上回合有别的原料到货（got 非空但 got[STEEL]==0）、开盘快照里 STEEL 有 4 批
            int[] opened = new int[Res322.N];
            opened[STEEL] = 4;
            country(BUYER).materialResult.ordersAtOpening399s4 = new HashMap<>(Map.of(KEYS[2], opened));
            int[] otherGot = new int[Res322.N];
            otherGot[1] = 8;
            country(BUYER).materialResult.deliveries.put(KEYS[2], otherGot);
        } else if (mode == 9) {
            // 开盘快照里 STEEL 为 -4（上回合暂停，本回合已恢复为 4 批）、无到货
            int[] opened = new int[Res322.N];
            opened[STEEL] = -4;
            country(BUYER).materialResult.ordersAtOpening399s4 = new HashMap<>(Map.of(KEYS[2], opened));
        } else if (mode == 2) {
            var forecast = result(TURN + 1, 100, 27, 20);
            forecast.demand[STEEL] = 80;
            reserve(forecast, BUYER);
            market.results[BUYER] = forecast;
            country(BUYER).materialResult = null;
            seedArrival(4, 1, 3);
        } else {
            seedArrival(4, 1, 3);
        }
        if (mode == 1 || mode == 4 || mode == 7) market.factories[BUYER] = 0;
        if (mode == 3) Game.WAR.add((long) BUYER * 100 + 2);
        if (mode == 4) CFG.game.getCiv(2).puppetOf = BUYER;
        TradeDesk400.rebuild(true);
        draw();
        return TradeDesk400.sellers.get(rowOf(2));
    }

    /** 第二行（含“实到/预计”的那一条）按每字一个汉字宽估算的压缩比。 */
    private static double secondLineRatio() {
        double worst = 1;
        for (Object[] t : Draw.texts) {
            String s = String.valueOf(t[0]);
            if (!(s.contains("实到") || s.contains("预计 "))) continue;
            double r = Math.min(1.0, (Integer) t[3] / (double) (s.length() * CFG.TEXT_HEIGHT));
            worst = Math.min(worst, r);
        }
        return worst;
    }

    /** “4 批只到 4”：断言卖家行的文案与瓶颈、概况的本项民工、默认提示，并覆盖宽屏、窄屏和紧凑布局。 */
    private static void arrivalNotes() throws Exception {
        int[][] screens = {{2400, 1080, 275}, {1280, 720, 200}, {640, 360, 200}, {944, 1280, 200}};
        for (int[] sc : screens) {
            String tag = sc[0] + "x" + sc[1];
            // 0 民工充足：不得出现“已满足缺口”，也不挂通用句
            var row = arrivalCase(sc, 0);
            boolean compact = TradeDesk400.layout().compact;
            expect(row.mine == 4 && row.arrived == 4 && !row.forecast, "实到取自账页 deliveries：" + row.arrived);
            expect(!texts("已满足缺口") && !texts("到货受民工") && !texts("缺口已满"), "民工充足时不报缺口已满 " + tag);
            expect(row.limit == null, "民工充足、可出口充足不显示瓶颈：" + row.limit);
            if (!compact || texts("实到")) {
                expect(texts("实到 4"), "卖家行显示实到 4 " + tag);
                if (sc[0] >= 2400) expect(texts("实到 4 · 现订 4批"), "宽屏同行显示现订 4批 " + tag);
            }
            var l = TradeDesk400.layout();
            if (!compact) {
                var f = TradeDesk400.snap.figures[STEEL];
                expect(f.importHere == 1 && f.importFactories == 3, "本项民工 1、合计进口 3");
                if (l.statsH >= (CFG.TEXT_HEIGHT + CFG.PADDING) * 5) {
                    expect(texts("占用民工 本项 1 / 进口合计 3 · 出口换") || texts("民工 本项 1/合计 3 · 出口换"),
                            "概况显示本项民工与合计 " + tag);
                    expect(texts("实到"), "概况“进口到货”改称实到");
                }
            }
            for (Object[] tx : Draw.texts) {
                int x = (Integer) tx[1];
                int w = (Integer) tx[3];
                expect(w > 0 && x >= 0 && x + w <= CFG.GAME_WIDTH, "文字出屏 " + tx[0] + " " + tag);
            }
            // 1 民工用尽
            row = arrivalCase(sc, 1);
            expect("现：民工用尽".equals(row.limit), "民工用尽：" + row.limit);
            if (!compact || texts("现：")) expect(texts("现：民工用尽"), "卖家行显示现：民工用尽 " + tag);
            if (sc[0] >= 2400) expect(texts("实到 4 · 现订 4批") && texts("现：民工用尽"), "宽屏实到、现订与瓶颈同行");
            double ratio = secondLineRatio();
            // 要求：472 dp 全布局（944x1280@2）与 640x360 紧凑布局；其余屏幕只记录
            // 紧凑行同时写“实到 · 现订 · 可出口 · 瓶颈”会压到 0.36：窄行由 Touch399s6b.compactLine 去掉次要项，阈值保持 0.6。
            if (sc[0] == 944 || sc[0] == 640) expect(ratio >= 0.6, "第二行压缩比 " + ratio + " " + tag);
            System.out.println("到货说明 " + tag + (compact ? " 紧凑" : "") + "：民工用尽行压缩比 " + String.format("%.2f", ratio));
            // 2 预测账页：只有“预计 x/y”，没有瓶颈
            row = arrivalCase(sc, 2);
            expect(row.forecast && row.limit == null, "预测账页不显示瓶颈：" + row.limit);
            if (!compact || texts("预计 ")) expect(texts("预计到货 4") && !texts("现："), "预测账页只显示预计到货 4 " + tag);
            // 3 战争卖家：写出 reason
            row = arrivalCase(sc, 3);
            expect(!row.tradable && "战争中".equals(row.reason), "战争卖家不可交易");
            expect(texts("战争中"), "战争卖家行显示 reason " + tag);
            // 4 附庸卖家：仍写 1民工=40
            row = arrivalCase(sc, 4);
            expect(row.unitsPerFactory == 40, "附庸 1 民工=40：" + row.unitsPerFactory);
            expect(TradeDeskView400.orderLine(row).contains("1民工=40") && TradeDeskView400.orderLine(row).contains("实到 4")
                    && TradeDeskView400.orderLine(row).contains("现：民工用尽"), "附庸有瓶颈也保留 1民工=40：" + TradeDeskView400.orderLine(row));
            if (sc[0] >= 2400) expect(texts("1民工=40"), "附庸行显示 1民工=40 " + tag);
            if (!compact && l.statsH >= (CFG.TEXT_HEIGHT + CFG.PADDING) * 5) {
                expect((texts("进口合计 3") || texts("民工 合计 3")) && !texts("本项 "), "附庸时概况只显示合计 " + tag);
            }
            CFG.game.getCiv(2).puppetOf = 0;
            // 5 新订单无账：待下次结算
            row = arrivalCase(sc, 5);
            expect("待下次结算".equals(row.limit), "新订单无账：" + row.limit);
            if (!compact || texts("待下次结算")) expect(texts("待下次结算"), "显示待下次结算 " + tag);
            // 6 上期已结算无到货且当前条件正常：软提示“上回合未成交”
            row = arrivalCase(sc, 6);
            expect("上回合未成交".equals(row.limit) && row.limitSoft, "上期已结算无到货：" + row.limit + " soft=" + row.limitSoft);
            // 7 上期已结算无到货且当前民工用尽：“现：民工用尽”
            row = arrivalCase(sc, 7);
            expect("现：民工用尽".equals(row.limit) && !row.limitSoft, "上期已结算无到货且民工用尽：" + row.limit + " soft=" + row.limitSoft);
            // 8 同一卖家上回合他项有到货、本项无到货、开盘快照为正数：仍报“上回合未成交”
            row = arrivalCase(sc, 8);
            expect("上回合未成交".equals(row.limit) && row.limitSoft, "他项有到货本项无到货：" + row.limit + " soft=" + row.limitSoft);
            // 9 上回合开盘快照为暂停单（-4）、本回合已恢复为 4 批、无到货：“待下次结算”
            row = arrivalCase(sc, 9);
            expect("待下次结算".equals(row.limit) && !row.limitSoft, "上期暂停本回合恢复：" + row.limit + " soft=" + row.limitSoft);
            // 默认提示：两行内放得下并完整显示
            TradeDesk400.close();
            fresh();
            screen(sc[0], sc[1], sc[2] / 100f, 0, 0);
            enter();
            draw();
            String shown = footerText();
            expect(shown.contains("每批 8 单位为上限（直属附庸 1 座民工=40）；实际到货受民工、船位、损耗限制"), "默认提示：" + shown);
            // 紧凑布局的通知区很窄，超出两行的部分按原有规则并入末行并压缩，不重叠、不出屏即可
            expect(TradeDesk400.layout().compact || TradeDeskView400.wrap(shown, TradeDesk400.layout().noticeW
                    - TradeDesk400.layout().dp8).size() <= TradeDeskLayout400.NOTICE_LINES, "默认提示不超过两行 " + sc[0] + "dp");
            TradeDesk400.close();
        }
        // 实到超过手动上限（含自动补单）：只写“实到 N”，不显示瓶颈
        var auto = new TradeDeskData400.Seller();
        auto.mine = 1;
        auto.arrived = 40;
        auto.route = 1;
        auto.unitsPerFactory = 8;
        expect(TradeDeskView400.arrivalText(auto).equals("实到 40"), "实到只写到货数：" + TradeDeskView400.arrivalText(auto));
        CFG.game.getCiv(2).puppetOf = 0;
        System.out.println("到货说明：实到/瓶颈/本项民工/默认提示在宽屏、窄屏与紧凑布局均显示");
    }

    @SuppressWarnings("unchecked")
    private static void seaArrivalLimit() throws Exception {
        var row = arrivalCase(new int[] {2400, 1080, 275}, 0);
        var route = new TradeRoutes.Route(11, 22, 12, 0);
        var cache = (Map<String, Object>) get(CampaignTrade.Market.class, market, "routeCache");
        cache.put(BUYER + "/2/false/", route);
        var routes = (TradeRoutes) get(CampaignTrade.Market.class, market, "routes");
        var rooms = (Map<Integer, Integer>) get(TradeRoutes.class, routes, "portRoom");
        rooms.put(11, 8);
        rooms.put(22, 8);
        var ships = (int[]) get(CampaignTrade.Market.class, market, "ships");
        ships[BUYER] = 20;
        for (String name : new String[] {"海角", "船桥", "泊位城"}) {
            SeaMap.portName = name;
            var offer = market.purchaseOffer(BUYER, 2, STEEL, 80, market.factories[BUYER], row.offered);
            expect(offer.status.contains(name) && offer.bookable && offer.capacity >= 32,
                    "真实报价包含港名且有足够运力：" + offer.status);
            TradeDesk400.rebuild(true);
            row = TradeDesk400.sellers.get(rowOf(2));
            expect(row.arrived == 4 && row.limit == null, "海运港名不能触发船位短缺：" + name + " / " + row.limit);
        }

        ships[BUYER] = 0;
        TradeDesk400.rebuild(true);
        row = TradeDesk400.sellers.get(rowOf(2));
        expect("现：船位不足".equals(row.limit), "没有空闲船时提示当前船位不足：" + row.limit);

        ships[BUYER] = 20;
        rooms.put(11, 0);
        set(TradeRoutes.class, routes, "ports", java.util.Collections.nCopies(CFG.game.getCivsSize(), List.of()));
        TradeDesk400.rebuild(true);
        row = TradeDesk400.sellers.get(rowOf(2));
        expect("现：船位不足".equals(row.limit), "没有可用泊位时提示当前船位不足：" + row.limit);

        rooms.put(11, 8);
        var current = result(TURN + 1, 100, 27, 20);
        reserve(current, BUYER);
        market.results[BUYER] = current;
        TradeDesk400.rebuild(true);
        row = TradeDesk400.sellers.get(rowOf(2));
        expect(row.arrived == 4 && row.limitSoft && "现：缺口已满".equals(row.limit),
                "当前缺口已满用弱提示，上期仍为实到 4：" + row.limit);

        var noStock = result(TURN + 1, 0, 0, 0);
        reserve(noStock, 2);
        market.results[2] = noStock;
        TradeDesk400.rebuild(true);
        row = TradeDesk400.sellers.get(rowOf(2));
        expect(row.arrived == 4 && row.offered == 0 && "现：出口不足".equals(row.limit),
                "卖家缺货按当前库存诊断：" + row.limit);
        expect(orders(2)[STEEL] == 4 && ships[BUYER] == 20 && rooms.get(11) == 8,
                "诊断不消耗订单、船位或港口运力");
    }

    private static void inputAndDataFailure() throws Exception {
        screen(1280, 720, 2f, 0, 0);
        fresh();
        market.results[BUYER] = null;
        OrderMenu.active = null;
        var main = Trade339.class.getDeclaredMethod("main", deskType);
        main.setAccessible(true);
        main.invoke(null, desk);
        expect(!TradeDesk400.open && OrderMenu.active == null && latestNotice("待核对"),
                "国家结果缺失时给诊断并回来源，不弹旧式列表");
        fresh();
        enter();
        MenuSurface.fail = true;
        try {
            expect(TradeDesk400.down(300, 250, 0), "输入故障仍会吞掉按下");
            expect(!TradeDesk400.open && latestNotice("暂时无法操作"), "布局异常可诊断返回");
            expect(TradeDesk400.move(300, 250, 0) && TradeDesk400.up(300, 250, 0), "故障后的旧移动/抬起不会进地图");
        } finally {
            MenuSurface.fail = false;
        }
    }

    public static void main(String[] args) throws Exception {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[] {Application.class}, (self, method, values) -> {
                    if (method.getName().equals("postRunnable")) POSTS.add((Runnable) values[0]);
                    return null;
                });
        layoutChecks();
        fresh();
        figures();
        arrivalNotes();
        seaArrivalLimit();
        ordersAndAvailability();
        budgetParity();
        lawParity();
        autoControls();
        blocking();
        drawing();
        sortingAndScroll();
        noticeBar();
        screenChange();
        lawProbe();
        lawConfirm();
        cancelPointer();
        scrollbar();
        resizeBeforeRelease();
        confirmDeskScope();
        releaseAfterWheel();
        adjustedInputs();
        freshTradeActions();
        compactControlsAndRedraw();
        compactWorkflowsAndDispose();
        inputAndDataFailure();
        System.out.println("PASS: 贸易工作台整屏与紧凑布局、写入、拦截、绘制及故障返回");
    }
}

/** 保留真实报价与航线标签，仅模拟港口编辑器保存的名称。 */
final class SeaMap {
    static String portName = "海角";

    static String place(int id) {
        return id == 11 ? portName : "对岸";
    }
}
