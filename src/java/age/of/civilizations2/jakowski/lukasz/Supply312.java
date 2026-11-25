package age.of.civilizations2.jakowski.lukasz;

/**
 * v312：补给不再看省份经济（钢铁雄心4 做法）。
 * 原来补给中心的供给 = 中心等级 × 200000 + 覆盖范围内各省“经济 × 发展度”。
 * 现在各省的本地供给都取全世界平均值（每回合重算一次），被占领的省仍按 4% 计；
 * 补给多少主要由补给中心的等级、数量和与首都的连通决定，富裕地区不再能多养兵。
 */
final class Supply312 {
    private Supply312() {}

    private static Object game;
    private static int turn = Integer.MIN_VALUE;
    private static double average = 0.0;

    /** SupplyNetwork.footprints 调用，代替 getEconomy() × getDevelopmentLevel()。 */
    static double local(Province p) {
        Game g = CFG.game;
        int t = Game_Calendar.TURN_ID;
        if (g != game || t != turn || average <= 0.0) {
            game = g;
            turn = t;
            average = worldAverage(g);
        }
        return average * GrowthRules292.supplyLocal();
    }

    static double worldAverage(Game g) {
        if (g == null) return 0.0;
        double sum = 0.0;
        long n = 0;
        int size = g.getProvincesSize();
        for (int i = 0; i < size; i++) {
            try {
                Province pr = g.getProvince(i);
                if (pr == null || pr.getSeaProvince() || pr.getWasteland() >= 0 || pr.getCivID() <= 0) continue;
                if (pr.isOccupied()) continue;
                sum += Math.max(0.0, pr.getEconomy() * (double) pr.getDevelopmentLevel());
                n++;
            } catch (RuntimeException ex) {
                // 跳过异常省份
            }
        }
        return n == 0 ? 0.0 : sum / n;
    }
}
