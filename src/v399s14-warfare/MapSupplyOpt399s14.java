package age.of.civilizations2.jakowski.lukasz;

public final class MapSupplyOpt399s14 {
    private static Game lastGameRef;
    private static int lastRebuildTurn = Integer.MIN_VALUE;
    private static int lastProvCount = -1;
    private static boolean forceNextRefresh;

    private MapSupplyOpt399s14() {}

    public static boolean shouldDrawRailroads(boolean hubOrBuildMode) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!WarfareNavalConfig399s14.mapAndSupplyEnabled
                || !WarfareNavalConfig399s14.railOnlyInSupplyMode
                || hubOrBuildMode) {
            return true;
        }
        return CFG.viewsManager != null
                && CFG.viewsManager.getActiveViewID() == ViewsManager.VIEW_SUPPLIES_MODE;
    }

    public static void requestImmediateRefresh() {
        WarfareNavalConfig399s14.ensureLoaded();
        forceNextRefresh = true;
        AiSupplyBudget399s13.refreshCapacitySnapshot();
    }

    public static void resetSupplySchedule() {
        lastGameRef = null;
        lastRebuildTurn = Integer.MIN_VALUE;
        lastProvCount = -1;
        forceNextRefresh = true;
        AiSupplyBudget399s13.invalidate();
    }

    private static boolean validLength(int cachedLen) {
        return cachedLen > 0 && CFG.game != null && cachedLen == CFG.game.getProvincesSize();
    }

    public static boolean canReuseSupply(boolean[] supplied) {
        return supplied != null && shouldSkipSupplyRebuild(Game_Calendar.TURN_ID, supplied.length);
    }

    public static boolean acceptMarchSupply(int currentTurn, boolean[] supplied) {
        if (CFG.game != lastGameRef || supplied == null || !validLength(supplied.length)) return false;
        if (forceNextRefresh) onSupplyRebuilt(currentTurn);
        return true;
    }

    public static boolean shouldSkipSupplyRebuild(int currentTurn, int cachedLen) {
        WarfareNavalConfig399s14.ensureLoaded();
        int interval = WarfareNavalConfig399s14.supplyRefreshIntervalTurns;
        if (!WarfareNavalConfig399s14.mapAndSupplyEnabled || interval <= 1
                || forceNextRefresh || !validLength(cachedLen)
                || CFG.game != lastGameRef || cachedLen != lastProvCount
                || currentTurn <= 1 || lastRebuildTurn == Integer.MIN_VALUE
                || currentTurn < lastRebuildTurn) {
            return false;
        }
        return (long) currentTurn - lastRebuildTurn < interval;
    }

    public static void onSupplyRebuilt(int currentTurn) {
        WarfareNavalConfig399s14.ensureLoaded();
        lastGameRef = CFG.game;
        lastRebuildTurn = currentTurn;
        lastProvCount = CFG.game != null ? CFG.game.getProvincesSize() : -1;
        forceNextRefresh = false;
        AiSupplyBudget399s13.refreshCapacitySnapshot();
    }
}
