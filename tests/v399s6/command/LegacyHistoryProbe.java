package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public final class LegacyHistoryProbe {
    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static Age age(int start, int end, int days) throws Exception {
        Age rule = TradeFixture.allocate(Age.class);
        TradeFixture.set(rule, "iAgeBeginningYear", start);
        TradeFixture.set(rule, "iAgeEndYear", end);
        TradeFixture.set(rule, "GAME_DAYS_PER_TURN", days);
        return rule;
    }

    private static String iso(int year, int month, int day) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day);
    }

    private static String actual() {
        return iso(Game_Calendar.currentYear, Game_Calendar.currentMonth, Game_Calendar.currentDay);
    }

    private static String reconstructed(int turn) {
        Calendar date = ResearchSettlement.date(turn);
        return iso(date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH));
    }

    private static String standardHistory(int turn) {
        List<Integer> date = Game_Calendar.backwardsDays(new ArrayList<>(List.of(Game_Calendar.currentDay,
                Game_Calendar.currentMonth, Game_Calendar.currentYear, Game_Calendar.CURRENT_AGEID)),
                Game_Calendar.TURN_ID - turn);
        return iso(date.get(2), date.get(1), date.get(0));
    }

    private static void opening(int year, int month, int day) throws Exception {
        Game_Scenarios rows = TradeFixture.allocate(Game_Scenarios.class);
        TradeFixture.set(rows, "lScenarios_TagsList", List.of("legacy-clock-test"));
        TradeFixture.set(rows, "lScenarios_Year", List.of(year));
        TradeFixture.set(rows, "lScenarios_Month", List.of(month));
        TradeFixture.set(rows, "lScenarios_Day", List.of(day));
        TradeFixture.set(CFG.game, "gameScenarios", rows);
        CFG.game.setScenarioID(0);
    }

    private static void test(int year, int month, int day, int age, float speed, String anchor,
                             String previousEstimate, boolean baseline) throws Exception {
        opening(year, month, day);
        Game_Calendar.currentYear = year;
        Game_Calendar.currentMonth = month;
        Game_Calendar.currentDay = day;
        Game_Calendar.CURRENT_AGEID = age;
        Game_Calendar.TURN_ID = 1;
        Game_Calendar.GAME_SPEED = speed;
        String before = actual();
        int oldSpan = CFG.gameAges.legacyTurnDays390(age);
        Game_Calendar.nextDays(oldSpan);
        Game_Calendar.TURN_ID++;
        require(actual().equals(anchor), "authentic forward step");

        Tempo390.loadClock(0);
        Tempo390.restoreLegacyDate399s5(TradeFixture.allocate(Save_GameData.class));
        String expected = baseline ? previousEstimate : before;
        require(reconstructed(1).equals(expected) && standardHistory(1).equals(expected), "migration history");
        System.out.printf("old %s + %d days -> %s, history/research previous=%s%n", before, oldSpan, anchor, expected);

        Game_Calendar.updateDateNextTurn();
        Game_Calendar.TURN_ID++;
        var header = TradeFixture.allocate(Save_GameData_1.class);
        TradeFixture.set(header, "tempoClock390", Tempo390.saveClock());
        TradeFixture.set(header, "legacyDay399s5", LegacyEconomyClock399s5.savedDay());
        TradeFixture.set(header, "legacySpeed399s5", LegacyEconomyClock399s5.savedSpeed());
        Tempo390.loadClock(Tempo390.saveClock());
        Tempo390.restoreLegacyDate399s5(header);
        require(reconstructed(2).equals(anchor) && reconstructed(1).equals(expected), "second load history");

        TradeFixture.set(CFG.game, "gameScenarios", null);
        int openingDate = PartyElections.date(year, month, day);
        CFG.game.campaignIdentity399s = new CampaignIdentity399s.Identity("Earth/", "legacy-clock-test",
                CampaignIdentity399s.LOCAL, openingDate, true);
        require(reconstructed(1).equals(expected), "restored opening identity without a live scenario row");

        CFG.game.campaignIdentity399s = null;
        require(reconstructed(1).equals(previousEstimate), "unverifiable history retains previous estimate");
    }

    public static void main(String[] args) throws Exception {
        new TradeFixture.Fixture(1, 0, 0, 0, 0, 0, 0f, 0f);
        TradeFixture.set(CFG.game, "iPlayersSize", 0);
        CFG.map = TradeFixture.allocate(AoCMap.class);
        TradeFixture.set(CFG.map, "sMAP_TAGS", List.of("Earth"));
        CFG.gameAges = TradeFixture.allocate(Game_Ages.class);
        TradeFixture.set(CFG.gameAges, "lAges", List.of(age(1861, 1918, 21), age(1919, 1956, 6)));
        TradeFixture.set(CFG.gameAges, "iAgesSize", 2);
        boolean baseline = args[0].equals("baseline");
        test(1919, 2, 10, 1, 1, "1919-02-16", "1919-02-10", baseline);
        test(1919, 1, 14, 1, 1, "1919-01-20", "1919-01-14", baseline);
        test(1918, 12, 30, 0, 1, "1919-01-20", "1919-01-14", baseline);
        test(1918, 12, 30, 0, 0.5f, "1919-01-09", "1919-01-06", baseline);
        System.out.println("PASS second load, restored campaign identity and unverifiable opening fallback");
    }
}
