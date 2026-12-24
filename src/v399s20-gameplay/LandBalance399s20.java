package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/** Keep ordinary land forecasts and the opening exchange on the same rules. */
public final class LandBalance399s20 {
    private LandBalance399s20() {}

    private static boolean landSource(DivisionCombat$Force f, int target) {
        DivisionModel$Division d = f.d;
        return d.province != target && d.ferryCoast == 0 && d.staged180 == 0L
                && d.stagingRoute180 == 0L && d.retreatLanding == 0L
                && LandingCombat.land(d.province);
    }

    private static boolean enabled(int target) {
        WarfareNavalConfig399s14.ensureLoaded();
        return WarfareNavalConfig399s14.landEnabled && LandingCombat.land(target);
    }

    public static boolean ordinary(List<DivisionCombat$Force> attackers, int target) {
        if (!enabled(target) || attackers.isEmpty()) return false;
        for (int i = 0; i < attackers.size(); i++) {
            if (!landSource(attackers.get(i), target)) return false;
        }
        return true;
    }

    public static boolean aiEnabled(List<DivisionCombat$Force> attackers, int target) {
        AiWarfareConfig399s11.ensureLoaded();
        return AiWarfareConfig399s11.landEnabled && ordinary(attackers, target);
    }

    // Called only by the two forecasts. Daily398t already scales each defender hit.
    public static double predicted(double raw, boolean ordinary) {
        return ordinary ? LandWarfare399s14.scaleDefenderOrgPressure(raw, true) : raw;
    }

    private static double fraction(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static boolean hasDefense(List<DivisionCombat$Force> defenders, int target) {
        for (int i = 0; i < defenders.size(); i++) {
            if (BattleAssessment.fighting(defenders.get(i).d, false, target)) return true;
        }
        return false;
    }

    /** Runs once on a fresh widthEstimate, before tactical modifiers and daily hits. */
    public static void adjust(DivisionCombat$CombatEstimate estimate, List<DivisionCombat$Force> attackers,
                              List<DivisionCombat$Force> defenders, int target) {
        // Window on the raw ratio, before the configurable s14 defender multiplier.
        double ratio = estimate.dPressure / estimate.aPressure;
        if (!(ratio > 0.45 && ratio < 1.15) || !enabled(target) || !hasDefense(defenders, target)) return;

        double men = 0.0;
        double organization = 0.0;
        double preparation = 0.0;
        int first = -1;
        int previous = -1;
        boolean multiple = false;
        for (int i = 0; i < attackers.size(); i++) {
            DivisionCombat$Force f = attackers.get(i);
            DivisionModel$Division d = f.d;
            if (!landSource(f, target) || d.supplyShortage > 0 || d.men <= 0 || !(d.stability > 0.0)) return;
            if (d.province != previous) {
                if (!SupplyRules.isSupplied(FrontlineRules.province(d.province))) return;
                if (first < 0) first = d.province;
                else if (first != d.province) multiple = true;
                previous = d.province;
            }
            men += d.men;
            organization += d.men * BattleAssessment.org(d);
            if (d.planning > 0.0 && Army398t.usesPlan(f, target)) {
                preparation += d.men * Math.min(30.0, d.planning);
            }
        }
        if (men <= 0.0 || !(organization > men * 0.60)) return;
        double relief = 0.06 * preparation / (30.0 * men);
        // Count only effective directions in the front that actually entered combat.
        if (multiple && CombatWidth.directions(attackers, target) >= 2) relief += 0.03;
        if (relief <= 0.0) return;

        double window = fraction(Math.min((ratio - 0.45) / 0.20, (1.15 - ratio) / 0.30));
        double readiness = fraction((organization / men - 0.60) / 0.25);
        estimate.aPressure *= 1.0 - window * readiness * Math.min(0.09, relief);
    }
}
