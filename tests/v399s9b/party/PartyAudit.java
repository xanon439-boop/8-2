package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.lang.reflect.*;

public class PartyAudit {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static PartyPolitics.State state(int... shares){
        PartyPolitics.State s=new PartyPolitics.State(new String[]{"hold","z_first","a_second"},shares);
        s.incumbent="hold";return s;
    }
    static PartyPolitics.State opening(PartyPolitics.State s){
        ScenarioSetup.Data data=new ScenarioSetup.Data(); data.partyOpening185=s;
        PartyScenario.apply((ScenarioSetup.Data)ScenarioSetup.copy(data),CFG.game.getCiv(2));
        return PartyPolitics.state(2);
    }
    static void cycle(){
        Random r=new Random(3999L);
        int rounds=0;
        for(int n:new int[]{1,2,3,10,17,128}){
            int[] weights=new int[n]; String[] ids=new String[n];
            for(int i=0;i<n;i++){ids[i]="p"+i;weights[i]=r.nextInt(1001);}
            PartyPolitics.State s=new PartyPolitics.State(ids,PartyPolitics.normalize(weights));
            s.incumbent=ids[0];
            for(int j=0;j<3000;j++){
                int k=r.nextInt(n);
                if(j%7==0)PartyPolitics.ban(s,k);
                else if(j%5==0)PartyPolitics.repeal(s,k);
                else PartyPolitics.setShare(s,k,r.nextInt(1500)-200);
                int sum=0;
                for(int i=0;i<n;i++){
                    check(s.shares[i]>=0&&s.shares[i]<=1000,"bounds");
                    check(!PartyPolitics.banned(s,i)||s.shares[i]==0,"banned share");
                    sum+=s.shares[i];
                }
                check(sum==1000,"share sum");
                check(PartyPolitics.incumbent(s)==0 && !PartyPolitics.banned(s,PartyPolitics.winner(s)),"office or winner");
                rounds++;
            }
        }
        System.out.println("Legal support/ban/repeal invariants passed: "+rounds+" iterations, totals 1000; n=1,2,3,10,17,128");
    }
    static void tie(){
        var s=opening(state(100,450,450));
        System.out.println("Roster="+Arrays.toString(s.parties)+" / shares="+Arrays.toString(s.shares)+" / winner="+PartyPolitics.winner(s)+" / opposition="+PartyElections.opposition(s)+" / "+PartyElections.standing(s).replace('\n',' '));
        check(PartyElections.standing(s).contains("ID 字典序") && PartyPolitics.winner(s)==2 && PartyElections.opposition(s)==2,"ID tie rule");
        s.incumbent="z_first";
        check(PartyPolitics.winner(s)==1,"incumbent tie");
        System.out.println("Incumbent tied: "+PartyElections.standing(s).replace('\n',' '));
    }
    static void disclosure() throws Exception{
        var s=opening(state(513,274,213));
        int[] shown=PartyChart.displayShares(2,s);
        List<DipData400.Item> rows=new ArrayList<>();
        Method show=DipData400.class.getDeclaredMethod("party", List.class,int.class,int.class,boolean.class);
        show.setAccessible(true);show.invoke(null,rows,1,2,true);
        System.out.print("Viewer C1 / foreign C2 real="+Arrays.toString(s.shares)+" / chart="+Arrays.toString(shown)+" / diplomacy=");
        for(var row:rows)System.out.print(row.status+" ");
        System.out.println();
        check(!Arrays.equals(shown,s.shares) && rows.get(1).status.contains("52.6%") && rows.get(2).status.contains("26.3%") && rows.get(3).status.contains("21.1%") && s.shares[0]==513,"foreign precision");
        check(Arrays.equals(PartyChart.displayShares(1,s),s.shares),"domestic chart");
        CFG.game.war=true; rows.clear(); show.invoke(null,rows,1,2,true); check(rows.size()==1,"wartime party selection"); CFG.game.war=false;
        System.out.println("Domestic chart exact / war disables disclosure in diplomatic picker");
    }
    static void reject(PartyPolitics.State bad,String key){
        var original=PartyPolitics.state(2);
        Scenario_GameData main=new Scenario_GameData();
        ScenarioSetup.Data d=new ScenarioSetup.Data(); d.partyOpening185=bad;
        main.initialCountrySetup=Collections.singletonList(d);
        try {
            PartyOpening399s9b.validate(main);
            throw new AssertionError("accepted invalid "+key);
        } catch(java.io.IOException e){
            check(e.getMessage().contains("#1") && e.getMessage().contains(key),e.toString());
            System.out.println(e.getMessage());
        }
        try {
            ScenarioWarSupport.apply(main,0,CFG.game.getCiv(2));
            throw new AssertionError("invalid state applied "+key);
        } catch(Exception e){
            check(e instanceof java.io.IOException && e.getMessage().contains(key),e.toString());
            check(PartyPolitics.state(2)==original,"existing party overwritten");
        }
    }
    static void old() throws Exception{
        PartyOpening399s9b.validate(new Scenario_GameData());
        reject(state(900,250,50),"1200");
        reject(state(600,400),"长度");
        reject(state(650,-1,351),"shares[1]");
        reject(new PartyPolitics.State(new String[]{"hold"},null),"shares");
        reject(new PartyPolitics.State(null,new int[]{1000}),"parties");
        var invalid=state(200,400,400);
        invalid.parties[2]=invalid.parties[1];
        reject(invalid,"重复 ID");
        invalid=state(200,400,400); invalid.incumbent="absent"; reject(invalid,"incumbent");
        invalid=state(200,400,400); invalid.parties[2]=" "; reject(invalid,"parties[2]");
        var zero=opening(state(0,400,600));
        check(PartyPolitics.incumbent(zero)==0 && zero.shares[0]==0,"zero incumbent");
        var single=new PartyPolitics.State(new String[]{"hold"},new int[]{1000}); single.incumbent="hold";
        check(opening(single).shares[0]==1000,"one party");
        System.out.println("P01 P02 OK invalid party files rejected before applying, valid zero and single party retained");
    }
    static void install(){
        var s=opening(state(100,450,450));
        PartyElections.installed(CFG.game,2,s,1);
        check(s.incumbent.equals("z_first") && PartyPolitics.incumbent(s)==1,"office changed");
        PartyPolitics.ban(s,2);
        PartyElections.installed(CFG.game,2,s,2);
        check(s.incumbent.equals("z_first"),"banned incumbent veto");
        System.out.println("Install #1: "+s.incumbent+" / banned #2 blocked");
    }
    static void schedule() throws Exception{
        Method next=PartyElections.class.getDeclaredMethod("nextAfter",int.class,int.class,int.class);
        next.setAccessible(true);
        Method days=PartyElections.class.getDeclaredMethod("daysUntil",int.class,int.class);
        days.setAccessible(true);
        int count=0;
        for(int term=1;term<=12;term++){
            int first=PartyElections.date(1936,12,31);int stride=10000*term;
            for(int year=1936;year<2080;year++){
                int today=PartyElections.date(year,12,31);int result=(Integer)next.invoke(null,first,today,stride);
                check(result>today && result<=today+stride && (result-first)%stride==0,"calendar");
                count++;
            }
            check((Long)days.invoke(null,first,first+stride)==365L*term,"year length");
        }
        System.out.println("Election date arithmetic: "+count+" cases passed; 1-12 year terms / 365-day years");
    }
    public static void main(String[] args)throws Exception{cycle();tie();disclosure();old();schedule();install();}
}
class FrontRoster {static int country(){return 1;}}
class CFG {static Game game=new Game();}
class Game {
    boolean war;
    Civilization[] list={null,new Civilization(),new Civilization()};
    int getCivsSize(){return list.length;}
    Civilization getCiv(int n){return list[n];}
    boolean getCivsAtWar(int a,int b){return war;}
}
class Civilization {String getCivTag(){return "t";} Save_Civ_GameData civGameData=new Save_Civ_GameData(); int getNumOfProvinces(){return 5;}}
class Save_Civ_GameData {
    PartyPolitics.State partyPolitics184;
    ScenarioSetup.Data scenarioInitialSetup; Float politicalStability370; DivisionModel.State divisionState;
    boolean changeLeader; String deputyImage,deputyName; LeaderOfCiv_GameData leaderData;
    float fModifier_Administration,fModifier_AttackBonus,fModifier_DefenseBonus,fModifier_EconomyGrowth,fModifier_IncomeProduction,fModifier_IncomeTaxation,fModifier_MilitaryUpkeep,fModifier_MovementPoints,fModifier_PopGrowth,fModifier_Research;
    void setLeader(LeaderOfCiv_GameData leader){leaderData=leader;}
}
class Scenario_GameData { List<ScenarioSetup.Data> initialCountrySetup; }
class PartyGovernment { static void install(Game game,int c,PartyPolitics.State s,int i){} }
class PoliticsFilesAuthority {
    static PartyPolitics.Catalog data=new PartyPolitics.Catalog(Collections.emptyMap());
    static {
        for(String key:new String[]{"hold","z_first","a_second"})data.entries.put(key,new PartyPolitics.Party(key,key,1,1,Collections.emptyList()));
    }
    static PartyPolitics.Catalog catalog(){return data;}
}
class Dip345 {
    static int ATTACHE_PP=25,EMBARGO_PP=25,PARTY_PP=50,PARTY_COOLDOWN=5;
    static int partyReady(int a,int b){return 0;}
    static boolean hasPartyChoice(PartyPolitics.State s){return true;}
    static String shorten(String s){return s;}
}
class PoliticalPower {static boolean canAfford(int a,int n){return true;}}
