package age.of.civilizations2.jakowski.lukasz;

public final class DipRegressionAudit {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static void guarantee() {
        DipProbe.world();
        check(DipDesk400.open(5), "外交面板打开失败");
        int initial = CFG.game.getCiv(1).diplomacy;
        if (DipDesk400.confirmLive()) DipDesk400.confirmAt -= 400L;
        DipProbe.tap(DipProbe.reveal("guarantee", DipData400.ACT_GUARANTEE));
        check(CFG.game.getGuarantee(1, 5) == 0 && CFG.game.getCiv(1).diplomacy == initial, "首次保障第一次点击应只确认");
        if (DipDesk400.confirmLive()) DipDesk400.confirmAt -= 400L;
        DipProbe.tap(DipProbe.reveal("guarantee", DipData400.ACT_GUARANTEE));
        int full = CFG.game.getGuarantee(1, 5);
        int before = CFG.game.getCiv(1).diplomacy;
        String first = DipProbe.lastNote();
        System.out.println("首次保障：剩余=" + full + " 回合，外交点十分位=" + initial + "→" + before + "，提示=" + first);
        check(full == 120 && before == initial - 5 && !"保障未能设置".equals(first), "首次保障扣费错误");
        Game.GUARANTEE.put(Game.key(1, 5), 50);
        DipDesk400.refreshAll();
        DipDesk400.slotLocked = false;
        if (DipDesk400.confirmLive()) DipDesk400.confirmAt -= 400L;
        DipProbe.tap(DipProbe.reveal("guarantee", DipData400.ACT_GUARANTEE));
        check(CFG.game.getGuarantee(1, 5) == 50 && CFG.game.getCiv(1).diplomacy == before, "第一次延长点击应只确认");
        if (DipDesk400.confirmLive()) DipDesk400.confirmAt -= 400L;
        DipProbe.tap(DipProbe.reveal("guarantee", DipData400.ACT_GUARANTEE));
        int afterTurns = CFG.game.getGuarantee(1, 5);
        int afterPoints = CFG.game.getCiv(1).diplomacy;
        String message = DipProbe.lastNote();
        System.out.println("续保：剩余=" + afterTurns + " 回合，外交点十分位=" + before + "→" + afterPoints + "，提示=" + message);
        check(afterTurns == full && afterPoints == before - 5 && !"保障未能设置".equals(message), "续保扣费错误");
        check(Dip400.doGuarantee(1,5) != null && CFG.game.getCiv(1).diplomacy == afterPoints, "满期重复扣点");
        Game.GUARANTEE.clear();
        Game.setGuaranteeFails = true;
        check(Dip400.doGuarantee(1,5) != null && CFG.game.getCiv(1).diplomacy == afterPoints, "未写入却扣点");
        Game.setGuaranteeFails = false;
        CFG.game.getCiv(1).diplomacy = 4;
        check(Dip400.doGuarantee(1,5) != null && CFG.game.getCiv(1).diplomacy == 4 && CFG.game.getGuarantee(1, 5) == 0, "余额不足却修改");
    }

    private static void fuel(double space) {
        DipProbe.world();
        Equipment.STOCK.put(15L, 5.0);
        Equipment.STOCK.put(55L, 10.0 - space);
        check(DipDesk400.open(5), "外交面板打开失败");
        DipProbe.tap(DipProbe.reveal("eq5", DipData400.ACT_EQ_ALL));
        check(DipDesk400.qty[5] == 5, "应选入 5 单位燃油");
        if (DipDesk400.confirmLive()) DipDesk400.confirmAt -= 400L;
        DipProbe.tap(DipProbe.reveal("lend", DipData400.ACT_LEND_SEND));
        check(Equipment.stock(1, 5) == 5.0, "第一次赠送点击应只确认");
        if (DipDesk400.confirmLive()) DipDesk400.confirmAt -= 400L;
        DipProbe.tap(DipProbe.reveal("lend", DipData400.ACT_LEND_SEND));
        double moved = 5.0 - Equipment.stock(1, 5);
        String message = DipProbe.lastNote();
        int chosen = DipDesk400.qty[5];
        System.out.println("送燃油：接收方空余=" + space + "，实际转出=" + moved + "，剩余选择=" + chosen + "，提示=" + message);
        check(moved == space && chosen == (int)(5-space) && Equipment.stock(5,5) == 10, "转移量及可重选数量");
        check(space == 0 ? message.contains("未送达") && !message.contains("赠送") :
              message.contains("0.5 件装备") && message.contains("未送达 4.5"), "燃油仓容提示");
        if (space == 0) {
            Equipment.STOCK.put(55L,9.5);
            java.util.Map<Integer,Integer> order = new java.util.HashMap<>();
            order.put(0, 2); order.put(5, 5);
            java.util.Map<Integer,Integer> selection = new java.util.HashMap<>(order);
            Dip400.lendLegacy(1, 5, order, selection);
            check(Equipment.stock(1,0) == 8 && Equipment.stock(5,0) == 2 && Equipment.stock(1,5) == 4.5 && Equipment.stock(5,5) == 10, "混送库存守恒");
            check(selection.size() == 1 && selection.get(5) == 4 && order.get(5) == 5 && FieldTouch.last().contains("赠送 2.5"), "旧入口混送提示与余量");
            System.out.println("混送：" + FieldTouch.last());
        }
    }

    private static void overflow() {
        DipProbe.world();
        Equipment.STOCK.put(10L, 1_100_000_000.0);
        Equipment.STOCK.put(11L, 1_100_000_000.0);
        check(DipDesk400.open(5), "外交面板打开失败");
        DipProbe.tap(DipProbe.reveal("eq0", DipData400.ACT_EQ_ALL));
        DipProbe.tap(DipProbe.reveal("eq1", DipData400.ACT_EQ_ALL));
        DipData400.Item line = DipDesk400.rows.get(DipProbe.row("lend"));
        boolean send = DipProbe.button("lend", DipData400.ACT_LEND_SEND).enabled;
        boolean clear = DipProbe.button("lend", DipData400.ACT_LEND_CLEAR).enabled;
        System.out.println("巨量租借：实际选择 2200000000，显示=" + line.status + "，可赠送=" + send + "，可清零=" + clear);
        check("已选 2200000000 件".equals(line.status) && send && clear, "多类别 int 汇总溢出");
        DipProbe.tap(DipProbe.reveal("lend", DipData400.ACT_LEND_CLEAR));
        check(DipDesk400.qty[0] == 0 && DipDesk400.qty[1] == 0, "巨额清零");
    }

    private static void recall() {
        DipProbe.world();
        DivisionModel$Division division = new DivisionModel$Division();
        division.volunteerFrom340 = 1;
        DivisionRuntime.state(3).divisions.add(division);
        check(DipDesk400.open(3), "外交面板打开失败");
        DipProbe.tap(DipProbe.reveal("volAt", DipData400.ACT_VOL_RECALL));
        System.out.println("志愿军首次点召回：实际业务调用=" + Vol340.calls + "，提示=" + DipProbe.lastNote());
        check(Vol340.calls.isEmpty() && DipDesk400.confirmLive(), "首点不能召回");
        DipProbe.tap(DipProbe.reveal("volAt", DipData400.ACT_VOL_RECALL));
        check(Vol340.calls.isEmpty() && DipDesk400.confirmLive(), "误双击不能召回");
        DipDesk400.close();
        check(!DipDesk400.confirmLive() && Vol340.calls.isEmpty(), "关闭取消");
        check(DipDesk400.open(3), "再次打开失败");
        DipProbe.tap(DipProbe.reveal("volAt", DipData400.ACT_VOL_RECALL));
        DipDesk400.confirmAt -= 400L;
        DipProbe.tap(DipProbe.reveal("volAt", DipData400.ACT_VOL_RECALL));
        DipProbe.tap(DipProbe.reveal("volAt", DipData400.ACT_VOL_RECALL));
        check(Vol340.calls.size() == 1 && Vol340.calls.contains("recall") && !DipDesk400.confirmLive(), "有意确认一次，防连点");
        System.out.println("确认后：" + DipProbe.lastNote());
    }

    public static void main(String[] args) {
        DipProbe.screen(2400, 1080, 2.75f, 0, 0);
        guarantee();
        fuel(0.0);
        fuel(0.5);
        recall();
        overflow();
        DipDesk400.dispose();
    }
}
