package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

public final class ModalGuard399s9 {
    private static MenuManager activeOwner;
    private static int activeViewId = -1;
    private static SliderMenu activePanel;
    private static int activeHeaderHeight;
    private static int outsidePointer = -1;
    private static int downX, downY;
    private static boolean outsideMoved;

    private ModalGuard399s9() {
    }

    public static void activate(MenuManager mm, SliderMenu panel, int headerHeight) {
        if (activePanel != null && activePanel != panel) {
            activePanel.setVisible(false);
        }
        try {
            OrderMenu order = OrderMenu.active;
            if (order != null && order.open) {
                order.close();
            }
        } catch (Exception ignored) {
            // A stale order menu must not prevent the new modal from opening.
        }
        activeOwner = mm;
        activeViewId = mm == null ? -1 : mm.getViewID();
        activePanel = panel;
        activeHeaderHeight = Math.max(0, headerHeight);
        clearOutsideTouch();
    }

    public static void deactivate(SliderMenu panel) {
        if (panel != null && panel == activePanel) {
            clearActive();
        }
    }

    public static void closeAll() {
        SliderMenu panel = activePanel;
        clearActive();
        if (panel != null) {
            panel.setVisible(false);
        }
        PartyPanel399s9.hideIfOpen();
        IntelPanel399s9.hideIfOpen();
        SpiritPanel399s9.hideIfOpen();
    }

    public static boolean isAnyOpen(MenuManager mm) {
        if (mm == null) {
            return false;
        }
        if (activePanel == null || activeOwner != mm
                || mm.getViewID() != activeViewId || !activePanel.getVisible()) {
            clearActive();
            return false;
        }
        List<?> menus = mm.getActiveMenu();
        if (menus == null || !menus.contains(activePanel)) {
            clearActive();
            return false;
        }
        return true;
    }

    public static boolean handleBack(MenuManager mm) {
        if (!isAnyOpen(mm)) {
            return false;
        }
        closeAll();
        CFG.setRender_3(true);
        Touch.resetAllModes();
        return true;
    }

    public static int routeTouch(int action, int x, int y, int pointer) {
        MenuManager mm = CFG.menuManager;
        if (!isAnyOpen(mm)) {
            clearOutsideTouch();
            return 0;
        }
        if ((mm.getDialogMenu() != null && mm.getDialogMenu().getVisible())
                || (mm.getKeyboard() != null && mm.getKeyboard().getVisible())) {
            clearOutsideTouch();
            return 0;
        }

        int px = activePanel.getPosX();
        int py = activePanel.getPosY() - activeHeaderHeight;
        int pw = activePanel.getWidth();
        int ph = activePanel.getHeight() + activeHeaderHeight;
        boolean inside = x >= px && x < px + pw && y >= py && y < py + ph;

        if (outsidePointer >= 0) {
            if (pointer != outsidePointer) {
                return 1;
            }
            if (action == 1 || action == 2) {
                int slop = Touch399s6b.slop(FieldTouch.slop());
                outsideMoved |= Math.abs(x - downX) > slop || Math.abs(y - downY) > slop;
                if (action == 2) {
                    boolean dismiss = !outsideMoved && !inside;
                    clearOutsideTouch();
                    if (dismiss) {
                        closeAll();
                        CFG.setRender_3(true);
                    }
                }
                return 1;
            }
            if (action == 0) {
                clearOutsideTouch();
            }
        }

        if (inside) {
            return 0;
        }
        if (action == 0) {
            outsidePointer = pointer;
            downX = x;
            downY = y;
            outsideMoved = false;
            Touch399s6b.cancelPointer(pointer);
        }
        return 1;
    }

    private static void clearActive() {
        activeOwner = null;
        activeViewId = -1;
        activePanel = null;
        activeHeaderHeight = 0;
        clearOutsideTouch();
    }

    private static void clearOutsideTouch() {
        outsidePointer = -1;
        outsideMoved = false;
    }
}
