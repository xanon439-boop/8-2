package age.of.civilizations2.jakowski.lukasz;

/**
 * v329：电脑行为修正。
 *  1. 海军：空闲船坞按舰队规模分配舰种（原来只造驱逐舰和潜艇）。
 *  2. 宣战：比较对方整个阵营（盟友、宗主国）的实力，不再攻打比自己强的阵营。
 *  3. 征兵：给补员留人力，不把可用人力招到 0。
 */
final class Ai329 {
    private Ai329() {}

    // ------------------------------------------------------------------ 海军舰种

    /** 驱逐舰、巡洋舰、战列舰、潜艇的目标占比（按船坞总数分档）。 */
    private static double[] mix(int docks) {
        if (docks < 6) return new double[] {0.6, 0.0, 0.0, 0.4};
        if (docks < 15) return new double[] {0.4, 0.3, 0.0, 0.3};
        return new double[] {0.3, 0.3, 0.2, 0.2};
    }

    /** NavalRules.aiManage：把空闲船坞分给最缺的舰种。 */
    static void naval(int civ, NavalRules$SavedState s) {
        try {
            if (s == null || s.lines == null || s.lines.length < 4 || s.dockyards <= 0) return;
            int free = s.dockyards - NavalRules.usedDockyards(s);
            if (free <= 0) return;
            double[] w = mix(s.dockyards);
            int warships = 0;
            for (int k = 0; k < 4; k++) warships += Math.max(0, s.lines[k]);
            int total = warships + free;
            for (int n = 0; n < free; n++) {
                int best = 0;
                double gap = -1e9;
                for (int k = 0; k < 4; k++) {
                    if (w[k] <= 0) continue;
                    double g = w[k] * total - Math.max(0, s.lines[k]);
                    if (g > gap) { gap = g; best = k; }
                }
                s.lines[best]++;
            }
        } catch (RuntimeException ex) {
            // 分配失败时保持原样
        }
    }

    // ------------------------------------------------------------------ 宣战实力

    /** 目标国 + 盟友 + 宗主国（及宗主国盟友）的实力总和。 */
    static int coalition(int target) {
        try {
            Game g = CFG.game;
            if (g == null || target <= 0) return WarDiplomacyRules.countryStrength(target);
            int over = target;
            try {
                int p = g.getCiv(target).getPuppetOfCivID();
                if (p > 0 && p != target) over = p;
            } catch (RuntimeException ex) {
                over = target;
            }
            int n = g.getCivsSize();
            long sum = 0;
            for (int i = 1; i < n; i++) {
                boolean in = i == target || i == over;
                if (!in) {
                    try {
                        in = g.isAlly(target, i) || (over != target && g.isAlly(over, i));
                    } catch (RuntimeException ex) {
                        in = false;
                    }
                }
                if (in) sum += Math.max(0, WarDiplomacyRules.countryStrength(i));
            }
            return (int) Math.min(Integer.MAX_VALUE, sum);
        } catch (RuntimeException ex) {
            return WarDiplomacyRules.countryStrength(target);
        }
    }

    /** 原版电脑决定宣战时：至少要和对方整个阵营一样强。 */
    static boolean strongEnough(int civ, int target) {
        try {
            return WarDiplomacyRules.countryStrength(civ) >= coalition(target);
        } catch (RuntimeException ex) {
            return true;
        }
    }

    // ------------------------------------------------------------------ 征兵

    /** DivisionAi.count：扣除补员预留后的可招人力。 */
    static long manpower(int civ) {
        try {
            Civilization c = CFG.game.getCiv(civ);
            long avail = Math.max(0, ManpowerSupport.available(c));
            long shortfall = 0;
            if (DivisionRuntime.active(civ)) {
                DivisionModel$State st = DivisionRuntime.state(civ);
                if (st != null && st.divisions != null) {
                    for (Object o : st.divisions) {
                        DivisionModel$Division d = (DivisionModel$Division) o;
                        if (d == null || d.template == null) continue;
                        shortfall += Math.max(0, d.template.manpower() - d.men);
                    }
                }
            }
            long reserve = Math.min(avail / 2, Math.max(avail / 5, shortfall));
            return Math.max(0, avail - reserve);
        } catch (RuntimeException ex) {
            try {
                return ManpowerSupport.available(CFG.game.getCiv(civ));
            } catch (RuntimeException e2) {
                return 0;
            }
        }
    }
}
