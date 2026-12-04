package age.of.civilizations2.jakowski.lukasz;

final class HudInput399s {
    private static int captured, outside;
    private static MenuManager modeOwner;

    private HudInput399s() {}

    static void cancel() {
        captured = outside = 0;
        TradeDesk400.cancelInteraction();
        MapPinch385.clear();
        FieldTouch.cancel();
        PartyHold.cancel();
        Ui394.cancelTouch();
        ArmyDesk.cancelTouch();
        LineDrag.cancel();
        if (CFG.map != null && CFG.menuManager != null) Touch.resetAllModes();
    }

    static void setModes(MenuManager manager, boolean visible) {
        modeOwner = visible ? manager : null;
        if (!visible) return;
        FieldTouch.cancel();
        FieldTouch.armyTarget = false;
        SeaAreas.targeting = false;
        LineDrag.cancel();
    }

    static boolean mapModes(MenuManager manager) {
        return manager != null && manager.getInGameView() && manager.getVisible_InGame_MapModes();
    }

    static boolean order(MenuManager manager) {
        OrderMenu panel = OrderMenu.active;
        return panel != null && panel.open && OrderMenu.owner == manager && manager.getViewID() == OrderMenu.group;
    }

    static boolean captureResult(boolean handled, MenuManager manager) {
        return handled || order(manager) || modeOwner == manager && mapModes(manager);
    }

    static boolean route(int action, int x, int y, int pointer) {
        MenuManager manager = CFG.menuManager;
        if (manager == null || pointer < 0 || pointer >= 32) return false;
        boolean modes = manager == modeOwner && mapModes(manager);
        boolean front = modes || order(manager);
        int bit = 1 << pointer;
        if (!front && (captured & bit) == 0) return false;
        if (action == 0) {
            captured |= bit;
            if (modes && !manager.getDialogMenu().getVisible() && !manager.getKeyboard().getVisible()) {
                SliderMenu menu = manager.getInGame_MapModes();
                if (x < menu.getPosX() || x >= menu.getPosX() + menu.getWidth()
                        || y < menu.getPosY() || y >= menu.getPosY() + menu.getHeight()) outside |= bit;
            }
        }
        boolean off = (outside & bit) != 0;
        if (action == 2) {
            captured &= ~bit;
            outside &= ~bit;
        }
        if (pointer == 0 && front) {
            if (off) {
                if (modes && action == 2) manager.setVisible_InGame_MapModes(false);
            } else if (action == 0) {
                manager.resetMobileHover();
                manager.actionDown(x, y);
            } else if (action == 1) manager.actionMove(x, y);
            else {
                manager.actionUp(x, y);
                if (CFG.map != null) Touch.resetAllModes();
            }
        }
        return true;
    }
}
