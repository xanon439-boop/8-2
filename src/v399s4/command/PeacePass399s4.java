package age.of.civilizations2.jakowski.lukasz;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

final class PeacePass399s4 {
    private static final int LIMIT_REACHED = -1;
    private static final int UNAVAILABLE = -2;

    private PeacePass399s4() {}

    @SuppressWarnings("unchecked")
    static int passTurn(PeaceTreaty_Data view, int civ) {
        if (view == null || view.peaceTreatyGameData == null) return UNAVAILABLE;
        PeaceTreaty_Demands demand = WarDiplomacyRules.findDemands(view, civ);
        if (demand == null) return UNAVAILABLE;
        Map<Integer, Integer> counts = (Map<Integer, Integer>) WarDiplomacyRules.PASS_COUNTS.get(view);
        if (counts == null) {
            counts = new HashMap<>();
            WarDiplomacyRules.PASS_COUNTS.put(view, counts);
        }
        Integer count = counts.get(civ);
        int used = count == null ? 0 : count;
        if (used >= WarDiplomacyRules.peaceMaxPasses) return LIMIT_REACHED;
        counts.put(civ, used + 1);
        int gain = (int) Math.round(Math.max(0, demand.iTotalNumOfVicotryPoints) * WarDiplomacyRules.peacePassBonusPct);
        demand.iVictoryPointsLeft += gain;
        return gain;
    }

    static String buttonText() {
        String percent = BigDecimal.valueOf(WarDiplomacyRules.peacePassBonusPct)
                .movePointRight(2).stripTrailingZeros().toPlainString();
        return "跳过+" + percent + "%";
    }

    static String blockedText(int result) {
        if (result == LIMIT_REACHED) return "本场和会已达最大跳过次数（" + WarDiplomacyRules.peaceMaxPasses + "次）";
        return "本轮无法跳过";
    }
}
