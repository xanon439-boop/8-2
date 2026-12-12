package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

// 离线宿主：只替换启动图形的 CFG 与会碰界面的 FieldTouch / FrontRoster。
// Army378Ops、ArmySlots、Unassigned391、ArmyGroups、Create379a、Generals、PoliticalPower、Army400 等被测类都来自候选 DEX 转出的 JAR，不是替身。
final class CFG {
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
    static void note(String text) { notes.add(text); }
    static void cancel() {}
}

/** 名册替身：真实 FrontRoster 里有弹对话框的 Android 方法；这里只保留“下令阶段的本国”。 */
final class FrontRoster {
    static int player = 1;
    static int country() { return player; }
}
