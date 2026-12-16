package age.of.civilizations2.jakowski.lukasz;

import java.util.Locale;

/** One price per completed land leg, using the destination's actual map data. */
final class MoveCost399s28 {
    private MoveCost399s28() {}

    // Organization before the terrain file's fMovementCost adjustment.
    // Columns follow TemplateSpecialties.lineType. Support companies do not
    // determine the pace of a column. Row zero is also the neutral preview.
    private static final double[][] PRICE = {
        // inf  cav  art  mot  arm  mtn  mar
        { 4.0, 3.5, 5.0, 3.0, 4.5, 4.0, 4.0 }, // plains
        { 4.0, 4.0, 5.0, 3.5, 5.0, 4.0, 4.0 }, // city
        { 4.5, 5.0, 6.0, 6.0, 7.0, 3.0, 4.5 }, // mountains
        { 4.5, 4.5, 5.5, 5.0, 6.0, 4.5, 3.0 }, // river
        { 4.0, 4.0, 5.0, 5.0, 5.5, 4.0, 4.0 }, // forest
        { 4.0, 3.5, 4.5, 3.0, 4.5, 4.0, 4.0 }, // town
        { 4.5, 4.0, 5.0, 3.5, 4.5, 4.5, 4.5 }, // desert
        { 4.0, 4.0, 4.5, 3.5, 4.5, 4.0, 3.0 }, // port
        { 4.5, 4.5, 5.5, 5.5, 6.0, 4.5, 4.5 }, // wasteland
        { 4.0, 4.0, 5.0, 4.5, 5.5, 3.5, 4.0 }, // hills
        { 4.0, 4.5, 5.0, 5.0, 6.0, 4.0, 4.0 }, // jungle
        { 4.0, 4.5, 5.0, 5.5, 6.0, 4.0, 3.0 }  // marsh
    };

    // Tags survive translation and terrain-list reordering. Custom maps can
    // also use a localized display name, or just their own movement modifier.
    private static int row(String tag) {
        if (tag == null || tag.isEmpty()) return -1;
        if ("平原".equals(tag)) return 0;
        if ("citi".equals(tag) || "城市".equals(tag)) return 1;
        if ("山地".equals(tag)) return 2;
        if ("河流".equals(tag)) return 3;
        if ("森林".equals(tag)) return 4;
        if ("小镇".equals(tag)) return 5;
        if ("沙漠".equals(tag)) return 6;
        if ("港口".equals(tag)) return 7;
        if ("荒芜之地".equals(tag)) return 8;
        if ("丘陵".equals(tag)) return 9;
        if ("丛林".equals(tag)) return 10;
        if ("沼泽".equals(tag)) return 11;
        String key = tag.toLowerCase(Locale.ROOT);
        if (key.contains("plain") || key.contains("grassland")) return 0;
        if (key.contains("citi") || key.contains("city") || key.contains("urban")) return 1;
        if (key.contains("mountain") || key.contains("alpine")) return 2;
        if (key.contains("river")) return 3;
        if (key.contains("forest")) return 4;
        if (key.contains("jungle")) return 10;
        if (key.contains("marsh") || key.contains("swamp")) return 11;
        if (key.contains("town")) return 5;
        if (key.contains("desert")) return 6;
        if (key.equals("port") || key.contains("harbor")) return 7;
        if (key.contains("wasteland")) return 8;
        return key.contains("hill") ? 9 : -1;
    }

    private static double slowest(DivisionModel$Division d, int terrain) {
        DivisionModel$Template t = d.template;
        double[] costs = PRICE[terrain];
        if (t == null || t.legacyMen > 0 || t.line == null) return costs[0];
        double result = 0.0;
        for (int i = 0; i < t.line.length; ++i) {
            int id = t.line[i];
            if (id == 0 && (t.battalionRoles208 != 0 || t.specialists201 != 0))
                id = TemplateSpecialties.lineType(t, i);
            if (id >= 0 && id < costs.length) result = Math.max(result, costs[id]);
        }
        return result > 0 ? result : costs[0];
    }

    static double plain(DivisionModel$Division d) {
        return slowest(d, 0);
    }

    // Apply after terrain. Preview and settlement use the same flat surcharge.
    static double pressure(double cost, int streak) {
        return cost + 2.0 * (Math.max(1, Math.min(5, streak)) - 1);
    }

    private static double price(DivisionModel$Division d, int to, double factor) {
        TerrainTypesManager types = CFG.terrainTypesManager;
        if (to < 0 || types == null || CFG.game == null) return plain(d) * factor;
        try {
            Province province = CFG.game.getProvince(to);
            if (province == null) return plain(d) * factor;
            int id = province.getTerrainTypeID();
            if (id < 0 || id >= types.getTerrainsSize()) return plain(d) * factor;
            int terrain = row(types.getTag(id));
            if (terrain < 0) terrain = row(types.getName(id));
            double charge = slowest(d, Math.max(0, terrain)) * factor;
            float m = types.getMovementCost(id);
            if (Float.isNaN(m) || Float.isInfinite(m)) return charge;
            return charge * Math.max(0.0, 1.0 + m);
        } catch (IndexOutOfBoundsException invalidProvince) {
            return plain(d) * factor;
        }
    }

    private static double cost(DivisionModel$Division d, int from, int to) {
        return to < 0 || from == to ? 0.0 : price(d, to, 1.0);
    }

    // The existing advance estimate includes a streak factor. Keep that
    // factor and evaluate the column on the destination terrain exactly once.
    static double advance(DivisionModel$Division d, double base) {
        return price(d, d.province, base / plain(d));
    }

    static void step(DivisionModel$Division d, int to) {
        d.stability = Math.max(0.0, d.stability - cost(d, d.province, to));
    }

    static void arrived(DivisionCombat$Force force, int to) {
        DivisionModel$Order order = force.order398u;
        if (order == null || order.from == to) return;
        DivisionModel$Division d = force.d;
        int via = order.viaPlusOne - 1;
        int from = order.from;
        if (via >= 0) {
            d.stability = Math.max(0.0, d.stability - cost(d, from, via));
            from = via;
        }
        d.stability = Math.max(0.0, d.stability - cost(d, from, to));
    }

    static boolean secondLeg(DivisionCombat$Job job, int via) {
        DivisionModel$Order order = job.order;
        DivisionModel$State state = DivisionRuntime.state(job.c);
        for (int i = 0; i < order.divisions.size(); i++) {
            Object id = order.divisions.get(i);
            if (!(id instanceof Long)) continue;
            DivisionModel$Division d = DivisionModel.find(state, (Long) id);
            if (d != null && d.moving && d.men > 0 && d.province == order.from
                    && !Organization399s28.readyAt(d, d.stability - cost(d, order.from, via))) return false;
        }
        return true;
    }

    static double preview(DivisionModel$Division d, int[] path) {
        double left = d.stability;
        for (int i = 1; i < path.length && Organization399s28.readyAt(d, left); i++) {
            left = Math.max(0.0, left - cost(d, path[i - 1], path[i]));
        }
        return left;
    }
}
