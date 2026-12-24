package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.BitSet;
import java.util.List;

/**
 * v400：政治、建设、海军三页的钢4式“看板”左侧抽屉（状态、触控、绘制）。
 *
 * 部门菜单的“政治”“建设”“海军”页签原来是一列按钮或几行文字，现在打开左侧看板：顶栏三页页签互相切换，
 * 正文是卡片（数据、进度条、分段条），卡片标题右侧和可点的行打开原有的详细窗口，复杂操作仍由原窗口按原规则执行。
 * 状态全部是静态变量，换局、换回合、换国或关闭时清空，不新增存档字段，类不可序列化。
 * 与贸易、外交、法律、军队调拨面板互斥：打开一个先关另一个；仅捕获抽屉内开始的触控。
 * 屏幕放不下或取数失败时入口回落到旧菜单。
 */
final class Board400 {
    static final int KEY_BACK = 4;
    static final int KEY_ESCAPE = 111;
    private static final long NOTICE_MS = 3500L;
    // v399s6j：重取数据的最小间隔 1000→3000ms，实际取 Perf400s6j.BOARD_REFRESH_MS；这个旧常量声明原样保留（不改已有字段），不再被使用。
    private static final long REFRESH_MS = 1000L;
    /** 移动超过这个距离（dp）算拖动滚动，不再算点按。 */

    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.24f);
    private static final BoardLayout400.Params screen = new BoardLayout400.Params();
    private static final int[] bounds = new int[4];
    private static String statsSource, statsLabel;
    private static int statsWidth;
    private static Object statsFont;
    private static final Color EDGE = new Color(0.337f, 0.396f, 0.455f, 1.0f);

    private static final Color CARD = new Color(0.106f, 0.141f, 0.180f, 0.98f);
    private static final Color LINE = new Color(0.137f, 0.180f, 0.224f, 0.98f);
    private static final Color BTN = new Color(0.204f, 0.255f, 0.306f, 1.0f);
    private static final Color BTN_DOWN = new Color(0.275f, 0.337f, 0.396f, 1.0f);
    private static final Color TAB_ON = new Color(0.208f, 0.263f, 0.322f, 1.0f);
    private static final Color TEXT = new Color(0.945f, 0.933f, 0.902f, 1.0f);
    private static final Color DIM = new Color(0.737f, 0.776f, 0.816f, 1.0f);
    private static final Color GOLD = new Color(0.902f, 0.773f, 0.471f, 1.0f);
    private static final Color GOOD = new Color(0.639f, 0.812f, 0.533f, 1.0f);
    private static final Color BAD = new Color(0.961f, 0.541f, 0.506f, 1.0f);
    private static final Color RECESS = new Color(14f / 255f, 20f / 255f, 28f / 255f, 1f);
    private static final Color RIM = new Color(52f / 255f, 67f / 255f, 84f / 255f, 1f);
    private static final Color BRASS = new Color(184f / 255f, 154f / 255f, 98f / 255f, 1f);


    static boolean open;
    static int page;
    static int me;
    static int turn;
    private static Object gameRef;
    static int scroll;
    private static final int[] TAB_SCROLL = new int[4];
    private static int LAST_TAB = -1;
    static BoardData400.Page data;
    static String notice;
    static long noticeAt;
    private static String footerText;
    private static int footerWidth;
    private static int footerMaxLines;
    private static int footerTextHeight;
    private static float footerDensity;
    private static Object footerFont;
    private static List<String> footerLines;
    static BoardLayout400.Hot pressed;
    static int builds;
    private static long builtAt;
    private static BoardLayout400.Layout cached;
    private static BoardLayout400.Params key;
    private static boolean bodyStale;
    private static long retryAt;
    private static BoardData400.Page pressData;
    private static int pressPage;
    private static int pressTurn;
    private static int pressCalendarTurn;
    private static int pressAction;
    private static BoardLayout400.Params pressScreenKey;
    private static boolean owned;
    private static boolean dragged;
    private static boolean bodyGesture;
    private static int downX;
    private static int downY;
    private static int baseScroll;
    private static final BitSet capturedPointers = new BitSet();
    private static final BitSet capturedKeys = new BitSet();
    private static final BoardLayout400.Measure MEASURE = new BoardLayout400.Measure() {
        public int width(String s) {
            return s == null || s.isEmpty() ? 0 : CFG.frontTextWidth(s);
        }
    };

    private Board400() {}

    // ------------------------------------------------------------------ 入口

    /** 部门菜单“政治”页签（DomesticDesk.open 方法头）。 */
    static boolean openPolitics() {
        return enter(BoardData400.POLITICS);
    }

    /** 部门菜单“建设”页签（Top397w.buildTab 方法头）。 */
    static boolean openIndustry() {
        return enter(BoardData400.INDUSTRY);
    }

    /** 部门菜单“海军”页签（Naval338.open 方法头）。 */
    static boolean openNavy() {
        if (!FleetDesk.ready()) return false;
        return enter(BoardData400.NAVY);
    }

    private static boolean enter(int which) {
        try {
            return show(which);
        } catch (RuntimeException | LinkageError | StackOverflowError ex) {
            log(ex);
            clearView();
            return false;
        }
    }

    private static int self() {
        try {
            return FrontRoster.country();
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    static BoardLayout400.Params params() {
        return readParams(new BoardLayout400.Params());
    }

    private static BoardLayout400.Params readParams(BoardLayout400.Params p) {
        p.width = CFG.GAME_WIDTH;
        p.height = CFG.GAME_HEIGHT;
        p.left = Math.max(0, AoCGame.LEFT);
        p.right = Math.max(0, AoCGame.RIGHT);
        p.top = Math.max(0, AoCGame.TOP);
        p.bottom = Math.max(0, AoCGame.BOTTOM);
        p.density = CFG.DENSITY * MenuSurface.tradeScale400();
        p.textHeight = CFG.TEXT_HEIGHT;
        p.padding = CFG.PADDING;
        p.page = page;
        p.scroll = scroll;
        return p;
    }

    /**
     * 打开某一页：先判断放不放得下、取不取得到数，都不行就什么都不动（不关别的面板），由入口回落旧菜单；
     * 能打开再关其他四个整屏面板，关完重读一遍本国防重入。
     */
    static boolean show(int which) {
        if (CFG.game == null || ArmyDesk.panel != null) return false;
        Game game = CFG.game;
        int early = self();
        if (early <= 0) return false;
        BoardData400.Page first;
        BoardLayout400.Params nextKey = params();
        nextKey.page = which;
        nextKey.scroll = 0;
        BoardLayout400.Layout nextLayout;
        try {
            if (!BoardLayout400.usable(nextKey, MEASURE)) return false;
            first = BoardData400.build(which, early);
            nextLayout = BoardLayout400.compute(nextKey, first.cards, MEASURE);
        } catch (RuntimeException | LinkageError ex) {
            log(ex);
            return false;
        }
        TradeDesk400.close();
        DipDesk400.close();
        LawDesk400.exclusive();
        ArmyDesk400.close();
        ModalGuard399s9.closeAll();
        int now = self();
        if (now <= 0 || CFG.game == null) return false;
        if (CFG.game != game || now != early || first.turn != Game_Calendar.TURN_ID) {
            try {
                first = BoardData400.build(which, now);
                nextLayout = BoardLayout400.compute(nextKey, first.cards, MEASURE);
            } catch (RuntimeException | LinkageError ex) {
                log(ex);
                return false;
            }
        }
        open = true;
        me = now;
        gameRef = CFG.game;
        notice = null;
        resetTouch();
        commit(first, nextLayout, nextKey);
        cancelMapGestures();
        redraw();
        return true;
    }

    private static void cancelMapGestures() {
        try {
            HudInput399s.cancel();
        } catch (RuntimeException | LinkageError ex) {
            log(ex);
        }
    }

    /** 用户关闭（关闭键、返回键）。 */
    static void close() {
        if (clearView()) redraw();
    }

    /** 其他整屏面板打开前调用：互斥，无输出。 */
    static void exclusive() {
        if (open) clearView();
    }

    static boolean modal() {
        return false;
    }

    private static boolean clearView() {
        boolean was = open;
        open = false;
        LAST_TAB = -1;
        java.util.Arrays.fill(TAB_SCROLL, 0);
        data = null;
        cached = null;
        key = null;
        gameRef = null;
        bodyStale = false;
        retryAt = 0L;
        notice = null;
        scroll = 0;
        resetTouch();
        return was;
    }

    static void dispose() {
        clearView();
        capturedPointers.clear();
        capturedKeys.clear();
    }

    static void cancelInteraction() {
        if (!open) return;
        resetTouch();
        redraw();
    }

    private static void resetTouch() {
        pressed = null;
        pressData = null;
        pressScreenKey = null;
        owned = false;
        dragged = false;
        bodyGesture = false;
    }

    private static void log(Throwable ex) {
        System.err.println("Board400：" + ex);
    }

    private static void redraw() {
        try {
            CFG.setRender_3(true);
        } catch (RuntimeException ex) {
            // 只是请求重画
        }
    }

    static void notice(String s) {
        notice = s;
        noticeAt = System.currentTimeMillis();
        redraw();
    }

    // ------------------------------------------------------------------ 数据

    private static void commit(BoardData400.Page nextData, BoardLayout400.Layout nextLayout,
                               BoardLayout400.Params nextKey) {
        nextKey.scroll = nextLayout.scroll;
        data = nextData;
        page = nextData.page;
        turn = nextData.turn;
        builtAt = System.currentTimeMillis();
        builds++;
        scroll = nextKey.scroll;
        cached = nextLayout;
        key = nextKey;
        bodyStale = false;
        retryAt = 0L;
    }

    private static void rebuild(int which, int civ, int oldScroll) {
        BoardData400.Page nextData = BoardData400.build(which, civ);
        BoardLayout400.Params nextKey = params();
        nextKey.page = which;
        nextKey.scroll = oldScroll;
        // compute clamps scroll before registering body hits.
        BoardLayout400.Layout nextLayout = BoardLayout400.compute(nextKey, nextData.cards, MEASURE);
        commit(nextData, nextLayout, nextKey);
    }

    private static void refreshFailed(Throwable ex) {
        bodyStale = true;
        retryAt = System.currentTimeMillis() + Perf400s6j.BOARD_REFRESH_MS;
        log(ex);
    }

    /** 面板还对应当前这局、这个国家；换局、换国直接关，换回合重取一次数。 */
    private static boolean stillValid() {
        if (!open) return false;
        if (CFG.game == null || CFG.game != gameRef || self() != me || ArmyDesk.panel != null) {
            clearView();
            return false;
        }
        return true;
    }

    private static void ensureFresh() {
        if (owned) return;
        long now = System.currentTimeMillis();
        if (now < retryAt) return;
        if (!bodyStale && data != null && turn == Game_Calendar.TURN_ID
                && now - builtAt < Perf400s6j.BOARD_REFRESH_MS) return;
        try {
            rebuild(page, me, scroll);
        } catch (RuntimeException | LinkageError ex) {
            refreshFailed(ex);
        }
    }

    static BoardLayout400.Layout layout() {
        BoardLayout400.Params p = readParams(screen);
        if (sameDrawer(p) && key.page == p.page && key.scroll == p.scroll) {
            return cached;
        }
        List<BoardLayout400.Card> cards = data == null ? new java.util.ArrayList<BoardLayout400.Card>() : data.cards;
        cached = BoardLayout400.compute(p, cards, MEASURE);
        scroll = cached.scroll;
        p.scroll = scroll;
        key = p.copy();
        return cached;
    }

    private static boolean sameDrawer(BoardLayout400.Params p) {
        if (cached == null || key == null || !key.sameScreen(p)) return false;
        Hoi4Drawer500.computeFromHud(p.width, p.height, p.left, p.top, p.right, p.bottom, p.density, bounds);
        return cached.x0 == bounds[0] && cached.y0 == bounds[1]
                && cached.x1 == bounds[0] + bounds[2] && cached.y1 == bounds[1] + bounds[3];
    }

    // ------------------------------------------------------------------ 触控

    static boolean down(int x, int y, int pointer, int button) {
        if (open && (cached == null || x < cached.x0 || x >= cached.x1
                || y < cached.y0 || y >= cached.y1 || pointer < 0)) return false;
        AssignTools400.touchDown();
        if (!open) return AssignBar400.down(x, y, pointer, button);
        capturedPointers.set(pointer);
        if (!stillValid()) return true;
        if (pointer > 0 || button != 0) return true;
        BoardLayout400.Layout l = layout();
        pressed = l.hit(x, y);
        pressData = data;
        pressPage = page;
        pressTurn = turn;
        pressCalendarTurn = Game_Calendar.TURN_ID;
        pressAction = resolvedAction(pressed);
        pressScreenKey = key;
        owned = true;
        dragged = false;
        bodyGesture = l.inBody(x, y);
        downX = x;
        downY = y;
        baseScroll = scroll;
        redraw();
        return true;
    }

    static boolean move(int x, int y, int pointer) {
        if (!open && AssignBar400.move(x, y, pointer)) return true;
        if (pointer < 0 || !capturedPointers.get(pointer)) return false;
        if (!open) return true;
        if (!stillValid() || pointer > 0 || !owned) return true;
        BoardLayout400.Layout l = layout();
        boolean moved = !dragged && beyondSlop(x, y);
        if (moved && bodyGesture) {
            dragged = true;
            int slop = Touch399s6b.slop(FieldTouch.slop());
            int dy = y - downY;
            downY += Math.max(-slop, Math.min(slop, dy));
            baseScroll = scroll;
        }
        if (pressed != null && (moved || !pressed.contains(x, y))) {
            pressed = null;
            redraw();
        }
        if (dragged) {
            scroll = Math.max(0, Math.min(l.maxScroll, baseScroll + (downY - y)));
            redraw();
        }
        return true;
    }

    private static boolean beyondSlop(int x, int y) {
        long dx = (long) x - downX;
        long dy = (long) y - downY;
        long slop = Touch399s6b.slop(FieldTouch.slop());
        return dx * dx + dy * dy > slop * slop;
    }

    static boolean up(int x, int y, int pointer, int button) {
        if (!open && AssignBar400.up(x, y, pointer, button)) return true;
        if (pointer < 0 || !capturedPointers.get(pointer)) return false;
        capturedPointers.clear(pointer);
        if (!open) return true;
        if (!stillValid() || pointer > 0 || button != 0) return true;
        if (!owned) return true;
        BoardLayout400.Hot was = pressed;
        boolean drag = dragged || beyondSlop(x, y);
        boolean staleChrome = bodyStale && was != null && (was.id == BoardLayout400.HOT_CLOSE
                || was.id == BoardLayout400.HOT_TAB);
        int currentTurn = Game_Calendar.TURN_ID;
        boolean changedTurn = currentTurn != pressCalendarTurn || (!staleChrome && currentTurn != pressTurn);
        boolean stale = pressData != data || pressPage != page;
        BoardLayout400.Params wasKey = pressScreenKey;
        int action = pressAction;
        resetTouch();
        redraw();
        if (changedTurn) {
            ensureFresh();
            notice("日期已更新，请重新点击");
            return true;
        }
        if (stale || drag || was == null) return true;
        BoardLayout400.Hot now = layout().hit(x, y);
        if (wasKey == null || !wasKey.sameScreen(key) || wasKey.scroll != key.scroll
                || now == null || now.id != was.id || now.arg != was.arg || now.arg2 != was.arg2
                || action != resolvedAction(now)) return true;
        press(now, action);
        return true;
    }

    static boolean cancel(int pointer) {
        if (!open && AssignBar400.cancel(pointer)) return true;
        if (pointer < 0 || !capturedPointers.get(pointer)) return false;
        capturedPointers.clear(pointer);
        if (open && owned && pointer == 0) resetTouch();
        return true;
    }

    static boolean scrolled(float amount) {
        if (!open) return false;
        if (!stillValid()) return true;
        BoardLayout400.Layout l = layout();
        int step = Math.max(1, l.touch);
        scroll = (int) Math.max(0L, Math.min(l.maxScroll, (long) scroll + Math.round(amount * step)));
        redraw();
        return true;
    }

    private static void switchTab(int target, boolean back) {
        int outgoing = page;
        int offset = scroll;
        if (target == outgoing) {
            scroll = 0;
            TAB_SCROLL[target] = 0;
        } else {
            try {
                // Layout clamps the restored offset before registering hits.
                rebuild(target, me, TAB_SCROLL[target]);
                TAB_SCROLL[outgoing] = offset;
                LAST_TAB = back ? -1 : outgoing;
            } catch (RuntimeException | LinkageError ex) {
                log(ex);
                notice("这一页暂时无法读取");
                return;
            }
        }
        resetTouch();
        redraw();
    }

    static boolean keyDown(int keycode) {
        if (!open) return false;
        capturedKeys.set(Math.max(0, keycode));
        if (keycode == KEY_BACK || keycode == KEY_ESCAPE) {
            if (LAST_TAB < 0) close();
            else if (stillValid()) switchTab(LAST_TAB, true);
        }
        return true;
    }

    static boolean keyUp(int keycode) {
        boolean mine = capturedKeys.get(Math.max(0, keycode));
        capturedKeys.clear(Math.max(0, keycode));
        return open || mine;
    }

    private static int resolvedAction(BoardLayout400.Hot h) {
        if (h == null) return -1;

        if (bodyStale || (h.id != BoardLayout400.HOT_CARD && h.id != BoardLayout400.HOT_LINE)) return -1;
        BoardData400.Page p = data;
        if (p == null || h.arg < 0 || h.arg >= p.cards.size()) return -1;
        BoardLayout400.Card card = p.cards.get(h.arg);
        if (h.id == BoardLayout400.HOT_CARD) return card.action;
        return h.arg2 >= 0 && h.arg2 < card.lines.size() ? card.lines.get(h.arg2).action : -1;
    }

    private static void runInPlace(int action) {
        int oldScroll = scroll;
        int sessionTurn = turn;
        int sessionPage = page;
        int sessionMe = me;
        Game sessionGame = (Game) gameRef;
        String ruleMsg;
        try {
            ruleMsg = BoardData400.runInPlace(sessionMe, action);
        } catch (RuntimeException | LinkageError ex) {
            log(ex);
            ruleMsg = "操作结果未确认";
        }
        if (!open || gameRef != sessionGame || CFG.game != sessionGame || me != sessionMe
                || self() != sessionMe || ArmyDesk.panel != null || page != sessionPage || turn != sessionTurn) return;
        try {
            rebuild(sessionPage, sessionMe, oldScroll);
        } catch (RuntimeException | LinkageError ex) {
            refreshFailed(ex);
            notice(ruleMsg + " · 数据暂未刷新");
            return;
        }
        notice(ruleMsg);
    }

    private static void press(BoardLayout400.Hot h, int action) {
        if (h.id == BoardLayout400.HOT_CLOSE) {
            close();
            return;
        }
        if (h.id == BoardLayout400.HOT_TAB) {
            switchTab(h.arg, false);
            return;
        }
        BoardData400.Page p = data;
        if (p == null || action < 0) return;
        if (BoardData400.inPlace(action)) {
            runInPlace(action);
            return;
        }
        clearView();
        String why;
        try {
            why = BoardData400.run(p, action);
        } catch (RuntimeException | LinkageError ex) {
            log(ex);
            why = "暂时无法打开该页面";
        }
        if (why != null) {
            try {
                FieldTouch.note(why);
            } catch (RuntimeException ex) {
                log(ex);
            }
        }
        redraw();
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        float saved = b.getPackedColor();
        try {
            if (!open) {
                AssignBar400.draw(b);
                return;
            }
            if (!stillValid()) return;
            ensureFresh();
            readParams(screen);
            if (!sameDrawer(screen) && !BoardLayout400.usable(screen, MEASURE)) {
                clearView();
                try {
                    FieldTouch.note("屏幕空间不足，看板已关闭");
                } catch (RuntimeException ex) {
                    log(ex);
                }
                return;
            }
            BoardLayout400.Layout l = layout();
            int w = l.x1 - l.x0;
            int h = l.y1 - l.y0;
            rect(b, l.x1, l.y0, BoardLayout400.dp(CFG.DENSITY, 4), h, SHADOW);
            Hoi4Drawer500.drawDrawerShell(b, l.x0, l.y0, w, h);
            drawHeader(b, l);
            drawCards(b, l);
            drawFooter(b, l);
            rect(b, l.x0, l.y0, 1, h, Hoi4Theme500.BORDER_BRASS);
            rect(b, l.x1 - 1, l.y0, 1, h, Hoi4Theme500.BORDER_BRASS);
            rect(b, l.x0, l.y0, w, 1, Hoi4Theme500.BORDER_BRASS);
            rect(b, l.x0, l.y1 - 1, w, 1, Hoi4Theme500.BORDER_BRASS);
        } finally {
            b.setPackedColor(saved);
        }
    }

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color edge, Color fill) {
        rect(b, x, y, w, h, edge);
        rect(b, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void text(SpriteBatch b, String s, int x, int y, int w, Color c, boolean center) {
        if (w > 0 && s != null && s.length() > 0) UiLayout.text(b, s, x, y, w, CFG.TEXT_HEIGHT, c, center);
    }

    private static boolean isDown(BoardLayout400.Hot h) {
        BoardLayout400.Hot p = pressed;
        return p != null && h != null && p.id == h.id && p.arg == h.arg && p.arg2 == h.arg2;
    }

    private static Color tone(int t) {
        switch (t) {
            case BoardLayout400.TONE_DIM:
                return DIM;
            case BoardLayout400.TONE_GOOD:
                return GOOD;
            case BoardLayout400.TONE_BAD:
                return BAD;
            case BoardLayout400.TONE_GOLD:
                return GOLD;
            default:
                return TEXT;
        }
    }

    private static Color barTone(int t) {
        return t == BoardLayout400.TONE_DIM ? EDGE : tone(t);
    }

    private static void drawHeader(SpriteBatch b, BoardLayout400.Layout l) {
        Hoi4Drawer500.drawDrawerHeader(b, l.x0, l.y0, l.x1 - l.x0, l.headerH);
        for (int i = 0; i < l.hots.size(); i++) {
            BoardLayout400.Hot h = l.hots.get(i);
            if (h.id == BoardLayout400.HOT_TAB) {
                boolean on = h.arg == page;
                if (!GameUiPolish399s9.drawHoi4SteelButton(b, h.x, h.y, h.w, h.h, isDown(h), on, true)) {
                    frame(b, h.x, h.y, h.w, h.h, EDGE, on ? TAB_ON : isDown(h) ? BTN_DOWN : BTN);
                }
                if (on) rect(b, h.x + 1, h.y, h.w - 2, 2, BRASS);
                text(b, BoardLayout400.TABS[h.arg], h.x + 2, h.y + (h.h - CFG.TEXT_HEIGHT) / 2, h.w - 4,
                        on ? GOLD : TEXT, true);
            } else if (h.id == BoardLayout400.HOT_CLOSE) {
                Hoi4Drawer500.drawCloseButton(b, h.x, h.y, h.w, h.h);
                if (isDown(h)) {
                    Color prev = b.getColor();
                    float cr = prev.r, cg = prev.g, cb = prev.b, ca = prev.a;
                    try {
                        rect(b, h.x + 1, h.y + 1, h.w - 2, 2, GOLD);
                        rect(b, h.x + 1, h.y + h.h - 3, h.w - 2, 2, GOLD);
                        rect(b, h.x + 1, h.y + 3, 2, h.h - 6, GOLD);
                        rect(b, h.x + h.w - 3, h.y + 3, 2, h.h - 6, GOLD);
                    } finally {
                        b.setColor(cr, cg, cb, ca);
                    }
                }
            }
        }
        String stats = data == null ? "" : data.stats;
        rect(b, l.x0, l.y0 + l.headerH - 1, l.x1 - l.x0, 1, Hoi4Theme500.BORDER_BRASS_HI);
        int statsTextW = l.statsW - l.pad * 2;
        if (statsSource != stats || statsWidth != statsTextW || statsFont != CFG.fontMain) {
            statsLabel = BoardLayout400.fit(stats, statsTextW, MEASURE);
            statsSource = stats;
            statsWidth = statsTextW;
            statsFont = CFG.fontMain;
        }
        text(b, statsLabel, l.statsX + l.pad,
                l.y0 + (l.headerH - CFG.TEXT_HEIGHT) / 2, statsTextW, TEXT, false);
    }

    /** 卡片按正文可见范围裁切：框和底色按交集画，文字只画完整露出的行。 */
    private static void drawCards(SpriteBatch b, BoardLayout400.Layout l) {
        BoardData400.Page p = data;
        if (p == null) return;
        int top = l.bodyY;
        int bottom = l.bodyY + l.bodyH;
        for (int i = 0; i < l.cards.size() && i < p.cards.size(); i++) {
            BoardLayout400.PlacedCard pc = l.cards.get(i);
            BoardLayout400.Card card = p.cards.get(i);
            int cy = l.bodyY + pc.y - l.scroll;
            if (cy >= bottom || cy + pc.h <= top) continue;
            if (cy >= top && cy + pc.h <= bottom) {
                Hoi4Drawer500.drawDrawerCard(b, pc.x, cy, pc.w, pc.h);
            } else {
                clipFrame(b, pc.x, cy, pc.w, pc.h, top, bottom, EDGE, CARD);
                clipFrame(b, pc.x + 2, cy + pc.headH + 2, pc.w - 4, pc.h - pc.headH - 4,
                        top, bottom, RIM, RECESS);
                clipRect(b, pc.x + 1, cy + 1, pc.w - 2, pc.headH - 2, top, bottom, Hoi4Theme500.BG_CARD);
            }
            clipRect(b, pc.x + 1, cy + pc.headH - 1, pc.w - 2, 1, top, bottom, Hoi4Theme500.BORDER_BRASS);
            if (inside(cy, CFG.TEXT_HEIGHT, (pc.headH - CFG.TEXT_HEIGHT) / 2, top, bottom)) {
                int titleW = (pc.buttonW > 0 ? pc.buttonX - l.pad : pc.x + pc.w - l.pad * 2) - (pc.x + l.pad * 2);
                text(b, pc.title, pc.x + l.pad * 2, cy + (pc.headH - CFG.TEXT_HEIGHT) / 2, titleW, GOLD, false);
            }
            if (pc.buttonW > 0) {
                BoardLayout400.Hot h = find(l, BoardLayout400.HOT_CARD, i, -1);
                if (h != null) {
                    int bx = pc.buttonX + 1;
                    int by = cy + 1;
                    int bw = pc.buttonW - 2;
                    int bh = pc.headH - 2;
                    boolean down = isDown(h);
                    if (by < top || by + bh > bottom
                            || !GameUiPolish399s9.drawHoi4SteelButton(b, bx, by, bw, bh, down, false, true)) {
                        clipFrame(b, bx, by, bw, bh, top, bottom, BRASS, down ? BTN_DOWN : BTN);
                    }
                    int textY = (pc.headH - CFG.TEXT_HEIGHT) / 2;
                    if (inside(cy, CFG.TEXT_HEIGHT, textY, top, bottom)) {
                        text(b, pc.button, pc.buttonX + 2, cy + textY, pc.buttonW - 4, GOLD, true);
                    }
                }
            }
            for (int k = 0; k < pc.lines.size() && k < card.lines.size(); k++) {
                drawLine(b, l, i, k, pc, card.lines.get(k), pc.lines.get(k), cy, top, bottom);
            }
        }
        scrollMark(b, l);
    }

    private static void drawLine(SpriteBatch b, BoardLayout400.Layout l, int ci, int li, BoardLayout400.PlacedCard pc,
                                 BoardLayout400.Line line, BoardLayout400.PlacedLine pl, int cy, int top, int bottom) {
        int ly = cy + pl.y;
        if (ly >= bottom || ly + pl.h <= top) return;
        int x = pc.x + l.pad * 2;
        int inner = pc.w - l.pad * 4;
        if (line.action >= 0) {
            BoardLayout400.Hot h = find(l, BoardLayout400.HOT_LINE, ci, li);
            clipFrame(b, pc.x + l.pad, ly, pc.w - l.pad * 2, pl.h, top, bottom, EDGE, isDown(h) ? BTN_DOWN : LINE);
        }
        if (inside(ly, CFG.TEXT_HEIGHT, pl.textY, top, bottom)) {
            int arrow = line.action >= 0 ? CFG.frontTextWidth(" ›") : 0;
            text(b, pl.label, x, ly + pl.textY, inner - pl.valueW - arrow, line.action >= 0 ? TEXT : DIM, false);
            if (pl.valueW > 0) {
                int vx = x + inner - arrow - pl.valueW;
                text(b, pl.value, vx, ly + pl.textY, pl.valueW, tone(line.tone), false);
            }
            if (arrow > 0) text(b, " ›", x + inner - arrow, ly + pl.textY, arrow, GOLD, false);
        }
        if (pl.barH > 0 && ly + pl.barY >= top && ly + pl.barY + pl.barH <= bottom) {
            int by = ly + pl.barY;
            frame(b, x, by, inner, pl.barH, BRASS, RECESS);
            int fillW = Math.max(0, inner - 2);
            int fillH = pl.barH - 2;
            if (line.segs != null && line.segTones != null) {
                float total = 0f;
                int filled = 0;
                for (int s = 0; s < line.segs.length && s < line.segTones.length; s++) {
                    total = Math.min(1f, total + Math.max(0f, line.segs[s]));
                    int next = Math.max(filled, Math.round(total * fillW));
                    rect(b, x + 1 + filled, by + 1, next - filled, fillH, barTone(line.segTones[s]));
                    filled = next;
                }
            } else if (line.bar >= 0f) {
                int w = Math.round(Math.min(1f, line.bar) * fillW);
                rect(b, x + 1, by + 1, w, fillH, barTone(line.barTone));
            }
        }
        for (int d = 0; d < pl.detail.size(); d++) {
            int dy = ly + pl.detailY + d * (CFG.TEXT_HEIGHT + l.pad / 2);
            if (dy >= top && dy + CFG.TEXT_HEIGHT <= bottom) text(b, pl.detail.get(d), x, dy, inner, DIM, false);
        }
    }

    private static boolean inside(int y, int h, int off, int top, int bottom) {
        return y + off >= top && y + off + h <= bottom;
    }

    private static void clipRect(SpriteBatch b, int x, int y, int w, int h, int top, int bottom, Color c) {
        int y0 = Math.max(y, top);
        int y1 = Math.min(y + h, bottom);
        if (y1 > y0) rect(b, x, y0, w, y1 - y0, c);
    }

    private static void clipFrame(SpriteBatch b, int x, int y, int w, int h, int top, int bottom, Color edge, Color fill) {
        clipRect(b, x, y, w, h, top, bottom, edge);
        clipRect(b, x + 1, y + 1, w - 2, h - 2, top, bottom, fill);
    }

    private static BoardLayout400.Hot find(BoardLayout400.Layout l, int id, int arg, int arg2) {
        for (int i = 0; i < l.hots.size(); i++) {
            BoardLayout400.Hot h = l.hots.get(i);
            if (h.id == id && h.arg == arg && h.arg2 == arg2) return h;
        }
        return null;
    }

    private static void scrollMark(SpriteBatch b, BoardLayout400.Layout l) {
        if (l.maxScroll <= 0 || l.bodyH <= 0) return;
        int x = l.x1 - 4;
        rect(b, x, l.bodyY, 3, l.bodyH, RECESS);
        int th = (int) Math.max(6L, (long) l.bodyH * l.bodyH / Math.max(1, l.contentH));
        int ty = l.bodyY + (int) ((long) (l.bodyH - th) * l.scroll / Math.max(1, l.maxScroll));
        rect(b, x, ty, 3, th, GOLD);
    }

    private static void drawFooter(SpriteBatch b, BoardLayout400.Layout l) {
        frame(b, l.x0, l.footY, l.x1 - l.x0, l.footH, RIM, RECESS);
        rect(b, l.x0, l.footY, l.x1 - l.x0, 1, BRASS);

        String s = notice;
        if (s != null && System.currentTimeMillis() - noticeAt > NOTICE_MS) {
            notice = null;
            s = null;
        }
        if (s == null) s = "上下拖动查看全部卡片；点卡片右上角或带“›”的行打开详细界面。";
        int textW = l.noticeW - l.pad * 4;
        int gap = l.pad / 2;
        int step = l.th + gap;
        int maxLines = (l.footH - 1 + gap) / step;
        if (textW <= 0 || maxLines <= 0) return;
        // 折行结果只随文字和可用空间、字体变化，滚动卡片时复用。
        Object font = CFG.fontMain;
        if (footerFont != font || !s.equals(footerText) || textW != footerWidth || maxLines != footerMaxLines
                || l.th != footerTextHeight || CFG.DENSITY != footerDensity) {
            // 共享折行缓存的键不含字体引用。
            if (footerFont != font && footerText != null) DipView400.clearTextCache();
            footerLines = Perf400s6j.wrap(s, textW, maxLines);
            footerFont = font;
            footerText = s;
            footerWidth = textW;
            footerMaxLines = maxLines;
            footerTextHeight = l.th;
            footerDensity = CFG.DENSITY;
        }
        int textH = footerLines.size() * step - gap;
        int y = l.footY + 1 + (l.footH - 1 - textH) / 2;
        for (int i = 0; i < footerLines.size(); i++) {
            text(b, footerLines.get(i), l.noticeX + l.pad * 2, y, textW, notice != null ? GOLD : DIM, false);
            y += step;
        }
    }
}
