package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Timer;
import java.util.TimerTask;

/**
 * v400：钢4式贸易整屏面板的状态、触控与写入。
 *
 * 面板只用静态变量保存当前标签和滚动位置，不新增任何序列化字段。所有写入都复用原有入口：
 * 手动批数走 CampaignTrade$Desk.save，预算走 TradeBudget399s，换法走 TradeLaw399s.trySet，
 * 自动贸易开关沿用原字段。紧凑布局与常规布局共用相同的操作。
 */
final class TradeDesk400 {
    static final int KEY_BACK = 4;
    static final int KEY_ESCAPE = 111;
    private static final long NOTICE_MS = 3500L;
    /** 颁布贸易法的二次确认有效时间。 */
    static final long CONFIRM_MS = 3000L;

    static boolean open;
    /** 渲染失败时在绘制结束后返回入口。 */
    static boolean pendingReturn;
    private static String returnNotice;
    private static boolean compact;
    static int subpage;
    static int figurePage;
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
    private static int barOffset;
    private static String pressedSeller;
    private static final BitSet capturedPointers = new BitSet();
    private static final BitSet capturedButtons = new BitSet();
    private static final BitSet capturedKeys = new BitSet();
    private static TradeDeskLayout400.Params screen;
    private static Timer expiryTimer;
    private static TimerTask expiryTask;

    private TradeDesk400() {}

    // ------------------------------------------------------------------ 入口

    /** 顶栏、生产面板和各子菜单共用同一新版入口。 */
    static void enter(CampaignTrade$Desk d) {
        try {
            show(d);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            returnTo(d, "贸易面板暂时无法打开");
        }
    }

    static boolean show(CampaignTrade$Desk d) {
        if (d == null) return false;
        TradeDeskLayout400.Params p = params();
        compact = !TradeDeskLayout400.usable(p);
        if (!d.refresh400(false)) {
            returnTo(d, d.valid() ? "国家贸易数据待核对，暂无预估" : "贸易数据已过期，请重新打开");
            return true;
        }
        pendingReturn = false;
        returnNotice = null;
        desk = d;
        screen = p.copy();
        if (!open) {
            tab = Math.max(0, Math.min(tab, TradeDeskLayout400.TABS - 1));
            scroll = 0;
            order.clear();
        }
        open = true;
        resetTouch();
        confirmLaw = -1;
        notice = null;
        cancelExpiry();
        rebuild(false);
        redraw();
        return true;
    }

    static void close() {
        if (clearView()) redraw();
    }

    private static boolean clearView() {
        boolean wasOpen = open;
        open = false;
        pendingReturn = false;
        returnNotice = null;
        confirmLaw = -1;
        notice = null;
        cancelExpiry();
        resetTouch();
        desk = null;
        snap = null;
        sellers.clear();
        order.clear();
        screen = null;
        key = null;
        cached = null;
        TradeDeskView400.clearFooter();
        return wasOpen;
    }

    /** 关闭面板并回到顶栏地图或生产面板。 */
    static void closeAndBack() {
        returnTo(desk, null);
    }

    private static void returnTo(CampaignTrade$Desk d, String message) {
        boolean wasOpen = clearView();
        try {
            if (d != null && d.valid()) {
                Runnable back = Ui366.tradeBack(d);
                if (back != null) back.run();
            }
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            if (message == null) message = "无法返回贸易入口";
        }
        if (message != null) FieldTouch.note(message);
        if (wasOpen) {
            try {
                redraw();
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {
                log(ex);
            }
        }
    }

    private static void log(Throwable ex) {
        System.err.println("TradeDesk400：" + ex);
    }

    private static void deferReturn(Throwable ex, String message) {
        log(ex);
        pendingReturn = true;
        returnNotice = message;
        confirmLaw = -1;
        notice = null;
        cancelExpiry();
        resetTouch();
        redraw();
        Gdx.app.postRunnable(() -> {
            if (pendingReturn) finishReturn();
        });
    }

    private static boolean finishReturn() {
        if (!pendingReturn) return false;
        returnTo(desk, returnNotice);
        return true;
    }

    static void dispose() {
        clearView();
        capturedPointers.clear();
        capturedButtons.clear();
        capturedKeys.clear();
        if (expiryTimer != null) {
            expiryTimer.cancel();
            expiryTimer = null;
        }
    }

    private static void resetTouch() {
        pressed = null;
        pressedSeller = null;
        owned = false;
        dragged = false;
        listDrag = false;
        sliderDrag = false;
        barDrag = false;
        sliderPos = -1;
    }

    static void cancelInteraction() {
        if (!open) return;
        resetTouch();
        clearConfirmation();
        redraw();
    }

    static boolean modal() {
        return open;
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
        noticeAt = now();
        scheduleExpiry();
        redraw();
    }

    static boolean confirmLive() {
        if (confirmLaw < 0) return false;
        if (now() - confirmAt >= CONFIRM_MS) {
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
        if (now() - noticeAt >= NOTICE_MS) {
            notice = null;
            return null;
        }
        return notice;
    }

    private static long now() {
        return System.nanoTime() / 1000000L;
    }

    private static void redraw() {
        CFG.setRender_3(true);
    }

    private static void clearConfirmation() {
        if (confirmLaw < 0) return;
        confirmLaw = -1;
        scheduleExpiry();
    }

    private static void cancelExpiry() {
        if (expiryTask == null) return;
        expiryTask.cancel();
        expiryTask = null;
        expiryTimer.purge();
    }

    private static void scheduleExpiry() {
        cancelExpiry();
        if (!open || (notice == null && confirmLaw < 0)) return;
        long finish = Math.min(notice == null ? Long.MAX_VALUE : noticeAt + NOTICE_MS,
                confirmLaw < 0 ? Long.MAX_VALUE : confirmAt + CONFIRM_MS);
        if (expiryTimer == null) expiryTimer = new Timer("TradeDesk-expiry", true);
        expiryTask = new TimerTask() {
            @Override
            public void run() {
                Gdx.app.postRunnable(() -> {
                    if (expiryTask != this) return;
                    confirmLive();
                    liveNotice();
                    scheduleExpiry();
                    redraw();
                });
            }
        };
        expiryTimer.schedule(expiryTask, Math.max(1L, finish - now()));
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
        p.density = CFG.DENSITY * MenuSurface.tradeScale400();
        p.textHeight = CFG.TEXT_HEIGHT;
        p.padding = CFG.PADDING;
        p.tab = tab;
        p.compact = compact;
        p.subpage = subpage;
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

    private static boolean updateScreen() {
        TradeDeskLayout400.Params p = params();
        if (p.sameScreen(screen)) return true;
        compact = !TradeDeskLayout400.usable(p);
        screen = p.copy();
        resetTouch();
        clearConfirmation();
        clampScroll();
        return true;
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        if (!open) return;
        try {
            if (desk == null || !desk.valid()) {
                close();
                return;
            }
            if (pendingReturn) return;
            if (updateScreen()) TradeDeskView400.draw(b);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            deferReturn(ex, "贸易面板暂时无法绘制");
        }
    }

    // ------------------------------------------------------------------ 触控

    /** 面板打开时吞掉全部触控，地图和顶栏都不响应。 */
    static boolean down(int x, int y, int pointer) {
        return down(x, y, pointer, 0);
    }

    static boolean down(int x, int y, int pointer, int button) {
        if (pointer == 0 && button > 0) capturedButtons.set(button, open);
        else capturedPointers.set(pointer, open);
        if (!open) return false;
        runInput(() -> {
            redraw();
            touchDown(x, y, pointer, button);
        });
        return true;
    }

    private static void touchDown(int x, int y, int pointer, int button) {
        if (!inputReady() || pointer != 0 || button != 0) return;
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
        pressedSeller = sellerAt(pressed);
        if (confirmLaw >= 0 && !(pressed != null && pressed.id == TradeDeskLayout400.HOT_LAW
                && pressed.arg == confirmLaw)) {
            clearConfirmation();
        }
        if (pressed != null && pressed.id == TradeDeskLayout400.HOT_BUDGET_SLIDER) {
            sliderDrag = true;
            sliderPos = sliderAt(l, x);
        } else if (pressed == null && l.scrollbarHit(x, y)) {
            barDrag = true;
            if (y >= l.thumbY && y < l.thumbY + l.thumbH) {
                barOffset = y - l.thumbY;
            } else {
                barOffset = l.thumbH / 2;
                scrollBar(l, y);
            }
        } else if (pressed == null && l.inList(x, y)) {
            listDrag = true;
        }
    }

    static boolean move(int x, int y, int pointer) {
        if (!open) return capturedPointers.get(pointer) || (pointer == 0 && !capturedButtons.isEmpty());
        runInput(() -> {
            redraw();
            touchMove(x, y, pointer);
        });
        return true;
    }

    private static void touchMove(int x, int y, int pointer) {
        if (!inputReady() || pointer != 0 || !owned) return;
        TradeDeskLayout400.Layout l = layout();
        int slop = Math.max(l.dp8, 1);
        if (barDrag) {
            scrollBar(l, y);
            return;
        }
        if (sliderDrag) {
            sliderPos = sliderAt(l, x);
            return;
        }
        if (!dragged && Math.abs(y - downY) + Math.abs(x - downX) > slop) {
            // 在行内的按钮上按下后拖动，同样当作滚动，避免划过时误触加减
            if (l.inList(downX, downY)) listDrag = true;
            dragged = true;
            clearConfirmation();
        }
        if (listDrag && dragged) {
            int step = Math.max(1, l.rowStep);
            int rows = (downY - y) / step;
            scroll = baseScroll + rows;
            clampScroll();
        }
    }

    static boolean up(int x, int y, int pointer) {
        return up(x, y, pointer, 0);
    }

    static boolean up(int x, int y, int pointer, int button) {
        BitSet captures = pointer == 0 && button > 0 ? capturedButtons : capturedPointers;
        int index = captures == capturedButtons ? button : pointer;
        boolean captured = captures.get(index);
        captures.clear(index);
        if (!open) return captured;
        runInput(() -> {
            redraw();
            touchUp(x, y, pointer, button);
        });
        return true;
    }

    private static void touchUp(int x, int y, int pointer, int button) {
        if (!inputReady() || pointer != 0 || button != 0 || !owned) return;
        boolean wasDragged = dragged;
        boolean bar = barDrag;
        boolean slider = sliderDrag;
        TradeDeskLayout400.Hot start = pressed;
        String seller = pressedSeller;
        int slop = layout().dp8;
        if (!slider && !bar && Math.abs(y - downY) + Math.abs(x - downX) > slop) {
            wasDragged = true;
            clearConfirmation();
        }
        resetTouch();
        if (bar) return;
        TradeDeskLayout400.Layout l = layout();
        if (slider && start != null) {
            int pos = sliderAt(l, x);
            runAction(() -> commitBudget(pos));
            return;
        }
        if (wasDragged || start == null) return;
        TradeDeskLayout400.Hot end = l.hit(x, y);
        if (end != null && end.id == start.id && end.arg == start.arg && Objects.equals(sellerAt(end), seller)) activate(end);
    }

    /** 只有主指针的取消才重置手势；第二根手指的取消不能打断主指针正在进行的拖动。 */
    static boolean cancel(int pointer) {
        boolean captured = capturedPointers.get(pointer);
        capturedPointers.clear(pointer);
        if (pointer == 0) {
            captured |= !capturedButtons.isEmpty();
            capturedButtons.clear();
            cancelInteraction();
        }
        return open || captured;
    }

    static boolean scrolled(float amountY) {
        if (!open) return false;
        runInput(() -> {
            redraw();
            if (inputReady() && layout().listH > 0) {
                scroll += amountY > 0 ? 1 : amountY < 0 ? -1 : 0;
                clampScroll();
            }
        });
        return true;
    }

    static boolean keyDown(int keycode) {
        if (systemKey(keycode)) return false;
        capturedKeys.set(keycode, open);
        return open;
    }

    static boolean keyUp(int keycode) {
        if (systemKey(keycode)) return false;
        boolean captured = capturedKeys.get(keycode);
        capturedKeys.clear(keycode);
        if (!open) return captured;
        if (keycode == KEY_BACK || keycode == KEY_ESCAPE) {
            runInput(() -> {
                if (!finishReturn()) closeAndBack();
            });
        }
        return true;
    }

    private static boolean systemKey(int keycode) {
        return keycode <= 0 || keycode == 3 || keycode == 5 || keycode == 6 || keycode == 24 || keycode == 25
                || keycode == 26 || keycode == 91 || keycode == 164 || keycode == 187;
    }

    private static String sellerAt(TradeDeskLayout400.Hot h) {
        return h != null && (h.id == TradeDeskLayout400.HOT_PLUS || h.id == TradeDeskLayout400.HOT_MINUS)
                ? sellers.get(h.arg).key : null;
    }

    private static void scrollBar(TradeDeskLayout400.Layout l, int y) {
        scroll = l.rowAtScroll(y - barOffset + l.thumbH / 2, sellers.size());
        clampScroll();
    }

    private static boolean inputReady() {
        if (finishReturn() || !stillValid()) return false;
        return updateScreen();
    }

    private static void runInput(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            returnTo(desk, "贸易面板暂时无法操作");
        }
    }

    private static boolean stillValid() {
        if (desk != null && desk.valid()) return true;
        close();
        return false;
    }

    // ------------------------------------------------------------------ 操作

    static void activate(TradeDeskLayout400.Hot h) {
        runAction(() -> {
            if (h.id != TradeDeskLayout400.HOT_LAW) clearConfirmation();
            switch (h.id) {
                case TradeDeskLayout400.HOT_TAB:
                    tab = h.arg;
                    scroll = 0;
                    subpage = 0;
                    figurePage = 0;
                    order.clear();
                    rebuild(false);
                    break;
                case TradeDeskLayout400.HOT_COMPACT_PAGE:
                    int pages = tab == TradeDeskLayout400.LAW_TAB ? Law341.TRADE.length : TradeDeskLayout400.COMPACT_RESOURCE_PAGES;
                    subpage = (subpage + 1) % pages;
                    break;
                case TradeDeskLayout400.HOT_COMPACT_FIGURE:
                    figurePage = (figurePage + 1) % layout().figurePages();
                    break;
                case TradeDeskLayout400.HOT_COMPACT_SORT:
                    sort(1 - sortMode);
                    notice(sortMode == 0 ? "按可出口量排序" : "按贸易影响力排序");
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
        });
    }

    private static void runAction(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            returnTo(desk, "贸易操作异常，请核对当前设置");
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

    static void toggleAuto() {
        CampaignTrade$Desk d = desk;
        IndustryRules$Country c = d.country;
        if (c.materialPaused) {
            c.materialPaused = false;
            refreshAfterWrite(CampaignTrade::invalidateMarketPolicy399s, "已恢复全部进口");
            return;
        }
        c.tradeManual323 = !c.tradeManual323;
        refreshAfterWrite(CampaignTrade::invalidateMarketPolicy399s, null);
    }

    static void toggleResource() {
        CampaignTrade$Desk d = desk;
        IndustryRules$Country c = d.country;
        if (tab >= Res322.N) return;
        if (c.materialPaused) {
            notice("先恢复全部进口");
            return;
        }
        if (!Trade323.auto(c)) {
            notice("先打开自动贸易");
            return;
        }
        c.tradeNoAuto324 ^= (1 << tab);
        refreshAfterWrite(CampaignTrade::invalidateMarketPolicy399s, null);
    }

    private static void refreshAfterWrite(Runnable invalidate, String success) {
        try {
            if (invalidate != null) invalidate.run();
            if (!desk.refresh400(false)) {
                returnTo(desk, "修改已保存，贸易预览暂不可用");
                return;
            }
            rebuild(true);
            if (success != null) notice(success);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            deferReturn(ex, "修改已保存，贸易预览暂不可用");
        }
    }

    /** 与旧“+1 批 / −1 批”相同的写入：同样的可交易检查，同样的 save，同样的预览刷新。 */
    static void lots(int index, int delta) {
        if (index < 0 || index >= sellers.size()) return;
        setLots(sellers.get(index), delta);
    }

    static boolean setLots(TradeDeskData400.Seller s, int delta) {
        CampaignTrade$Desk d = desk;
        if (d == null || !d.refresh400(false)) {
            returnTo(d, "国家贸易数据待核对，暂无预估");
            return false;
        }
        int raw = tab;
        CampaignTrade$Market mk = d.market;
        String key = s.key;
        int[] mine = d.existing(key);
        int cur = mine != null && raw < mine.length ? mine[raw] : 0;
        long abs = Math.abs((long) cur);
        if (delta > 0 && abs + delta > CampaignTrade.MAX_LOTS) {
            notice("工单已达批数上限");
            return false;
        }
        int target = (int) Math.max(0, abs + delta);
        if (target == abs) return false;
        int supplier = mk.supplier(key);
        if (target > abs && !TradeDeskData400.canIncrease(d, supplier, key, raw)) {
            notice("供应国当前不可交易 · 可以减少或取消旧工单");
            return false;
        }
        String extra = "";
        if (target > abs) {
            int capacity = mk.purchaseOffer(d.civ, supplier, raw, 0, mk.factories[d.civ],
                    mk.surplus(supplier, raw)).capacity;
            int added = (int) (target - abs) * 8;
            if (capacity < added) extra = " · 新增额度 " + added + "，当前最多预计到货 " + capacity;
        }
        d.save(key, raw, cur < 0 ? -target : target);
        refreshAfterWrite(CampaignTrade::invalidatePreview,
                (d.country.materialPaused ? "工单已更新 · 进口已暂停" : "工单已更新 · 下回合生效") + extra);
        return true;
    }

    static void budgetStep(int row) {
        CampaignTrade$Desk d = desk;
        int next = TradeBudget399s.step(d, row);
        if (next != TradeBudget399s.NONE) setBudget(d, next);
    }

    /** 滑条位置 0..max 为座数，max+1 为不限。 */
    static void commitBudget(int pos) {
        CampaignTrade$Desk d = desk;
        int max = snap.budgetMax;
        setBudget(d, pos > max ? -1 : Math.max(0, pos));
    }

    private static void setBudget(CampaignTrade$Desk d, int budget) {
        if (!TradeBudget399s.saveSetting(d, budget)) return;
        refreshAfterWrite(CampaignTrade::invalidateMarketPolicy399s, null);
    }

    static int sliderAt(TradeDeskLayout400.Layout l, int x) {
        int steps = snap.budgetMax + 1;
        int selected = snap.budget < 0 ? steps : snap.budget;
        if (x == l.sliderCenter(selected, steps)) return selected;
        return l.sliderPosition(x, steps);
    }

    /** 点按法案卡：第一次进入二次确认，3 秒内再点同一张才真正颁布；条件不满足时只提示原因。 */
    static void law(int law) {
        CampaignTrade$Desk d = desk;
        if (confirmLaw == law && confirmLive()) {
            clearConfirmation();
            String reason = TradeLaw399s.trySet(d.civ, law);
            if (reason != null) {
                notice(reason);
                return;
            }
            refreshAfterWrite(null, "已颁布 " + Law341.TRADE[law]);
            return;
        }
        clearConfirmation();
        String why = law == Law341.trade(d.civ) ? "已是当前贸易法" : TradeLaw399s.reason(d.civ, law);
        if (why != null) {
            notice(why);
            return;
        }
        confirmLaw = law;
        confirmAt = now();
        scheduleExpiry();
        redraw();
    }

    private static final String[] MORE = {"炼油厂", "按国家浏览", "高级"};

    static Runnable advancedBack(CampaignTrade$Desk d) {
        return () -> enter(d);
    }

    /** “更多”：关掉面板，打开独立功能菜单；返回键回到面板。 */
    private static void more() {
        final CampaignTrade$Desk d = desk;
        List<String> rows = new ArrayList<String>();
        for (String s : MORE) rows.add(s);
        OrderMenu.show("贸易 · 更多", rows, row -> moreChoose(d, row), () -> Trade339.main(d));
        close();
    }

    private static void moreChoose(CampaignTrade$Desk d, int row) {
        try {
            if (!d.valid()) {
                FieldTouch.note("贸易数据已过期，请重新打开");
                return;
            }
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
                    Trade339.main(d);
                    break;
            }
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            FieldTouch.note("贸易子菜单暂时无法打开");
            Trade339.main(d);
        }
    }

    /** 测试和排版用：当前第 i 行的显示顺序副本。 */
    static List<Integer> order() {
        return Collections.unmodifiableList(order);
    }
}
