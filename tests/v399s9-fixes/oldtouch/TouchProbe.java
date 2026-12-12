package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import sun.misc.Unsafe;

/**
 * v399s6b 离线回归（JVM，真实游戏类 + 同名宿主替身）：
 *  1. dp 换算与 48 dp 触控下限；2. 地图模式条不吞地图手势；3. 点击容差不小于 8 dp；
 *  4. 集团军详情：面板外轻点只关详情、返回键先关详情、面板内触控不穿透；5. 非下令阶段提醒块的提示与禁用态；
 *  6. 命令菜单打开时，部门页签条（真实 Dept397y）仍能接收触控；7. 小地图回读按视口屏幕偏移取点。
 */
public final class TouchProbe {
    private static Unsafe unsafe;

    private static Field field(Class<?> owner, String name) throws Exception {
        Field result = owner.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static Method method(Class<?> owner, String name, Class<?>... types) throws Exception {
        Method result = owner.getDeclaredMethod(name, types);
        result.setAccessible(true);
        return result;
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("ok " + label);
    }

    /** 设置屏幕：density 同时写入 Touch399s6b 的测试注入与 CFG。 */
    private static void screen(float density, int text, int pad, int button) {
        Touch399s6b.densityOverride = density;
        CFG.DENSITY = density;
        CFG.TEXT_HEIGHT = text;
        CFG.PADDING = pad;
        CFG.BUTTON_HEIGHT = button;
    }

    private static void fresh(MenuManager manager) throws Exception {
        manager.setVisible_InGame_MapModes(false);
        Touch399s6b.reset();
        HudInput399s.clearPointers399s6();
        manager.setVisible_InGame_MapModes(true);
        manager.downs = manager.ups = 0;
    }

    public static void main(String[] args) throws Exception {
        unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        dpAndTouch();
        slop();
        modeStrip();
        armyDetail();
        backGuards();
        deskBar();
        compactRows();
        alerts();
        orderTabs();
        minimapRead();
        Touch399s6b.densityOverride = 0f;
        System.out.println("PASS TouchProbe");
    }

    // ------------------------------------------------------------------ 1. dp 与 48 dp

    private static void dpAndTouch() throws Exception {
        for (float d : new float[] {1f, 2f, 3f}) {
            screen(d, 16, 4, 40);
            require(Touch399s6b.dp(8) == Math.round(8 * d) && Touch399s6b.dp(48) == Math.round(48 * d), "density " + d + " 的 dp 换算");
            require(Touch399s6b.touch() == Math.round(48 * d) && Touch399s6b.atLeastTouch(10) == Math.round(48 * d)
                    && Touch399s6b.atLeastTouch(5000) == 5000, "density " + d + " 的 48 dp 下限");
        }
        screen(0.5f, 16, 4, 40);
        require(Touch399s6b.dp(8) == 8, "小于 1 的密度按 1 计");

        // 部门页签条：十个页签各不小于 48 dp，但不超过总宽的 90%。
        screen(2f, 16, 4, 40);
        int need = 10 * 96 + 9 * 3;
        require(Touch399s6b.strip(2000, 300, 3) == need, "宽屏页签条拉到 10×48 dp");
        require(Touch399s6b.strip(700, 300, 3) == 630, "窄屏页签条不超过总宽 90%");
        require(Touch399s6b.strip(2000, 1500, 3) == 1500, "原本够宽的页签条不变");

        // 实际方法：1280×720@2 与 2400×1080@3。
        int[][] screens = {{2, 16, 4, 40}, {3, 24, 6, 60}};
        for (int[] s : screens) {
            screen(s[0], s[1], s[2], s[3]);
            CFG.GAME_HEIGHT = s[0] == 2 ? 720 : 1080;
            int touch = 48 * s[0];
            String tag = (s[0] == 2 ? "1280×720@2" : "2400×1080@3");
            require(CFG.TEXT_HEIGHT + 2 * CFG.PADDING < touch && CFG.BUTTON_HEIGHT * 3 / 5 < touch, tag + " 的原有高度确实低于 48 dp");
            require(Army378.rowH() >= touch, tag + " Army378.rowH ≥ 48 dp：" + Army378.rowH());
            method(Army382.class, "place").invoke(null);
            require(field(Army382.class, "bh").getInt(null) >= touch, tag + " 撤销键高 ≥ 48 dp");
            // 详情面板按钮：fits 的最小可用高度必须按 48 dp 的按钮计算。
            int th = CFG.TEXT_HEIGHT, p = Math.max(3, CFG.PADDING);
            int top = Math.max(CFG.BUTTON_HEIGHT * 2, CFG.GAME_HEIGHT / 7);
            int least = (th + p * 3) * 2 + th * 2 + p * 6 + touch + th + p * 5 + top;
            require(Army378Detail.fits(least) && !Army378Detail.fits(least - 1), tag + " 详情按钮按 48 dp 计入 fits：" + least);
        }
    }

    // ------------------------------------------------------------------ 3. 点击容差

    private static void slop() throws Exception {
        screen(3f, 14, 4, 40);
        require(FieldTouch.slop() >= 24, "FieldTouch.slop ≥ 8 dp：" + FieldTouch.slop());
        require((Integer) method(Army378Input.class, "slop").invoke(null) >= 24, "Army378Input.slop ≥ 8 dp");
        field(Gesture379a.class, "startX").setInt(null, 100);
        field(Gesture379a.class, "startY").setInt(null, 100);
        Method close = method(Gesture379a.class, "close", int.class, int.class);
        require((Boolean) close.invoke(null, 120, 120) && !(Boolean) close.invoke(null, 130, 100), "Gesture379a.close 容差 24 px");
        screen(1f, 4, 1, 40);
        require(FieldTouch.slop() == 8 && (Integer) method(Army378Input.class, "slop").invoke(null) == 8, "密度 1 时仍是 8 px");
        screen(3f, 14, 4, 40);
        // 原有下限仍在：文字很大时不变小。
        CFG.TEXT_HEIGHT = 40;
        require(FieldTouch.slop() == 32, "原有 clamp 上限 32 不被缩小");
    }

    // ------------------------------------------------------------------ 2. 地图模式条

    private static void modeStrip() throws Exception {
        screen(2f, 16, 4, 40);
        MenuManager manager = new MenuManager();
        manager.panel.visible = true;
        manager.panel.x = 1010;
        manager.panel.y = 440;
        manager.panel.width = 254;
        manager.panel.height = 225;
        CFG.menuManager = manager;
        AoCGame game = (AoCGame) unsafe.allocateInstance(AoCGame.class);
        int slop = Touch399s6b.slop(FieldTouch.slop());
        require(slop == 16, "测试容差 16 px");
        int captured = 0;

        // (a) 条外轻点：未超容差抬起才关闭模式条，整个过程不放行。
        fresh(manager);
        require(HudInput399s.route(0, 50, 50, 0), "条外按下仍被吞（待定）");
        require(HudInput399s.route(1, 50 + slop, 50, 0), "容差内移动仍被吞");
        require(!Touch399s6b.replayPending(), "容差内不补发按下");
        require(HudInput399s.route(2, 50 + slop, 50, 0) && !manager.modes, "条外轻点关闭模式条");

        // (b) 条外拖动：超过容差即放行给地图，模式条保持打开。
        fresh(manager);
        require(HudInput399s.route(0, 50, 50, 0), "条外拖动：按下待定");
        require(!HudInput399s.route(1, 50, 50 + slop + 1, 0), "超过容差：放行给地图拖动");
        require(Touch399s6b.replayPending(), "放行时需要补发被推迟的按下");
        require((field(HudInput399s.class, "captured").getInt(null) & 1) == 0 && (field(HudInput399s.class, "outside").getInt(null) & 1) == 0,
                "放行后清掉 0 号指针的捕获位");
        require(!HudInput399s.captureResult(false, manager), "拖动期间菜单管理器不替模式条吞掉地图事件");
        require(!HudInput399s.route(1, 50, 200, 0), "继续拖动放行");
        require(!HudInput399s.route(2, 50, 200, 0) && manager.modes, "拖动抬起放行且不关闭模式条");
        require(HudInput399s.route(0, 1100, 500, 0) && manager.downs == 1 && HudInput399s.captureResult(false, manager),
                "之后点模式条内部照旧由条处理");
        require(HudInput399s.route(2, 1100, 500, 0) && manager.modes && manager.ups == 1, "条内抬起照旧");

        // (c) 第二指按下：放行给双指缩放，原条外手指也转给地图。
        fresh(manager);
        require(HudInput399s.route(0, 50, 50, 0), "双指：第一指待定");
        require(!HudInput399s.route(0, 300, 300, 1), "第二指按下放行给 MapPinch385");
        require(Touch399s6b.replayPending(), "第二指放行时补发第一指按下");
        require(!HudInput399s.route(1, 310, 300, 1) && !HudInput399s.route(1, 60, 60, 0), "双指移动全部放行");
        require(!HudInput399s.route(2, 310, 300, 1) && !HudInput399s.route(2, 60, 60, 0) && manager.modes,
                "双指抬起放行，不关闭模式条");

        // (d) 第二指落在模式条内也算双指。
        fresh(manager);
        require(HudInput399s.route(0, 50, 50, 0) && !HudInput399s.route(0, 1100, 500, 1), "第二指在条内同样放行");
        HudInput399s.route(2, 1100, 500, 1);
        HudInput399s.route(2, 50, 50, 0);

        // (e) 从条内开始的手势、条内第一指加条外第二指：沿用旧行为。
        fresh(manager);
        require(HudInput399s.route(0, 1100, 500, 0) && HudInput399s.route(0, 50, 50, 1), "条内第一指 + 条外第二指仍被条吞掉");
        captured = field(HudInput399s.class, "captured").getInt(null);
        require(captured == 3 && field(HudInput399s.class, "outside").getInt(null) == 2, "捕获位 0b11、条外位 0b10");
        require(HudInput399s.route(2, 50, 50, 1) && manager.modes, "条外第二指抬起不关闭模式条");
        HudInput399s.route(2, 1100, 500, 0);

        // (f) 系统取消：待定与放行状态一并作废。
        fresh(manager);
        HudInput399s.route(0, 50, 50, 0);
        HudInput399s.route(1, 50, 50 + slop + 1, 0);
        game.touchCancelled(0, 0, 0, 0);
        require(HudInput399s.captureResult(false, manager) && !Touch399s6b.passing() && !Touch399s6b.replayPending(),
                "touchCancelled 之后模式条恢复吞触");
        manager.setVisible_InGame_MapModes(false);
        Touch399s6b.reset();
        HudInput399s.clearPointers399s6();
    }

    // ------------------------------------------------------------------ 4. 集团军详情

    private static final class FakeArmy extends Touch399s6b.Army {
        boolean visible = true, open = true, handled;
        int closed, dropped, downs, moves, ups;

        @Override boolean visible() { return visible; }
        @Override boolean open() { return open; }
        @Override boolean inside(int x, int y) { return x >= 100 && x < 400 && y >= 100 && y < 400; }
        @Override boolean down(int x, int y, int pointer) { downs++; return handled; }
        @Override boolean move(int x, int y, int pointer) { moves++; return false; }
        @Override boolean up(int x, int y, int pointer) { ups++; return false; }
        @Override void close() { open = false; closed++; }
        @Override void dropPress() { dropped++; }
    }

    private static void armyDetail() throws Exception {
        screen(2f, 16, 4, 40);
        int slop = Touch399s6b.slop(FieldTouch.slop());
        FakeArmy fake = new FakeArmy();
        Touch399s6b.army = fake;
        Touch399s6b.reset();
        MenuManager manager = new MenuManager();
        CFG.menuManager = manager;
        manager.setVisible_InGame_MapModes(false);

        // 面板外轻点：先关详情，这次点击不再传给地图。
        require(!Touch399s6b.armyDown(600, 600, 0), "面板外按下仍交给地图（保留拖动）");
        require(!Touch399s6b.armyUp(600 + slop, 600, 0) && fake.open, "抬起交还菜单");
        require(Touch399s6b.closeDetailOnTap() && !fake.open && fake.closed == 1 && fake.dropped == 1, "面板外轻点关闭详情并丢弃地图按压");
        require(!Touch399s6b.closeDetailOnTap(), "只关一次");
        require(!Touch399s6b.armyDown(600, 600, 0) && !Touch399s6b.armyUp(600, 600, 0) && !Touch399s6b.closeDetailOnTap(),
                "详情关闭后点击地图照常传给地图");

        // 面板外拖动：详情保持，地图平移。
        fake.open = true;
        fake.closed = 0;
        Touch399s6b.armyDown(600, 600, 0);
        Touch399s6b.armyMove(600, 600 + slop + 1, 0);
        Touch399s6b.armyUp(600, 600 + slop + 1, 0);
        require(!Touch399s6b.closeDetailOnTap() && fake.open, "面板外拖动不关详情");

        // 第二指：双指缩放不关详情。
        Touch399s6b.armyDown(600, 600, 0);
        Touch399s6b.armyMove(620, 620, 1);
        Touch399s6b.armyUp(600, 600, 0);
        require(!Touch399s6b.closeDetailOnTap() && fake.open, "有第二指时不当作轻点");

        // 面板内触控：不穿透到地图。
        fake.moves = fake.ups = 0;
        require(Touch399s6b.armyDown(200, 200, 0), "面板内按下被吞");
        require(Touch399s6b.armyMove(205, 205, 0) && fake.moves == 0, "面板内移动被吞");
        require(Touch399s6b.armyUp(205, 205, 0) && fake.ups == 0, "面板内抬起被吞");
        require(!Touch399s6b.closeDetailOnTap() && fake.open, "面板内轻点不关详情");

        // 第二指按下不得清掉主指的吞没状态（armyDown 只在 pointer 0 时复位）。
        fake.open = true;
        fake.moves = fake.ups = 0;
        require(Touch399s6b.armyDown(200, 200, 0), "主指在面板内按下被吞");
        require(!Touch399s6b.armyDown(600, 600, 1), "第二指按下交还地图");
        require(Touch399s6b.armyUp(205, 205, 0) && fake.ups == 0, "第二指按下后主指抬起仍被吞");
        Touch399s6b.armyDown(600, 600, 0);
        Touch399s6b.armyDown(620, 620, 1);
        Touch399s6b.armyUp(600, 600, 0);
        require(Touch399s6b.closeDetailOnTap() && !fake.open, "第二指按下不清主指的面板外轻点，仍关详情");
        fake.open = true;

        // 未被消费的关闭标记：actionUp 收尾 / resetAllModes 调 clearClose 后不得留到下一次。
        Touch399s6b.armyDown(600, 600, 0);
        Touch399s6b.armyUp(600, 600, 0);
        Touch399s6b.clearClose();
        require(!Touch399s6b.closeDetailOnTap() && fake.open, "clearClose 作废待关标记");

        // 命令栏等控件自己处理的按下：不关详情。
        fake.handled = true;
        require(Touch399s6b.armyDown(600, 600, 0) && !Touch399s6b.armyUp(600, 600, 0) && !Touch399s6b.closeDetailOnTap(), "控件接手的点击不关详情");
        fake.handled = false;

        // 详情不可见：全部原样放行。
        fake.visible = false;
        require(!Touch399s6b.armyDown(600, 600, 0) && !Touch399s6b.armyUp(600, 600, 0) && !Touch399s6b.closeDetailOnTap(), "详情不可见时不介入");
        fake.visible = true;

        // 8 dp 容差：密度 3 下 20 px 的手抖仍是轻点。
        screen(3f, 14, 4, 40);
        Touch399s6b.armyDown(600, 600, 0);
        Touch399s6b.armyUp(619, 600, 0);
        require(Touch399s6b.closeDetailOnTap() && !fake.open, "密度 3 下 19 px 抖动仍算轻点");

        // 返回键：详情打开时先关详情，之后才轮到其他层。
        fake.open = true;
        require(!Touch399s6b.keyDown(30) && !Touch399s6b.keyUp(30), "非返回键不拦");
        require(Touch399s6b.keyDown(4) && fake.open, "返回键按下先吞");
        require(Touch399s6b.keyUp(4) && !fake.open, "返回键抬起关闭详情");
        require(!Touch399s6b.keyDown(4) && !Touch399s6b.keyUp(4), "详情已关，返回键交还其他层");
        fake.open = true;
        require(!Touch399s6b.keyDown(131) && !Touch399s6b.keyUp(131) && fake.open, "F1 不应关闭详情");
        require(Touch399s6b.keyDown(111) && Touch399s6b.keyUp(111) && !fake.open, "Esc 同样先关详情");
        fake.open = true;
        fake.visible = false;
        require(!Touch399s6b.keyDown(4) && !Touch399s6b.keyUp(4) && fake.open, "详情不可见时不拦返回键");
        Touch399s6b.army = new Touch399s6b.Army();
        Touch399s6b.reset();
    }

    // ------------------------------------------------------------------ 4b. 返回键守卫

    /** 上层有弹出物（命令菜单、对话框、软键盘、地图模式条）时，返回键交给原逻辑，详情不关。 */
    private static void backGuards() throws Exception {
        screen(2f, 16, 4, 40);
        FakeArmy fake = new FakeArmy();
        Touch399s6b.army = fake;
        Touch399s6b.reset();
        MenuManager manager = new MenuManager();
        CFG.menuManager = manager;
        manager.setVisible_InGame_MapModes(false);
        Class<?> orderType = OrderMenu.class;
        Object order = unsafe.allocateInstance(orderType);
        field(orderType, "open").setBoolean(order, true);
        field(orderType, "owner").set(null, manager);
        field(orderType, "group").setInt(null, manager.getViewID());

        require(Touch399s6b.keyDown(4) && Touch399s6b.keyUp(4) && !fake.open, "无上层弹出物：返回键关详情");

        fake.open = true;
        field(orderType, "active").set(null, order);
        require(HudInput399s.order(manager), "测试前提：命令菜单已打开");
        require(!Touch399s6b.keyDown(4) && !Touch399s6b.keyUp(4) && fake.open && fake.closed == 1, "命令菜单打开：返回键交还原逻辑");
        require(!Touch399s6b.keyDown(111) && !Touch399s6b.keyUp(111) && fake.open, "命令菜单打开：Esc 同样交还");
        field(orderType, "active").set(null, null);

        manager.dialog.visible = true;
        require(!Touch399s6b.keyDown(4) && !Touch399s6b.keyUp(4) && fake.open, "对话框可见：返回键交还原逻辑");
        manager.dialog.visible = false;

        manager.keyboard.visible = true;
        require(!Touch399s6b.keyDown(4) && !Touch399s6b.keyUp(4) && fake.open, "软键盘可见：返回键交还原逻辑");
        manager.keyboard.visible = false;

        manager.setVisible_InGame_MapModes(true);
        require(HudInput399s.mapModes(manager), "测试前提：地图模式条已打开");
        require(!Touch399s6b.keyDown(4) && !Touch399s6b.keyUp(4) && fake.open, "地图模式条打开：返回键交还原逻辑");
        manager.setVisible_InGame_MapModes(false);

        // 按下时无弹出物、抬起前弹出物出现：按下已被拦截，抬起不可穿透新弹窗。
        require(Touch399s6b.keyDown(4), "按下时无上层弹出物，先吞");
        manager.dialog.visible = true;
        require(Touch399s6b.keyUp(4) && fake.open && manager.dialog.visible, "抬起前对话框出现：保留新弹窗与原详情");
        manager.dialog.visible = false;
        require(Touch399s6b.keyDown(4) && Touch399s6b.keyUp(4) && !fake.open, "上层弹出物关闭后，返回键再关详情");

        Touch399s6b.army = new Touch399s6b.Army();
        Touch399s6b.reset();
    }

    // ------------------------------------------------------------------ 6. 命令菜单标题栏的页签条

    private static void orderTabs() throws Exception {
        screen(2f, 16, 4, 40);
        Touch399s6b.reset();
        HudInput399s.clearPointers399s6();
        MenuManager manager = new MenuManager();
        manager.setVisible_InGame_MapModes(false);
        CFG.menuManager = manager;
        CFG.SPECTATOR_MODE = false;
        Class<?> orderType = OrderMenu.class;
        Object order = unsafe.allocateInstance(orderType);
        field(orderType, "open").setBoolean(order, true);
        field(orderType, "owner").set(null, manager);
        field(orderType, "group").setInt(null, manager.getViewID());
        FakeTabs fake = new FakeTabs();
        Touch399s6b.tabBar = fake;
        field(orderType, "active").set(null, order);
        require(HudInput399s.order(manager), "测试前提：命令菜单已打开");

        // 按下落在页签上：页签条吞掉，菜单管理器收不到。
        require(HudInput399s.route(0, 110, 70, 0) && manager.downs == 0 && fake.downs == 1 && fake.held,
                "命令菜单打开：按下落在页签上，页签条接手，菜单管理器收不到");
        require(HudInput399s.route(1, 112, 70, 0) && manager.downs == 0 && fake.moves == 1, "按住期间的移动同样由页签条吞掉");
        require(HudInput399s.route(2, 112, 70, 0) && manager.ups == 0 && fake.ups == 1 && !fake.held,
                "抬起由页签条吞掉并结束按住");

        // 落在页签外：行为不变，仍交给菜单管理器，页签条不记按住。
        require(HudInput399s.route(0, 50, 400, 0) && manager.downs == 1 && fake.downs == 2 && !fake.held,
                "页签外按下：页签条收到但不接手，行为不变，交给菜单管理器");
        require(HudInput399s.route(1, 52, 402, 0), "页签外移动：行为不变");
        require(HudInput399s.route(2, 52, 402, 0) && manager.ups == 1, "页签外抬起：行为不变，页签条没有吞事件");

        // 没按住时移动与抬起：页签条不吞。
        HudInput399s.clearPointers399s6();
        manager.downs = manager.ups = 0;
        require(!Touch399s6b.tabs(1, 110, 70, 0) && !Touch399s6b.tabs(2, 110, 70, 0), "没有按住：move / up 不吞");
        HudInput399s.route(0, 50, 400, 0);
        require(HudInput399s.route(2, 110, 70, 0) && manager.ups == 1, "没有按住：落在页签上的抬起仍交给菜单管理器");

        // 命令菜单没打开：route 不碰页签条。
        field(orderType, "active").set(null, null);
        HudInput399s.clearPointers399s6();
        manager.downs = 0;
        int before = fake.downs;
        require(!HudInput399s.route(0, 110, 70, 0) && manager.downs == 0 && fake.downs == before,
                "命令菜单关闭：route 不碰页签条（Dept397y 走原来的 AoCGame 入口）");
        HudInput399s.clearPointers399s6();
        Touch399s6b.tabBar = new Touch399s6b.TabBar();
        Touch399s6b.reset();
    }

    /** 页签条替身：落在 x 100..900、y 50..110 内的按下被接手，之后按住期间的移动与抬起才吞。 */
    private static final class FakeTabs extends Touch399s6b.TabBar {
        boolean held;
        int downs, moves, ups;

        @Override
        boolean down(int x, int y, int pointer) {
            downs++;
            held = pointer == 0 && x >= 100 && x < 900 && y >= 50 && y < 110;
            return held;
        }

        @Override
        boolean move(int x, int y, int pointer) {
            if (!held) return false;
            moves++;
            return true;
        }

        @Override
        boolean up(int x, int y, int pointer) {
            if (!held) return false;
            ups++;
            held = false;
            return true;
        }
    }

    // ------------------------------------------------------------------ 7. 小地图回读

    private static void minimapRead() {
        final int[][] got = new int[1][];
        Touch399s6b.FrameReader previous = Touch399s6b.frame;
        Touch399s6b.frame = new Touch399s6b.FrameReader() {
            @Override
            com.badlogic.gdx.graphics.Pixmap read(int x, int y, int w, int h) {
                got[0] = new int[] {x, y, w, h};
                return null;
            }
        };
        try {
            Touch399s6b.minimap(150, 0, 1280, 1280, 570, 200, 150);
            require(java.util.Arrays.equals(got[0], new int[] {150, 570, 200, 150}), "视口 screenX=150：回读起点 x=150，不再固定为 0");
            Touch399s6b.minimap(0, 0, 1280, 1280, 570, 200, 150);
            require(java.util.Arrays.equals(got[0], new int[] {0, 570, 200, 150}), "无偏移时与原先一致");
            Touch399s6b.minimap(150, 12, 1280, 1280, 570, 200, 150);
            require(java.util.Arrays.equals(got[0], new int[] {150, 582, 200, 150}), "screenY 加到回读的 y 上");
            Touch399s6b.minimap(150, 12, 1920, 1280, 570, 200, 150);
            require(java.util.Arrays.equals(got[0], new int[] {150, 12 + 855, 300, 225}), "缩放比 1.5：按比例读取（读回后再缩回）");
            require(Touch399s6b.minimap(150, 12, 1920, 1280, 570, 200, 150) == null, "读不到时不缩放，原样返回");
        } finally {
            Touch399s6b.frame = previous;
        }
    }

    // ------------------------------------------------------------------ 4c. 集团军台上方的框选条

    /**
     * Army378.placeBar：命令条行高随 48 dp 放大，台下两行预留仍用放大前的行高。
     * 640×360@1 与 1280×720@2：框选条必须落在屏内，且不低于“放大前”布局的位置减去命令条放大量。
     */
    private static void deskBar() throws Exception {
        int[][] screens = {{1, 640, 360, 14, 3, 36}, {2, 1280, 720, 16, 4, 40}};
        for (int[] s : screens) {
            screen(s[0], s[3], s[4], s[5]);
            CFG.GAME_WIDTH = s[1];
            CFG.GAME_HEIGHT = s[2];
            String tag = s[1] + "×" + s[2] + "@" + s[0];
            int pad = Math.max(3, CFG.PADDING);
            int original = Math.max(CFG.TEXT_HEIGHT + pad * 2, CFG.BUTTON_HEIGHT * 3 / 5);
            int touch = Touch399s6b.touch();
            require(Touch399s6b.deskRow() == original, tag + " 台下预留用放大前的行高：" + original);
            require(Army378.rowH() == Math.max(original, touch), tag + " 命令条行高仍随 48 dp：" + Army378.rowH());
            int bar = touch;
            int top = ArmyDesk.bottom() - ArmyDesk.h();
            int y = top - Army378.rowH() - pad * 2 - bar - 2 * (Touch399s6b.deskRow() + pad);
            int scaled = top - Army378.rowH() - pad * 2 - bar - 2 * (Army378.rowH() + pad);
            require(y >= 0 && y + bar <= top - Army378.rowH(), tag + " 框选条在屏内且不压命令条：y=" + y + " top=" + top);
            require(y - scaled == 2 * (Army378.rowH() - original), tag + " 比同步放大的预留多出 " + (y - scaled) + " px");
        }
        CFG.GAME_WIDTH = 1280;
        CFG.GAME_HEIGHT = 720;
    }

    // ------------------------------------------------------------------ 4d. 贸易紧凑卖家行

    private static TradeDeskData400.Seller seller(int arrived, int mine, int ordered, int offered, String limit) throws Exception {
        TradeDeskData400.Seller seller = (TradeDeskData400.Seller) unsafe.allocateInstance(TradeDeskData400.Seller.class);
        seller.arrived = arrived;
        seller.mine = mine;
        seller.ordered = ordered;
        seller.offered = offered;
        seller.limit = limit;
        seller.unitsPerFactory = 8;
        return seller;
    }

    /** 紧凑行压缩比低于 0.6 时按优先级去掉次要项，不改 0.6 阈值。 */
    private static void compactRows() throws Exception {
        screen(1f, 16, 4, 40);
        TradeDeskLayout400.Layout layout = (TradeDeskLayout400.Layout) unsafe.allocateInstance(TradeDeskLayout400.Layout.class);
        TradeDeskData400.Seller seller = seller(4, 4, 4, 32, "现：民工用尽");
        String full = TradeDeskView400.compactSellerLine(seller, true);
        layout.nameW = (int) Math.ceil(CFG.frontTextWidth(full) * 0.6);
        require(Touch399s6b.compactLine(seller, true, layout).equals(full), "刚好 0.6 时保留完整四项");
        layout.nameW -= 1;
        String second = Touch399s6b.compactLine(seller, true, layout);
        require(!second.contains("现订") && second.contains("可出口") && second.contains("实到 4") && second.contains("现：民工用尽"),
                "略窄：去掉现订，保留实到、可出口、瓶颈：" + second);
        layout.nameW = (int) Math.ceil(CFG.frontTextWidth("实到 4 · 现：民工用尽") * 0.6);
        String third = Touch399s6b.compactLine(seller, true, layout);
        require(third.equals("实到 4 · 现：民工用尽"), "更窄：只留实到与瓶颈：" + third);
        require(CFG.frontTextWidth(third) * 0.6 <= layout.nameW, "留下的行压缩比不低于 0.6");
        layout.nameW = 1;
        require(Touch399s6b.compactLine(seller, true, layout).equals("现：民工用尽"), "极窄：保住瓶颈原因");
        TradeDeskData400.Seller quiet = seller(4, 4, 4, 32, null);
        layout.nameW = 1;
        require(Touch399s6b.compactLine(quiet, true, layout).equals("实到 4"), "极窄且无瓶颈：保住实到");
        layout.nameW = 1;
        require(Touch399s6b.compactLine(seller, false, layout).equals(TradeDeskView400.compactSellerLine(seller, false)), "报价页不改");
    }

    // ------------------------------------------------------------------ 5. 提醒块

    private static void alerts() throws Exception {
        Alert352 alert = (Alert352) unsafe.allocateInstance(Alert352.class);
        Class<?> element = Class.forName("age.of.civilizations2.jakowski.lukasz.MenuElement");
        field(element, "isVisible").setBoolean(alert, true);
        field(element, "iPosX").setInt(alert, 10);
        field(element, "iPosY").setInt(alert, 20);
        field(element, "iWidth").setInt(alert, 300);
        field(element, "iHeight").setInt(alert, 60);

        CFG.gameAction = null;
        IndustryUi$StockCard.rects.clear();
        Touch399s6b.dimAlert(alert, new com.badlogic.gdx.graphics.g2d.SpriteBatch(), 5, 7);
        require(IndustryUi$StockCard.rects.size() == 1 && java.util.Arrays.equals(IndustryUi$StockCard.rects.get(0), new int[] {15, 27, 300, 60}),
                "非下令阶段提醒块整块压暗");

        Game_Action action = (Game_Action) unsafe.allocateInstance(Game_Action.class);
        field(Game_Action.class, "activeTurnAction").set(action, Game_Action.TurnStates.INPUT_ORDERS);
        CFG.gameAction = action;
        IndustryUi$StockCard.rects.clear();
        Touch399s6b.dimAlert(alert, new com.badlogic.gdx.graphics.g2d.SpriteBatch(), 0, 0);
        require(IndustryUi$StockCard.rects.isEmpty(), "下令阶段不压暗");

        CFG.gameAction = null;
        field(element, "isVisible").setBoolean(alert, false);
        Touch399s6b.dimAlert(alert, new com.badlogic.gdx.graphics.g2d.SpriteBatch(), 0, 0);
        require(IndustryUi$StockCard.rects.isEmpty(), "隐藏的提醒块不画");

        // 点击反馈：非下令阶段由 Alert397x.act 写出“结算中，仅供查看”提示（Alert352.click → Alert397x.click → act）。
        Class<?> itemType = Class.forName("age.of.civilizations2.jakowski.lukasz.Alert352$Item");
        Constructor<?> make = itemType.getDeclaredConstructor(String.class, int.class, int.class);
        make.setAccessible(true);
        Object item = make.newInstance("可整合领土", 0, 0);
        ((java.util.List<String>) field(itemType, "lines").get(item)).add("三个省份可整合");
        Ui394.notes.clear();
        method(Alert397x.class, "act", itemType, boolean.class).invoke(null, item, false);
        require(Ui394.notes.size() == 1 && Ui394.notes.get(0).startsWith("结算中，仅供查看 · 可整合领土"),
                "非下令阶段点提醒块有提示：" + Ui394.notes);
    }
}
