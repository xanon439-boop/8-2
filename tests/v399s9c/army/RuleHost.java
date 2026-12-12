package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

// 离线宿主：只替换启动图形的 CFG 与会碰界面的 FieldTouch / OrderMenu。
// Army378Ops、ArmySlots、Unassigned391、ArmyGroups、Create379a、Generals、PoliticalPower、Army400 等被测类都来自候选 DEX，不是替身。
final class CFG {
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
    static void exceptionStack(Throwable error) { error.printStackTrace(System.err); }
}

final class FieldTouch {
    static final List<String> notes = new ArrayList<>();
    static int civ = 1;
    static final java.util.Set<Long> units = new java.util.LinkedHashSet<>();
    static void note(String text) { notes.add(text); }
    static void cancel() {}
}

final class OrderMenu {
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
