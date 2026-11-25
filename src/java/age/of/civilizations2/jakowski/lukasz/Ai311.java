package age.of.civilizations2.jakowski.lukasz;

/**
 * v311：电脑逻辑修正。
 * 1. 进攻点数随师数和战线长度增加（原来全国每回合最多 1~3 个进攻点）；
 * 2. 局势紧张时提前转产：世界紧张度 ≥ 50%、有接壤国家在打仗、或自己已有宣战理由；
 */
final class Ai311 {
    private Ai311() {}

    /** ArmyStrategy.build：base 为原来按准备度给的 1/2/3。 */
    static int budget(int civ, int base) {
        try {
            int b = Math.max(1, base);
            int divs = 0;
            if (DivisionRuntime.active(civ)) {
                DivisionModel$State st = DivisionRuntime.state(civ);
                if (st != null && st.divisions != null) {
                    for (Object o : st.divisions) {
                        DivisionModel$Division d = (DivisionModel$Division) o;
                        if (d != null && d.men > 0) divs++;
                    }
                }
            }
            if (divs <= 0) return b;
            int fronts = DivisionAi.fronts(civ);
            int extra = Math.min(divs / 8, Math.max(0, fronts) / 2);
            return Math.min(40, b + extra * b / 3);
        } catch (RuntimeException ex) {
            return base;
        }
    }

    // ------------------------------------------------------------------ 提前转产

    private static Object game;
    private static int turn = Integer.MIN_VALUE;
    private static boolean[] nearWar = new boolean[0];

    /** 有接壤国家正在打仗（每回合全图扫描一次）。 */
    static boolean neighborAtWar(int civ) {
        Game g = CFG.game;
        if (g == null) return false;
        int t = Game_Calendar.TURN_ID;
        if (g != game || t != turn) {
            game = g;
            turn = t;
            int n = g.getCivsSize();
            boolean[] war = new boolean[n];
            for (int i = 1; i < n; i++) {
                try {
                    Civilization c = g.getCiv(i);
                    war[i] = c != null && c.isAtWar();
                } catch (RuntimeException ex) {
                    war[i] = false;
                }
            }
            boolean[] near = new boolean[n];
            int size = g.getProvincesSize();
            for (int p = 0; p < size; p++) {
                Province pr = g.getProvince(p);
                if (pr == null || pr.getSeaProvince()) continue;
                int a = pr.getCivID();
                if (a <= 0 || a >= n || near[a]) continue;
                for (int k = 0; k < pr.getNeighboringProvincesSize(); k++) {
                    Province q = g.getProvince(pr.getNeighboringProvinces(k));
                    if (q == null) continue;
                    int b = q.getCivID();
                    if (b > 0 && b < n && b != a && war[b]) {
                        near[a] = true;
                        break;
                    }
                }
            }
            nearWar = near;
        }
        return civ > 0 && civ < nearWar.length && nearWar[civ];
    }

    static boolean threatened(int civ) {
        try {
            if (WorldTension.get() >= 50.0f) return true;
            if (neighborAtWar(civ)) return true;
            java.util.List claims = WarDiplomacyRules.claimsFrom(civ);
            return claims != null && !claims.isEmpty();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** IndustrialPlan291 的转产点：局势紧张时立即转产，否则按开战前两年半。 */
    static int armTurns(int civ, int turnsToWar, int normal) {
        if (turnsToWar > normal && threatened(civ)) return turnsToWar;
        return normal;
    }
}
