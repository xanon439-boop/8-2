package age.of.civilizations2.jakowski.lukasz;

/**
 * v296：附庸自治度（参考钢铁雄心4），沿用原版存档里的“独立倾向”（0~100）作为自治度。
 * 原版独立倾向随机变动且没有后果；现在每回合按实力对比变化：
 *  附庸工业相对宗主越强，自治度上升越快；宗主越强大，自治度越往下压；
 *  附庸与宗主同时处于战争中，并肩作战使自治度下降；宗主投降进度过半，自治度上升。
 * 自治度达到 100 且宗主不在战争中，附庸和平独立（与编辑器“解除附庸”相同的处理）。
 * 等级：0~20 整合附庸，20~40 傀儡，40~60 保护国，60~80 自治领，80~100 准独立。
 */
final class Autonomy292 {
    private Autonomy292() {}

    private static int game;
    private static int[] doneTurn = new int[0];

    /** 纯计算：每回合自治度变化。 */
    static double delta(double vassalFactories, double overlordFactories, boolean bothAtWar, double overlordCapitulation) {
        double vf = Math.max(0.0, vassalFactories);
        double of = Math.max(0.0, overlordFactories);
        double d = 0.25;
        d += 1.5 * Math.min(1.0, 2.0 * vf / Math.max(1.0, of));
        d -= 0.8 * Math.min(1.0, of / Math.max(1.0, 5.0 * vf));
        if (bothAtWar) d -= 0.5;
        if (overlordCapitulation > 0.5) d += 1.0;
        return d;
    }

    static String tier(double autonomy) {
        if (autonomy < 20) return "整合附庸";
        if (autonomy < 40) return "傀儡";
        if (autonomy < 60) return "保护国";
        if (autonomy < 80) return "自治领";
        return "准独立";
    }

    private static boolean once(int civ) {
        int g = System.identityHashCode(CFG.game);
        int turn = Game_Calendar.currentTurn();
        if (g != game) {
            game = g;
            doneTurn = new int[0];
        }
        if (civ >= doneTurn.length) {
            int[] n = new int[civ + 16];
            System.arraycopy(doneTurn, 0, n, 0, doneTurn.length);
            doneTurn = n;
        }
        if (doneTurn[civ] == turn) return false;
        doneTurn[civ] = turn;
        return true;
    }

    /** 每回合结算前对每个国家调用一次；只处理附庸。 */
    static void update(int civ) {
        Game g = CFG.game;
        if (g == null || civ <= 0) return;
        Civilization v = g.getCiv(civ);
        if (v == null || v.getNumOfProvinces() <= 0) return;
        int lord = v.getPuppetOfCivID();
        if (lord == civ || lord <= 0) return;
        if (!once(civ)) return;
        Civilization o = g.getCiv(lord);
        if (o == null || o.getNumOfProvinces() <= 0) return;
        double vf = IndustryRules.factories(civ, false) + IndustryRules.factories(civ, true);
        double of = IndustryRules.factories(lord, false) + IndustryRules.factories(lord, true);
        double cap = 0.0;
        try {
            cap = WarDiplomacyRules.capitulationProgress(lord);
        } catch (RuntimeException ex) {
            cap = 0.0;
        }
        boolean bothAtWar = v.isAtWar() && o.isAtWar();
        float before = v.getVassalLiberityDesire();
        float after = (float) Math.max(0.0, Math.min(100.0, before + delta(vf, of, bothAtWar, cap)));
        if (after >= 100.0f && o.isAtWar()) after = 99.9f;
        v.setVassalLiberityDesire(after);
        if (before < 80.0f && after >= 80.0f) log(v.getCivName() + " 对 " + o.getCivName() + " 的自治度达到 80，已成为准独立附庸");
        if (after >= 100.0f) {
            g.ressetVassal_CivID(civ);
            v.setVassalLiberityDesire(0.0f);
            log(v.getCivName() + " 自治度达到 100，和平脱离 " + o.getCivName() + " 独立");
        }
    }

    private static void log(String s) {
        try {
            SystemEvents.log(s);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }
}
