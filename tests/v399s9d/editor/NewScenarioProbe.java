package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.ArrayList;

/** 测试实际的新建菜单分支与原生二进制往返。地图清理由 RemoveCountryProbe 直接测试。 */
public final class NewScenarioProbe {
    public static void main(String[] args) throws Exception {
        Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        CFG.game = new Game();
        CFG.lCreateScenario_UndoWastelandProvinces = new ArrayList<>();
        CFG.lCREATE_SCENARIO_IS_PART_OF_CAMPAIGN_CIVSIDS = new ArrayList<>();
        CFG.map = new AoCMap();
        CFG.menuManager = new MenuManager();
        CFG.eventsManager = new EventsManager();
        CFG.palletManager = new Pallet_Manager();
        CFG.gameAges = new Game_Ages();
        Menu_Editor_Scenarios menu = (Menu_Editor_Scenarios) unsafe.getClass()
                .getMethod("allocateInstance", Class.class).invoke(unsafe, Menu_Editor_Scenarios.class);
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) {
                CFG.scenarioZetvl.addInitPop(1, 3.5f);
                CFG.scenarioZetvl.addInitPop(3, .25f);
            }
            Save_Scenarios_Zetvl old = CFG.scenarioZetvl;
            menu.actionElement(1);
            if (CFG.CREATE_SCENARIO_GAME_DATA_TAG.isEmpty() || CFG.menuManager.shown != Menu.eCREATE_SCENARIO_WASTELAND)
                throw new AssertionError("new editor not selected");
            if (old == CFG.scenarioZetvl) throw new AssertionError("opening reused");
            if (pass == 1 && old.getInitPop(1) != 3.5f) throw new AssertionError("previous opening modified");
            CFG.scenarioZetvl.buildData();
            Save_Scenarios_Zetvl out = (Save_Scenarios_Zetvl) CFG.deserialize(CFG.serialize(CFG.scenarioZetvl));
            if (!out.initPopulations.isEmpty() || out.getMaxInitPop() != 1f || out.provinceCores.size() != 2)
                throw new AssertionError("opening mismatch " + out.initPopulations);
        }
        System.out.println("PASS E01 fresh menu, reused session, blank scales and intact previous draft");
    }
}
class Game {
    Province[] p = {new Province(), new Province()};
    int getProvincesSize(){return p.length;}
    Province getProvince(int n){return p[n];}
    int getCivsSize(){return 2;}
    void initPlayers(){}
    Player getPlayer(int n){return new Player();}
    void createScenarioClearCivilizations(){}
    void setActiveProvinceID(int n){}
    Game_Scenarios getGameScenarios(){return new Game_Scenarios();}
}
class Province {Save_Provinces_GameData saveProvinceData=new Save_Provinces_GameData();}
class Save_Provinces_GameData {Province_Core oProvinceCore=new Province_Core();}
class Player {void setCivID(int n){}}
class Game_Scenarios {
    void setScenario_StartingArmyInCapitals(int v){}
    void setScenario_StartingPopulation(int v){}
    void setScenario_StartingEconomy(int v){}
    void setScenario_StartingMoney(int v){}
    void setScenario_ActivePallet_TAG(String s){}
}
class EventsManager {Events_GameData eventsGD;}
class Pallet_Manager {void setActivePalletID(int n){}}
class AssignTools400 {static void resetHistory(){}}
class Game_Ages {Age getAge(int n){return new Age();}}
class Age {int getBeginningYear(){return 1936;}}
class AoCMap {Map_BG getMapBG(){return new Map_BG();}}
class Map_BG {void disposeMinimapOfCivilizations(){}}
class MenuManager {Menu shown;void setViewID(Menu n){shown=n;}}
class SliderMenu {}
class UnionFlagsToGenerate_Manager {}
