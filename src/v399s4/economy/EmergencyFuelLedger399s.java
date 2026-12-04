package age.of.civilizations2.jakowski.lukasz;

final class EmergencyFuelLedger399s {
    private EmergencyFuelLedger399s() {}

    static void posted(IndustryRules$Country country, double amount) {
        // The purchase holds the country lock through stock posting, adoption and bookkeeping.
        Fuel391$Period period = Fuel391.period(country, Game_Calendar.currentTurn());
        if (period == null) return;
        period.requisition399s4 += amount;
        country.fuelRevision391++;
    }

    static void describe(StringBuilder text, Fuel391$Period period) {
        if (period.requisition399s4 > 0) {
            text.append(" · 征购 ").append(Fuel391.number(period.requisition399s4));
        }
    }
}
