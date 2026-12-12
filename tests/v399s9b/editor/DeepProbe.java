package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import java.util.*;
import java.io.*;
import java.lang.reflect.*;
public class DeepProbe {
    static Object unsafe;
    static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
        System.out.println("PASS "+label);
    }
    static void rejects(Game_Scenarios g,String suffix)throws Exception{
        Province_Core previous=CFG.game.p.getCore();
        Province_Cores_GameData rows=CFG.province_Cores_GameData;
        try{
            g.loadProvincesData(false);
            throw new AssertionError("accepted "+suffix);
        }catch(Exception failure){
            check(failure instanceof IOException && failure.getMessage().contains(suffix)
                    && CFG.game.p.getCore()==previous && CFG.province_Cores_GameData==rows,
                    "preflight kept previous state for "+suffix);
        }
    }
    static float share(int civ){return CFG.province_Cores_GameData.getPercOfPop(0,civ);}

    static <T> T allocate(Class<T> cls) throws Exception {return cls.cast(unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,cls));}
    static void field(Object object, String name, Object value) throws Exception {
        Field f = object.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(object, value);
    }
    static void print(String label) throws Exception{
        Province_Cores_GameData d=(Province_Cores_GameData)CFG.deserialize(CFG.serialize(CFG.province_Cores_GameData));
        String s="";
        for (Province_Cores_Provinces_GameData row:d.lProvinces) {
            s+="p"+row.iProvinceID;
            for(Province_Cores_Civs_GameData c:row.lCores) s+=" ["+c.iCivID+","+c.Type+","+c.fPercPop+"]";
        }
        System.out.println(label+" => _C="+s+" runtime="+coreText(CFG.game.p.getCore()));
    }
    static String coreText(Province_Core c) {
        if(c==null)return "null";
        String s="";
        for(int i=0;i<c.getCivsSize();i++)s+="["+c.getCivID(i)+","+c.getCoreType(i)+"]";
        return s;
    }
    static Object read(String path) throws Exception{return CFG.deserialize(new FileHandle("/data/kr/"+path).readBytes());}
    static void baseline() throws Exception{
        Province_Cores_GameData d=(Province_Cores_GameData)read("C");
        Save_Scenarios_Zetvl z=(Save_Scenarios_Zetvl)read("Zetvl");
        Scenario_GameData_Province2 owners=(Scenario_GameData_Province2)read("PD");
        int secondaryNoShare=0,oneMissing=0,nil=0,nonunit=0,diffs=0,ex=0,max=0,ownerNils=0,noOverlay=0,ownerMissing=0,absent=0;
        Map<Integer,Set<Integer>> byProvince=new HashMap<>();
        float low=1f,high=0;
        for (Province_Cores_Provinces_GameData row:d.lProvinces) {
            int id=row.iProvinceID, owner=owners.getProvinceOwners().get(id);
            Province_Core overlay=id<z.provinceCores.size()?z.provinceCores.get(id):null;
            Set<Integer> civSet=new HashSet<>();
            byProvince.put(id,civSet);
            float sum=0;
            boolean has=false;
            if (overlay==null)noOverlay++;
            for(Province_Cores_Civs_GameData c:row.lCores) {
                if (c.iCivID==owner)has=true;
                if(c.fPercPop>0)civSet.add(c.iCivID);
                if(c.Type==null){nil++;if(c.iCivID==owner)ownerNils++;}
                sum+=c.fPercPop;
                int i=overlay==null?-1:overlay.getCivIndex(c.iCivID);
                if(i<0)absent++;
                else if (overlay.getCoreType(i)!=c.Type){
                    if(ex++<2)System.out.println("KR diff p="+id+" civ="+c.iCivID+" C="+c.Type+" overlay="+overlay.getCoreType(i));
                    diffs++;
                }
            }
            if(owner>0&&!has)ownerMissing++;
            if(Math.abs(sum-1)>1e-5f)nonunit++;
            low=Math.min(low,sum); high=Math.max(high,sum); max=Math.max(max,row.lCores.size());
        }
        for(int i=0;i<z.provinceCores.size();i++){
            Province_Core c=z.provinceCores.get(i);
            if(c==null)continue;
            for(int j=0;j<c.getCivsSize();j++){
                if(byProvince.containsKey(i) && !byProvince.get(i).contains(c.getCivID(j))){secondaryNoShare++;if(oneMissing++<2)System.out.println("KR overlay without share p="+i+" civ="+c.getCivID(j));}
            }
        }
        System.out.println("KR overlay cores with zero share="+secondaryNoShare);
        System.out.println("KR PD="+owners.getProvinceOwners().size()+" _C rows="+d.lProvinces.size()+" _Zetvl len="+z.provinceCores.size()+" maxCores="+max+" nullType="+nil+" ownerNil="+ownerNils+" sums!=1="+nonunit+" min/max="+low+"/"+high+" overlaysMissing="+noOverlay+" nonMatchingTypes="+diffs+" absentFromOverlay="+absent+" rowsWithoutOwner="+ownerMissing);
    }
    static FileHandle path(String root,String suffix){return new FileHandle("/data/"+root+"/map/Earth/scenarios/test/test_"+suffix);}
    static void write(String root,String suffix,Object value)throws Exception {path(root,suffix).writeBytes(CFG.serialize(value),false);}
    public static void main(String[] args) throws Exception {
        Field f=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);unsafe=f.get(null);
        CFG.game = new Game(); CFG.map = new AoCMap(); CFG.menuManager=new MenuManager();
        CFG.langManager = new LanguageManager();
        CFG.lCreateScenario_UndoAssignProvincesCivID = new ArrayList<>();
        CFG.lCreateScenario_UndoWastelandProvinces = new ArrayList<>();
        f=CFG.class.getDeclaredField("renderUpdate_3"); f.setAccessible(true);
        f.set(null, Proxy.newProxyInstance(f.getType().getClassLoader(),new Class<?>[]{f.getType()},(o,m,a)->null));
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(),new Class<?>[] { Files.class }, (o,m,a)->new FileHandle("/data/"+m.getName()+"/"+a[0]));
        Gdx.app=(com.badlogic.gdx.Application)Proxy.newProxyInstance(com.badlogic.gdx.Application.class.getClassLoader(),new Class<?>[]{com.badlogic.gdx.Application.class},(o,m,a)->{
            if (m.getName().equals("error") && !(a[2] instanceof com.badlogic.gdx.utils.GdxRuntimeException)) System.out.println("gdx error "+a[2]);
            return null;
        });
        baseline();
        for(String suffix:new String[]{"W","C","Zetvl"}) {
            new FileHandle("/data/kr/"+("W".equals(suffix)?"test_W":suffix))
                    .copyTo(new FileHandle("/data/internal/map/Earth/scenarios/probe/probe_"+suffix));
        }
        Scenario_GameData krMain=(Scenario_GameData)read("test");
        new ScenarioParts399b("map/Earth/scenarios/probe/probe",true,
                ((Scenario_GameData_Province2)read("PD")).getProvinceOwners().size(),krMain.getCivSize());
        System.out.println("PASS unmodified KR sidecars");
        CFG.ideologiesManager = new Ideologies_Manager();
        CFG.game_NextTurnUpdate = new Game_NextTurnUpdate();
        CFG.terrainTypesManager = new TerrainTypesManager();
        CFG.gameAges = new Game_Ages();
        CFG.lCreateScenario_TechnologyBContinents = new ArrayList<>();
        for(int i=0;i<4;i++) CFG.lCreateScenario_TechnologyBContinents.add(new ArrayList<>());

        Game_Scenarios g=allocate(Game_Scenarios.class);
        CFG.game.scenarios=g;
        field(g,"iScenario_StartingPopulation",10000);
        field(g,"iScenario_StartingEconomy",100);
        field(g,"isInternal",Collections.singletonList(true));
        for(String name:new String[]{"TagsList","Names","Wikis","Authors"}) field(g,"lScenarios_"+name,Collections.singletonList("test"));
        for(String name:new String[]{"Age","Day","Month","Year","CivNum","Events"}) field(g,"lScenarios_"+name,Collections.singletonList(1));
        Province p=CFG.game.p;
        Province_Cores_GameData d = new Province_Cores_GameData();
        d.addCore(0,1,100,Province_CoreType.Colony);
        d.addCore(0,2,30,Province_CoreType.Occupy);
        Scenario_GameData main=allocate(Scenario_GameData.class);
        main.lCivsTags=Arrays.asList("a","b","c");
        path("internal","C").parent().child("test").writeBytes(CFG.serialize(main),false);
        Scenario_GameData_Province2 owners=new Scenario_GameData_Province2();
        owners.lProvinceOwners=Collections.singletonList(1);
        write("internal","PD",owners);
        write("internal","C",d);
        check(ScenarioMapFiles.loadSelected(CFG.game,g)!=null,"E01 ordinary preflight accepts absent _W");
        g.loadProvincesData(false);check(p.getWasteland()<0,"E01 absent _W");
        write("internal","W",new Scenario_WastelandProvinces_GameData(Collections.singletonList(0)));
        g.loadProvincesData(false);check(p.getWasteland()==0,"E01 applied _W");
        p.wasteland=-1;
        write("internal","W",new Scenario_WastelandProvinces_GameData(Collections.singletonList(1)));
        check(ScenarioMapFiles.loadSelected(CFG.game,g)==null,"E01 out-of-range waste rejected at selection");
        rejects(g,"_W");path("internal","W").writeBytes(new byte[]{1,2,3},false);rejects(g,"_W");
        write("internal","W",new Scenario_WastelandProvinces_GameData(new ArrayList<Integer>()));
        g.loadProvincesData(false);System.out.println("opening _C only "+coreText(p.getCore()));
        g.editScenario(0);print("editor _C only");check(p.getCore().getCoreType(0)==Province_CoreType.Colony,"typed owner");
        Save_Scenarios_Zetvl z=new Save_Scenarios_Zetvl();
        Province_Core old=new Province_Core();old.addNewCore(1,2,Province_CoreType.CoreArea);
        z.provinceCores.add(old);
        write("internal","Zetvl",z);
        g.editScenario(0);print("editor _C + stale own _Zetvl");
        z.provinceCores.clear();old=new Province_Core();old.addNewCore(3,2,Province_CoreType.Occupy);z.provinceCores.add(old);
        write("local","Zetvl",z);
        g.loadProvincesData(false);System.out.println("opening internal _C + internal _Zetvl + local _Zetvl "+coreText(p.getCore()));
        check(p.getCore().getCivID(0)==1 && p.getCore().getCoreType(0)==Province_CoreType.CoreArea,"E04 internal opening");
        g.editScenario(0);print("editor internal _C + internal _Zetvl + local _Zetvl");
        check(p.getCore().getCivID(0)==1,"E04 internal editor");

        field(g,"isInternal",Collections.singletonList(false));
        write("local","W",new Scenario_WastelandProvinces_GameData(new ArrayList<Integer>()));
        write("local","C",d);g.editScenario(0);
        check(p.getCore().getCivID(0)==3,"E04 local overlay");
        path("local","Zetvl").delete();
        g.editScenario(0);print("editor local _C but no local _Zetvl and present internal _Zetvl");
        check(p.getCore().getCoreType(0)==Province_CoreType.Colony && p.getCore().getCivsSize()==2,"E04 no inverse fallback");
        field(g,"isInternal",Collections.singletonList(true));
        path("internal","Zetvl").delete();
        path("internal","C").writeBytes(new byte[]{1,2,3},false);
        path("internal","C").delete();g.loadProvincesData(false);
        System.out.println("previous ordinary opening leaves _C null="+(CFG.province_Cores_GameData==null));
        path("internal","C").writeBytes(new byte[]{1,2,3},false);
        check(ScenarioMapFiles.loadSelected(CFG.game,g)==null,"E02 truncated core rejected at selection");
        rejects(g,"_C");
        CFG.province_Cores_GameData=d;rejects(g,"_C");
        write("internal","C",new ArrayList<Integer>());rejects(g,"_C");
        Province_Cores_GameData invalid=new Province_Cores_GameData();
        invalid.addCore(2,1,100,Province_CoreType.CoreArea);write("internal","C",invalid);rejects(g,"_C");
        path("internal","C").delete();g.loadCoresData();check(CFG.province_Cores_GameData.lProvinces.isEmpty(),"E02 absent _C");
        d=new Province_Cores_GameData();d.addCore(0,1,100,null);write("internal","C",d);
        g.editScenario(0);print("legacy null owner type");
        Menu_CreateScenario_Cores_SetUp m=allocate(Menu_CreateScenario_Cores_SetUp.class);field(m,"brushCivs",new ArrayList<Integer>());
        check(p.getCore().getCoreType(0)==Province_CoreType.CoreArea,"E05 legacy default");
        m.actionElement(3);check(p.getCore().getCoreType(0)==Province_CoreType.Colony,"E05 legacy click");
        d.addCore(0,2,30,null);write("internal","C",d);g.editScenario(0);
        check(p.getCore().getCoreType(1)==Province_CoreType.CoreArea,"E05 legacy non-owner");
        m.actionElement(6);check(p.getCore().getCoreType(1)==Province_CoreType.Colony,"E05 legacy non-owner click");
        d=new Province_Cores_GameData();d.addCore(0,1,100,Province_CoreType.CoreArea);d.addCore(0,2,30,Province_CoreType.Colony);
        write("internal","C",d);g.editScenario(0);
        m.actionElement(2);print("owner slider 40%");
        MenuElement.input=53;m.actionElement(2);print("owner slider 53% (UI displays "+MenuElement.ownerDisplay+"%)");MenuElement.input=40;
        check(MenuElement.ownerDisplay==53,"E12 53% remains 53%");
        CFG.province_Cores_GameData=new Province_Cores_GameData();
        CFG.province_Cores_GameData.addCore(0,1,100,Province_CoreType.CoreArea);
        p.buildProvinceCore();
        for (int percent=1; percent<=100; ++percent) {
            MenuElement.input=percent;
            m.actionElement(2);
            Province_Cores_GameData saved=(Province_Cores_GameData)CFG.deserialize(CFG.serialize(CFG.province_Cores_GameData));
            if (MenuElement.ownerDisplay!=percent || saved.getPercOfPop(0,1)!=percent/100f)
                throw new AssertionError("E12 "+percent+"% displays "+MenuElement.ownerDisplay+"%");
        }
        MenuElement.input=40;
        check(MenuElement.ownerDisplay==100,"E12 1-100% slider and serialized shares");
        g.editScenario(0);
        CoreBatch400.dropLost(2);print("batch drop before undo");
        CoreBatch400.undoLast();print("batch drop after undo");
        d=new Province_Cores_GameData();d.addCore(0,1,100,Province_CoreType.CoreArea);
        CFG.province_Cores_GameData=d;
        p.buildProvinceCore();p.getCore().addNewCore(2,2,Province_CoreType.Colony);
        print("owner only share table, two runtime cores");
        byte[] before=CFG.serialize(CFG.province_Cores_GameData);
        m.actionElement(6);
        check(Arrays.equals(before,CFG.serialize(CFG.province_Cores_GameData))
                && p.getCore().getCoreType(1)==Province_CoreType.Occupy,"E07 non-owner type preserves exact shares");
        z=new Save_Scenarios_Zetvl();z.buildData();
        write("internal","C",CFG.province_Cores_GameData);write("internal","Zetvl",z);
        g.editScenario(0);
        check(p.getCore().getCoreType(1)==Province_CoreType.Occupy && share(1)==1f,"E07 reopen");
        m.actionElement(5);
        check(share(2)==.4f && Math.abs(share(1)-.6f)<.0001f,"E06 add missing civ");
        CFG.province_Cores_GameData=new Province_Cores_GameData();m.actionElement(5);
        check(share(2)==.4f && Math.abs(share(1)-.6f)<.0001f,"E06 add missing row");
        p.pop.clearData();p.pop.setPopulationOfCivID(1,700);p.pop.setPopulationOfCivID(2,300);
        path("internal","PROVINCES.json").writeString("{\"version\":1,\"provinces\":{\"0\":{\"population\":2000}}}",false,"UTF-8");
        ScenarioStudioProvinceStats.load(CFG.game);System.out.println("province population setting 2000 total="+p.pop.getPopulation()+" native="+p.pop.getPopulationID(0)+" other="+p.pop.getPopulationID(1));
        p.pop.clearData();p.pop.setPopulationOfCivID(1,1000);ScenarioStudioProvinceStats.load(CFG.game);System.out.println("single nationality setting 2000 total="+p.pop.getPopulation());
        CFG.CREATE_SCENARIO_GAME_DATA_TAG="prior";
        CFG.game.success=false;
        Menu_Editor_Scenarios selector=allocate(Menu_Editor_Scenarios.class);
        Game_Calendar.TURN_ID=81;
        AssignTools400.strokes.add(1);
        selector.actionElement(2);
        check(CFG.menuManager.shown==null && p.resets==0 && CFG.game.players==0 && Game_Calendar.TURN_ID==81
                && "prior".equals(CFG.CREATE_SCENARIO_GAME_DATA_TAG) && AssignTools400.strokes.size()==1,"E03 rejected selection");
        CFG.game.success=true;
        selector.actionElement(2);
        check(CFG.menuManager.shown==Menu.eCREATE_SCENARIO_CIVILIZATIONS && p.resets==1 && CFG.game.players==1
                && AssignTools400.strokes.isEmpty(),"E03 accepted selection");
        System.out.println("tryLoadScenario=true view="+CFG.menuManager.shown+" metadata="+CFG.CREATE_SCENARIO_GAME_DATA_TAG+" resets="+p.resets);
        // A copied KR row and its runtime overlay, reindexed to province zero in a one-province test map.
        Province_Cores_GameData kr=(Province_Cores_GameData)read("C");
        Save_Scenarios_Zetvl kz=(Save_Scenarios_Zetvl)read("Zetvl");
        for(Province_Cores_Provinces_GameData row:kr.lProvinces) {
            int pid=row.iProvinceID;
            Province_Core overlay=kz.provinceCores.get(pid);
            if(overlay==null||row.lCores.size()!=1) continue;
            int which=-1;
            for(int i0=0;i0<overlay.getCivsSize();i0++)if(overlay.getCivID(i0)!=row.lCores.get(0).iCivID)which=i0;
            if(which<0)continue;
            CFG.province_Cores_GameData=new Province_Cores_GameData();row.iProvinceID=0;
            CFG.province_Cores_GameData.lProvinces.add(row);
            p.saveProvinceData.oProvinceCore=overlay;
            print("KR copy pid="+pid+" selected civ="+overlay.getCivID(which));
            m.actionElement(2+3*which);print("KR copied row after slider=40%");
            check(share(overlay.getCivID(which))==.4f,"E06 KR correct slider target");
            float oldShare=share(row.lCores.get(0).iCivID);
            m.actionElement(3+3*which);print("KR copied row after type click");
            check(share(row.lCores.get(0).iCivID)==oldShare && share(overlay.getCivID(which))==.4f,"E07 KR other row intact");
            break;
        }
    }
}
class Game {
    final Province p=new Province();
    boolean success=true;
    Game_Scenarios scenarios;
    Province getProvince(int pid){if(pid!=0)throw new IndexOutOfBoundsException();return p;}
    int getScenarioID(){return 0;}
    int getProvincesSize(){return 1;}
    int getCivsSize(){return 4;} Civilization getCiv(int id){return new Civilization();}
    int getActiveProvinceID(){return 0;}
    void setActiveProvinceID(int pid){}
    void setScenarioID(int id){}
    boolean tryLoadScenario(boolean editor){if(success)scenarios.loadProvincesData(editor);return success;}
    Game_Scenarios getGameScenarios(){return scenarios;}
    Player getPlayer(int i){return new Player();}
    int players; void initPlayers(){players++;}
}
class Province {
    Save_Provinces_GameData saveProvinceData=new Save_Provinces_GameData();
    int resets=0; float iIncome_Production,iIncome_Taxation,iAdministrationCost;
    Province_Population pop = new Province_Population();
    Province_Population getPopulationData(){return pop;}
    int getTerrainTypeID(){return 0;} float getDevelopmentLevel(){return 1;} int getRegion(){return 0;}
    float getGrowthRate_Population(){return 1;}
    int getNeighboringProvincesSize(){return 0;} int getNeighboringSeaProvincesSize(){return 0;}
    void setDevelopmentLevel(float v){} void setHappiness(float v){} void setIsPartOfHolyRomanEmpire(boolean b){}
    void setEconomy(int i){}

    Province_Core getCore(){return saveProvinceData.oProvinceCore;}
    void buildProvinceCore(){Province_Core c=new Province_Core();c.addNewCore(1,1);c.increaseOwnership(1,0);saveProvinceData.oProvinceCore=c;}
    boolean getSeaProvince(){return false;} int wasteland=-1; int getWasteland(){return wasteland;} void setWasteland(int x){wasteland=x;} int getCivID(){return 1;} boolean getIsCapital(){return false;}
    void resetArmies_NewGame(int n){resets++;}
}
class Save_Provinces_GameData {Province_Core oProvinceCore;int iNumOfTurnsWithBalanceOnMinus;void resetData(){}}
class FieldTouch { static void note(String x){} }
class Civilization {int getNumOfProvinces(){return 1;} int getIdeologyID(){return 0;} int getCapitalProvinceID(){return -1;} int provinceOpeningMood(){return 50;}}
class Ideologies_Manager{ Ideology getIdeology(int i){return new Ideology();}}
class Ideology {int CAN_BECOME_CIVILIZED=0;}
class Game_NextTurnUpdate {void updateCities(){}}
class Game_Ages {float getAge_StartingDevelopment(int i){return 1;}}
class TerrainTypesManager {float getPopulationGrowth(int i){return 1;} float getEconomyGrowth(int i){return 1;} float getBaseDevelopmentModifier(int i){return 1;}}
class AoCMap {String getFile_ActiveMap_Path(){return "Earth/";}Map_BG getMapBG(){return new Map_BG();}}
class Game_Calendar {static int CURRENT_AGEID,TURN_ID=1,currentDay,currentMonth,currentYear;}
class UnionFlagsToGenerate_Manager {}
class OwnerRecovery399s {
    static Object read(Game game,FileHandle file,Scenario_GameData main,boolean startup) throws Exception {
        return CFG.deserialize(file.readBytes());
    }
}
class MenuManager {Menu shown;void setViewID(Menu id){shown=id;}}
class Map_BG {void disposeMinimapOfCivilizations(){}}
class Player {void setCivID(int id){}}
class LanguageManager {String get(String x){return x;}}
class SliderMenu {MenuElement getMenuElement(int id){MenuElement m=new MenuElement();m.id=id;return m;}}
class MenuElement {static int ownerDisplay,input=40;int id;int getCurrent(){return input;} void setCurrent(int i){if(id==2)ownerDisplay=i;} void setText(String s){}}
