package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One local survey per defending country in a battle. No per-division world scan. */
final class RetreatPaths399s32 {
    private static final class Exit {
        final int danger;
        final double quality;
        int routed;
        Exit(int risk, double score, int load) {
            danger = risk;
            quality = score;
            routed = load;
        }
    }
    private final int country, origin;
    private final DivisionRuntime$World world;
    private final Map<Integer, Exit> exits = new HashMap<>();
    private final Set<Integer> targets = new HashSet<>();

    RetreatPaths399s32(int c, int cell, List<DivisionCombat$Force> attack) {
        country = c;
        origin = cell;
        world = new DivisionRuntime$World(c);
        Set<Integer> checked = new HashSet<>();
        for (DivisionCombat$Force f : attack) {
            if (!checked.add(f.c) || !CFG.game.getCivsAtWar(country, f.c)) continue;
            for (Object row : DivisionRuntime.state(f.c).orders) {
                DivisionModel$Order o = (DivisionModel$Order) row;
                if (!o.combatSuspended && o.to != origin) targets.add(o.to);
            }
        }
    }

    private Exit survey(int to) {
        Province p = FrontlineRules.province(to);
        if (p == null || !Land397l.legal(country, origin, to)) return null;
        int threats = 0, onward = 0, guard = 0, routed = 0;
        for (int i = 0; i < p.getNeighboringProvincesSize(); ++i) {
            int id = p.getNeighboringProvinces(i);
            if (id == origin) continue;
            Province next = FrontlineRules.province(id);
            if (next == null || next.getSeaProvince()) continue;
            if (ArmyStrategy.hostile(country, next)) ++threats;
            else if (world.safe(id)) ++onward;
        }
        int owner = p.getCivID();
        int[] countries = {country, owner};
        for (int i = 0; i < countries.length; i++) {
            int side = countries[i];
            if (i != 0 && (side == country || !FrontlineRules.valid(side) || !CFG.game.isAlly(country, side))) continue;
            if (!DivisionRuntime.active(side)) continue;
            for (Object row : DivisionModel.at(DivisionRuntime.state(side), to)) {
                DivisionModel$Division d = (DivisionModel$Division) row;
                if (d.province != to || d.men <= 0 || d.moving || Land397l.pending(d)) continue;
                if (Organization399s28.ready(d)) ++guard;
                else ++routed;
            }
        }
        boolean contested = targets.contains(to) || Land397l.contact(to, country) != null;
        int risk = contested ? (guard == 0 ? 3 : 2) : (threats > 0 && guard == 0 ? 1 : 0);
        double quality = (world.supplied(to) ? 28 : 0) + (world.connected(to) ? 12 : 0)
                + (guard == 0 ? 0 : 24 + 3 * Math.min(guard, 4))
                + 3 * Math.min(onward, 4) - (onward == 0 ? 14 : 0) - 5 * threats;
        return new Exit(risk, quality, routed);
    }

    int choose(DivisionModel$Division d, List<Integer> legal) {
        int pick = -1;
        Exit best = null;
        double score = -Double.MAX_VALUE;
        for (int to : legal) {
            Exit e = exits.get(to);
            if (e == null) {
                e = survey(to);
                if (e == null) continue;
                exits.put(to, e);
            }
            // Never saturate congestion. Only compare the load inside the
            // safest available tier, so crowds do not force a doomed route.
            double candidate = e.quality - e.routed * 4.0;
            if (best == null || e.danger < best.danger || (e.danger == best.danger
                    && (candidate > score || candidate == score && to < pick))) {
                pick = to;
                best = e;
                score = candidate;
            }
        }
        if (best == null) return DivisionManeuver.destination(country, d, legal);
        ++best.routed;
        return pick;
    }
}
