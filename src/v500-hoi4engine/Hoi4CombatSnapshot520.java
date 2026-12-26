package age.of.civilizations2.jakowski.lukasz;

/** Outgoing hits. Use readSlot for a consistent view across writes. */
public final class Hoi4CombatSnapshot520 {
    private Hoi4CombatSnapshot520() {}

    private static final int CAP = 64;
    public static final int EXT_INT_LEN = 48;
    public static final int EXT_NAME_LEN = 6;
    public static final int EXT_MASK_PROGRESS = 1;
    public static final int EXT_MASK_WIDTH = 2;
    public static final int EXT_MASK_TACTICS = 4;
    public static final int EXT_MASK_SHIELD = 8;
    public static final int EXT_MASK_MODS = 16;
    public static final int EXT_MASK_DIVS = 32;
    private static final boolean[] extValid = new boolean[CAP];
    private static final int MAX_SLOTS = CAP;
    private static final int[] extSeq = new int[MAX_SLOTS];
    // Survives clear() so a delayed writer cannot reuse a token after a session restart.
    private static int extClock;
    private static final int[] extData = new int[CAP * EXT_INT_LEN];
    private static final String[] extNames = new String[CAP * EXT_NAME_LEN];
    private static final int[] provId = new int[CAP];
    private static final int[] atkCiv = new int[CAP];
    private static final int[] defCiv = new int[CAP];
    private static final int[] turn = new int[CAP];
    private static final int[] hour = new int[CAP];
    private static final long[] absHour = new long[CAP];
    private static final int[] dayStep = new int[CAP];
    private static final boolean[] hasAtkProvince = new boolean[CAP];
    private static final boolean[] hasDefProvince = new boolean[CAP];
    private static final int[] session = new int[CAP];
    private static final int[] terrainId = new int[CAP];
    private static final int[] fortLevel = new int[CAP];
    private static final int[] directions = new int[CAP];
    private static final boolean[] night = new boolean[CAP];
    private static final boolean[] encircled = new boolean[CAP];
    private static final double[] terrainAtkMult = new double[CAP];
    private static final double[] terrainDefMult = new double[CAP];
    private static final double[] fortMult = new double[CAP];
    private static final double[] nightMult = new double[CAP];
    private static final double[] atkProvMult = new double[CAP];
    private static final double[] defProvMult = new double[CAP];
    private static final double[] atkFinalMult = new double[CAP];
    private static final double[] defFinalMult = new double[CAP];
    private static final boolean[] hasAtkFinal = new boolean[CAP];
    private static final boolean[] hasDefFinal = new boolean[CAP];
    private static final long[] seq = new long[CAP];
    private static long sequence;
    private static int lastTurn, lastSession;
    private static long lastAbsHour;

    static {
        clear();
    }

    private static void advanceExtended(int slot) {
        extValid[slot] = false;
        if (++extClock == 0) ++extClock;
        extSeq[slot] = extClock;
    }

    private static void clearExtended(int slot) {
        advanceExtended(slot);
        int base = slot * EXT_INT_LEN;
        int first = slot * EXT_NAME_LEN;
        java.util.Arrays.fill(extData, base, base + EXT_INT_LEN, 0);
        java.util.Arrays.fill(extNames, first, first + EXT_NAME_LEN, null);
    }

    public static synchronized void clear() {
        java.util.Arrays.fill(provId, -1);
        java.util.Arrays.fill(extValid, false);
        java.util.Arrays.fill(extSeq, 0);
        java.util.Arrays.fill(extData, 0);
        java.util.Arrays.fill(extNames, null);
        sequence = 0;
        lastTurn = lastSession = -1;
        lastAbsHour = -1;
    }

    public static long resolveAbsHour(int turn, int hour) {
        return resolveAbsHour(turn, hour, HourlyWarfare399s60.currentSessionId());
    }

    public static synchronized void noteClockHour(int turn, int hour, int generation) {
        advanceClock(turn, hour, generation);
    }

    public static synchronized long resolveAbsHour(int turn, int hour, int generation) {
        if (turn < 0 || hour < 0 || hour >= 24 || generation < 0
                || (lastSession >= 0 && generation != lastSession)) return -1L;
        long start = (long) turn * 24L;
        long base = start + hour;
        // pending can clear before the calendar advances.
        if (hour == 0 && (Clock399s43.busy() || (lastTurn == turn && lastAbsHour > start))) {
            base = start + 24L;
        }
        return base;
    }

    // Explicit generations are monotonic between resets. Readers never adopt a generation.
    private static long advanceClock(int turn, int hour, int generation) {
        if (turn < 0 || hour < 0 || hour >= 24 || generation < 0 || generation < lastSession) return -1L;
        if (generation != lastSession) {
            lastSession = generation;
            lastTurn = -1;
            lastAbsHour = -1L;
        }
        long base = resolveAbsHour(turn, hour, generation);
        if (base > lastAbsHour) {
            lastTurn = turn;
            lastAbsHour = base;
        }
        return base;
    }

    // Only a clock notification can establish midnight after a nonzero hour.
    private static boolean lateMidnight(int t, int h, int generation) {
        long start = (long) t * 24L;
        return h == 0 && generation == lastSession && t == lastTurn
                && lastAbsHour > start && lastAbsHour < start + 24L;
    }

    private static boolean stale(int i, int id, long now, int generation, int step) {
        // Unknown step (-1) ranks below every valid step for this province and hour.
        return session[i] == generation && (now < absHour[i]
                || (provId[i] == id && now == absHour[i] && step < dayStep[i]));
    }

    private static boolean validStep(int step) {
        return step == -1 || (step >= 1 && step <= 3);
    }

    private static boolean validMultiplier(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value) && value > 0.0;
    }

    private static boolean validKey(int id, int attacker, int defender, int t, int h) {
        return id > 0 && attacker > 0 && defender > 0 && attacker != defender
                && t >= 0 && h >= 0 && h < 24;
    }

    private static boolean matches(int i, int attacker, int defender, long now, int generation, int step) {
        return atkCiv[i] == attacker && defCiv[i] == defender && absHour[i] == now
                && session[i] == generation && dayStep[i] == step;
    }

    static synchronized void invalidateSide(int id, int attacker, int defender, int t, int h,
            int generation, boolean forAttacker, int step) {
        if (!validStep(step) || !validKey(id, attacker, defender, t, h)) return;
        if (lateMidnight(t, h, generation)) return;
        long now = resolveAbsHour(t, h, generation);
        if (now < 0) return;
        for (int i = 0; i < CAP; i++) {
            if (provId[i] != id) continue;
            if (stale(i, id, now, generation, step)) return;
            clearExtended(i);
            if (!matches(i, attacker, defender, now, generation, step)
                    || !(forAttacker ? hasDefProvince[i] : hasAtkProvince[i])) {
                // Keep the newest step as a tombstone for late writes to this province.
                session[i] = generation;
                absHour[i] = now;
                dayStep[i] = step;
                hasAtkProvince[i] = hasDefProvince[i] = false;
                hasAtkFinal[i] = hasDefFinal[i] = false;
            } else if (forAttacker) {
                hasAtkProvince[i] = hasAtkFinal[i] = false;
                terrainAtkMult[i] = fortMult[i] = nightMult[i] = atkProvMult[i] = atkFinalMult[i] = 1.0;
            } else {
                hasDefProvince[i] = hasDefFinal[i] = false;
                terrainDefMult[i] = defProvMult[i] = defFinalMult[i] = 1.0;
            }
            return;
        }
    }

    private static int acquire(int id, int attacker, int defender, int t, int h, int generation, int step) {
        if (!validKey(id, attacker, defender, t, h)) return -1;
        if (lateMidnight(t, h, generation)) return -1;
        long now = advanceClock(t, h, generation);
        if (now < 0) return -1;
        int slot = 0;
        for (int i = 0; i < CAP; i++) {
            if (provId[i] == id) {
                if (valid(i) && matches(i, attacker, defender, now, generation, step)) return i;
                slot = i;
                break;
            }
            // A free slot may precede an existing entry for this province.
            if (provId[slot] >= 0 && (provId[i] < 0 || seq[i] < seq[slot])) slot = i;
        }
        if (provId[slot] >= 0 && stale(slot, id, now, generation, step)) return -1;
        clearExtended(slot);
        provId[slot] = -1;
        absHour[slot] = now;
        dayStep[slot] = step;
        hasAtkProvince[slot] = hasDefProvince[slot] = false;
        atkCiv[slot] = attacker;
        defCiv[slot] = defender;
        turn[slot] = t;
        hour[slot] = h;
        session[slot] = generation;
        terrainId[slot] = -1;
        fortLevel[slot] = 0;
        directions[slot] = 1;
        night[slot] = encircled[slot] = false;
        terrainAtkMult[slot] = terrainDefMult[slot] = 1.0;
        fortMult[slot] = nightMult[slot] = 1.0;
        atkProvMult[slot] = defProvMult[slot] = 1.0;
        atkFinalMult[slot] = defFinalMult[slot] = 1.0;
        hasAtkFinal[slot] = hasDefFinal[slot] = false;
        return slot;
    }

    public static synchronized void recordProvinceEval(int id, int attacker, int defender, int t, int h,
            int generation, int terrain, int fort, int axes, boolean atNight, boolean surrounded,
            double terrainMult, double fortFactor, double nightFactor, double provMult,
            boolean forAttacker) {
        recordProvinceEval(id, attacker, defender, t, h, generation, terrain, fort, axes, atNight, surrounded,
                terrainMult, fortFactor, nightFactor, provMult, forAttacker, -1);
    }

    public static synchronized void recordProvinceEval(int id, int attacker, int defender, int t, int h,
            int generation, int terrain, int fort, int axes, boolean atNight, boolean surrounded,
            double terrainMult, double fortFactor, double nightFactor, double provMult,
            boolean forAttacker, int step) {
        if (!validStep(step) || !validMultiplier(terrainMult) || !validMultiplier(fortFactor)
                || !validMultiplier(nightFactor) || !validMultiplier(provMult)) return;
        int i = acquire(id, attacker, defender, t, h, generation, step);
        if (i < 0) return;
        terrainId[i] = terrain;
        fortLevel[i] = fort;
        directions[i] = axes;
        night[i] = atNight;
        encircled[i] = surrounded;
        if (forAttacker) {
            hasAtkProvince[i] = true;
            hasAtkFinal[i] = false;
            atkFinalMult[i] = 1.0;
            terrainAtkMult[i] = terrainMult;
            fortMult[i] = fortFactor;
            nightMult[i] = nightFactor;
            atkProvMult[i] = provMult;
        } else {
            hasDefProvince[i] = true;
            hasDefFinal[i] = false;
            defFinalMult[i] = 1.0;
            terrainDefMult[i] = terrainMult;
            defProvMult[i] = provMult;
        }
        seq[i] = ++sequence;
        advanceExtended(i);
        provId[i] = id;
    }

    public static synchronized void recordFinalEval(int id, int attacker, int defender, int t, int h,
            int generation, double finalMult, boolean forAttacker) {
        recordFinalEval(id, attacker, defender, t, h, generation, finalMult, forAttacker, -1);
    }

    public static synchronized void recordFinalEval(int id, int attacker, int defender, int t, int h,
            int generation, double finalMult, boolean forAttacker, int step) {
        if (!validStep(step) || !validMultiplier(finalMult) || !validKey(id, attacker, defender, t, h)) return;
        if (lateMidnight(t, h, generation)) return;
        long now = resolveAbsHour(t, h, generation);
        int i = findSlotRaw(id, t, h, generation);
        if (i < 0 || !matches(i, attacker, defender, now, generation, step)) return;
        if (forAttacker ? !hasAtkProvince[i] || hasAtkFinal[i] : !hasDefProvince[i] || hasDefFinal[i]) return;
        seq[i] = ++sequence;
        advanceExtended(i);
        if (forAttacker) {
            atkFinalMult[i] = finalMult;
            hasAtkFinal[i] = true;
        } else {
            defFinalMult[i] = finalMult;
            hasDefFinal[i] = true;
        }
    }

    private static boolean fresh(int i, long now, int currentSession) {
        if (!valid(i) || session[i] != currentSession) return false;
        long age = now - absHour[i];
        return age >= 0 && age <= 24;
    }

    public static synchronized int findSlotRaw(int id, int currentTurn, int currentHour, int currentSession) {
        if (currentSession != lastSession || currentTurn < 0 || currentHour < 0 || currentHour >= 24) return -1;
        long now = resolveAbsHour(currentTurn, currentHour, currentSession);
        for (int i = 0; i < CAP; i++) {
            if (provId[i] == id) return fresh(i, now, currentSession) ? i : -1;
        }
        return -1;
    }

    public static synchronized int findSlot(int id, int currentTurn, int currentHour, int currentSession) {
        int i = findSlotRaw(id, currentTurn, currentHour, currentSession);
        if (i < 0) return -1;
        try {
            Game game = CFG.game;
            if (game == null) return -1;
            int count = game.getCivsSize();
            return atkCiv[i] < count && defCiv[i] < count
                    && game.getCivsAtWar(defCiv[i], atkCiv[i]) ? i : -1;
        } catch (RuntimeException | LinkageError unavailable) {
            return -1;
        }
    }

    /** Diagnostic lookup independent of the live diplomacy state. */
    public static synchronized int findLatestActiveSlot(int currentTurn, int currentHour, int currentSession) {
        if (currentSession != lastSession || currentTurn < 0 || currentHour < 0 || currentHour >= 24) return -1;
        long now = resolveAbsHour(currentTurn, currentHour, currentSession);
        int latest = -1;
        for (int i = 0; i < CAP; i++) {
            if ((latest < 0 || seq[i] > seq[latest]) && fresh(i, now, currentSession)) {
                latest = i;
            }
        }
        return latest;
    }

    private static boolean valid(int i) {
        return i >= 0 && i < CAP && provId[i] >= 0 && session[i] == lastSession
                && (hasAtkProvince[i] || hasDefProvince[i]);
    }

    /**
     * Ints: attacker, defender, turn, hour, terrain, fort, directions, flags.
     * Flags: night 1, encircled 2, attack/defense final 4/8, province 16/32.
     * Doubles: terrain attack/defense, fort, night, province pair, final pair.
     * Buffers are unchanged on failure and must belong to the reader.
     */
    public static synchronized boolean readSlot(int provId, int curTurn, int curHour, int curSession,
            int[] outInt, double[] outDbl) {
        if (outInt == null || outInt.length < 8 || outDbl == null || outDbl.length < 8) return false;
        int i = findSlot(provId, curTurn, curHour, curSession);
        if (i < 0) return false;
        outInt[0] = atkCiv[i];
        outInt[1] = defCiv[i];
        outInt[2] = turn[i];
        outInt[3] = hour[i];
        outInt[4] = terrainId[i];
        outInt[5] = fortLevel[i];
        outInt[6] = directions[i];
        outInt[7] = (night[i] ? 1 : 0) | (encircled[i] ? 2 : 0)
                | (hasAtkFinal[i] ? 4 : 0) | (hasDefFinal[i] ? 8 : 0)
                | (hasAtkProvince[i] ? 16 : 0) | (hasDefProvince[i] ? 32 : 0);
        outDbl[0] = terrainAtkMult[i];
        outDbl[1] = terrainDefMult[i];
        outDbl[2] = fortMult[i];
        outDbl[3] = nightMult[i];
        outDbl[4] = atkProvMult[i];
        outDbl[5] = defProvMult[i];
        outDbl[6] = atkFinalMult[i];
        outDbl[7] = defFinalMult[i];
        return true;
    }

    private static int matchingSlot538(int id, int attacker, int defender, int t, int h, int generation) {
        if (!validKey(id, attacker, defender, t, h) || lateMidnight(t, h, generation)) return -1;
        int i = findSlotRaw(id, t, h, generation);
        return i >= 0 && atkCiv[i] == attacker && defCiv[i] == defender
                && absHour[i] == resolveAbsHour(t, h, generation) ? i : -1;
    }

    public static synchronized long currentSeq538(int id, int attacker, int defender, int turn,
            int hour, int generation) {
        int i = matchingSlot538(id, attacker, defender, turn, hour, generation);
        // The full-key caller requires a positive long even when the sign bit is set.
        return i < 0 ? 0L : (extSeq[i] & 0xffffffffL);
    }

    private static int provinceSlot538(int id) {
        for (int i = 0; i < CAP; i++) {
            if (provId[i] == id && valid(i)) return i;
        }
        return -1;
    }

    public static synchronized int currentSeq538(int provId) {
        int i = provinceSlot538(provId);
        return i < 0 ? 0 : extSeq[i];
    }

    public static synchronized boolean recordExtended538(int provId, int expectedSeq,
            int[] ints48, String[] names6) {
        return storeExtended538(provinceSlot538(provId), expectedSeq, ints48, names6);
    }

    /**
     * 0..2 progress and source, 3..11 widths, counts and reinforcement,
     * 12..17 tactics and shields, 18..26 signed modifiers, 27..29 row counts and mask.
     * 30..47 are organization, HP and armor triples in name order (attack 0..2, defense 3..5).
     */
    public static synchronized boolean recordExtended538(int id, int attacker, int defender, int turn,
            int hour, int generation, long expectedSeq, int[] data, String[] names) {
        if (expectedSeq <= 0L || expectedSeq > 0xffffffffL) return false;
        int i = matchingSlot538(id, attacker, defender, turn, hour, generation);
        return storeExtended538(i, (int) expectedSeq, data, names);
    }

    private static boolean storeExtended538(int i, int expectedSeq, int[] data, String[] names) {
        if (!valid(i) || expectedSeq == 0 || expectedSeq != extSeq[i]
                || data == null || data.length < EXT_INT_LEN
                || names == null || names.length < EXT_NAME_LEN) return false;
        System.arraycopy(data, 0, extData, i * EXT_INT_LEN, EXT_INT_LEN);
        System.arraycopy(names, 0, extNames, i * EXT_NAME_LEN, EXT_NAME_LEN);
        extValid[i] = true;
        return true;
    }

    public static synchronized boolean readBattle538(int id, int turn, int hour, int generation,
            int[] legacyInts, double[] legacyMults, int[] extendedInts, String[] names) {
        boolean found = readSlot(id, turn, hour, generation, legacyInts, legacyMults);
        int i = found ? provinceSlot538(id) : -1;
        boolean copy = i >= 0 && extValid[i]
                && extendedInts != null && extendedInts.length >= EXT_INT_LEN
                && names != null && names.length >= EXT_NAME_LEN;
        if (copy) {
            System.arraycopy(extNames, i * EXT_NAME_LEN, names, 0, EXT_NAME_LEN);
            System.arraycopy(extData, i * EXT_INT_LEN, extendedInts, 0, EXT_INT_LEN);
        } else {
            if (extendedInts != null) java.util.Arrays.fill(extendedInts, 0);
            if (names != null) java.util.Arrays.fill(names, null);
        }
        return found;
    }

    public static synchronized int getProvId(int i) { return valid(i) ? provId[i] : -1; }
    public static synchronized int getAtkCiv(int i) { return valid(i) ? atkCiv[i] : 0; }
    public static synchronized int getDefCiv(int i) { return valid(i) ? defCiv[i] : 0; }
    public static synchronized int getTurn(int i) { return valid(i) ? turn[i] : -1; }
    public static synchronized int getHour(int i) { return valid(i) ? hour[i] : -1; }
    public static synchronized int getTerrainId(int i) { return valid(i) ? terrainId[i] : -1; }
    public static synchronized int getFortLevel(int i) { return valid(i) ? fortLevel[i] : 0; }
    public static synchronized int getDirections(int i) { return valid(i) ? directions[i] : 1; }
    public static synchronized boolean isNight(int i) { return valid(i) && night[i]; }
    public static synchronized boolean isEncircled(int i) { return valid(i) && encircled[i]; }
    public static synchronized double getTerrainAtkMult(int i) { return valid(i) ? terrainAtkMult[i] : 1.0; }
    public static synchronized double getTerrainDefMult(int i) { return valid(i) ? terrainDefMult[i] : 1.0; }
    public static synchronized double getFortMult(int i) { return valid(i) ? fortMult[i] : 1.0; }
    public static synchronized double getNightMult(int i) { return valid(i) ? nightMult[i] : 1.0; }
    public static synchronized double getAtkProvMult(int i) { return valid(i) ? atkProvMult[i] : 1.0; }
    public static synchronized double getDefProvMult(int i) { return valid(i) ? defProvMult[i] : 1.0; }
    public static synchronized double getAtkFinalMult(int i) { return valid(i) ? atkFinalMult[i] : 1.0; }
    public static synchronized double getDefFinalMult(int i) { return valid(i) ? defFinalMult[i] : 1.0; }
    public static synchronized boolean hasAtkFinal(int i) { return valid(i) && hasAtkFinal[i]; }
    public static synchronized boolean hasDefFinal(int i) { return valid(i) && hasDefFinal[i]; }
}
