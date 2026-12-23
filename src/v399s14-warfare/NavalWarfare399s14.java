package age.of.civilizations2.jakowski.lukasz;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class NavalWarfare399s14 {
    private NavalWarfare399s14() {}

    public static boolean shouldAllowWartimeSortie(int civId) {
        WarfareNavalConfig399s14.ensureLoaded();
        return WarfareNavalConfig399s14.navalEnabled && WarfareNavalConfig399s14.fixWartimeSortie;
    }

    private static void addZone(HashSet<Integer> zones, int province) {
        if (province < 0) return;
        int zone = NavalRules.zoneOf(province);
        if (zone >= 0) zones.add(zone);
    }

    private static int approachZone(BattlePlans$Plan plan) {
        if (plan == null || plan.seaRoute == null) return -1;
        List<?> route = plan.seaRoute;
        int size = route.size();
        if (size < 2) return -1;
        Object province = route.get(size - 2);
        if (!(province instanceof Integer) || (Integer) province < 0) return -1;
        return NavalRules.zoneOf((Integer) province);
    }

    private static HashSet<Integer> landingZones(int civId, HashSet<Integer> approaches) {
        HashSet<Integer> zones = new HashSet<Integer>();
        DivisionModel$State divisions = DivisionRuntime.state(civId);
        if (divisions == null || divisions.battlePlans == null) return zones;
        for (Object entry : divisions.battlePlans) {
            if (!(entry instanceof BattlePlans$Plan)) continue;
            BattlePlans$Plan plan = (BattlePlans$Plan) entry;
            if (!plan.marine || !(plan.enabled || plan.launched)) continue;
            int approach = approachZone(plan);
            if (approach >= 0) approaches.add(approach);
            if (plan.seaRoute != null) {
                for (Object id : plan.seaRoute) {
                    if (id instanceof Integer) addZone(zones, (Integer) id);
                }
            }
            addZone(zones, MaritimePlans.beach(plan));
            if (plan.goals == null || plan.goals.isEmpty()) continue;
            Object first = plan.goals.get(0);
            if (!(first instanceof Integer) || (Integer) first < 0) continue;
            Province goal = FrontlineRules.province((Integer) first);
            if (goal == null) continue;
            for (int i = 0; i < goal.getNeighboringProvincesSize(); i++) {
                int id = goal.getNeighboringProvinces(i);
                Province neighbor = FrontlineRules.province(id);
                if (neighbor != null && neighbor.getSeaProvince()) addZone(zones, id);
            }
        }
        zones.removeAll(approaches);
        return zones;
    }

    // aiManage owns the state in p1. Never retain a mutable save across games.
    private static final ThreadLocal<NavalRules$SavedState> sortieState =
            new ThreadLocal<NavalRules$SavedState>();

    public static void coordinateLandingFleets(int civId, NavalRules$SavedState state) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || !WarfareNavalConfig399s14.fleetLandingCoordination
                || state == null || sortieState.get() != null) return;
        sortieState.set(state);
        try {
            coordinateLandingFleets(civId);
        } finally {
            sortieState.remove();
        }
    }

    private static WeakReference<Game> orderGame = new WeakReference<Game>(null);
    private static int orderTurn;
    private static final class EscortOrder extends WeakReference<NavalRules$Fleet> {
        final int expiry = Game_Calendar.TURN_ID + 12;

        final WeakReference<SeaMap$Voyage> voyage;
        final int[] path;
        final int mission, slot;

        EscortOrder(SeaMap$Voyage trip) {
            super(trip.fleet);
            voyage = new WeakReference<SeaMap$Voyage>(trip);
            path = trip.path;
            mission = trip.fleet.mission;
            slot = trip.slot;
        }
    }

    private static final HashMap<Long, EscortOrder> orders = new HashMap<Long, EscortOrder>();

    private static void refreshOrders() {
        int turn = Game_Calendar.TURN_ID;
        if (orderGame.get() != CFG.game || turn < orderTurn) {
            orders.clear();
            orderGame = new WeakReference<Game>(CFG.game);
        } else if (turn > orderTurn) {
            Iterator<EscortOrder> expiry = orders.values().iterator();
            while (expiry.hasNext()) {
                if (expiry.next().expiry < turn) expiry.remove();
            }
        }
        orderTurn = turn;
    }

    public static void recordEscortOrder(int civId, int zoneId) {
        refreshOrders();
        NavalRules$SavedState state = sortieState.get();
        if (state == null) state = NavalRules.state(civId);
        // AiCoastalSortie.sail appends one new, slotless voyage immediately before this call.
        if (state == null || state.voyages == null || state.voyages.isEmpty()) return;
        Object last = state.voyages.get(state.voyages.size() - 1);
        if (!(last instanceof SeaMap$Voyage)) return;
        SeaMap$Voyage trip = (SeaMap$Voyage) last;
        if (trip.slot < 0 && trip.fleet != null && outboundTo(trip, zoneId)) {
            orders.put(orderKey(civId, zoneId), new EscortOrder(trip));
        }
    }

    private static boolean outboundTo(SeaMap$Voyage trip, int zone) {
        if (trip.home || trip.path == null || trip.path.length == 0) return false;
        int target = trip.path[trip.path.length - 1];
        return target >= 0 && NavalRules.zoneOf(target) == zone;
    }

    private static long orderKey(int civId, int zone) {
        return ((long) civId << 32) | (zone & 0xffffffffL);
    }

    private static boolean activeOrder(int civId, int zone, NavalRules$SavedState state) {
        long key = orderKey(civId, zone);
        EscortOrder order = orders.get(key);
        if (order == null) return false;
        NavalRules$Fleet expected = order.get();
        if (state == null) state = NavalRules.state(civId);
        if (expected != null && escortActive(state, zone, expected, order)) return true;
        orders.remove(key);
        return false;
    }

    private static boolean escortActive(NavalRules$SavedState state, int zone,
                                        NavalRules$Fleet fleet, EscortOrder order) {
        if (state == null || fleet.ships == null || SeaMap.count(fleet.ships) <= 0) return false;
        SeaMap$Voyage trip = SeaMap.trip(state, fleet);
        if (trip != null) {
            // SeaMap.order can reuse a voyage object with a replacement path.
            return trip == order.voyage.get() && trip.fleet == fleet && trip.path == order.path
                    && trip.slot == order.slot && fleet.mission == order.mission && outboundTo(trip, zone)
                    && (trip.slot < 0 || (state.fleets != null && state.fleets.get(trip.slot) == fleet));
        }
        if (fleet.mission != NavalRules.MISSION_ESCORT || state.fleets == null
                || !state.fleets.containsValue(fleet)) return false;
        int position = SeaMap.fleetPosition(state, fleet);
        return position >= 0 && NavalRules.zoneOf(position) == zone;
    }

    public static void coordinateLandingFleets(int civId) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || !WarfareNavalConfig399s14.fleetLandingCoordination
                || civId <= 0 || CFG.game == null) return;
        Civilization civ;
        try {
            civ = CFG.game.getCiv(civId);
        } catch (IndexOutOfBoundsException invalidId) {
            return;
        }
        if (civ == null || civ.getControlledByPlayer()) return;
        NavalRules$SavedState state = sortieState.get();
        if (state == null || state.reserve == null || state.reserve.length < 4) return;
        refreshOrders();
        HashSet<Integer> approaches = new HashSet<Integer>();
        HashSet<Integer> route = landingZones(civId, approaches);
        if (approaches.isEmpty() && route.isEmpty()) return;
        List<?> zones = NavalRules.allZones();
        if (zones == null) return;
        HashSet<Integer> landing = new HashSet<Integer>(approaches);
        landing.addAll(route);
        escortZones(civId, state, zones, approaches, landing);
        escortZones(civId, state, zones, route, landing);
    }

    private static void escortZones(int civId, NavalRules$SavedState state, List<?> zones,
                                    HashSet<Integer> needed, HashSet<Integer> landing) {
        if (needed.isEmpty()) return;
        for (Object value : zones) {
            if (!(value instanceof NavalRules$SeaZone)) continue;
            NavalRules$SeaZone zone = (NavalRules$SeaZone) value;
            if (!needed.remove(zone.id) || activeOrder(civId, zone.id, state)) continue;
            if (AiNavalEnhancer399s11.hasLandingControlForCiv(civId,
                    AiNavalEnhancer399s11.landingControl(civId, zone.id))) continue;
            boolean sailed = SeaMap.count(state.reserve) > 0 && AiCoastalSortie.sail(civId, state, zone, false);
            if (sailed) recordEscortOrder(civId, zone.id);
            else redirectEscort(civId, state, zone, landing);
        }
    }

    private static boolean redirectEscort(int civId, NavalRules$SavedState state,
                                          NavalRules$SeaZone zone, HashSet<Integer> landing) {
        if (state.fleets == null || zone.provinces == null) return false;
        Map<?, ?> fleets = state.fleets;
        // Fleet keys are slots. Resolve the actual province before issuing a voyage.
        for (int priority = 0; priority < 2; priority++) {
            for (Map.Entry<?, ?> entry : fleets.entrySet()) {
                if (!(entry.getKey() instanceof Integer)
                        || !(entry.getValue() instanceof NavalRules$Fleet)) continue;
                NavalRules$Fleet fleet = (NavalRules$Fleet) entry.getValue();
                if (fleet.mission == NavalRules.MISSION_ESCORT) continue;
                int rank = fleet.mission == NavalRules.MISSION_IDLE ? 0 : 1;
                if (rank != priority || fleet.ships == null || SeaMap.count(fleet.ships) <= 0
                        || fleet.formationTaskPending || SeaMap.trip(state, fleet) != null
                        || !WarAtSea.available(civId, fleet)) continue;
                int from = SeaMap.fleetPosition(state, fleet);
                if (from < 0) continue;
                int source = NavalRules.zoneOf(from);
                if (source < 0 || source == zone.id || landing.contains(source)
                        || activeOrder(civId, source, state)
                        || WarAtSea.locked(civId, fleet, from)) continue;
                for (Object province : zone.provinces) {
                    if (!(province instanceof Integer)) continue;
                    int target = (Integer) province;
                    int[] path = SeaAreas.path(from, target);
                    if (path == null || path.length < 2 || path[path.length - 1] != target) continue;
                    int rate = SeaMap.travelRate(civId, path);
                    if (rate <= 0) continue;
                    SeaAreas$Task task = new SeaAreas$Task(new int[] {target}, NavalRules.MISSION_ESCORT);
                    task.warOrder380w = true;
                    SeaBattle$Status status = SeaBattle.status(fleet);
                    if (status == null) continue;
                    SeaMap$Voyage voyage = SeaMap.order(state, fleet, (Integer) entry.getKey(), path, false, null);
                    if (voyage == null) continue;
                    voyage.rate = rate;
                    status.area = task;
                    SeaAreas.updateRole(fleet, task, from);
                    fleet.assignedTurn380w = PhaseClock.turn() + 1;
                    orders.put(orderKey(civId, zone.id), new EscortOrder(voyage));
                    return true;
                }
            }
        }
        return false;
    }

    public static int landingStallReadLimit() {
        WarfareNavalConfig399s14.ensureLoaded();
        return WarfareNavalConfig399s14.navalEnabled
                && WarfareNavalConfig399s14.pauseStallWhileFleetEnroute ? 14 : 8;
    }

    public static boolean shouldPauseLandingStallForPlan(int civId, BattlePlans$Plan plan, int currentStall) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || !WarfareNavalConfig399s14.pauseStallWhileFleetEnroute
                || currentStall < 8 || currentStall >= 14 || civId <= 0 || CFG.game == null) return false;
        return shouldPauseLandingStall(civId, approachZone(plan), currentStall);
    }

    public static boolean shouldPauseLandingStall(int civId, int targetSeaOrZone, int currentStall) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || !WarfareNavalConfig399s14.pauseStallWhileFleetEnroute
                || currentStall < 0 || currentStall >= 14 || civId <= 0 || targetSeaOrZone < 0
                || CFG.game == null) return false;
        refreshOrders();
        return activeOrder(civId, targetSeaOrZone, sortieState.get());
    }

    private static double scaled(double value, float factor, double limit) {
        if (Double.isNaN(value)) return 0.0;
        if (!(factor > 0.0f) || Float.isInfinite(factor)) factor = 1.0f;
        return Math.min(limit, value * factor);
    }

    public static double scaleNavalDamage(double rawDamage) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || rawDamage <= 0.0) return rawDamage;
        return scaled(rawDamage, WarfareNavalConfig399s14.navalDamageMultiplier, Double.MAX_VALUE);
    }

    public static double scaleNavalHits(double rawHits) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled) return rawHits;
        float multiplier = WarfareNavalConfig399s14.navalHitRateMultiplier;
        if (!(rawHits > 0.0) || !(multiplier > 0.0f)) return 0.0;
        return Math.min(64.0, rawHits * multiplier);
    }

    public static double scaleEngagementChance(double rawChance) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || rawChance <= 0.0) return rawChance;
        return scaled(rawChance, WarfareNavalConfig399s14.navalEngagementAggression, 1.0);
    }

    // After NavalFire300.pick, before SeaBattle converts the flat index to a class and slot.
    public static int pickFocusedTargetIndex(int currentIndex, int[] ships, int[][] hull, int fullHull) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || !WarfareNavalConfig399s14.navalFocusDamagedShips
                || ships == null || hull == null) return currentIndex;
        int firstAlive = -1;
        boolean currentAlive = false;
        int best = -1;
        int lowest = Integer.MAX_VALUE;
        int maxHp = fullHull;
        int offset = 0;
        for (int type = 0; type < ships.length; type++) {
            int count = ships[type];
            if (count == 0) continue;
            if (count < 0 || count > Integer.MAX_VALUE - offset || type >= hull.length) break;
            int slots = hull[type] == null ? 0 : Math.min(count, hull[type].length);
            // Sinking swaps the last live ship into the vacated slot without shrinking the row.
            for (int slot = 0; slot < slots; slot++) {
                int hp = hull[type][slot];
                if (hp <= 0) continue;
                int index = offset + slot;
                if (firstAlive < 0) firstAlive = index;
                if (index == currentIndex) currentAlive = true;
                if (fullHull <= 0 && hp > maxHp) maxHp = hp;
                if (hp < lowest) {
                    lowest = hp;
                    best = index;
                }
            }
            offset += count;
        }
        if (firstAlive < 0) return -1;
        if (lowest < maxHp) return best;
        return currentAlive ? currentIndex : firstAlive;
    }

    private static boolean originalLossCheck(NavalEngagement$Report report, int civId) {
        if (report == null || report.lines == null) return false;
        for (Object line : report.lines) {
            if (line instanceof NavalEngagement$FleetLine
                    && ((NavalEngagement$FleetLine) line).civ == civId) return true;
        }
        return false;
    }

    public static boolean hasRealLosses(NavalEngagement$Report report, int civId) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || !WarfareNavalConfig399s14.navalClearReports) {
            return originalLossCheck(report, civId);
        }
        if (report == null || report.lines == null) return false;
        boolean involved = false;
        boolean detached = false;
        long sunk = 0L, hullLoss = 0L;
        for (Object entry : report.lines) {
            if (!(entry instanceof NavalEngagement$FleetLine)) continue;
            NavalEngagement$FleetLine line = (NavalEngagement$FleetLine) entry;
            if (line.civ == civId) involved = true;
            else if (CFG.game == null || !CFG.game.getCivsAtWar(civId, line.civ)) continue;
            sunk += Math.max(0, line.sunk);
            if (line.hullLoss > 0L) hullLoss += Math.min(line.hullLoss, Long.MAX_VALUE - hullLoss);
            if (line.detached386 > 0) detached = true;
        }
        return involved && (sunk > 0L || hullLoss > 0L || detached);
    }

    public static void appendClearBattleSummary(StringBuilder sb, NavalEngagement$Report report, int civId) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.navalEnabled || !WarfareNavalConfig399s14.navalClearReports
                || sb == null || report == null || report.lines == null) return;
        long mySunk = 0, enemySunk = 0;
        long myHull = 0, enemyHull = 0, myDetached = 0, enemyDetached = 0;
        for (Object entry : report.lines) {
            if (!(entry instanceof NavalEngagement$FleetLine)) continue;
            NavalEngagement$FleetLine line = (NavalEngagement$FleetLine) entry;
            if (line.civ == civId) {
                mySunk += Math.max(0, line.sunk);
                if (line.hullLoss > 0L) myHull += Math.min(line.hullLoss, Long.MAX_VALUE - myHull);
                myDetached += Math.max(0, line.detached386);
            } else if (CFG.game != null && CFG.game.getCivsAtWar(civId, line.civ)) {
                enemySunk += Math.max(0, line.sunk);
                if (line.hullLoss > 0L) enemyHull += Math.min(line.hullLoss, Long.MAX_VALUE - enemyHull);
                enemyDetached += Math.max(0, line.detached386);
            }
        }
        if (mySunk == 0 && enemySunk == 0 && myHull == 0 && enemyHull == 0
                && myDetached == 0 && enemyDetached == 0) {
            sb.append(" [交火无沉损]");
        } else {
            sb.append(" [我方沉").append(mySunk).append("·体损").append(myHull).append("·脱").append(myDetached)
                    .append(" / 敌沉").append(enemySunk).append("·体损").append(enemyHull).append("·脱").append(enemyDetached).append(']');
        }
    }

    public static boolean hasRealLosses(NavalEngagement$Report report, int civId, int mySunk,
                                        int myDamaged, int enemySunk, int enemyDamaged) {
        // Both filters use the report lines, including detachments absent from the counters.
        return hasRealLosses(report, civId);
    }

    public static String formatBattleSummary(int seaProvince, int mySunk, int myDamaged,
                                             int enemySunk, int enemyDamaged, String missionLabel) {
        WarfareNavalConfig399s14.ensureLoaded();
        StringBuilder text = new StringBuilder("海战战报");
        if (seaProvince >= 0) text.append("｜海域 ").append(seaProvince);
        if (missionLabel != null && !missionLabel.trim().isEmpty()) {
            text.append("｜").append(missionLabel.trim());
        }
        return text.append("｜击沉敌舰 ").append(Math.max(0, enemySunk))
                .append(" 艘、击伤 ").append(Math.max(0, enemyDamaged))
                .append(" 艘｜我方损失 ").append(Math.max(0, mySunk))
                .append(" 艘、受损 ").append(Math.max(0, myDamaged)).append(" 艘").toString();
    }
}
