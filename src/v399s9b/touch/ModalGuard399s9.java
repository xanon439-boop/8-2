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
    private static boolean menuDown, listDown, menuMoved;

    private ModalGuard399s9() {
    }

    // 两种列表在 initMenu 后仍处于 measuringRows，此时行高含底部留白且尚未裁剪。
    static void positionList(SliderMenu panel, int selected) {
        panel.stopScrolling();
        if (selected >= 0 && panel.getScrollableY()) {
            MenuElement row = panel.getMenuElement(selected);
            int overflow = row.getPosY() + row.getHeight() - panel.getHeight();
            if (overflow > 0) panel.setMenuPosYNow399s9(panel.getPosY() - overflow);
        }
    }

    public static void activate(MenuManager mm, SliderMenu panel, int headerHeight) {
        if (activePanel != null && activePanel != panel) {
            interruptGestures();
            activePanel.setVisible(false);
        }
        if (HudInput399s.order(mm)) {
            OrderMenu.active.close();
        }
        // 开板后剩余的抬手由看板接收，原地图触点在这里结束。
        MapPinch385.clear();
        activeOwner = mm;
        activeViewId = mm.getViewID();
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

    static SliderMenu backTarget(MenuManager mm) {
        if (!isAnyOpen(mm)) return null;
        if (mm.getDialogMenu().getVisible()) return mm.getDialogMenu();
        if (mm.getKeyboard().getVisible()) return mm.getKeyboard();
        return activePanel;
    }

    public static boolean handleBack(MenuManager mm) {
        SliderMenu target = backTarget(mm);
        if (target == null) return false;
        interruptGestures();
        target.onBackPressed();
        CFG.setRender_3(true);
        return true;
    }

    // 看板内的普通按下、滚动与抬起只派发给菜单，不能再登记为地图缩放触点。
    static boolean dispatchMenuTouch(int action, int x, int y) {
        if (activePanel == null || activeOwner.getKeyboard().getVisible()
                || activeOwner.getDialogMenu().getVisible()) return false;
        MenuManager mm = activeOwner;
        Touch.setMousePosXY(x, y);
        if (action == 0) {
            menuDown = true;
            menuMoved = false;
            downX = x;
            downY = y;
            // 政党列表在右，精神列表在左。用首行真实横向边界锁定起手栏。
            listDown = activePanel.getScrollableY() && y >= activePanel.getPosY();
            if (listDown) {
                MenuElement row = activePanel.getMenuElement(0);
                int left = activePanel.getMenuPosX() + row.getPosX();
                listDown = x >= left && x < left + row.getWidth();
            }
            Hit397p.clear();
            UiControls397p.clear();
            mm.resetMobileHover();
            mm.actionDown(x, y);
        } else if (menuDown) {
            int slop = Touch399s6b.slop(FieldTouch.slop());
            menuMoved |= Math.abs(x - downX) > slop || Math.abs(y - downY) > slop;
            if (action == 1 && listDown && menuMoved) {
                mm.actionMove(x, y);
            } else if (action == 2) {
                menuDown = false;
                if (menuMoved) {
                    // 一旦拖动，回到按下点也不能恢复点击，只结算列表惯性。
                    Hit397p.clear();
                    if (listDown && mm.getSliderMenuMode()) activePanel.scrollTheMenu();
                } else {
                    mm.actionUp(x, y);
                }
                Touch.resetAllModes();
            }
        }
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
        if (mm.getDialogMenu().getVisible() || mm.getKeyboard().getVisible()) {
            interruptGestures();
            return consumeInterruptedTouch(action, pointerId);
        }
        if (pointer != 0) {
            if (action == 0) SUPPRESSED_POINTERS.add(pointerId);
            return 1;
        }

        int px = activePanel.getPosX();
        int py = activePanel.getPosY() - activeHeaderHeight;
        int pw = activePanel.getWidth();
        int ph = activePanel.getHeight() + activeHeaderHeight;
        boolean inside = x >= px && x < px + pw && y >= py && y < py + ph;

        int dragOwner = detailDragPointer();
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
        if (menuDown) {
            interruptGestures();
            return consumeInterruptedTouch(action, pointerId);
        }
        if (action == 0) {
            Touch399s6b.cancelPointer(pointer);
            outsidePointer = pointer;
            downX = x;
            downY = y;
            outsideMoved = false;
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

    static void interruptGestures() {
        if (menuDown) {
            SUPPRESSED_POINTERS.add(0);
            menuDown = false;
            Touch.resetAllModes();
        }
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
