package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * v400：钢4式贸易整屏面板的状态、触控与写入。
 *
 * 面板只用静态变量保存当前标签和滚动位置，不新增任何序列化字段。所有写入都复用原有入口：
 * 手动批数走 CampaignTrade$Desk.save，预算走 TradeBudget399s，换法走 TradeLaw399s.trySet，
 * 自动贸易开关与旧菜单的回调写同一组字段。任何绘制异常都会回落到原 Trade339 菜单。
 */
final class TradeDesk400 {
    static final int KEY_BACK = 4;
    static final int KEY_ESCAPE = 131;
    private static final long NOTICE_MS = 3500L;
    /** 颁布贸易法的二次确认有效时间。 */
    static final long CONFIRM_MS = 3000L;

    /** 为 true 时 Trade339.main 直接打开旧菜单：用户点了“旧版”，或面板绘制出过错。 */
    static boolean legacyMode;
    static boolean open;
    /** 绘制出错或屏幕放不下后置位：draw 只停笔，下一次触控、进入或路由时才真正打开旧菜单。 */
    static boolean pendingFallback;
    static CampaignTrade$Desk desk;
    static int tab;
    static int scroll;
    /** 0 按可出口量，1 按贸易影响力。 */
    static int sortMode;
    static TradeDeskData400.Snap snap;
    static List<TradeDeskData400.Seller> sellers = new ArrayList<TradeDeskData400.Seller>();
    static String notice;
    static long noticeAt;
    /** 滑条拖动中的预览位置，-1 为未在拖动。 */
    static int sliderPos = -1;
    static TradeDeskLayout400.Hot pressed;
    /** 等待二次点击确认的贸易法，-1 为无。 */
    static int confirmLaw = -1;
    static long confirmAt;

    private static final List<Integer> order = new ArrayList<Integer>();
    private static TradeDeskLayout400.Params key;
    private static TradeDeskLayout400.Layout cached;
    private static int downX;
    private static int downY;
    private static int baseScroll;
    private static boolean owned;
    private static boolean dragged;
    private static boolean listDrag;
    private static boolean sliderDrag;
    private static boolean barDrag;
    /** 回落由按下触发时，吞掉同一手势剩下的移动和抬起，避免落到刚打开的旧菜单上。 */
    private static boolean eat;
    private static TradeDeskLayout400.Params screen;

    private TradeDesk400() {}

    // ------------------------------------------------------------------ 入口

    /** 顶栏“贸易”和生产面板的入口：每次重新进入都先回到面板。 */
    static void enter(CampaignTrade$Desk d) {
        legacyMode = false;
        pendingFallback = false;
        route(d);
    }

    /** Trade339.main 的实现：面板，或降级后的旧菜单。 */
    static void route(CampaignTrade$Desk d) {
        if (!legacyMode) {
            try {
                if (show(d)) return;
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {
                fail(ex);
            }
            legacyMode = true;
        }
        close();
        Trade339.legacy400(d);
    }

    static boolean show(CampaignTrade$Desk d) {
        if (d == null) return false;
        TradeDeskLayout400.Params p = params();
        if (!TradeDeskLayout400.usable(p)) return false;
        if (!d.refresh()) {
            // 数据待核对时 refresh 已弹出原提示；失效时让玩家重新打开。
            if (!d.valid()) FieldTouch.note("贸易数据已过期，请重新打开");
            close();
            return true;
        }
        desk = d;
        screen = p.copy();
        if (!open) {
            tab = Math.max(0, Math.min(tab, TradeDeskLayout400.TABS - 1));
            scroll = 0;
            order.clear();
        }
        open = true;
        resetTouch();
        notice = null;
        rebuild(false);
        return true;
    }

    static void close() {
        open = false;
        pendingFallback = false;
        confirmLaw = -1;
        resetTouch();
    }

    /** 关闭面板并回到原菜单的来源（顶栏或生产面板），与旧主页的返回一致。 */
    static void closeAndBack() {
        CampaignTrade$Desk d = desk;
        close();
        if (d == null) return;
        try {
            Runnable back = Ui366.tradeBack(d);
            if (back != null) back.run();
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            // 来源已失效，留在地图上
        }
    }

    private static void log(Throwable ex) {
        try {
            System.err.println("TradeDesk400 回落到旧菜单：" + ex);
        } catch (RuntimeException ignored) {
            // 没有标准错误流
        }
    }

    private static void fail(Throwable ex) {
        log(ex);
        legacyMode = true;
        close();
    }

    /** draw 里的回落：只记下标记并停笔，保持面板“打开”以吞掉触控，旧菜单留到下一次触控再开。 */
    private static void deferFallback(Throwable ex) {
        log(ex);
        legacyMode = true;
        pendingFallback = true;
        confirmLaw = -1;
        resetTouch();
    }

    /** 有待处理的回落时现在就打开旧菜单；返回是否处理过。 */
    private static boolean fireFallback(boolean fromTouch) {
        if (!pendingFallback) return false;
        CampaignTrade$Desk d = desk;
        close();
        eat = fromTouch;
        if (d != null) {
            try {
                Trade339.legacy400(d);
            } catch (RuntimeException | LinkageError | StackOverflowError ignored) {
                // 旧菜单也打不开时留在地图
            }
        }
        return true;
    }

    private static void resetTouch() {
        pressed = null;
        owned = false;
        dragged = false;
        listDrag = false;
        sliderDrag = false;
        barDrag = false;
        sliderPos = -1;
    }

    // ------------------------------------------------------------------ 数据

    /** 重新取数。keepOrder 为真时沿用现有行序，写入后行不会跳位。 */
    static void rebuild(boolean keepOrder) {
        CampaignTrade$Desk d = desk;
        if (d == null) return;
        snap = TradeDeskData400.build(d);
        if (tab < Res322.N) {
            List<TradeDeskData400.Seller> rows = TradeDeskData400.sellers(d, tab);
            if (keepOrder) {
                List<Integer> memory = new ArrayList<Integer>(order);
                TradeDeskData400.sort(rows, sortMode, memory);
            } else {
                TradeDeskData400.sort(rows, sortMode, null);
            }
            order.clear();
            for (TradeDeskData400.Seller s : rows) order.add(s.civ);
            sellers = rows;
        } else {
            sellers = new ArrayList<TradeDeskData400.Seller>();
            order.clear();
        }
        clampScroll();
    }

    private static void clampScroll() {
        TradeDeskLayout400.Layout l = layout();
        int max = Math.max(0, sellers.size() - Math.max(1, l.visibleRows));
        scroll = Math.max(0, Math.min(scroll, max));
    }

    static void notice(String text) {
        notice = text;
        noticeAt = System.currentTimeMillis();
    }

    static boolean confirmLive() {
        if (confirmLaw < 0) return false;
        if (System.currentTimeMillis() - confirmAt > CONFIRM_MS) {
            confirmLaw = -1;
            return false;
        }
        return true;
    }

    /** 底栏通知区当前要显示的文字：二次确认提示优先，其次是普通通知；都没有时返回 null（显示默认提示）。 */
    static String status() {
        if (confirmLive()) {
            return "再点一次「" + Law341.TRADE[confirmLaw] + "」颁布，花费 150 政治点；点别处取消";
        }
        return liveNotice();
    }

    static String liveNotice() {
        if (notice == null) return null;
        if (System.currentTimeMillis() - noticeAt > NOTICE_MS) {
            notice = null;
            return null;
        }
        return notice;
    }

    // ------------------------------------------------------------------ 布局

    static TradeDeskLayout400.Params params() {
        TradeDeskLayout400.Params p = new TradeDeskLayout400.Params();
        p.width = CFG.GAME_WIDTH;
        p.height = CFG.GAME_HEIGHT;
        p.left = Math.max(0, AoCGame.LEFT);
        p.right = Math.max(0, AoCGame.RIGHT);
        p.top = Math.max(0, AoCGame.TOP);
        p.bottom = Math.max(0, AoCGame.BOTTOM);
        p.density = CFG.DENSITY;
        p.textHeight = CFG.TEXT_HEIGHT;
        p.padding = CFG.PADDING;
        p.tab = tab;
        p.rowCount = sellers.size();
        p.scroll = scroll;
        return p;
    }

    /** 绘制、命中和滚动共用的布局，参数不变时复用上一份。 */
    static TradeDeskLayout400.Layout layout() {
        TradeDeskLayout400.Params p = params();
        if (cached == null || !p.equals(key)) {
            cached = TradeDeskLayout400.compute(p);
            key = p;
        }
        return cached;
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        if (!open || pendingFallback) return;
        try {
            if (desk == null || !desk.valid()) {
                close();
                return;
            }
            TradeDeskLayout400.Params p = params();
            if (!p.sameScreen(screen)) {
                // 旋转、分屏或安全区变化：重新核对放不放得下，放不下就回落
                if (!TradeDeskLayout400.usable(p)) {
                    deferFallback(new IllegalStateException("屏幕变化后放不下贸易面板"));
                    return;
                }
                screen = p.copy();
                resetTouch();
                clampScroll();
            }
            TradeDeskView400.draw(b);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            deferFallback(ex);
        }
    }

    // ------------------------------------------------------------------ 触控

    /** 面板打开时吞掉全部触控，地图和顶栏都不响应。 */
    static boolean down(int x, int y, int pointer) {
        if (!pendingFallback) eat = false;
        if (!open) return false;
        if (fireFallback(true)) return true;
        if (!stillValid()) return true;
        if (pointer != 0) return true;
        downX = x;
        downY = y;
        baseScroll = scroll;
        dragged = false;
        listDrag = false;
        sliderDrag = false;
        barDrag = false;
        owned = true;
        TradeDeskLayout400.Layout l = layout();
        pressed = l.hit(x, y);
        if (confirmLaw >= 0 && !(pressed != null && pressed.id == TradeDeskLayout400.HOT_LAW
                && pressed.arg == confirmLaw)) {
            confirmLaw = -1;
        }
        if (pressed != null && pressed.id == TradeDeskLayout400.HOT_BUDGET_SLIDER) {
            sliderDrag = true;
            sliderPos = sliderAt(l, x);
        } else if (pressed == null && l.scrollbarHit(x, y)) {
            barDrag = true;
            scroll = l.rowAtScroll(y, sellers.size());
            clampScroll();
        } else if (pressed == null && l.inList(x, y)) {
            listDrag = true;
        }
        return true;
    }

    static boolean move(int x, int y, int pointer) {
        if (eat) return true;
        if (!open) return false;
        if (fireFallback(true)) return true;
        if (pointer != 0 || !owned) return true;
        TradeDeskLayout400.Layout l = layout();
        int slop = Math.max(l.dp8, 1);
        if (barDrag) {
            scroll = l.rowAtScroll(y, sellers.size());
            clampScroll();
            return true;
        }
        if (sliderDrag) {
            sliderPos = sliderAt(l, x);
            return true;
        }
        if (!dragged && Math.abs(y - downY) + Math.abs(x - downX) > slop) {
            // 在行内的按钮上按下后拖动，同样当作滚动，避免划过时误触加减
            if (l.inList(downX, downY)) listDrag = true;
            if (listDrag) dragged = true;
        }
        if (listDrag && dragged) {
            int step = Math.max(1, l.rowStep);
            int rows = (downY - y) / step;
            scroll = baseScroll + rows;
            clampScroll();
        }
        return true;
    }

    static boolean up(int x, int y, int pointer) {
        if (eat) {
            if (pointer == 0) eat = false;
            return true;
        }
        if (!open) return false;
        if (fireFallback(true)) return true;
        if (pointer != 0) return true;
        if (!owned) return true;
        boolean wasDragged = dragged;
        boolean bar = barDrag;
        boolean slider = sliderDrag;
        TradeDeskLayout400.Hot start = pressed;
        owned = false;
        pressed = null;
        listDrag = false;
        sliderDrag = false;
        barDrag = false;
        dragged = false;
        if (!stillValid()) return true;
        if (bar) return true;
        TradeDeskLayout400.Layout l = layout();
        if (slider && start != null) {
            int pos = sliderAt(l, x);
            sliderPos = -1;
            commitBudget(pos);
            return true;
        }
        sliderPos = -1;
        if (wasDragged || start == null) return true;
        TradeDeskLayout400.Hot end = l.hit(x, y);
        if (end != null && end.id == start.id && end.arg == start.arg) activate(end);
        return true;
    }

    /** 只有主指针的取消才重置手势；第二根手指的取消不能打断主指针正在进行的拖动。 */
    static boolean cancel(int pointer) {
        if (pointer == 0) eat = false;
        if (!open) return false;
        if (pointer == 0) resetTouch();
        return true;
    }

    static boolean scrolled(float amountY) {
        if (!open) return false;
        TradeDeskLayout400.Layout l = layout();
        if (l.listH > 0) {
            scroll += amountY > 0 ? 1 : amountY < 0 ? -1 : 0;
            clampScroll();
        }
        return true;
    }

    static boolean keyDown(int keycode) {
        return open && (keycode == KEY_BACK || keycode == KEY_ESCAPE);
    }

    static boolean keyUp(int keycode) {
        if (!open || (keycode != KEY_BACK && keycode != KEY_ESCAPE)) return false;
        if (fireFallback(false)) return true;
        closeAndBack();
        return true;
    }

    private static boolean stillValid() {
        if (desk != null && desk.valid()) return true;
        close();
        return false;
    }

    // ------------------------------------------------------------------ 操作

    static void activate(TradeDeskLayout400.Hot h) {
        CampaignTrade$Desk d = desk;
        if (d == null) return;
        try {
            switch (h.id) {
                case TradeDeskLayout400.HOT_TAB:
                    tab = h.arg;
                    scroll = 0;
                    order.clear();
                    rebuild(false);
                    break;
                case TradeDeskLayout400.HOT_CLOSE:
                    closeAndBack();
                    break;
                case TradeDeskLayout400.HOT_SORT_INFLUENCE:
                    sort(1);
                    break;
                case TradeDeskLayout400.HOT_SORT_VOLUME:
                    sort(0);
                    break;
                case TradeDeskLayout400.HOT_PLUS:
                    lots(h.arg, 1);
                    break;
                case TradeDeskLayout400.HOT_MINUS:
                    lots(h.arg, -1);
                    break;
                case TradeDeskLayout400.HOT_AUTO:
                    toggleAuto();
                    break;
                case TradeDeskLayout400.HOT_AUTO_RESOURCE:
                    toggleResource();
                    break;
                case TradeDeskLayout400.HOT_BUDGET_MINUS:
                    budgetStep(3);
                    break;
                case TradeDeskLayout400.HOT_BUDGET_PLUS:
                    budgetStep(1);
                    break;
                case TradeDeskLayout400.HOT_LAW:
                    law(h.arg);
                    break;
                case TradeDeskLayout400.HOT_FOOT:
                    more();
                    break;
                default:
                    break;
            }
        } catch (RuntimeException | StackOverflowError ex) {
            notice("操作没有完成，请重试");
        }
    }

    private static void sort(int mode) {
        sortMode = mode;
        scroll = 0;
        rebuildSorted();
    }

    private static void rebuildSorted() {
        TradeDeskData400.sort(sellers, sortMode, null);
        order.clear();
        for (TradeDeskData400.Seller s : sellers) order.add(s.civ);
    }

    private static void invalidate(CampaignTrade$Desk d) {
        try {
            CampaignTrade.invalidateCountryPreview(d.civ);
        } catch (RuntimeException ignored) {
            // 下回合重算
        }
    }

    static void toggleAuto() {
        CampaignTrade$Desk d = desk;
        IndustryRules$Country c = d.country;
        if (c != null) c.tradeManual323 = !c.tradeManual323;
        invalidate(d);
        refreshAfterWrite();
    }

    static void toggleResource() {
        CampaignTrade$Desk d = desk;
        IndustryRules$Country c = d.country;
        if (tab >= Res322.N) return;
        if (!Trade323.auto(c)) {
            notice("先打开自动贸易");
            return;
        }
        if (c != null) c.tradeNoAuto324 ^= (1 << tab);
        invalidate(d);
        refreshAfterWrite();
    }

    private static void refreshAfterWrite() {
        CampaignTrade$Desk d = desk;
        if (d == null || !d.refresh()) {
            close();
            return;
        }
        rebuild(true);
    }

    /** 与旧“+1 批 / −1 批”相同的写入：同样的可交易检查，同样的 save，同样的预览刷新。 */
    static void lots(int index, int delta) {
        if (index < 0 || index >= sellers.size()) return;
        setLots(sellers.get(index), delta);
    }

    static boolean setLots(TradeDeskData400.Seller s, int delta) {
        CampaignTrade$Desk d = desk;
        if (d == null || !d.valid()) {
            close();
            return false;
        }
        int raw = tab;
        CampaignTrade$Market mk = d.market;
        String key = mk.key(s.civ);
        int[] mine = d.existing(key);
        int cur = mine != null && raw < mine.length ? mine[raw] : 0;
        int abs = Math.abs(cur);
        int target = Math.max(0, abs + delta);
        if (target == abs) return false;
        if (target > abs && (!d.canIncrease400(key, raw) || s.war || s.embargo)) {
            notice("供应国当前不可交易 · 可以减少或取消旧工单");
            return false;
        }
        String extra = "";
        if (target > abs) {
            try {
                int supplier = mk.supplier(key);
                if (supplier > 0) {
                    int capacity = mk.purchaseOffer(d.civ, supplier, raw, 0, mk.factories[d.civ],
                            mk.surplus(supplier, raw)).capacity;
                    int added = (target - abs) * 8;
                    if (capacity < added) extra = " · 新增额度 " + added + "，当前最多预计到货 " + capacity;
                }
            } catch (RuntimeException ignored) {
                // 额度算不出来时只提示写入结果
            }
        }
        d.save(key, raw, cur < 0 ? -target : target);
        CampaignTrade.invalidatePreview();
        d.market = CampaignTrade.preview(d.game, d.turn);
        rebuild(true);
        notice("工单已更新 · 下回合生效" + extra);
        return true;
    }

    static void budgetStep(int row) {
        CampaignTrade$Desk d = desk;
        int next = TradeBudget399s.step(d, row);
        if (next == TradeBudget399s.NONE) return;
        TradeBudget399s.store(d, next);
        refreshAfterWrite();
    }

    /** 滑条位置 0..max 为座数，max+1 为不限。 */
    static void commitBudget(int pos) {
        CampaignTrade$Desk d = desk;
        int max = snap == null ? 0 : snap.budgetMax;
        TradeBudget399s.store(d, pos > max ? -1 : pos);
        refreshAfterWrite();
    }

    static int sliderAt(TradeDeskLayout400.Layout l, int x) {
        int max = snap == null ? 0 : snap.budgetMax;
        int steps = max + 1;
        if (l.sliderW <= 0) return 0;
        long rel = (long) (x - l.sliderX) * steps;
        int pos = (int) Math.round((double) rel / l.sliderW);
        return Math.max(0, Math.min(steps, pos));
    }

    /** 点按法案卡：第一次进入二次确认，3 秒内再点同一张才真正颁布；条件不满足时只提示原因。 */
    static void law(int law) {
        CampaignTrade$Desk d = desk;
        if (confirmLaw == law && confirmLive()) {
            confirmLaw = -1;
            String reason = TradeLaw399s.trySet(d.civ, law);
            if (reason != null) {
                notice(reason);
                return;
            }
            invalidate(d);
            refreshAfterWrite();
            notice("已颁布 " + Law341.TRADE[law]);
            return;
        }
        confirmLaw = -1;
        String why = law == Law341.trade(d.civ) ? "已是当前贸易法" : TradeLaw399s.reason(d.civ, law);
        if (why != null) {
            notice(why);
            return;
        }
        confirmLaw = law;
        confirmAt = System.currentTimeMillis();
    }

    private static final String[] MORE = {"炼油厂", "按国家浏览", "高级", "旧版菜单"};

    /** “更多”：关掉面板，打开只列四个旧入口的小菜单；返回键回到面板。 */
    private static void more() {
        final CampaignTrade$Desk d = desk;
        List<String> rows = new ArrayList<String>();
        for (String s : MORE) rows.add(s);
        try {
            OrderMenu.show("贸易 · 更多", rows, row -> moreChoose(d, row), () -> Trade339.main(d));
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            notice("这个菜单暂时打不开");
            return;
        }
        close();
    }

    private static void moreChoose(CampaignTrade$Desk d, int row) {
        try {
            switch (row) {
                case 0:
                    Trade339.refinery(d);
                    break;
                case 1:
                    Trade339.countries(d);
                    break;
                case 2:
                    d.overview();
                    break;
                default:
                    legacyMode = true;
                    Trade339.legacy400(d);
                    break;
            }
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            legacyMode = false;
            Trade339.main(d);
        }
    }

    /** 测试和排版用：当前第 i 行的显示顺序副本。 */
    static List<Integer> order() {
        return Collections.unmodifiableList(order);
    }
}
