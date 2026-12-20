package age.of.civilizations2.jakowski.lukasz;

final class Recovery43 {
    private Recovery43() {}

    static double normal(double adjusted, double current, double cap, boolean threatened) {
        return normal(adjusted, current, cap, threatened, 72.0);
    }

    // As with normal(adjusted), callers must first pass skipNormal.
    static double normal(double adjusted, double current, double cap, boolean threatened, double hours) {
        return gain(Recovery399s25.normal(adjusted), current, cap, threatened, false, hours);
    }

    static double normal(DivisionModel$Division d, DivisionModel$Resources resources,
                         int country, double adjusted, double hours) {
        if (d.moving || Recovery399s25.skipNormal(d, resources)) return 0.0;
        double cap = d.cap();
        return normal(adjusted, d.stability, cap,
                d.stability < cap * 0.25 && threatened(country, d.province), hours);
    }

    // Rate already includes supply. Only time spent below the threshold earns a bonus.
    static double gain(double rate, double current, double cap, boolean threatened,
                       boolean busy, double hours) {
        if (busy || !(hours > 0.0 && rate > 0.0 && cap > current)) return 0.0;
        double base = rate * hours / 72.0;
        double gap = Math.max(0.0, cap * 0.25 - current);
        double m = threatened ? 2.0 : 4.0;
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
