package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import sun.misc.Unsafe;

/** v399s6a：被取消的指针放掉 HUD 捕获位；贸易面板打开时地图模式条不再吞触。 */
public final class HudDeskProbe {
    private static Field field(Class<?> owner, String name) throws Exception {
        Field result = owner.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static int mask(String name) throws Exception {
        return field(HudInput399s.class, name).getInt(null);
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("ok " + label);
    }

    private static void desk(boolean open) throws Exception {
        field(TradeDesk400.class, "open").setBoolean(null, open);
    }

    public static void main(String[] args) throws Exception {
        boolean baseline = args[0].equals("baseline");
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        MenuManager manager = new MenuManager();
        manager.panel.visible = true;
        manager.panel.x = 1010;
        manager.panel.y = 440;
        manager.panel.width = 254;
        manager.panel.height = 225;
        CFG.menuManager = manager;
        AoCGame game = (AoCGame) unsafe.allocateInstance(AoCGame.class);

        // (a) libGDX 的 touchCancelled 现在放掉被取消指针的 HUD 捕获位，其他指针不受影响。
        manager.setVisible_InGame_MapModes(true);
        // v399s6b 起条外的 0 号指针先待定、第二指放行给双指缩放，所以这里让 0 号指针按在条内、1 号指针按在条外。
        require(HudInput399s.route(0, 1100, 500, 0) && HudInput399s.route(0, 50, 50, 1), "两个指针都被模式条捕获");
        require(mask("captured") == 3 && mask("outside") == 2, "捕获位 0b11，条外位 0b10");
        game.touchCancelled(0, 0, 1, 0);
        System.out.printf("pointer 1 cancelled captured=%d outside=%d%n", mask("captured"), mask("outside"));
        require(mask("captured") == (baseline ? 3 : 1) && mask("outside") == (baseline ? 2 : 0), "取消 1 号指针只清 1 号位");
        game.touchCancelled(0, 0, 0, 0);
        require(mask("captured") == (baseline ? 3 : 0) && mask("outside") == (baseline ? 2 : 0), "取消 0 号指针后全部放掉");
        game.touchCancelled(0, 0, 40, 0);
        require(true, "超出 32 的指针号不抛异常");
        manager.setVisible_InGame_MapModes(false);

        // (b) 面板打开时 HUD 不吞触；面板关闭后仍按模式条处理。
        manager.setVisible_InGame_MapModes(true);
        desk(true);
        boolean swallowed = HudInput399s.route(0, 50, 50, 0);
        require(swallowed == baseline, "面板打开：HUD " + (baseline ? "仍吞触（基线）" : "放行给面板"));
        require(HudInput399s.route(0, 1080, 500, 0) == baseline, "面板打开：模式条内的点击同样放行");
        desk(false);
        manager.setVisible_InGame_MapModes(false);
        manager.setVisible_InGame_MapModes(true);
        require(HudInput399s.route(0, 50, 50, 2), "面板在手势中途打开前捕获指针 2");
        desk(true);
        require(HudInput399s.route(2, 50, 50, 2) == baseline && (mask("captured") & 4) == 0, "面板打开后指针 2 的 UP 不留捕获位");
        desk(false);
        require((mask("captured") & 4) == 0 && (mask("outside") & 4) == 0, "指针 2 没有残留捕获位");
        require(HudInput399s.route(0, 50, 50, 0) && HudInput399s.route(2, 50, 50, 0) && !manager.modes, "面板关闭后普通外部点击仍关闭模式条");
        System.out.println("PASS HudDeskProbe " + args[0]);
    }
}
