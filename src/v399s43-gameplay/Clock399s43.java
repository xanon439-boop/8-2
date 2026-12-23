package age.of.civilizations2.jakowski.lukasz;

/** Render-thread clock. Only the native turn changes the stored date. */
public final class Clock399s43 {
    private Clock399s43() {}

    private static Object game, action;
    private static int turn, baseYear, baseMonth, baseDay, hours;
    private static int cachedTurnId, cachedYear, cachedMonth, cachedDay;
    private static boolean dateCached;
    private static int combatHours, recoveryHours;
    private static double fraction, carryMs;
    private static double visualFloorProgress;
    private static long revision;
    private static long lastPumpFrame = -1L;
    private static final long FRAME_NS = Hoi4Defines400.FRAME_BUDGET_NANOS;
    private static long budgetFrame = -1L, dispatchFrame = -1L;
    private static long frameStartNs;
    private static int hoursStartedThisFrame;
    private static volatile int sessionGen;
    private static int sessionCountry = -1;

    public static int sessionGeneration() { return sessionGen; }

    private static long frameId() {
        return com.badlogic.gdx.Gdx.graphics == null ? -1L : com.badlogic.gdx.Gdx.graphics.getFrameId();
    }

    static long frameStartNanos() {
        long frame = frameId();
        if (frame != budgetFrame || (frame < 0L && !updating && !pumping)) {
            budgetFrame = frame;
            frameStartNs = System.nanoTime();
            hoursStartedThisFrame = 0;
        }
        return frameStartNs;
    }

    static long remainingBudgetNs(long startNs, long nowNs, long budgetNs) {
        long elapsed = nowNs - startNs;
        if (budgetNs <= 0L || elapsed >= budgetNs) return 0L;
        return elapsed <= 0L ? budgetNs : budgetNs - elapsed;
    }

    static long remainingFrameBudgetNanos(long budgetNs) {
        return remainingBudgetNs(frameStartNanos(), System.nanoTime(), budgetNs);
    }

    static int clampHoursPerFrame(int requested, int speed) {
        return Math.max(0, speed >= 4 ? Math.min(requested, 2) : requested);
    }

    private static boolean pending, updating, nativeTurn, pumping;
    private static HourStep step;

    /** Host supplies recovery/combat ticks without repeating daily settlement. */
    public interface HourStep { void onHour(int elapsedHours); }
    public static void setHourStep(HourStep listener) { step = listener; }

    private static void anchor() {
        game = CFG.game;
        action = CFG.gameAction;
        turn = Game_Calendar.TURN_ID;
        baseYear = Game_Calendar.currentYear;
        baseMonth = Game_Calendar.currentMonth;
        baseDay = Game_Calendar.currentDay;
        dateCached = false;
        hours = 0;
        visualFloorProgress = 0.0;
        combatHours = recoveryHours = 0;
        fraction = 0;
        carryMs = 0;
        pending = false;
        nativeTurn = false;
        revision++;
    }

    private static void anchorNextDay() {
        // Returning to input does not prove the native turn committed.
        if (Game_Calendar.TURN_ID <= turn) {
            deferTurn();
            return;
        }
        double carry = carryMs;
        anchor();
        // Store game milliseconds so a speed change cannot rescale elapsed time.
        fraction = (carry % 3600000.0) / 3600000.0;
        carryMs = carry - fraction * 3600000.0;
    }

    private static void resetSession() {
        HourlyRecovery399s57.reset();
        lastPumpFrame = -1L;
        dispatchFrame = -1L;
        sessionCountry = -1;
        anchor();
        sessionGen++;
        HourlyScheduler399s57.resetSession();
    }

    /** Also call explicitly on same-date in-place loads. */
    public static void reset() {
        resetSession();
        ClausewitzEngine399s50.resetSession();
        RTS.PAUSE = true;
        RTS.PAUSED_BY_NEXT_TURN = false;
        RTS.resetTime();
    }

    private static boolean inGame() {
        return CFG.game != null && CFG.gameAction != null && CFG.menuManager != null
                && CFG.menuManager.getInGameView();
    }

    static boolean inGameSession() {
        return CFG.game != null && CFG.menuManager != null && CFG.menuManager.getInGameView();
    }

    public static boolean hudVisible() {
        return inGame() && RTS.isEnabled() && CFG.menuManager.getVisible_InGame()
                && !ModalGuard399s9.isAnyOpen(CFG.menuManager)
                && !CFG.menuManager.getVisibleInGame_Event()
                && !CFG.menuManager.getVisibleInGame_SendMessage()
                && !CFG.menuManager.getDialogMenu().getVisible()
                && !CFG.menuManager.getKeyboard().getVisible();
    }

    public static boolean available() {
        return hudVisible() && CFG.gameAction.getActiveTurnState() == Game_Action$TurnStates.INPUT_ORDERS;
    }

    public static boolean paused() {
        return RTS.PAUSE;
    }
    public static boolean busy() { return pending; }
    public static boolean allowNativeTiming() {
        if (CFG.gameAction == null) return false;
        Game_Action$TurnStates state = CFG.gameAction.getActiveTurnState();
        return state != null && state != Game_Action$TurnStates.INPUT_ORDERS;
    }

    private static int clampSpeed(int value) { return Math.max(1, Math.min(5, value)); }
    public static int speed() {
        return clampSpeed(RTS.SPEED);
    }
    public static long revision() { return revision; }
    public static int hour() { return hours % 24; }

    public static double smoothHour() {
        if (!inGameSession()) return 12.0;
        int h = hour();
        if (h < 0 || h >= 24) h = ((h % 24) + 24) % 24;
        double frac = displayFraction();
        if (Double.isNaN(frac) || Double.isInfinite(frac)) frac = 0.0;
        return h + frac;
    }

    public static int solarTick1800() {
        if (!inGameSession()) return 0;
        double shifted = smoothHour() + 12.0;
        if (shifted >= 24.0) shifted -= 24.0;
        int tick = (int) Math.floor(shifted * 75.0);
        return ((tick % 1800) + 1800) % 1800;
    }

    public static int dayIndex() { return Game_Calendar.TURN_ID; }
    public static boolean isMacroTick() {
        int day = dayIndex();
        return day > 0 && day % 3 == 1;
    }
    public static boolean isWeeklyTick() {
        int day = dayIndex();
        return day > 0 && day % 7 == 0;
    }

    /** Query in onHour. Bits 0..3 indicate hourly, daily, three-day and weekly work. */
    public static int tickTier() {
        if (!updating || hours <= 0) return 0;
        if (hours != 24) return 1;
        return 3 | (isMacroTick() ? 4 : 0) | (isWeeklyTick() ? 8 : 0);
    }

    private static double displayFraction() {
        if (hours >= 24) return 0.0;
        if (carryMs >= 3600000.0) return 0.999;
        return Math.max(visualFloorProgress, Math.min(fraction, 0.999));
    }

    public static float hourFraction() { return (float) displayFraction(); }
    public static float turnProgress() {
        return (float) ((hours + displayFraction()) / 24.0f);
    }

    // The native turn may advance TURN_ID before the clock reanchors.
    // Mark each successful hourly pass once, never once per division.
    public static int remainingCombatHours(int turnId) {
        return turnId == turn ? 24 - combatHours : 24;
    }

    public static int remainingRecoveryHours(int turnId) {
        return turnId == turn ? 24 - recoveryHours : 24;
    }

    public static void markCombatHour(int turnId) {
        if (turnId == turn && combatHours < 24) ++combatHours;
    }

    public static void markRecoveryHour(int turnId) {
        if (turnId == turn && recoveryHours < 24) ++recoveryHours;
    }

    private static int date(int part) {
        // The native turn ID can advance before the anchored date changes.
        int offset = hours / 24;
        int displayTurn = turn + offset;
        if (!dateCached || cachedTurnId != displayTurn) {
            int y = game == null ? Game_Calendar.currentYear : baseYear;
            int m = game == null ? Game_Calendar.currentMonth : baseMonth;
            int d = (game == null ? Game_Calendar.currentDay : baseDay) + offset;
            int length = Game_Calendar.getNumOfDaysInMonth(m);
            if (d > length) {
                d -= length;
                if (++m > 12) { m = 1; y++; }
            }
            cachedTurnId = displayTurn;
            cachedYear = y;
            cachedMonth = m;
            cachedDay = d;
            dateCached = game != null;
        }
        return part == 0 ? cachedYear : part == 1 ? cachedMonth : cachedDay;
    }

    public static int year() { return date(0); }
    public static int month() { return date(1); }
    public static int day() { return date(2); }

    public static boolean togglePause() {
        if (!hudVisible()) return false;
        RTS.PAUSE = !RTS.PAUSE;
        RTS.PAUSED_BY_NEXT_TURN = false;
        if (!RTS.PAUSE) {
            RTS.resetTime();
        }
        revision++;
        return true;
    }

    public static boolean setSpeed(int value) {
        if (!hudVisible()) return false;
        int previous = speed();
        int next = clampSpeed(value);
        if (next < previous) {
            if (hours == 24) {
                carryMs %= 3600000.0;
            } else {
                // Dropping queued hours must not rewind the display or advance settlement.
                visualFloorProgress = displayFraction();
                carryMs = 0.0;
                fraction = fraction > 0.0 ? Math.min(fraction, Math.nextAfter(0.999, 0.0)) : 0.0;
            }
        }
        RTS.SPEED = next;
        if (!RTS.PAUSE) RTS.resetTime();
        revision++;
        return true;
    }
    public static boolean speedUp() { return setSpeed(speed() + 1); }
    public static boolean speedDown() { return setSpeed(speed() - 1); }

    private static boolean changed() {
        return turn != Game_Calendar.TURN_ID
                || baseYear != Game_Calendar.currentYear || baseMonth != Game_Calendar.currentMonth
                || baseDay != Game_Calendar.currentDay;
    }

    /** Called even outside INPUT_ORDERS so menu exits cannot strand a turn. */
    public static boolean syncState() {
        if (CFG.game == null || CFG.gameAction == null) {
            if (game != null || action != null || pending || hours != 0) {
                reset();
                game = action = null;
            }
            return false;
        }
        int country = ClausewitzEngine399s50.inputPlayerCountry();
        int currentTurn = Game_Calendar.TURN_ID;
        boolean playerChanged = country > 0 && sessionCountry > 0 && country != sessionCountry;
        if (game == null) {
            resetSession();
        } else if (game != CFG.game || action != CFG.gameAction
                || currentTurn < turn || currentTurn - turn > 1
                || (currentTurn != turn && playerChanged)) reset();
        else if (playerChanged) {
            sessionCountry = country;
            RTS.PAUSE = true;
            RTS.PAUSED_BY_NEXT_TURN = false;
            revision++;
            HourlyScheduler399s57.onPlayerChanged();
            return available();
        } else if (pending || nativeTurn) {
            // LOAD_AI_RTO and LOADING_NEXT_TURN can precede either calendar write.
            if (updating) return false;
            if (CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS) {
                pending = false;
                nativeTurn = true;
                return false;
            }
            if (nativeTurn || changed()) anchorNextDay();
        } else if (changed()) {
            // The native AI can update the date and turn number in separate frames.
            resetSession();
            ClausewitzEngine399s50.resetSession();
        }
        if (country > 0) sessionCountry = country;
        ClausewitzEngine399s50.recordHumanCiv();
        // Temporary HUD loss gates update without discarding partial hours.
        return available();
    }

    private static boolean calendarBlocked() {
        return CFG.menuManager != null && (TurnEventUi.blocksCalendar(CFG.menuManager)
                || CFG.menuManager.getVisibleInGame_FocusDecision());
    }

    private static boolean canRetry() {
        return pending && !RTS.PAUSE && !nativeTurn && !calendarBlocked()
                && !ClausewitzEngine399s50.hasUrgentMessage();
    }

    // A true update result dispatches through the native caller before HUD drawing.
    private static boolean reserveDispatch() {
        if (!canRetry()) return false;
        long frameId = frameId();
        if (frameId >= 0L && frameId == dispatchFrame) return false;
        long start = frameStartNanos();
        if (System.nanoTime() - start >= FRAME_NS) return false;
        dispatchFrame = frameId;
        HourlyScheduler399s57.freezeClosingTurn(turn);
        HourlyRecovery399s57.freezeClosingTurn(turn);
        return true;
    }

    public static boolean tickBackgroundFromRts() {
        if (!inGame() || !RTS.isEnabled()) return false;
        if (calendarBlocked() || ClausewitzEngine399s50.hasUrgentMessage()) return true;
        Game_Action$TurnStates state = CFG.gameAction.getActiveTurnState();
        if (paused() && !RTS.PAUSED_BY_NEXT_TURN) {
            boolean finishing = state == Game_Action$TurnStates.LOADING_NEXT_TURN
                    && Game_Calendar.TURN_ID > turn;
            boolean anchoring = state == Game_Action$TurnStates.INPUT_ORDERS
                    && (nativeTurn || (pending && changed()));
            if (!finishing && !anchoring) return true;
        }
        if (state != Game_Action$TurnStates.INPUT_ORDERS) return false;
        pumpBackgroundTurn();
        return true;
    }

    public static void pumpBackgroundTurn() {
        if (!RTS.isEnabled() || CFG.game == null || CFG.gameAction == null || !hudVisible()) return;
        if (pumping || updating) return;
        long frameId = frameId();
        if (frameId >= 0L && frameId == lastPumpFrame) return;
        long start = frameStartNanos();
        pumping = true;
        try {
            lastPumpFrame = frameId;
            for (int stage = 0; stage < 48 && System.nanoTime() - start < FRAME_NS; stage++) {
                if (game != CFG.game || action != CFG.gameAction || !hudVisible()) return;
                Game_Action$TurnStates state = CFG.gameAction.getActiveTurnState();
                if (state == Game_Action$TurnStates.INPUT_ORDERS) {
                    ClausewitzEngine399s50.recordHumanCiv();
                    if (game != CFG.game || action != CFG.gameAction) return;
                    if (nativeTurn || (pending && changed())) {
                        anchorNextDay();
                        return;
                    }
                    if (reserveDispatch()) {
                        CFG.gameAction.tryToTakeNexTurn();
                        afterDispatch();
                        if (nativeTurn) continue;
                    }
                    return;
                }
                // Only finish an already committed day during a manual pause.
                if (paused() && !RTS.PAUSED_BY_NEXT_TURN
                        && !(state == Game_Action$TurnStates.LOADING_NEXT_TURN
                        && Game_Calendar.TURN_ID > turn)) return;
                if (pending) {
                    pending = false;
                    nativeTurn = true;
                }
                if (state == Game_Action$TurnStates.LOAD_AI_RTO) {
                    if (calendarBlocked()) return;
                    Thread worker = CFG.gameAction.turnActions;
                    if (Menu_InGame_RTO2.TIME_CONTINUE <= 0L
                            && (worker == null || worker.getState() != Thread.State.TERMINATED)) return;
                    Menu_InGame_RTO2.TIME_CONTINUE = -1L;
                    CFG.gameAction.tryToTakeNexTurn();
                    if (CFG.gameAction.getActiveTurnState() == state) return;
                    continue;
                }
                if (state == Game_Action$TurnStates.TURN_ACTIONS) {
                    if (calendarBlocked()) return;
                    CFG.gameAction.tryToTakeNexTurn();
                    if (CFG.gameAction.getActiveTurnState() == state) return;
                    continue;
                }
                if (state != Game_Action$TurnStates.LOADING_NEXT_TURN
                        || Menu_InGame.TIME_CONTINUE <= 0L || calendarBlocked()) return;
                Menu_InGame.TIME_CONTINUE = -1L;
                CFG.gameAction.startNewTurn_End();
                if (nativeTurn && CFG.gameAction.getActiveTurnState() == Game_Action$TurnStates.INPUT_ORDERS) {
                    anchorNextDay();
                }
                return;
            }
        } finally {
            pumping = false;
        }
    }

    private static void saveRemaining(double remaining) {
        remaining = Math.max(0.0, remaining);
        double whole = Math.floor(remaining);
        carryMs = whole * 3600000.0;
        fraction = remaining - whole;
    }

    public static boolean update(float deltaSeconds) {
        if (updating || pumping) return false;
        if (!RTS.isEnabled() || CFG.game == null || CFG.gameAction == null) return false;
        long start = frameStartNanos();
        if (!syncState()) {
            pumpBackgroundTurn();
            return false;
        }
        if (pending) return reserveDispatch();
        if (RTS.PAUSE || !(deltaSeconds > 0)) return false;
        if (hours == 24) {
            pending = true;
            return reserveDispatch();
        }
        updating = true;
        try {
            HourlyScheduler399s57.install();
            HourlyScheduler399s57.pump(hours);
            if (paused() || !available()) return false;
            int currentSpeed = speed();
            int frameLimit = clampHoursPerFrame(2, currentSpeed);
            double remaining = fraction + carryMs / 3600000.0 + Math.min(0.1, deltaSeconds) * Hoi4CombatMath400.hoursPerSecond(currentSpeed);
            carryMs = 0;
            fraction = 0;
            while (remaining >= 1.0 - 1e-9) {
                if (hoursStartedThisFrame >= frameLimit || System.nanoTime() - start >= FRAME_NS) {
                    saveRemaining(remaining);
                    return false;
                }
                remaining -= 1;
                hoursStartedThisFrame++;
                hours++;
                visualFloorProgress = 0.0;
                revision++;
                pending = hours == 24;
                // Keep turnProgress at 1 until the native calendar advances.
                if (pending) carryMs = Math.max(0.0, remaining) * 3600000.0;
                if (step != null) step.onHour(hours);
                if (hours == 0 || RTS.PAUSE || !available()) {
                    if (hours > 0 && !pending && game == CFG.game && action == CFG.gameAction) {
                        saveRemaining(remaining);
                    }
                    // Keep hour 24 for dispatch after the blocker clears.
                    return false;
                }
                if (pending) return reserveDispatch();
                // Give pump(23) one more frame before closing, even at high speed.
                if (hours == 23 && remaining >= 1.0 - 1e-9
                        && HourlyScheduler399s57.hasDaytimeBacklog()) {
                    saveRemaining(remaining);
                    return false;
                }
            }
            fraction = Math.max(0, remaining);
            if (fraction >= visualFloorProgress) visualFloorProgress = 0.0;
            return false;
        } finally {
            updating = false;
        }
    }

    public static void onTurnRejected() {
        // The worker may finish between the caller's TURN_ID check and this callback.
        afterDispatch();
    }

    public static void afterDispatch() {
        if (!pending || updating) return;
        if (!inGame() || game != CFG.game || action != CFG.gameAction) syncState();
        else if (CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS) {
            pending = false;
            nativeTurn = true;
        } else if (changed()) onTurnCompleted();
        else deferTurn();
    }

    /** Leave hour 24 intact so resume retries only the native dispatch. */
    public static void deferTurn() {
        if ((pending || nativeTurn) && !updating) {
            pending = true;
            hours = 24;
            nativeTurn = false;
            revision++;
        }
    }

    public static void onTurnCompleted() {
        if (pending && !updating) anchorNextDay();
    }
}

/** The native normal-rest rate already includes the supply adjustment. */
final class RestBridge43 {
    private RestBridge43() {}

    static double gain(DivisionModel$Division d, DivisionModel$Resources resources, double rate) {
        return gain(d, resources, rate, 24.0);
    }

    static double gain(DivisionModel$Division d, DivisionModel$Resources resources, double rate, double hours) {
        int country = resources instanceof DivisionRuntime$World ? ((DivisionRuntime$World) resources).c : 0;
        double cap = d.cap();
        return Recovery43.gain(rate, d.stability, cap,
                d.stability < cap * 0.25 && Recovery43.threatened(country, d.province),
                d.moving, hours);
    }
}
