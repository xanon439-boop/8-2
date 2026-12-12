package age.of.civilizations2.jakowski.lukasz;
import java.util.*;

public class VolAudit {
    static void check(boolean b,String what){ if(!b) throw new AssertionError(what); }
    static void init(boolean user) {
        CFG.game=new Game();
        CFG.FOG_OF_WAR=2;
        CountryControl.user=user;
        Game_Calendar.TURN_ID=9;
        DivisionRuntime.states.clear();
        Occ340.ally=false;
        WarDiplomacyRules.threat=false;
        WorldTension.tension=25f;
        for(int i=1;i<=20;i++) DivisionRuntime.state(1).divisions.add(new DivisionModel.Division(i));
        DivisionRuntime.state(1).next=21;
        Vol340.dirty();
    }
    static void fog() {
        init(true);
        check(!DiplomaticIntel.known(1,2),"country 2 unseen");
        check(!DipData400.visible(CFG.game,2),"country 2 absent in new panel");
        Vol340.diplomacy(1);
        System.out.println("FOG=2 / known=false / visible=false / overview="+OrderMenu.rows);
        OrderMenu.choose("派遣志愿军"); System.out.println("Legacy volunteer targets="+OrderMenu.rows);
        check(!OrderMenu.rows.toString().contains("C2") && !OrderMenu.rows.toString().contains("C3"),"hidden targets");
        check(Vol340.send(1,2,1)==0 && DipData400.volunteerWhy(1,2).contains("联系"),"hidden submission");
        CFG.game.player.met=true;
        Vol340.pickTarget(1);
        OrderMenu.choose("C2");
        CFG.game.player.met=false;
        OrderMenu.choose("派 1 个师");
        check(Vol340.at(1,2)==0,"contact lost after picker");
        CFG.game.player.met=true;
        Vol340.pickTarget(1);
        OrderMenu.choose("C2"); OrderMenu.choose("派 1 个师");
        check(Vol340.at(1,2)==1,"met and deployed");
        CFG.game.player.met=false;
        OrderMenu.choose("召回在");
        check(Vol340.at(1,2)==1,"first tap cannot recall");
        OrderMenu.Pick stale=OrderMenu.choose;
        OrderMenu.choose("取消"); stale.choose(1);
        check(Vol340.at(1,2)==1,"cancel stops delayed click");
        OrderMenu.choose("召回在"); Game_Calendar.TURN_ID++; OrderMenu.choose("确认召回");
        check(Vol340.at(1,2)==1,"next turn rejects");
        Vol340.diplomacy(1); OrderMenu.choose("召回在"); FrontRoster.viewer=4;
        OrderMenu.choose("确认召回"); FrontRoster.viewer=1;
        check(Vol340.at(1,2)==1,"wrong player rejects");
        Vol340.diplomacy(1); OrderMenu.choose("召回在");
        var saved=CFG.game; CFG.game=new Game(); OrderMenu.choose("确认召回"); CFG.game=saved;
        check(Vol340.at(1,2)==1,"different game rejects");
        Vol340.diplomacy(1); OrderMenu.choose("召回在");
        OrderMenu.Pick agreed=OrderMenu.choose; agreed.choose(1); agreed.choose(1);
        check(Vol340.at(1,2)==0 && Vol340.divisions(1)==20,"recall once even if contact lost");
        init(true);
        CFG.game.player.met=true;
        check(Vol340.send(1,2,1)==1,"narrow send");
        CFG.active=2;
        var narrow=new VolunteerRecall399s9b(1,2);
        narrow.run(); narrow.run(); CFG.active=3;
        OrderMenu.choose("确认召回");
        check(Vol340.at(1,2)==1,"narrow target changed");
        CFG.active=2;
        new VolunteerRecall399s9b(1,2).run();
        check(Vol340.at(1,2)==1,"narrow first tap");
        OrderMenu.choose("确认召回");
        check(Vol340.at(1,2)==0 && Dip345.refreshCount==1,"narrow recall");
        System.out.println("D1 D2 OK visibility, stale, cancel, confirmation, double tap, both recall menus");
    }
    static void threat() {
        for(float level:new float[]{24.9f,25f,75f}){
            init(false);
            WorldTension.tension=level;
            WarDiplomacyRules.threat=true;
            for(int t=9;t<=38;t++){
                Game_Calendar.TURN_ID=t;
                Vol340.advance(CFG.game);
                if((t+1)%5==0)Ai355.volunteers(1);
                check(Vol340.at(1,2)==0,"threat blocks "+level+" "+t);
            }
            WarDiplomacyRules.threat=false;
            Ai355.volunteers(1);
            check(Vol340.at(1,2)==1,"no threat control");
        }
        System.out.println("D4 OK 3 tension levels x 30 turns, permitted AI ignores player fog");
    }
    static void alignment(){
        init(true);
        CFG.game.player.met=true;
        Occ340.ally=true;
        check(Vol340.send(1,2,1)==0,"cannot dispatch against ally");
        Occ340.ally=false;
        check(Vol340.send(1,2,1)==1,"target at war, no ally");
        Occ340.ally=true;
        check(Vol340.involved(1,2),"allied with C3 now");
        for(int i=0;i<120;i++){ Game_Calendar.TURN_ID++; Vol340.advance(CFG.game); }
        System.out.println("C1 joins alliance with C3 after dispatch to C2 vs C3. After 120 turns involved="+Vol340.involved(1,2)+" / still at C2="+Vol340.at(1,2)+" / transit="+DivisionRuntime.state(2).divisions.get(0).volunteerTransit343);
        CFG.game.war=false;
        Vol340.advance(CFG.game);
        check(Vol340.at(1,2)==0,"peace return");
        System.out.println("Peace control: volunteers recalled");
    }
    static void transit(){
        init(true);
        CFG.game.player.met=true;
        var unit = DivisionRuntime.state(1).divisions.get(0);
        unit.men=200;
        check(Vol340.send(1,2,1)==1 && DivisionRuntime.state(2).divisions.contains(unit),"first deployment");
        for(int i=0;i<3;i++){Game_Calendar.TURN_ID++;Vol340.advance(CFG.game);}
        check(unit.volunteerTransit343==0,"arrival");
        check(Vol340.recall(1,2)==1 && unit.volunteerTransit343==3,"start return");
        System.out.println("After recall: remaining transit="+unit.volunteerTransit343+" / real BattlePlans.ready="+BattlePlans.ready(1,unit,false)+" / turn="+Game_Calendar.TURN_ID);
        for(var d:DivisionRuntime.state(1).divisions)if(d!=unit)d.marchTarget=1;
        for(int remaining=3;remaining>=1;--remaining){
            check(unit.volunteerTransit343==remaining && Vol340.send(1,3,1)==0,"return timer "+remaining);
            Game_Calendar.TURN_ID++; Vol340.advance(CFG.game);
        }
        check(unit.volunteerTransit343==0 && Vol340.send(1,3,1)==1 && DivisionRuntime.state(3).divisions.contains(unit),"after return");
        for(int i=0;i<3;i++){Game_Calendar.TURN_ID++;Vol340.advance(CFG.game);}
        check(unit.volunteerTransit343==0 && Game_Calendar.TURN_ID==18,"new arrival");
        init(true); CFG.game.player.met=true;
        unit=DivisionRuntime.state(1).divisions.get(0);
        unit.men=200;
        check(Vol340.send(1,2,1)==1 && Vol340.recall(1,2)==1,"repeat");
        check(Vol340.send(1,3,1)==1 && !DivisionRuntime.state(3).divisions.contains(unit),"next ready unit");
        System.out.println("D3 OK 3+3 turns, alternate unit selectable");
    }
    static void aid() {
        init(false);
        Game_Calendar.TURN_ID=11;
        DivisionRuntime.state(1).divisions.clear();
        DivisionRuntime.state(2).divisions.add(new DivisionModel.Division(1));
        Equipment.stocks=new double[]{0,100,0,0,0,0,100};
        Ai355.lendLease(1);
        double gap=Ai355.deficit(2)[0];
        double first=Equipment.stock(2,0);
        Ai355.lendLease(6);
        double both=Equipment.stock(2,0);
        System.out.println("2 donors (IDs 1,6). Gross lack=10 / received from donor 1="+first+" / reported gap after donation="+gap+" / total after both="+both);
        check(gap==10 && first==10 && both==20,"overfunded request");
        check(Equipment.stock(1,0)==90 && Equipment.stock(6,0)==90,"both charged");
    }
    public static void main(String[] args){ fog(); threat(); alignment(); transit(); aid(); }
}
class CFG { static int active; static int getActiveCivInfo(){return active;} static Game game; static int FOG_OF_WAR,PLAYER_TURNID; static boolean SPECTATOR_MODE; }
class Game_Calendar { static int TURN_ID; }
class Game {
    boolean war=true; Player player=new Player();
    int getCivsSize(){return 7;} int getPlayersSize(){return 1;}
    Civilization getCiv(int n){return new Civilization(n);}
    Province getProvince(int n){return new Province(n);}
    Player getPlayer(int n){return player;}
    boolean getCivsAtWar(int a,int b){return war && (a==2&&b==3 || a==3&&b==2);}
    boolean isAlly(int a,int b){return Occ340.friendly(a,b);}
    float getCivRelation_OfCivB(int a,int b){return b==2 ? 75f : -50f;}
}
class Civilization {
    int id; Civilization(int i){id=i;}
    int getNumOfProvinces(){return 14;}
    int getCapitalProvinceID(){return id;}
    int getIdeologyID(){return id==3?4:1;}
    String getCivName(){return "C"+id;}
    boolean isAtWar(){return CFG.game.war && (id==2||id==3);}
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
    static class State {long next=1; List<Division> divisions=new ArrayList<>(); List<Object> orders=new ArrayList<>(); void ensureLists(){} long next(){return next++;}}
    static class Division {
       int[] rail398t; boolean exercising; int withdrawFrom397l,withdrawTo397l; int men=100,volunteerFrom340,volunteerTransit343,province; String name="unit"; double stability,entrenchment; long id,volunteerOrigin358,marchTarget; boolean volunteerSelf343,moving;
       Template template=new Template(); double[] equipment=new double[6]; Division(long i){id=i;}
    }
    static class Template {int manpower(){return 100;}}
}

class LandingPlan {static Set<Long> committed(DivisionModel.State st,boolean b){return Collections.emptySet();}}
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
