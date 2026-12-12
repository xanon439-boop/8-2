package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

// 离线宿主：同名替身排在游戏 JAR 之前，只提供被测代码用到的成员。
class CFG {
    static MenuManager menuManager;
    static AoCMap map;
    static Game game;
    static Game_Action gameAction;
    static boolean SPECTATOR_MODE;
    static float DENSITY = 1f;
    static int TEXT_HEIGHT = 16, PADDING = 4, BUTTON_HEIGHT = 40, GAME_WIDTH = 1280, GAME_HEIGHT = 720;

    static void setRender_3(boolean on) {}

    static int frontTextWidth(String text) { return text.length() * TEXT_HEIGHT; }

    static void exceptionStack(Throwable failure) { throw new AssertionError(failure); }
}

class SliderMenu {
    boolean visible;
    int x, y, width, height;

    boolean getVisible() { return visible; }
    int getPosX() { return x; }
    int getPosY() { return y; }
    int getWidth() { return width; }
    int getHeight() { return height; }
}

class MenuManager {
    boolean modes;
    final SliderMenu panel = new SliderMenu();
    final SliderMenu hidden = new SliderMenu();
    final SliderMenu dialog = new SliderMenu();
    final SliderMenu keyboard = new SliderMenu();
    int downs, ups;

    boolean getInGameView() { return true; }
    boolean getVisible_InGame_MapModes() { return modes; }
    void setVisible_InGame_MapModes(boolean visible) {
        modes = visible;
        HudInput399s.setModes(this, visible);
    }
    SliderMenu getInGame_MapModes() { return panel; }
    SliderMenu getDialogMenu() { return dialog; }
    SliderMenu getKeyboard() { return keyboard; }
    int getViewID() { return 0; }
    boolean uiCanTopTouch() { return true; }
    void resetMobileHover() {}
    boolean actionDown(int x, int y) { downs++; return true; }
    boolean actionMove(int x, int y) { return true; }
    boolean actionUp(int x, int y) { ups++; return true; }
}

/** FieldTouch.note 的出口：记录每条提示。 */
class Ui394 {
    static final List<String> notes = new ArrayList<>();

    static void push(String text) { notes.add(text); }
}

class PBEditSafety {
    protected static void toast(String text) {}
}

/** 记录 dimAlert 画出的矩形：{x, y, w, h}。 */
class IndustryUi$StockCard {
    static final List<int[]> rects = new ArrayList<>();

    static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        rects.add(new int[] {x, y, w, h});
    }
}
