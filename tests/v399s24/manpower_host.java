package age.of.civilizations2.jakowski.lukasz;

/** Headless map and supply endpoints. Both sides run the exported save data,
 * upkeep, divisions, equipment, manpower and occupation calculations. */
class CFG {
    static Game game;
    static boolean SPECTATOR_MODE;
}
class Game_Calendar {
    static int TURN_ID, currentYear = 1942;
}
class Game {
    final Civilization[] civs;
    final Province[] cells;
    int visits, populations;
    Game(int n) {
        civs = new Civilization[] {null, new Civilization(1, 0, n), new Civilization(2, n, n)};
        cells = new Province[n * 2];
        for (int i = 0; i < cells.length; i++) cells[i] = new Province(1 + i / n);
    }
    int getScenarioID() { return 0; }
    int getCivsSize() { return civs.length; }
    int getProvincesSize() { return cells.length; }
    Civilization getCiv(int id) { return civs[id]; }
    Province getProvince(int id) { visits++; return cells[id]; }
    boolean getCivsAtWar(int a, int b) { return false; }
    boolean isAlly(int a, int b) { return a == b; }
    int getMilitaryAccess(int a, int b) { return 0; }
}
class Civilization {
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    final int id, first;
    int count;
    Civilization(int id, int start, int n) {
        this.id = id;
        first = start;
        count = n;
        civGameData.divisionState = new DivisionModel.State();
        civGameData.industry = new IndustryRules.Country();
        civGameData.iConscriptionLaw = 4;
    }
    int getCivID() { return id; }
    int getNumOfProvinces() { return count; }
    int getProvinceID(int i) { return first + i; }
    int getRecruitArmySize() { return 0; }
    boolean getControlledByPlayer() { return false; }
    boolean isAtWar() { return false; }
}
class Province {
    int owner, original;
    Province_Core core = new Province_Core();
    Province_Population people = new Province_Population();
    Save_Provinces_GameData saveProvinceData;
    Province(int id) {
        owner = original = core.id = id;
        people.value = id * 1000000;
    }
    int getCivID() { return owner; }
    int getTrueOwnerOfProvince() { return original; }
    Province_Core getCore() { return core; }
    Province_Population getPopulationData() { return people; }
    int getCivsSize() { return 0; }
    boolean getSeaProvince() { return false; }
    int getWasteland() { return -1; }
    int getNeighboringProvincesSize() { return 0; }
}
class Province_Core {
    int id;
    boolean getHaveACore(int civ) { return id == civ; }
}
class Province_Population {
    int value;
    int getPopulation() { CFG.game.populations++; return value; }
}
class SupplyRules {
    static Runnable callback;
    static int limitReinforcements(int cell, int request) { return request; }
    static void reinforced(int cell, int count) {}
    static boolean canReceiveReinforcements(Province p) { return true; }
    static boolean isSupplied(Province p) {
        if (callback != null) {
            Runnable call = callback;
            callback = null;
            call.run();
        }
        return true;
    }
}
class SupplyNetwork {
    static Game publishedGame;
    static SupplyNetwork published;
    final int[] nodes = new int[2000];
    final float[] coverage = {1};
    final byte[] replacementDistances = new byte[2000];
    static float shortageFraction(int cell) { return 0; }
    static boolean stationSupplied(int id, Province p, boolean flag) { return flag; }
    static boolean routeHasSupply(DivisionRuntime.World world, int cell) { return true; }
}
class CatalogFilesAuthority {
    static void research() {}
    static void legacy(Research.State s) {}
}
