package age.of.civilizations2.jakowski.lukasz;
final class CFG {
    static Toast toast; static void setRender_3(boolean x){}
    static Game game=new Game();
    static MenuManager menuManager=new MenuManager();
    static void exceptionStack(Throwable error){ throw new AssertionError(error); }
}
final class Game { int getProvincesSize(){return 12;} Province getProvince(int p){return new Province(p);} }
final class Province { final int index; Province(int i){index=i;} int getNeighboringSeaProvincesSize(){return 2;} int getNeighboringSeaProvinces(int i){return Math.floorMod(index+(i==0?1:-1),12);} int getNeighboringProvincesSize(){return 0;} boolean getSeaProvince(){return index!=3;} int getCivID(){return 0;} int getWasteland(){return -1;} String getName(){return "TestSea";} }
final class FrontlineRules {static Province province(int n){return CFG.game.getProvince(n);} }
final class MenuManager { int getViewID(){return 42;} }
final class Game_Calendar {static int TURN_ID=123;}
final class FrontRoster {static int country(){return 1;}}
final class PhaseClock {static int turn(){return Game_Calendar.TURN_ID;}}
final class CountryControl {static int player(int id){return 0;}}
final class SupplyRules { static void invalidateMaritime(){} }
final class Hoi4Hud { static void invalidateAlerts(){} }
final class FieldTouch { static int civ=1; static void note(String s){System.out.println(s);} }
final class CampaignRates { static double rate(int civ,String key){return 100.0;} }
