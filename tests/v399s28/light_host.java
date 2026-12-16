package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Headless map for Light397.cities()/lights(). Keep all cities in file order
// in one non-sea province. No camera, GL context, rails or combat flashes.
class CFG {
    static final Game game = new Game();
    static final AoCMap map = new AoCMap();
    static float DENSITY = 1;
}

class Rivers395 {
    static double[] fitY;
    static double[] fitX = {2084.37344716};
    static boolean ready() { return fitY != null; }
}

class AoCMap {
    String path = "Earth/";
    String getFile_ActiveMap_Path() { return path; }
    Map_BG getMapBG() { return new Map_BG(); }
}

class Map_BG {
    int getWidth_Real() { return 4440; }
    int getHeight_Real() { return 2600; }
    int getMapScale() { return 1; }
    int getWidth() { return 8192; } // Keep off-map controls, avoid wrapped copies.
}

class Game {
    final Province province = new Province();
    int getProvincesSize() { return 1; }
    Province getProvince(int id) { return province; }
}

class Province {
    Save_Provinces_GameData saveProvinceData;
    final List<City> cities = new ArrayList<>();
    boolean occupied;
    boolean isOccupied() { return occupied; }
    boolean getSeaProvince() { return false; }
    int getCitiesSize() { return cities.size(); }
    City getCity(int id) { return cities.get(id); }
}

class City {
    final int x, y, level, rank;
    City(int x, int y, int level, int rank) {
        this.x = x;
        this.y = y;
        this.level = level;
        this.rank = rank;
    }
    int getPosX() { return x; }
    int getPosY() { return y; }
    int getCityLevel() { return level; }
}

class Images {
    static int city = 1, city2 = 2, city3 = 3, city4 = 4;
}

class Rail361 { static int version; }
class Game_Calendar { static int TURN_ID; }

class DivisionMap {
    static Map<?, ?> COMBATS;
    static Object combatSession;
}

class Button_DayNight399a {
    static boolean blackoutEnabled() { return true; }
    static float cityLightsMul() { return 1; }
    static float cityLightsSizeMul() { return 1; }
}

class LightFlow397j {
    static int combinedDayKey(int day) { return Game_Calendar.TURN_ID; }
}

class Rules397k {
    // Give all sites the same solar altitude for controlled day and night passes.
    static double sun;
    static double east(int index, float north, float x) { return sun; }
}
