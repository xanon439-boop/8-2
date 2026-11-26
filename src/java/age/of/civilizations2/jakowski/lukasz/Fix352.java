package age.of.civilizations2.jakowski.lukasz;

/**
 * v352：驻军需要人数统一口径；师信息只读查询。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Fix352 {
    private Fix352() {}

    /**
     * 与 GarrisonFix.reinforce 用同一个效率系数：
     * 还没有驻军时按当前选定编制；已有驻军时按该省现有驻军的装备与效率（换装过程中逐步过渡）。
     */
    static int need(Province p, int civ) {
        int base = Occ340.base(p, civ);
        double s = scale(p, civ);
        if (!(s > 0) || Double.isNaN(s)) s = 1.0;
        return (int) Math.ceil(base / s);
    }

    private static double scale(Province p, int civ) {
        Save_Provinces_GameData d = p == null ? null : p.saveProvinceData;
        double selected = Garrison348.scale(civ);
        if (d == null || d.occGarrison341 <= 0 || d.garrisonKit348 == null) return selected;
        double[] kit = d.garrisonKit348;
        if (kit.length > Equipment.SUPPLY) return kit[Equipment.SUPPLY];
        return GarrisonFix.scale(d, civ, GarrisonFix.target(civ), selected);
    }

    /** 师信息里的步兵装备行：别国没有工业数据时不显示，也不新建。 */
    static String detail(int civ, DivisionModel$Division d) {
        if (civ <= 0 || Dip345.peek(civ) == null) return "";
        return Rifles350.detail(civ, d);
    }

    /**
     * 占领省直接从占领国 A 转到 B（两国不在交战，如移交给盟友）时，先把 A 的驻军退还给 A；
     * 交战中被夺走的仍按原规则损失。之后照常结算该省。
     */
    static void province(Game g, int id, java.util.Map a, java.util.Map b, java.util.Map c, int field) {
        try {
            handover(g, id);
        } catch (RuntimeException ex) {
            // 退还失败不影响正常结算
        }
        Rifles350.province(g, id, a, b, c, field);
    }

    private static void handover(Game g, int id) {
        final Province p = g.getProvince(id);
        if (p == null || p.getSeaProvince()) return;
        final Save_Provinces_GameData d = p.saveProvinceData;
        if (d == null) return;
        final int from = d.occOwner340;
        int to = p.getCivID();
        if (from <= 0 || from == to || d.occGarrison341 <= 0 || !Occ340.occupied(p)) return;
        Civilization old = g.getCiv(from);
        if (old == null || old.getNumOfProvinces() <= 0) return;
        if (to > 0 && g.getCivsAtWar(from, to)) return;
        Rifles350.transaction(from, d, false, true, new Runnable() {
            public void run() {
                Occ340.refund(from, d.occGarrison341, Garrison348.stored(d));
                d.occGarrison341 = 0;
            }
        });
    }
}
