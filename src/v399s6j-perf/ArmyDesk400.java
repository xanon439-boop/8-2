package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.ConcurrentModificationException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;

/**
 * v400：钢4式“军队调拨”左侧抽屉的状态、触控与写入。注意：ArmyDesk 是原来的命令台，ArmyDesk400 是这个面板，两者不同时打开。
 *
 * 左栏是集团军群、集团军和“未编师”“新建集团军”，右栏是所选集团军或未编池的师行（可多选）和底部操作条，一屏看全、点按即操作。
 * 面板状态（选择、目标、勾选、滚动、确认态）全部是静态变量，换局、换回合、换国时清空，不新增任何存档字段，面板类也不可序列化。
 * 写入一律走 Army400（规则）：调入调出复刻 Army378Ops.commit，解散、新建、任命委托旧的 ArmyGroups / Create379a / ArmySlots；
 * 面板不读写 FieldTouch.units、ArmyDesk.picks、Army378Ops.saved、Army379.page，写入不产生地图撤销记录。
 * 与贸易面板、外交面板、法律面板互斥。只捕获在抽屉内按下的指针，抽屉外的触控交给地图和 HUD。
 * 入口（未编师提醒条、编组按钮、命令台菜单、集团军详情）放不下或打开失败时一律回落到旧界面。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class ArmyDesk400 {
    static final String TITLE = "军队调拨";
    static final int KEY_BACK = 4;
    static final int KEY_ESCAPE = 111;
    private static final long NOTICE_MS = 3500L;
    /** 超编调入、解散和首次聘用将领的二次确认的有效时间。 */
    static final long CONFIRM_MS = 3000L;
    /** 按钮执行成功后，同一屏幕位置在这段时间内忽略点击，防止连点后新按钮顶到同一位置被误触。 */
    static final long SLOT_MS = 700L;
    /** 进入确认态后，第二下与第一下的间隔不到这个时间视为连点，忽略（确认态保留）；外交、法律面板同样。 */
    static final long CONFIRM_GUARD_MS = 350L;
    /** 长按左栏集团军条目：按住不动超过这个时间再抬起，把它设为调入目标。 */
    static final long LONG_MS = 500L;
    private static final String CREATE_HINT = "点左下“+ 新建集团军”新建，再从“未编师”调入";

    static boolean open;
    static int me;
    static int turn;
    private static Object gameRef;
    /** 当前查看的集团军（Army400.POOL 为未编师池）与调入目标。 */
    static long selected = Army400.POOL;
    static long target;
    static boolean generalsMode;
    static String pickGeneral;
    static boolean focusNew;
    static final Set<Long> checked = new LinkedHashSet<Long>();
    static int entryScroll;
    static int rowScroll;
    static ArmyData400.Snap snap;
    static List<ArmyData400.Entry> entries = new ArrayList<ArmyData400.Entry>();
    static ArmyData400.Entry poolEntry = new ArmyData400.Entry();
    static ArmyData400.Entry newEntry = ArmyData400.newEntry();
    static List<ArmyData400.Row> rows = new ArrayList<ArmyData400.Row>();
    static List<ArmyData400.Op> acts = new ArrayList<ArmyData400.Op>();
    static List<ArmyData400.Op> ops = new ArrayList<ArmyData400.Op>();
    private static List<ArmyData400.Row> generalRows = new ArrayList<ArmyData400.Row>();
    static String info = "";
    private static String stats = "";
    static String notice;
    static long noticeAt;
    static String confirmKey;
    static long confirmAt;
    static DipLayout400.Hot pressed;
    /** 缓存重建次数（键不变不重建）；测试读。 */
    static int builds;
    /** 刚执行过动作的按钮：所选集团军、点击区类别、按钮序号与屏幕 y 与时刻；slotLocked 为假时无效。 */
    static boolean slotLocked;
    static long slotSel;
    static int slotKind;
    static int slotIndex;
    static int slotY;
    static long slotAt;
    private static ArmyData400.Key cachedKey;
    private static boolean stale;
    private static Memory memory;
    private static ArmyLayout400.Layout cached;
    private static DipLayout400.Params key;
    private static DipLayout400.Params screen;
    private static ArmyView400.Cols cols;
    /** 与 cached 布局同时生成的每行详情折行（绘制直接用，不再逐帧重算）。 */
    private static List<ArmyView400.Detail> details = new ArrayList<ArmyView400.Detail>();
    /** 取数后要在下一次绘制或输入前复核屏幕是否仍放得下。 */
    private static boolean refit;
    /** 集团军详情卡本帧是否画了“调拨面板”按钮（Army378Detail 的 draw 与 buttonAt 之间传递，非存档）。 */
    static boolean detailPanel;
    private static DipLayout400.Hot active;
    private static int downX;
    private static int downY;
    private static long downAt;
    private static int baseScroll;
    private static boolean owned;
    private static boolean dragged;
    private static boolean dragRows;
    private static boolean dragEntries;
    private static final BitSet capturedPointers = new BitSet();
    private static final BitSet capturedButtons = new BitSet();
    private static final BitSet capturedKeys = new BitSet();
    private static Timer expiryTimer;
    private static TimerTask expiryTask;

    private ArmyDesk400() {}

    /** 上次关闭时的调入目标：同一局、同一回合、同一国家再打开时恢复，换局、换回合、换国时作废。 */
    static final class Memory {
        /** 弱引用：面板关闭后不拖住旧的 Game 对象。 */
        WeakReference<Object> game;
        int turn;
        int me;
        long target;
    }

    // ------------------------------------------------------------------ 入口

    /** 提醒条“未编入集团军的师”的入口：打开面板看未编师池；放不下、命令台已打开或失败返回 false，回落旧的“选中全部”。 */
    static boolean openPool() {
        return enter(Army400.POOL, false);
    }

    /** 编组按钮在地图上没有选中师时的入口：打开面板并聚焦“新建集团军”。 */
    static boolean openCreate() {
        return enter(Army400.POOL, true);
    }

    private static boolean enter(long slot, boolean create) {
        try {
            if (legacyOpen()) return false;
            if (open) {
                focusNew = create;
                select(slot);
                if (create) notice(CREATE_HINT);
                redraw();
                return true;
            }
            return show(slot, create);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            return false;
        }
    }

    /** 命令台菜单与集团军详情的入口：先确认面板放得下，再离开命令台，然后打开；放不下时命令台保持原样，只提示。 */
    static void openFromDesk(long slot) {
        try {
            if (!canOpen()) {
                FieldTouch.note("屏幕空间不足，无法打开军队调拨面板");
                return;
            }
            if (legacyOpen()) legacyLeave();
            if (!enter(slot, false)) FieldTouch.note("现在不能打开军队调拨面板");
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
        }
    }

    /** 命令台“集团军与将领”菜单里“调拨面板 ›”这一行的文字。 */
    static String menuLabel() {
        return "调拨面板 ›";
    }

    /** 集团军详情卡里的按钮文字（比命令台菜单那一行短，三个按钮并排时放得进一格）。 */
    static String detailLabel() {
        return "调拨面板";
    }

    /**
     * 集团军详情卡（Army378Detail.draw）的按钮数：没有框选师时是“任命将领 / 调拨面板 / 关闭”，有框选时是“任命将领 / 编入已选 / 关闭”，
     * 最多三个，和原来一样；每格宽不小于 48 dp 且放得下文字才加“调拨面板”，否则只留“任命将领 / 关闭”两个（命令台菜单里仍有入口）。
     * innerW 是详情卡内宽（px），gap 是按钮间距。结果记在 detailPanel，buttonAt 据此把中间一格映射为调拨面板。
     */
    static int detailButtons(int picked, int innerW, int gap) {
        detailPanel = false;
        if (picked > 0) return 3;
        int bw = (innerW - gap * 2) / 3;
        int touch = DipLayout400.dp(CFG.DENSITY * MenuSurface.tradeScale400(), 48);
        if (bw >= touch && CFG.frontTextWidth(detailLabel()) <= bw - 4) {
            detailPanel = true;
            return 3;
        }
        return 2;
    }

    /** 命令台菜单的回调：打开面板并定位到命令台当前的集团军。 */
    static Runnable desk() {
        return new Runnable() {
            public void run() {
                openFromDesk(legacySlot());
            }
        };
    }

    /** 集团军详情卡按钮的入口。 */
    static void openFromDetail() {
        openFromDesk(legacySlot());
    }

    /** 面板在当前屏幕和数据下能打开（不含命令台是否打开）。 */
    private static boolean canOpen() {
        if (CFG.game == null) return false;
        int self = Army400.me();
        return self > 0 && Army400.live(self) && fits(ArmyData400.build(self), params());
    }

    /**
     * 打开面板：先判断放不放得下，放不下什么都不动（不关别的面板）；放得下再关其他三个左侧抽屉（Dip、Law、Trade），关完再读一遍状态防重入；
     * 成功后清掉地图手势并关闭集团军详情卡。
     */
    static boolean show(long slot, boolean create) {
        if (legacyOpen() || CFG.game == null || Army400.me() <= 0) return false;
        int early = Army400.me();
        if (!Army400.live(early) || !fits(ArmyData400.build(early), params())) return false;
        if (TradeDesk400.open) TradeDesk400.close();
        DipDesk400.close();
        LawDesk400.exclusive();
        Board400.close();
        ModalGuard399s9.closeAll();
        // 关闭贸易面板可能经返回入口重入：关完之后再读状态、本国和屏幕。
        int self = Army400.me();
        if (legacyOpen() || self <= 0 || CFG.game == null || !Army400.live(self)) return false;
        DipLayout400.Params p = params();
        if (!fits(ArmyData400.build(self), p)) return false;
        boolean fresh = !open;
        me = self;
        turn = Game_Calendar.TURN_ID;
        gameRef = CFG.game;
        open = true;
        screen = p.copy();
        resetTouch();
        clearConfirmation();
        slotLocked = false;
        notice = null;
        cancelExpiry();
        checked.clear();
        generalsMode = false;
        pickGeneral = null;
        focusNew = create;
        entryScroll = 0;
        rowScroll = 0;
        selected = Army400.POOL;
        target = 0;
        restore(fresh, slot);
        rebuild();
        refit = false;
        if (snap == null) {
            clearView();
            return false;
        }
        showEntry(selected);
        if (create) notice(CREATE_HINT);
        cancelMapGestures();
        legacyDetailOff();
        redraw();
        return true;
    }

    /** 查看的集团军取入口点名的（未编池或命令台当前的集团军）；同一局、同一回合、同一国家时恢复上次的调入目标。 */
    private static void restore(boolean fresh, long slot) {
        selected = slot;
        Memory m = memory;
        if (m != null && m.game != null && m.game.get() == gameRef && m.turn == turn && m.me == me) target = m.target;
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

    /** 用户关闭面板（关闭键、返回键）。 */
    static void close() {
        close(true);
    }

    private static void close(boolean user) {
        remember();
        boolean was = clearView();
        if (was) redraw();
    }

    /** 贸易、外交、法律面板打开前调用：面板互斥，无输出。 */
    static void exclusive() {
        if (open) close(false);
    }

    private static void remember() {
        if (!open || gameRef == null) return;
        Memory m = new Memory();
        m.game = new WeakReference<Object>(gameRef);
        m.turn = turn;
        m.me = me;
        m.target = target;
        memory = m;
    }

    private static boolean clearView() {
        boolean was = open;
        open = false;
        clearConfirmation();
        notice = null;
        cancelExpiry();
        resetTouch();
        entries = new ArrayList<ArmyData400.Entry>();
        rows = new ArrayList<ArmyData400.Row>();
        acts = new ArrayList<ArmyData400.Op>();
        ops = new ArrayList<ArmyData400.Op>();
        generalRows = new ArrayList<ArmyData400.Row>();
        details = new ArrayList<ArmyView400.Detail>();
        refit = false;
        checked.clear();
        info = "";
        stats = "";
        screen = null;
        key = null;
        cached = null;
        cols = null;
        gameRef = null;
        snap = null;
        cachedKey = null;
        stale = false;
        slotLocked = false;
        active = null;
        generalsMode = false;
        pickGeneral = null;
        focusNew = false;
        selected = Army400.POOL;
        target = 0;
        entryScroll = 0;
        rowScroll = 0;
        return was;
    }

    private static void log(Throwable ex) {
        System.err.println("ArmyDesk400：" + ex);
    }

    static void dispose() {
        clearView();
        memory = null;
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
        dragEntries = false;
    }

    static void cancelInteraction() {
        if (!open) return;
        resetTouch();
        clearConfirmation();
        redraw();
    }

    static boolean modal() {
        return false;
    }

    // ------------------------------------------------------------------ 数据

    /** 缓存键变了才重建快照；遇到并发修改保留旧快照，下一帧重试。 */
    private static void ensureFresh() {
        // v399s6j：绘制路径每 250ms 才比对一次缓存键（key 要扫一遍计划与师团）；stale 已置位（取数失败待重试）、
        // 还没有快照、或成员表版本/师数/回合/存档对象已变的路径不受节流影响。
        long t = now();
        if (!stale && cachedKey != null && t >= Perf400s6j.armyFreshAt && t - Perf400s6j.armyFreshAt < Perf400s6j.ARMY_FRESH_MS
                && ArmyData400.quickSame(cachedKey, me)) return;
        ensureFreshNow();
    }

    /** v399s6j：不节流的比对；触控入口（inputReady）仍每次都查，保证点击时用的是最新数据。 */
    private static void ensureFreshNow() {
        Perf400s6j.armyFreshAt = now();
        try {
            ArmyData400.Key now = ArmyData400.key(me);
            if (now == null) return;
            if (stale || cachedKey == null || !now.equals(cachedKey)) rebuild();
        } catch (ConcurrentModificationException ex) {
            stale = true;
        }
    }

    /** 重新取数（含省份名、模板名与将领名）；只在这里和写入之后做，绘制和命中从不取数。 */
    private static void rebuild() {
        ArmyData400.Snap s = ArmyData400.build(me);
        if (s == null) {
            stale = true;
            return;
        }
        stale = false;
        Perf400s6j.armyFreshAt = now();
        snap = s;
        cachedKey = s.key;
        refit = true;
        builds++;
        stats = statsText(s);
        if (generalsMode) generalRows = ArmyData400.generalRows(s, selected);
        refreshView();
    }

    private static String statsText(ArmyData400.Snap s) {
        String pp;
        try {
            pp = PoliticalPower.display(me);
        } catch (RuntimeException ex) {
            pp = "?";
        }
        return "政治点 " + pp + " · 师 " + s.total + " · 未编 " + s.pool.size();
    }

    static String stats() {
        return stats;
    }

    /** 只由界面状态（选择、勾选、目标、模式）变化引起的刷新：不重新取数。 */
    private static void refreshView() {
        ArmyData400.Snap s = snap;
        if (s == null) return;
        if (selected != Army400.POOL && !s.bySlot.containsKey(Long.valueOf(selected))) {
            selected = Army400.POOL;
            generalsMode = false;
            pickGeneral = null;
            checked.clear();
        }
        entries = s.entries;
        poolEntry = ArmyData400.poolEntry(s);
        validateTarget();
        List<ArmyData400.Row> divisions = ArmyData400.divisionRows(s, selected);
        rows = generalsMode ? generalRows : divisions;
        // 勾选只保留当前仍可调的师。
        Set<Long> usable = new LinkedHashSet<Long>();
        for (ArmyData400.Row r : divisions) if (r.kind == ArmyData400.ROW_DIV && r.usable) usable.add(Long.valueOf(r.id));
        checked.retainAll(usable);
        info = ArmyData400.info(s, selected, generalsMode);
        String block = Army400.writeBlock(me);
        List<ArmyData400.Op> rawActs = ArmyData400.actions(s, selected, generalsMode, block);
        List<ArmyData400.Op> rawOps = ArmyData400.operations(s, selected, target, checked.size(), usable.size(), block,
                generalsMode, pickedGeneral(), selected);
        acts = new ArrayList<ArmyData400.Op>();
        ops = new ArrayList<ArmyData400.Op>();
        ArmyData400.controls(rawActs, rawOps, acts, ops);
        cached = null;
        clampEntryScroll();
        clampScroll();
    }

    private static Generals$General pickedGeneral() {
        if (pickGeneral == null) return null;
        for (ArmyData400.Row r : generalRows) {
            if (r.data instanceof Generals$General && pickGeneral.equals(((Generals$General) r.data).id)) {
                return (Generals$General) r.data;
            }
        }
        return null;
    }

    /** 目标必须是另一个现有集团军；失效时取下一个。 */
    private static void validateTarget() {
        ArmyData400.Snap s = snap;
        if (s == null) return;
        if (target != 0 && target != selected && s.bySlot.containsKey(Long.valueOf(target))) return;
        target = nextTarget(0);
    }

    private static long nextTarget(long after) {
        ArmyData400.Snap s = snap;
        if (s == null || s.armies.isEmpty()) return 0;
        int at = -1;
        for (int i = 0; i < s.armies.size(); i++) if (s.armies.get(i).slot == after) at = i;
        for (int k = 1; k <= s.armies.size(); k++) {
            ArmyData400.Army a = s.armies.get((at + k) % s.armies.size());
            if (a.slot != selected) return a.slot;
        }
        return 0;
    }

    static void select(long slot) {
        if (slot != Army400.POOL && (snap == null || !snap.bySlot.containsKey(Long.valueOf(slot)))) return;
        if (slot != selected || generalsMode) {
            selected = slot;
            rowScroll = 0;
            checked.clear();
        }
        generalsMode = false;
        pickGeneral = null;
        slotLocked = false;
        clearConfirmation();
        refreshView();
        showEntry(slot);
    }

    /** 左栏跟随选择：让集团军 slot 的条目落在可见范围内（它上面紧挨着集团军群标题时一并露出）；池和固定行不在滚动区里，不处理。 */
    private static void showEntry(long slot) {
        int at = -1;
        for (int i = 0; i < entries.size(); i++) {
            ArmyData400.Entry e = entries.get(i);
            if (e.kind == ArmyData400.ENTRY_ARMY && e.slot == slot) at = i;
        }
        if (at < 0) return;
        int visible = Math.max(1, layout().visibleEntries);
        if (at < entryScroll) {
            entryScroll = at > 0 && entries.get(at - 1).kind == ArmyData400.ENTRY_GROUP ? at - 1 : at;
        } else if (at >= entryScroll + visible) {
            entryScroll = at - visible + 1;
        }
        clampEntryScroll();
    }

    private static void clampEntryScroll() {
        ArmyLayout400.Layout l = layout();
        entryScroll = Math.max(0, Math.min(entryScroll, Math.max(0, entries.size() - l.visibleEntries)));
    }

    private static void clampScroll() {
        rowScroll = Math.max(0, Math.min(rowScroll, maxScroll()));
    }

    /** 滚动上限：从这一行起往后的行（含各自的详情区）刚好都排得进师行表。 */
    static int maxScroll() {
        return ArmyLayout400.maxFirst(layout(), rows.size());
    }

    /** 当前布局下师行表各列的位置。 */
    static ArmyView400.Cols columns() {
        layout();
        return cols;
    }

    /** 一行是否被勾选（将领行是被点选）。 */
    static boolean rowOn(ArmyData400.Row r) {
        if (r.kind == ArmyData400.ROW_GENERAL) {
            return r.data instanceof Generals$General && pickGeneral != null
                    && pickGeneral.equals(((Generals$General) r.data).id);
        }
        return r.kind == ArmyData400.ROW_DIV && checked.contains(Long.valueOf(r.id));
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

    static boolean confirming(ArmyData400.Op op) {
        return op != null && confirmLive() && confirmKey.equals(confirmId(op));
    }

    private static String confirmId(ArmyData400.Op op) {
        return selected + ":" + op.code + ":" + target + ":" + pickGeneral;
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
        if (expiryTimer == null) expiryTimer = new Timer("ArmyDesk400-expiry", true);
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
        p.countryCount = entries.size();
        p.countryScroll = entryScroll;
        p.rowCount = rows.size();
        p.rowScroll = rowScroll;
        return p;
    }

    /** 顶栏左侧必须放得下的宽度：标题，或最宽的“政治点 X”（任命相关视图里政治点必须看得见）。 */
    static int headMin() {
        return Math.max(CFG.frontTextWidth(TITLE), CFG.frontTextWidth("政治点 9999.9"));
    }

    /** 按钮宽度（px）：文字宽度加内边距，确认态文字取较大者，确认前后不变宽；目标按钮按“第 99 集团军”固定宽度，名字更长的在按钮里截短。 */
    private static int[] widths(List<ArmyData400.Op> list, DipLayout400.Params p, int avail) {
        int[] w = new int[list.size()];
        int sure = CFG.frontTextWidth("再点一次确认");
        for (int i = 0; i < w.length; i++) {
            ArmyData400.Op op = list.get(i);
            // 确认态只预留“再点一次确认”和代价（如 150 PP）的宽度；动作短语太长，在按钮里按宽度截断，完整说明在底部提示条。
            int confirm = op.confirm == null ? 0 : Math.max(sure, op.cost == null ? 0 : CFG.frontTextWidth("· " + op.cost));
            int text = op.code == ArmyData400.OP_TARGET ? CFG.frontTextWidth(ArmyData400.TARGET_WIDEST) : CFG.frontTextWidth(op.label);
            w[i] = ArmyLayout400.buttonWidth(p.density, Math.max(2, p.padding), text, confirm, avail);
        }
        return w;
    }

    /**
     * 绘制、命中和滚动共用的布局，参数不变时复用。师行高度不一：放不进列里的文字移到该行下方的详情区，行被撑高；
     * 师行的命中区是整行（含详情区）。
     */
    static ArmyLayout400.Layout layout() {
        DipLayout400.Params p = params();
        if (cached == null || !p.equals(key)) {
            ArmyLayout400.Layout probe = ArmyLayout400.compute(p, new int[0], new int[0]);
            int avail = Math.max(1, probe.rightW);
            ArmyLayout400.Layout l = ArmyLayout400.compute(p, widths(acts, p, avail), widths(ops, p, avail), 0, headMin());
            int n = rows.size();
            for (int i = 0; i < n; i++) l.rowText.add(new int[] {i, -1, 0, 0});
            ArmyView400.Cols c = ArmyView400.columns(l, rows);
            // 每行的详情折行在这里算一次并缓存，绘制直接用。
            List<ArmyView400.Detail> ds = new ArrayList<ArmyView400.Detail>(n);
            for (int i = 0; i < n; i++) {
                ArmyView400.Detail d = ArmyView400.detail(l, c, rows.get(i));
                ds.add(d);
                ArmyLayout400.entry(l, i)[ArmyLayout400.R_EXTRA] = d.lines.size() * (l.th + l.pad);
            }
            l.rowFirst = Math.max(0, Math.min(p.rowScroll, Math.max(0, n - 1)));
            l.visibleRows = ArmyLayout400.stack(l, l.rowFirst, n);
            for (int k = 0; k < l.visibleRows; k++) {
                int index = l.rowFirst + k;
                l.hots.add(new DipLayout400.Hot(ArmyLayout400.HOT_ROW, index, 0, l.rightX,
                        ArmyLayout400.rowTop(l, index), l.rightW, ArmyLayout400.rowHeight(l, index)));
            }
            cached = l;
            key = p;
            cols = c;
            details = ds;
        }
        return cached;
    }

    /** 第 index 行的详情折行（布局阶段缓存的，没有则为 null）。 */
    static ArmyView400.Detail detailOf(int index) {
        layout();
        return index >= 0 && index < details.size() ? details.get(index) : null;
    }

    /**
     * 在 p 的屏幕上，池、集团军、将领三个视图的最坏按钮组合（按钮最多、名字最长）是否都排得下：
     * 用真实的按钮生成器（ArmyData400.actions / operations）和真实的宽度算法核对，所以按钮折行造成的师行表变矮也算在内。
     */
    static boolean fits(ArmyData400.Snap s, DipLayout400.Params p) {
        if (s == null) return false;
        long longest = Army400.POOL;
        int best = -1;
        for (ArmyData400.Army a : s.armies) {
            if (a.name.length() > best) {
                best = a.name.length();
                longest = a.slot;
            }
        }
        Generals$General pick = null;
        for (Generals$General g : Army400.candidates(s.civ)) {
            if (g.name != null && (pick == null || g.name.length() > pick.name.length())) pick = g;
        }
        boolean[][] views = {{false, false}, {true, false}, {true, true}};
        for (boolean[] v : views) {
            long slot = v[0] ? longest : Army400.POOL;
            if (v[0] && longest == Army400.POOL) continue;
            List<ArmyData400.Op> a = new ArrayList<ArmyData400.Op>();
            List<ArmyData400.Op> o = new ArrayList<ArmyData400.Op>();
            ArmyData400.controls(ArmyData400.actions(s, slot, v[1], null),
                    ArmyData400.operations(s, slot, longest, 99, 99, null, v[1], pick, slot), a, o);
            DipLayout400.Params probe = p.copy();
            probe.countryCount = 99;
            probe.rowCount = 99;
            probe.countryScroll = 0;
            probe.rowScroll = 0;
            int avail = Math.max(1, ArmyLayout400.compute(probe, new int[0], new int[0]).rightW);
            // 最坏情况：目标按钮固定宽度（第 99 集团军）、确认态最宽（widths 已把“再点一次确认”与代价计入）、名字最长的集团军。
            if (!ArmyLayout400.usable(p, widths(a, p, avail), widths(o, p, avail), headMin())) return false;
        }
        return true;
    }

    private static boolean updateScreen() {
        DipLayout400.Params p = params();
        if (p.sameScreen(screen)) return true;
        if (!fits(snap, p)) {
            close(false);
            FieldTouch.note("屏幕空间不足，军队调拨面板已关闭");
            return false;
        }
        screen = p.copy();
        resetTouch();
        clearConfirmation();
        cached = null;
        clampEntryScroll();
        clampScroll();
        return true;
    }

    /** 回合、存档对象或本国变了：面板里的数据作废，关闭。命令台被打开时也关闭（两者不同时存在）。 */
    private static boolean stillValid() {
        if (gameRef != null && gameRef == CFG.game && turn == Game_Calendar.TURN_ID && me == Army400.me()
                && Army400.live(me) && !legacyOpen()) {
            return true;
        }
        close(false);
        return false;
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        if (!open) return;
        try {
            if (!stillValid() || !updateScreen()) return;
            ensureFresh();
            if (!open || !refit()) return;
            ArmyView400.draw(b);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            FieldTouch.note("军队调拨面板暂时无法绘制");
        }
    }

    // ------------------------------------------------------------------ 触控

    static boolean down(int x, int y, int pointer, int button) {
        if (!open) return false;
        ArmyLayout400.Layout l = layout();
        if (x < l.x0 || x >= l.x1 || y < l.y0 || y >= l.y1) return false;
        if (pointer == 0 && button > 0) capturedButtons.set(button);
        else capturedPointers.set(pointer);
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
        downAt = now();
        dragged = false;
        owned = true;
        ArmyLayout400.Layout l = layout();
        DipLayout400.Hot hit = l.hit(x, y);
        // 被防连点忽略的按钮不显示按下态，抬起时也不会触发。
        pressed = hit != null && isButton(hit) && slotIgnored(hit) ? null : hit;
        dragRows = l.inRows(x, y);
        dragEntries = l.inEntries(x, y);
        baseScroll = dragRows ? rowScroll : entryScroll;
        if (confirmKey != null && !(pressed != null && isButton(pressed) && isConfirmButton(pressed))) {
            clearConfirmation();
        }
    }

    private static boolean isButton(DipLayout400.Hot h) {
        return h.id == ArmyLayout400.HOT_ACT || h.id == ArmyLayout400.HOT_OP;
    }

    private static ArmyData400.Op opOf(DipLayout400.Hot h) {
        List<ArmyData400.Op> list = h.id == ArmyLayout400.HOT_ACT ? acts : ops;
        return h.arg >= 0 && h.arg < list.size() ? list.get(h.arg) : null;
    }

    private static boolean isConfirmButton(DipLayout400.Hot h) {
        ArmyData400.Op op = opOf(h);
        return op != null && confirmKey != null && confirmKey.equals(confirmId(op));
    }

    static boolean move(int x, int y, int pointer) {
        boolean captured = capturedPointers.get(pointer) || (pointer == 0 && !capturedButtons.isEmpty());
        if (!captured || !open) return captured;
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
        ArmyLayout400.Layout l = layout();
        int slop = Math.max(l.dp8, 1);
        if (!dragged && Math.abs(y - downY) + Math.abs(x - downX) > slop) {
            dragged = true;
            pressed = null;
            slotLocked = false;
            clearConfirmation();
        }
        if (dragged && dragRows) {
            // 按每一行的实际高度（含详情区）累计换算，手指走多远行表就跟多远。
            rowScroll = ArmyLayout400.scrollBy(l, rows.size(), baseScroll, downY - y);
            clampScroll();
        } else if (dragged && dragEntries) {
            int step = Math.max(1, l.listStep);
            entryScroll = baseScroll + (downY - y) / step;
            clampEntryScroll();
        }
    }

    static boolean up(int x, int y, int pointer, int button) {
        BitSet captures = pointer == 0 && button > 0 ? capturedButtons : capturedPointers;
        int index = captures == capturedButtons ? button : pointer;
        boolean captured = captures.get(index);
        captures.clear(index);
        if (!captured || !open) return captured;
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
        ArmyLayout400.Layout l = layout();
        if (Math.abs(y - downY) + Math.abs(x - downX) > l.dp8) {
            wasDragged = true;
            slotLocked = false;
            clearConfirmation();
        }
        resetTouch();
        if (wasDragged || start == null) return;
        DipLayout400.Hot end = l.hit(x, y);
        if (end != null && end.id == start.id && end.arg == start.arg && end.arg2 == start.arg2) {
            if (end.id == ArmyLayout400.HOT_ENTRY && now() - downAt >= LONG_MS && setTargetFromEntry(end)) return;
            activate(end);
        }
    }

    /**
     * 长按左栏的集团军条目：不动、按住超过 LONG_MS 后抬起，直接把它设为调入目标（不弹菜单）；
     * 已选中的那个集团军、集团军群标题、固定行不处理，仍按普通点按。成功返回 true。
     */
    private static boolean setTargetFromEntry(final DipLayout400.Hot h) {
        if (h.arg < 0 || h.arg >= entries.size()) return false;
        final ArmyData400.Entry e = entries.get(h.arg);
        if (e.kind != ArmyData400.ENTRY_ARMY || e.slot == selected || snap == null || !snap.bySlot.containsKey(Long.valueOf(e.slot))) return false;
        runInput(new Runnable() {
            public void run() {
                clearConfirmation();
                focusNew = false;
                target = e.slot;
                refreshView();
                notice("已设为调入目标：" + e.line1);
            }
        });
        return true;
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
        if (!stillValid() || !updateScreen()) return false;
        ensureFreshNow();
        return open && refit();
    }

    /** 取数之后复核：用最长名称与确认态最宽的组合再查一次，仍放不下就提示并关闭面板。 */
    private static boolean refit() {
        if (!refit) return true;
        refit = false;
        if (fits(snap, params())) return true;
        close(false);
        FieldTouch.note("屏幕空间不足，军队调拨面板已关闭");
        return false;
    }

    private static void runInput(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            FieldTouch.note("军队调拨面板暂时无法操作");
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
        if (!isButton(h)) clearConfirmation();
        if (h.id != ArmyLayout400.HOT_ENTRY || h.arg != ArmyLayout400.ARG_NEW) focusNew = false;
        switch (h.id) {
            case ArmyLayout400.HOT_CLOSE:
                close();
                break;
            case ArmyLayout400.HOT_ENTRY:
                entryTap(h);
                break;
            case ArmyLayout400.HOT_ROW:
                rowTap(h.arg);
                break;
            case ArmyLayout400.HOT_ACT:
            case ArmyLayout400.HOT_OP:
                if (slotIgnored(h)) break;
                active = h;
                try {
                    press(h);
                } finally {
                    active = null;
                }
                break;
            default:
                break;
        }
    }

    private static void entryTap(DipLayout400.Hot h) {
        if (h.arg == ArmyLayout400.ARG_POOL) {
            select(Army400.POOL);
        } else if (h.arg == ArmyLayout400.ARG_NEW) {
            if (slotIgnored(h)) return;
            active = h;
            try {
                create();
            } finally {
                active = null;
            }
        } else if (h.arg >= 0 && h.arg < entries.size()) {
            ArmyData400.Entry e = entries.get(h.arg);
            if (e.kind == ArmyData400.ENTRY_ARMY) select(e.slot);
        }
        redraw();
    }

    private static void rowTap(int index) {
        if (index < 0 || index >= rows.size()) return;
        ArmyData400.Row r = rows.get(index);
        if (r.kind == ArmyData400.ROW_GENERAL) {
            if (!r.usable) {
                notice(r.status);
                return;
            }
            Generals$General g = (Generals$General) r.data;
            pickGeneral = g.id.equals(pickGeneral) ? null : g.id;
            refreshView();
            return;
        }
        if (r.kind != ArmyData400.ROW_DIV) return;
        if (!r.usable) {
            notice(r.name + "：" + r.status);
            return;
        }
        Long id = Long.valueOf(r.id);
        if (!checked.remove(id)) checked.add(id);
        refreshView();
    }

    /**
     * 刚执行过动作的那个按钮，0.7 秒内同一屏幕位置的点击直接忽略。按（所选集团军、点击区类别、按钮序号、y）判断：
     * 执行后按钮会换成别的文字与宽度，左缘会移动，所以不比较 x；别的按钮不受影响。
     */
    private static boolean slotIgnored(DipLayout400.Hot h) {
        if (!slotLocked) return false;
        if (now() - slotAt >= SLOT_MS) {
            slotLocked = false;
            return false;
        }
        return selected == slotSel && h.id == slotKind && h.arg == slotIndex && h.y == slotY;
    }

    private static void lockSlot() {
        if (active == null) return;
        slotLocked = true;
        slotSel = selected;
        slotKind = active.id;
        slotIndex = active.arg;
        slotY = active.y;
        slotAt = now();
    }

    /** 点按钮：不可用只提示原因；要二次确认的第一次变确认态，3 秒内再点一次才执行。 */
    private static void press(DipLayout400.Hot h) {
        ArmyData400.Op op = opOf(h);
        if (op == null) return;
        if (!op.enabled) {
            clearConfirmation();
            notice(op.reason != null ? op.reason : "现在不能执行");
            return;
        }
        if (op.confirm != null) {
            String id = confirmId(op);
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
        execute(op);
    }

    /** 执行一个按钮的动作：每次都先校验面板状态与写入前置条件，成功后重新取数并提示。 */
    static void execute(ArmyData400.Op op) {
        if (!stillValid()) return;
        ArmyData400.Snap s = snap;
        DivisionModel$State st = s == null ? null : s.st;
        if (st == null || Army400.state(me) != st) {
            rebuild();
            notice("部队数据已变化，请重新选择");
            return;
        }
        boolean writes = op.code != ArmyData400.OP_TARGET && op.code != ArmyData400.OP_SELECT
                && op.code != ArmyData400.ACT_BACK && op.code != ArmyData400.ACT_APPOINT;
        if (writes) {
            String block = Army400.writeBlock(me);
            if (block != null) {
                notice(block);
                return;
            }
        }
        switch (op.code) {
            case ArmyData400.OP_TARGET:
                target = nextTarget(target);
                refreshView();
                redraw();
                return;
            case ArmyData400.OP_SELECT:
                toggleAll();
                return;
            case ArmyData400.ACT_APPOINT:
                generalsMode = true;
                pickGeneral = null;
                generalRows = ArmyData400.generalRows(s, selected);
                rowScroll = 0;
                refreshView();
                redraw();
                return;
            case ArmyData400.ACT_BACK:
                generalsMode = false;
                pickGeneral = null;
                rowScroll = 0;
                refreshView();
                redraw();
                return;
            default:
                break;
        }
        String result = null;
        boolean changed = false;
        switch (op.code) {
            case ArmyData400.OP_MOVE: {
                List<Long> ids = checkedIds();
                // 调入后超编的走“超编调入”的二次确认；按钮已禁用，这里再按最新数据挡一次。
                if (target != Army400.POOL && Army400.count(st, target) + ids.size() > s.limit) {
                    notice(ArmyData400.OVER_REASON);
                    return;
                }
                result = assign(st, target, ids, op);
                changed = result == null;
                break;
            }
            case ArmyData400.OP_OUT:
                result = assign(st, Army400.POOL, checkedIds(), op);
                changed = result == null;
                break;
            case ArmyData400.OP_ALL: {
                long dest = target;
                int room = s.limit - Army400.count(st, dest);
                List<Long> ids = new ArrayList<Long>();
                for (ArmyData400.Row r : rows) {
                    if (r.kind == ArmyData400.ROW_DIV && r.usable && ids.size() < room) ids.add(Long.valueOf(r.id));
                }
                result = assign(st, dest, ids, op);
                changed = result == null;
                break;
            }
            case ArmyData400.OP_OVER: {
                List<Long> ids = checkedIds();
                if (ids.isEmpty()) {
                    for (ArmyData400.Row r : rows) if (r.kind == ArmyData400.ROW_DIV && r.usable) ids.add(Long.valueOf(r.id));
                }
                result = assign(st, target, ids, op);
                changed = result == null;
                break;
            }
            case ArmyData400.ACT_DISBAND:
                result = Army400.doDisband(me, st, selected);
                changed = result == null;
                if (changed) {
                    selected = Army400.POOL;
                    generalsMode = false;
                    checked.clear();
                    rowScroll = 0;
                }
                break;
            case ArmyData400.ACT_UNAPPOINT:
                result = Army400.doAppoint(me, st, selected, "");
                changed = result == null;
                break;
            case ArmyData400.OP_APPOINT:
                result = Army400.doAppoint(me, st, selected, pickGeneral == null ? "" : pickGeneral);
                changed = result == null;
                if (changed) {
                    generalsMode = false;
                    pickGeneral = null;
                }
                break;
            default:
                return;
        }
        String text = changed ? Army400.done : result;
        // 写入成功：命令台自己的撤销快照作废，与旧版解散一致（Army382Undo 由成员表的写入钩子自行标记已变化的师，不必处理）。
        if (changed) ArmyDesk.undoState = null;
        rebuild();
        if (!refit()) return;
        if (changed) lockSlot();
        if (text != null) notice(text);
        else redraw();
    }

    private static String assign(DivisionModel$State st, long dest, List<Long> ids, ArmyData400.Op op) {
        if (dest != Army400.POOL && !snap.bySlot.containsKey(Long.valueOf(dest))) return "目标集团军已变化，请重新选择";
        int[] moved = new int[1];
        String r = Army400.doAssign(me, st, dest, ids, moved);
        if (r == null) checked.removeAll(ids);
        return r;
    }

    private static List<Long> checkedIds() {
        return new ArrayList<Long>(checked);
    }

    private static void toggleAll() {
        List<Long> all = new ArrayList<Long>();
        for (ArmyData400.Row r : ArmyData400.divisionRows(snap, selected)) {
            if (r.kind == ArmyData400.ROW_DIV && r.usable) all.add(Long.valueOf(r.id));
        }
        if (!all.isEmpty() && checked.containsAll(all)) checked.clear();
        else checked.addAll(all);
        refreshView();
        redraw();
    }

    /** 新建空集团军（免费）：成功后把它设为调入目标，继续留在当前视图。 */
    private static void create() {
        if (!stillValid()) return;
        ArmyData400.Snap s = snap;
        DivisionModel$State st = s == null ? null : s.st;
        if (st == null || Army400.state(me) != st) {
            rebuild();
            notice("部队数据已变化，请重新选择");
            return;
        }
        String block = Army400.writeBlock(me);
        if (block != null) {
            notice(block);
            return;
        }
        long slot = Army400.doCreate(me, st);
        if (slot == 0L) {
            rebuild();
            notice("新建失败，请稍后再试");
            return;
        }
        ArmyDesk.undoState = null;
        rebuild();
        if (!refit()) return;
        if (slot != selected && snap != null && snap.bySlot.containsKey(Long.valueOf(slot))) target = slot;
        refreshView();
        showEntry(slot);
        lockSlot();
        notice(Army400.done);
    }

    // ------------------------------------------------------------------ 旧命令台（只经这三个方法碰）

    /** 命令台（ArmyDesk，不是本面板）是否打开。 */
    private static boolean legacyOpen() {
        return ArmyDesk.panel != null;
    }

    /** 命令台当前的集团军；没有返回未编池。 */
    private static long legacySlot() {
        long d = Army378.detail;
        long slot = d > 0 ? d : ArmyDesk.slot;
        return slot > 0 ? slot : Army400.POOL;
    }

    /** 离开命令台（SlotStrip.leave 是旧界面自己的离开流程）。 */
    private static void legacyLeave() {
        SlotStrip.leave();
    }

    /** 面板打开成功后关闭集团军详情卡。 */
    private static void legacyDetailOff() {
        Army378.detail = 0L;
    }

    /** 测试和排版用：当前师行表的副本。 */
    static List<ArmyData400.Row> items() {
        return java.util.Collections.unmodifiableList(rows);
    }
}
