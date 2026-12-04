package age.of.civilizations2.jakowski.lukasz;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class PeaceTreatyTerms399s4 implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final int DMZ_TURNS = 30;
    private static final double EQUIPMENT_SHARE = 0.30;

    private final Set<Integer> manualDmz;
    private final List<EquipmentReparations> equipment = new ArrayList<>();
    private boolean committed;

    private PeaceTreatyTerms399s4(Set<Integer> manualDmz, List<PeaceTreaty_Demands> demands) {
        this.manualDmz = manualDmz;
        Set<Integer> participants = new HashSet<>();
        for (PeaceTreaty_Demands demand : demands) participants.add(demand.iCivID);
        for (PeaceTreaty_Demands demand : demands) {
            int from = demand.iCivID;
            int to = demand.iPaysWarReparationsToCivID;
            if (from != to && participants.contains(to) && FrontlineRules.valid(from) && FrontlineRules.valid(to)) {
                equipment.add(new EquipmentReparations(from, to));
            }
        }
    }

    static PeaceTreatyTerms399s4 capture(PeaceTreaty_GameData treaty, PeaceTreaty_Data view) {
        Set<Integer> manualDmz = new HashSet<>();
        if (view != null && view.peaceTreatyGameData == treaty) {
            manualDmz.addAll(WarDiplomacyRules.conference(view).manualDmz);
        }
        List<PeaceTreaty_Demands> demands = new ArrayList<>(treaty.lCivsDemands_Aggressors);
        demands.addAll(treaty.lCivsDemands_Defenders);
        return new PeaceTreatyTerms399s4(manualDmz, demands);
    }

    static void finish(Game game, PeaceTreaty_GameData_MessageData proposal, PeaceTreatyTerms399s4 terms) {
        if (!game.lPeaceTreaties.remove(proposal)) return;
        PeaceTreaty_GameData treaty = proposal.peaceTreaty_GameData;
        if (terms == null) terms = capture(treaty, null);
        if (terms.committed) return;
        terms.committed = true;
        try {
            for (EquipmentReparations payment : terms.equipment) payment.apply();
        } finally {
            try {
                applyDmz(treaty, terms);
            } finally {
                WarDiplomacyRules.syncPersistence();
            }
        }
    }

    static void applyDmz(PeaceTreaty_GameData treaty, PeaceTreatyTerms399s4 terms) {
        if (treaty == null || CFG.game == null) return;
        if (terms != null && !terms.manualDmz.isEmpty()) {
            int expires = Game_Calendar.TURN_ID + DMZ_TURNS;
            for (int id : terms.manualDmz) {
                Province province = FrontlineRules.province(id);
                if (province != null && !province.getSeaProvince()) WarDiplomacyRules.setDmz(id, expires);
            }
            return;
        }
        List<PeaceTreaty_Demands> aggressors = treaty.lCivsDemands_Aggressors;
        List<PeaceTreaty_Demands> defenders = treaty.lCivsDemands_Defenders;
        boolean aggressorsWon = totalScore(aggressors) >= totalScore(defenders);
        int winner = 0;
        int highestScore = -1;
        for (PeaceTreaty_Demands demand : aggressorsWon ? aggressors : defenders) {
            if (demand.iTotalNumOfVicotryPoints > highestScore) {
                highestScore = demand.iTotalNumOfVicotryPoints;
                winner = demand.iCivID;
            }
        }
        if (winner <= 0) return;
        for (PeaceTreaty_Demands demand : aggressorsWon ? defenders : aggressors) {
            WarDiplomacyRules.markPostPeaceDmz(demand.iCivID, winner, DMZ_TURNS);
        }
    }

    private static long totalScore(List<PeaceTreaty_Demands> demands) {
        long total = 0;
        for (PeaceTreaty_Demands demand : demands) total += demand.iTotalNumOfVicotryPoints;
        return total;
    }

    private static final class EquipmentReparations implements Serializable {
        private static final long serialVersionUID = 1L;

        private final int from;
        private final int to;
        private final double[] amounts = new double[Equipment.N];

        private EquipmentReparations(int from, int to) {
            this.from = from;
            this.to = to;
            for (int kind = 0; kind < amounts.length; kind++) {
                amounts[kind] = Equipment.stock(from, kind) * EQUIPMENT_SHARE;
            }
        }

        private void apply() {
            if (!FrontlineRules.valid(from) || !FrontlineRules.valid(to)) return;
            double transferred = 0.0;
            for (int kind = 0; kind < amounts.length; kind++) {
                double taken = Equipment.take(from, kind, amounts[kind]);
                Equipment.add(to, kind, taken);
                transferred += taken;
            }
            IndustryRules.country(to).lastCaptured += transferred;
        }
    }
}
