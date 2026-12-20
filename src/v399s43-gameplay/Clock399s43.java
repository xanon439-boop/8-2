package age.of.civilizations2.jakowski.lukasz;

/** Render-thread clock. Only the native turn changes the stored date. */
public final class Clock399s43 {
    private Clock399s43() {}

    private static Object game, action;
    private static int turn, baseYear, baseMonth, baseDay, hours;
    private static int combatHours, recoveryHours;
    private static double fraction, nextDayFraction;
    private static long revision;
    private static boolean pending, updating, nativeTurn;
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
        hours = 0;
        combatHours = recoveryHours = 0;
        fraction = 0;
        nextDayFraction = 0;
        pending = false;
        nativeTurn = false;
        revision++;
    }

    private static void anchorNextDay() {
        double carry = nextDayFraction;
        anchor();
        fraction = carry;
    }

    /** Also call explicitly on same-date in-place loads. */
    public static void reset() {
        anchor();
        ClausewitzEngine399s50.resetSession();
        RTS.PAUSE = true;
        RTS.PAUSED_BY_NEXT_TURN = false;
        RTS.resetTime();
    }

    private static boolean inGame() {
        return CFG.game != null && CFG.gameAction != null && CFG.menuManager != null
                && CFG.menuManager.getInGameView();
    }

    private static boolean inGameSession() {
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
        double frac = fraction;
        if (Double.isNaN(frac) || Double.isInfinite(frac)) frac = 0.0;
        return h + Math.max(0.0, Math.min(frac, 0.9999));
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

    public static float hourFraction() { return (float) fraction; }
    public static float turnProgress() { return (float) ((hours + fraction) / 24.0f); }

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
        int y = game == null ? Game_Calendar.currentYear : baseYear;
        int m = game == null ? Game_Calendar.currentMonth : baseMonth;
        int d = (game == null ? Game_Calendar.currentDay : baseDay) + hours / 24;
        int length = Game_Calendar.getNumOfDaysInMonth(m);
        if (d > length) {
            d -= length;
            if (++m > 12) { m = 1; y++; }
        }
        return part == 0 ? y : part == 1 ? m : d;
    }

    public static int year() { return date(0); }
    public static int month() { return date(1); }
    public static int day() { return date(2); }

    public static boolean togglePause() {
        if (!hudVisible()) return false;
        RTS.PAUSE = !RTS.PAUSE;
        RTS.PAUSED_BY_NEXT_TURN = false;
        if (!RTS.PAUSE) RTS.resetTime();
        revision++;
        return true;
    }

    public static boolean setSpeed(int value) {
        if (!hudVisible()) return false;
        int next = clampSpeed(value);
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
        if (game == null) anchor();
        else if (game != CFG.game || action != CFG.gameAction) reset();
        else if (pending || nativeTurn) {
            // LOAD_AI_RTO and LOADING_NEXT_TURN can precede either calendar write.
            if (updating) return false;
            if (CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS) {
                pending = false;
                nativeTurn = true;
                return false;
            }
            if (!available()) return false;
            if (changed()) anchorNextDay();
            else pending = nativeTurn = false;
        } else if (changed()) {
            // The native AI can update the date and turn number in separate frames.
            anchor();
            ClausewitzEngine399s50.resetSession();
        }
        // Temporary HUD loss gates update without discarding partial hours.
        return available();
    }

    private static boolean calendarBlocked() {
        return CFG.menuManager != null && (TurnEventUi.blocksCalendar(CFG.menuManager)
                || CFG.menuManager.getVisibleInGame_FocusDecision());
    }

    public static boolean update(float deltaSeconds) {
        if (updating) return false;
        if (!RTS.isEnabled() || CFG.game == null || CFG.gameAction == null) return false;
        if (!syncState()) {
            if (!hudVisible()) return false;
            updating = true;
            try {
                Game_Action$TurnStates state = CFG.gameAction.getActiveTurnState();
                if (state == Game_Action$TurnStates.LOAD_AI_RTO) {
                    if (calendarBlocked()) return false;
                    boolean aiReady = Menu_InGame_RTO2.TIME_CONTINUE > 0L;
                    if (!aiReady && CFG.gameAction.turnActions != null
                            && !CFG.gameAction.turnActions.isAlive() && CFG.menuManager != null) {
                        SliderMenu info = CFG.menuManager.getInGame_ProvinceInfo();
                        aiReady = info != null && info.getMenuElementsSize() > 0
                                && info.getMenuElement(0) != null && info.getMenuElement(0).getClickable();
                    }
                    if (!aiReady) return false;
                    Menu_InGame_RTO2.TIME_CONTINUE = -1L;
                    CFG.gameAction.tryToTakeNexTurn();
                }
                state = CFG.gameAction.getActiveTurnState();
                if (state == Game_Action$TurnStates.TURN_ACTIONS) {
                    if (calendarBlocked()) return false;
                    CFG.gameAction.tryToTakeNexTurn();
                }
                state = CFG.gameAction.getActiveTurnState();
                if (state != Game_Action$TurnStates.LOADING_NEXT_TURN
                        || Menu_InGame.TIME_CONTINUE <= 0L) return false;
                Menu_InGame.TIME_CONTINUE = -1L;
                CFG.gameAction.startNewTurn_End();
            } finally {
                updating = false;
            }
            syncState();
            return false;
        }
        if (RTS.PAUSE || !(deltaSeconds > 0)) return false;
        if (hours == 24) {
            pending = true;
            return true;
        }
        updating = true;
        try {
            double remaining = fraction + Math.min(0.1, deltaSeconds) * (1 << speed());
            fraction = 0;
            while (remaining >= 1.0 - 1e-9) {
                remaining -= 1;
                hours++;
                revision++;
                pending = hours == 24;
                // Keep turnProgress at 1 until the native calendar advances.
                if (pending) nextDayFraction = Math.max(0.0, remaining % 1.0);
                if (step != null) step.onHour(hours);
                if (hours == 0 || RTS.PAUSE || !available()) {
                    // Keep hour 24 for dispatch after the blocker clears.
                    pending = false;
                    return false;
                }
                if (pending) return true;
            }
            fraction = Math.max(0, remaining);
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
            pending = false;
            nativeTurn = false;
            RTS.PAUSE = true;
            RTS.PAUSED_BY_NEXT_TURN = false;
            RTS.resetTime();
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
