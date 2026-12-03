package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.JsonValue;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static Toast toast;
    static Ideologies_Manager ideologiesManager = new Ideologies_Manager();
    static int TEXT_HEIGHT = 20;
    static boolean RANDOM_FILL, RANDOM_PLACMENT, SANDBOX_MODE, TOTAL_WAR_MODE;

    static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return stream.readObject();
        }
    }
}

class Civilization {
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    final List<Integer> lProvinces = new ArrayList<>();
    int iNumOfProvinces;
    final int id;
    final String tag;

    Civilization(int id, String tag) {
        this.id = id;
        this.tag = tag;
    }

    public final void addProvince_Just(int id) {
        throw new AssertionError();
    }

    public final int getNumOfProvinces() {
        throw new AssertionError();
    }

    public String getCivTag() {
        return tag;
    }

    public String getCivName() {
        return tag;
    }

    public int getIdeologyID() {
        return 0;
    }

    public int getCapitalProvinceID() {
        return 0;
    }

    public int getRankPosition() {
        return id - 1;
    }

    public long countPopulation() {
        return 0;
    }
}

class Save_Civ_GameData {
    ScenarioSetup.Data scenarioInitialSetup;
}

class ResourceDeposits {
    static String stableGeometry(Game game) {
        return "afe27708bf02fd6";
    }

    static String mapKey(Game game) {
        return "Earth:" + game.getProvincesSize();
    }
}

class Province {
    public String getName() {
        return "首都";
    }
}

class AoCMap {
    public int getActiveMapID() {
        return 0;
    }

    public int getNumOfMaps() {
        return 1;
    }

    public String getFile_ActiveMap_Path() {
        return "Earth/";
    }
}

class Game {
    final Game_Scenarios scenarios = new Game_Scenarios();
    List<Civilization> civs;
    int scenarioId;
    final AtomicBoolean isProvinceLoading2 = new AtomicBoolean(false);

    public boolean isProvinceLoading() {
        return false;
    }

    public int getProvincesSize() {
        return 6596;
    }

    public int getScenarioID() {
        return scenarioId;
    }

    public int getCivsSize() {
        return civs.size();
    }

    public Civilization getCiv(int id) {
        return civs.get(id);
    }

    public Province getProvince(int id) {
        return new Province();
    }

    public Game_Scenarios getGameScenarios() {
        return scenarios;
    }
}

class Game_Scenarios {
    final List<String> lScenarios_TagsList =
            List.of("unused", "first", "second", "another", "kaissreich");
    final List<Boolean> isInternal = List.of(true, true, true, true, true);

    public String getScenarioTag(int id) {
        return lScenarios_TagsList.get(id);
    }

    public boolean getScenarioIsInternal(int id) {
        return isInternal.get(id);
    }
}

class Ideologies_Manager {
    public Ideology getIdeology(int ignored) {
        return new Ideology();
    }
}

class Ideology {
    public String getName() {
        return "家长制";
    }
}

class PartyPolitics {
    static class State {}

    static State existing(Civilization c) {
        return null;
    }

    static State opening(Civilization c) {
        return null;
    }
}

class IndustryRules {
    static int physical(int id, boolean military) {
        return id == 74 ? (military ? 2 : 3) : 0;
    }
}

class KrOpeningPopulation {
    static boolean enabled(Game game) {
        return true;
    }

    static int targetFor(String tag) {
        throw new AssertionError();
    }
}

class Stats398e {
    static int custom(Civilization c) {
        throw new AssertionError();
    }
}

class Pick368 {
    static int cacheCiv = -1, cacheScenario = -1, scenarioLoaded = -1, page, wrapWidth, bookPage;
    static boolean krPreview, populationPreview, details, pressed, loaded;
    static Game loadedGame;
    static Object loadedMap;
    static JsonValue cfg, cacheInfo;
    static String cacheSpirits, cacheFocus;
    static PartyPolitics.State cacheParty;
    static int[] cacheFac;
    static float[] pie;
    static String[] cacheRows;
    static final List<Object> hits = new ArrayList<>();
    static final List<Integer> featured = new ArrayList<>();
    static final Color GOLD = new Color(), SUB = new Color(), TEXT = new Color();

    static void cache(int civId) {
        throw new AssertionError();
    }

    static void load() {
        throw new AssertionError();
    }

    static int find(String tag) {
        throw new AssertionError();
    }

    static int find1(String tag) {
        throw new AssertionError();
    }

    static int[] factories0(int civId) {
        throw new AssertionError();
    }

    static String people(Civilization c) {
        throw new AssertionError();
    }

    static JsonValue country(int id) {
        return null;
    }

    static String spirits(Civilization c) {
        return "";
    }

    static String focuses(int id) {
        return "";
    }

    static void buildParties() {}
}

class Kr373 {
    static int tab, infoTab373, infoWidth373, infoFont373, infoPad373;
    static Civilization infoCiv373;
    static Object infoSource373, infoParties373;
    static final List<String> rows = new ArrayList<>();

    static void capture(Civilization c) {
        prepareUiRows373(c, 400);
    }

    private static void prepareUiRows373(Civilization c, int width) {
        throw new AssertionError();
    }

    private static void resetUiPages373() {
        rows.clear();
        infoCiv373 = null;
    }

    private static int p() {
        return 8;
    }

    private static String stabilityRow(Civilization c) {
        return "稳定度（测试外壳）";
    }

    private static ScenarioSetup.Data setup(Civilization c) {
        return null;
    }

    private static List<String> spiritNames(Civilization c, ScenarioSetup.Data setup) {
        return List.of();
    }

    private static void line373(String row, int width, Color front, Color back) {
        rows.add(row);
    }

    private static void partyLines373(int width) {}

    static void militaryRows(Civilization c, List<String> rows) {}
}
