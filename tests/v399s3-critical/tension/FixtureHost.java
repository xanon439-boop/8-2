package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.Map;

// Desktop substitutes for the campaign host and asset source. The interpreters,
// project queue, effect dispatch, and tension ledger come from the supplied DEX.
final class CFG {
    static AoCMap map;
    static Game game = new Game();
    static EventsManager eventsManager = new EventsManager();
    static void exceptionStack(Throwable error) { throw new AssertionError(error); }
    static String extraRandomTag() { return "fixture"; }
}

final class Game {
    TensionBalance.Snapshot campaignTension;
    CampaignIdentity399s.Identity campaignIdentity399s;
    Game_Scenarios getGameScenarios() { return null; }
    int getScenarioID() { return 0; }
    int getCivsSize() { return 3; }
    int getPlayersSize() { return 0; }
    War_GameData war;
    boolean getCivsAtWar(int a, int b) { return war != null; }
    void setCivRelation_OfCivB(int a, int b, float relation) {}
    int getWarsSize() { return war == null ? 0 : 1; }
    int getWarID(int a, int b) { return war == null ? -1 : 0; }
    War_GameData getWar(int id) { return war; }
    private final Civilization civilization = new Civilization();
    Civilization getCiv(int id) { return civilization; }
}

final class EventsManager {
    final Events_GameData eventsGD = new Events_GameData();
    int getEventsSize() { return eventsGD.lEvents.size(); }
    Event_GameData getEvent(int index) { return eventsGD.lEvents.get(index); }
    void addEvent(Event_GameData event) { eventsGD.lEvents.add(event); }
}

final class Game_Calendar {
    static int TURN_ID = 42;
    static int currentYear = 1936;
    static int currentMonth = 1;
    static int currentDay = 1;
    static int currentTurn() { return TURN_ID; }
}

final class IndustryRules {
    static final Map<Integer, Country> countries = new HashMap<>();
    static final class Country { Kr398g.State kr171g; int politicalPointsEncoded = 51; boolean persistedPpActive; }
    static Country country(int id) { return countries.computeIfAbsent(id, key -> new Country()); }
    static double freeWorkers(int id) { return 50; }
}

final class ScenarioContent398j {
    static final String SOURCE = new String("fixture");
    static String get() { return SOURCE; }
}

final class Civilization {
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    String getCivTag() { return "RUS"; }
    int getCivID() { return 1; }
    int getNumOfProvinces() { return 20; }
    int getRankPosition() { return 1; }
}
