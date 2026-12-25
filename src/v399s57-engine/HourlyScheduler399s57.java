package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.util.Arrays;

public final class HourlyScheduler399s57 {
    private HourlyScheduler399s57() {}

    private static final long BUDGET_NS = 2_500_000L;
    private static final int NONE = Integer.MIN_VALUE;
    private static final int RANK = 0, CITIES = 1, SUPPLY = 2, STABILITY = 3, GAME_DATA = 4;
    public static final int SLOT_CONSTRUCTION = 5;
    private static Object sessionGame, sessionAction;
    private static int lastSessionGen = -1;
    private static int warfareHourMask;
    private static boolean resettingSession;
    private static int sessionTurn = NONE, closingTurn = NONE;
    private static int[] aiDoneTurn = new int[0];
    private static int[] aiThrottledTurn = new int[0];
    private static int[] aiRetryTurn = new int[0];
    private static int[] constructionDoneTurn = new int[0];
    private static final int[] nextCiv = new int[24];
    private static int releasedMask, finishedMask, aiDataTurn = NONE;
    private static int stabilityCheckedTurn = NONE;
    private static int pendingRetryStabilityTurn = NONE;
    private static int pendingRetryGameDataTurn = NONE;
    private static int pendingSlotMask;
    private static long frameStartNs, lastSlotFrameStart = Long.MIN_VALUE;
    private static boolean sealed, running, installed;
    private static final int[] settledTurn = new int[6];
    static { Arrays.fill(settledTurn, NONE); }

    private static final Clock399s43.HourStep LISTENER = new Clock399s43.HourStep() {
        public void onHour(int elapsedHours) {
            HourlyScheduler399s57.onHour(elapsedHours);
        }
    };

    public static void install() {
        if (installed) return;
        Clock399s43.setHourStep(LISTENER);
        installed = true;
    }

    public static void reset() {
        lastSessionGen = -1;
        warfareHourMask = 0;
        sessionGame = sessionAction = null;
        sessionTurn = closingTurn = aiDataTurn = NONE;
        pendingRetryStabilityTurn = NONE;
        pendingRetryGameDataTurn = NONE;
        stabilityCheckedTurn = NONE;
        releasedMask = finishedMask = pendingSlotMask = 0;
        sealed = running = false;
        lastSlotFrameStart = Long.MIN_VALUE;
        Arrays.fill(aiDoneTurn, NONE);
        Arrays.fill(aiThrottledTurn, NONE);
        Arrays.fill(aiRetryTurn, NONE);
        Arrays.fill(nextCiv, NONE);
        Arrays.fill(settledTurn, NONE);
    }

    public static boolean shouldRunConstructionForCiv(int turnId, int civId) {
        return civId < 0 || civId >= constructionDoneTurn.length || constructionDoneTurn[civId] != turnId;
    }

    public static void markConstructionDoneForCiv(int turnId, int civId) {
        if (civId < 0) return;
        int oldSize = constructionDoneTurn.length;
        if (civId >= oldSize) {
            int newSize = Math.max(civId + 1, oldSize * 2);
            constructionDoneTurn = Arrays.copyOf(constructionDoneTurn, newSize);
            Arrays.fill(constructionDoneTurn, oldSize, newSize, -1);
        }
        constructionDoneTurn[civId] = turnId;
    }

    // A change of player leaves the world's hourly and daily work intact.
    static void onPlayerChanged() {
        ClausewitzEngine399s50.recordHumanCiv();
        ClausewitzEngine399s50.markMinimapDirty();
    }

    public static void resetSession() {
        if (resettingSession) return;
        resettingSession = true;
        try {
            Arrays.fill(constructionDoneTurn, -1);
            reset();
            Hoi4Engine500.resetSession();
            sessionGame = CFG.game;
            sessionAction = CFG.gameAction;
            lastSessionGen = Clock399s43.sessionGeneration();
            HourlyWarfare399s60.resetSession(); // Also resets hourly recovery.
            LightCache399s61.reset();
        } finally {
            resettingSession = false;
        }
    }

    public static void freezeClosingTurn(int turn) {
        ensureSession(turn);
        if (sealed && closingTurn == turn) return;
        HourlyRecovery399s57.freezeClosingTurn(turn);
        closingTurn = turn;
        sealed = true;
    }

    private static void ensureSession(int turn) {
        if (lastSessionGen != Clock399s43.sessionGeneration()
                || sessionGame != CFG.game || sessionAction != CFG.gameAction || turn < sessionTurn) {
            resetSession();
        }
        if (turn == sessionTurn) return;
        sessionTurn = turn;
        warfareHourMask = 0;
        closingTurn = aiDataTurn = NONE;
        pendingRetryStabilityTurn = NONE;
        pendingRetryGameDataTurn = NONE;
        stabilityCheckedTurn = NONE;
        releasedMask = finishedMask = pendingSlotMask = 0;
        sealed = false;
        for (int h = 0; h < 24; h++) nextCiv[h] = h == 0 ? 24 : h;
        Arrays.fill(settledTurn, NONE);
    }

    private static int remainingNanos() {
        return (int) Clock399s43.remainingBudgetNs(frameStartNs, System.nanoTime(), BUDGET_NS);
    }

    static boolean hasDaytimeBacklog() {
        return !sealed && (pendingSlotMask != 0 || (releasedMask & ~finishedMask) != 0);
    }

    public static void onHour(int elapsedHours) {
        if (!RTS.isEnabled() || CFG.game == null || CFG.gameAction == null || !Clock399s43.available()) return;
        int turn = Clock399s43.dayIndex();
        ensureSession(turn);
        frameStartNs = Clock399s43.frameStartNanos();
        HourlyRecovery399s57.onHour(turn, elapsedHours);
        if (elapsedHours >= 1 && elapsedHours <= 24) {
            int hour = elapsedHours % 24; // Closing midnight belongs to this turn.
            int bit = 1 << hour;
            if ((warfareHourMask & bit) == 0) {
                warfareHourMask |= bit;
                Hoi4Engine500.onHour(turn, hour, remainingNanos());
            }
        }
        if (elapsedHours >= 24) {
            freezeClosingTurn(turn);
        } else if (elapsedHours >= 1 && !sealed) {
            releasedMask |= 1 << elapsedHours;
            if (elapsedHours == 2 || elapsedHours % 4 == 0) {
                int slot = elapsedHours == 2 ? SLOT_CONSTRUCTION : elapsedHours / 4 - 1;
                if (remainingNanos() == 0) pendingSlotMask |= 1 << slot;
                else startSlot(slot, turn);
            }
            if (elapsedHours == 23) drainReleased(turn, true);
            else pumpShards(turn);
        }
    }

    private static void startSlot(int slot, int turn) {
        lastSlotFrameStart = frameStartNs;
        settle(slot, turn);
    }

    private static void settle(int slot, int turn) {
        if (alreadySettled(slot, turn)) return;
        try {
            switch (slot) {
                case RANK: CFG.gameAction.buildRank_Score(); break;
                case CITIES: Cities399s24.update(CFG.game_NextTurnUpdate); break;
                case SUPPLY: CFG.gameAction.updateIsSupplied(); break;
                case STABILITY:
                    boolean update = ClausewitzEngine399s50.shouldRunStabilityTick();
                    stabilityCheckedTurn = turn;
                    if (!update) return;
                    pendingRetryStabilityTurn = turn;
                    CFG.game_NextTurnUpdate.updateProvinceStability();
                    settledTurn[STABILITY] = turn;
                    pendingRetryStabilityTurn = NONE;
                    return;
                case GAME_DATA:
                    if (!ClausewitzEngine399s50.shouldRunMacroEconomyTick()) return;
                    pendingRetryGameDataTurn = turn;
                    Turn_NewTurn.updateGameData();
                    settledTurn[GAME_DATA] = turn;
                    pendingRetryGameDataTurn = NONE;
                    return;
                case SLOT_CONSTRUCTION:
                    if (!invokeNativeConstruction()) return;
                    break;
                default: return;
            }
            settledTurn[slot] = turn;
        } catch (Exception ignored) {
            // Leave failed work eligible for native midnight processing.
        }
    }

    public static void pump(int currentHour) {
        if (CFG.game == null || CFG.gameAction == null) return;
        if (Clock399s43.paused() || !Clock399s43.available()) return;
        int turn = Clock399s43.dayIndex();
        ensureSession(turn);
        frameStartNs = Clock399s43.frameStartNanos();
        if (sealed) return;
        if (currentHour == 0) releasedMask |= 1;
        drainReleased(turn, currentHour == 23);
    }

    private static void drainReleased(int turn, boolean beforeMidnight) {
        while (pendingSlotMask != 0) {
            if (remainingNanos() == 0) return;
            if (beforeMidnight && lastSlotFrameStart == frameStartNs) break;
            // Construction is released at 02:00, before rank and the other slots.
            int slot = beforeMidnight && (pendingSlotMask & (1 << SLOT_CONSTRUCTION)) != 0
                    ? SLOT_CONSTRUCTION : Integer.numberOfTrailingZeros(pendingSlotMask);
            // Dequeue the attempt only. Failed work remains eligible at midnight.
            pendingSlotMask &= ~(1 << slot);
            startSlot(slot, turn);
            if (beforeMidnight) break;
        }
        pumpShards(turn);
    }

    private static void pumpShards(int turn) {
        if (running || sealed || (releasedMask & ~finishedMask) == 0
                || Gdx.graphics == null || CFG.oAI == null) return;
        if (remainingNanos() == 0) return;
        running = true;
        try {
            int civsSize = CFG.game.getCivsSize();
            if (aiDoneTurn.length < civsSize) {
                int oldSize = aiDoneTurn.length;
                aiDoneTurn = Arrays.copyOf(aiDoneTurn, civsSize);
                Arrays.fill(aiDoneTurn, oldSize, civsSize, NONE);
                aiThrottledTurn = Arrays.copyOf(aiThrottledTurn, civsSize);
                Arrays.fill(aiThrottledTurn, oldSize, civsSize, NONE);
                aiRetryTurn = Arrays.copyOf(aiRetryTurn, civsSize);
                Arrays.fill(aiRetryTurn, oldSize, civsSize, NONE);
            }
            if (aiDataTurn != turn) {
                if (remainingNanos() == 0) return;
                CFG.oAI.buildAIData();
                aiDataTurn = turn;
            }
            for (int h = 0; h < 24; h++) {
                int bit = 1 << h;
                if ((releasedMask & ~finishedMask & bit) == 0) continue;
                while (nextCiv[h] < civsSize) {
                    if (remainingNanos() == 0) return;
                    int id = nextCiv[h];
                    Civilization civ = CFG.game.getCiv(id);
                    if (id % 24 != h || civ == null
                            || civ.getControlledByPlayer() || alreadyDoneAiForTurn(id, turn)
                            || aiThrottledTurn[id] == turn) {
                        nextCiv[h] = id + 24;
                        continue;
                    }
                    if (remainingNanos() == 0) return;
                    if (ClausewitzEngine399s50.shouldRunAiCountryTurn(id)) {
                        if (!tryAiCountry(id, turn)) {
                            aiRetryTurn[id] = turn;
                            nextCiv[h] = id + 24;
                            continue;
                        }
                    } else {
                        aiThrottledTurn[id] = turn;
                    }
                    nextCiv[h] = id + 24;
                }
                if (nextCiv[h] >= civsSize) finishedMask |= bit;
            }
        } finally {
            running = false;
        }
    }

    private static boolean tryAiCountry(int id, int turn) {
        try {
            if (!invokeNativeAiCountry(id)) return false;
        } catch (RuntimeException | LinkageError failure) {
            return false;
        }
        aiDoneTurn[id] = turn;
        aiRetryTurn[id] = NONE;
        return true;
    }

    // Replaced by the v399s57 smali bridge.
    public static boolean invokeNativeAiCountry(int civId) { return false; }

    // Replaced by the v399s61 smali bridge.
    private static boolean invokeNativeConstruction() { return false; }

    private static boolean alreadyDoneAiForTurn(int id, int turn) {
        return turn != NONE && sessionGame == CFG.game && sessionAction == CFG.gameAction
                && sessionTurn == turn && id > 0 && id < aiDoneTurn.length && aiDoneTurn[id] == turn;
    }

    private static boolean alreadySettled(int slot, int turn) {
        return turn != NONE && sessionGame == CFG.game && sessionAction == CFG.gameAction
                && sessionTurn == turn && settledTurn[slot] == turn;
    }

    public static boolean shouldRunMidnightAi(int civId) {
        if (closingTurn != NONE && alreadyDoneAiForTurn(civId, closingTurn)) return false;
        boolean current = closingTurn != NONE && closingTurn == sessionTurn
                && sessionGame == CFG.game && sessionAction == CFG.gameAction
                && lastSessionGen == Clock399s43.sessionGeneration() && civId > 0;
        boolean retry = current && civId < aiRetryTurn.length && aiRetryTurn[civId] == closingTurn;
        if (!retry && current && civId < aiThrottledTurn.length
                && aiThrottledTurn[civId] == closingTurn) {
            Civilization candidate = CFG.game.getCiv(civId);
            if (candidate == null || candidate.getControlledByPlayer()) return false;
            // Reuse the engine check below for war, urgent work and same-count territory swaps.
        }
        if (!retry) return ClausewitzEngine399s50.shouldRunAiCountryTurn(civId);
        Civilization civ = CFG.game.getCiv(civId);
        if (civ == null || civ.getControlledByPlayer()) {
            aiRetryTurn[civId] = NONE;
            return false;
        }
        if (!ClausewitzEngine399s50.shouldRunAiCountryTurn(civId, retry)) return false;
        // The native guard has no success callback. Run the retry once via the same bridge.
        return !tryAiCountry(civId, closingTurn);
    }

    public static boolean shouldRunMidnight(int slot) { return !alreadySettled(slot, closingTurn); }
    public static boolean shouldRunMidnightRank() { return !alreadySettled(RANK, closingTurn); }
    public static boolean shouldRunMidnightCities() { return !alreadySettled(CITIES, closingTurn); }
    public static boolean shouldRunMidnightSupply() { return !alreadySettled(SUPPLY, closingTurn); }

    public static boolean shouldRunMidnightStability() {
        if (closingTurn != NONE && alreadySettled(STABILITY, closingTurn)) return false;
        if (closingTurn != NONE && pendingRetryStabilityTurn == closingTurn) {
            pendingRetryStabilityTurn = NONE;
            return true;
        }
        if (closingTurn != NONE && stabilityCheckedTurn == closingTurn && sessionTurn == closingTurn
                && sessionGame == CFG.game && sessionAction == CFG.gameAction
                && lastSessionGen == Clock399s43.sessionGeneration()) return false;
        return ClausewitzEngine399s50.shouldRunStabilityTick();
    }

    public static boolean shouldRunMidnightGameData() {
        if (closingTurn != NONE && alreadySettled(GAME_DATA, closingTurn)) return false;
        if (closingTurn != NONE && pendingRetryGameDataTurn == closingTurn) {
            pendingRetryGameDataTurn = NONE;
            return true;
        }
        return ClausewitzEngine399s50.shouldRunMacroEconomyTick();
    }
}
