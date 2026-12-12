package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
public class GhostClaim {
    static void check(boolean b,String key) {if(!b)throw new AssertionError(key);}
    static void test(boolean deadSource,boolean deadTarget,boolean isAi) {
        WarDiplomacyRules.reset();
        Game g=CFG.game=new Game();
        IndustryRules.map.clear();
        Game_Calendar.TURN_ID=100;
        WorldTension.level=0;
        PartyGovernment.platform.claimTension=0;
        CountryControl.ai=isAi;
        WarDiplomacyRules.ensure();
        WarDiplomacyRules.ClaimState claim=new WarDiplomacyRules.ClaimState(1,2,41,60);
        claim.progressTurns=59;
        WarDiplomacyRules.CLAIMS.put((1L<<32)|2L,claim);
        g.cs[2].size=deadTarget?0:2;
        if(deadSource)g.cs[1].size=0;
        Game_Calendar.TURN_ID++;
        WarDiplomacyRules.advanceTurn();
        boolean valid=WarDiplomacyRules.hasValidClaim(1,2);
        System.out.printf("AI=%s source=%d target=%d progress=%d/60 ready=%s threat=%s calls_to_Game.declareWar=%d%n",isAi,g.cs[1].size,g.cs[2].size,claim.progressTurns,valid,WarDiplomacyRules.claimThreatsOn(2),g.calls);
        if(deadSource||deadTarget) {
            check(claim.progressTurns==59 && !valid && g.calls==0,"extinct");
            check(WarDiplomacyRules.claimThreatsOn(2).isEmpty()&&WarDiplomacyRules.activeFabrications(1)==0,"threat or slot");
            check(!WarDiplomacyRules.canStartClaim(1,2),"start claim on dead");
            check(WarDiplomacyRules.CLAIMS.isEmpty(),"drop");
        }
        else if(!isAi)check(claim.progressTurns==60&&valid,"claim target not validated");
        else check(g.calls==1,"AI does not request war");
    }
    static void restore() {
        test(false,true,false);
        Game g=CFG.game;
        var claim=new WarDiplomacyRules.ClaimState(1,2,41,60);
        claim.progressTurns=59;
        WarDiplomacyRules.CLAIMS.put((1L<<32)|2L,claim);
        WarDiplomacyRules.syncPersistence();
        check(WarDiplomacyRules.claimsFrom(1).isEmpty() && WarDiplomacyRules.activeFabrications(1)==0,"dead hidden");
        check(IndustryRules.country(1).persistedClaims==null||!IndustryRules.country(1).persistedClaims.containsKey(2),"dead saved");
        g.cs[2].occupied=1;
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(claim.progressTurns==59&&WarDiplomacyRules.getClaim(1,2)==claim,"occupied pauses");
        g.cs[2].occupied=0; g.cs[2].conflict=true;
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(claim.progressTurns==59&&WarDiplomacyRules.getClaim(1,2)==claim,"exile pauses");
        g.cs[2].conflict=false;
        g.cs[1].civGameData.scenarioInitialSetup=new ScenarioSetup.Data();
        g.cs[1].civGameData.scenarioInitialSetup.initialClaimTargets=List.of(2);
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        WarDiplomacyRules.reset(); WarDiplomacyRules.ensure();
        check(WarDiplomacyRules.getClaim(1,2).progressTurns==59,"authored reload");
        g.cs[2].size=1;
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(WarDiplomacyRules.hasValidClaim(1,2),"restored");
        g.cs[2].size=0;g.cs[1].civGameData.scenarioInitialSetup=null;
        check(!WarDiplomacyRules.declareWithClaim(g,1,2,false)&&g.calls==0,"ready but now dead");
        WarDiplomacyRules.grantReadyClaim(1,2);
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(!WarDiplomacyRules.hasValidClaim(1,2)&&WarDiplomacyRules.claimThreatsOn(2).isEmpty()&&IndustryRules.country(1).persistedClaims.containsKey(2),"dormant grant");
        g.cs[2].size=1;
        check(WarDiplomacyRules.hasValidClaim(1,2),"grant usable after return");
        System.out.println("D01 PASS occupied, exiled, scripted, saved, released and event grant");
    }
    public static void main(String[] args){
       test(true,false,false);test(false,true,false);test(false,false,true);test(false,true,true);test(false,false,false);restore();
    }
}
class CountryControl {static boolean ai;static boolean human(int n){return false;}static int player(int n){return n==1&&ai?-1:0;}}
class DivisionRuntime {static boolean active(int n){return false;}}
class CFG { static Game game; static boolean SPECTATOR_MODE; static Toast toast; }
class Game_Calendar {static int TURN_ID,currentYear=1936;}
class Game {
    int calls; boolean block,war; boolean isAlly(int a,int b){return false;} int getCivTruce(int a,int b){return 0;}
    Civilization[] cs={null,new Civilization(),new Civilization()};
    int getCivsSize(){return cs.length;} Civilization getCiv(int n){return cs[n];}
    boolean getCivsAtWar(int a,int b){return war;}
    void declareWar(int a,int b,boolean flag){calls++;if(!block)war=true;}
}
class Civilization {int getPuppetOfCivID(){return this==CFG.game.cs[1]?1:2;} int getNumOfUnits(){return size;}int size=8,occupied; boolean conflict; boolean isAtWar(){return conflict;} int getNumOfTrueProvinces(){return occupied;} int getNumOfProvinces(){return size;} Save_Civ_GameData civGameData=new Save_Civ_GameData();}
class Save_Civ_GameData {ScenarioSetup.Data scenarioInitialSetup;}
class Hoi4Hud {static void invalidateAlerts(){}}
class IndustryRules {static double factories(int id,boolean civilian){return 0;}
    static Map<Integer,Country> map=new HashMap<>(); static Country country(int id){return map.computeIfAbsent(id,key->new Country());}
    static class Country {Map<Integer,int[]> persistedClaims; Map<Integer,Integer> persistedDmz; Map<String,double[]> persistedWarScores;}
}
class PartyGovernment {static class Platform {int claimTension=25;} static Platform platform=new Platform();
    static Platform ruling(Civilization c){return platform;}
    static boolean claim(int c){return WorldTension.get()>=platform.claimTension;}}
class WorldTension {static float level=24.9f; static float get(){return level;} static void advanceTurn(){}}
class DiplomacyPhaseReceipt {static boolean finished(int n){return n!=1;} static void finish(int n){}}
class Claim359 {static void tick(){}}
class Tension359 {static void claimDone(int a,int b){}}
