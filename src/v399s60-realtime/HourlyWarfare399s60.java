package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

/** Main-thread phase ledger. Native march and combat hooks consume the phases. */
public final class HourlyWarfare399s60 {
    private HourlyWarfare399s60() {}

    private static final int HOURS = 24;
    private static volatile int lastSessionGen = -1;
    private static volatile int sessionId;
    private static volatile Object sessionGame, sessionMap;
    private static int lastTurnId = -1;
    private static int hourlyMarchTurn = -1;
    private static int hourlyMarchMask;
    private static int lastHour = -1;
    private static int[] combatSettledTurn = new int[0];
    private static int activeCombatShard = -1;
    private static int hourMask;

    // Zero means unused. Store each signed key as an unsigned long plus one.
    private static long[] keys = new long[4096];
    private static double[] fractions = new double[keys.length];
    private static int size;

    // Track consecutive display sessions without consuming ensureSession's reset.
    private static Object observedGame, observedMap;
    private static int observedId, observedClock, displayGeneration;

    public static synchronized int currentSessionId() {
        int id = sessionId;
        int clock = Clock399s43.sessionGeneration();
        if (observedGame != CFG.game || observedMap != CFG.map || observedId != id || observedClock != clock) {
            observedGame = CFG.game;
            observedMap = CFG.map;
            observedId = id;
            observedClock = clock;
            displayGeneration++;
        }
        return displayGeneration;
    }

    public static void resetSession() {
        Hoi4HourlyMarch506.resetSession();
        Hoi4CombatTick500.resetSession();
        // Also clears Hoi4CombatSnapshot520 through the land battle cache.
        Hoi4LandBattle500.resetSession();
        sessionGame = CFG.game;
        sessionMap = CFG.map;
        sessionId++;
        lastSessionGen = -1;
        beginTurn(-1);
        activeCombatShard = -1;
        Arrays.fill(combatSettledTurn, -1);
        Arrays.fill(keys, 0L);
        Arrays.fill(fractions, 0.0);
        size = 0;
    }

    private static void beginTurn(int turnId) {
        lastTurnId = turnId;
        hourlyMarchTurn = -1;
        hourlyMarchMask = 0;
        lastHour = -1;
        hourMask = 0;
    }

    private static void ensureSession() {
        int generation = Clock399s43.sessionGeneration();
        if (generation != lastSessionGen) {
            resetSession();
            lastSessionGen = generation;
        } else if (sessionGame != CFG.game || sessionMap != CFG.map) {
            // The clock alone owns ledger resets. Retire only display data here.
            try {
                Hoi4CombatSnapshot520.clear();
            } catch (RuntimeException | LinkageError ignored) {}
            sessionGame = CFG.game;
            sessionMap = CFG.map;
            sessionId++;
        }
    }

    /** Hour keys are zero-based, including midnight. */
    public static void onHourTick(int turnId, int hour) {
        if (turnId < 0 || hour < 0 || hour >= HOURS) return;
        try {
            ensureSession();
            if (turnId < lastTurnId) return;
            if (turnId != lastTurnId) beginTurn(turnId);
            try {
                Hoi4CombatSnapshot520.noteClockHour(turnId, hour, currentSessionId());
            } catch (RuntimeException | LinkageError ignored) {}
            int bit = 1 << hour;
            if (hour == lastHour || (hourMask & bit) != 0) return;
            hourMask |= bit;
            lastHour = hour;
            try {
                if (Hoi4HourlyMarch506.onHourChecked(turnId, hour)) {
                    hourlyMarchTurn = turnId;
                    hourlyMarchMask |= (1 << hour);
                }
            } catch (RuntimeException | LinkageError failure) {
                // Keep combat independent of march settlement failures.
            }
            activeCombatShard = hour;
            try {
                invokeDivisionCombatAdvance();
            } finally {
                activeCombatShard = -1;
            }
        } catch (RuntimeException | LinkageError failure) {
            // Preserve completed provinces for midnight deduplication.
        }
    }

    public static void dispatchMarchNow(int civId, int turnId) {
        invokeSettleMarch(civId, turnId);
    }

    // Replaced by build_v399s61.py after Java compilation.
    private static void invokeSettleMarch(int civId, int turnId) {}
    private static void invokeDivisionCombatAdvance() {}

    public static int activeCombatShard() {
        ensureSession();
        return activeCombatShard;
    }

    public static boolean shouldResolveCombatProvince(int turnId, int provId) {
        ensureSession();
        if (provId < 0) return true;
        if (provId < combatSettledTurn.length && combatSettledTurn[provId] == turnId) return false;
        if (activeCombatShard >= 0 && (provId & 0x7fffffff) % 24 != activeCombatShard) return false;
        return true;
    }

    public static void markCombatProvinceResolved(int turnId, int provId) {
        if (provId < 0) return;
        ensureSession();
        int length = combatSettledTurn.length;
        if (provId >= length) {
            int capacity = Math.max(provId + 1, Math.max(64, length * 2));
            int[] expanded = Arrays.copyOf(combatSettledTurn, capacity);
            Arrays.fill(expanded, length, capacity, -1);
            combatSettledTurn = expanded;
        }
        combatSettledTurn[provId] = turnId;
    }

    /** Each eligible province receives the full native settlement. */
    public static int remainingCombatDays(int turnId) {
        ensureSession();
        return 1;
    }

    public static double scaleCombatHit(double dailyScale) {
        return dailyScale;
    }

    private static int owner(int provinceId) {
        if (CFG.game == null || provinceId < 0 || provinceId >= CFG.game.getProvincesSize()) return 0;
        Province p = CFG.game.getProvince(provinceId);
        return p == null ? 0 : p.getCivID();
    }

    public static double scaleCombatHitForHit(Daily398t$Hit hit, java.util.List forces,
            int dayStep, double damage) {
        ensureSession();
        double base = scaleCombatHit(damage);
        if (!(base > 0.0) || Double.isInfinite(base)) return 0.0;
        if (forces == null) return base;
        for (int i = 0; i < forces.size(); i++) {
            Object entry = forces.get(i);
            if (!(entry instanceof DivisionCombat$Force)) continue;
            DivisionCombat$Force f = (DivisionCombat$Force) entry;
            if (f.d == null) continue;
            // The list contains the targets, whereas the multiplier describes the shooter.
            boolean attackingTarget = f.d.moving && f.d.marchAttack && f.d.marchTarget > 0L;
            int battleProv = attackingTarget ? (int) f.d.marchTarget : f.d.province;
            int other = hit == null ? 0 : hit.other;
            int atkCiv = attackingTarget ? f.c : other;
            int defCiv = attackingTarget ? (other > 0 ? other : owner(battleProv)) : f.c;
            int hour = Clock399s43.hour();
            int turn = hit != null ? hit.turn : Game_Calendar.TURN_ID;
            if (turn >= 0 && dayStep >= 1 && dayStep <= 3 && hour >= 0 && hour < HOURS
                    && CFG.game != null && battleProv >= 0 && battleProv < CFG.game.getProvincesSize()) {
                long absoluteHour = turn * 72L + (dayStep - 1) * HOURS + hour;
                Hoi4CombatTick500.onHour(battleProv, absoluteHour);
            }
            boolean forAttacker = !attackingTarget;
            // A neutral fallback can skip the province callback entirely.
            try {
                Hoi4CombatSnapshot520.invalidateSide(battleProv, atkCiv, defCiv,
                        Game_Calendar.TURN_ID, hour, currentSessionId(), forAttacker, dayStep);
            } catch (RuntimeException | LinkageError ignored) {}
            double tactic = Hoi4LandBattle500.provinceCombatMultiplier(
                    battleProv, atkCiv, defCiv, hour, forAttacker, dayStep);
            double combined = Hoi4LandBattle500.combineWithDailyScale(1.0, tactic);
            try {
                Hoi4CombatSnapshot520.recordFinalEval(battleProv, atkCiv, defCiv,
                        Game_Calendar.TURN_ID, hour, currentSessionId(), combined, forAttacker, dayStep);
            } catch (RuntimeException | LinkageError ignored) {}
            double out = base * combined;
            if (Double.isNaN(out) || out <= 0.0) return 0.0;
            return Double.isInfinite(out) || out > 1.0e150 ? 1.0e150 : out;
        }
        return base;
    }

    public static double scaleCombatHitInProvince(int provinceId, double damage) {
        ensureSession();
        double base = scaleCombatHit(damage);
        if (base <= 0.0 || Double.isNaN(base) || Double.isInfinite(base)) return 0.0;
        if (provinceId <= 0 || CFG.game == null || provinceId >= CFG.game.getProvincesSize()) {
            return base;
        }
        Province p = CFG.game.getProvince(provinceId);
        int defCiv = p != null ? p.getCivID() : 0;
        int hour = Clock399s43.hour();
        double tactic = Hoi4LandBattle500.provinceCombatMultiplier(provinceId, 0, defCiv, hour, false);
        double combined = Hoi4LandBattle500.combineWithDailyScale(1.0, tactic);
        double out = base * combined;
        if (Double.isNaN(out) || out <= 0.0) return 0.0;
        return Double.isInfinite(out) || out > 1.0e150 ? 1.0e150 : out;
    }

    /** Pass the daily scale, before applying it to absolute damage. */
    public static double scaleCombatHitWithContext(double damage, int provinceId,
            int attackerCiv, int defenderCiv, boolean forAttacker) {
        double base = scaleCombatHit(damage);
        int shard = activeCombatShard();
        int hour = shard >= 0 ? shard : Clock399s43.hour();
        double tactic = Hoi4LandBattle500.provinceCombatMultiplier(
                provinceId, attackerCiv, defenderCiv, hour, forAttacker);
        return Hoi4LandBattle500.combineWithDailyScale(base, tactic);
    }

    public static boolean shouldSkipMidnightMarch(int turnId) {
        ensureSession();
        return turnId >= 0 && turnId == hourlyMarchTurn
                && (hourlyMarchMask & 0xFFFFFF) == 0xFFFFFF;
    }

    private static int slot(long id, long[] table) {
        int mask = table.length - 1;
        int hash = (int) id * 0x9e3779b9;
        int index = (hash ^ (hash >>> 16)) & mask;
        while (table[index] != 0L && table[index] != id) index = (index + 1) & mask;
        return index;
    }

    private static void grow() {
        long[] nextKeys = new long[keys.length * 2];
        double[] nextFractions = new double[nextKeys.length];
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] == 0L) continue;
            int index = slot(keys[i], nextKeys);
            nextKeys[index] = keys[i];
            nextFractions[index] = fractions[i];
        }
        keys = nextKeys;
        fractions = nextFractions;
    }

    public static int accumulateCasualty(int key, double exactLoss) {
        ensureSession();
        if (!(exactLoss > 0.0) || Double.isInfinite(exactLoss)) return 0;
        if (exactLoss >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        long id = (key & 0xffffffffL) + 1L;
        int index = slot(id, keys);
        if (keys[index] == 0L) {
            if (exactLoss == (int) exactLoss) return (int) exactLoss;
            if (size >= keys.length / 2) {
                grow();
                index = slot(id, keys);
            }
            keys[index] = id;
            size++;
        }
        long whole = (long) exactLoss;
        double fraction = fractions[index] + (exactLoss - whole);
        if (fraction >= 1.0) {
            whole++;
            fraction -= 1.0;
        }
        // Absorb division and addition roundoff at a 24-step integer boundary.
        if (1.0 - fraction <= HOURS * Math.ulp(Math.max(1.0, exactLoss))) {
            whole++;
            fraction = 0.0;
        }
        fractions[index] = fraction;
        return (int) Math.min(whole, Integer.MAX_VALUE);
    }
}
