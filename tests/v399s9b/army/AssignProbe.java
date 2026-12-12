package age.of.civilizations2.jakowski.lukasz;
import java.lang.reflect.*;
import java.util.*;
public class AssignProbe {
    static Object unsafe;
    static <T> T allocate(Class<T> cls) throws Exception {return cls.cast(unsafe.getClass().getMethod("allocateInstance",Class.class).invoke(unsafe,cls));}
    static int checks;
    static void check(boolean pass, String label) {
        checks++;
        if (!pass) throw new AssertionError(label);
    }
    static void field(Province p, String name, Object value) throws Exception {
        Field f=Province.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(p,value);
    }
    static Province make(int id,int men)throws Exception {
        Province p=allocate(Province.class);
        field(p,"drawProvince",true);
        field(p,"iProvinceID",id);
        p.saveProvinceData=allocate(Save_Provinces_GameData.class);
        p.saveProvinceData.wastelandLevel=-1;
        p.saveProvinceData.lArmies=new ArrayList<>();
        p.saveProvinceData.lArmies.add(new Province_Army(1,men,id));
        p.saveProvinceData.iCivsSize=1;
        p.saveProvinceData.iTrueOwnerOfProvince=1;
        return p;
    }
    static void rows(String expected)throws Exception {
        Scenario_GameData_Armies s=new Scenario_GameData_Armies();
        s.buildData();
        Scenario_GameData_Armies read=(Scenario_GameData_Armies)CFG.deserialize(CFG.serialize(s));
        String out="";
        for (Scenario_GameData_Army a:read.lArmies) out+=a.getProvinceID()+"/"+a.getCivID()+"="+a.getArmy()+" ";
        check(out.trim().equals(expected),"_A "+out+" expected "+expected);
        System.out.println("owner="+CFG.game.p.getCivID()+" _A rows="+read.lArmies.size()+" "+out.trim());
    }
    static void totals(int c1, int c2, int c3) {
        check(CFG.game.civ[1].count==c1 && CFG.game.civ[2].count==c2 && CFG.game.civ[3].count==c3,"civilization totals");
    }
    static void paint(int pid, int owner) throws Exception {
        CFG.game.active=pid;
        CFG.iCreateScenario_AssignProvinces_Civ=owner;
        CFG.brushTool=false;
        Class<?> cls=Class.forName(AssignProbe.class.getPackage().getName()+".Map_TouchManager$27");
        cls.getMethod("extraAction",int.class,int.class).invoke(allocate(cls),0,0);
    }
    public static void main(String[] argv)throws Exception{
        Field f=Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");f.setAccessible(true);unsafe=f.get(null);
        CFG.game=new Game();CFG.menuManager=new MenuManager();
        CFG.FOG_OF_WAR=0;
        CFG.lCreateScenario_UndoAssignProvincesCivID=new ArrayList<>();
        f=CFG.class.getDeclaredField("renderUpdate_3"); f.setAccessible(true);
        f.set(null, Proxy.newProxyInstance(f.getType().getClassLoader(),new Class<?>[]{f.getType()},(o,m,a)->null));
        Province p=CFG.game.p=make(0,111);
        Province q=CFG.game.q=make(1,0);
        field(p,"lNeighboringProvinces",Collections.singletonList((short)1));
        field(p,"iNeighboringProvincesSize",1);
        p.saveProvinceData.lArmies.add(new Province_Army(3,22,0));
        p.saveProvinceData.iCivsSize=2;
        p.saveProvinceData.iDefensivePosition=7;
        Units_Equipment eq=p.saveProvinceData.lArmies.get(1).getEquipment();
        eq.iNum=42;eq.name="测试";eq.AttackBonus=0.3f;eq.DefenceBonus=0.7f;eq.MadeOfCivID=3;
        String original="0/1=111 0/3=22";
        rows(original);
        check(AssignTools400.fill(0,1)==0,"同国不产生记录");
        check(AssignTools400.fill(0,2)==2,"填充两省");
        totals(89,200,178);
        rows("");
        eq.iNum=99;
        check(AssignTools400.undoStroke(),"按笔撤销");
        check(p.getCivID()==1 && q.getCivID()==1 && p.saveProvinceData.iCivsSize==2
                && p.saveProvinceData.iDefensivePosition==7,"驻军与防御位置");
        totals(200,200,200);
        rows(original);
        Units_Equipment restored=p.saveProvinceData.lArmies.get(1).getEquipment();
        check(restored.iNum==42 && restored.name.equals("测试") && restored.AttackBonus==0.3f
                && restored.DefenceBonus==0.7f && restored.MadeOfCivID==3,"装备值与快照独立");
        restored.iNum=43;
        check(!AssignTools400.redo() && restored.iNum==43,"不得覆盖后改的装备");
        restored.iNum=42;
        check(AssignTools400.redo(),"允许无冲突重做");
        rows("");
        q.saveProvinceData.iDefensivePosition=9;
        check(!AssignTools400.undoStroke() && p.getCivID()==2 && q.getCivID()==2,"不得覆盖后改的防御位置");
        q.saveProvinceData.iDefensivePosition=-1;
        check(AssignTools400.undoStroke(),"再次撤销");
        totals(200,200,200);
        q.saveProvinceData.lArmies.add(new Province_Army(3,47,1));
        q.saveProvinceData.iCivsSize=2;
        check(!AssignTools400.redo() && p.getCivID()==1 && q.getCivID()==1,"第二省增兵必须整笔取消");
        rows(original+" 1/3=47");
        AssignTools400.touchDown();
        paint(0,2);
        check(!AssignTools400.redo(),"重做分支应清空");
        AssignTools400.touchDown();
        paint(0,3);
        check(AssignTools400.undoStroke() && p.getCivID()==2,"普通涂色第二笔");
        check(AssignTools400.undoStroke() && p.getCivID()==1,"普通涂色第一笔");
        check(AssignTools400.redo() && p.getCivID()==2,"普通涂色重做 1");
        check(AssignTools400.redo() && p.getCivID()==3,"普通涂色重做 2");
        check(AssignTools400.undoStroke() && AssignTools400.undoStroke(),"多笔再次撤销");
        totals(200,200,200);
        rows(original+" 1/3=47");
        CFG.game.civ[1].count=10;
        AssignTools400.touchDown();
        paint(0,2);
        totals(0,200,178);
        check(AssignTools400.undoStroke(),"历史计数低于驻军时回补实扣兵额");
        totals(10,200,200);
        AssignTools400.resetHistory();
        check(!AssignTools400.undoStroke() && !AssignTools400.redo(),"切换剧本不得串历史");
        System.out.println("PASS E08 restore and reject stale edits, checks="+checks);
    }
}
class Game {
    Player getPlayer(int i){return new Player();}float getCivRelation_OfCivB(int a,int b){return 50f;}
    int active;
    Province p,q;
    Civilization[] civ={new Civilization(),new Civilization(),new Civilization(),new Civilization()};
    Province getProvince(int i){return i==0?p:q;}int getProvincesSize(){return 2;}int getCivsSize(){return 4;}
    Civilization getCiv(int id){return civ[id];}
    void setActiveProvinceID(int id){active=id;} int getActiveProvinceID(){return active;}
    void addLoadArmiesWidth_ErrorIDs(int i){}
}
class Civilization {int count=200;int getCapitalProvinceID(){return -1;}int getNumOfUnits(){return count;}void setNumOfUnits(int n){count=Math.max(0,n);}}
class MenuManager {boolean getInGameView(){return false;}void setCreate_Scenario_Assign_UndoButton(boolean b){}}
class UnionFlagsToGenerate_Manager {}
class MarchSupply386 {static void army(int i,Province_Army a){}}
class ArmyHealth {static void changed(int i,int j,int k,int l){}}
class SupplyRules {static void invalidate(){}}
class IndustryArmy {static void owner(Province p,int civ,boolean x,boolean y){p.saveProvinceData.lArmies.get(0).setCivID(civ);}}
class FuelStorage {static void invalidateCapacity(){}}
class SupplyNetwork {static void beforeCenterChange(Province p,int civ,boolean x){}}
class WarBriefing {static void invalidateControl(){}}
class WarRepair195 {static void changed(){}}
class CampaignTrade {static void invalidatePreview(){}}
class EditorMapPicker {static void invalidateOutline(){}}
class Rail361 {static void routesChanged(){}}
class Player {int getCivID(){return 1;}}
