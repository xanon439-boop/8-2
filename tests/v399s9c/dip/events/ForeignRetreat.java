package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
public class ForeignRetreat {
    static void test(boolean shipment,boolean retreat) throws Exception {
        CFG.game=new Game();CFG.game.player.met=true;CFG.FOG_OF_WAR=2;
        CountryControl.user=true;Game_Calendar.TURN_ID=19;DivisionRuntime.states.clear();
        DivisionModel.State st=DivisionRuntime.state(1);
        for(int i=1;i<=20;i++) {var d=new DivisionModel.Division(i); d.province=1;if(i>1)d.exercising=true;st.divisions.add(d);}
        st.next=21;
        Vol340.dirty();
        var unit=st.divisions.get(0); unit.province=4;
        if(retreat) LandingCombat.beginRetreat(unit,1);
        if(shipment) unit.retreatShipTurn=20;
        boolean ready=BattlePlans.ready(1,unit,false);
        var reserved=LandingPlan.committed(st,true);
        boolean stationed=Land397l.stationed(unit);
        int sent=Vol340.send(1,2,1);
        System.out.printf("retreat=%s shipment=%s stationed=%s ready=%s reserved=%s sent=%d recipientContains=%s province=%d retreatPort=%d volunteerTransit=%d%n",retreat,shipment,stationed,ready,reserved,sent,DivisionRuntime.state(2).divisions.contains(unit),unit.province,unit.retreatPort,unit.volunteerTransit343);
        if(sent!=(retreat?0:1)||ready==retreat)throw new AssertionError("unexpected eligibility");
        if(retreat){
            if(unit.volunteerTransit343!=0||unit.province!=4||unit.retreatPort!=2)throw new AssertionError("state changed");
            var done=LandingCombat.class.getDeclaredMethod("finishRetreat",DivisionModel.State.class,DivisionModel.Division.class);
            done.setAccessible(true);
            unit.province=1;
            done.invoke(null,st,unit);
            Game_Calendar.TURN_ID++;
            Vol340.dirty();
            if(unit.retreatPort!=0||!BattlePlans.ready(1,unit,false)||Vol340.send(1,2,1)!=1)throw new AssertionError("after arrival");
            System.out.println("D02 PASS available after landing retreat");
        }
    }
    public static void main(String[]args)throws Exception{test(false,false);test(true,true);test(false,true);}
}
class PhaseClock {static int turn(){return Game_Calendar.TURN_ID;}}
class CampaignRepairs {static void resetMarchWait(DivisionModel.Division x,long l){}}
class ArmyTransit {static boolean sea(int prov){return false;}}
class CFG { static int active; static int getActiveCivInfo(){return active;} static Game game; static int FOG_OF_WAR,PLAYER_TURNID; static boolean SPECTATOR_MODE; }
class Game_Calendar { static int TURN_ID; }
class Game {
    boolean war=true; Player player=new Player();
    int getCivsSize(){return 7;} int getPlayersSize(){return 1;}
    Civilization getCiv(int n){return new Civilization(n);}
    Province getProvince(int n){return new Province(n);}
    Player getPlayer(int n){return player;}
    boolean getCivsAtWar(int a,int b){return war && (a==1&&b==4 || a==4&&b==1 || a==2&&b==3 || a==3&&b==2);}
    boolean isAlly(int a,int b){return Occ340.friendly(a,b);}
    float getCivRelation_OfCivB(int a,int b){return b==2 ? 75f : -50f;}
}
class Civilization {
    int id; Civilization(int i){id=i;}
    int getNumOfProvinces(){return 14;}
    int getCapitalProvinceID(){return id;}
    int getIdeologyID(){return id==3?4:1;}
    String getCivName(){return "C"+id;}
    boolean isAtWar(){return CFG.game.war && (id==1||id==4||id==2||id==3);}
}
class Player {boolean met; boolean getMetCivilization(int i){return met;}}
class Province { int owner; Province(int i){owner=i;} boolean getSeaProvince(){return false;} int getCivID(){return owner;} }
class FrontlineRules {static boolean valid(int n){return n>0&&n<7;}}
class FrontRoster {static int viewer=1; static int country(){return viewer;}}
class CountryControl {static boolean user; static int player(int n){return user&&n==1 ? 0 : -1;}}
class WarDiplomacyRules {static boolean threat; static Set<Integer> claimThreatsOn(int n){return threat&&n==1?Collections.singleton(4):Collections.emptySet();}}
class WorldTension {static float tension; static float get(){return tension;} static String shortLabel(){return "test";}}
class Vol343 {static void checkSession380v(){} static void dirty(){} static int count(int a,int b){return 0;} }
class Occ340 {static boolean ally; static boolean friendly(int n,int t){return ally && (n==1&&t==3 || n==3&&t==1);}}
class Politics356 {static int civilWarOpponent(int t){return -1;} static boolean same(int a,int b){return true;}}
class Kr398g {static int bonusVolunteers(int n){return 0;}}
class DivisionIndex280 {static void identitiesChanged(){}}
class ArmyIndex371 {static void moved(DivisionModel.Division d){}}
class DivisionRuntime {
    static Map<Integer,DivisionModel.State> states=new HashMap<>();
    static boolean active(int i){return i>0&&i<7;}
    static DivisionModel.State state(int i){return states.computeIfAbsent(i,x->new DivisionModel.State());}
    static void project(int i){}
}
class DivisionModel {
    static class State { List<BattlePlans.Plan> battlePlans=new ArrayList<>();long next=1; List<Division> divisions=new ArrayList<>(); List<Object> orders=new ArrayList<>(); void ensureLists(){} long next(){return next++;}}
    static class Division {
       int retreatPort,retreatShipTurn,retreatWait,retreatProgress,retreatEnemy,ferryCoast,travelEnemy,marchEnemy;boolean retreatCoastal,marchAttack;String marchBlocked;long stagingRoute180,staged180,retreatLanding;int[] rail398t; boolean exercising; int withdrawFrom397l,withdrawTo397l; int men=100,volunteerFrom340,volunteerTransit343,province; String name="unit"; double stability,entrenchment; long id,volunteerOrigin358,marchTarget; boolean volunteerSelf343,moving;
       Template template=new Template(); double[] equipment=new double[6]; Division(long i){id=i;}
    }
    static class Template {int manpower(){return 100;}}
}

class IndustryRules {static class Country {Map<Long,Integer> openingFree321,openingPrepaid321;} static Country country(int c){return new Country();}}
class Equipment {
   static boolean movable(DivisionModel.Division d){return !Land397l.pending(d);}
   static int N=6,SUPPLY=5; static double[] stocks;
   static double stock(int n,int k){return k==0 ? stocks[n] : 0;}
   static double[] recipe(DivisionModel.Template t,double amount){return new double[]{10,0,0,0,0,0};}
   static double lendLease(int a,int b,int k,double n){double moved=Math.min(n,stock(a,k)); stocks[a]-=moved; stocks[b]+=moved;return moved;}
}
class Dip345 {static int refreshCount; static void refresh(){refreshCount++;}static boolean lend(int a,int b){return true;} static void relation(int a,int b,float f){}}
class FieldTouch {static String last; static void note(String n){last=n;}}
class Dept314 {static List<Integer> claimTargets(int n){return Collections.emptyList();} static String name(int t){return "C"+t;}}
class Dept397y {static void mark(int n){}}
class Ui366 {static Runnable countryPicker(int n){return ()->{};}}
class Hi341 {static String good(String s){return s;} static String warn(String s){return s;} static String key(String s){return s;}}
class OrderMenu {
    interface Pick {void choose(int i);}
    static List<String> rows; static Pick choose;
    static void show(String s,List<String> list,Pick p,Runnable back){rows=list;choose=p;}
    static void choose(String label){for(int i=0;i<rows.size();i++)if(rows.get(i).contains(label)){choose.choose(i);return;}throw new AssertionError(label+rows);}
}
