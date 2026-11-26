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
}
