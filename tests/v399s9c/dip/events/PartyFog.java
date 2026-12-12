package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.lang.reflect.*;
public class PartyFog {
    static void check(boolean b,String key) {if(!b)throw new AssertionError(key);}
    static void test(boolean met,boolean loseContact, int share)throws Exception{
        CFG.game=new Game(); CFG.game.player.met=met; OrderMenu.rows=null; OrderMenu.cb=null; PoliticalPower.earned=1000;
        PartyPolitics.State state=new PartyPolitics.State(new String[]{"hold","z_first","a_second"},new int[]{share,1000-share,0});
        state.incumbent="hold"; CFG.game.list[2].civGameData.partyPolitics184=state;
        Dip345.pickParty(1,2);
        if(loseContact) CFG.game.player.met=false;
        boolean known=DiplomaticIntel.known(1,2);
        Method show=DipData400.class.getDeclaredMethod("party", List.class,int.class,int.class,boolean.class);
        show.setAccessible(true); List<DipData400.Item> rows=new ArrayList<>(); show.invoke(null,rows,1,2,true);
        System.out.printf("met=%s currentKnown=%s visible=%s embargoBlock=%s partyBlock=%s picker=%s%n",met,known,DipData400.visible(CFG.game,2),Dip400.blockEmbargo(1,2),Dip400.blockParty(1,2),OrderMenu.rows);
        if(!known){
            check(rows.size()==1&&Dip400.blockEmbargo(1,2)!=null&&Dip400.blockParty(1,2)!=null,"hidden");
            if(!met)check(OrderMenu.rows==null,"opened hidden party list");
            else OrderMenu.cb.choose(0);
            check(!Dip345.support(1,2,state,0),"raw support");
            Dip400.embargoLegacy(1,2);
            check(PoliticalPower.earned==1000&&state.shares[0]==share&&Dip345.partyReady(1,2)==0,"party mutated");
            check(!Dip345.embargoed(1,2)&&CFG.game.rel[1]==0&&CFG.game.rel[2]==0,"embargo mutated");
            return;
        }
        check(rows.get(1).status.contains("估计支持率")&&rows.get(1).effect.contains("最多增 3 个百分点")&&rows.get(1).effect.contains("100%"),"cap");
        check(OrderMenu.rows.get(0).contains("估计支持率"),"legacy estimate");
        System.out.printf("advertised status=%s effect=%s%n",rows.get(1).status,rows.get(1).effect);
        OrderMenu.cb.choose(0);
        System.out.printf("after choose PP=%d, %d->%d, cooldown=%d, note=%s%n",PoliticalPower.earned,share,state.shares[0],Dip345.partyReady(1,2),FieldTouch.note);
        check(PoliticalPower.earned==500&&state.shares[0]==Math.min(share+30,1000)&&Dip345.partyReady(1,2)==6,"commit");
        Dip400.embargoLegacy(1,2); System.out.println("embargo="+Dip345.embargoed(1,2)+" relations="+Arrays.toString(CFG.game.rel)+" after PP="+PoliticalPower.earned+" note="+FieldTouch.note);check(PoliticalPower.earned==0&&Dip345.embargoed(1,2),"embargo");
    }
    static void stale()throws Exception {
        CFG.game.player.met=false;
        check(Dip400.doLift(1,2)==null&&!Dip345.embargoed(1,2),"lift after contact lost");
        CFG.game.player.met=true;
        Diplomacy399s9b.remember(1,2);
        check(Diplomacy399s9b.remembered(1)==2,"remember");
        CFG.game.player.met=false;
        check(Diplomacy399s9b.remembered(1)==0,"lost contact");
        CFG.game.player.met=true;
        CFG.game.player.civ=2;
        check(Diplomacy399s9b.remembered(1)==0&&!Diplomacy399s9b.selectable(1,2),"actor changed");
        CFG.game=new Game(); CFG.game.player.met=true;
        check(Diplomacy399s9b.remembered(1)==0,"changed game");
        System.out.println("D03 PASS actor / session / contact; lift still allowed");
    }
    static void hover() {
        int[] shares={330,220,125,125,100,100};
        var state = new PartyPolitics.State(new String[]{"hold","z_first","a_second","p4","p5","p6"},shares);
        state.incumbent="hold";
        CFG.game.list[2].civGameData.partyPolitics184=state;
        var shown=PartyChart.displayShares(2,state);
        String result=PartyChart.hoverText(2);
        for(int i=0;i<shown.length;i++) check(result.contains("约 "+PartyPolitics.percent(shown[i])+" · "+state.parties[i]), result);
        System.out.println("D05 PASS hover="+result.replace('\n','/'));
    }
    public static void main(String[] args)throws Exception{test(true,false,513);test(false,false,513);test(true,true,513);test(true,false,990);stale();hover();}
}
class Game_Calendar {static int TURN_ID=103; static int currentTurn(){return TURN_ID;}}
class CountryControl {static int player(int n){return n==1?0:-1;}}
class Player {int civ=1;boolean met;boolean getMetCivilization(int i){return met;} int getCivID(){return civ;}}
class IndustryRules {static class Country {Map materialOrders;HashSet<Integer> embargo345; HashMap<Integer,Integer> partyTurn345;}}
class Equipment {static IndustryRules.Country ensure(int n){return CFG.game.list[n].civGameData.industry;}}
class PoliticalPower {static int earned;static String display(int n){return ""+(earned/10);} static boolean canAfford(int a,int n){return earned>=n;} static boolean spend(int a,int n){earned-=n;return true;}}
class Dept314 {static String name(int i){return "C"+i;}}
class FieldTouch {static String note;static void note(String s){note=s;}}
class Hi341 {static String KEY="";}
class MenuManager { boolean getInGameView(){return true;}void rebuildInGame_Civ_Info_Actions(){}void rebuildInGame_Civ_Info_Diplomacy(){}}
class OrderMenu {
    interface Pick{void choose(int i);}
    static List<String> rows;static Pick cb;
    static void show(String title,List<String> list,Pick ask,Runnable cancel){rows=list;cb=ask;}
}
class FrontRoster {static int country(){return 1;}}
class CFG {static MenuManager menuManager=new MenuManager();static int FOG_OF_WAR=2,PLAYER_TURNID=0;static boolean SPECTATOR_MODE;static int getActiveCivInfo(){return 2;}static Game game=new Game();}
class Game {float[] rel=new float[3]; void setCivRelation_OfCivB(int a,int b,float f){rel[a]=f;}float getCivRelation_OfCivB(int a,int b){return rel[a];}Player player=new Player();boolean isAlly(int a,int b){return false;}int getPlayersSize(){return 1;} Player getPlayer(int i){return player;}
    boolean war;
    Civilization[] list={null,new Civilization(),new Civilization()};
    int getCivsSize(){return list.length;}
    Civilization getCiv(int n){return list[n];}
    boolean getCivsAtWar(int a,int b){return war;}
}
class Civilization {String getCivTag(){return "t";} Save_Civ_GameData civGameData=new Save_Civ_GameData(); int getNumOfProvinces(){return 5;}}
class Save_Civ_GameData {IndustryRules.Country industry=new IndustryRules.Country();
    PartyPolitics.State partyPolitics184;
    ScenarioSetup.Data scenarioInitialSetup; Float politicalStability370; DivisionModel.State divisionState;
    boolean changeLeader; String deputyImage,deputyName; LeaderOfCiv_GameData leaderData;
    float fModifier_Administration,fModifier_AttackBonus,fModifier_DefenseBonus,fModifier_EconomyGrowth,fModifier_IncomeProduction,fModifier_IncomeTaxation,fModifier_MilitaryUpkeep,fModifier_MovementPoints,fModifier_PopGrowth,fModifier_Research;
    void setLeader(LeaderOfCiv_GameData leader){leaderData=leader;}
}
class Scenario_GameData { List<ScenarioSetup.Data> initialCountrySetup; }
class PartyElections { static String schedule(Game g,int n,PartyPolitics.State s){return "schedule";} }
class PartyGovernment {
    static class Platform { String family="liberal", name="system"; }
    static Platform platform(Civilization c,PartyPolitics.State state,int i){return new Platform();}
    static void install(Game game,int c,PartyPolitics.State s,int i){} }
class PoliticsFilesAuthority {
    static PartyPolitics.Catalog data=new PartyPolitics.Catalog(Collections.emptyMap());
    static {
        for(String key:new String[]{"hold","z_first","a_second","p4","p5","p6"})data.entries.put(key,new PartyPolitics.Party(key,key,1,1,Collections.emptyList()));
    }
    static PartyPolitics.Catalog catalog(){return data;}
}
class CampaignTrade {static void invalidateCountryPreview(int id){}}
