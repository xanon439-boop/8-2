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

    private static int pickUiPointers = 0;
    private static boolean pickPinchBlocked = false;
    private static int dispatchPointers = 0;

    private static int bit(int p) {
        return p >= 0 && p < 31 ? 1 << p : 1 << 30;
    }

    private static void cancelPickTouch() {
        StartupScenario399s10.cancelTouch();
        StartupLobby399s10.cancelTouch();
    }

    private static int pickPage() {
        if (!Pick368.active()) return 0;
        return Kr373.currentPage();
    }

    public static boolean interceptPinch() {
        int page = pickPage();
        if (dispatchVisible() || dispatchPointers != 0 || page == 2 || pickPinchBlocked
                || (page == 3 && (pickUiPointers != 0 || StartupLobby399s10.isCapturing()))) {
            if ((page == 2 || page == 3) && pickUiPointers != 0) pickPinchBlocked = true;
            cancelPickTouch();
            return true;
        }
        return false;
    }

    public static boolean pickDown(int x, int y, int pointer) {
        int page = pickPage();
        if (page != 2 && page != 3) return false;
        boolean captured = pickUiPointers != 0 || (page == 3 && StartupLobby399s10.isCapturing());
        if (page == 3 && !captured && !StartupLobby399s10.down(x, y)) return false;
        pickUiPointers |= bit(pointer);
        if (pickPinchBlocked || (pickUiPointers & (pickUiPointers - 1)) != 0
                || (pointer != 0 && (captured || page == 3))) {
            pickPinchBlocked = true;
            cancelPickTouch();
            return true;
        }
        if (page == 2 && pointer == 0) return StartupScenario399s10.down(x, y);
        return true;
    }

    public static boolean pickMove(int x, int y, int pointer) {
        if ((pickUiPointers & bit(pointer)) == 0) return false;
        if (pickPinchBlocked || pointer != 0) return true;
        return Pick368.bookmark ? StartupScenario399s10.move(x, y) : StartupLobby399s10.move(x, y);
    }

    private static void releasePick(int pointer) {
        pickUiPointers &= ~bit(pointer);
        if (pickUiPointers == 0) pickPinchBlocked = false;
    }

    public static boolean pickUp(int x, int y, int pointer) {
        if ((pickUiPointers & bit(pointer)) == 0) return false;
        boolean blocked = pickPinchBlocked;
        releasePick(pointer);
        if (blocked || pointer != 0) return true;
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

    public static boolean interceptDispatchDown(int x, int y, int pointer) {
        boolean visible = dispatchVisible();
        if (!visible && dispatchPointers == 0) return false;
        dispatchPointers |= bit(pointer);
        if (pointer == 0 && visible) StartupDispatch399s10.touchDown(x, y);
        return true;
    }

    public static boolean interceptDispatchMove(int x, int y, int pointer) {
        boolean visible = dispatchVisible();
        if (!visible && (dispatchPointers & bit(pointer)) == 0) return false;
        if (pointer == 0 && visible) StartupDispatch399s10.touchDragged(x, y);
        return true;
    }

    public static boolean interceptDispatchUp(int x, int y, int pointer) {
        boolean visible = dispatchVisible();
        if (!visible && (dispatchPointers & bit(pointer)) == 0) return false;
        dispatchPointers &= ~bit(pointer);
        if (pointer == 0 && visible) StartupDispatch399s10.touchUp(x, y);
        return true;
    }

    public static boolean interceptDispatchCancel(int pointer) {
        if (pointer == 0) StartupDispatch399s10.cancelTouch();
        int mask = bit(pointer);
        boolean consumed = (dispatchPointers & mask) != 0 || dispatchVisible();
        dispatchPointers &= ~mask;
        if ((pickUiPointers & mask) != 0) {
            releasePick(pointer);
            cancelPickTouch();
            return true;
        }
        return consumed;
    }

    public static boolean isDispatchBlocking() {
        return dispatchVisible();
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
