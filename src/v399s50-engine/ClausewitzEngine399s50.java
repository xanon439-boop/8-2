package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;

public final class ClausewitzEngine399s50 {
    private static int[] ownerSnapshot;
    private static long ownerRevision;
    private static boolean ownerScanValid;
    private static int ownerScanTurn;
    private static long ownerScanRevision;
    private static long lastStabilityRevision = -1;
    private static long lastMinimapRevision = -1;
    private static int stabilityRevision;
    private static int minimapRevision;
    private static boolean minimapDirty = true;
    private static int minimapView;
    private static int lastMinimapTurn = -1;
    private static Game lastGameRef;
    private static Game lastHumanGame;
    private static int lastHumanCivId = -1;
    private static final Object AI_LOCK = new Object();
    private static Game aiLastGame;
    private static int aiLastTurn;
    private static boolean[] aiWasAtWar;
    private static long[] aiLastTerrHash;
    private static int[] aiHashTurn;
    private static int[] aiHashCount;
    private static long[] aiHashRevision;
    private static boolean[] aiSeen;
    private static int lastTurnSeen = -1;
    private static boolean macroDirty = true;
    private static final ThreadLocal<Boolean> IN_PARALLEL = new ThreadLocal<Boolean>();
    private static final ThreadLocal<Integer> TURN_HIDE_DEPTH = new ThreadLocal<Integer>();
    private static final ThreadLocal<Boolean> DRAINING = new ThreadLocal<Boolean>();
    private static Field DIVISION_FEEDBACK_ACTIVE;
    private static volatile boolean feedbackFieldResolved;

    private ClausewitzEngine399s50() {}

    private static int safeCurrentCivId() {
        Game g = CFG.game;
        if (g == null) return -1;
        int pIdx = CFG.PLAYER_TURNID;
        if (pIdx < 0 || pIdx >= g.getPlayersSize()) return -1;
        Player p = g.getPlayer(pIdx);
        if (p == null) return -1;
        int id = p.getCivID();
        if (id <= 0 || id >= g.getCivsSize()) return -1;
        return id;
    }

    static boolean hasUrgentMessage() {
        if (CFG.SPECTATOR_MODE) return false;
        int id = safeCurrentCivId();
        if (id <= 0) return false;
        Civilization civ = CFG.game.getCiv(id);
        if (civ == null) return false;
        Civilization_Diplomacy_GameData diplomacy = civ.getCivilization_Diplomacy_GameData();
        MessageBox_GameData box = diplomacy == null ? null : diplomacy.messageBox;
        if (box == null) return false;
        for (int i = 0; i < box.getMessagesSize(); i++) {
            Message message = box.getMessage(i);
            if (message != null && message.requestsResponse && message.iNumOfTurnsLeft <= 1) return true;
        }
        return false;
    }

    private static boolean betweenOrders() {
        return isSeamlessRtsTurn() && CFG.gameAction != null
                && CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS;
    }

    private static boolean validateHumanCache() {
        Game g = CFG.game;
        boolean inSession = Clock399s43.inGameSession();
        if (g != lastHumanGame || !inSession || lastHumanCivId <= 0
                || lastHumanCivId >= g.getCivsSize()
                || (!betweenOrders() && CountryControl.player(lastHumanCivId) < 0)) {
            lastHumanGame = g;
            lastHumanCivId = -1;
        }
        return inSession;
    }

    static int inputPlayerCountry() {
        if (CFG.SPECTATOR_MODE || CFG.gameAction == null || !Clock399s43.inGameSession()) return -1;
        if (CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS) {
            Game g = CFG.game;
            Civilization civ = g != null && g == lastHumanGame && lastHumanCivId > 0
                    && lastHumanCivId < g.getCivsSize() ? g.getCiv(lastHumanCivId) : null;
            if (civ == null || civ.getNumOfProvinces() <= 0) {
                lastHumanGame = g;
                lastHumanCivId = -1;
                return -1;
            }
            return lastHumanCivId;
        }
        int id = safeCurrentCivId();
        return id > 0 && CountryControl.player(id) >= 0 ? id : -1;
    }

    public static void recordHumanCiv() {
        if (!validateHumanCache()) return;
        int id = inputPlayerCountry();
        if (id > 0) lastHumanCivId = id;
    }

    public static int hudPlayerCiv() {
        if (!validateHumanCache()) return -1;
        int curId = safeCurrentCivId();
        if (CFG.SPECTATOR_MODE) return curId;
        if (isSeamlessRtsTurn() && lastHumanCivId > 0 && (CFG.gameAction == null
                || CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS)) {
            return lastHumanCivId;
        }
        if (curId > 0 && CountryControl.player(curId) >= 0) lastHumanCivId = curId;
        return curId;
    }

    public static int hudRosterCountry() {
        if (!validateHumanCache() || CFG.SPECTATOR_MODE) return -1;
        if (CFG.gameAction != null
                && CFG.gameAction.getActiveTurnState() == Game_Action$TurnStates.INPUT_ORDERS) {
            if (safeCurrentCivId() <= 0) return -1;
            return FrontRoster.country();
        }
        if (Clock399s43.hudVisible()) {
            if (lastHumanCivId > 0) return lastHumanCivId;
            int id = hudPlayerCiv();
            return id > 0 && CountryControl.player(id) >= 0 ? id : -1;
        }
        return -1;
    }

    public static boolean isHudDisplayReady() {
        return Clock399s43.hudVisible() || DivisionTouch.inputReady();
    }

    public static void beginTurnHideGuard() {
        Integer depth = TURN_HIDE_DEPTH.get();
        TURN_HIDE_DEPTH.set(depth == null ? 1 : depth + 1);
    }

    public static void endTurnHideGuard() {
        Integer depth = TURN_HIDE_DEPTH.get();
        if (depth == null || depth <= 1) {
            TURN_HIDE_DEPTH.remove();
        } else {
            TURN_HIDE_DEPTH.set(depth - 1);
        }
    }

    public static boolean keepProvinceActionVisible() {
        if (!RTS.isEnabled()) return false;
        Integer depth = TURN_HIDE_DEPTH.get();
        return depth != null && depth > 0;
    }

    public static boolean hideLegacyTurnClock() {
        return RTS.isEnabled();
    }

    public static boolean suppressLegacyTurnPlayback() {
        return RTS.isEnabled();
    }

    public static boolean isSeamlessRtsTurn() {
        return RTS.isEnabled();
    }

    public static boolean allowRadialMoveArrows() {
        return CFG.menuManager != null && CFG.menuManager.getInGame_ProvinceMoveUnits_Visible();
    }

    private static long splitMix64(long value) {
        value += 0x9e3779b97f4a7c15L;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    private static void resetAiCache(Game game) {
        aiLastGame = game;
        aiLastTurn = Game_Calendar.TURN_ID;
        aiWasAtWar = null;
        aiLastTerrHash = null;
        aiHashTurn = null;
        aiHashCount = null;
        aiHashRevision = null;
        aiSeen = null;
    }

    public static boolean shouldRunAiCountryTurn(int civId) {
        return shouldRunAiCountryTurn(civId, false);
    }

    static boolean shouldRunAiCountryTurn(int civId, boolean retry) {
        if (retry) return true;
        Game game = CFG.game;
        int turn = Game_Calendar.TURN_ID;
        if (!RTS.isEnabled() || game == null || civId <= 0) return true;
        int size = game.getCivsSize();
        if (civId >= size) return true;
        Civilization civ = game.getCiv(civId);
        if (civ == null || civ.getControlledByPlayer()) return true;

        boolean run;
        synchronized (AI_LOCK) {
            if (game != aiLastGame || turn < aiLastTurn) resetAiCache(game);
            aiLastTurn = turn;
            if (aiSeen == null) {
                aiWasAtWar = new boolean[size];
                aiLastTerrHash = new long[size];
                aiHashTurn = new int[size];
                aiHashCount = new int[size];
                aiHashRevision = new long[size];
                aiSeen = new boolean[size];
            } else if (aiSeen.length < size) {
                aiWasAtWar = java.util.Arrays.copyOf(aiWasAtWar, size);
                aiLastTerrHash = java.util.Arrays.copyOf(aiLastTerrHash, size);
                aiHashTurn = java.util.Arrays.copyOf(aiHashTurn, size);
                aiHashCount = java.util.Arrays.copyOf(aiHashCount, size);
                aiHashRevision = java.util.Arrays.copyOf(aiHashRevision, size);
                aiSeen = java.util.Arrays.copyOf(aiSeen, size);
            }
            if (civ.isAtWar()) {
                aiWasAtWar[civId] = true;
                return true;
            }
            boolean scheduled = turn <= 3 || (civId + turn) % 7 == 0;
            // Even scheduled peace turns need a baseline for same-count swaps next turn.
            boolean tracked = Hoi4State539.stateCount() > 0;
            long revision = tracked ? Hoi4State539.civTerritoryRevision(civId) : 0L;
            int count = civ.getNumOfProvinces();
            long hash = aiLastTerrHash[civId];
            if (!tracked || !aiSeen[civId] || aiHashTurn[civId] != turn
                    || aiHashCount[civId] != count || aiHashRevision[civId] != revision) {
                hash = splitMix64(~(long) count);
                try {
                    for (int i = 0; i < count; i++) hash += splitMix64(civ.getProvinceID(i));
                } catch (IndexOutOfBoundsException changed) {
                    // Native territory writers may not share AI_LOCK.
                    aiSeen[civId] = false;
                    return true;
                }
                if (tracked && (Hoi4State539.civTerritoryRevision(civId) != revision
                        || civ.getNumOfProvinces() != count)) {
                    aiSeen[civId] = false;
                    return true;
                }
                aiHashTurn[civId] = turn;
                aiHashCount[civId] = tracked ? count : -1;
                aiHashRevision[civId] = revision;
            }
            run = scheduled || !aiSeen[civId] || aiWasAtWar[civId] || aiLastTerrHash[civId] != hash;
            aiWasAtWar[civId] = false;
            aiLastTerrHash[civId] = hash;
            aiSeen[civId] = true;
        }
        return run || hasUrgentAiWork(civ);
    }

    static boolean hasUrgentAiWork(Civilization civ) {
        if (civ.civGameData != null) {
            if (civ.civGameData.civPlans != null
                    && civ.civGameData.civPlans.iWarPreparationsSize > 0) return true;
            if (civ.civGameData.civilization_Diplomacy_GameData != null
                    && civ.civGameData.civilization_Diplomacy_GameData.messageBox != null
                    && civ.civGameData.civilization_Diplomacy_GameData.messageBox.getMessagesSize() > 0) return true;
        }
        return false;
    }

    public static boolean beginDrainMoves() {
        if (!isSeamlessRtsTurn() || DRAINING.get() == Boolean.TRUE) return false;
        DRAINING.set(Boolean.TRUE);
        return true;
    }

    public static void endDrainMoves() {
        DRAINING.remove();
    }

    public static long drainStartNanos() {
        return Clock399s43.frameStartNanos();
    }

    public static Object snapshotFeedbackActive() {
        try {
            if (!feedbackFieldResolved) {
                synchronized (DRAINING) {
                    if (!feedbackFieldResolved) {
                        try {
                            Class<?> feedback = Class.forName("age.of.civilizations2.jakowski.lukasz.DivisionFeedback");
                            Field field = feedback.getDeclaredField("active");
                            field.setAccessible(true);
                            DIVISION_FEEDBACK_ACTIVE = field;
                        } finally {
                            feedbackFieldResolved = true;
                        }
                    }
                }
            }
            return DIVISION_FEEDBACK_ACTIVE == null ? null : DIVISION_FEEDBACK_ACTIVE.get(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean canContinueDrain(Game_Action action, long startNanos, int steps,
                                           Object prevState, Object prevMove, Object prevFeedback) {
        if (!isSeamlessRtsTurn() || action == null) return false;
        if (action.getActiveTurnState() != Game_Action$TurnStates.TURN_ACTIONS) return false;
        if (steps >= 48 || System.nanoTime() - startNanos >= 4000000L) return false;
        Object curState = action.getActiveTurnState();
        if (curState != Game_Action$TurnStates.TURN_ACTIONS) return false;
        Object curMove = action.getCurrentMoveunits();
        Object curFeedback = snapshotFeedbackActive();
        return curState != prevState || curMove != prevMove || curFeedback != prevFeedback;
    }

    public static boolean shouldSkipDuplicateTurnStart() {
        Game_Action action = CFG.gameAction;
        Turn_NewTurn turn = action == null ? null : action.turnNewTurn;
        return turn != null && turn.isAlive();
    }

    public static boolean shouldRunTurnNewTurnSync() {
        return !RTS.isEnabled() || CFG.gameAction == null;
    }

    public interface RangeTask {
        void run(int start, int end);
    }

    private static final class PoolHolder {
        static final ExecutorService SHARED_POOL = lookup();

        private static ExecutorService lookup() {
            try {
                Class<?> pool = Class.forName("age.of.civilizations2.jakowski.lukasz.CoreTurn370$Pool");
                Field field = pool.getDeclaredField("INSTANCE");
                field.setAccessible(true);
                ExecutorService poolService = (ExecutorService) field.get(null);
                if (poolService == null) throw new IllegalStateException("Missing pool");
                return poolService;
            } catch (Exception | LinkageError unavailable) {
                try {
                    com.badlogic.gdx.Application app = com.badlogic.gdx.Gdx.app;
                    if (app != null) app.log("Clausewitz", "Pool unavailable, running serially", unavailable);
                } catch (RuntimeException | LinkageError ignored) {
                    // Logging must not prevent fallback.
                }
                return null;
            }
        }
    }

    private static void runSlice(RangeTask task, int start, int end) {
        IN_PARALLEL.set(Boolean.TRUE);
        try {
            task.run(start, end);
        } finally {
            IN_PARALLEL.remove();
        }
    }

    private static Future<Void> submit(ExecutorService pool, final RangeTask task,
                                       final int start, final int end) {
        try {
            return pool.submit(new Callable<Void>() {
                public Void call() {
                    runSlice(task, start, end);
                    return null;
                }
            });
        } catch (RejectedExecutionException busy) {
            runSlice(task, start, end);
            return null;
        }
    }

    // Keep the barrier intact even when the caller is interrupted.
    private static void await(Future<Void> future) {
        if (future == null) return;
        boolean interrupted = false;
        try {
            for (;;) {
                try {
                    future.get();
                    return;
                } catch (InterruptedException retry) {
                    interrupted = true;
                } catch (ExecutionException failure) {
                    // Never allow a serial commit of incomplete results.
                    throw new IllegalStateException(failure.getCause());
                }
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    public static void parallelFor(int count, int minChunk, RangeTask task) {
        if (task == null || count <= 0) return;
        if (Boolean.TRUE.equals(IN_PARALLEL.get()) || minChunk <= 0 || count <= minChunk || PoolHolder.SHARED_POOL == null) {
            task.run(0, count);
            return;
        }
        int parts = Math.min(3, 1 + (count - 1) / minChunk);
        int firstEnd = count / parts;
        int lastStart = parts == 3 ? count - count / 3 : firstEnd;
        ExecutorService pool = PoolHolder.SHARED_POOL;
        Future<Void> first = submit(pool, task, 0, firstEnd);
        Future<Void> second = null;
        try {
            if (parts == 3) second = submit(pool, task, firstEnd, lastStart);
            runSlice(task, lastStart, count);
        } finally {
            try {
                await(first);
            } finally {
                await(second);
            }
        }
    }

    private static void checkSession(int turn) {
        if (CFG.game != lastGameRef || turn < lastTurnSeen || turn < lastMinimapTurn) {
            resetTurnCaches();
        }
        if (lastMinimapTurn < 0) lastMinimapTurn = turn;
        lastTurnSeen = turn;
    }

    private static int ownerCount() {
        return lastGameRef == null ? 0 : lastGameRef.getProvincesSize();
    }

    // Ownership can change between the two hooks even within one turn.
    private static void refreshOwnerRevision() {
        int size = ownerCount();
        boolean tracked = lastGameRef != null && Hoi4State539.stateCount() > 0;
        long revision = tracked ? Hoi4State539.ownerRevision() : 0L;
        boolean baseline = ownerSnapshot != null && ownerSnapshot.length == size;
        if (tracked && baseline && ownerScanValid && ownerScanTurn == lastTurnSeen
                && ownerScanRevision == revision) return;

        long expectedRevision = revision;
        ownerScanValid = false;
        boolean changed = !baseline;
        if (!baseline) ownerSnapshot = new int[size];
        for (int i = 0; i < size; i++) {
            Province prov = lastGameRef.getProvince(i);
            int owner = prov == null ? Integer.MIN_VALUE : prov.getCivID();
            // A notified and a silent transfer can involve the same pair of civs.
            if (tracked && prov != null && Hoi4State539.reconcileControl(i, owner)) {
                expectedRevision++;
            }
            if (owner != ownerSnapshot[i]) {
                ownerSnapshot[i] = owner;
                changed = true;
            }
        }
        if (changed) ownerRevision++;
        if (!tracked) return;
        // Any extra revision change during the scan requires a fresh baseline.
        ownerScanTurn = lastTurnSeen;
        ownerScanRevision = expectedRevision;
        ownerScanValid = Hoi4State539.ownerRevision() == expectedRevision;
    }

    private static boolean regularMacroTick() {
        return !RTS.isEnabled() || lastTurnSeen <= 2 || Clock399s43.isMacroTick();
    }

    public static synchronized boolean shouldRunMacroEconomyTick() {
        checkSession(Game_Calendar.TURN_ID);
        boolean run = macroDirty || regularMacroTick();
        macroDirty = false;
        return run;
    }

    public static synchronized boolean shouldRunStabilityTick() {
        checkSession(Game_Calendar.TURN_ID);
        refreshOwnerRevision();
        int revision = RailWorks399s36.stateRevision();
        boolean run = lastStabilityRevision != ownerRevision || stabilityRevision != revision || regularMacroTick();
        lastStabilityRevision = ownerRevision;
        stabilityRevision = revision;
        return run;
    }

    public static boolean shouldRunHistoryTick() {
        int turn = Game_Calendar.TURN_ID;
        return !RTS.isEnabled() || turn <= 2 || turn % 7 == 0;
    }

    public static synchronized boolean shouldDisposeMinimap() {
        int turn = Game_Calendar.TURN_ID;
        checkSession(turn);
        ViewsManager views = CFG.viewsManager;
        int view = views == null ? -1 : views.getActiveViewID();
        refreshOwnerRevision();
        int revision = RailWorks399s36.stateRevision();
        if (!minimapDirty && turn > 2 && turn - lastMinimapTurn < 15
                && view == minimapView && lastMinimapRevision == ownerRevision
                && revision == minimapRevision) return false;
        minimapDirty = false;
        lastMinimapTurn = turn;
        minimapView = view;
        lastMinimapRevision = ownerRevision;
        minimapRevision = revision;
        return true;
    }

    public static synchronized void markMinimapDirty() {
        minimapDirty = true;
    }

    public static synchronized void resetSession() {
        lastHumanGame = null;
        lastHumanCivId = -1;
        resetTurnCaches();
    }

    private static void resetTurnCaches() {
        synchronized (AI_LOCK) {
            resetAiCache(CFG.game);
        }
        TurnPerf399s15.resetIdleGarrisonCache();
        ownerSnapshot = null;
        ownerRevision = 0;
        ownerScanValid = false;
        ownerScanTurn = -1;
        ownerScanRevision = 0L;
        lastStabilityRevision = lastMinimapRevision = -1;
        stabilityRevision = minimapRevision = 0;
        minimapDirty = true;
        minimapView = -1;
        lastMinimapTurn = -1;
        lastGameRef = CFG.game;
        lastTurnSeen = Game_Calendar.TURN_ID;
        macroDirty = true;
    }

    public static boolean shouldHideProvinceInfoElement(MenuElement e, int index) {
        return index == 0 || index == 5 || index == 6 || index == 14 || index == 24
                || (e != null && e.getPosX() > CFG.GAME_WIDTH / 2);
    }
}
