package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;

import java.io.*;
import java.util.*;

class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static Toast toast;
    static boolean FILL_THE_MAP, LOGS;
    static int FOG_OF_WAR;

    static void exceptionStack(Throwable e) {
        System.out.println("logged " + e);
    }

    static Ideologies_Manager ideologiesManager = new Ideologies_Manager();

    static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        try (ObjectInputStream stream =
                new UTF8ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return stream.readObject();
        }
    }

    static void initCreateScenario_TechnologyLevelsByContinents_Civ() {}

    static void addCreateScenario_TechnologyLevelsByContinents_Civ(List<?> data) {}

    static Color getRandomColor() {
        return new Color(1, 1, 1, 1);
    }

    static Color getColorMixed(Color a, Color b) {
        return a;
    }

    static boolean isAndroid() {
        return true;
    }
}

class AoCMap {
    String activePath = "Earth/";
    String shape = "afe27708bf02fd6";

    String getFile_ActiveMap_Path() {
        return activePath;
    }

    int getActiveMapID() {
        return 0;
    }

    int getMapNumOfProvinces(int id) {
        return CFG.game.getProvincesSize();
    }

    Map_BG getMapBG() {
        return new Map_BG();
    }
}

class Game {
    List<Province> provinces = new ArrayList<>();

    Province getProvince(int p) {
        if (p >= provinces.size()) System.out.println("observed map overflow at " + p);
        return provinces.get(p);
    }

    int getScenarioID() {
        return 0;
    }

    final java.util.concurrent.atomic.AtomicBoolean isProvinceLoading2 =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    boolean isProvinceLoading() {
        return false;
    }

    Game_Scenarios scenario;

    Game_Scenarios getGameScenarios() {
        return scenario;
    }

    List<Civilization> civilizations = new ArrayList<>();

    Civilization getCiv(int i) {
        return civilizations.get(i);
    }

    int getCivsSize() {
        return civilizations.size();
    }

    int getProvincesSize() {
        return provinces.size();
    }

    void buildCivilizationsRegions() {}

    Civilization getNeutralCivilization() {
        return new Civilization("neutral", 0, 0, 0, -1, 0);
    }
}

class Civilization {
    int cap;
    final List<Integer> provinces = new ArrayList<>();
    final String tag;

    Civilization(String tag, int r, int g, int b, int cap, int id) {
        this.tag = tag;
        this.cap = cap;
    }

    int getCapitalProvinceID() {
        return cap;
    }

    String getCivTag() {
        return tag;
    }

    int getIdeologyID() {
        return 0;
    }

    void setCivID(int i) {}

    void setCapitalProvinceID(int id) {
        cap = id;
    }

    void addProvince_Just(int id) {
        provinces.add(id);
    }

    void clearProvinces_FillTheMap(boolean keepCapital) {
        provinces.clear();
        if (keepCapital && cap >= 0) provinces.add(cap);
    }

    int getNumOfProvinces() {
        return provinces.size();
    }

    void setProvinceOpeningMood(int i) {}

    void setMoney(long i) {}
}

class HubSupply {
    static void stage(Scenario_GameData g) {}
}

class ScenarioWarSupport {
    static void apply(Scenario_GameData g, int i, Civilization c) {}
}

class Ideologies_Manager {
    String getRealTag(String tag) {
        return tag;
    }

    int getIdeologyID(String tag) {
        return 0;
    }

    Ideology getIdeology(int id) {
        return new Ideology();
    }
}

class Ideology {
    int CAN_BECOME_CIVILIZED = 0;
}

class Game_Calendar {
    static float COLONIZATION_TECH_LEVEL;
    static int CURRENT_AGEID;
    static boolean ENABLE_COLONIZATION, ENABLE_COLONIZATION_NEUTRAL_PROVINCES;
}

class FuelStorage {
    static void invalidateCapacity() {}
}

class WarBriefing {
    static void invalidateControl() {}
}

class Rail361 {
    static void routesChanged() {}
}

class SupplyRules {
    static void invalidate() {}
}

class Map_BG {
    void disposeMinimapOfCivilizations() {}
}

class ResourceDeposits {
    static String stableGeometry(Game game) {
        return CFG.map.shape;
    }

    static String mapKey(Game game) {
        return CFG.map.activePath.replace("/", "") + ":" + game.getProvincesSize();
    }
}
