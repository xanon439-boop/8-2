package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * JVM host for the DEX probes only. One owning country per province, adjacent land paths, no
 * technology, weather, generals, rivers, naval or fuel effects. SupplyNetwork provides a connected
 * network and the requested supplies up to the unit's carried stock. No sea transport, relief,
 * auto-redeployment or UI. BattlePlans, PlanOrders, DivisionAi, DivisionCombat, BattleAssessment,
 * MobileReserve and DivisionModel (including order creation) come from the DEX. Ownership changes
 * only when the engine calls its occupation callback.
 */
class CFG {
    static AoCMap map;
    static void setRender_3(boolean b) {}
    static Game_Action gameAction = new Game_Action();
    static Report_Data reportData;
    static boolean SPECTATOR_MODE;
    static Game game;
    static TerrainTypesManager terrainTypesManager;
}

class Game {
    boolean player = true;
    Game_Scenarios getGameScenarios() { return null; }
    int getScenarioID() { return -1; }
    Civilization getCurrentCiv() { return null; }
    Province empty = new Province(0);
    void updateDrawProvince(int i) {}
    int getWarID(int i, int j) { return -1; }
    int getMilitaryAccess(int c, int o) { return 0; }
    Civilization[] civs = {null, new Civilization(), new Civilization()};
    Map<Integer, Province> cells = new HashMap<Integer, Province>();
    boolean war = true;
    int getProvincesSize() { return 100; }
    int getCivsSize() { return civs.length; }
    Province getProvince(int i) { return cells.getOrDefault(i, empty); }
    Civilization getCiv(int i) { return civs[i]; }
    boolean getCivsAtWar(int c, int o) { return c != o && war; }
    boolean isAlly(int c, int o) { return c == o; }
    Player getPlayer(int n) { return new Player(); }
}

class Player {
    void setNoOrders(boolean n) {}
}

class Civilization {
    int getCivID() { return CFG.game.getCiv(1) == this ? 1 : 2; }
    String getCivTag() { return "TEST"; }
    int getNumOfProvinces() { return 2; }
    int getProvinceID(int index) { return 10 + index; }
    int getAllianceID() { return 0; }
    boolean getControlledByPlayer() { return CFG.game.player; }
    boolean isAtWar() { return CFG.game.war; }
    int getCapitalProvinceID() { return -1; }
    int getNumOfUnits() { return 100000; }
    void setNumOfUnits(int n) {}
    float getModifier_AttackBonus() { return 0; }
    float getModifier_DefenseBonus() { return 0; }
    float getModifier_AttackBonus_Leader() { return 0; }
    float getModifier_DefenseBonus_Leader() { return 0; }
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
}

class Save_Civ_GameData {
    Map armyHealth = new HashMap(), frontlineStates = new HashMap();
    IndustryRules.Country industry = new IndustryRules.Country();
    DivisionModel.State divisionState = new DivisionModel.State();
}

class Province {
    Save_Provinces_GameData saveProvinceData=new Save_Provinces_GameData();
    int getLevelOfFort() { return 0; }
    int getLevelOfSupply() { return 0; }
    int getLevelOfPort() { return 0; }
    boolean getIsCapital() { return false; }
    int getArmySize() { return getCivsSize(); }
    Province_Army getArmy_Obj(int index) { return new Province_Army(getCivID(index), getArmy(index)); }
    int getProvinceID() {
        for (Map.Entry<Integer, Province> e : CFG.game.cells.entrySet())
            if (e.getValue() == this) return e.getKey();
        return -1;
    }
    void updateArmy(int c, int a) {
        if (c == owner) men = a;
    }
    float getDevelopmentLevel() { return .50f; }
    int getCenterX() { return 1; }
    int getCenterY() { return 1; }
    int getShiftX() { return 0; }
    int getShiftY() { return 0; }
    boolean getDrawProvince() { return false; }
    int getArmyCivID(int c) { return owner == c ? men : 0; }
    int getNeighboringSeaProvincesSize() { return 0; }
    int owner;
    int[] neighbors;
    int men;
    Province(int o, int... n) {
        owner = o;
        neighbors = n;
    }
    int getCivID() { return owner; }
    int getCivID(int i) { return owner; }
    int getCivsSize() { return 1; }
    int getArmy(int i) { return men; }
    boolean getSeaProvince() { return false; }
    int getWasteland() { return -1; }
    int getNeighboringProvincesSize() { return neighbors.length; }
    int getNeighboringProvinces(int i) { return neighbors[i]; }
}

class CountryControl {
    static boolean human(int c) { return CFG.game.player && c == 1; }
    static int player(int c) { return human(c) ? 0 : -1; }
}

class Game_Calendar {
    static int TURN_ID = 45;
    static int currentTurn() { return TURN_ID; }
}

class WarDiplomacyRules {
    static double lostVPFraction(int civ) { return 0.5; }
    static void recordCombat(int a, int b, int c, double d, int e, boolean f) {}
    static int dmz;
    static boolean isDmzFor(int c, int i) { return i == dmz; }
}

class ArmyTransit {
    static boolean sea(int i) { return false; }
    static void underway(int c) {}
    static boolean crossing(int i, int j) { return false; }
    static boolean onMission() { return false; }
    static void reinforce(int c, BattlePlans.Plan p, DivisionModel.State s) {}
    static void guard(DivisionModel.Resources r, int a, int b) {}
    static void tag(DivisionModel.Resources r, DivisionModel.Order o) {}
}


class FerryRoutes399q {
    static int deploying(int c, BattlePlans.Plan p, DivisionModel.State s) { return 0; }
}

class CampaignTrade {
    static void invalidateCountryPreview(int c) {}
}

class TurnTiming {
    static void aiMove(int c, List<?> x) {}
    static void profileIn(int i) {}
    static void profileOut(int i) {}
}

class Research {
    static Map<String, Object> catalog = Collections.emptyMap();
    static class State {
        Set<String> done = new HashSet<>();
    }
    static State state(int civ) { return new State(); }
    static double effect(int id, int k) { return 0; }
    static double strength(DivisionCombat.Force f, boolean attack, double amount) { return amount; }
    static double shock(List<?> f, double amount) { return amount; }
}

class GeneralXp292 {
    static double combat(int c, DivisionModel.Division d, boolean a) { return 1; }
    static double estimate(int c, DivisionModel.Division d, boolean attack) { return 1; }
}

class NavalRules {
    static double shoreBombardment(int c, int p) { return 0; }
}

class RiverCombat397j {
    static void endDefense(double d){}
    static double beginDefense(List<?> f, int c){return 1;}
    static String note(List<?> f, int c) { return ""; }
    static double forceMultiplier(DivisionModel.Division d, int b, boolean attack) { return 1; }
    static double defenseMultiplierForAttackers(List<?> f, int b) { return 1; }
}

class FuelLogistics {
    static double fieldCapacity(int civ) { return 100000; }
    static void landAction(DivisionModel.Division d, DivisionRuntime.World w, int n) {}
    static void ordersChanged(DivisionModel.Resources r) {}
    static double landPower(DivisionModel.Division d, boolean a, double p) { return p; }
}

class FrontRoster {
    static String lastRefusal;
    static void march(int c, BattlePlans.Plan p, DivisionModel.State s) {
        if (p.relief != null) throw new AssertionError();
    }
    static void reserveRelief(BattlePlans.Plan p, Set<Long> unitIds) {
        if (p.relief != null) throw new AssertionError();
    }
}

class CombatSupply {
    static float planningFactor(int p) { return 1; }
    static float factor(int a) { return 1; }
}

class CampaignRates {
    static double recovery(DivisionModel.Resources r, double v) { return v; }
    static double breakthrough(int c, double v) { return v; }
}

class SupplyNetwork {
    int[] nodes = new int[100];
    byte[] replacementDistances = new byte[100];
    float[] coverage = {1};
    static Game publishedGame;
    static SupplyNetwork published;
    static float shortageFraction(int cell) { return 0; }
    static boolean stationSupplied(int c, Province p, boolean f) { return true; }
    static boolean routeHasSupply(DivisionRuntime.World w, int i) { return true; }
    static boolean attackSupply(int c, int i) { return true; }
    static double deliver(int c, DivisionModel.Division d, double demand) { return Math.min(demand, d.supplies); }
}

class Advisors {
    static double combatBonus(int c, boolean a) { return 0; }
}

class SupplyRules {
    static int limitReinforcements(int c, int n) { return 0; }
    static int areaForProjection(int id) { return id; }
    static long localTroops(int c) { return CFG.game.getProvince(c).men; }
    static long localCapacity(int c) { return 2000000L; }
    static boolean canReceiveReinforcements(Province p) { return true; }
    static boolean isSupplied(Province p) { return p != null; }
}

class Game_Action {
    void turnMoves_MoveCurrentArmy__ZetvlImprove() {
        Province p = CFG.game.getProvince(currentMoveUnits.dest);
        p.owner = currentMoveUnits.getCivID(0);
        p.men = 0;
    }
    int diceAggressors, diceDefenders;
    MoveUnits_TurnData currentMoveUnits;
    boolean SHOW_REPORT;
    float turnMoves_MoveCurrentArmy_Attack_DefensiveModifiers(int n) { return 1; }
    float turnMoves_MoveCurrentArmy_Attack_OffensiveModifiers(int n) { return 1; }
}

class Game_Action_CR extends Game_Action {}

class TurnRecovery {
    static boolean combatReady(List<?> l, int c) { return true; }
    static void beforeCombatWrite() {}
    static void beforeOccupation() {}
    static void recordOccupation(int a, int b, int c) {}
}

class CombatCheckpoint {
    static void warStats(Game g, int a, int b, int c, int d) {}
}

class ConscriptionRules {
    static void invalidate(Civilization c) {}
}

class MoveUnits_Line {
    MoveUnits_Line(int a, int b) {}
}

class Move_Units {
    int from, to, men;
    Move_Units(int f, int t, int n, boolean flag) {
        from = f;
        to = t;
        men = n;
    }
    int getFromProvinceID() { return from; }
    int getToProvinceID() { return to; }
    int getNumOfUnits() { return men; }
}

class MoveUnits_TurnData {
    int dest;
    List<Move_Units> u = new ArrayList<>();
    List<Integer> civs = new ArrayList<>();
    MoveUnits_TurnData(int n) {
        dest = n;
    }
    void addMoveUnits(Move_Units m, int c) {
        u.add(m);
        civs.add(c);
    }
    int getMoveUnitsSize() { return u.size(); }
    Move_Units getMoveUnits(int i) { return u.get(i); }
    int getCivID(int i) { return civs.get(i); }
}

class Gen378 {
    static void landCombat(DivisionCombat.Force f, int turn) {}
}

class Province_Army {
    final int owner, men;
    Province_Army(int owner, int men) {
        this.owner = owner;
        this.men = men;
    }
    int getCivID() { return owner; }
    int getArmy() { return men; }
}

class CatalogFilesAuthority {
    static int armyLimit() { return 24; }
}

class ManpowerSupport {
    static int available(Civilization civ) { return 0; }
}
class Save_Provinces_GameData {int[] rail361;}
class Rail361 { static boolean landBlocked(int p){return false;} }
