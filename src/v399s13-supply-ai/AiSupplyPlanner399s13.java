package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class AiSupplyPlanner399s13 {
    private AiSupplyPlanner399s13() {}

    public static int minKeepDivs(int civId, int provId, AiLineCoverage290$Sector sector) {
        AiSupplyConfig399s13.ensureLoaded();
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.frontlineEnabled) return 1;
        return strictFloor(civId, provId, sector);
    }

    private static int strictFloor(int civId, int provId, AiLineCoverage290$Sector sector) {
        Province p = FrontlineRules.province(provId);
        boolean important = (p != null && (p.getIsCapital() || p.getLevelOfPort() > 0))
                || (sector != null && sector.threat >= 200.0);
        return Math.max(1, important ? AiSupplyConfig399s13.frontlineImportantMinDivs
                : AiSupplyConfig399s13.frontlineMinDivs);
    }

    public static AiLineCoverage290$Sector adjustSectorDepth(int civId, int provId,
                                                             AiLineCoverage290$Sector sector) {
        AiSupplyConfig399s13.ensureLoaded();
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.frontlineEnabled
                || sector == null) return sector;
        int floor = strictFloor(civId, provId, sector);
        if (sector.depth <= floor) return sector;

        double ratio = AiSupplyBudget399s13.projectedRatio(provId, 0L);
        float shortage = AiSupplyBudget399s13.shortage(provId);
        if (ratio < 0.0 && shortage < 0.15f) return sector;
        if (ratio >= AiSupplyConfig399s13.frontlineCapacityMult || shortage >= 0.25f) {
            long rem = AiSupplyBudget399s13.remainingCapacity(provId);
            long extra = rem / Math.max(1, AiSupplyConfig399s13.defaultDivisionTroops);
            int newDepth = floor + (int) Math.min(sector.depth - floor, Math.max(0L, extra));
            if (newDepth != sector.depth) {
                AiLineCoverage290$Sector copy =
                        new AiLineCoverage290$Sector(sector.cell, newDepth, sector.threat);
                copy.count = sector.count;
                copy.spare397n = sector.spare397n;
                return copy;
            }
        }
        return sector;
    }

    private static Civilization civilization(Game g, int civId) {
        return g != null && civId >= 0 && civId < g.getCivsSize() ? g.getCiv(civId) : null;
    }

    private static boolean enemy(int civId, Province p) {
        Game g = CFG.game;
        int owner = p == null ? -1 : p.getCivID();
        return owner > 0 && owner != civId && civilization(g, civId) != null
                && civilization(g, owner) != null && g.getCivsAtWar(civId, owner);
    }

    private static boolean bordersEnemy(int civId, Province p) {
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            if (enemy(civId, FrontlineRules.province(p.getNeighboringProvinces(i)))) return true;
        }
        return false;
    }

    private static int evacuationTarget(int civId, DivisionRuntime$World world, int prov,
                                        Province p, long troops) {
        double srcRatio = AiSupplyBudget399s13.projectedRatio(prov, 0L);
        float srcShortage = AiSupplyBudget399s13.shortage(prov);
        int best = -1;
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int nb = p.getNeighboringProvinces(i);
            Province nbP = FrontlineRules.province(nb);
            if (nbP == null || nbP.getSeaProvince() || nbP.getWasteland() >= 0) continue;
            if (enemy(civId, nbP) || !DivisionLogistics.access(world, nb)
                    || !LandMarch.landStep(world, prov, nb)) continue;

            if (AiSupplyBudget399s13.capacity(nb) <= 0L) continue;
            float nbShortage = AiSupplyBudget399s13.shortage(nb);
            if (nbShortage >= AiSupplyConfig399s13.evacuateShortageTrigger
                    || nbShortage > srcShortage) continue;
            double nbRatio = AiSupplyBudget399s13.projectedRatio(nb, troops);
            if (nbRatio > AiSupplyConfig399s13.evacuateTargetMaxRatio) continue;
            double load;
            if (srcRatio > 0.0) {
                if (nbRatio < 0.0 || srcRatio - nbRatio < AiSupplyConfig399s13.evacuateMinImprovement) continue;
                load = nbRatio;
            } else if (srcRatio < 0.0) {
                if (nbShortage + Math.max(0.15f, AiSupplyConfig399s13.evacuateMinImprovement)
                        > srcShortage) continue;
                load = nbShortage;
            } else {
                continue;
            }
            if (load < lowest && !AiSupplyBudget399s13.sameNode(prov, nb)) {
                best = nb;
                lowest = load;
            }
        }
        return best;
    }

    @SuppressWarnings("rawtypes")
    public static void evacuateOverloadedFront(int civId, Map sectors) {
        AiSupplyConfig399s13.ensureLoaded();
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.evacuateEnabled
                || sectors == null) return;
        Game g = CFG.game;
        if (civilization(g, civId) == null) return;
        DivisionModel$State st = DivisionRuntime.state(civId);
        if (st == null || st.divisions == null) return;

        Map<Integer, List<DivisionModel$Division>> groups =
                new LinkedHashMap<Integer, List<DivisionModel$Division>>();
        for (Object entry : st.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) entry;
            if (d == null || d.men <= 0 || d.moving || d.retreatTurn > 0
                    || FrontlineRules.province(d.province) == null || !BattlePlans.ready(civId, d, false)) continue;
            List<DivisionModel$Division> group = groups.get(d.province);
            if (group == null) {
                group = new ArrayList<DivisionModel$Division>();
                groups.put(d.province, group);
            }
            group.add(d);
        }

        DivisionRuntime$World world = new DivisionRuntime$World(civId);
        int countryMoved = 0;
        for (Map.Entry<Integer, List<DivisionModel$Division>> entry : groups.entrySet()) {
            if (countryMoved >= AiSupplyConfig399s13.evacuateMaxPerCountry) return;
            int prov = entry.getKey();
            if (!AiSupplyBudget399s13.isOverloadedForEvac(prov)) continue;
            Province p = FrontlineRules.province(prov);
            if (p == null) continue;
            AiLineCoverage290$Sector sec = (AiLineCoverage290$Sector) sectors.get(Integer.valueOf(prov));
            int keep = sec != null || bordersEnemy(civId, p) ? strictFloor(civId, prov, sec) : 0;
            List<DivisionModel$Division> group = entry.getValue();
            int limit = Math.min(group.size() - keep, AiSupplyConfig399s13.evacuateMaxPerProvince);
            int moved = 0;
            while (moved < limit && countryMoved < AiSupplyConfig399s13.evacuateMaxPerCountry
                    && !group.isEmpty() && AiSupplyBudget399s13.isOverloadedForEvac(prov)) {
                int pick = 0;
                for (int i = 1; i < group.size(); i++) {
                    if (group.get(i).entrenchment < group.get(pick).entrenchment) pick = i;
                }
                DivisionModel$Division d = group.remove(pick);
                long troops = AiSupplyBudget399s13.estimateDivisionTroops(d);
                int bestNb = evacuationTarget(civId, world, prov, p, troops);
                if (bestNb >= 0 && BattlePlans.issue(civId, prov, bestNb,
                        Collections.singletonList(Long.valueOf(d.id)))) {
                    AiSupplyBudget399s13.reserveMove(prov, bestNb, troops);
                    moved++;
                    countryMoved++;
                }
            }
        }
    }

    public static double evaluateAssaultTarget(int civId, int targetProv, int fromProv,
                                               double unitWidth, double bookedWidth,
                                               double potentialWidth, double baseScore) {
        if (bookedWidth <= 0.0) return baseScore;
        AiSupplyConfig399s13.ensureLoaded();
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.assaultEnabled) return baseScore;
        if (bookedWidth + unitWidth >
                Math.max(1.0, potentialWidth) * AiSupplyConfig399s13.assaultHardWidthMult) {
            return Double.NEGATIVE_INFINITY;
        }
        long extra = AiSupplyBudget399s13.sameNode(fromProv, targetProv)
                ? 0L : (long) AiSupplyConfig399s13.defaultDivisionTroops;
        double ratio = AiSupplyBudget399s13.projectedRatio(targetProv, extra);
        if (ratio > 0.0) {
            if (ratio > AiSupplyConfig399s13.assaultHardSupplyRatio) {
                return Double.NEGATIVE_INFINITY;
            }
            if (ratio > AiSupplyConfig399s13.assaultSoftSupplyRatio) {
                return baseScore - (ratio - AiSupplyConfig399s13.assaultSoftSupplyRatio)
                        * AiSupplyConfig399s13.assaultSupplyPenaltyWeight;
            }
        }
        return baseScore;
    }

    public static void recordAssaultOrder(int fromProv, int targetProv, int unitCount) {
        AiSupplyConfig399s13.ensureLoaded();
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.assaultEnabled || unitCount <= 0) return;
        AiSupplyBudget399s13.reserveMove(fromProv, targetProv,
                (long) unitCount * Math.max(1, AiSupplyConfig399s13.defaultDivisionTroops));
    }

    private static boolean recruitable(int civId, Province p) {
        return p != null && p.getCivID() == civId && !p.getSeaProvince() && p.getWasteland() < 0;
    }

    private static void addSite(int prov, LinkedHashSet<Integer> sites, Map<Integer, Integer> counts) {
        if (sites.contains(prov)) return;
        AiSupplyBudget399s13.capacity(prov);
        int node = AiSupplyBudget399s13.nodeId(prov);
        Integer count = counts.get(node);
        if (count != null && count >= 2) return;
        sites.add(prov);
        counts.put(node, count == null ? 1 : count + 1);
    }

    public static int[] expandRecruitSites(int civId, int[] baseSites) {
        AiSupplyConfig399s13.ensureLoaded();
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.recruitEnabled
                || baseSites == null || baseSites.length == 0) return baseSites;
        Game g = CFG.game;
        Civilization civ = civilization(g, civId);
        if (civ == null) return baseSites;
        int max = AiSupplyConfig399s13.recruitMaxCandidates;
        LinkedHashSet<Integer> sites = new LinkedHashSet<Integer>();
        Map<Integer, Integer> counts = new HashMap<Integer, Integer>();
        for (int prov : baseSites) {
            if (sites.size() >= max) break;
            if (recruitable(civId, FrontlineRules.province(prov))) addSite(prov, sites, counts);
        }

        List<Integer> front = new ArrayList<Integer>();
        int size = civ.getNumOfProvinces();
        for (int i = 0; i < size && sites.size() < max; i++) {
            int prov = civ.getProvinceID(i);
            Province p = FrontlineRules.province(prov);
            if (sites.contains(prov) || !recruitable(civId, p)) continue;
            if (bordersEnemy(civId, p)) front.add(prov);
            else addSite(prov, sites, counts);
        }
        for (int prov : front) {
            if (sites.size() >= max) break;
            addSite(prov, sites, counts);
        }
        int[] result = new int[sites.size()];
        int index = 0;
        for (int prov : sites) result[index++] = prov;
        return result;
    }

    public static int pickRecruitSite(int civId, int[] sites, int batchIndex) {
        AiSupplyConfig399s13.ensureLoaded();
        if (sites == null || sites.length == 0) return -1;
        boolean enabled = AiSupplyConfig399s13.enabled && AiSupplyConfig399s13.recruitEnabled;
        if (!enabled) return sites[(int) (Math.abs((long) batchIndex) % sites.length)];
        int len = sites.length;
        long val = Game_Calendar.TURN_ID * 31L + civId * 17L + batchIndex;
        int start = (int) ((val % len + len) % len);
        int best = -1;
        int fallback = -1;
        double lowest = Double.POSITIVE_INFINITY;
        double fallbackLoad = Double.POSITIVE_INFINITY;
        for (int i = 0; i < sites.length; i++) {
            int prov = sites[(int) (((long) start + i) % len)];
            if (!recruitable(civId, FrontlineRules.province(prov))) continue;
            double ratio = AiSupplyBudget399s13.projectedRatio(prov, AiSupplyConfig399s13.defaultDivisionTroops);
            if (ratio >= 0.0 && ratio < AiSupplyConfig399s13.recruitTargetRatio && ratio < lowest) {
                best = prov;
                lowest = ratio;
            }
            double load = ratio >= 0.0 ? ratio : Double.POSITIVE_INFINITY;
            if (fallback < 0 || load < fallbackLoad) {
                fallback = prov;
                fallbackLoad = load;
            }
        }
        if (best < 0) best = fallback;
        if (best >= 0) AiSupplyBudget399s13.reserveSpawn(best, AiSupplyConfig399s13.defaultDivisionTroops);
        return best;
    }

    @SuppressWarnings("rawtypes")
    public static int pickRetreatShare(int remainingArmy, List routes, int routeIndex) {
        AiSupplyConfig399s13.ensureLoaded();
        if (routes == null || routes.isEmpty()) return remainingArmy;
        if (routeIndex < 0) routeIndex = 0;
        int left = routes.size() - routeIndex;
        if (left <= 1) return remainingArmy;
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.retreatEnabled) {
            return remainingArmy / left;
        }

        double total = 0.0;
        double current = 0.0;
        for (int i = routeIndex; i < routes.size(); i++) {
            Object o = routes.get(i);
            if (!(o instanceof Integer)) continue;
            int prov = ((Integer) o).intValue();
            if (FrontlineRules.province(prov) == null) continue;
            long capacity = AiSupplyBudget399s13.capacity(prov);
            if (capacity <= 0L) continue;
            long remaining = AiSupplyBudget399s13.remainingCapacity(prov);
            double weight = remaining > 0L ? remaining / (double) capacity
                    : AiSupplyConfig399s13.retreatMinWeight
                    / Math.max(1.0, AiSupplyBudget399s13.projectedRatio(prov, 0L));
            if (i == routeIndex) current = weight;
            total += weight;
        }
        if (total <= 0.0) return remainingArmy / left;
        int share = (int) Math.round(remainingArmy * current / total);
        return Math.max(0, Math.min(remainingArmy, share));
    }
}