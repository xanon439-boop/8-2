package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;

/**
 * v400：钢4式外交整屏面板的状态、触控与写入。
 *
 * 左侧国家列表，右侧所选国家的行动表，一屏看全、点按即操作。面板状态（选中国家、数量、排序、确认态）
 * 全部是静态变量，不新增任何存档字段。行动一律走 Dip400（规则）或原有入口（Vol340、Equipment、TradeDesk400）。
 * 与 TradeDesk400 互斥：打开一个先关另一个；打开时吞掉全部触控，地图和 HUD 都不响应。
 */
final class DipDesk400 {
    static final int KEY_BACK = 4;
    static final int KEY_ESCAPE = 111;
    private static final long NOTICE_MS = 3500L;
    /** 花点数的行动二次确认的有效时间。 */
    static final long CONFIRM_MS = 3000L;
    /** 按钮执行成功后，同一屏幕位置在这段时间内忽略点击，防止连点后新按钮顶到同一位置被误触。 */
    static final long SLOT_MS = 700L;
    /** 进入确认态后，第二下与第一下的间隔不到这个时间视为连点，忽略（确认态保留），与军队面板一致。 */
    static final long CONFIRM_GUARD_MS = 350L;

    static boolean open;
    static int me;
    static int target;
    /** 最近一次选中的国家（只在内存里，不存档）：顶部 HUD 的“外交”页签据此回到上次看的国家；dispose 时清零。 */
    static int last400;
    static int turn;
    private static Object gameRef;
    static int sortMode;
    static int filterMode;
    static int countryScroll;
    static int rowScroll;
    static int volN = 1;
    static final int[] qty = new int[DipData400.EQUIPMENT];
    static boolean partyOpen;
    static List<DipData400.Country> countries = new ArrayList<DipData400.Country>();
    static List<DipData400.Item> rows = new ArrayList<DipData400.Item>();
    static String notice;
    static long noticeAt;
    static String confirmKey;
    static long confirmAt;
    static DipLayout400.Hot pressed;
    /** 刚执行过动作的按钮位置（屏幕坐标）与时刻；slotLocked 为假时无效。 */
    static boolean slotLocked;
    static int slotX;
    static int slotY;
    static long slotAt;
    private static DipLayout400.Hot active;

    private static Set<Integer> near;
    private static DipLayout400.Params key;
    private static DipLayout400.Layout cached;
    private static DipLayout400.Params screen;
    private static int downX;
    private static int downY;
    private static int lastX = Integer.MAX_VALUE;
    private static int baseScroll;
    private static boolean owned;
    private static boolean dragged;
    /** 0 无，1 国家列表，2 行动表。 */
    private static int dragList;
    private static final BitSet capturedPointers = new BitSet();
    private static final BitSet capturedButtons = new BitSet();
    private static final BitSet capturedKeys = new BitSet();
    private static Timer expiryTimer;
    private static TimerTask expiryTask;

    private DipDesk400() {}

    // ------------------------------------------------------------------ 入口

    /** DiplomaticIntel 里原“外交关系总览 ›”按钮的入口：打开面板并选中当前国家，放不下时回到原总览菜单。 */
    static void openFor(SliderMenu menu) {
        if (!open(CFG.getActiveCivInfo())) Dip345.overview(menu);
    }

    /**
     * 顶部 HUD“外交”页签（Dept314.diplomacy）的入口：打开面板，回到上次看的国家；上次的国家无效或就是本国时
     * 落到列表第一项。屏幕放不下或面板没能打开时返回 false，调用方回落到旧的三行菜单。
     */
    static boolean openTab(int self) {
        try {
            int t = last400;
            if (t <= 0 || t == self) t = 0;
            return DipLayout400.usable(params()) && open(t);
        } catch (RuntimeException | LinkageError ex) {
            log(ex);
            return false;
        }
    }

    /** 外交部门国家列表选中国家之后：CFG 里已经是该国，直接打开面板。 */
    static void openActive() {
        open(CFG.getActiveCivInfo());
    }

    /** 国家页左栏：放得下时只追加一行“外交行动 ›”，放不下时保留原来的整列行动。 */
    static void extend(List list) {
        try {
            final int self = Dip345.me();
            final int t = CFG.getActiveCivInfo();
            if (self <= 0 || t <= 0 || self == t || list == null || list.isEmpty() || !Dip400.live(t)) return;
            if (!DipLayout400.usable(params())) {
                Dip345.extend(list);
                return;
            }
            MenuElement last = (MenuElement) list.get(list.size() - 1);
            list.add(new Dip345$Row(Images.diplo_message, "外交行动 ›", last.getPosY() + last.getHeight(),
                    last.getWidth(), last.getHeight(), true, new Runnable() {
                        public void run() {
                            open(t);
                        }
                    }, "打开外交整屏面板：左边选国家，右边直接看到每个行动的代价、效果和冷却，点按即执行。"));
        } catch (RuntimeException ex) {
            // 加不上时保持原版列表
        }
    }

    /** 外交部门国家列表等入口：直接打开面板并选中 t。 */
    static boolean open(int t) {
        try {
            return show(t);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            FieldTouch.note("外交面板暂时无法打开");
            return false;
        }
    }

    private static boolean show(int t) {
        int self = Dip400.me();
        if (self <= 0) {
            FieldTouch.note("现在不能进行外交操作");
            return false;
        }
        DipLayout400.Params p = params();
        if (!DipLayout400.usable(p)) return false;
        if (TradeDesk400.open) TradeDesk400.close();
        LawDesk400.exclusive();
        ArmyDesk400.close();
        Board400.close();
        ModalGuard399s9.closeAll();
        boolean fresh = !open;
        me = self;
        turn = Game_Calendar.TURN_ID;
        gameRef = CFG.game;
        near = null;
        if (fresh) {
            sortMode = DipData400.SORT_NEAR;
            filterMode = 0;
        }
        open = true;
        screen = p.copy();
        resetTouch();
        clearConfirmation();
        notice = null;
        cancelExpiry();
        rebuildCountries();
        int pick = t;
        String redirect = null;
        if (pick == me) redirect = "本国不能对自己外交";
        else if (pick > 0 && !Dip400.live(pick)) redirect = "该国已不存在";
        if (pick <= 0 || pick == me || !Dip400.live(pick)) pick = countries.isEmpty() ? 0 : countries.get(0).civ;
        if (pick <= 0) {
            clearView();
            FieldTouch.note("没有可以外交的国家");
            return false;
        }
        select(pick);
        scrollToTarget();
        cancelMapGestures();
        if (redirect != null) notice(redirect + "，已改选 " + Dip345.name(pick));
        redraw();
        return true;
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

    static void close() {
        if (clearView()) redraw();
    }

    /** 贸易面板打开前调用：面板互斥，无输出。 */
    static void exclusive() {
        if (open) close();
    }

    private static boolean clearView() {
        boolean was = open;
        open = false;
        clearConfirmation();
        notice = null;
        cancelExpiry();
        resetTouch();
        countries = new ArrayList<DipData400.Country>();
        rows = new ArrayList<DipData400.Item>();
        near = null;
        screen = null;
        key = null;
        cached = null;
        gameRef = null;
        target = 0;
        partyOpen = false;
        slotLocked = false;
        active = null;
        java.util.Arrays.fill(qty, 0);
        volN = 1;
        return was;
    }

    private static void log(Throwable ex) {
        System.err.println("DipDesk400：" + ex);
    }

    static void dispose() {
        clearView();
        last400 = 0;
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
        dragList = 0;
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

    private static void rebuildCountries() {
        Perf400s6j.dipSeq++; // v399s6j：作废头部点数串/国家信息串缓存
        if (near == null) near = DipData400.neighbors(CFG.game, me);
        countries = DipData400.countries(me, near, sortMode, filterMode);
        cached = null;
        clampScroll();
    }

    private static void rebuildRows() {
        Perf400s6j.dipSeq++; // v399s6j：作废头部点数串/国家信息串缓存
        if (target > 0) {
            try {
                int room = Vol340.room(me, target);
                volN = Math.max(1, Math.min(volN, Math.max(1, room)));
            } catch (RuntimeException ex) {
                volN = 1;
            }
            for (int k = 0; k < qty.length; k++) qty[k] = Math.max(0, Math.min(qty[k], Dip400.stock(me, k)));
            rows = DipData400.rows(me, target, volN, qty, partyOpen);
        } else {
            rows = new ArrayList<DipData400.Item>();
        }
        cached = null;
        clampScroll();
    }

    static void select(int civ) {
        if (civ > 0) last400 = civ;
        if (civ != target) {
            target = civ;
            java.util.Arrays.fill(qty, 0);
            volN = 1;
            partyOpen = false;
            rowScroll = 0;
        }
        clearConfirmation();
        rebuildRows();
    }

    private static void scrollToTarget() {
        for (int i = 0; i < countries.size(); i++) {
            if (countries.get(i).civ == target) {
                countryScroll = i;
                break;
            }
        }
        clampScroll();
    }

    private static void clampScroll() {
        DipLayout400.Layout l = layout();
        countryScroll = Math.max(0, Math.min(countryScroll, Math.max(0, countries.size() - Math.max(1, l.visibleCountries))));
        rowScroll = Math.max(0, Math.min(rowScroll, Math.max(0, rows.size() - Math.max(1, l.visibleRows))));
    }

    /** 重新取数并保留滚动位置和选中项（写入之后、点数变化之后调用）。 */
    static void refreshAll() {
        rebuildCountries();
        rebuildRows();
    }

    static void notice(String text) {
        notice = text;
        noticeAt = now();
        FieldTouch.note(text);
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

    static boolean confirming(String itemKey, DipData400.Btn b) {
        return confirmLive() && confirmKey.equals(confirmId(itemKey, b));
    }

    private static String confirmId(String itemKey, DipData400.Btn b) {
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
        if (expiryTimer == null) expiryTimer = new Timer("DipDesk-expiry", true);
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
        p.countryCount = countries.size();
        p.countryScroll = countryScroll;
        p.rowCount = rows.size();
        p.rowScroll = rowScroll;
        return p;
    }

    /** 绘制、命中和滚动共用的布局，参数不变时复用；行动表按钮的命中区在这里一并生成。 */
    static DipLayout400.Layout layout() {
        DipLayout400.Params p = params();
        if (cached == null || !p.equals(key)) {
            DipLayout400.Layout l = DipLayout400.compute(p);
            int shown = Math.min(l.visibleRows, rows.size() - l.rowFirst);
            for (int k = 0; k < shown; k++) {
                DipData400.Item item = rows.get(l.rowFirst + k);
                int[] widths = new int[item.buttons.size()];
                for (int i = 0; i < widths.length; i++) {
                    widths[i] = DipLayout400.dp(p.density, item.buttons.get(i).widthDp());
                }
                int textRight = l.buttons(k, l.rowFirst + k, widths);
                l.rowText.add(new int[] {l.rowFirst + k, textRight});
            }
            cached = l;
            key = p;
        }
        return cached;
    }

    private static boolean updateScreen() {
        DipLayout400.Params p = params();
        if (p.sameScreen(screen)) return true;
        if (!DipLayout400.usable(p)) {
            close();
            FieldTouch.note("屏幕空间不足，外交面板已关闭");
            return false;
        }
        screen = p.copy();
        resetTouch();
        clearConfirmation();
        cached = null;
        clampScroll();
        return true;
    }

    /** 回合、存档对象或本国变了：面板里的数据作废，关闭。 */
    private static boolean stillValid() {
        if (gameRef != null && gameRef == CFG.game && turn == Game_Calendar.TURN_ID && me == Dip400.me()
                && Dip400.live(me)) {
            return true;
        }
        close();
        return false;
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        if (!open) return;
        try {
            if (!stillValid() || !updateScreen()) return;
            DipView400.draw(b);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            FieldTouch.note("外交面板暂时无法绘制");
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
        pressed = l.hit(x, y);
        dragList = l.inCountries(x, y) ? 1 : l.inRows(x, y) ? 2 : 0;
        baseScroll = dragList == 1 ? countryScroll : rowScroll;
        if (confirmKey != null && !(pressed != null && pressed.id == DipLayout400.HOT_BUTTON && isConfirmButton(pressed))) {
            clearConfirmation();
        }
    }

    private static boolean isConfirmButton(DipLayout400.Hot h) {
        DipData400.Item item = h.arg >= 0 && h.arg < rows.size() ? rows.get(h.arg) : null;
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
            clearConfirmation();
        }
        if (dragged && dragList != 0) {
            int step = Math.max(1, dragList == 1 ? l.listStep : l.rowStep);
            int moved = (downY - y) / step;
            if (dragList == 1) countryScroll = baseScroll + moved;
            else rowScroll = baseScroll + moved;
            clampScroll();
        }
    }

    static boolean up(int x, int y, int pointer, int button) {
        java.util.BitSet captures = pointer == 0 && button > 0 ? capturedButtons : capturedPointers;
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
                DipLayout400.Layout l = layout();
                int delta = amount > 0 ? 1 : amount < 0 ? -1 : 0;
                if (lastX < l.rightX) countryScroll += delta;
                else rowScroll += delta;
                clampScroll();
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
            FieldTouch.note("外交面板暂时无法操作");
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
        if (h.id != DipLayout400.HOT_BUTTON) clearConfirmation();
        switch (h.id) {
            case DipLayout400.HOT_CLOSE:
                close();
                break;
            case DipLayout400.HOT_OVERVIEW: {
                int self = me;
                close();
                Vol340.diplomacy(self);
                break;
            }
            case DipLayout400.HOT_SORT:
                sortMode = (sortMode + 1) % DipData400.SORT_NAMES.length;
                countryScroll = 0;
                rebuildCountries();
                notice("按" + DipData400.SORT_NAMES[sortMode] + "排序");
                break;
            case DipLayout400.HOT_FILTER:
                filterMode = (filterMode + 1) % DipData400.FILTER_NAMES.length;
                countryScroll = 0;
                rebuildCountries();
                notice("显示：" + DipData400.FILTER_NAMES[filterMode] + "（" + countries.size() + " 国）");
                break;
            case DipLayout400.HOT_COUNTRY:
                if (h.arg >= 0 && h.arg < countries.size()) select(countries.get(h.arg).civ);
                break;
            case DipLayout400.HOT_BUTTON:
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

    /** 同一位置刚执行过动作，0.7 秒内的点击直接忽略。 */
    private static boolean slotIgnored(DipLayout400.Hot h) {
        if (!slotLocked) return false;
        if (now() - slotAt >= SLOT_MS) {
            slotLocked = false;
            return false;
        }
        return h.x == slotX && h.y == slotY;
    }

    /** 点行动按钮：不可用只提示原因；要花点数的第一次变确认态，3 秒内再点一次才执行。 */
    static void press(int row, int button) {
        if (row < 0 || row >= rows.size()) return;
        DipData400.Item item = rows.get(row);
        if (button < 0 || button >= item.buttons.size()) return;
        DipData400.Btn b = item.buttons.get(button);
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

    private static String name() {
        return Dip345.name(target);
    }

    /** 执行一个按钮的动作：每次都先校验面板状态，成功后刷新点数、行动表和左侧国家栏。 */
    static void execute(DipData400.Btn b) {
        if (!stillValid()) return;
        String text = null;
        boolean changed = true;
        switch (b.code) {
            case DipData400.ACT_VOL_MINUS:
                volN = Math.max(1, volN - 1);
                changed = false;
                break;
            case DipData400.ACT_VOL_PLUS:
                volN++;
                changed = false;
                break;
            case DipData400.ACT_VOL_SEND: {
                String why = DipData400.volunteerWhy(me, target);
                if (why != null) {
                    text = why;
                    break;
                }
                int sent = Vol340.send(me, target, Math.min(b.param, Vol340.room(me, target)));
                text = sent > 0 ? "已派出 " + sent + " 个师，" + Vol340.TRANSIT + " 天后到达" : "没有空闲的师可派";
                break;
            }
            case DipData400.ACT_VOL_RECALL: {
                int k = Vol340.recall(me, target);
                text = "已召回 " + k + " 个师（" + Vol340.TRANSIT + " 天后回到本国）";
                break;
            }
            case DipData400.ACT_VOL_COMMAND: {
                int t = target;
                close();
                Vol343.enter(t);
                return;
            }
            case DipData400.ACT_VOL_SELF: {
                boolean mine = Vol343.count(me, target) > 0;
                Vol340.setSelf(me, target, !mine);
                text = mine ? "已交给 " + name() + " 指挥" : "已收回指挥权，由本国在地图上指挥";
                break;
            }
            case DipData400.ACT_GUARANTEE: {
                String r = Dip400.doGuarantee(me, target);
                text = r != null ? r : "已保障 " + name() + " 独立，剩 " + Dip400.guaranteeLeft(me, target) + " 天";
                break;
            }
            case DipData400.ACT_GUARANTEE_REVOKE: {
                String r = Dip400.doRevokeGuarantee(me, target);
                text = r != null ? r : "已结束保障";
                break;
            }
            case DipData400.ACT_ATTACHE: {
                String r = Dip400.doAttache(me, target);
                text = r != null ? r : "已向 " + name() + " 派驻武官";
                break;
            }
            case DipData400.ACT_ATTACHE_RECALL: {
                String r = Dip400.doRecallAttache(me, target);
                text = r != null ? r : "已召回驻 " + name() + " 的武官";
                break;
            }
            case DipData400.ACT_EMBARGO: {
                String r = Dip400.doEmbargo(me, target);
                text = r != null ? r : Dip400.embargoNote(target);
                break;
            }
            case DipData400.ACT_LIFT: {
                String r = Dip400.doLift(me, target);
                text = r != null ? r : "已解除对 " + name() + " 的禁运";
                break;
            }
            case DipData400.ACT_PARTY_TOGGLE:
                partyOpen = !partyOpen;
                changed = false;
                break;
            case DipData400.ACT_PARTY_PICK: {
                String r = Dip400.doParty(me, target, b.param);
                if (r == null) {
                    partyOpen = false;
                    text = Dip400.partyNote(me, target);
                } else {
                    text = r;
                }
                break;
            }
            case DipData400.ACT_TRADE:
                openTrade();
                return;
            case DipData400.ACT_EQ_MINUS:
                qty[b.param] = Math.max(0, qty[b.param] - 1);
                changed = false;
                break;
            case DipData400.ACT_EQ_PLUS:
                qty[b.param] = Math.min(Dip400.stock(me, b.param), qty[b.param] + 1);
                changed = false;
                break;
            case DipData400.ACT_EQ_GAP: {
                if (b.param < 0) {
                    double[] def = DipData400.deficit(target);
                    for (int k = 0; k < qty.length; k++) {
                        qty[k] = Math.min(Dip400.stock(me, k), DipData400.gap(def, k));
                    }
                    changed = false;
                    break;
                }
                int stock = Dip400.stock(me, b.param);
                qty[b.param] = Math.min(stock, DipData400.gap(DipData400.deficit(target), b.param));
                changed = false;
                break;
            }
            case DipData400.ACT_EQ_ALL:
                qty[b.param] = Dip400.stock(me, b.param);
                changed = false;
                break;
            case DipData400.ACT_LEND_CLEAR:
                java.util.Arrays.fill(qty, 0);
                changed = false;
                break;
            case DipData400.ACT_LEND_SEND: {
                String r = Dip400.doLend(me, target, qty.clone());
                if (r == null) {
                    java.util.Arrays.fill(qty, 0);
                    text = "已向 " + name() + " 赠送 " + Dip400.lent + " 件装备";
                } else {
                    text = r;
                }
                break;
            }
            default:
                changed = false;
                break;
        }
        if (changed) {
            try {
                Dip345.refresh();
            } catch (RuntimeException ex) {
                // 左栏下次打开时刷新
            }
        }
        refreshAll();
        if (b.code == DipData400.ACT_PARTY_TOGGLE && partyOpen) revealParty();
        if (changed && active != null) {
            slotLocked = true;
            slotX = active.x;
            slotY = active.y;
            slotAt = now();
        }
        if (text != null) notice(text);
        else redraw();
    }

    /** 展开政党后把政党子行滚进视野：尽量让子行全部可见，同时保留“支持政党”这一行。 */
    private static void revealParty() {
        int head = -1;
        int subs = 0;
        for (int i = 0; i < rows.size(); i++) {
            String k = rows.get(i).key;
            if (k.equals("party")) head = i;
            else if (k.startsWith("party")) subs++;
        }
        if (head < 0 || subs == 0) return;
        int visible = Math.max(1, layout().visibleRows);
        int want = Math.max(rowScroll, head + subs - visible + 1);
        rowScroll = Math.min(want, head);
        clampScroll();
    }

    /** 原材料贸易：关闭外交面板，直接打开贸易整屏面板；从贸易返回时回到这个国家的外交面板。 */
    static void openTrade() {
        if (CFG.SPECTATOR_MODE || !DivisionTouch.inputReady()) {
            notice("现在不能进行贸易");
            return;
        }
        final int self = me;
        final int t = target;
        final int saved = turn;
        final Object game = gameRef;
        CampaignTrade$Desk d = new CampaignTrade$Desk((IndustryUi$Panel) null);
        if (!d.valid()) {
            notice("当前无法打开贸易");
            return;
        }
        Top397w.origins.put(d, new Runnable() {
            public void run() {
                reopen(t, game, saved, self);
            }
        });
        close();
        TradeDesk400.enter(d);
        // 贸易面板没能打开、也没有经返回入口回来：回到这个国家的外交面板，不把玩家丢在地图上。
        if (!TradeDesk400.open && !open) reopen(t, game, saved, self);
    }

    private static void reopen(int t, Object game, int saved, int self) {
        if (game == CFG.game && saved == Game_Calendar.TURN_ID && self == Dip400.me()) open(t);
    }

    /** 测试和排版用：当前行动表的副本。 */
    static List<DipData400.Item> items() {
        return java.util.Collections.unmodifiableList(rows);
    }
}
