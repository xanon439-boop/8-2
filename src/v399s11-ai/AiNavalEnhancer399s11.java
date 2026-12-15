package age.of.civilizations2.jakowski.lukasz;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

@SuppressWarnings({"rawtypes", "unchecked"})
public final class AiNavalEnhancer399s11 {
    private AiNavalEnhancer399s11() {}

    public static double landingControl(int civId, int zoneId) {
        AiWarfareConfig399s11.ensureLoaded();
        boolean allow = AiWarfareConfig399s11.navalEnabled
                && AiWarfareConfig399s11.allowUncontestedSea(civId);
        return NavalRules.fleetControl(civId, zoneId, !allow);
    }

    public static boolean hasLandingControl(double control) {
        return !Double.isNaN(control) && control >= minLandingControlThreshold();
    }

    public static double minLandingControlThreshold() {
        AiWarfareConfig399s11.ensureLoaded();
        return AiWarfareConfig399s11.navalEnabled ? AiWarfareConfig399s11.minLandingControl : 0.5;
    }

    public static double minLandingControlForCiv(int civId) {
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.navalEnabled || (AiWarfareConfig399s11.uncontestedSeaForAiOnly
                && AiWarfareConfig399s11.isHumanCiv(civId))) return 0.5;
        return AiWarfareConfig399s11.minLandingControl;
    }

    public static boolean hasLandingControlForCiv(int civId, double control) {
        return !Double.isNaN(control) && control >= minLandingControlForCiv(civId);
    }

    public static long beachRequiredStrength(int divCount, long defStr) {
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.navalEnabled) return (divCount == 1 ? 3L : 2L) * defStr;
        if (defStr <= 0L) return 0L;
        double mult = divCount <= 1 ? AiWarfareConfig399s11.singleDivOdds : AiWarfareConfig399s11.multiDivOdds;
        return Math.max(1L, Math.round(defStr * mult));
    }

    public static int maxLandingPlans(int transports) {
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.navalEnabled) return 2 + Math.min(3, transports / 60);
        int t = Math.max(0, transports);
        return AiWarfareConfig399s11.baseMaxPlans + Math.min(AiWarfareConfig399s11.extraMaxPlans,
                t / AiWarfareConfig399s11.transportsPerExtraPlan);
    }

    public static long beachScore(Province beach, int distanceCost, long capacity, long demand) {
        if (beach == null) return Long.MIN_VALUE / 4L;
        AiWarfareConfig399s11.ensureLoaded();
        int neighbors = 0;
        for (int i = 0; i < beach.getNeighboringProvincesSize(); i++) {
            Province n = FrontlineRules.province(beach.getNeighboringProvinces(i));
            if (HubSupply.land(n) && n.getCivID() == beach.getCivID()) neighbors++;
        }
        if (!AiWarfareConfig399s11.navalEnabled) {
            return 180L * Math.max(0, beach.getLevelOfPort()) + 220L * beach.getLevelOfSupply()
                    + (beach.getIsCapital() ? 400L : 0L) + 35L * neighbors - 18L * distanceCost
                    - 250L * demand / Math.max(1L, capacity) - 90L * Math.max(0, beach.getLevelOfFort());
        }
        return (long) AiWarfareConfig399s11.portWeight * Math.max(0, beach.getLevelOfPort())
                + (long) AiWarfareConfig399s11.supplyWeight * Math.max(0, beach.getLevelOfSupply())
                + (beach.getIsCapital() ? AiWarfareConfig399s11.navalCapitalBonus : 0L)
                + (long) AiWarfareConfig399s11.neighborBonus * neighbors
                + (demand <= 0L ? AiWarfareConfig399s11.emptyBeachBonus : 0L)
                - (long) AiWarfareConfig399s11.distancePenalty * Math.max(0, distanceCost)
                - AiWarfareConfig399s11.defensePenalty * Math.max(0L, demand) / Math.max(1L, capacity)
                - (long) AiWarfareConfig399s11.fortPenalty * Math.max(0, beach.getLevelOfFort());
    }

    private static void addZone(HashSet<Integer> zones, int provinceId) {
        int zoneId = NavalRules.zoneOf(provinceId);
        if (zoneId >= 0) zones.add(zoneId);
    }

    private static double escortBonus(int civId, int zoneId) {
        double bonus = AiWarfareConfig399s11.landingEscortScoreBonus;
        if (NavalRules.landingControl(civId, zoneId) < minLandingControlThreshold()) bonus *= 1.5;
        return bonus;
    }

    private static final class TargetComparator implements Comparator {
        public int compare(Object left, Object right) {
            AiCoastalSortie$Target a = (AiCoastalSortie$Target) left;
            AiCoastalSortie$Target b = (AiCoastalSortie$Target) right;
            if (a == null || a.zone == null) return b == null || b.zone == null ? 0 : 1;
            if (b == null || b.zone == null) return -1;
            int order = Double.compare(b.score, a.score);
            return order != 0 ? order : Integer.compare(a.zone.id, b.zone.id);
        }
    }

    private static final TargetComparator TARGET_ORDER = new TargetComparator();

    public static void dispatchCoastalSorties(int civId, NavalRules$SavedState state, List targets,
                                             boolean useRaidPressure) {
        if (targets == null) return;
        AiWarfareConfig399s11.ensureLoaded();
        HashSet<Integer> neededZones = new HashSet<Integer>();
        if (AiWarfareConfig399s11.navalEnabled && !AiWarfareConfig399s11.isHumanCiv(civId)) {
            DivisionModel$State ds = DivisionRuntime.state(civId);
            if (ds != null && ds.battlePlans != null) {
                for (Object obj : ds.battlePlans) {
                    BattlePlans$Plan plan = (BattlePlans$Plan) obj;
                    if (plan == null || !plan.marine || !(plan.enabled || plan.launched)) continue;
                    if (plan.seaRoute != null) {
                        for (Object id : plan.seaRoute) {
                            if (id != null) addZone(neededZones, (Integer) id);
                        }
                    }
                    int b = MaritimePlans.beach(plan);
                    if (b >= 0) addZone(neededZones, b);
                    if (plan.goals == null || plan.goals.isEmpty() || plan.goals.get(0) == null) continue;
                    Province goal = FrontlineRules.province((Integer) plan.goals.get(0));
                    if (goal == null) continue;
                    for (int i = 0; i < goal.getNeighboringProvincesSize(); i++) {
                        int nbId = goal.getNeighboringProvinces(i);
                        Province p = FrontlineRules.province(nbId);
                        if (p != null && p.getSeaProvince()) addZone(neededZones, nbId);
                    }
                }
            }
        }
        if (!neededZones.isEmpty()) {
            HashSet<Integer> seenZones = new HashSet<Integer>();
            for (int i = 0; i < targets.size(); i++) {
                AiCoastalSortie$Target t = (AiCoastalSortie$Target) targets.get(i);
                if (t == null || t.zone == null) continue;
                seenZones.add(t.zone.id);
                if (neededZones.contains(t.zone.id)) {
                    targets.set(i, new AiCoastalSortie$Target(t.zone, t.score + escortBonus(civId, t.zone.id)));
                }
            }
            List zones = NavalRules.allZones();
            if (zones != null) {
                for (Object obj : zones) {
                    NavalRules$SeaZone z = (NavalRules$SeaZone) obj;
                    if (z != null && neededZones.contains(z.id) && seenZones.add(z.id)) {
                        targets.add(new AiCoastalSortie$Target(z, escortBonus(civId, z.id)));
                    }
                }
            }
        }
        Collections.sort(targets, TARGET_ORDER);
        int maxSorties = AiWarfareConfig399s11.navalEnabled && !neededZones.isEmpty()
                ? AiWarfareConfig399s11.maxEscortSortiesPerTurn : 1;
        int sent = 0;
        for (Object obj : targets) {
            AiCoastalSortie$Target t = (AiCoastalSortie$Target) obj;
            if (t != null && t.zone != null && AiCoastalSortie.sail(civId, state, t.zone, useRaidPressure)) {
                if (neededZones.contains(t.zone.id)) {
                    NavalWarfare399s14.recordEscortOrder(civId, t.zone.id);
                }
                if (++sent >= maxSorties) return;
            }
        }
    }
}
