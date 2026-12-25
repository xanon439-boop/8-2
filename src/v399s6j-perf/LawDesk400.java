package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

/**
 * v400：钢4式“法律与政党”整屏面板的状态、触控与写入。
 *
 * 左侧三个类别（贸易法、占领法、本国政党决议），右侧是所选类别的选项表，一屏看全、点按即操作。
 * 面板状态（类别、滚动、确认态）全部是静态变量，不新增任何存档字段，面板类也不可序列化。
 * 写入一律走 Law400（规则）：贸易法转调 TradeLaw399s，占领法转调 Law341.setOcc，政党决议走 PartyDecisions 自己的价格、资格与 apply；
 * 公投与内战（路线类）、提前换届不在面板里重写，点击后关面板并交回旧的 PartyRoutes.confirm / PartyElections.confirm。
 * 与贸易面板、外交面板互斥：打开一个先关另一个；打开时吞掉全部触控，地图和 HUD 都不响应。
 * 入口（PartyDecisions.open / openParty、Law341.occMenu）放不下或打开失败时一律回落到旧菜单。
 */
final class LawDesk400 {
    static final int KEY_BACK = 4;
    static final int KEY_ESCAPE = 111;
    private static final long NOTICE_MS = 3500L;
    /** 花点数或换法的二次确认的有效时间。 */
    static final long CONFIRM_MS = 3000L;
    /** 按钮执行成功后，同一屏幕位置在这段时间内忽略点击，防止连点后新按钮顶到同一位置被误触。 */
    static final long SLOT_MS = 700L;
    /** 进入确认态后，第二下与第一下的间隔不到这个时间视为连点，忽略（确认态保留），与军队面板一致。 */
    static final long CONFIRM_GUARD_MS = 350L;

    static boolean open;
    static int me;
    static int turn;
    private static Game gameRef;
    static int category = Law400.PARTY;
    static int rowScroll;
    static List<LawData400.Cat> cats = new ArrayList<LawData400.Cat>();
    static List<LawData400.Item> rows = new ArrayList<LawData400.Item>();
    static String info = "";
    static String hint = "";
    static String notice;
    static long noticeAt;
    static String confirmKey;
    static long confirmAt;
    static DipLayout400.Hot pressed;
    /** 刚执行过动作的按钮：类别、数据行号、屏幕 y 与时刻；slotLocked 为假时无效。只拦这一行的这个位置，别的行不受影响。 */
    static boolean slotLocked;
    static int slotCat;
    static int slotRow;
    static int slotY;
    static long slotAt;
    /** 交给旧确认菜单（路线、换届）前存下的返回动作和滚动位置；openParties 重开面板时取回一次，用完清空。 */
    private static boolean pending;
    private static Runnable pendingBack;
    private static int pendingScroll;
    private static Object pendingGame;
    private static int pendingTurn;
    private static int pendingMe;
    private static long pendingAt;
    private static final long PENDING_MS = 300000L;
    private static DipView400.Cols cols;
    /** 从旧菜单（占领地图、省份详情）进来时的返回动作：用户关闭面板时运行，程序性关闭不运行。 */
    private static Runnable back;
    private static DipLayout400.Hot active;

    private static DipLayout400.Params key;
    private static DipLayout400.Layout cached;
    private static DipLayout400.Params screen;
    private static int downX;
    private static int downY;
    private static int lastX = Integer.MAX_VALUE;
    private static int baseScroll;
    private static boolean owned;
    private static boolean dragged;
    private static boolean dragRows;
    private static final BitSet capturedPointers = new BitSet();
    private static final BitSet capturedButtons = new BitSet();
    private static final BitSet capturedKeys = new BitSet();
    private static Timer expiryTimer;
    private static TimerTask expiryTask;

    private LawDesk400() {}

    // ------------------------------------------------------------------ 入口

    /**
     * PartyDecisions.open() 的入口：已打开时切到政党类别、清掉确认态并刷新（避免路线返回时递归）；
     * 没有政党数据、放不下或失败时返回 false 回落旧菜单。从路线、换届交接回来时取回交接前的返回动作与滚动位置。
     */
    static boolean openParties() {
        try {
            if (open) {
                if (category != Law400.PARTY) {
                    category = Law400.PARTY;
                    rowScroll = 0;
                }
                clearConfirmation();
                refreshAll();
                redraw();
                return true;
            }
            if (Law400.partyState(Law400.me()) == null) return false;
            boolean had = pendingLive();
            Runnable keep = had ? pendingBack : null;
            int scroll = had ? pendingScroll : 0;
            clearPending();
            if (!show(Law400.PARTY, keep, null)) return false;
            if (had) {
                rowScroll = scroll;
                clampScroll();
            }
            return true;
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            return false;
        }
    }

    static boolean openLaws() {
        try {
            clearPending();
            int cat = Law400.partyState(Law400.me()) != null ? Law400.PARTY : Law400.TRADE;
            return show(cat, null, true);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            return false;
        }
    }

    static boolean openTradeLaw() {
        try {
            clearPending();
            return show(Law400.TRADE, null, true);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            return false;
        }
    }

    /** PartyDecisions.openParty(名称) 的入口：打开政党类别并把该党滚进视野；没有政党数据或党名未知返回 false。 */
    static boolean openParty(String name) {
        try {
            PartyPolitics$State st = Law400.partyState(Law400.me());
            if (st == null || name == null) return false;
            int idx = PartyPolitics.index(st, name);
            if (idx < 0) return false;
            clearPending();
            if (open) {
                category = Law400.PARTY;
                rowScroll = 0;
                clearConfirmation();
                refreshAll();
                focus("party" + idx);
                redraw();
                return true;
            }
            return show(Law400.PARTY, null, "party" + idx);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            return false;
        }
    }

    /** Law341.occMenu(civ, back) 的入口：civ 必须是本国；打开占领法类别，用户关闭面板时运行 back。 */
    static boolean openOcc(int civ, Runnable returnTo) {
        try {
            if (civ <= 0 || civ != Law400.me()) return false;
            clearPending();
            if (open) {
                category = Law400.OCC;
                rowScroll = 0;
                clearConfirmation();
                if (returnTo != null) back = returnTo;
                refreshAll();
                redraw();
                return true;
            }
            return show(Law400.OCC, returnTo, null);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            return false;
        }
    }

    private static boolean pendingLive() {
        return pending && pendingGame != null && pendingGame == CFG.game && pendingTurn == Game_Calendar.TURN_ID
                && pendingMe == Law400.me() && now() - pendingAt < PENDING_MS;
    }

    private static void clearPending() {
        pending = false;
        pendingBack = null;
        pendingScroll = 0;
        pendingGame = null;
    }

    private static boolean show(int cat, Runnable onBack, boolean resetBack) {
        return show(cat, onBack, null, resetBack);
    }

    private static boolean show(int cat, Runnable returnTo, String focusKey) {
        return show(cat, returnTo, focusKey, false);
    }

    private static boolean show(int cat, Runnable returnTo, String focusKey, boolean resetBack) {
        if (CFG.game == null || Law400.me() <= 0) return false;
        if (cat == Law400.PARTY && Law400.partyState(Law400.me()) == null) return false;
        if (!LawLayout400.usable(params())) return false;
        if (TradeDesk400.open) TradeDesk400.close();
        DipDesk400.close();
        ArmyDesk400.close();
        Board400.close();
        ModalGuard399s9.closeAll();
        // 关闭贸易面板可能经返回入口重入本面板：关完之后再读 open 状态、本国和屏幕。
        int self = Law400.me();
        if (self <= 0 || CFG.game == null) return false;
        DipLayout400.Params p = params();
        if (!LawLayout400.usable(p)) return false;
        boolean fresh = !open;
        me = self;
        turn = Game_Calendar.TURN_ID;
        gameRef = CFG.game;
        open = true;
        if (fresh || resetBack) back = returnTo;
        category = cat;
        rowScroll = 0;
        screen = p.copy();
        resetTouch();
        clearConfirmation();
        slotLocked = false;
        notice = null;
        cancelExpiry();
        rebuild();
        if (focusKey != null) focus(focusKey);
        cancelMapGestures();
        redraw();
        return true;
    }

    /** 把键为 key 的行滚到视野顶部（尽量让它下面的动作行也可见）。 */
    private static void focus(String rowKey) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).key.equals(rowKey)) {
                rowScroll = i;
                break;
            }
        }
        clampScroll();
    }

    /**
     * 面板打开后清掉进行中的地图手势和第二指（HudInput399s.cancel 会顺带调到 cancelInteraction，
     * 此时面板已打开，它只重置触控与确认态，不会再回调到这里，没有递归）。取消链失败不影响面板。
     */
    private static void cancelMapGestures() {
        try {
            HudInput399s.cancel();
        } catch (RuntimeException | LinkageError ex) {
            log(ex);
        }
    }

    /** 用户关闭面板（关闭键、返回键）：关面板并运行进来时登记的返回动作。 */
    static void close() {
        close(true);
    }

    private static void close(boolean runBack) {
        Runnable r = back;
        boolean was = clearView();
        if (was) redraw();
        if (was && runBack && r != null) {
            try {
                r.run();
            } catch (RuntimeException | LinkageError | StackOverflowError ex) {
                log(ex);
            }
        }
    }

    /** 贸易面板、外交面板打开前调用：面板互斥，不运行返回动作，无输出。 */
    static void exclusive() {
        if (open) close(false);
    }

    private static boolean clearView() {
        boolean was = open;
        open = false;
        clearConfirmation();
        notice = null;
        cancelExpiry();
        resetTouch();
        cats = new ArrayList<LawData400.Cat>();
        rows = new ArrayList<LawData400.Item>();
        info = "";
        hint = "";
        screen = null;
        key = null;
        cached = null;
        cols = null;
        gameRef = null;
        back = null;
        slotLocked = false;
        active = null;
        rowScroll = 0;
        return was;
    }

    private static void log(Throwable ex) {
        System.err.println("LawDesk400：" + ex);
    }

    static void dispose() {
        clearView();
        clearPending();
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
        owned = false;
        dragged = false;
        dragRows = false;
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

    /** 重新取数（含冷却、预览和徽标）；预览构造较重，只在这里算，绘制和命中从不构造。 */
    private static void rebuild() {
        cats = LawData400.categories(me);
        rows = LawData400.rows(category, me, turn);
        if (category == Law400.TRADE) {
            for (int i = rows.size() - 1; i >= 0; i--) {
                if ("tradeDesk".equals(rows.get(i).key)) rows.remove(i);
            }
        }
        info = LawData400.info(category, me, turn);
        hint = LawData400.hint(category, me);
        cached = null;
        clampScroll();
    }

    static void select(int cat) {
        if (cat < 0 || cat >= Law400.CATEGORIES) return;
        if (cat != category) {
            category = cat;
            rowScroll = 0;
        }
        slotLocked = false;
        clearConfirmation();
        rebuild();
    }

    private static void clampScroll() {
        rowScroll = Math.max(0, Math.min(rowScroll, maxScroll()));
    }

    /** 滚动上限：从这一行起往后的行（含各自的详情区）刚好都排得进选项表。 */
    static int maxScroll() {
        return LawLayout400.maxFirst(layout(), rows.size());
    }

    /** 当前布局下选项表三列的位置（对本类别全部行测宽，缓存在布局里）。 */
    static DipView400.Cols columns() {
        layout();
        return cols;
    }

    /** 重新取数并保留滚动位置和类别（写入之后调用）。 */
    static void refreshAll() {
        rebuild();
    }

    static void notice(String text) {
        notice = text;
        noticeAt = now();
        scheduleExpiry();
        redraw();
    }

    static boolean confirmLive() {
        if (confirmKey == null) return false;
        if (now() - confirmAt >= CONFIRM_MS) {
            confirmKey = null;
            return false;
        }
        return true;
    }

    static boolean confirming(String itemKey, LawData400.Btn b) {
        return confirmLive() && confirmKey.equals(confirmId(itemKey, b));
    }

    private static String confirmId(String itemKey, LawData400.Btn b) {
        return itemKey + ":" + b.code + ":" + b.param;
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
        if (confirmKey == null) return;
        confirmKey = null;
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
        if (!open || (notice == null && confirmKey == null)) return;
        long finish = Math.min(notice == null ? Long.MAX_VALUE : noticeAt + NOTICE_MS,
                confirmKey == null ? Long.MAX_VALUE : confirmAt + CONFIRM_MS);
        if (expiryTimer == null) expiryTimer = new Timer("LawDesk-expiry", true);
        final TimerTask[] self = new TimerTask[1];
        self[0] = new TimerTask() {
            @Override
            public void run() {
                Runnable tick = new Runnable() {
                    public void run() {
                        if (expiryTask != self[0]) return;
                        confirmLive();
                        liveNotice();
                        scheduleExpiry();
                        redraw();
                    }
                };
                if (Gdx.app != null) Gdx.app.postRunnable(tick);
                else tick.run();
            }
        };
        expiryTask = self[0];
        expiryTimer.schedule(expiryTask, Math.max(1L, finish - now()));
    }

    // ------------------------------------------------------------------ 布局

    static DipLayout400.Params params() {
        DipLayout400.Params p = new DipLayout400.Params();
        p.width = CFG.GAME_WIDTH;
        p.height = CFG.GAME_HEIGHT;
        p.left = Math.max(0, AoCGame.LEFT);
        p.right = Math.max(0, AoCGame.RIGHT);
        p.top = Math.max(0, AoCGame.TOP);
        p.bottom = Math.max(0, AoCGame.BOTTOM);
        p.density = CFG.DENSITY * MenuSurface.tradeScale400();
        p.textHeight = CFG.TEXT_HEIGHT;
        p.padding = CFG.PADDING;
        p.countryCount = Law400.CATEGORIES;
        p.countryScroll = 0;
        p.rowCount = rows.size();
        p.rowScroll = rowScroll;
        return p;
    }

    /**
     * 绘制、命中和滚动共用的布局，参数不变时复用。选项行高度不一：放不进列里的文字移到该行下方的详情区，
     * 行被撑高；按钮的命中区只占每行上方 48 dp。
     */
    static DipLayout400.Layout layout() {
        DipLayout400.Params p = params();
        if (cached == null || !p.equals(key)) {
            DipLayout400.Layout l = LawLayout400.compute(p);
            int n = rows.size();
            int[][] widths = new int[n][];
            for (int i = 0; i < n; i++) {
                LawData400.Item item = rows.get(i);
                widths[i] = new int[item.buttons.size()];
                for (int k = 0; k < widths[i].length; k++) {
                    widths[i][k] = DipLayout400.dp(p.density, item.buttons.get(k).widthDp());
                }
                l.rowText.add(new int[] {i, LawLayout400.textRightOf(l, widths[i]), -1, 0, 0});
            }
            DipView400.Cols c = LawView400.columns(l, rows);
            // v399s6j：每行的详情折行与“效果是否放在列内”随布局算一次并缓存，绘制直接取，不再逐帧重算。
            List<LawView400.Detail> ds = new ArrayList<LawView400.Detail>(n);
            boolean[] inl = new boolean[n];
            for (int i = 0; i < n; i++) {
                LawView400.Detail d = LawView400.detail(l, c, i, rows.get(i));
                ds.add(d);
                inl[i] = LawView400.effectInline(l, c, i, rows.get(i));
                LawLayout400.entry(l, i)[LawLayout400.R_EXTRA] = d.lines.size() * (l.th + l.pad);
            }
            l.rowFirst = Math.max(0, Math.min(p.rowScroll, Math.max(0, n - 1)));
            l.visibleRows = LawLayout400.stack(l, l.rowFirst, n);
            for (int k = 0; k < l.visibleRows; k++) {
                int index = l.rowFirst + k;
                LawLayout400.placeButtons(l, index, LawLayout400.rowTop(l, index), widths[index]);
            }
            cached = l;
            key = p;
            cols = c;
            Perf400s6j.lawDetails = ds; // v399s6j：详情与效果内联结果随布局缓存在 Perf400s6j
            Perf400s6j.lawInlines = inl;
        }
        return cached;
    }

    /** v399s6j：第 index 行的详情折行（布局阶段缓存的，没有则为 null）。 */
    static LawView400.Detail detailOf(int index) {
        layout();
        return index >= 0 && index < Perf400s6j.lawDetails.size() ? Perf400s6j.lawDetails.get(index) : null;
    }

    /** v399s6j：第 index 行效果是否放在效果列内（布局阶段缓存的）；没有缓存时返回 null，由调用方现算。 */
    static Boolean effectInlineOf(int index) {
        layout();
        return index >= 0 && index < Perf400s6j.lawInlines.length ? Boolean.valueOf(Perf400s6j.lawInlines[index]) : null;
    }

    private static boolean updateScreen() {
        DipLayout400.Params p = params();
        if (p.sameScreen(screen)) return true;
        if (!LawLayout400.usable(p)) {
            close(false);
            FieldTouch.note("屏幕空间不足，法律与政党面板已关闭");
            return false;
        }
        screen = p.copy();
        resetTouch();
        clearConfirmation();
        cached = null;
        clampScroll();
        return true;
    }

    /** 回合、存档对象或本国变了：面板里的数据作废，关闭（不运行返回动作）。 */
    private static boolean stillValid() {
        if (gameRef != null && gameRef == CFG.game && turn == Game_Calendar.TURN_ID && me == Law400.me()
                && Law400.live(me)) {
            return true;
        }
        close(false);
        return false;
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        if (!open || b == null) return;
        float saved = b.getPackedColor();
        try {
            if (!stillValid() || !updateScreen()) return;
            LawView400.draw(b);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            FieldTouch.note("法律与政党面板暂时无法绘制");
        } finally {
            b.setPackedColor(saved);
        }
    }

    // ------------------------------------------------------------------ 触控

    static boolean down(int x, int y, int pointer, int button) {
        if (pointer == 0 && button > 0) capturedButtons.set(button, open);
        else capturedPointers.set(pointer, open);
        if (!open) return false;
        final int px = x, py = y, pp = pointer, pb = button;
        runInput(new Runnable() {
            public void run() {
                redraw();
                touchDown(px, py, pp, pb);
            }
        });
        return true;
    }

    private static void touchDown(int x, int y, int pointer, int button) {
        if (!inputReady() || pointer != 0 || button != 0) return;
        downX = x;
        downY = y;
        lastX = x;
        dragged = false;
        owned = true;
        DipLayout400.Layout l = layout();
        DipLayout400.Hot hit = l.hit(x, y);
        // 被防连点忽略的按钮不显示按下态，抬起时也不会触发。
        pressed = hit != null && hit.id == LawLayout400.HOT_BUTTON && slotIgnored(hit) ? null : hit;
        dragRows = l.inRows(x, y);
        baseScroll = rowScroll;
        if (confirmKey != null && !(pressed != null && pressed.id == LawLayout400.HOT_BUTTON && isConfirmButton(pressed))) {
            clearConfirmation();
        }
    }

    private static boolean isConfirmButton(DipLayout400.Hot h) {
        LawData400.Item item = h.arg >= 0 && h.arg < rows.size() ? rows.get(h.arg) : null;
        if (item == null || h.arg2 >= item.buttons.size()) return false;
        return confirmKey != null && confirmKey.equals(confirmId(item.key, item.buttons.get(h.arg2)));
    }

    static boolean move(int x, int y, int pointer) {
        if (!open) return capturedPointers.get(pointer) || (pointer == 0 && !capturedButtons.isEmpty());
        final int px = x, py = y, pp = pointer;
        runInput(new Runnable() {
            public void run() {
                redraw();
                touchMove(px, py, pp);
            }
        });
        return true;
    }

    private static void touchMove(int x, int y, int pointer) {
        if (!inputReady() || pointer != 0 || !owned) return;
        lastX = x;
        DipLayout400.Layout l = layout();
        int slop = Math.max(l.dp8, 1);
        if (!dragged && Math.abs(y - downY) + Math.abs(x - downX) > slop) {
            dragged = true;
            pressed = null;
            slotLocked = false;
            clearConfirmation();
        }
        if (dragged && dragRows) {
            int step = Math.max(1, l.rowStep);
            rowScroll = baseScroll + (downY - y) / step;
            clampScroll();
        }
    }

    static boolean up(int x, int y, int pointer, int button) {
        BitSet captures = pointer == 0 && button > 0 ? capturedButtons : capturedPointers;
        int index = captures == capturedButtons ? button : pointer;
        boolean captured = captures.get(index);
        captures.clear(index);
        if (!open) return captured;
        final int px = x, py = y, pp = pointer, pb = button;
        runInput(new Runnable() {
            public void run() {
                redraw();
                touchUp(px, py, pp, pb);
            }
        });
        return true;
    }

    private static void touchUp(int x, int y, int pointer, int button) {
        if (!inputReady() || pointer != 0 || button != 0 || !owned) return;
        boolean wasDragged = dragged;
        DipLayout400.Hot start = pressed;
        DipLayout400.Layout l = layout();
        if (Math.abs(y - downY) + Math.abs(x - downX) > l.dp8) {
            wasDragged = true;
            slotLocked = false;
            clearConfirmation();
        }
        resetTouch();
        if (wasDragged || start == null) return;
        DipLayout400.Hot end = l.hit(x, y);
        if (end != null && end.id == start.id && end.arg == start.arg && end.arg2 == start.arg2) activate(end);
    }

    /** 只有主指针的取消才重置手势。 */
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
        final float amount = amountY;
        runInput(new Runnable() {
            public void run() {
                redraw();
                if (!inputReady()) return;
                int delta = amount > 0 ? 1 : amount < 0 ? -1 : 0;
                rowScroll += delta;
                clampScroll();
                slotLocked = false;
                clearConfirmation();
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
        if (keycode == KEY_BACK || keycode == KEY_ESCAPE) close();
        return true;
    }

    private static boolean systemKey(int keycode) {
        return keycode <= 0 || keycode == 3 || keycode == 5 || keycode == 6 || keycode == 24 || keycode == 25
                || keycode == 26 || keycode == 91 || keycode == 164 || keycode == 187;
    }

    private static boolean inputReady() {
        return stillValid() && updateScreen();
    }

    private static void runInput(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            FieldTouch.note("法律与政党面板暂时无法操作");
        }
    }

    // ------------------------------------------------------------------ 操作

    static void activate(final DipLayout400.Hot h) {
        runInput(new Runnable() {
            public void run() {
                dispatch(h);
            }
        });
    }

    private static void dispatch(DipLayout400.Hot h) {
        if (h.id != LawLayout400.HOT_BUTTON) clearConfirmation();
        switch (h.id) {
            case LawLayout400.HOT_CLOSE:
                close();
                break;
            case LawLayout400.HOT_CATEGORY:
                select(h.arg);
                redraw();
                break;
            case LawLayout400.HOT_BUTTON:
                if (slotIgnored(h)) break;
                active = h;
                try {
                    press(h.arg, h.arg2);
                } finally {
                    active = null;
                }
                break;
            default:
                break;
        }
    }

    /**
     * 刚执行过动作的那一行，0.7 秒内该行同一屏幕位置的点击直接忽略。按（类别、数据行号、y）判断：
     * 执行后按钮会变成“当前”等较窄的按钮，左缘会移动，所以不比较 x；别的行不受影响。
     */
    private static boolean slotIgnored(DipLayout400.Hot h) {
        if (!slotLocked) return false;
        if (now() - slotAt >= SLOT_MS) {
            slotLocked = false;
            return false;
        }
        return h.id == LawLayout400.HOT_BUTTON && category == slotCat && h.arg == slotRow && h.y == slotY;
    }

    /** 点按钮：不可用只提示原因；要花点数或换法的第一次变确认态，3 秒内再点一次才执行。 */
    static void press(int row, int button) {
        if (row < 0 || row >= rows.size()) return;
        LawData400.Item item = rows.get(row);
        if (button < 0 || button >= item.buttons.size()) return;
        LawData400.Btn b = item.buttons.get(button);
        if (!b.enabled) {
            clearConfirmation();
            notice(b.reason != null ? b.reason : "现在不能执行");
            return;
        }
        if (b.confirm != null) {
            String id = confirmId(item.key, b);
            if (!(confirmLive() && id.equals(confirmKey))) {
                confirmKey = id;
                confirmAt = now();
                scheduleExpiry();
                redraw();
                return;
            }
            // 第二下与第一下间隔太短是连点：忽略，确认态保留，等有意的第二下。
            if (now() - confirmAt < CONFIRM_GUARD_MS) return;
            clearConfirmation();
        } else {
            clearConfirmation();
        }
        execute(b);
    }

    /** 执行一个按钮的动作：每次都先校验面板状态，成功后重新取数并提示。 */
    static void execute(LawData400.Btn b) {
        if (!stillValid()) return;
        String text = null;
        boolean changed = false;
        switch (b.code) {
            case LawData400.ACT_TRADE_SET: {
                String r = Law400.doTrade(me, b.param);
                text = r != null ? r : "已颁布 " + Law341.TRADE[b.param] + "，花费 " + Law400.pp(Law400.TRADE_COST);
                changed = r == null;
                break;
            }
            case LawData400.ACT_OCC_SET: {
                String r = Law400.doOcc(me, b.param);
                text = r != null ? r : "占领法已改为 " + Law341.OCC[b.param] + "，10 天内逐步生效";
                changed = r == null;
                break;
            }
            case LawData400.ACT_PARTY_DO: {
                LawData400.PartyAct a = (LawData400.PartyAct) b.data;
                String r = Law400.doParty(gameRef, me, turn, a.st, a.snap, a.name, a.idx, a.action, a.price, a.points);
                text = r != null ? r : Law400.done;
                changed = r == null;
                break;
            }
            case LawData400.ACT_PARTY_ROUTE:
                handOff((LawData400.PartyAct) b.data, false);
                return;
            case LawData400.ACT_EARLY:
                handOff((LawData400.PartyAct) b.data, true);
                return;
            default:
                break;
        }
        refreshAll();
        if (changed && active != null) {
            slotLocked = true;
            slotCat = category;
            slotRow = active.arg;
            slotY = active.y;
            slotAt = now();
        }
        if (text != null) notice(text);
        else redraw();
    }

    /**
     * 公投、内战（路线类）与提前换届：面板不重写，核对政党数据没变后关面板，交回旧的确认菜单
     * （PartyRoutes.confirm / PartyElections.confirm）。旧菜单返回时调 PartyDecisions.open()，由入口改道重开本面板。
     */
    private static void handOff(LawData400.PartyAct a, boolean early) {
        boolean ok = a != null && a.st != null && a.name != null && a.st.parties != null
                && PartyDecisions.current(a.game, a.me, a.turn, a.st);
        if (ok) {
            int at = early ? a.cand : a.idx;
            ok = at >= 0 && at < a.st.parties.length && a.name.equals(a.st.parties[at]);
        }
        if (!ok) {
            notice("政党数据已更新，请重新查看");
            refreshAll();
            return;
        }
        // 旧确认菜单返回时由入口改道重开面板：先把返回动作和滚动位置存起来，重开时取回一次。
        pending = true;
        pendingBack = back;
        pendingScroll = rowScroll;
        pendingGame = gameRef;
        pendingTurn = turn;
        pendingMe = me;
        pendingAt = now();
        close(false);
        if (early) PartyElections.confirm(a.game, a.me, a.turn, a.st, a.cand);
        else PartyRoutes.confirm(a.game, a.me, a.turn, a.st, a.idx, a.action.route());
    }

    /** 原材料贸易：关闭本面板，直接打开贸易整屏面板；从贸易返回时回到这个类别。 */
    static void openTrade() {
        if (CFG.SPECTATOR_MODE || !DivisionTouch.inputReady()) {
            notice("现在不能进行贸易");
            return;
        }
        final int self = me;
        final int saved = turn;
        final Object game = gameRef;
        final int cat = category;
        final Runnable keep = back;
        CampaignTrade$Desk d = new CampaignTrade$Desk((IndustryUi$Panel) null);
        if (!d.valid()) {
            notice("当前无法打开贸易");
            return;
        }
        Top397w.origins.put(d, new Runnable() {
            public void run() {
                reopen(cat, game, saved, self, keep);
            }
        });
        close(false);
        TradeDesk400.enter(d);
        // 贸易面板没能打开、也没有经返回入口回来：回到本面板，不把玩家丢在地图上。
        if (!TradeDesk400.open && !open) reopen(cat, game, saved, self, keep);
    }

    private static void reopen(int cat, Object game, int saved, int self, Runnable keep) {
        if (game != CFG.game || saved != Game_Calendar.TURN_ID || self != Law400.me()) return;
        try {
            show(cat, keep, null);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
        }
    }

    /** 测试和排版用：当前选项表的副本。 */
    static List<LawData400.Item> items() {
        return java.util.Collections.unmodifiableList(rows);
    }
}
