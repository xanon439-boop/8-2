package age.of.civilizations2.jakowski.lukasz;

/** Render-thread clock. Only the native turn changes the stored date. */
public final class Clock399s43 {
    private Clock399s43() {}

    private static Object game, action;
    private static int turn, baseYear, baseMonth, baseDay, hours;
    private static double fraction;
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
        fraction = 0;
        pending = false;
        nativeTurn = false;
        revision++;
    }

    /** Also call explicitly on same-date in-place loads. */
    public static void reset() {
        anchor();
        RTS.PAUSE = true;
        RTS.PAUSED_BY_NEXT_TURN = false;
        RTS.resetTime();
    }

    private static boolean inGame() {
        return CFG.game != null && CFG.gameAction != null && CFG.menuManager != null
                && CFG.menuManager.getInGameView();
    }

    public static boolean available() {
        return inGame() && RTS.isEnabled() && CFG.menuManager.getVisible_InGame()
                && CFG.gameAction.getActiveTurnState() == Game_Action$TurnStates.INPUT_ORDERS;
    }

    public static boolean paused() { return RTS.PAUSE || pending || !available(); }
    public static boolean busy() { return pending; }
    public static int speed() { return Math.max(1, Math.min(5, RTS.SPEED)); }
    public static long revision() { return revision; }
    public static int hour() { return hours % 24; }
    public static float hourFraction() { return (float) fraction; }
    public static float turnProgress() { return (float) ((hours + fraction) / 72.0); }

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
        if (updating || !syncState()) return false;
        RTS.PAUSE = !RTS.PAUSE;
        RTS.PAUSED_BY_NEXT_TURN = false;
        RTS.resetTime();
        revision++;
        return true;
    }

    public static boolean setSpeed(int value) {
        if (pending || !available()) return false;
        int next = Math.max(1, Math.min(5, value));
        if (RTS.SPEED == next) return false;
        RTS.SPEED = next;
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
        if (!inGame()) {
            if (game != null || action != null || pending || hours != 0) {
                reset();
                game = action = null;
            }
            return false;
        }
        if (game == null) anchor();
        else if (game != CFG.game || action != CFG.gameAction) reset();
        else if (changed()) {
            // The native AI can update the date and turn number in separate frames.
            if (!nativeTurn && !pending) reset();
            else if (available()) anchor();
        } else if (pending || (nativeTurn && available())) {
            deferTurn();
        }
        boolean ready = available();
        // A blocking dialog may hide the HUD while hour 72 awaits retry.
        if (!ready && !nativeTurn && hours != 72
                && (hours != 0 || fraction != 0 || pending || !RTS.PAUSE)) reset();
        return ready;
    }

    public static boolean update(float deltaSeconds) {
        if (updating || !syncState() || RTS.PAUSE || !(deltaSeconds > 0)) return false;
        if (hours == 72) {
            pending = true;
            return true;
        }
        updating = true;
        try {
            double remaining = fraction + Math.min(0.1, deltaSeconds) * (1 << (speed() - 1));
            fraction = 0;
            while (remaining >= 1.0 - 1e-9) {
                remaining -= 1;
                hours++;
                revision++;
                pending = hours == 72;
                if (step != null) step.onHour(hours);
                if (pending) return true;
                if (hours == 0 || RTS.PAUSE) return false;
            }
            fraction = Math.max(0, remaining);
            return false;
        } finally {
            updating = false;
        }
    }

    public static void onTurnRejected() {
        // LOAD_AI_RTO can accept the dispatch before TURN_ID advances.
        if (inGame() && CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS)
            afterDispatch();
        else deferTurn();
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

    /** Leave hour 72 intact so resume retries only the native dispatch. */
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
        if (pending && !updating) anchor();
    }
}

/** The native normal-rest rate already includes the supply adjustment. */
final class RestBridge43 {
    private RestBridge43() {}

    static double gain(DivisionModel$Division d, DivisionModel$Resources resources, double rate) {
        int country = resources instanceof DivisionRuntime$World ? ((DivisionRuntime$World) resources).c : 0;
        double cap = d.cap();
        return Recovery43.gain(rate, d.stability, cap,
                d.stability < cap * 0.25 && Recovery43.threatened(country, d.province),
                d.moving, 72.0);
    }
}
