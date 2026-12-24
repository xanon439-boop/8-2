package age.of.civilizations2.jakowski.lukasz;

final class Recovery43 {
    private Recovery43() {}

    static double normal(double adjusted, double current, double cap, boolean threatened) {
        return normal(adjusted, current, cap, threatened, 24.0);
    }

    // As with normal(adjusted), callers must first pass skipNormal.
    static double normal(double adjusted, double current, double cap, boolean threatened, double hours) {
        return gain(Recovery399s25.normal(adjusted), current, cap, threatened, false, hours);
    }

    static double normal(DivisionModel$Division d, DivisionModel$Resources resources,
                         int country, double adjusted, double hours) {
        if (d.moving || Recovery399s25.skipNormal(d, resources)) return 0.0;
        double cap = d.cap();
        double rate = Recovery399s25.normal(adjusted) * distanceFactor(country, d.province);
        return gain(rate, d.stability, cap,
                d.stability < cap * 0.25 && threatened(country, d.province), false, hours);
    }

    // Only consult the published snapshot. stationFor reads nodes or the foreign station map.
    static double distanceFactor(int country, int id) {
        SupplyNetwork net = SupplyNetwork.published;
        Game game = CFG.game;
        if (game == null || net == null || SupplyNetwork.publishedGame != game
                || net.nodes == null || id < 0 || id >= net.nodes.length
                || id >= game.getProvincesSize()) return 1.0;
        Province p = game.getProvince(id);
        if (p == null) return 1.0;
        int owner = p.getCivID();
        if (country <= 0) country = owner;
        if (country <= 0) return 1.0;
        int distance;
        if (country == owner) {
            byte[] distances = net.replacementDistances;
            if (net.nodes[id] < 0 || net.nodes[id] >= net.nodes.length
                    || distances == null || id >= distances.length) return 1.0;
            distance = distances[id];
        } else {
            java.util.Map<?, ?> guests = net.guestStations;
            if (guests == null) return 1.0;
            Object entry = guests.get(((long) country << 32) | (id & 0xffffffffL));
            if (!(entry instanceof SupplyNetwork$Station)) return 1.0;
            SupplyNetwork$Station station = (SupplyNetwork$Station) entry;
            if (station.hub < 0 || station.hub >= net.nodes.length
                    || net.stationFor(country, id) != station.hub) return 1.0;
            distance = station.distance;
        }
        return distance == 11 || distance == 12 ? Logistics399s36.orgRecoveryFactor(distance) : 1.0;
    }

    // Rate already includes supply. Only time spent below the threshold earns a bonus.
    static double gain(double rate, double current, double cap, boolean threatened,
                       boolean busy, double hours) {
        if (busy || !(hours > 0.0 && rate > 0.0 && cap > current)) return 0.0;
        double base = rate * hours / 72.0;
        double gap = Math.max(0.0, cap * 0.25 - current);
        double m = threatened ? 1.5 : 3.0;
        return Math.min(cap - current, base + Math.min(base * (m - 1.0), gap * (m - 1.0) / m));
    }

    private static boolean enemy(int country, int other) {
        return other > 0 && other != country && CFG.game.getCivsAtWar(country, other);
    }

    static boolean threatened(int country, int province) {
        Province here = FrontlineRules.province(province);
        if (here == null || CFG.game == null) return true;
        if (country <= 0) country = here.getCivID();
        if (country <= 0) return true;
        for (int i = 0, n = here.getNeighboringProvincesSize(); i < n; i++) {
            Province p = FrontlineRules.province(here.getNeighboringProvinces(i));
            if (p == null) continue;
            if (enemy(country, p.getCivID())) return true;
            for (int j = 0, count = p.getCivsSize(); j < count; j++) {
                if (enemy(country, p.getCivID(j)) && p.getArmy(j) > 0) return true;
            }
        }
        return false;
    }
}
