package age.of.civilizations2.jakowski.lukasz;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Files;
import java.util.*;
import java.io.*;
import java.lang.reflect.*;
public class InteropProbe {
    static Object unsafe;
    static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
        System.out.println("PASS "+label);
    }
    static <T> T allocate(Class<T> cls) throws Exception {return cls.cast(unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,cls));}
    static void field(Object object, String name, Object value) throws Exception {
        Field f = object.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(object, value);
    }
    static String coreText(Province_Core c) {
        if(c==null)return "null";
        String s="";
        for(int i=0;i<c.getCivsSize();i++)s+="["+c.getCivID(i)+","+c.getCoreType(i)+"]";
        return s;
    }
    static Object read(String path) throws Exception{return CFG.deserialize(new FileHandle("/data/kr/"+path).readBytes());}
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
        Game fixture=CFG.game;
        CFG.game=null;
        for(String file:new String[]{"pop","core","removed","badpop","scale"}){
            String name=file.endsWith("pop")?"test_Zetvl":file.equals("scale")?"test_PROVINCES.json":"test_C";
            File item=new File("/data/kr/"+file+".bin");
            java.lang.reflect.Constructor<?> part=Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport$Part").getDeclaredConstructor(String.class,String.class,File.class);
            part.setAccessible(true);Map delta=new HashMap();
            delta.put(name,part.newInstance(name,name,item));
            if(file.equals("badpop")){
                try{ScenarioStudioData.validate(new File("/data/kr"),"test",delta,null,false,false);throw new AssertionError("country 930 accepted");}
                catch(IOException invalid){check(invalid.getMessage().contains("国家槽"),invalid.getMessage());}
                continue;
            }
            ScenarioStudioData.validate(new File("/data/kr"),"test",delta,null,false,false);
            System.out.println("Studio validate "+file+" ACCEPT");
        }
        CFG.game=fixture;
        Scenario_GameData main=(Scenario_GameData)read("test");
        List<Integer> owners=((Scenario_GameData_Province2)read("PD")).getProvinceOwners();
        fixture.init(owners,main.getCivSize());
        ResourceDeposits.layout=main.depositsMapKey.split("[|]")[0].split(":shape-");
        for(String pair:new String[]{"C/Zetvl","core.bin/coreZ.bin","removed.bin/removedZ.bin","C/pop.bin"}){
            String[] xy=pair.split("/");
            for(String file:new String[]{"C","Zetvl"}){
                String src=xy[file.equals("C")?0:1];
                path("internal",file).writeBytes(new FileHandle("/data/kr/"+src).readBytes(),false);
            }
            Save_Scenarios_Zetvl z=(Save_Scenarios_Zetvl)read(xy[1]);
            Province_Cores_GameData cores=(Province_Cores_GameData)read(xy[0]);
            if(!"1".equals(args[0]))cores.lProvinces.removeIf(row -> row.iProvinceID!=3876 && row.iProvinceID!=1 && row.iProvinceID!=930); write("internal","C",cores);
            for(Province_Cores_Provinces_GameData row:cores.lProvinces)if(row.iProvinceID==3876){
                String state="";for(Province_Cores_Civs_GameData c:row.lCores)state+="["+c.iCivID+","+c.Type+","+c.fPercPop+"]";
                System.out.println(pair+" _C 3876 "+state);
            }
            System.out.println(pair+" country1="+z.getInitPop(1)+" country17="+z.getInitPop(17)+" country101="+z.getInitPop(101)+" key930="+z.getInitPop(930));
            for(boolean edit:new boolean[]{false,true}){
                for(Province p:fixture.all) {p.buildProvinceCore();p.pop.clearData();}
                g.loadProvincesData(edit);
                if(pair.startsWith("core"))check(coreText(fixture.all[3876].getCore()).equals("[4,CoreArea][58,Occupy]"),"effective type editor="+edit);
                if(pair.startsWith("removed"))check(coreText(fixture.all[3876].getCore()).equals("[4,CoreArea]"),"effective deletion editor="+edit);
                if(pair.endsWith("pop.bin")){
                    int before=fixture.all[0].pop.getPopulation();
                    path("internal","PROVINCES.json").writeBytes(new FileHandle("/data/kr/scale.bin").readBytes(),false);
                    ScenarioStudioProvinceStats.load(fixture);
                    check(fixture.all[1].pop.getPopulation()==0 && fixture.all[930].pop.getPopulation()==0 && fixture.all[0].pop.getPopulation()==before,"province scales independent editor="+edit);
                }
                int sum=0,num=0;
                for(Province p:fixture.all)if(p.owner==1){sum+=p.pop.getPopulation();if(p.pop.getPopulation()>0)num++;}
                System.out.println(pair+" editor="+edit+" runtime3876="+coreText(fixture.all[3876].getCore())+" pop1="+fixture.all[1].pop.getPopulation()+" pop930="+fixture.all[930].pop.getPopulation()+" country1.population="+sum+" positive.provinces="+num);
            }
            if(pair.startsWith("core")){
                path("internal","Zetvl").delete();
                g.loadProvincesData(true);
                System.out.println("Control remove overlay 3876="+coreText(fixture.all[3876].getCore()));
            }
        }
        path("internal","Zetvl").delete();
        path("internal","C").writeBytes(new FileHandle("/data/kr/C").readBytes(),false);
        Province example=fixture.all[1];example.pop.clearData();
        example.pop.setPopulationOfCivID(17,700);example.pop.setPopulationOfCivID(9,300);
        path("internal","PROVINCES.json").writeBytes(new FileHandle("/data/kr/stats.bin").readBytes(),false);
        ScenarioStudioProvinceStats.load(fixture);
        System.out.println("Studio population input=2000 owner17="+example.pop.getPopulationOfCivID(17)+" other="+example.pop.getPopulationOfCivID(9)+" total="+example.pop.getPopulation());
        check(example.pop.getPopulationOfCivID(17)==1400&&example.pop.getPopulationOfCivID(9)==600,"absolute population preserves composition");
        for(String row:new String[]{"\"populationScale\":50,\"population\":2000","\"population\":2000,\"populationScale\":50"}){
            path("internal","PROVINCES.json").writeString("{\"version\":1,\"provinces\":{\"1\":{"+row+"}}}",false);
            ScenarioStudioProvinceStats.load(fixture);
            check(example.pop.getPopulation()==2000,"absolute population wins over scale");
        }
        path("internal","PD").writeBytes(new FileHandle("/data/kr/PD").readBytes(),false);
        path("internal","PD").parent().child("test").writeBytes(new FileHandle("/data/kr/test").readBytes(),false);
        Province_Cores_GameData bad=(Province_Cores_GameData)read("C");
        System.out.println("Direct original selected "+(ScenarioMapFiles.loadSelected(fixture,g)!=null));
        Province_Cores_Provinces_GameData chosen=null;
        for(Province_Cores_Provinces_GameData row:bad.lProvinces)if(row.iProvinceID==3876)chosen=row;
        bad.lProvinces.removeIf(row -> row.iProvinceID!=3876);
        for(float share:new float[]{1.5f,Float.NaN,-1f}){
            chosen.lCores.get(1).fPercPop=share;
            write("internal","C",bad);
            check(ScenarioMapFiles.loadSelected(fixture,g)==null,"direct invalid rejected "+share);
            try {g.loadProvincesData(true);throw new AssertionError("direct invalid accepted");}
            catch(Exception e){check(e instanceof IOException&&e.getMessage().contains("3876"),"editor rejected "+share);}
        }
        chosen.lCores.get(1).fPercPop=.35f;
        chosen.lCores.add(new Province_Cores_Civs_GameData(58,77,Province_CoreType.Occupy));
        write("internal","C",bad);
        check(ScenarioMapFiles.loadSelected(fixture,g)==null,"direct duplicate rejected");
        for(int i=0;i<4;i++){
            Events_GameData events=new Events_GameData();
            Event_GameData event=allocate(Event_GameData.class);event.setCivID(1);event.lTriggers=new ArrayList<>();event.lDecisions=new ArrayList<>();
            Event_Decision decision=new Event_Decision();
            Event_Outcome outcome;
            if(i==0){
                Event_Outcome_DefensivePact pact=new Event_Outcome_DefensivePact();
                pact.iCivID=1;pact.iCivID2=187;pact.iValue=2;
                outcome=pact;
            }else {
                Event_Outcome_MoveCapital cap=new Event_Outcome_MoveCapital();
                cap.iCivID=(i==2?187:1);cap.iValue=(i==1?6596:2142);
                outcome=cap;
            }
            decision.lOutcomes.add(outcome);
            event.lDecisions.add(decision);events.lEvents.add(event);events.iEventsSize=1;
            File file=new File("/data/kr/evt");
            new FileHandle(file).writeBytes(CFG.serialize(events),false);
            String name="events/test_E";
            java.lang.reflect.Constructor<?> part=Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport$Part").getDeclaredConstructor(String.class,String.class,File.class);
            part.setAccessible(true);Map delta=new HashMap();delta.put(name,part.newInstance(name,name,file));
            String result="ACCEPT";
            try{ScenarioStudioData.validate(new File("/data/kr"),"test",delta,null,false,false);}
            catch(IOException e){result="REJECT "+e.getMessage();}
            check(result.startsWith(i==3?"ACCEPT":"REJECT"),result);
            System.out.println("Event "+outcome.getClass().getSimpleName()+" civ="+outcome.getCivID()+" civ2="+outcome.getCivID2()+" value="+outcome.getValue()+" import="+result+" canMakeAction="+(i==0?((Event_Outcome_DefensivePact)outcome).canMakeAction():((Event_Outcome_MoveCapital)outcome).canMakeAction()));
        }
        CFG.province_Cores_GameData=new Province_Cores_GameData();
        CFG.province_Cores_GameData.addCore(0,1,100,Province_CoreType.CoreArea);
        CFG.province_Cores_GameData.addCore(0,2,30,Province_CoreType.Occupy);
        fixture.all[0].owner=1;fixture.all[0].buildProvinceCore();
        fixture.all[0].getCore().addNewCore(2,1,Province_CoreType.Occupy);
        Menu_CreateScenario_Cores_SetUp m=allocate(Menu_CreateScenario_Cores_SetUp.class);field(m,"brushCivs",new ArrayList<Integer>());
        for(int percent:new int[]{53,98,99,100}){
            MenuElement.input=percent; m.actionElement(2);
            check(MenuElement.ownerDisplay==Math.min(99,percent),"two core input "+percent+" display "+MenuElement.ownerDisplay);
        }
        Province_Cores_GameData data=CFG.province_Cores_GameData;
        data.addCore(0,3,21,Province_CoreType.Occupy);
        ScenarioParts399b.editShare(data,0,1,99,Province_CoreType.CoreArea);
        check(ScenarioParts399b.shareMax(data,0,1)==98 && data.getPercOfPop(0,1)==.98f&&data.getPercOfPop(0,2)==.01f&&data.getPercOfPop(0,3)==.01f,"three cores 98+1+1");
    }
}
class Game {
    Province[] all;
    Civilization[] countries;
    void init(List<Integer> owners,int count){
        countries=new Civilization[count+1];
        for(int i=0;i<=count;i++)countries[i]=new Civilization();
        all=new Province[owners.size()];
        for(int i=0;i<all.length;i++){
            Province p=all[i]=new Province();
            p.owner=owners.get(i);
            countries[p.owner].ids.add(i);
        }
    }
    Game_Scenarios scenarios;
    Province getProvince(int pid){return all[pid];}
    int getScenarioID(){return 0;}
    int getProvincesSize(){return all.length;}
    int getCivsSize(){return countries.length;} Civilization getCiv(int id){return countries[id];}
    int getActiveProvinceID(){return 0;}
    void setActiveProvinceID(int pid){}
    void setScenarioID(int id){}
    Game_Scenarios getGameScenarios(){return scenarios;}
}
class Province {int owner;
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
    void buildProvinceCore(){Province_Core c=new Province_Core();c.addNewCore(owner,1);c.increaseOwnership(owner,0);saveProvinceData.oProvinceCore=c;}
    boolean getSeaProvince(){return false;} int wasteland=-1; int getWasteland(){return wasteland;} void setWasteland(int x){wasteland=x;} int getCivID(){return owner;} boolean getIsCapital(){return false;}
    void resetArmies_NewGame(int n){resets++;}
}
class Save_Provinces_GameData {Province_Core oProvinceCore;int iNumOfTurnsWithBalanceOnMinus;void resetData(){}}
class FieldTouch { static void note(String x){} }
class Civilization {List<Integer> ids=new ArrayList<>();int getProvinceID(int i){return ids.get(i);} int getNumOfProvinces(){return ids.size();} int getIdeologyID(){return 0;} int getCapitalProvinceID(){return -1;} int provinceOpeningMood(){return 50;}}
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
class ResourceDeposits {
    static String[] layout;
    static String mapKey(Game game){return layout[0];}
    static String stableGeometry(Game game){return layout[1];}
}
