package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

class CFG {
    static Game game;
    static AoCMap map;
    static boolean RANDOM_FILL, RANDOM_PLACMENT, SANDBOX_MODE, TOTAL_WAR_MODE;
}

class Game {
    final Game_Scenarios scenarios = new Game_Scenarios();
    final Civilization[] countries = {
        null, new Civilization("GER_保"), new Civilization("UNCONFIGURED"), new Civilization("OTHER")
    };
    protected int getScenarioID() { return 0; }
    protected Game_Scenarios getGameScenarios() { return scenarios; }
    protected Civilization getCiv(int id) { return countries[id]; }
    protected int getCivsSize() { return countries.length; }
}

class Game_Scenarios {
    final List<String> lScenarios_TagsList = new ArrayList<>(List.of("kaissreich"));
    final List<Boolean> isInternal = new ArrayList<>(List.of(false));
    protected String getScenarioTag(int id) { return lScenarios_TagsList.get(id); }
    protected boolean getScenarioIsInternal(int id) { return isInternal.get(id); }
}

class AoCMap {
    String path = "Earth/";
    int activeMapID;
    int mapCount = 1;
    protected int getActiveMapID() { return activeMapID; }
    protected int getNumOfMaps() { return mapCount; }
    protected String getFile_ActiveMap_Path() { return path; }
}

class Civilization {
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    final String tag;
    Civilization(String tag) { this.tag = tag; }
    public String getCivTag() { return tag; }
    public int getNumOfProvinces() { return 2; }
    public long countPopulation() { return 2_000; }
}

class CivilConflictIdentity281 {
    static String tag(Civilization civ) { return civ.getCivTag().toLowerCase(Locale.ROOT); }
}

class Save_Civ_GameData {
    ScenarioSetup.Data scenarioInitialSetup;
    PartyPolitics.State partyPolitics184;
}

class ScenarioSetup {
    static class Data {
        int population398e;
        PartyPolitics.State partyOpening185;
    }
}

class KrOpeningPopulation {
    static boolean enabled(Game game) { throw new AssertionError(); }
}

class Pick368 {
    static boolean loaded, details, pressed, populationPreview;
    static Game loadedGame;
    static Object loadedMap;
    static int scenarioLoaded, bookPage, cacheCiv;
    static JsonValue cfg;
    static ScenarioOpeningFiles bookmarkFile;
    static final List<Integer> featured = new ArrayList<>();
    static final List<int[]> hits = new ArrayList<>();
    static void load() { throw new AssertionError(); }
    static String people(Civilization civ) { throw new AssertionError(); }
    static int find(String tag) { return -1; }
}

class Stats398e {
    static int custom(Civilization civ) { throw new AssertionError(); }
}

class PartyScenario {
    static void apply(ScenarioSetup.Data d, Civilization civ) { throw new AssertionError(); }
    private static PartyPolitics.State opening(ScenarioSetup.Data d) { throw new AssertionError(); }
}

class NavalRules {
    static final Map<Integer, SavedState> STATES = new HashMap<>();
    static void ensureZones() {}
    static int countPorts(int civ) { return 3; }
    static SavedState state(int civ) { throw new AssertionError(); }
    static class SavedState {
        int dockyards, country257;
        int[] reserve = new int[4];
        int[] lines = new int[4];
    }
}

class CampaignRepairs {
    static void rekeyFleets(NavalRules.SavedState state) {}
}

class FrontlineRules {
    static boolean valid(int civ) { return civ > 0; }
}

class IndustryRules {
    static final Country[] countries = {null, new Country(), new Country(), new Country()};
    static class Country { NavalRules.SavedState persistedNaval; }
    static Country country(int civ) { return countries[civ]; }
}
