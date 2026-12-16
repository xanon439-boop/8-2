package age.of.civilizations2.jakowski.lukasz;

/** Organization spent on actual movement. No changes to orders or advance history. */
final class MoveCost399s28 {
    private MoveCost399s28() {}

    private static double terrain(int to) {
        TerrainTypesManager types = CFG.terrainTypesManager;
        if (to < 0 || types == null || CFG.game == null) return 1.0;
        try {
            Province province = CFG.game.getProvince(to);
            if (province == null) return 1.0;
            float modifier = types.getMovementCost(province.getTerrainTypeID());
            if (Float.isNaN(modifier) || Float.isInfinite(modifier)) return 1.0;
            return Math.max(0.0, 1.0 + modifier);
        } catch (IndexOutOfBoundsException invalidProvince) {
            return 1.0;
        }
    }

    private static double cost(int from, int to) {
        return to < 0 || from == to ? 0.0 : 4.0 * terrain(to);
    }

    // The original advanced() records the streak, clamps the expense to the
    // available organization and reports that actual amount to the battle log.
    static double advance(DivisionModel$Division d, double base) {
        return base * terrain(d.province);
    }

    // Called before changing province for rail and withdrawals, including
    // compulsory retreat. A retreat never depends on the voluntary threshold.
    static void step(DivisionModel$Division d, int to) {
        d.stability = Math.max(0.0, d.stability - cost(d.province, to));
    }

    // At the friendly branch of resolve the province has already been updated.
    // The force was admitted only after matching its order's original province.
    static void arrived(DivisionCombat$Force force, int to) {
        DivisionModel$Order order = force.order398u;
        if (order == null || order.from == to) return;
        DivisionModel$Division d = force.d;
        int via = order.viaPlusOne - 1;
        int from = order.from;
        if (via >= 0) {
            d.stability = Math.max(0.0, d.stability - cost(from, via));
            from = via;
        }
        d.stability = Math.max(0.0, d.stability - cost(from, to));
    }

    // Check only after both existing route and equipment checks succeed.
    // The existing short-route settlement handles the entire group together.
    static boolean secondLeg(DivisionCombat$Job job, int via) {
        DivisionModel$Order order = job.order;
        double first = cost(order.from, via);
        DivisionModel$State state = DivisionRuntime.state(job.c);
        for (int i = 0; i < order.divisions.size(); i++) {
            Object id = order.divisions.get(i);
            if (!(id instanceof Long)) continue;
            DivisionModel$Division d = DivisionModel.find(state, (Long) id);
            if (d != null && d.moving && d.men > 0 && d.province == order.from
                    && !Organization399s28.readyAt(d, d.stability - first)) return false;
        }
        return true;
    }

    // Estimate without recovery. Stop at the same point as the live train.
    static double preview(DivisionModel$Division d, int[] path) {
        double left = d.stability;
        for (int i = 1; i < path.length && Organization399s28.readyAt(d, left); i++) {
            left = Math.max(0.0, left - cost(path[i - 1], path[i]));
        }
        return left;
    }
}
