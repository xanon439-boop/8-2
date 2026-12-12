package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 和会只在创建时分配一次。战分属于参战方的有效计分国，不改写战史。 */
final class Conference399s9d {
    private Conference399s9d() {}

    static void allocate(List<PeaceTreaty_Demands> rows, War_GameData war,
                         WarDiplomacyRules.WarLedger ledger) {
        int size = rows.size();
        Map<Integer, Integer> seats = new HashMap<>();
        for (int i = 0; i < size; i++) seats.put(rows.get(i).iCivID, i);

        int[] total = new int[size];
        int[] left = new int[size];
        double[] weight = new double[size];
        Arrays.fill(weight, -1);
        int pool = 0;
        double sum = 0;
        int count = 0;
        for (int i = 0; i < size; i++) {
            PeaceTreaty_Demands row = rows.get(i);
            int civ = row.iCivID;
            int scorer = WarDiplomacyRules.effectiveScorer(war, civ);
            Integer seat = seats.get(scorer);
            // 单独谈判时，没出席的宗主不能收走附庸席位的点数。
            int recipient = seat == null ? i : seat;
            if (weight[recipient] < 0) {
                weight[recipient] = 0;
                count++;
            }
            pool += row.iTotalNumOfVicotryPoints;
            total[recipient] += row.iTotalNumOfVicotryPoints;
            left[recipient] += row.iVictoryPointsLeft;
            Double score = ledger.score.get(civ);
            if (score != null && score > 0) {
                weight[recipient] += score;
                sum += score;
            }
        }

        // 全无贡献时保留原本的总点和可用点。仅有战分却无省价值时沿用原先的 100 点。
        if (sum > 0) {
            if (pool == 0) pool = 100;
            int minimum = pool >= count ? 1 : 0;
            int extra = minimum == 1 ? pool - count : 0;
            int remaining = pool;
            for (int i = 0; i < size; i++) {
                if (weight[i] < 0) {
                    total[i] = 0;
                    continue;
                }
                double quota = extra * (weight[i] / sum);
                total[i] = minimum + (int) quota;
                remaining -= total[i];
                // 总点不足每国一分时，按贡献顺序各取一分。
                if (minimum == 1) weight[i] = quota - (int) quota;
            }
            while (remaining-- > 0) {
                int best = -1;
                for (int i = 0; i < size; i++) {
                    if (weight[i] < 0) continue;
                    if (best < 0 || weight[i] > weight[best] ||
                            (weight[i] == weight[best] && rows.get(i).iCivID < rows.get(best).iCivID)) {
                        best = i;
                    }
                }
                total[best]++;
                weight[best] = -1;
            }
            left = total;
        }
        for (int i = 0; i < size; i++) {
            rows.get(i).iTotalNumOfVicotryPoints = total[i];
            rows.get(i).iVictoryPointsLeft = left[i];
        }
    }
}
