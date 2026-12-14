package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public final class StartupFlow399s10 {
    private StartupFlow399s10() {}

    public static void dispose() {
        try {
            StartupAssets399s10.dispose();
        } finally {
            StartupSave399s10.disposeOwnedFlag();
        }
    }

    private static boolean systemModal(MenuManager manager) {
        SliderMenu dialog = manager.getDialogMenu();
        SliderMenu keyboard = manager.getKeyboard();
        return (dialog != null && dialog.getVisible()) || (keyboard != null && keyboard.getVisible());
    }

    private static boolean canPick(int pointer) {
        if (pointer != 0 || !Pick368.active() || Pick368.classic || Pick368.details) return false;
        MenuManager manager = CFG.menuManager;
        if (manager == null || systemModal(manager)) return false;
        try {
            return !manager.getVisible_CreateNewGame_Options();
        } catch (IndexOutOfBoundsException | NullPointerException uninitialized) {
            return false;
        }
    }

    public static boolean pickDown(int x, int y, int pointer) {
        if (!canPick(pointer)) return false;
        return Pick368.bookmark ? StartupScenario399s10.down(x, y) : StartupLobby399s10.down(x, y);
    }

    public static boolean pickMove(int x, int y, int pointer) {
        if (!canPick(pointer)) return false;
        return Pick368.bookmark ? StartupScenario399s10.move(x, y) : StartupLobby399s10.move(x, y);
    }

    public static boolean pickUp(int x, int y, int pointer) {
        if (!canPick(pointer)) return false;
        return Pick368.bookmark ? StartupScenario399s10.up(x, y) : StartupLobby399s10.up(x, y);
    }

    public static void drawLoadingFromMenu(SpriteBatch oSB) {
        Game game = CFG.game;
        Start_The_Game_Data data = CFG.startTheGameData;
        float civs = game == null ? 0f : (float) Turn_CivsInRange.DONE_CIVS / Math.max(1, game.getCivsSize());
        float alpha = data == null ? 0f : data.getProvincesAlpha() / 255f;
        float progress = Math.max(0f, Math.min(1f, Math.max(civs, alpha)));
        StartupLoading399s10.drawOverlay(oSB, progress);
    }

    private static boolean dispatchVisible() {
        MenuManager manager = CFG.menuManager;
        return manager != null && manager.getInGameView()
                && StartupDispatch399s10.isVisible() && !systemModal(manager);
    }

    public static void drawInGameOverlay(SpriteBatch oSB) {
        if (dispatchVisible()) StartupDispatch399s10.draw(oSB);
    }

    private static boolean mainMenuReady() {
        MenuManager manager = CFG.menuManager;
        if (manager == null || !manager.getInMainMenu()) return false;
        if (!systemModal(manager)) return true;
        StartupMenu399s10.cancelTouch();
        return false;
    }

    public static boolean interceptMenuDown(int x, int y) {
        if (dispatchVisible()) {
            StartupDispatch399s10.touchDown(x, y);
            return true;
        }
        return mainMenuReady() && StartupMenu399s10.touchDown(x, y);
    }

    public static boolean interceptMenuMove(int x, int y) {
        if (dispatchVisible()) {
            StartupDispatch399s10.touchDragged(x, y);
            return true;
        }
        return mainMenuReady() && StartupMenu399s10.touchDragged(x, y);
    }

    public static boolean interceptMenuUp(int x, int y) {
        if (dispatchVisible()) {
            StartupDispatch399s10.touchUp(x, y);
            return true;
        }
        return mainMenuReady() && StartupMenu399s10.touchUp(x, y);
    }

    public static boolean handleBackKey() {
        return dispatchVisible() && StartupDispatch399s10.handleBackKey();
    }
}
