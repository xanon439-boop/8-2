package age.of.civilizations2.jakowski.lukasz;

final class ConvoyTrade399s {
    private static final double EPSILON = 1e-9;

    private ConvoyTrade399s() {}

    static void capture(int civ, CampaignTrade$Result period) {
        period.convoyOutputBonus = Law341.factoryBonus(civ) - 1.0;
    }

    static double rate(CampaignTrade$Result period) {
        if (period == null || period.broken) return 0;
        double utilization = period.line(MaterialAllocation.DOCK);
        if (!(utilization > 0)) return 0;
        return Math.min(1.0, utilization) * Math.max(0, 1.0 + period.convoyOutputBonus);
    }

    static int shifts(int booked, int orders, double work) {
        if (booked <= 0) return 0;
        return Math.min(orders, (int) Math.floor(work + EPSILON));
    }

    static double fraction(double work) {
        return Math.max(0, work - Math.floor(work + EPSILON));
    }

    static int window(int orders, int operational, double rate) {
        return Math.min(orders, (int) Math.ceil(operational * Math.max(1.0, rate)));
    }
}
