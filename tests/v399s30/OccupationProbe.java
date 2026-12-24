package age.of.civilizations2.jakowski.lukasz;

import java.io.*;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Random;

// One occupied land province, controller 1, original owner 2. No field divisions.
// The DEX supplies save classes, law, occupation, manpower, equipment and turn checks.
class CFG {
    static Game game;
    static Ideologies_Manager ideologiesManager = new Ideologies_Manager();
}
class Game_Calendar { static int TURN_ID; }
class Ideologies_Manager { int REBELS_ID = 9; }

class Game {
    Province land = new Province();
    Civilization player = new Civilization(), owner = new Civilization();
    boolean war = true;
    Province getProvince(int i) { assert i == 0; return land; }
    int getProvincesSize() { return 1; }
    int getCivsSize() { return 3; }
    Civilization getCiv(int c) { return c == 1 ? player : owner; }
    boolean getCivsAtWar(int a, int b) { return a != b && war; }
    boolean isAlly(int a, int b) { return false; }
}

class Civilization {
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    Civilization_Diplomacy_GameData diplomacy = new Civilization_Diplomacy_GameData();
    int land = 1, ideology = 1;
    Civilization() {
        IndustryRules.Country c = civGameData.industry = new IndustryRules.Country();
        c.initialized = true;
        c.rifleLegacy350a = new double[]{1, 0, 0, 0, 0};
        civGameData.divisionState = new DivisionModel.State();
    }
    int getCivID() { return this == CFG.game.player ? 1 : 2; }
    int getRecruitArmySize() { return 0; }
    int getProvinceID(int i) { return 0; }
    int getCapitalProvinceID() { return -1; }
    boolean getControlledByPlayer() { return true; }
    int getNumOfProvinces() { return land; }
    int getPuppetOfCivID() { return -1; }
    int getIdeologyID() { return ideology; }
    Civilization_Diplomacy_GameData getCivilization_Diplomacy_GameData() { return diplomacy; }
}

class Civilization_Diplomacy_GameData { MessageBox_GameData messageBox = new MessageBox_GameData(); }
class MessageBox_GameData { int count; void addMessage(Message m) { count++; } }
class Message {}
class Message_ProvincesOccupiedNotAtWar_LostControl extends Message {
    Message_ProvincesOccupiedNotAtWar_LostControl(int c, int p) { assert c == 2 && p == 0; }
}

class Province {
    Save_Provinces_GameData saveProvinceData = new Save_Provinces_GameData();
    int control = 1, army, changes;
    float getDevelopmentLevel() { return .5f; }
    int getProvinceID() { return 0; }
    boolean getIsCapital() { return false; }
    int getTrueOwnerOfProvince() { return 2; }
    boolean getSeaProvince() { return false; }
    boolean isOccupied() { return control != getTrueOwnerOfProvince(); }
    int getWasteland() { return -1; }
    int getCivsSize() { return 0; }
    Province_Population getPopulationData() { return null; }
    int getCivID() { return control; }
    int getArmy(int i) { return army; }
    int getArmyCivID(int i) { return i == control ? army : 0; }
    void updateArmy(int x) { army = x; }
    void updateArmy(int c, int x) { if (c == control) army = x; }
    void setCivID(int c, boolean flag) {
        assert !flag && c == 2;
        control = c;
        changes++;
    }
}

public class OccupationProbe {
    static void run(boolean baseline, String name, String save, Random rng) throws Exception {
        Game g = CFG.game = new Game();
        Province p = g.land;
        Game_Calendar.TURN_ID = 43;
        rng.setSeed(4096);  // Reproducible sabotage rolls.
        int law = name.equals("strict") ? 2 : name.equals("lenient") ? 1 : 0;
        IndustryRules.Country c = g.player.civGameData.industry;
        c.occLaw341 = c.occLawPrev341 = law;
        if (name.equals("landless")) g.owner.land = 0;
        if (name.equals("rebels")) g.player.ideology = CFG.ideologiesManager.REBELS_ID;
        g.war = !name.equals("peace") && !name.equals("rebels");
        if (name.equals("stationed") || !g.war) p.army = 1000;
        if (name.equals("legacy")) {
            try (ObjectInputStream input = new ObjectInputStream(new FileInputStream(save))) {
                p.saveProvinceData = (Save_Provinces_GameData) input.readObject();
            }
            assert p.saveProvinceData.occHigh341 == 2;
            Game_Calendar.TURN_ID += 9;
        }
        Save_Provinces_GameData s = p.saveProvinceData;
        int reserve = name.equals("resupply") ? 2600 : 0;
        if (reserve > 0 || name.equals("below25") || name.equals("at25")) {
            s.occOwner340 = 1;
            s.occResist340 = 80;
            s.occGarrison341 = reserve > 0 ? 0 : name.equals("at25") ? 125 : 124;
            s.garrisonKit348 = new double[]{.1, 0, 0, 0, 0, 1};
            assert Occ340.need(p, 1) == 500;
        }
        g.player.civGameData.mpEventAdjustment = reserve;
        Equipment.add(1, 0, 1000);
        IndustryRules.Site site = new IndustryRules.Site(0, 1);

        for (int t = 1; t <= 120; t++) {
            Game_Calendar.TURN_ID++;
            int before = s.occGarrison341;
            Occ340.advance(g);
            if (!g.war) assert p.changes == 0;
            Turn_NewTurn.checkOccupiedProvincesIfAreAtWar();
            assert p.changes == (p.control == 1 ? 0 : 1);
            if (!baseline) assert s.occHigh341 == 0 : name + " turn " + t;
            if (baseline && name.equals("standard") && t == 9) {
                assert s.occHigh341 == 2;
                try (ObjectOutputStream output = new ObjectOutputStream(new FileOutputStream(save))) {
                    output.writeObject(s);
                }
            }
            String output = p.control == 1 ? Double.toString(Occ340.factory(site, 1)) : "";
            System.out.println((baseline ? "s29" : "s30") + "," + name + "," + t + ","
                + Game_Calendar.TURN_ID + "," + g.war + "," + p.control + ","
                + g.player.diplomacy.messageBox.count + "," + s.occOwner340 + ","
                + s.occResist340 + "," + s.occComply340 + "," + s.occHigh341 + ","
                + before + "," + s.occGarrison341 + "," + (reserve - ManpowerSupport.available(g.player))
                + "," + (1000 - Equipment.stock(1, 0)) + "," + RifleLots.total(s.rifles350)
                + "," + s.occSabotage341 + "," + output);
            if (p.control == 2) break;
        }
    }

    static void checkResourceYield() {
        Game g = CFG.game = new Game();
        Save_Provinces_GameData s = g.land.saveProvinceData;
        s.occOwner340 = 1;
        s.occResist340 = 60;
        // Normal occupation, sabotage, then recovery. Never overwrite the base supply.
        int[][] expected = {{100, 10, 2}, {50, 5, 1}, {100, 10, 2}};
        for (int k = 0; k < expected.length; k++) {
            Game_Calendar.TURN_ID = k + 3;
            s.occSabotage341 = k == 1 ? 5 : 0;
            int[] goods = (int[]) Res340.yield(g).get(0);
            assert Arrays.equals(goods, expected[k]) : Arrays.toString(goods);
            assert Arrays.equals(ResourceYield.BASE.get(0), new int[]{1000, 100, 20});
        }
    }

    public static void main(String[] args) throws Exception {
        Field field = Occ340.class.getDeclaredField("RNG");
        field.setAccessible(true);
        for (String name : new String[]{"standard", "lenient", "strict", "stationed", "landless",
                "below25", "at25", "legacy", "resupply", "peace", "rebels"}) {
            run(args[0].equals("29"), name, args[1], (Random) field.get(null));
        }
        checkResourceYield();
    }
}

class ResourceYield {
    static final Map<Integer, int[]> BASE = Collections.singletonMap(0, new int[]{1000, 100, 20});
    static Map<Integer, int[]> perTurn(Game g) { return BASE; }
}
