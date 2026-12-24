package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.CombatNightConfig399s12.*;
import java.util.ArrayList;
import java.util.List;

public final class BreakthroughCombat399s12 {
    private BreakthroughCombat399s12() {}

    private static float overload(int provinceId, boolean supplied, float shortage) {
        long cap = SupplyRules.localCapacity(provinceId);
        long troops = SupplyRules.localTroops(provinceId);
        if (cap > 0L && troops > cap) {
            return Math.max(0f, Math.min(1f, 1f - (float) cap / (float) troops));
        }
        if (cap <= 0L && troops <= 0L) return 0f;
        if (supplied) shortage = SupplyNetwork.shortageFraction(provinceId);
        return shortage > 0f ? Math.min(1f, shortage) : 0f;
    }

    public static float sharedSupplyLoss(int provinceId) {
        ensureLoaded();
        Province p = FrontlineRules.province(provinceId);
        if (p == null || p.getSeaProvince() || p.getCivID() <= 0) return 0f;
        boolean supplied = SupplyRules.isSupplied(p);
        int oosTurns = p.getIsNotSuppliedForXTurns();
        if (!combatEnabled) {
            return CombatSupply.penalty(supplied, oosTurns);
        }

        float sh = supplied ? 0f : SupplyNetwork.shortageFraction(provinceId);
        float overloadQ = overload(provinceId, supplied, sh);
        float overloadPen = Math.min(supplyOverloadMaxPenalty, supplyOverloadWeight * overloadQ);
        float oosPen = 0f;
        if (!supplied) {
            if (Float.isNaN(sh) || sh < oosMinShortageFloor) sh = oosMinShortageFloor;
            sh = Math.min(1f, sh);
            float rawOos = Math.min(oosMaxPenalty,
                    oosBasePenalty + oosPerTurnPenalty * Math.max(0, oosTurns));
            oosPen = rawOos * sh;
        }
        float loss = Math.max(overloadPen, oosPen) + 0.25f * Math.min(overloadPen, oosPen);
        return Math.max(0f, Math.min(combinedSupplyMaxLoss, loss));
    }

    public static float planningSupplyLoss(int provinceId) {
        ensureLoaded();
        if (combatEnabled) return sharedSupplyLoss(provinceId);
        Province p = FrontlineRules.province(provinceId);
        if (p == null || p.getSeaProvince() || p.getCivID() <= 0) return 0f;
        boolean supplied = SupplyRules.isSupplied(p);
        int oosTurns = p.getIsNotSuppliedForXTurns();
        return CombatSupply.planningPenalty(supplied, oosTurns)
                * SupplyNetwork.shortageFraction(provinceId);
    }

    public static double attackFactor(double width, double limit) {
        ensureLoaded();
        double denom = Math.max(1.0, Double.isFinite(limit) ? limit : 1.0);
        double ratio = Double.isFinite(width) && width > 0.0 ? width / denom : 0.0;
        if (!combatEnabled) return Math.max(0.25, 1.0 - Math.max(0.0, ratio - 1.05));
        return Math.max(overwidthFloor, 1.0 - overwidthSlope * Math.max(0.0, ratio - overwidthGraceRatio));
    }

    public static double stabilityShockFactor(double orgRatio) {
        ensureLoaded();
        double o = Double.isFinite(orgRatio) ? Math.max(0.0, Math.min(1.0, orgRatio)) : 0.0;
        if (!combatEnabled) return 0.75 + 0.25 * o;
        double fl = stabilityShockFloor;
        return fl + (1.0 - fl) * o;
    }

    private static boolean isForceReady(DivisionCombat$Force f) {
        return f != null && f.d != null && Daily398t.ready(f);
    }

    @SuppressWarnings("rawtypes")
    public static List fillFront(List front, List all, int width) {
        ensureLoaded();
        ArrayList<DivisionCombat$Force> out = new ArrayList<DivisionCombat$Force>();
        double used = 0.0;
        for (int i = 0; front != null && i < front.size(); i++) {
            DivisionCombat$Force f = (DivisionCombat$Force) front.get(i);
            if (!isForceReady(f)) continue;
            out.add(f);
            used += CombatWidth.unit(f.d);
        }
        // Daily398t seeds both fronts before day one and reuses each day's result.
        boolean midBattle = front != null && !front.isEmpty();
        int added = 0;
        for (int i = 0; all != null && i < all.size(); i++) {
            DivisionCombat$Force f = (DivisionCombat$Force) all.get(i);
            if (!isForceReady(f) || out.contains(f)) continue;
            double w = CombatWidth.unit(f.d);
            if (used + w > width + 1.0E-7) continue;
            if (combatEnabled && reserveReinforceEnabled && midBattle) {
                double o = f.d.stability / Math.max(1.0, f.d.cap());
                if (o < reserveMinStabilityRatio) continue;
                int id = f.d.province;
                Province p = FrontlineRules.province(id);
                boolean congested = p == null || !SupplyRules.isSupplied(p)
                        || overload(id, true, 0f) >= reserveOverloadThreshold;
                int dayCap = congested ? reserveMaxPerDayOverloaded : reserveMaxPerDayNormal;
                if (added >= dayCap) continue;
            }
            out.add(f);
            used += w;
            added++;
        }
        if (out.isEmpty() && all != null) {
            for (int i = 0; i < all.size(); i++) {
                DivisionCombat$Force f = (DivisionCombat$Force) all.get(i);
                if (isForceReady(f)) {
                    out.add(f);
                    break;
                }
            }
        }
        return out;
    }

    public static int aiRecruitTurnCap(int civId) {
        ensureLoaded();
        if (!combatEnabled || !aiRecruitEnabled) return 100;
        DivisionModel$State state = DivisionRuntime.state(civId);
        int activeDivs = 0;
        double gear = 0.0;
        for (int i = 0; i < state.divisions.size(); i++) {
            DivisionModel$Division d = (DivisionModel$Division) state.divisions.get(i);
            if (d == null || d.men <= 0) continue;
            activeDivs++;
            gear += Math.max(0.0, Math.min(1.0, d.gear));
        }
        double avgGear = activeDivs == 0 ? 0.0 : gear / activeDivs;
        boolean atWar = CFG.game != null && civId > 0 && civId < CFG.game.getCivsSize()
                && CFG.game.getCiv(civId) != null && CFG.game.getCiv(civId).isAtWar();
        if (atWar && activeDivs < aiRecruitEmergencyMinDivs) return aiRecruitEmergencyCap;
        if (activeDivs >= aiRecruitMinDivsBeforePause && avgGear < aiRecruitPauseEquipRatio) return 0;
        return atWar ? aiRecruitWarCap : aiRecruitPeaceCap;
    }
}