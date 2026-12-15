package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * Headless host for AiOrderProbe. Compile separately from player_host.java.
 * The translated DEX supplies the AI, order, readiness, width and combat code.
 * No native map, renderer, campaign economy or terrain modifiers are required.
 */
class CFG {
    static AoCMap map;
    static Game game;
    static Game_Action gameAction;
    static TerrainTypesManager terrainTypesManager;
    static boolean SPECTATOR_MODE;
}

class Game {
    Game_Scenarios getGameScenarios() { return null; }
    int getScenarioID() { return -1; }
    final Civilization[] civs = {null, new Civilization(), new Civilization(), new Civilization()};
    final Map<Integer, Province> cells = new HashMap<>();
    boolean war = true;
    boolean player;

    int getProvincesSize() { return 100; }
    int getCivsSize() { return civs.length; }
    Province getProvince(int id) { return cells.get(id); }
    Civilization getCiv(int id) { return civs[id]; }
    boolean getCivsAtWar(int a, int b) { return war && a > 0 && b > 0 && (a == 1) != (b == 1); }
    boolean isAlly(int a, int b) { return a == b; }
    int getMilitaryAccess(int a, int b) { return 0; }
    int getWarID(int a, int b) { return -1; }
}

class Civilization {
    String getCivTag() { return "TEST"; }
    final Save_Civ_GameData civGameData = new Save_Civ_GameData();
    int getCapitalProvinceID() { return -1; }
    int getNumOfProvinces() { return 2; }
    int getProvinceID(int index) { return 10 + index; }
    int getAllianceID() { return 0; }
    boolean getControlledByPlayer() { return CFG.game.player; }
    boolean isAtWar() { return CFG.game.war; }
    float getModifier_AttackBonus() { return 0; }
    float getModifier_DefenseBonus() { return 0; }
    float getModifier_AttackBonus_Leader() { return 0; }
    float getModifier_DefenseBonus_Leader() { return 0; }
}

class Save_Civ_GameData {
    IndustryRules.Country industry = new IndustryRules.Country();
    DivisionModel.State divisionState = new DivisionModel.State();
}

class Province {
    final int owner, id;
    int[] neighbors;
    int men, stationed;
    boolean capital;

    Province(int id, int owner, int... neighbors) {
        this.id = id;
        this.owner = stationed = owner;
        this.neighbors = neighbors;
        CFG.game.cells.put(id, this);
    }

    int getProvinceID() { return id; }
    int getTrueOwnerOfProvince() { return owner; }
    int getLevelOfFort() { return 0; }
    int getLevelOfSupply() { return 0; }
    int getLevelOfPort() { return 0; }
    boolean getIsCapital() { return capital; }
    int getNeighboringSeaProvincesSize() { return 0; }
    int getArmySize() { return getCivsSize(); }
    Province_Army getArmy_Obj(int index) { return new Province_Army(getCivID(index), getArmy(index)); }
    int getArmyCivID(int civ) { return stationed == civ ? men : 0; }
    int getCivID() { return owner; }
    int getCivID(int index) { return index == 0 ? owner : stationed; }
    int getCivsSize() { return stationed == owner ? 1 : 2; }
    int getArmy(int index) { return getArmyCivID(getCivID(index)); }
    boolean getSeaProvince() { return false; }
    int getWasteland() { return -1; }
    int getNeighboringProvincesSize() { return neighbors.length; }
    int getNeighboringProvinces(int i) { return neighbors[i]; }
}

class Province_Army {
    final int owner, men;
    Province_Army(int owner, int men) { this.owner = owner; this.men = men; }
    int getCivID() { return owner; }
    int getArmy() { return men; }
}

class CountryControl {
    static boolean human(int civ) { return CFG.game.player; }
    static int player(int civ) { return human(civ) ? 0 : -1; }
}

class Game_Calendar {
    static int TURN_ID = 45;
    static int currentTurn() { return TURN_ID; }
}

class WarDiplomacyRules {
    static int dmz;
    static double lostVPFraction(int civ) { return 0.5; } // suppress strategic redeployment
    static boolean isDmzFor(int civ, int id) { return id == dmz; }
}

class ArmyTransit {
    static int fail, attempts;
    static boolean sea(int id) { return CFG.game.getProvince(id).getSeaProvince(); }
    static boolean crossing(int from, int to) { return false; }
    static boolean onMission() { return false; }
    static void guard(DivisionModel.Resources r, int from, int to) {
        attempts++;
        if (from == fail) throw new IllegalArgumentException("injected second-order failure");
    }
    static void tag(DivisionModel.Resources r, DivisionModel.Order o) {}
}

class SupplyRules {
    static long cap;
    static int limitReinforcements(int province, int n) { return n; }
    static boolean canReceiveReinforcements(Province p) { return p != null; }
    static boolean isSupplied(Province p) { return p != null; }
    static int areaForProjection(int id) { return id; }
    static long localCapacity(int id) { return cap; }
    static long localTroops(int id) { return CFG.game.getProvince(id).men; }
}

class SupplyNetwork {
    static double deliver(int civ, DivisionModel.Division d, double demand) {
        return Math.min(demand, d.supplies);
    }
    static float shortageFraction(int id) { return 0; }
    static boolean routeHasSupply(DivisionRuntime.World w, int id) { return true; }
    static boolean attackSupply(int civ, int id) { return true; }
}
class FuelLogistics {
    static double limit;
    static double plan(int civ, DivisionModel.State state) { return 0.0; }
    static double fieldCapacity(int civ) { return limit; }
    static void ordersChanged(DivisionModel.Resources r) {}
    static double landPower(DivisionModel.Division d, boolean attack, double power) { return power; }
}
class CombatSupply {
    static float planningFactor(int p) { return 1; }
    static float factor(int p) { return 1; }
}
class Research {
    static double strength(DivisionCombat.Force f, boolean attack, double amount) { return amount; }
    static double shock(List<?> f, double amount) { return amount; }
}
class GeneralXp292 {
    static double estimate(int civ, DivisionModel.Division d, boolean attack) { return 1; }
}
class NavalRules {
    static double shoreBombardment(int civ, int p) { return 0; }
}
class RiverCombat397j {
    static double forceMultiplier(DivisionModel.Division d, int p, boolean attack) { return 1; }
    static double defenseMultiplierForAttackers(List<?> forces, int p) { return 1; }
}
class Advisors {
    static double combatBonus(int civ, boolean attack) { return 0; }
}
class TurnTiming {
    static void aiMove(int civ, List<?> orders) {}
    static void profileIn(int i) {}
    static void profileOut(int i) {}
}
class CampaignRates {
    static double breakthrough(int civ, double value) { return value; }
}
class CatalogFilesAuthority {
    static int armyLimit() { return 24; }
}
