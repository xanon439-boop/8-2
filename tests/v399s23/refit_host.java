package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonValue;
import java.util.HashMap;
import java.util.Map;

/** Headless map, file and resource adapters. The scenario parser, unit model, equipment,
 * manpower debits/credits from refits, template choice and AI come from the DEX exports. */
class CFG {
    static Game game;
    static boolean SPECTATOR_MODE;
}
class Game_Calendar {
    static int TURN_ID, currentYear = 1942;
}
class Game {
    boolean war, player;
    Civilization[] civs = {null, new Civilization(), new Civilization()};
    Map<Integer, Province> cells = new HashMap<>();
    int getScenarioID() { return 0; }
    int getCivsSize() { return civs.length; }
    int getProvincesSize() { return 100; }
    Civilization getCiv(int id) { return civs[id]; }
    Province getProvince(int id) { return cells.get(id); }
    boolean getCivsAtWar(int a, int b) { return war && a != b; }
    boolean isAlly(int a, int b) { return a == b; }
    int getMilitaryAccess(int a, int b) { return 0; }
}
class Civilization {
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    int getCivID() { return CFG.game.getCiv(1) == this ? 1 : 2; }
    boolean getControlledByPlayer() { return CFG.game.player && getCivID() == 1; }
    boolean isAtWar() { return CFG.game.war; }
}
class Save_Civ_GameData {
    IndustryRules.Country industry = new IndustryRules.Country();
    DivisionModel.State divisionState = new DivisionModel.State();
    Research.State researchProjects;
    long mpCommitted, mpEventSpent, mpEventAdjustment;
}
class Province {
    int owner;
    int[] neighbors;
    Province(int id, int... adjacent) { owner = id; neighbors = adjacent; }
    int getCivID() { return owner; }
    int getCivsSize() { return 0; }
    boolean getSeaProvince() { return false; }
    int getWasteland() { return -1; }
    int getNeighboringProvincesSize() { return neighbors.length; }
    int getNeighboringProvinces(int i) { return neighbors[i]; }
}
class CountryControl {
    static int player(int civ) { return CFG.game.getCiv(civ).getControlledByPlayer() ? 0 : -1; }
}
class ScenarioOpeningFiles {
    static JsonValue economy;
    ScenarioOpeningFiles(Game game, int id, String file, boolean campaign) {
        if (!file.equals("_ECONOMY.json")) throw new AssertionError(file);
    }
    boolean matches(Game game, int id) { return true; }
    JsonValue read() { return economy; }
}
class IndustryWork370 {
    static double factories(int id, boolean military) { return 40; }
}
class ManpowerSupport {
    static int available(Civilization civ) { return (int)(2000000 - civ.civGameData.mpCommitted); }
    static void change(Civilization civ, long delta) { civ.civGameData.mpCommitted += delta; }
}
class WarDiplomacyRules {
    static boolean isDmzFor(int id, int cell) { return false; }
}
class SupplyRules {
    static int limitReinforcements(int cell, int request) { return request; }
    static void reinforced(int cell, int count) {}
    static boolean connected;
    static boolean canReceiveReinforcements(Province p) { return connected; }
    static boolean isSupplied(Province p) { return connected; }
}
class SupplyNetwork {
    static Game publishedGame;
    static SupplyNetwork published;
    final int[] nodes = new int[100];
    final float[] coverage = {1};
    final byte[] replacementDistances = new byte[100];
    static float shortageFraction(int cell) { return 0; }
    static boolean stationSupplied(int id, Province p, boolean flag) { return SupplyRules.connected; }
    static boolean routeHasSupply(DivisionRuntime.World world, int cell) { return SupplyRules.connected; }
}
class TurnWork370 {
    static int fronts(Game game, int id) { return game.war ? 1 : 0; }
}
class Research {
    static Map<String, Object> catalog = new HashMap<>();
    static class State { java.util.Set<String> done = new java.util.HashSet<>(); }
    static State state(int civ) { return new State(); }
}
