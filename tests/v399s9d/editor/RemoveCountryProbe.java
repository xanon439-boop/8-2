package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/** 使用 DEX 中实际的 Game、Province_Core、两套份额数据和存取方法，隔离纹理与外围地图服务。 */
public final class RemoveCountryProbe {
    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static void field(Object o, String name, Object value) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, value);
    }

    static Save_Scenarios_Zetvl snapshot() throws Exception {
        CFG.scenarioZetvl.buildData();
        return (Save_Scenarios_Zetvl) CFG.deserialize(CFG.serialize(CFG.scenarioZetvl));
    }

    public static void main(String[] args) throws Exception {
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object unsafe = f.get(null);
        com.badlogic.gdx.Gdx.app = (com.badlogic.gdx.Application) Proxy.newProxyInstance(
                RemoveCountryProbe.class.getClassLoader(), new Class[]{com.badlogic.gdx.Application.class},
                (p, m, a) -> null);
        Game g = CFG.game = (Game) unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, Game.class);
        List<Civilization> countries = new ArrayList<>();
        for (String tag : new String[]{"neutral", "GER", "FRA", "RUS", "USA"})
            countries.add(new Civilization(countries.size(), tag));
        field(g, "lCivs", countries);
        field(g, "iCivsSize", countries.size());
        for (String name : new String[]{"lAlliances", "lWars", "lPeaceTreaties", "lActive_CivRegion"})
            field(g, name, new ArrayList<>());
        CFG.lCREATE_SCENARIO_IS_PART_OF_CAMPAIGN_CIVSIDS = new ArrayList<>();
        CFG.buildCreateScenario_TechnologyLevelsByContinents();
        CFG.eventsManager = new EventsManager();
        CFG.holyRomanEmpire_Manager = new HolyRomanEmpire_Manager();
        CFG.plagueManager = new PlagueManager();
        CFG.scenarioZetvl = new Save_Scenarios_Zetvl();
        CFG.scenarioZetvl.addInitPop(2, 4f);
        CFG.scenarioZetvl.addInitPop(3, 2.5f);
        CFG.province_Cores_GameData = new Province_Cores_GameData();
        List<Province> provinces = new ArrayList<>();
        for (int owner : new int[]{1, 3, 4, 0}) {
            Province p = new Province(owner);
            int id = provinces.size();
            provinces.add(p);
            Province_Core core = p.getCore();
            core.addNewCore(1, 1, Province_CoreType.CoreArea);
            if (id == 2) core.addNewCore(2, 2, Province_CoreType.CoreArea);
            core.addNewCore(3, 7, Province_CoreType.Occupy);
            if (id < 2) core.addNewCore(2, 2, Province_CoreType.CoreArea);
            core.increaseOwnership(3, 6);
            core.increaseOwnership(2, 4);
            CFG.province_Cores_GameData.addCore(id, 1, 100, Province_CoreType.CoreArea);
            CFG.province_Cores_GameData.addCore(id, 3, 35, Province_CoreType.Occupy);
        }
        field(g, "lProvinces", provinces);
        field(g, "iProvincesSize", provinces.size());
        Save_Scenarios_Zetvl before = snapshot();
        g.createScenarioRemoveCivilization(2);
        Save_Scenarios_Zetvl out = snapshot();
        check(g.getCivsSize() == 4 && "RUS".equals(g.getCiv(2).tag) && "USA".equals(g.getCiv(3).tag), "slots");
        check(out.initPopulations.size() == 1 && out.getInitPop(2) == 2.5f && out.getMaxInitPop() == 2.5f, "population");
        int[] owners = {1, 2, 3, 0};
        for (int i = 0; i < owners.length; i++) {
            check(g.getProvince(i).getCivID() == owners[i], "owner " + i);
            Province_Core core = out.provinceCores.get(i);
            check(core.getCivsSize() == 2 && core.getCoreTypeSize() == 2 && core.getCivID(1) == 2, "core " + i);
            check(core.getCoreType(1) == Province_CoreType.Occupy && core.getSinceTurnID(1) == 7, "type/turn " + i);
            check(core.getOwnership_CivsSize() == 1 && core.getOwnership_CivID(0) == 2, "history " + i);
            check(core.getOwnership_NumOfTurns(0) == before.provinceCores.get(i).getOwnership_NumOfTurns(0), "turns " + i);
            check(CFG.province_Cores_GameData.getPercOfPop(i, 2) == .35f, "weight " + i);
        }
        g.createScenarioRemoveCivilization(2);
        out = snapshot();
        check(out.initPopulations.isEmpty() && out.getMaxInitPop() == 1f, "last population");
        check(g.getProvince(1).getCivID() == 0 && out.provinceCores.get(1).getCivID(0) == 1, "neutralized");
        System.out.println("PASS E02 repeated deletes, both core orders, owner, history, weights, scale and max");
        g.createScenarioClearCivilizations();
        for (Province_Core core : snapshot().provinceCores)
            check(core.getCivsSize() == 0 && core.getOwnership_CivsSize() == 0, "new map cores");
        System.out.println("PASS E01 Game clears previous province cores on a fresh draft");
    }
}

class Civilization {
    int n;
    String tag;
    Civilization(int id, String s) { n=id; tag=s; }
    Civilization(String s,int a,int b,int c,int d,int e) { this(0,s); }
    int getCivID(){return n;}
    int getAllianceID(){return 0;}
    int getCapitalProvinceID(){return -1;}
    Image getFlag(){return new Image();}
    int getPuppetOfCivID(){return n;}
    void setPuppetOfCivID(int i){}
    void setCivID(int i){n=i;}
    void setCivID_Just(int i){n=i;}
    void updateDiplomacy_AfterRemoveCivilization(int i){}
    void updateDiplomacy_AfterRemoveCivilization_Relations(int i){}
}
class Province {
    int owner;
    Province(int n){owner=n;}
    Save_Provinces_GameData saveProvinceData=new Save_Provinces_GameData();
    Province_Core getCore(){return saveProvinceData.oProvinceCore;}
    void resetCore(){saveProvinceData.oProvinceCore=new Province_Core();}
    int getCivID(){return owner;}
    int getCivID(int n){return owner;}
    int getCivsSize(){return 1;}
    void setCivID_Just(int n){owner=n;}
    void setCivID_LoadScenario(int n){owner=n;}
    void updateArmy(int i,int n){}
    void updateProvinceBorder(){}
    void setIsCapital(boolean b){}
    void setWasteland(int i){}
    void setRevolutionaryRisk(float f){}
    void setLevelOfFarm(int i){}
    void setLevelOfFort(int i){}
    void setLevelOfWatchTower(int i){}
    void setLevelOfSupply(int i){}
    void setLevelOfWorkshop(int i){}
    void setLevelOfLibrary(int i){}
    void setLevelOfArmoury(int i){}
    int getLevelOfPort(){return 0;}
    void setFromCivID(int i){}
    void updateArmy(int i){}
    int getProvinceBordersLandByLandSize(){return 0;}
}
class Image {com.badlogic.gdx.graphics.Texture getTexture(){return new com.badlogic.gdx.graphics.Texture();}}
class EventsManager {void updateEventsAferRemoveCiv(int id){}}
class HolyRomanEmpire_Manager {
    HolyRomanEmpire_GameData getHRE(){return new HolyRomanEmpire_GameData();}
    void initHolyRomanEmpire(){}
}
class HolyRomanEmpire_GameData {void updateHRE_AfterRemoveCivilization(int id){}}
class Save_Provinces_GameData {Province_Core oProvinceCore=new Province_Core();}
class AssignTools400 {static void resetHistory(){}}
class UnionFlagsToGenerate_Manager {}
class Focuses_Image {static void dispose(){}}
class PlagueManager {List<Object> lPlagues_INGAME=new ArrayList<>();}
class DivisionUi {static boolean mapSelected(int id){return true;}}
