package age.of.civilizations2.jakowski.lukasz;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Read the current warehouse and live orders. Only native replenishment spends stock. */
public final class ArmyStock399s20 {
    private static final double EPS = 1.0e-7;
    private static final double START = 0.85;
    private static final double OPENING_RESERVE = 0.28;
    private final double[] required = new double[Equipment.SUPPLY];
    private final double reserve;
    private boolean allCategories;
    private IdentityHashMap<DivisionModel$Division, Boolean> seen;

    private ArmyStock399s20(double reserve) {
        this.reserve = reserve;
    }

    // Candidate selection checks the division only. The final order checks the queue.
    static boolean ready(DivisionModel$Division d) {
        return check(d, START, null);
    }

    // Snapshot the live queue and priority claims once for a multi-origin
    // forecast. Different pairs can use different categories of equipment.
    static double[] openingStock(int civ, DivisionModel$State state) {
        ArmyStock399s20 queue = new ArmyStock399s20(OPENING_RESERVE);
        queue.allCategories = true;
        if (!queue.includeQueued(civ, state, null)) return new double[Equipment.SUPPLY];
        IndustryRules$Country country = Equipment.ensure(civ);
        synchronized (country) {
            double[] left = country.equipmentStock.clone();
            int[] priority = country.equipmentPriority;
            if (priority != null && priority.length == 3 && priority[0] != 0) {
                double[] claims = RecruitStock380a.claims(civ, 0);
                for (int i = 0; i < Equipment.SUPPLY; i++) left[i] = Math.min(left[i], claims[i]);
            }
            for (int i = 0; i < Equipment.SUPPLY; i++) left[i] -= queue.required[i];
            return left;
        }
    }

    static boolean fits(DivisionModel$State state, Set<Long> ids, double[] stock) {
        ArmyStock399s20 budget = new ArmyStock399s20(OPENING_RESERVE);
        for (Long id : ids) {
            if (!check(DivisionModel.find(state, id), START, budget)) return false;
        }
        return budget.available(stock);
    }

    // DivisionModel.order has already resolved the IDs and removed duplicates.
    public static void guard(DivisionModel$State state, List<DivisionModel$Division> units,
                             int from, int to, DivisionModel$Resources resources) {
        if (!(resources instanceof DivisionRuntime$World)) return;
        int civ = ((DivisionRuntime$World) resources).c;
        if (!enabled(civ) || !attack(civ, from, to)) return;
        // The automatic follow-up plan created by BattlePlans.aiCore has id zero.
        BattlePlans$Plan plan = PlanOrders.issuing398u();
        if (plan != null && (plan.id > 0 || plan.marine || plan.aiLanding || plan.fallback)) return;

        ArmyStock399s20 budget = new ArmyStock399s20(OPENING_RESERVE);
        for (int i = 0; i < units.size(); i++) {
            // An exercise or transit marker can survive until a real hostile order.
            // All divisions accepted by the model must meet the same minimum.
            if (!check(units.get(i), START, budget)) {
                throw new IllegalArgumentException("进攻部队装备不足，需先补装");
            }
        }
        if (!budget.covered(civ, state, null)) {
            throw new IllegalArgumentException("进攻所需装备库存不足，需先补充库存");
        }
    }

    // Called after hold has removed spent units, before extending combat by three days.
    public static boolean continueAttack(DivisionCombat$Job job, DivisionModel$State state) {
        if (!enabled(job.c) || !active(job.c, job.order)) return true;
        ArmyStock399s20 budget = new ArmyStock399s20(0.14);
        return budget.includeOrder(state, job.order, 0.70) && budget.covered(job.c, state, job.order);
    }

    private static boolean enabled(int civ) {
        AiWarfareConfig399s11.ensureLoaded();
        WarfareNavalConfig399s14.ensureLoaded();
        return AiWarfareConfig399s11.landEnabled && WarfareNavalConfig399s14.landEnabled
                && !ArmyTransit.onMission() && DivisionAi.enabled(civ)
                && !AiWarfareConfig399s11.isHumanCiv(civ) && CFG.game.getCiv(civ).isAtWar();
    }

    private static boolean attack(int civ, int from, int to) {
        return from != to && BattlePlans.enemy(civ, to, -1) && BattlePlans.land(from)
                && BattlePlans.adjacent(from, to) && BattlePlans.openLandEdge399q(civ, from, to);
    }

    private static boolean active(int civ, DivisionModel$Order order) {
        return order != null && order.divisions != null && !order.combatSuspended
                && order.planSource <= 0 && attack(civ, order.from, order.to);
    }

    private boolean includeOrder(DivisionModel$State state, DivisionModel$Order order, double minimum) {
        for (Object id : order.divisions) {
            if (!(id instanceof Long)) continue;
            DivisionModel$Division d = DivisionModel.find(state, (Long) id);
            // Match the participants gathered by DivisionCombat and retained by hold.
            if (d == null || !d.moving || d.province != order.from || d.men <= 0
                    || d.stability <= 0.0 || !Equipment.movable(d)) continue;
            if (seen == null) seen = new IdentityHashMap<>();
            if (seen.put(d, Boolean.TRUE) == null && !check(d, minimum, this)) return false;
        }
        return true;
    }

    private static boolean check(DivisionModel$Division d, double minimum, ArmyStock399s20 budget) {
        if (d == null || d.men <= 0 || d.template == null) return false;
        Equipment.sync(d);
        double[] recipe = Equipment.mainRecipe(d.template, d.men);
        for (int i = 0; i < Equipment.SUPPLY; i++) {
            // Queued units compete only for categories used by this attack.
            if (recipe[i] <= EPS || (minimum == 0.0 && !budget.allCategories
                    && budget.required[i] == 0.0)) continue;
            double issued = d.equipment[i];
            if (!(issued + EPS >= minimum * recipe[i])) return false;
            if (budget != null) {
                budget.required[i] += Math.max(0.0, recipe[i] - issued) + budget.reserve * recipe[i];
            }
        }
        return true;
    }

    private boolean includeQueued(int civ, DivisionModel$State state, DivisionModel$Order current) {
        // Use only the live queue so a cancellation or coordinated rollback frees
        // its share immediately. The current held order was counted above.
        for (Object item : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order == current || !active(civ, order)) continue;
            if (!includeOrder(state, order, 0.0)) return false;
        }
        return true;
    }

    private boolean covered(int civ, DivisionModel$State state, DivisionModel$Order current) {
        boolean needed = false;
        for (double amount : required) if (amount > 0.0) needed = true;
        if (!needed) return true;
        IndustryRules$Country country = Equipment.ensure(civ);
        synchronized (country) {
            if (!available(country.equipmentStock)) return false;
        }
        if (!includeQueued(civ, state, current)) return false;
        synchronized (country) {
            // Follow Equipment.issue for stage 0. Only ask for the remaining stock
            // once, after the whole queue fits. Stage 2 can trigger a full needs scan.
            if (!available(country.equipmentStock)) return false;
            int[] priority = country.equipmentPriority;
            return priority == null || priority.length != 3 || priority[0] == 0
                    || available(RecruitStock380a.claims(civ, 0));
        }
    }

    private boolean available(double[] stock) {
        for (int i = 0; i < required.length; i++) {
            if (required[i] > 0.0 && !(stock[i] + EPS >= required[i])) return false;
        }
        return true;
    }
}
