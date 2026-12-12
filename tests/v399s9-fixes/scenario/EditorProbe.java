package age.of.civilizations2.jakowski.lukasz;
import java.util.ArrayList;
import java.io.*;

public class EditorProbe {
    static void session(int n, int owner) {
        CFG.CREATE_SCENARIO_GAME_DATA_TAG="A";
        CFG.game = new Game(n,owner);
        CFG.menuManager = new MenuManager();
        CFG.province_Cores_GameData = new Province_Cores_GameData();
        CFG.lCreateScenario_UndoAssignProvincesCivID = new ArrayList<>();
        AssignTools400.mode = 0;
    }
    static void seed() {
        Province p=CFG.game.getProvince(0);
        p.c.addNewCore(1, 4, Province_CoreType.CoreArea);
        p.c.addNewCore(2, 7, Province_CoreType.Colony);
        CFG.province_Cores_GameData.addCore(0,1,100,Province_CoreType.CoreArea);
        CFG.province_Cores_GameData.addCore(0,2,30,Province_CoreType.Colony);
    }
    static void inspect(String label) throws Exception {
        byte[] bytes = CFG.serialize(CFG.province_Cores_GameData);
        Province_Cores_GameData snapshot=(Province_Cores_GameData)new ObjectInputStream(new ByteArrayInputStream(bytes)).readObject();
        System.out.print(label+" owner="+CFG.game.getProvince(0).owner+" serialized _C records="+snapshot.lProvinces.size()+" ");
        for (Province_Cores_Provinces_GameData p:snapshot.lProvinces)
            for(Province_Cores_Civs_GameData c:p.lCores)
                System.out.print("civ="+c.iCivID+" type="+c.Type+" share="+c.fPercPop+" ");
        System.out.println();
    }
    public static void main(String[] args) throws Exception {
        java.lang.reflect.Field render=CFG.class.getDeclaredField("renderUpdate_3");
        render.setAccessible(true);
        render.set(null, java.lang.reflect.Proxy.newProxyInstance(render.getType().getClassLoader(),new Class<?>[]{render.getType()},(obj,meth,args0)->null));
        session(1,1); seed();
        CFG.langManager=new LanguageManager();
        java.lang.reflect.Field f=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object u=f.get(null);
        Menu_CreateScenario_Cores_SetUp m=(Menu_CreateScenario_Cores_SetUp)u.getClass().getMethod("allocateInstance",Class.class).invoke(u,Menu_CreateScenario_Cores_SetUp.class);
        java.lang.reflect.Field list=m.getClass().getDeclaredField("brushCivs");
        list.setAccessible(true);
        list.set(m,new ArrayList<Integer>());
        inspect("single before type change");
        m.actionElement(3);
        System.out.println("single core runtime type="+CFG.game.getProvince(0).c.getCoreType(0));
        inspect("single after type change");
        session(1,1); seed();
        list.set(m,java.util.Arrays.asList(1));
        m.coreType=Province_CoreType.CoreArea;
        m.actionElement(2);
        System.out.println("brush core runtime type="+CFG.game.getProvince(0).c.getCoreType(0));
        inspect("brush after type change");
        session(601,1);
        int n=AssignTools400.fill(0,2);
        System.out.println("fill="+n+" strokes="+AssignTools400.strokes+" stored="+CFG.lCreateScenario_UndoAssignProvincesCivID.size());
        boolean undo = AssignTools400.undoStroke();
        int wrong=0;
        for(Province p:CFG.game.ps) if(p.owner!=1) ++wrong;
        System.out.println("undo="+undo+" still changed="+wrong+" retry="+AssignTools400.undoStroke());
        CFG.map = new AoCMap();
        CFG.lCreateScenario_UndoWastelandProvinces = new ArrayList<>();
        Menu_Editor_Scenarios selector=(Menu_Editor_Scenarios)u.getClass().getMethod("allocateInstance",Class.class).invoke(u,Menu_Editor_Scenarios.class);
        selector.actionElement(3);
        System.out.println("B via actual scenario selector, legacy undo size="+CFG.lCreateScenario_UndoAssignProvincesCivID.size());
        boolean redo=AssignTools400.redo();
        int overwrites=0;
        for(Province p:CFG.game.ps) if(p.owner!=3) ++overwrites;
        System.out.println("new scenario B redo="+redo+" overwritten provinces="+overwrites);
        session(1,1); seed();
        inspect("A before fill");
        System.out.println("fill="+AssignTools400.fill(0,2));
        inspect("after fill");
        System.out.println("undo="+AssignTools400.undoStroke());
        inspect("after undo");
        session(1,1); seed();
        inspect("before batch");
        System.out.println("dropLost="+CoreBatch400.dropLost(2));
        inspect("after drop");
        System.out.println("undoLast="+CoreBatch400.undoLast());
        inspect("after batch undo");
        session(1,1); seed();
        System.out.println("A dropLost="+CoreBatch400.dropLost(2));
        selector.actionElement(3);
        inspect("B before undo");
        System.out.println("B undoLast="+CoreBatch400.undoLast());
        inspect("B after undo");
        for (int n0 : new int[] {499,500,501,601,3000}) {
            session(n0,1);
            AssignTools400.resetHistory();
            check(AssignTools400.fill(0,2)==n0);
            check(AssignTools400.fill(0,3)==n0);
            check(AssignTools400.undoStroke()); owners(2);
            check(AssignTools400.undoStroke()); owners(1);
            check(AssignTools400.redo()); owners(2);
            check(AssignTools400.redo()); owners(3);
            if (n0==3000) {
                check(AssignTools400.fill(0,1)==n0);
                check(AssignTools400.undoStroke()); owners(3);
                check(AssignTools400.undoStroke()); owners(2);
                check(!AssignTools400.undoStroke());
                check(AssignTools400.redo()); owners(3);
                check(AssignTools400.fill(0,2)==n0);
                check(!AssignTools400.redo());
                System.out.println("whole stroke eviction and redo branch OK");
            }
            System.out.println("dual stroke fill undo redo OK "+n0);
        }
        session(1,1); AssignTools400.resetHistory(); seed();
        CoreBatch400.setType(0,1,Province_CoreType.CoreArea);
        inspect("non-owner");
        check(CFG.province_Cores_GameData.lProvinces.get(0).lCores.get(1).Type==Province_CoreType.CoreArea);
        session(1,1); AssignTools400.resetHistory();
        CFG.game.ps[0].c.addNewCore(1, 12, Province_CoreType.CoreArea);
        CoreBatch400.setType(0,0,Province_CoreType.Colony);
        inspect("implicit owner");
        Province_Core reloaded = new Province_Core();
        reloaded.addNewCore(1,12);
        CoreBatch400.loadCore(reloaded,1,12,CFG.province_Cores_GameData.lProvinces.get(0).lCores.get(0).Type);
        CoreBatch400.loadCore(reloaded,2,32,Province_CoreType.Colony);
        check(reloaded.getCoreType(0)==Province_CoreType.Colony && reloaded.getCivsSize()==2 && reloaded.getSinceTurnID(1)==32);
        System.out.println("reloaded owner override and non-owner insert OK");
        check(CFG.province_Cores_GameData.lProvinces.get(0).lCores.get(0).Type==Province_CoreType.Colony);
        session(1,3); AssignTools400.resetHistory(); seed();
        CFG.game.ps[0].c.increaseOwnership(1,0);
        CFG.game.ps[0].c.increaseOwnership(1,0);
        CFG.game.ps[0].c.increaseOwnership(2,0);
        byte[] exact=CFG.serialize(CFG.province_Cores_GameData);
        for(int j=0;j<3;j++){
            check(CoreBatch400.claimAll(3)==1);
            check(CoreBatch400.undoLast());
            check(java.util.Arrays.equals(exact,CFG.serialize(CFG.province_Cores_GameData)));
            check(CoreBatch400.dropLost(1)==1);
            check(CoreBatch400.undoLast());
            check(java.util.Arrays.equals(exact,CFG.serialize(CFG.province_Cores_GameData)));
            check(CFG.game.ps[0].c.getOwnership_CivsSize()==2 && CFG.game.ps[0].c.getOwnership_NumOfTurns(0)==2 && CFG.game.ps[0].c.getOwnership_NumOfTurns(1)==1);
            check(CFG.game.ps[0].c.getSinceTurnID(0)==4 && CFG.game.ps[0].c.getSinceTurnID(1)==7);
            check(CFG.game.ps[0].c.getCoreType(0)==Province_CoreType.CoreArea && CFG.game.ps[0].c.getCoreType(1)==Province_CoreType.Colony);
            check(CFG.game.ps[0].c.getCivID(0)==1 && CFG.game.ps[0].c.getCivID(1)==2);
        }
        System.out.println("batch exact serialized bytes, order, types and turn IDs OK");
        session(4,1); AssignTools400.resetHistory();
        check(CoreBatch400.claimAll(1)==4);
        check(CoreBatch400.undoLast());
        check(CFG.province_Cores_GameData.lProvinces.isEmpty());
        System.out.println("original empty records preserved OK");
    }
    static void check(boolean value){ if (!value) throw new AssertionError(); }
    static void owners(int owner){
        for (Province p:CFG.game.ps) check(p.owner==owner);
    }
}
// Minimal map fixture. CFG, AssignTools400, CoreBatch400, Undo_AssignProvinceCiv,
// Province_Core, Province_CoreType, Province_Cores_*_GameData come from the release.
class Game {
    Province[] ps;
    final Civilization[] civs={new Civilization(),new Civilization(),new Civilization(),new Civilization()};
    Game(int n,int owner){ps=new Province[n]; for(int i=0;i<n;i++) ps[i]=new Province(owner,i,n);}
    void initPlayers(){}
    Player getPlayer(int i){return new Player();}
    Game_Scenarios getGameScenarios(){return new Game_Scenarios();}
    int getActiveProvinceID(){return 0;}
    Selected_Provinces getSelectedProvinces(){return new Selected_Provinces();}
    int getProvincesSize(){return ps.length;}
    int getCivsSize(){return 4;}
    Province getProvince(int i){return ps[i];}
    Civilization getCiv(int i){return civs[i];}
    void setActiveProvinceID(int i){}
}
class Civilization {
    int units;
    int getNumOfUnits(){return units;}
    void setNumOfUnits(int n){units=Math.max(0,n);}
    int getCapitalProvinceID(){return -1;}
    int getNumOfProvinces(){return CFG.game.ps.length;}
    int getProvinceID(int i){return i;}
}
// No renderer in this map fixture. Preserve the same row data without font layout or combat callbacks.
class Province_Army {
    int civ,men;
    final Units_Equipment equipment;
    Province_Army(int civ,int men,int province,Units_Equipment equipment){
        this.civ=civ; this.men=Math.max(0,men); this.equipment=equipment;
    }
    int getCivID(){return civ;}
    int getArmy(){return men;}
    Units_Equipment getEquipment(){return equipment;}
}
class Province {
    int i,n,owner;
    Province_Core c = new Province_Core();
    final Save_Provinces_GameData saveProvinceData=new Save_Provinces_GameData();
    Province(int owner,int i,int n){
        this.owner=owner;this.i=i;this.n=n;
        saveProvinceData.iTrueOwnerOfProvince=owner;
        resetArmies(-1);
    }
    boolean getSeaProvince(){return false;}
    int getWasteland(){return -1;}
    int getCivID(){return owner;}
    int getNeighboringProvincesSize(){return (i>0?1:0)+(i+1<n?1:0);}
    int getNeighboringProvinces(int j){return i>0&&j==0?i-1:i+1;}
    void setCivID(int a,boolean b,boolean d){
        owner=a;
        saveProvinceData.lArmies.get(0).civ=a;
    }
    void setCivID(int a,boolean b){setCivID(a,b,true);}
    void resetArmies(int a){
        for (Province_Army row:saveProvinceData.lArmies) {
            Civilization civ=CFG.game.getCiv(row.getCivID());
            civ.setNumOfUnits(civ.getNumOfUnits()-row.getArmy());
        }
        saveProvinceData.lArmies.clear();
        saveProvinceData.lArmies.add(new Province_Army(owner,a,i,new Units_Equipment()));
        saveProvinceData.iCivsSize=1;
        saveProvinceData.iDefensivePosition=-1;
    }
    void updateDrawArmy(){}
    void uiEnsureCoreContainer(){}
    boolean getDrawProvince(){return true;}
    Province_Core getCore(){return c;}
}
class MenuManager { void setViewID(Menu menu){} void setCreate_Scenario_Assign_UndoButton(boolean b){} }
class UnionFlagsToGenerate_Manager {}
class Game_Calendar { static int TURN_ID=1; }
class FieldTouch { static void note(String s){System.out.println(s);} }
class Selected_Provinces {
    int getProvincesSize(){return 1;}
    int getProvince(int i){return 0;}
}
class SliderMenu { MenuElement getMenuElement(int i){return new MenuElement();} }
class MenuElement { void setText(String x){System.out.println("on-screen label="+x);} }
class LanguageManager { String get(String key){return key;} }
class Game_Scenarios {
    void editScenario(int id){
        CFG.CREATE_SCENARIO_GAME_DATA_TAG="B";
        CFG.province_Cores_GameData=new Province_Cores_GameData();
        for (Province p:CFG.game.ps) {p.setCivID(3,false,false); p.c=new Province_Core();}
    }
    void loadArmiesData(){}
}
class Player {void setCivID(int i){}}
class AoCMap {Map_BG getMapBG(){return new Map_BG();}}
class Map_BG {void disposeMinimapOfCivilizations(){}}
