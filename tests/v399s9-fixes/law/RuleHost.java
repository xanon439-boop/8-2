package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

// 离线宿主：只替换启动图形的 CFG、会弹菜单的 OrderMenu 和会碰界面的 FieldTouch。
// Law341、TradeLaw399s、PartyDecisions、PartyPolitics、PoliticalPower、Law400 等被测类都来自候选 DEX 转出的 JAR，不是替身。
final class CFG {
    static Game game;
    static EventsManager eventsManager;
    static Game_Ages gameAges;
    static Ideologies_Manager ideologiesManager;
    static Toast toast;
    static Game_Action gameAction;
    static AoCMap map;
    static MenuManager menuManager;
    static boolean SPECTATOR_MODE;
    static int PLAYER_TURNID;
    static int renders;

    static void setRender_3(boolean on) { if (on) renders++; }
    static void exceptionStack(Throwable error) { error.printStackTrace(System.err); }
}

/** 菜单管理器替身：LawData400 的“原材料贸易”行用 DivisionTouch.inputReady 判断能否进贸易面板，只需要这两个查询。 */
final class MenuManager {
    boolean getInGameView() { return true; }
    boolean uiCanTopTouch() { return true; }
}

final class FieldTouch {
    static final List<String> notes = new ArrayList<>();
    static void note(String text) { notes.add(text); }
    static void cancel() {}
}

/** 菜单替身：旧 PartyDecisions.choose / Law341.occMenu 把行表交给 OrderMenu.show，这里只记录，让测试读出旧菜单的行。 */
final class OrderMenu {
    static OrderMenu active;
    static String title;
    static List<String> rows;
    static OrderMenu$Pick pick;
    static Runnable back;
    static int shown;

    static void show(String t, List<String> r, OrderMenu$Pick p, Runnable b) {
        title = t;
        rows = new ArrayList<>(r);
        pick = p;
        back = b;
        shown++;
        active = new OrderMenu();
    }

    static void reset() {
        active = null;
        title = null;
        rows = null;
        pick = null;
        back = null;
        shown = 0;
    }
}

interface OrderMenu$Pick {
    void choose(int pick);
}

/** 名册替身：真实 FrontRoster 里有弹对话框的 Android 方法，离线校验会去加载 Android 类；这里只保留“下令阶段的本国”。 */
final class FrontRoster {
    static int player = 1;
    static int country() { return player; }
}

// 标题父类只用于初始化字体，离线宿主跳过字体绘制。
class SliderMenuTitle {
    SliderMenuTitle(String title,int height,boolean a,boolean b) {}
}
