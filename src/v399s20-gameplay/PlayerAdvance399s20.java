package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Keep a threatened origin covered when the last prepared division attacks. */
@SuppressWarnings("unchecked")
final class PlayerAdvance399s20 {
    private PlayerAdvance399s20() {}

    private static BattlePlans$Plan player(int civ) {
        BattlePlans$Plan p = PlanOrders.issuing398u();
        if (p == null || p.id <= 0 || p.marshalGroup389 != 0 || p.aiLanding
                || p.front == null || p.front.isEmpty() || p.units == null || p.units.isEmpty()
                || p.goals == null || !Advance397t.priority(civ, p, false)
                || ArmyTransit.onMission()) return null;
        WarfareNavalConfig399s14.ensureLoaded();
        return WarfareNavalConfig399s14.landEnabled ? p : null;
    }

    // The normal supply check is coverage. An isolated or unaffordable unit can
    // still make DivisionModel.order reject the entire group. Quote the same
    // per-origin batch that would go into that order, before counting its power.
    static boolean canMarch(int civ, DivisionModel$Division d, int target,
                            List<DivisionCombat$Force> forces) {
        if (player(civ) == null) return true;
        List<DivisionModel$Division> group = new ArrayList<DivisionModel$Division>();
        for (DivisionCombat$Force f : forces) {
            if (f.c == civ && !f.d.moving && f.d.province == d.province) group.add(f.d);
        }
        group.add(d);
        return MobileReserve.canMarch(group, new DivisionRuntime$World(civ), d.province, target);
    }

    // During selection, other origins in this wave may still need the same
    // reserve. Already issued guards are excluded by their order and moving flag.
    private static int pending(Province rear, int origin, Map<Integer, Integer> posts,
                               Map<Integer, List<Long>> wave) {
        if (wave == null) return 0;
        int gaps = 0;
        for (int i = 0; i < rear.getNeighboringProvincesSize(); i++) {
            int cell = rear.getNeighboringProvinces(i);
            if (cell == origin) continue;
            List<Long> leaving = wave.get(cell);
            if (leaving != null && leaving.size() >= posts.get(cell)) gaps++;
        }
        return gaps;
    }

    private static boolean available(DivisionModel$State state, BattlePlans$Plan p,
                                     DivisionModel$Division guard, int destination) {
        if (!p.units.contains(guard.id) || (p.pausedUnits != null && p.pausedUnits.contains(guard.id))
                || (p.relief != null && p.relief.containsKey(guard.id))) return false;
        for (Object obj : state.battlePlans) {
            BattlePlans$Plan other = (BattlePlans$Plan) obj;
            if (other != null && other != p && other.units != null && other.units.contains(guard.id)) {
                return false;
            }
        }
        for (Object obj : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) obj;
            if ((order.from == guard.province && order.to == destination)
                    || order.divisions.contains(guard.id)) return false;
        }
        return true;
    }

    private static boolean onLand(DivisionModel$Division d) {
        return d.ferryCoast == 0 && d.staged180 == 0 && d.stagingRoute180 == 0 && d.retreatLanding == 0;
    }

    // A reserve must belong to the active roster and be able to make the
    // actual one-step movement. Never pull another front or border post.
    private static DivisionModel$Division reserve(int civ, BattlePlans$Plan p, DivisionModel$Division d,
                                                  int target, Map<Integer, Integer> posts,
                                                  Map<Integer, List<Long>> wave) {
        if (p == null || !onLand(d) || d.readyPlan398t != p.id || d.readyProvince398t != d.province
                || !(d.planning > 0) || d.supplyShortage != 0) return null;
        Province source = FrontlineRules.province(d.province);
        if (source == null || source.getCivID() != civ) return null;
        long threat = 0;
        for (int i = 0; i < source.getNeighboringProvincesSize(); i++) {
            int cell = source.getNeighboringProvinces(i);
            if (cell == target) continue;
            Province n = FrontlineRules.province(cell);
            if (!ArmyStrategy.hostile(civ, n)) continue;
            for (int j = 0; j < n.getCivsSize(); j++) {
                int owner = n.getCivID(j);
                if (FrontlineRules.valid(owner) && CFG.game.getCivsAtWar(civ, owner)) {
                    threat += Math.max(0, n.getArmy(j));
                }
            }
            if (threat >= d.men) return null;
        }

        DivisionModel$State state = DivisionRuntime.state(civ);
        DivisionRuntime$World world = new DivisionRuntime$World(civ);
        for (int i = 0; i < source.getNeighboringProvincesSize(); i++) {
            int cell = source.getNeighboringProvinces(i);
            if (cell == target || cell == d.province || !posts.containsKey(cell) || p.front.contains(cell)) continue;
            Province rear = FrontlineRules.province(cell);
            if (rear == null || rear.getCivID() != civ || !FrontlineRules.safe(civ, cell)
                    || BattlePlans.border(civ, cell, -1) || !LandMarch.landStep(world, cell, d.province)) continue;
            int needed = pending(rear, d.province, posts, wave) + 1;
            if (posts.get(cell) < needed) continue;
            for (Object obj : ArmyIndex371.candidates(state, cell)) {
                DivisionModel$Division guard = (DivisionModel$Division) obj;
                if (guard == null || guard.province != cell || guard.men <= threat
                        || !onLand(guard) || guard.supplyShortage != 0 || !BattlePlans.ready(civ, guard, true)
                        || !available(state, p, guard, d.province) || !Land397l.fit(guard)
                        || !MobileReserve.canMarch(Collections.singletonList(guard), world, cell, d.province)) continue;
                if (--needed == 0) return guard;
            }
        }
        return null;
    }

    static boolean covered(int civ, DivisionModel$Division d, int target,
                           Map<Integer, Integer> posts, Map<Integer, List<Long>> wave) {
        return reserve(civ, player(civ), d, target, posts, wave) != null;
    }

    private static boolean enough(int civ, int target, List<DivisionCombat$Force> forces) {
        int stance = Math.max(0, Math.min(2, PlanOrders.issuing398u().stance));
        return !forces.isEmpty() && DivisionAi.organizationRatio(civ, forces, target) >= FrontWave399s25.mainOdds(stance);
    }

    // Do not vacate a threatened post if the original group is already sufficient.
    static boolean needed(int civ, DivisionModel$Division d, int target, Map<Integer, Integer> posts,
                          List<DivisionCombat$Force> forces) {
        return covered(civ, d, target, posts, null) && !enough(civ, target, forces);
    }

    static boolean jointEnough(int civ, int target, List<DivisionCombat$Force> forces,
                               Map<Integer, List<Long>> wave) {
        return wave.size() >= 2 && enough(civ, target, forces);
    }

    // Only reached after width, readiness, pace and odds. Use the same order
    // primitive and plan stamp as coordinated. Do not publish a tentative order.
    private static DivisionModel$Order relieve(int civ, BattlePlans$Plan p, int from, int target,
                                               List<Long> ids, Map<Integer, Integer> posts,
                                               DivisionRuntime$World world) {
        DivisionModel$State state = DivisionRuntime.state(civ);
        DivisionModel$Division last = DivisionModel.find(state, ids.get(ids.size() - 1));
        if (last == null || last.province != from) throw new IllegalArgumentException("出发省已变更");
        DivisionModel$Division guard = reserve(civ, p, last, target, posts, null);
        if (guard == null) throw new IllegalArgumentException("暂无可接防师");
        DivisionModel$Order order = DivisionModel.order(state, Collections.singletonList(guard.id), from, world);
        FrontPreparation399q.stamp(civ, order);
        return order;
    }

    // For a single origin the stock issue() publishes on success. Submit its
    // replacement first, then cancel just that replacement on any refusal.
    static boolean paired(int civ, int from, int target, List<Long> ids, Map<Integer, Integer> posts) {
        DivisionRuntime$World world = new DivisionRuntime$World(civ);
        DivisionModel$Order order;
        try {
            order = relieve(civ, player(civ), from, target, ids, posts, world);
        } catch (IllegalArgumentException unavailable) {
            return false;
        }
        boolean issued = false;
        try {
            issued = BattlePlans.issue(civ, from, target, ids);
            return issued;
        } finally {
            if (!issued) DivisionModel.cancelOrder(DivisionRuntime.state(civ), order.id, world);
        }
    }

    // The joint path has created all attack orders but has not called
    // recordOrder. If a replacement fails, undo only our tentative moves
    // and let the original coordinated catch undo the attack batch.
    static void secure(int civ, int target, Map<Integer, Integer> posts, List<DivisionModel$Order> attacks,
                       DivisionRuntime$World world) {
        BattlePlans$Plan p = player(civ);
        if (p == null) return;
        List<DivisionModel$Order> guards = null;
        try {
            for (DivisionModel$Order attack : attacks) {
                int from = attack.from;
                if (attack.divisions.size() < posts.get(from) || AiEncirclement.flanksClear(civ, from, target)) {
                    continue;
                }
                if (guards == null) guards = new ArrayList<DivisionModel$Order>();
                guards.add(relieve(civ, p, from, target, attack.divisions, posts, world));
            }
        } catch (IllegalArgumentException unavailable) {
            if (guards != null) {
                DivisionModel$State state = DivisionRuntime.state(civ);
                for (DivisionModel$Order guard : guards) DivisionModel.cancelOrder(state, guard.id, world);
            }
            throw unavailable;
        }
    }

    // Negative skips this target, zero keeps the single-origin check, positive
    // tries the existing coordinated path. A blocked post sends no units itself.
    static int route(int civ, int from, int target, List<Long> ids) {
        BattlePlans$Plan p = player(civ);
        if (!ids.isEmpty()) return p == null || Pace399s20.allow(civ, from, target, ids) ? 0 : -1;
        if (p == null || p.front.size() < 3) return -1;
        Province enemy = FrontlineRules.province(target);
        if (enemy == null || !FrontlineRules.enemyAt(enemy, civ)) return -1;
        int axes = 0;
        for (int i = 0; i < enemy.getNeighboringProvincesSize(); i++) {
            int cell = enemy.getNeighboringProvinces(i);
            if (cell != from && p.front.contains(cell) && BattlePlans.openLandEdge399q(civ, cell, target)
                    && ++axes == 2) return 1;
        }
        return -1;
    }
}
