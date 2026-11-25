package age.of.civilizations2.jakowski.lukasz;

/** v321：可配置造价、材料供应提示和按舰种科研加成。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Navy321 {
    private Navy321() {}
    private static boolean applied;

    static synchronized void applyCosts() {
        if (applied) return;
        for (int k = 0; k < 4; k++) NavalRules.SHIP_COST[k] = GrowthRules292.navalCost(k);
        applied = true;
    }

    static double power(int civ, int k) {
        double base = NavalRules.SHIP_POWER[k];
        try {
            return base * (1.0 + Research.effect(civ, 13 + k));
        } catch (RuntimeException ex) {
            return base;
        }
    }

    static String status(int civ, String text) {
        try {
            return text + " · 材料供应 " + Math.round(CampaignTrade.naval(civ) * 100.0) + "%";
        } catch (RuntimeException ex) {
            return text;
        }
    }
}
