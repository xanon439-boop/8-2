package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

public final class ModalGuard399s9 {
    private static MenuManager activeOwner;
    private static int activeViewId = -1;
    private static SliderMenu activePanel;
    private static int activeHeaderHeight;
    private static final java.util.HashSet<Integer> SUPPRESSED_POINTERS = new java.util.HashSet<>();
    private static int outsidePointer = -1;
    private static int downX, downY;
    private static boolean outsideMoved;

    private ModalGuard399s9() {
    }

    public static void activate(MenuManager mm, SliderMenu panel, int headerHeight) {
        if (activePanel != null && activePanel != panel) {
            interruptGestures();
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
        if ((mm.getDialogMenu() != null && mm.getDialogMenu().getVisible())
                || (mm.getKeyboard() != null && mm.getKeyboard().getVisible())) {
            interruptGestures();
            return false;
        }
        SliderMenu panel = activePanel;
        clearActive();
        panel.setVisible(false);
        CFG.setRender_3(true);
        return true;
    }

    public static int routeTouch(int action, int x, int y, int pointer) {
        Integer pointerId = Integer.valueOf(pointer);
        if (SUPPRESSED_POINTERS.contains(pointerId)) {
            if (action == 0 || action == 2) {
                SUPPRESSED_POINTERS.remove(pointerId);
            }
            if (action != 0) {
                return 1;
            }
        }

        MenuManager mm = CFG.menuManager;
        if (!isAnyOpen(mm)) {
            clearActive();
            return consumeInterruptedTouch(action, pointerId);
        }
        if ((mm.getDialogMenu() != null && mm.getDialogMenu().getVisible())
                || (mm.getKeyboard() != null && mm.getKeyboard().getVisible())) {
            interruptGestures();
            return consumeInterruptedTouch(action, pointerId);
        }

        int px = activePanel.getPosX();
        int py = activePanel.getPosY() - activeHeaderHeight;
        int pw = activePanel.getWidth();
        int ph = activePanel.getHeight() + activeHeaderHeight;
        boolean inside = x >= px && x < px + pw && y >= py && y < py + ph;

        int dragOwner = detailDragPointer();
        if (dragOwner >= 0 && pointer != dragOwner) {
            if (action == 0) {
                SUPPRESSED_POINTERS.add(pointerId);
            }
            return 1;
        }

        boolean canStartDetailDrag = action == 0 && inside && outsidePointer < 0;
        if (activePanel instanceof PartyPanel399s9) {
            PartyPanel399s9 panel = (PartyPanel399s9) activePanel;
            if ((dragOwner >= 0 || canStartDetailDrag)
                    && panel.handleDetailTouch(action, x, y, pointer)) {
                return 1;
            }
        } else if (activePanel instanceof SpiritPanel399s9) {
            SpiritPanel399s9 panel = (SpiritPanel399s9) activePanel;
            if ((dragOwner >= 0 || canStartDetailDrag)
                    && panel.handleDetailTouch(action, x, y, pointer)) {
                return 1;
            }
        }

        if (outsidePointer >= 0) {
            if (pointer != outsidePointer) {
                if (action == 0) {
                    SUPPRESSED_POINTERS.add(pointerId);
                }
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

    private static int detailDragPointer() {
        if (activePanel instanceof PartyPanel399s9) {
            return ((PartyPanel399s9) activePanel).detailDragPointer();
        }
        if (activePanel instanceof SpiritPanel399s9) {
            return ((SpiritPanel399s9) activePanel).detailDragPointer();
        }
        return -1;
    }

    private static void resetDetailDrag() {
        if (activePanel instanceof PartyPanel399s9) {
            ((PartyPanel399s9) activePanel).resetDetailDrag();
        } else if (activePanel instanceof SpiritPanel399s9) {
            ((SpiritPanel399s9) activePanel).resetDetailDrag();
        }
    }

    private static int consumeInterruptedTouch(int action, Integer pointerId) {
        // This event may have detected the interruption of its own gesture.
        if (action == 0 || action == 2) {
            boolean suppressed = SUPPRESSED_POINTERS.remove(pointerId);
            return suppressed && action == 2 ? 1 : 0;
        }
        return SUPPRESSED_POINTERS.contains(pointerId) ? 1 : 0;
    }

    private static void interruptGestures() {
        if (outsidePointer >= 0) {
            SUPPRESSED_POINTERS.add(Integer.valueOf(outsidePointer));
        }
        int dragOwner = detailDragPointer();
        if (dragOwner >= 0) {
            SUPPRESSED_POINTERS.add(Integer.valueOf(dragOwner));
        }
        resetDetailDrag();
        clearOutsideTouch();
    }

    private static void clearActive() {
        interruptGestures();
        activeOwner = null;
        activeViewId = -1;
        activePanel = null;
        activeHeaderHeight = 0;
    }

    private static void clearOutsideTouch() {
        outsidePointer = -1;
        outsideMoved = false;
    }
}
