package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
public class ClaimAudit {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args) {
        Game g=CFG.game=new Game(); Game_Calendar.TURN_ID=100;
        WarDiplomacyRules.ensure();
        WarDiplomacyRules.grantReadyClaim(1,2);
        System.out.println("Party veto after event claim. button="+WarDiplomacyRules.declareWarButtonText(1,2,"宣战")+" / onClick="+WarDiplomacyRules.onPlayerDeclareWarClick(1,2)+" / execute="+WarDiplomacyRules.declareWithClaim(g,1,2,false)+" / calls="+g.calls);
        check(!WarDiplomacyRules.onPlayerDeclareWarClick(1,2) && g.calls==0 && WarDiplomacyRules.hasValidClaim(1,2),"policy veto");
        String text=WarDiplomacyRules.declareWarButtonText(1,2,"宣战");
        check(!text.contains("宣称可用") && text.contains("24.9%") && text.contains("25%"),text);
        WorldTension.level=25f;
        check(WarDiplomacyRules.onPlayerDeclareWarClick(1,2) && WarDiplomacyRules.declareWarButtonText(1,2,"宣战").contains("宣称可用"),"exact threshold");
        PartyGovernment.platform.claimTension=26;
        check(!WarDiplomacyRules.onPlayerDeclareWarClick(1,2) && !WarDiplomacyRules.declareWithClaim(g,1,2,false) && g.calls==0,"policy changed before confirmation");
        PartyGovernment.platform.claimTension=0; g.block=true;
        check(!WarDiplomacyRules.declareWithClaim(g,1,2,false) && WarDiplomacyRules.hasValidClaim(1,2),"failure consumes claim");
        g.block=false;
        check(WarDiplomacyRules.declareWithClaim(g,1,2,false) && !WarDiplomacyRules.hasValidClaim(1,2),"success should consume");
        System.out.println("ordinary declaration: failed leaves claim / successful consumes once");
        g.war=false;
        var claim=new WarDiplomacyRules.ClaimState(1,2,100,60);
        claim.progressTurns=58;
        WarDiplomacyRules.CLAIMS.put((1L<<32)|2L,claim);
        g.cs[1].size=0;
        check(FrontlineRules.valid(1),"zero provinces still valid");
        for (int i=0;i<2;i++) {
            Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
            var n=claim.progressTurns;
            WarDiplomacyRules.advanceTurn();
            check(claim.progressTurns==n,"duplicate step");
            System.out.println("turn="+Game_Calendar.TURN_ID+" / claimant provinces=0 / progress="+claim.progressTurns+"/60 / threatens="+WarDiplomacyRules.claimThreatsOn(2)+" / ready="+WarDiplomacyRules.hasValidClaim(1,2));
        }
        check(!WarDiplomacyRules.hasValidClaim(1,2) && WarDiplomacyRules.claimThreatsOn(2).isEmpty() && claim.progressTurns==58 && WarDiplomacyRules.CLAIMS.isEmpty(),"dead claimant");
        check(IndustryRules.country(1).persistedClaims==null || !IndustryRules.country(1).persistedClaims.containsKey(2),"dead claim saved");
        WarDiplomacyRules.CLAIMS.put((1L<<32)|2L,claim);
        WarDiplomacyRules.syncPersistence();
        check(IndustryRules.country(1).persistedClaims==null || !IndustryRules.country(1).persistedClaims.containsKey(2),"saved before advance");
        g.cs[1].occupied=1;
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(claim.progressTurns==58 && WarDiplomacyRules.claimThreatsOn(2).isEmpty() && IndustryRules.country(1).persistedClaims.containsKey(2),"occupied homeland pauses");
        g.cs[1].occupied=0; g.cs[1].conflict=true;
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(claim.progressTurns==58 && WarDiplomacyRules.claimThreatsOn(2).isEmpty() && WarDiplomacyRules.CLAIMS.size()==1,"wartime exile pauses");
        g.cs[1].conflict=false;
        g.cs[1].civGameData.scenarioInitialSetup=new ScenarioSetup.Data();
        g.cs[1].civGameData.scenarioInitialSetup.initialClaimTargets=new ArrayList<>(Collections.singletonList(2));
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(claim.progressTurns==58 && WarDiplomacyRules.CLAIMS.size()==1,"authored target preserved");
        WarDiplomacyRules.reset(); WarDiplomacyRules.ensure();
        check(WarDiplomacyRules.getClaim(1,2).progressTurns==58,"restored");
        g.cs[1].size=1;
        for(int n=59;n<=60;n++){
            Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn(); WarDiplomacyRules.advanceTurn();
            check(WarDiplomacyRules.getClaim(1,2).progressTurns==n && WarDiplomacyRules.claimThreatsOn(2).contains(1),"restoration step "+n);
        }
        System.out.println("D5 OK dead removed, occupied and wartime paused, authored retained, reload and resume");
        Game_Calendar.TURN_ID+=WarDiplomacyRules.CLAIM_VALID_TURNS;
        check(WarDiplomacyRules.hasValidClaim(1,2),"last day");
        Game_Calendar.TURN_ID++;
        check(!WarDiplomacyRules.hasValidClaim(1,2) && WarDiplomacyRules.claimThreatsOn(2).isEmpty(),"expiry");
        System.out.println("expiry control: threat absent next turn");
        g.cs[1].size=0; g.cs[1].civGameData.scenarioInitialSetup=null;
        WarDiplomacyRules.grantReadyClaim(1,2);
        Game_Calendar.TURN_ID++; WarDiplomacyRules.advanceTurn();
        check(WarDiplomacyRules.getClaim(1,2)!=null && IndustryRules.country(1).persistedClaims.containsKey(2) && WarDiplomacyRules.claimThreatsOn(2).isEmpty(),"event retained without threat");
        System.out.println("D6 OK political threshold, switch, disabled action, ready grant retained");
    }
}
class CFG { static Game game; static boolean SPECTATOR_MODE; static Toast toast; }
class Game_Calendar {static int TURN_ID,currentYear=1936;}
class Game {
    int calls; boolean block,war;
    Civilization[] cs={null,new Civilization(),new Civilization()};
    int getCivsSize(){return cs.length;} Civilization getCiv(int n){return cs[n];}
    boolean getCivsAtWar(int a,int b){return war;}
    void declareWar(int a,int b,boolean flag){calls++;if(!block)war=true;}
}
class Civilization {int size=8,occupied; boolean conflict; boolean isAtWar(){return conflict;} int getNumOfTrueProvinces(){return occupied;} int getNumOfProvinces(){return size;} Save_Civ_GameData civGameData=new Save_Civ_GameData();}
class Save_Civ_GameData {ScenarioSetup.Data scenarioInitialSetup;}
class Hoi4Hud {static void invalidateAlerts(){}}
class IndustryRules {
    static Map<Integer,Country> map=new HashMap<>(); static Country country(int id){return map.computeIfAbsent(id,key->new Country());}
    static class Country {Map<Integer,int[]> persistedClaims; Map<Integer,Integer> persistedDmz; Map<String,double[]> persistedWarScores;}
}
class PartyGovernment {static class Platform {int claimTension=25;} static Platform platform=new Platform();
    static Platform ruling(Civilization c){return platform;}
    static boolean claim(int c){return WorldTension.get()>=platform.claimTension;}}
class WorldTension {static float level=24.9f; static float get(){return level;} static void advanceTurn(){}}
class DiplomacyPhaseReceipt {static boolean finished(int n){return true;} static void finish(int n){}}
class Claim359 {static void tick(){}}
class Tension359 {static void claimDone(int a,int b){}}
