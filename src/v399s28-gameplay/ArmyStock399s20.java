package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/** Use issued equipment for ordinary AI land attacks. Replenishment still owns the warehouse. */
public final class ArmyStock399s20 {
    private static final double EPS = 1.0e-7;

    private ArmyStock399s20() {}

    static double openingThreshold399s23() {
        return 0.80;
    }

    // Selecting a division and issuing a new or resumed attack use the same threshold.
    static boolean ready(DivisionModel$Division d) {
        return equipped(d, openingThreshold399s23());
    }

    private static boolean equipped(DivisionModel$Division d, double minimum) {
        if (d == null || d.men <= 0 || d.template == null || !Double.isFinite(d.gear) || d.gear < 0.0)
            return false;
        // Reject invalid explicit amounts before legacy synchronization can normalize them.
        if (d.equipment != null) {
            for (int i = 0; i < Equipment.SUPPLY && i < d.equipment.length; i++) {
                if (!Double.isFinite(d.equipment[i]) || d.equipment[i] < 0.0) return false;
            }
        }
        Equipment.sync(d);
        double[] recipe = Equipment.mainRecipe(d.template, d.men);
        boolean required = false;
        for (int i = 0; i < Equipment.SUPPLY; i++) {
            if (!Double.isFinite(recipe[i]) || recipe[i] < 0.0) return false;
            if (recipe[i] <= EPS) continue;
            required = true;
            double issued = d.equipment[i];
            if (!Double.isFinite(issued) || issued < 0.0
                    || issued + EPS < minimum * recipe[i]) return false;
        }
        return required;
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
        if (AiCommit399s28.occupation(civ, from, to, units)) return;
        for (DivisionModel$Division d : units) {
            if (!ready(d)) throw new IllegalArgumentException("进攻部队装备不足，需先补装");
        }
    }

    // Called after hold has removed spent units, before extending combat by three days.
    public static boolean continueAttack(DivisionCombat$Job job, DivisionModel$State state) {
        if (!enabled(job.c) || !active(job.c, job.order)) return true;
        // Equipment still affects performance and losses, but cannot cancel an ongoing fight.
        for (Object id : job.order.divisions) {
            if (!(id instanceof Long)) continue;
            DivisionModel$Division d = DivisionModel.find(state, (Long) id);
            if (d == null || !d.moving || d.province != job.order.from || d.men <= 0
                    || !Double.isFinite(d.stability) || d.stability <= 0.0 || !Equipment.movable(d)) continue;
            return true;
        }
        return false;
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
}
