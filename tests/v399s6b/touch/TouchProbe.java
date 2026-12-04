package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import sun.misc.Unsafe;

/**
 * v399s6b 离线回归（JVM，真实游戏类 + 同名宿主替身）：
 *  1. dp 换算与 48 dp 触控下限；2. 地图模式条不吞地图手势；3. 点击容差不小于 8 dp；
 *  4. 集团军详情：面板外轻点只关详情、返回键先关详情、面板内触控不穿透；5. 非下令阶段提醒块的提示与禁用态。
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
        alerts();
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

        // 部门页签条：八个页签各不小于 48 dp，但不超过总宽的 90%。
        screen(2f, 16, 4, 40);
        int need = 8 * 96 + 7 * 3;
        require(Touch399s6b.strip(2000, 300, 3) == need, "宽屏页签条拉到 8×48 dp");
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
        require(Touch399s6b.keyDown(131) && Touch399s6b.keyUp(131) && !fake.open, "Esc 同样先关详情");
        fake.open = true;
        fake.visible = false;
        require(!Touch399s6b.keyDown(4) && !Touch399s6b.keyUp(4) && fake.open, "详情不可见时不拦返回键");
        Touch399s6b.army = new Touch399s6b.Army();
        Touch399s6b.reset();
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
        Touch399s6b.dimAlert(alert, null, 5, 7);
        require(IndustryUi$StockCard.rects.size() == 1 && java.util.Arrays.equals(IndustryUi$StockCard.rects.get(0), new int[] {15, 27, 300, 60}),
                "非下令阶段提醒块整块压暗");

        Game_Action action = (Game_Action) unsafe.allocateInstance(Game_Action.class);
        field(Game_Action.class, "activeTurnAction").set(action, Game_Action.TurnStates.INPUT_ORDERS);
        CFG.gameAction = action;
        IndustryUi$StockCard.rects.clear();
        Touch399s6b.dimAlert(alert, null, 0, 0);
        require(IndustryUi$StockCard.rects.isEmpty(), "下令阶段不压暗");

        CFG.gameAction = null;
        field(element, "isVisible").setBoolean(alert, false);
        Touch399s6b.dimAlert(alert, null, 0, 0);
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
