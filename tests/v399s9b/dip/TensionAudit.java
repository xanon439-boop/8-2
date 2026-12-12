package age.of.civilizations2.jakowski.lukasz;
public class TensionAudit {
    static void check(boolean b,String reason){if(!b)throw new AssertionError(reason);}
    static void tick(){
        Game_Calendar.TURN_ID++;
        Game_Calendar.currentDay+=3;
        int n=Game_Calendar.getNumOfDaysInMonth(Game_Calendar.currentMonth);
        if(Game_Calendar.currentDay>n){
            Game_Calendar.currentDay-=n;
            if(++Game_Calendar.currentMonth>12){ Game_Calendar.currentMonth=1;Game_Calendar.currentYear++; }
        }
        WorldTension.advanceTurn();
        float v=WorldTension.get();
        WorldTension.advanceTurn();
        check(v==WorldTension.get(),"double settlement");
    }
    public static void main(String[] args){
        CFG.game=new Game();
        Game_Calendar.currentYear=1936;
        Game_Calendar.currentDay=1;
        Game_Calendar.currentMonth=1;
        Game_Calendar.TURN_ID=1;
        WorldTension.sessionGame=CFG.game;
        TensionBalance.Snapshot s=CFG.game.campaignTension;
        for(int i=0;i<600;i++){
            WorldTension.add(10f);
            TensionBalance.claim();
            Tension390.treaty(s,1,10f);
            Tension359.claimDone(1,2);
            TensionBalance.war(1,2);
            tick();
            check(WorldTension.get()==0,"unauthorized growth");
        }
        System.out.println("600 turns (3 days each), claims + activity + treaty + no actual war: "+WorldTension.get());
        CFG.game.started=true;
        for(int i=0;i<20;i++)TensionBalance.war(1,2);
        check(WorldTension.get()==3,"war release cap");
        tick();check(WorldTension.get()==6,"second 3 days");
        tick();check(WorldTension.get()==7,"one 7-point declaration");
        System.out.println("20 repeated same-war notifications: 3 / 6 / "+WorldTension.get());
        FocusTrees.Node node=new FocusTrees.Node();
        node.id="test"; node.tension=5.0;
        for(int i=0;i<20;i++) Tension390.focusNode(1,node);
        tick();tick();
        check(WorldTension.get()==12,"once per focus");
        System.out.println("20 same-focus applications (+5): "+WorldTension.get());
        Tension359.scripted(1, 21f);
        check(WorldTension.get()==21,"scenario event");
        System.out.println("Script sets 21: "+WorldTension.get());
        CFG.game.started=false;
        Tension359.peace();
        float old=WorldTension.get();
        check(old==19,"peace");
        for(int i=0;i<1500;i++){tick(); float v=WorldTension.get(); check(v>=0&&v<=old,"decay"); old=v;}
        System.out.println("1500 peaceful turns: "+old+" / pending="+s.tensionPending390.size()+" / entries="+s.entries359e.size());
    }
}
class CFG { static Game game; static Game_Ages gameAges; }
class Game {
    boolean started; TensionBalance.Snapshot campaignTension=new TensionBalance.Snapshot();
    int getWarID(int a,int b){return started?0:-1;} War_GameData getWar(int i){return new War_GameData();}
    int getCivsSize(){return 3;} Civilization getCiv(int n){return new Civilization();}
}
class Civilization {int getNumOfProvinces(){return 20;} boolean isAtWar(){return CFG.game.started;}}
class FrontlineRules {static boolean valid(int n){return n>0&&n<3;}}
class War_GameData {
    String WAR_TAG="war-1"; int getWarTurnID(){return 601;} int getAggressorsSize(){return 1;} int getDefendersSize(){return 1;}
    WarCiv_GameData getAggressorID(int i){return new WarCiv_GameData(1);} WarCiv_GameData getDefenderID(int i){return new WarCiv_GameData(2);}
}
class WarCiv_GameData {int id; WarCiv_GameData(int i){id=i;} int getCivID(){return id;}}
