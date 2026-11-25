package age.of.civilizations2.jakowski.lukasz;

/**
 * v330：操作整理。
 *  1. 顶部部门栏补上“外交”“海军”，“军队”改名“征兵”（它打开的就是征兵）。
 *  2. 舰队名称从随机编码（舰队 d783d09c）改成“第 N 舰队”。
 */
final class Ops330 {
    private Ops330() {}

    static String[] labels() {
        return new String[] {"政治", "外交", "国策", "科研", "建设", "生产", "贸易", "征兵", "海军", "框选"};
    }

    /** 对应 MapRail.apply / Dept314.open 的编号。 */
    static int[] actions() {
        return new int[] {10, 12, 16, 11, 13, 1, 17, 15, 2, 0};
    }

    static int icon(String s) {
        if ("政治".equals(s)) return Images.hre_crown;
        if ("外交".equals(s)) return Images.diplo_alliance;
        if ("国策".equals(s)) return Images.rank;
        if ("科研".equals(s)) return Images.research;
        if ("建设".equals(s)) return Images.b_workshop;
        if ("生产".equals(s)) return Images.b_supply;
        if ("贸易".equals(s)) return Images.diplo_trade;
        if ("征兵".equals(s)) return Images.diplo_army;
        if ("海军".equals(s)) return Images.port_ico;
        return Images.act_move;
    }

    /** 由舰队的固定编码换算出 100–999 的番号，存档前后一致。 */
    static String fleetName(NavalRules$Fleet f) {
        String id = SeaAreas.identifier(f);
        int n;
        try {
            n = (int) (Long.parseLong(id, 16) % 900L) + 100;
        } catch (RuntimeException ex) {
            n = (id.hashCode() & 0x7fffffff) % 900 + 100;
        }
        return "第" + n + "舰队";
    }
}
