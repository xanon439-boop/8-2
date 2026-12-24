package age.of.civilizations2.jakowski.lukasz;
final class CFG {
    static int GAME_WIDTH, GAME_HEIGHT, TEXT_HEIGHT, PADDING;
    static boolean LOGS = true;
    static MenuManager menuManager;
    static AoCMap map;
    static Game game;
    static ViewsManager viewsManager;
    static Game_Action gameAction;
    static boolean SPECTATOR_MODE, brushTool, chooseProvinceMode, regroupArmyMode, migrateMode;
    static boolean reverseDirectionX, reverseDirectionY;
    static boolean isAndroid() { return true; }
    static boolean isDesktop() { return false; }
    static void exceptionStack(Throwable e) { throw new AssertionError(e); }
    static void setRender_3(boolean value) {}
}
