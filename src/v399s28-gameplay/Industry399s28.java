package age.of.civilizations2.jakowski.lukasz;

/** Production-line experience. The existing settlement owns all stock and rollback. */
final class Industry399s28 implements java.util.Comparator<IndustryRules$Factory> {
    private final double ceiling;

    private Industry399s28(int civ) {
        ceiling = IndustryResearch399s28.cap(civ);
    }

    // Replace the previous stateless comparator so equally capped factories
    // retain production order, even if a legacy save recorded different values.
    static java.util.Comparator<IndustryRules$Factory> order(int civ) {
        return new Industry399s28(civ);
    }

    @Override public int compare(IndustryRules$Factory a, IndustryRules$Factory b) {
        return Double.compare(limited(a, ceiling), limited(b, ceiling));
    }

    private static double limited(IndustryRules$Factory factory, double cap) {
        if (!factory.military || factory.product < 0 || factory.product > 4) return factory.efficiency;
        return IndustryRules.bound(factory.efficiency, 0.5, cap);
    }

    static double effective(int civ, IndustryRules$Factory factory) {
        return limited(factory, IndustryResearch399s28.cap(civ));
    }

    static double planned(int civ, int product, double efficiency) {
        if (product < 0 || product > 4) return efficiency;
        return IndustryRules.bound(efficiency, 0.5, IndustryResearch399s28.cap(civ));
    }

    // Only reached after the existing AI or player checks authorize a change.
    // switchLine retains the model write and the original cache invalidation.
    static void switchLine(int civ, IndustryRules$Factory factory, int model) {
        factory.efficiency = effective(civ, factory);
        Rifles350.switchLine(factory, model);
    }

    static void efficiency(int civ, IndustryRules$Factory factory) {
        if (factory == null || !factory.military || !(factory.health > 0.0)
                || Double.isInfinite(factory.health)) return;
        int product = factory.product;
        if (product < 0 || product > 5) return;
        double cap = product == 5 ? 1.0 : IndustryResearch399s28.cap(civ);
        if (factory.efficiency == cap) return;
        double supply = IndustryRules.bound(CampaignTrade.equipment(civ, product), 0.0, 1.0);
        if (supply <= 0.0) return;
        double current = IndustryRules.bound(factory.efficiency, 0.5, cap);
        if (current != factory.efficiency) {
            factory.efficiency = current;
            return;
        }
        // IndustrySettlement runs once per macro tick, covering three days.
        if (product == 5) {
            factory.efficiency = Math.min(1.0, current + 0.01 * supply);
            return;
        }
        double daily = 0.001 * cap * cap * supply;
        for (int day = 0; day < 3; day++) current = Math.min(cap, current + daily / current);
        factory.efficiency = current;
    }

    static double retained(double current) {
        double e = IndustryRules.bound(current, 0.5, 1.0);
        return Math.max(0.5, 0.8 * e);
    }

    // Once per pass. Calling available on an empty save would create research records.
    static int available(int civ) {
        IndustryRules$Country country = CampaignTrade.saved(civ);
        if (country == null) return 0;
        // Players only need a projection while their implicit legacy base is unknown.
        if ((country.rifleBase350 != 0 || country.rifleLegacy350a != null)
                && CountryControl.player(civ) >= 0) return 0;
        Research$State research = CFG.game.getCiv(civ).civGameData.researchProjects;
        if (research == null || research.done == null) return 0;
        return Rifles350.available(civ);
    }

    // Before sorting for demand allocation, reserve the first upgrade in the
    // production traversal. Re-evaluate against final assignments in forecast.
    static IndustryRules$Factory first(int civ, java.util.List<?> factories, int available) {
        if (available <= 0 || CountryControl.player(civ) >= 0) return null;
        for (int i = 0; i < factories.size(); i++) {
            IndustryRules$Factory factory = (IndustryRules$Factory) factories.get(i);
            if (factory.product == 0 && model(civ, factory, available) < available) return factory;
        }
        return null;
    }

    static boolean opening(int civ) {
        IndustryRules$Country country = CampaignTrade.saved(civ);
        return country != null && country.opening398o && Production398z.opening(civ, false);
    }

    static int model(int civ, IndustryRules$Factory factory, int available) {
        IndustryRules$Country country = CampaignTrade.saved(civ);
        if (country == null || factory == null) return 0;
        // Mirror initializeLegacy's implicit starting model without migrating the stock.
        if (factory.rifleLine350 == 0 && country.rifleBase350 == 0
                && country.rifleLegacy350a == null) return available;
        return Rifles350.model(country, factory);
    }
}
