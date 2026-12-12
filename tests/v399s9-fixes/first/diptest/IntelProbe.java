package age.of.civilizations2.jakowski.lukasz;
public class IntelProbe {
    static void blocked() {
        DipData400.Btn button = DipProbe.button("lend", DipData400.ACT_EQ_GAP);
        DipData400.Item row = DipDesk400.rows.get(DipProbe.row("eq0"));
        System.out.println(row.cost + "，按钮可用=" + button.enabled + "，" + button.reason);
        if (button.enabled || row.cost.contains("137")) throw new AssertionError("缺口泄露");
        DipDesk400.qty[0] = 2;
        DipDesk400.execute(button);
        if (Ai355.reads != 0 || DipDesk400.qty[0] != 2) throw new AssertionError("执行绕过权限");
    }
    public static void main(String[] args){
        DipProbe.world(); DipProbe.screen(1280,720,1f,0,0);
        Game.WAR.add(Game.key(1,3)); CFG.FOG_OF_WAR=2; Game.met.add(3);
        Ai355.gap[0]=137;
        if(!DipDesk400.open(3))throw new AssertionError();
        blocked();
        Game.WAR.remove(Game.key(1,3));
        DipDesk400.refreshAll();
        blocked();
        CFG.game.getCiv(1).civGameData.industry.attache345 = new java.util.HashSet<>(java.util.Arrays.asList(3));
        DipDesk400.refreshAll();
        DipData400.Btn button = DipProbe.button("lend", DipData400.ACT_EQ_GAP);
        if (!button.enabled || !DipDesk400.rows.get(DipProbe.row("eq0")).cost.contains("137")) throw new AssertionError("武官情报");
        DipDesk400.execute(button);
        if (DipDesk400.qty[0] != 10) throw new AssertionError("有权援助时按缺口填入");
        Game.WAR.add(Game.key(1,3)); Ai355.reads = 0;
        DipDesk400.execute(button);
        blocked();
        System.out.println("精确情报权限、援助权限及旧按钮执行校验通过");
        DipDesk400.dispose();
    }
}
