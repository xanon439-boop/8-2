package age.of.civilizations2.jakowski.lukasz;

/** Vehicle equivalents consumed immediately by FuelLogistics.fuelForVehicles. */
final class FieldSupport399s28 {
    private static final int HOSPITAL = 3, LOGISTICS = 4;
    private static final int TRUCK = 2, ARMOR = 3, KIT = 4;
    private static final ThreadLocal<double[]> VEHICLES = new ThreadLocal<>();

    private FieldSupport399s28() {}

    static double[] deployed(DivisionModel$Division d, double[] equipment) {
        return vehicles(d.template, d.men, equipment);
    }

    static double[] nominal(DivisionModel$Template t, double[] equipment) {
        // The caller has already computed the full-strength recipe.
        return vehicles(t, -1, equipment);
    }

    private static double[] vehicles(DivisionModel$Template t, int men, double[] equipment) {
        boolean[] support = t.support;
        if (support == null || support.length <= HOSPITAL || t.line == null
                || equipment == null || equipment.length <= ARMOR) return equipment;
        boolean logistics = support.length > LOGISTICS && support[LOGISTICS];
        if (!logistics && !support[HOSPITAL]) return equipment;

        // recipeOf is a read-only lookup. Neither AI estimates nor template
        // previews may use categoryReady, which synchronizes old inventories.
        Equipment$Recipe recipe = Equipment.recipeOf(t);
        double total = recipe.base[TRUCK];
        if (total <= 0) return equipment;
        double auxiliary = (support[HOSPITAL] ? Equipment.SUPPORT[HOSPITAL][TRUCK] : 0)
                + (logistics ? Equipment.SUPPORT[LOGISTICS][TRUCK] : 0);
        double trucks = Equipment.clean(equipment[TRUCK]);
        double factor = 1;
        if (logistics) {
            double scale = men < 0 ? 1 : men / (double) Math.max(1, recipe.men);
            double kit = equipment.length > KIT ? Equipment.clean(equipment[KIT]) : 0;
            double ready = Math.min(trucks / (total * scale), kit / (recipe.base[KIT] * scale));
            factor -= .05 * Math.min(1, ready);
        }

        // The original calculator reads only these two entries. Keep the
        // division's inventory and the cached recipe untouched.
        double[] result = VEHICLES.get();
        if (result == null) {
            result = new double[ARMOR + 1];
            VEHICLES.set(result);
        }
        result[TRUCK] = trucks * (Math.max(0, total - auxiliary) / total) * factor;
        result[ARMOR] = Equipment.clean(equipment[ARMOR]) * factor;
        return result;
    }
}
