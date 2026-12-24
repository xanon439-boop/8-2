package age.of.civilizations2.jakowski.lukasz;

// 离线宿主：同名替身排在游戏 JAR 之前，只提供 HudInput399s.route / AoCGame.touchCancelled 用到的成员。
class CFG {
    static MenuManager menuManager;
    static AoCMap map;

    static void setRender_3(boolean on) {}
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
    int downs, ups;

    boolean getInGameView() { return true; }
    boolean getVisible_InGame_MapModes() { return modes; }
    void setVisible_InGame_MapModes(boolean visible) {
        modes = visible;
        HudInput399s.setModes(this, visible);
    }
    SliderMenu getInGame_MapModes() { return panel; }
    SliderMenu getDialogMenu() { return hidden; }
    SliderMenu getKeyboard() { return hidden; }
    int getViewID() { return 0; }
    void resetMobileHover() {}
    boolean actionDown(int x, int y) { downs++; return true; }
    boolean actionMove(int x, int y) { return true; }
    boolean actionUp(int x, int y) { ups++; return true; }
}
