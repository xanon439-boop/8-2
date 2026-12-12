package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.Input$Keys;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ScreenUtils;

/**
 * v399s6b：全局触控与 HUD 小修。
 *  1. dp 换算与 48 dp 触控下限（沿用贸易面板的密度换算，保证各面板同一把尺子）；
 *  2. 地图模式条打开时，条外手势先记为待定：轻点才关条，拖动或第二指放行给地图；
 *  3. 点击容差不小于 8 dp；
 *  4. 集团军详情：面板外轻点先关详情、返回键先关详情、面板内触控不穿透；
 *  5. 非下令阶段的提醒块画成禁用态；
 *  6. 命令菜单（OrderMenu）打开时，弹窗标题栏的部门页签条照常接收触控；
 *  7. 左下小地图回读帧缓冲时按视口的屏幕偏移取点。
 * 只改交互，不读写任何存档字段。
 */
final class Touch399s6b {
    private Touch399s6b() {}

    /** 单元测试注入：大于 0 时直接作为密度，不读取 CFG 与 MenuSurface。 */
    static float densityOverride;

    private static final int KEY_BACK = Input$Keys.BACK;
    private static final int KEY_ESCAPE = Input$Keys.ESCAPE;
    private static final Color DISABLED = new Color(0f, 0f, 0f, 0.5f);

    // ------------------------------------------------------------------ dp 换算

    static float density() {
        if (densityOverride > 0f) return Math.max(1f, densityOverride);
        return Math.max(1f, CFG.DENSITY * MenuSurface.tradeScale400());
    }

    static int dp(int n) {
        return Math.round(n * density());
    }

    /** 最小触控边长 48 dp。 */
    static int touch() {
        return dp(48);
    }

    /** 高度或宽度不得小于 48 dp。 */
    static int atLeastTouch(int value) {
        return Math.max(value, touch());
    }

    /** 点击容差不得小于 8 dp。 */
    static int slop(int original) {
        return Math.max(original, dp(8));
    }

    /** 部门页签条的总宽：八个页签各不小于 48 dp，最宽留出十分之一给标题。 */
    static int strip(int total, int original, int pad) {
        if (total <= 0) return 0;
        int need = 10 * touch() + 9 * pad;
        int cap = (int) (total * 9L / 10L);
        return Math.min(cap, Math.max(original, need));
    }

    // ------------------------------------------------------------------ 地图模式条

    private static final int NONE = 0;
    private static final int PENDING = 1;
    private static final int PASS = 2;

    private static int mode = NONE;
    private static int downX, downY;
    private static boolean primaryDown, replayNeeded, replaying;

    /** 返回 0 交给原有逻辑，1 吞掉，2 放行给地图。 */
    static int gate(int action, int x, int y, int pointer) {
        if (replaying) return 2;
        int modalGate = ModalGuard399s9.routeTouch(action, x, y, pointer);
        if (modalGate != 0) return modalGate;
        if (ModalGuard399s9.dispatchMenuTouch(action, x, y)) return 1;
        MenuManager manager = CFG.menuManager;
        if (manager == null || pointer < 0 || pointer >= 32) return 0;
        boolean modes = manager == HudInput399s.modeOwner && HudInput399s.mapModes(manager);
        if (mode != NONE && !modes) mode = NONE;
        if (mode != NONE) {
            if (pointer != 0) {
                if (action != 0 && (HudInput399s.captured & (1 << pointer)) != 0) return 0;
                if (mode == PASS && !primaryDown && action == 0) {
                    mode = NONE;
                    return 0;
                }
                if (mode == PENDING && action == 0) release();
                return 2;
            }
            if (action != 0) {
                if (mode == PENDING) {
                    if (action == 1 && moved(x, y)) {
                        release();
                        return 2;
                    }
                    if (action == 2) mode = NONE;
                    return 0;
                }
                if (action == 2) primaryDown = false;
                return 2;
            }
            mode = NONE;
        }
        if (action == 0 && pointer == 0 && modes && !manager.getDialogMenu().getVisible()
                && !manager.getKeyboard().getVisible() && outside(manager, x, y)) {
            mode = PENDING;
            downX = x;
            downY = y;
            replayNeeded = false;
        }
        return 0;
    }

    private static boolean outside(MenuManager manager, int x, int y) {
        SliderMenu menu = manager.getInGame_MapModes();
        return x < menu.getPosX() || x >= menu.getPosX() + menu.getWidth()
                || y < menu.getPosY() || y >= menu.getPosY() + menu.getHeight();
    }

    private static boolean moved(int x, int y) {
        int slop = slop(FieldTouch.slop());
        return Math.abs(x - downX) > slop || Math.abs(y - downY) > slop;
    }

    /** 待定手势转为地图手势：撤掉 HUD 的捕获位，并让 AoCGame 补发一次按下。 */
    private static void release() {
        mode = PASS;
        primaryDown = true;
        replayNeeded = true;
        HudInput399s.captured &= ~1;
        HudInput399s.outside &= ~1;
    }

    /** 手势已转给地图时，菜单管理器不再替模式条吞掉后续事件。 */
    static boolean passing() {
        return mode == PASS;
    }

    /** AoCGame.touchDown / touchDragged 在 HUD 放行后调用：补发被推迟的主指按下。 */
    static void replay(AoCGame game) {
        if (!replayNeeded) return;
        replayNeeded = false;
        replaying = true;
        try {
            game.touchDown(downX, downY, 0, 0);
        } finally {
            replaying = false;
        }
    }

    static boolean replayPending() {
        return replayNeeded;
    }

    // ------------------------------------------------------------------ 集团军详情

    /** 与集团军详情和命令栏交互的全部入口；离线测试替换为桩。 */
    static class Army {
        boolean visible() { return Army378.detailVisible(); }
        boolean open() { return Army378.detail != 0; }
        boolean inside(int x, int y) {
            return x >= Army378Detail.px && x < Army378Detail.px + Army378Detail.pw
                    && y >= Army378Detail.py && y < Army378Detail.py + Army378Detail.ph;
        }
        boolean down(int x, int y, int pointer) { return Army379.down(x, y, pointer) || Army378Input.down(x, y, pointer); }
        boolean move(int x, int y, int pointer) { return Army379.move(x, y, pointer) || Army378Input.move(x, y, pointer); }
        boolean up(int x, int y, int pointer) { return Army379.up(x, y, pointer) || Army378Input.up(x, y, pointer); }
        void close() { Army378.detail = 0; }
        void dropPress() {
            PartyHold.cancel();
            FieldTouch.cancel();
        }
    }

    static Army army = new Army();
    private static boolean armyOutside, armySwallow, armyClose, backCaptured;
    private static boolean escCaptured, backDown, escDown;
    private static SliderMenu backPanel, escPanel;
    private static int armyX, armyY;

    static boolean armyDown(int x, int y, int pointer) {
        if (pointer == 0) armyOutside = armySwallow = armyClose = false;
        boolean live = pointer == 0 && army.visible();
        if (army.down(x, y, pointer)) return true;
        if (!live) return false;
        if (army.inside(x, y)) {
            armySwallow = true;
            return true;
        }
        armyOutside = true;
        armyX = x;
        armyY = y;
        return false;
    }

    static boolean armyMove(int x, int y, int pointer) {
        if (pointer != 0) armyOutside = false;
        else if (armySwallow) return true;
        else if (armyOutside && !within(x, y)) armyOutside = false;
        return army.move(x, y, pointer);
    }

    static boolean armyUp(int x, int y, int pointer) {
        if (pointer == 0 && armySwallow) {
            armySwallow = false;
            return true;
        }
        if (pointer == 0 && armyOutside) {
            armyOutside = false;
            armyClose = army.visible() && within(x, y);
        }
        return army.up(x, y, pointer);
    }

    private static boolean within(int x, int y) {
        int slop = slop(FieldTouch.slop());
        return Math.abs(x - armyX) <= slop && Math.abs(y - armyY) <= slop;
    }

    /** Touch.actionUp 在菜单没有接手之后、地图抬起之前调用：轻点面板外只关详情，不再传给地图。 */
    static boolean closeDetailOnTap() {
        if (!armyClose) return false;
        armyClose = false;
        if (!army.open()) return false;
        army.close();
        army.dropPress();
        return true;
    }

    /** 上层有弹出物时返回键归原逻辑：命令菜单、对话框、软键盘、地图模式条任一打开。 */
    static boolean overlay() {
        MenuManager manager = CFG.menuManager;
        if (manager == null) return false;
        return HudInput399s.order(manager) || manager.getDialogMenu().getVisible()
                || manager.getKeyboard().getVisible() || HudInput399s.mapModes(manager);
    }

    static boolean keyDown(int keycode) {
        if (keycode != KEY_BACK && keycode != KEY_ESCAPE) return false;
        boolean back = keycode == KEY_BACK;
        if (back ? backDown : escDown) return back ? backCaptured : escCaptured;
        SliderMenu panel = ModalGuard399s9.backTarget(CFG.menuManager);
        boolean captured = panel != null || (!overlay() && army.open() && army.visible());
        if (back) {
            backDown = true;
            backCaptured = captured;
            backPanel = panel;
        } else {
            escDown = true;
            escCaptured = captured;
            escPanel = panel;
        }
        return captured;
    }

    static boolean keyUp(int keycode) {
        if (keycode != KEY_BACK && keycode != KEY_ESCAPE) return false;
        boolean captured;
        SliderMenu panel;
        if (keycode == KEY_BACK) {
            captured = backCaptured;
            panel = backPanel;
            backPanel = null;
            backDown = backCaptured = false;
        } else {
            captured = escCaptured;
            panel = escPanel;
            escPanel = null;
            escDown = escCaptured = false;
        }
        if (!captured) return false;
        // 返回键只操作按下时的顶层，期间弹窗变化不能连带关闭下一层。
        if (panel != ModalGuard399s9.backTarget(CFG.menuManager)) return true;
        if (panel != null) CFG.menuManager.onBackPressed();
        else if (!overlay() && army.open()) army.close();
        return true;
    }

    /** Touch.actionUp 收尾与 resetAllModes：未被消费的“面板外轻点”标记作废，不留到下一次抬起。 */
    static void clearClose() {
        armyClose = false;
    }

    /**
     * Army378.placeBar 里集团军台的预留高度仍按放大前的行高：命令条自己的行高才随 48 dp 放大，
     * 台下两行预留若同步放大，小横屏上框选条会被挤出屏幕。
     */
    static int deskRow() {
        int pad = Math.max(3, CFG.PADDING);
        return Math.max(CFG.TEXT_HEIGHT + pad * 2, CFG.BUTTON_HEIGHT * 3 / 5);
    }

    // ------------------------------------------------------------------ 命令菜单标题栏的页签条

    /**
     * HudInput399s.route 在命令菜单打开时把触控全交给菜单管理器，Dept397y 的页签条收不到事件。
     * 命令菜单打开时先让页签条看一眼：按下落在页签上、或页签条正按住时的移动与抬起，返回 true 表示已被页签条吞掉。
     * 没按住时 Dept397y.move / up 自己返回 false，事件照旧交给菜单管理器。
     */
    static boolean tabs(int action, int x, int y, int pointer) {
        if (action == 0) return tabBar.down(x, y, pointer);
        if (action == 1) return tabBar.move(x, y, pointer);
        return tabBar.up(x, y, pointer);
    }

    /** 与 Dept397y 页签条交互的全部入口；离线测试替换为桩（真实 Dept397y 需要完整的菜单管理器）。 */
    static class TabBar {
        boolean down(int x, int y, int pointer) { return Dept397y.down(x, y, pointer, 0); }
        boolean move(int x, int y, int pointer) { return Dept397y.move(x, y, pointer); }
        boolean up(int x, int y, int pointer) { return Dept397y.up(x, y, pointer); }
    }

    static TabBar tabBar = new TabBar();

    // ------------------------------------------------------------------ 小地图回读

    /** 帧缓冲回读入口；离线测试替换为桩。 */
    static class FrameReader {
        Pixmap read(int x, int y, int w, int h) {
            return ScreenUtils.getFrameBufferPixmap(x, y, w, h);
        }
    }

    static FrameReader frame = new FrameReader();

    /**
     * Map_BG.drawMinimapTexture_Generate 的两处回读：视口被 Margin358 右移了 clipLeft（并可能有 screenY），
     * 回读起点必须是视口的屏幕原点；y 是游戏坐标里自下数的起点（GAME_HEIGHT - 小地图高）。
     * 视口缩放比不为 1 时按比例读一块再缩回 w x h。
     */
    static Pixmap minimap(int y, int w, int h) {
        return minimap(AoCGame.viewport.getScreenX(), AoCGame.viewport.getScreenY(),
                AoCGame.viewport.getScreenWidth(), CFG.GAME_WIDTH, y, w, h);
    }

    static Pixmap minimap(int screenX, int screenY, int screenWidth, int gameWidth, int y, int w, int h) {
        if (screenWidth <= 0 || gameWidth <= 0 || screenWidth == gameWidth) {
            return frame.read(screenX, screenY + y, w, h);
        }
        float ratio = screenWidth / (float) gameWidth;
        int rw = Math.max(1, Math.round(w * ratio));
        int rh = Math.max(1, Math.round(h * ratio));
        Pixmap source = frame.read(screenX, screenY + Math.round(y * ratio), rw, rh);
        if (source == null) return null;
        Pixmap scaled = null;
        try {
            try {
                scaled = new Pixmap(w, h, source.getFormat());
                scaled.drawPixmap(source, 0, 0, source.getWidth(), source.getHeight(), 0, 0, w, h);
            } finally {
                source.dispose();
            }
            return scaled;
        } catch (RuntimeException | Error ex) {
            if (scaled != null) scaled.dispose();
            throw ex;
        }
    }

    // ------------------------------------------------------------------ 取消与复位

    /** 系统取消某个指针：主指的待定与关闭状态一并作废。 */
    static void cancelPointer(int pointer) {
        if (pointer != 0) return;
        reset();
    }

    static void reset() {
        ModalGuard399s9.interruptGestures();
        mode = NONE;
        primaryDown = replayNeeded = false;
        armyOutside = armySwallow = armyClose = false;
        backPanel = escPanel = null;
        backDown = escDown = backCaptured = escCaptured = false;
    }

    // ------------------------------------------------------------------ 贸易面板

    /**
     * 卖家行第二行压缩后若丢掉了瓶颈原因或直属附庸的“1民工=40”，按原有优先级补回：
     * 附庸行允许压到 0.4 保留 1民工=N，其余先“实到 · 瓶颈”，再窄只留瓶颈。
     */
    static String fitLimit(TradeDeskData400$Seller seller, int width, String fitted) {
        String limit = seller.limit;
        boolean units = seller.unitsPerFactory != TradeDeskData400.LOT_UNITS;
        boolean lacksLimit = limit != null && !fitted.contains(limit);
        boolean lacksUnits = units && !fitted.contains("1民工=");
        if (!lacksLimit && !lacksUnits) return fitted;
        String arrival = TradeDeskView400.arrivalText(seller);
        String full = arrival + (units ? " · 1民工=" + seller.unitsPerFactory : "") + (limit == null ? "" : " · " + limit);
        if (units && CFG.frontTextWidth(full) * 0.4 <= width) return full;
        if (limit == null) return fitted;
        String shortLine = arrival + " · " + limit;
        return CFG.frontTextWidth(shortLine) * 0.6 <= width ? shortLine : limit;
    }

    // 紧凑卖家行：压缩比低于 0.6 时去掉次要项，不再把四项硬压进一行。
    private static final double COMPACT_RATIO = 0.6;

    private static boolean fits(String text, int width) {
        return CFG.frontTextWidth(text) * COMPACT_RATIO <= width;
    }

    private static String join(String... parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (part == null) continue;
            if (text.length() > 0) text.append(" · ");
            text.append(part);
        }
        return text.toString();
    }

    /**
     * drawCompactSellers 的第二行。下单页按优先级逐级去掉次要项，直到压缩比不低于 0.6：
     * 全部（实到 · 现订 · 可出口 · 瓶颈） -> 实到 · 可出口 · 瓶颈 -> 实到 · 瓶颈 -> 只留瓶颈（无瓶颈则留实到）。
     */
    static String compactLine(TradeDeskData400$Seller s, boolean orders, TradeDeskLayout400.Layout l) {
        String full = TradeDeskView400.compactSellerLine(s, orders);
        if (!orders || fits(full, l.nameW)) return full;
        String arrival = TradeDeskView400.showArrival(s) ? TradeDeskView400.arrivalText(s) : null;
        String tail = s.limit != null ? s.limit : arrival == null ? s.reason : null;
        String offered = "可出口 " + s.offered;
        String second = join(arrival, offered, tail);
        if (fits(second, l.nameW)) return second;
        String third = arrival == null && tail == null ? offered : join(arrival, tail);
        if (fits(third, l.nameW)) return third;
        return tail != null ? tail : third;
    }

    // ------------------------------------------------------------------ 提醒块

    /** 非下令阶段提醒块只供查看：整块压暗。 */
    static void dimAlert(Alert352 alert, SpriteBatch batch, int translateX, int translateY) {
        if (alert == null || !alert.getVisible() || Alert352.orders()) return;
        float saved = batch.getPackedColor();
        try {
            IndustryUi$StockCard.rect(batch, alert.getPosX() + translateX, alert.getPosY() + translateY,
                    alert.getWidth(), alert.getHeight(), DISABLED);
        } finally {
            batch.setPackedColor(saved);
        }
    }
}
