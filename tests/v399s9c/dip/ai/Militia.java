package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
public final class Militia {
 static void test(int pool, long initially, boolean war) {
  CFG.game=new Game(); Game_Calendar.TURN_ID=42; CFG.game.civ.war=war;
  var data=CFG.game.civ.civGameData; data.mpCommitted=initially;
  ManpowerSupport.pool=pool; IndustryRules.country=new IndustryRules.Country();
  PoliticalPower.set(1,1100);
  DecisionsUi.ai(1);
  int spent=1100-PoliticalPower.get(1), left=DecisionsUi.cooldownLeft(1,"militia");
  System.out.printf("war=%s pool=%d committed=%d->%d spent=%sPP cooldown=%d%n",war,pool,initially,data.mpCommitted,PoliticalPower.fmt(spent),left);
  if(war&&pool<6000&&initially==0){
    if(spent!=0||left!=0)throw new AssertionError("paid for nothing");
    Game_Calendar.TURN_ID+=25;
    DecisionsUi.ai(1);
    if(PoliticalPower.get(1)!=1100||DecisionsUi.cooldownLeft(1,"militia")!=0)throw new AssertionError("paid again");
    return;
  }
  if(!war||pool>=6000) {if(spent!=0||left!=0)throw new AssertionError();return;}
  if(spent!=1000 || left!=25 || data.mpCommitted!=Math.max(0,initially-5000L))throw new AssertionError();
  DecisionsUi.ai(1);
  if(PoliticalPower.get(1)!=100) throw new AssertionError("double");
  DecisionsUi.reset();
  if(DecisionsUi.cooldownLeft(1,"militia")!=25)throw new AssertionError("reset");
  if(initially==5000){
    PoliticalPower.set(1,1100);
    Game_Calendar.TURN_ID+=24;
    DecisionsUi.ai(1);
    if(PoliticalPower.get(1)!=1100||DecisionsUi.cooldownLeft(1,"militia")!=1)throw new AssertionError("early");
    Game_Calendar.TURN_ID++;
    DecisionsUi.ai(1);
    System.out.printf("replenish=110.0PP, same shortage after 25 turns, spent again=%sPP committed=%d cooldown=%d%n",PoliticalPower.fmt(1100-PoliticalPower.get(1)),data.mpCommitted,DecisionsUi.cooldownLeft(1,"militia"));
    if(PoliticalPower.get(1)!=1100||data.mpCommitted!=0||DecisionsUi.cooldownLeft(1,"militia")!=0) throw new AssertionError("repeat");
  }
 }
 public static void main(String[] args){
  test(5500,0,true);test(5500,5000,true);test(5500,1,true);test(5500,7000,true);test(6000,0,true);test(5500,0,false);
 }
}
class CFG { static Game game; }
class Game {Civilization civ=new Civilization();int getCivsSize(){return 2;}Civilization getCiv(int n){return civ;}}
class Civilization {boolean war;Save_Civ_GameData civGameData=new Save_Civ_GameData();int getNumOfProvinces(){return 1;}boolean isAtWar(){return war;}int getHappiness(){return 45;}}
class Save_Civ_GameData {long mpCommitted,mpEventAdjustment;}
class Game_Calendar { static int TURN_ID; }
class CountryControl {static int player(int n){return -1;}}
class AiIndustrialGrowth285 {static boolean computer(int n){return true;}}
class IndustryRules {
 static class Country {int overtimeTurns,overtimeCooldown,rationTurns,rationCooldown,militiaCooldown,politicalPointsEncoded,persistedCabinetUntil;boolean persistedPpActive;Map<String,Integer> persistedDecisionCooldowns;}
 static Country country;static Country country(int n){return country;}static double factories(int n,boolean m){return 0;}
}
class Equipment {static double stock(int n,int k){return 100;}}
class ManpowerSupport {static int pool;static int available(Civilization c){return pool;}static long core(Civilization c){return 100000L;}}
class WarSupportRules {static float value(Civilization c){return 60;}}
class WorldTension {static float get(){return 20;}}
class Advisors {static String[] slots(int n){return new String[0];}}
