package age.of.civilizations2.jakowski.lukasz;

/** Direct shortcuts for the existing in-game metric cells. */
final class TopMetrics399s19 {
    private static final int OIL_TAB = 1;
    private static final Runnable ECONOMY_LAW = new Runnable() {
        public void run() {
            CFG.menuManager.rebuildInGame_EconomyLaw();
        }
    };

    private TopMetrics399s19() {}

    static boolean ready() {
        return DivisionTouch.inputReady() && !ModalGuard399s9.isAnyOpen(CFG.menuManager);
    }

    // Top397w owns pointer identity, drag cancellation and the hold timer.
    // Use the live, possibly wrapped cell bounds again at release.
    static void tap(SliderMenu bar, MenuElement cell, int downPart) {
        if (!ready() || bar != CFG.menuManager.getInGame() || !bar.getVisible()
                || !cell.getVisible()) return;
        int x = Touch.getMousePosX();
        int dx = x - bar.getMenuPosX() - cell.getPosX();
        int dy = Touch.getMousePosY() - bar.getMenuPosY() - cell.getPosY();
        if (dx < 0 || dy < 0 || dx >= cell.getWidth() || dy >= cell.getHeight()) return;
        int me = FrontRoster.country();
        if (me <= 0) return;

        if (cell instanceof Menu_InGame$9) {
            Dept314.open(18); // Political power: decisions
        } else if (cell instanceof Menu_InGame$10) {
            Dept314.open(12); // Diplomacy
        } else if (cell instanceof StabilityTop) {
            Dept314.open(10); // Politics
        } else if (cell instanceof AdaptiveUi$WarTop) {
            DomesticDesk.openChild(CFG.game, me, 5, ECONOMY_LAW);
        } else if (cell instanceof ManpowerSupport$ManpowerTop) {
            BoardData400.openConscription(CFG.game, me);
        } else if (cell instanceof IndustryUi$Top) {
            int part = Top397w.segment((IndustryUi$Top) cell, x);
            if (part == downPart && part >= 0 && part <= 2) Top397w.industry(part, false);
        } else if (cell instanceof FuelHud$Top && !TradeDesk400.open) {
            openOil();
        }
    }

    private static void openOil() {
        int tab = TradeDesk400.tab;
        int page = TradeDesk400.subpage;
        int figure = TradeDesk400.figurePage;
        boolean entered = false;
        try {
            TradeDesk400.tab = OIL_TAB;
            TradeDesk400.subpage = 0;
            TradeDesk400.figurePage = 0;
            Top397w.trade(false);
            entered = TradeDesk400.open && !TradeDesk400.pendingReturn;
        } finally {
            if (!entered) {
                TradeDesk400.tab = tab;
                TradeDesk400.subpage = page;
                TradeDesk400.figurePage = figure;
            }
        }
    }

    // Top353.place enlarges the last slot into a circle and shifts it left
    // by the device inset. Reserve exactly that footprint before line wrap.
    static int badgeSpace(int width, int rowHeight) {
        if (width <= 0) return 0;
        int diameter = Math.max(width, Math.round(Math.max(1, rowHeight) * 2.1f));
        diameter = Math.min(diameter, Math.max(width, CFG.GAME_HEIGHT / 5));
        return diameter + Math.max(0, AoCGame.RIGHT);
    }
}
