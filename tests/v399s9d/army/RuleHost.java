package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

// 离线宿主：只替换启动图形的 CFG 与会碰界面的 ArmySlotMenu、OrderMenu、MenuManager、ViewsManager。
// 真实的 FieldTouch、ArmyDesk、Vol340、LandingPlan 和 LandingCombat 均来自待测 DEX。
final class CFG {
    static MenuManager menuManager=new MenuManager(); static ViewsManager viewsManager=new ViewsManager();
    static int BUTTON_HEIGHT=44,TEXT_HEIGHT=16,PADDING=6,GAME_WIDTH=1280,GAME_HEIGHT=640;
    static com.badlogic.gdx.graphics.g2d.BitmapFont fontArmy;
    static Game game;
    static Toast toast;
    static Game_Action gameAction;
    static AoCMap map;
    static boolean SPECTATOR_MODE;
    static boolean LOGS;
    static int PLAYER_TURNID;
    static int renders;

    static void setRender_3(boolean on) { if (on) renders++; }
    static void exceptionStack(Throwable error) { throw new AssertionError(error); }
}


final class OrderMenu {
    static OrderMenu active; int getMenuPosY(){return 0;} void setMenuPosY(int y){}
    interface Pick { void choose(int index); }
    static List<String> rows;
    static Pick last;
    static void show(String name, List<String> labels, Pick pick, Runnable back) {
        rows=labels; last=pick;
        System.out.println(name+" "+labels);
    }
    static void select(String text){
        for(int i=0;i<rows.size();i++)
            if(rows.get(i).contains(text)){last.choose(i);return;}
        throw new AssertionError("missing "+text);
    }
}
final class ArmySlotMenu {
    static void show(String s,List<String> rows,OrderMenu.Pick pick,Runnable back){OrderMenu.show(s,rows,pick,back);}
}
final class MenuManager {
    int getViewID(){return 1;}
    boolean getInGameView(){return true;}
    boolean uiCanTopTouch(){return true;}
}
final class ViewsManager {int getActiveViewID(){return 1;}}
