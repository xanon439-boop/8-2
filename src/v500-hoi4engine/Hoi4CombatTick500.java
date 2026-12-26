package age.of.civilizations2.jakowski.lukasz;

public final class Hoi4CombatTick500 {
    private static boolean validNumber(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    private static boolean validNumber(float v) {
        return !Float.isNaN(v) && !Float.isInfinite(v);
    }

    private Hoi4CombatTick500() {}

    public static final int MAX_BATTLES = 256;
    private static final int[] provIds = new int[MAX_BATTLES];
    private static final float[] atkHpRem = new float[MAX_BATTLES];
    private static final float[] defHpRem = new float[MAX_BATTLES];
    private static final float[] atkOrgRem = new float[MAX_BATTLES];
    private static final float[] defOrgRem = new float[MAX_BATTLES];
    // Preserve rounding residuals in 24ths so integer daily totals never lose a point.
    private static final double[] atkCorrection = new double[MAX_BATTLES];
    private static final double[] defCorrection = new double[MAX_BATTLES];
    private static final double[] atkOrgCorrection = new double[MAX_BATTLES];
    private static final double[] defOrgCorrection = new double[MAX_BATTLES];
    private static final int[] battleHours = new int[MAX_BATTLES];
    private static final long[] lastAbsHour = new long[MAX_BATTLES];
    // Three native day records per province, separate from exchange slots and damage.
    private static long[] nativeDays = new long[0];
    private static int activeCount;
    private static boolean hasDailyClock;

    private static int find(int provinceId) {
        for (int i = 0; i < activeCount; i++) {
            if (provIds[i] == provinceId) return i;
        }
        return -1;
    }

    public static int registerOrFindBattle(int provinceId) {
        int slot = find(provinceId);
        if (slot >= 0) return slot;
        if (activeCount == MAX_BATTLES) return -1;
        provIds[activeCount] = provinceId;
        lastAbsHour[activeCount] = -1L;
        return activeCount++;
    }

    // A removal invalidates the old index of the last battle.
    public static synchronized void clearBattle(int provinceId) {
        for (int i = 0; i < TACTIC_SLOTS; i++) {
            if (tProv[i] == provinceId) clearTactic538(i);
            if (wipeProv538[i] == provinceId) clearWipe538(i);
        }
        if (provinceId >= 0 && provinceId < nativeDays.length / 3) {
            java.util.Arrays.fill(nativeDays, provinceId * 3, provinceId * 3 + 3, 0L);
        }
        int i = find(provinceId);
        if (i < 0) return;
        int end = --activeCount;
        if (i != end) {
            provIds[i] = provIds[end];
            atkHpRem[i] = atkHpRem[end];
            defHpRem[i] = defHpRem[end];
            atkOrgRem[i] = atkOrgRem[end];
            defOrgRem[i] = defOrgRem[end];
            atkCorrection[i] = atkCorrection[end];
            defCorrection[i] = defCorrection[end];
            atkOrgCorrection[i] = atkOrgCorrection[end];
            defOrgCorrection[i] = defOrgCorrection[end];
            battleHours[i] = battleHours[end];
            lastAbsHour[i] = lastAbsHour[end];
        }
        clearSlot(end);
    }

    private static void clearSlot(int i) {
        provIds[i] = battleHours[i] = 0;
        lastAbsHour[i] = 0L;
        atkHpRem[i] = defHpRem[i] = atkOrgRem[i] = defOrgRem[i] = 0.0f;
        atkOrgCorrection[i] = defOrgCorrection[i] = 0.0;
        atkCorrection[i] = defCorrection[i] = 0.0;
    }

    public static void resetSession() {
        hasDailyClock = false;
        java.util.Arrays.fill(nativeDays, 0L);
        activeCount = 0;
        for (int i = 0; i < MAX_BATTLES; i++) clearSlot(i);
        resetTactics538();
    }

    public static int stepHourlyIntegerLoss(int slot, boolean isDefender, float dailyLoss) {
        return stepHourlyStrengthLoss(slot, !isDefender, dailyLoss);
    }

    public static float stepHourlyOrgLoss(float dailyOrgLoss) {
        return validNumber(dailyOrgLoss) && dailyOrgLoss > 0.0f ? dailyOrgLoss / 24.0f : 0.0f;
    }

    public static int stepHourlyStrengthLoss(int slot, boolean isAttacker, double dailyLoss) {
        return accumulate(slot, isAttacker, dailyLoss, false, false);
    }

    public static int stepHourlyOrgLoss(int slot, boolean isAttacker, double dailyLoss) {
        return accumulate(slot, isAttacker, dailyLoss, true, false);
    }

    public static int stepHourlyDirectStrengthLoss(int slot, boolean isAttacker, double hourlyLoss) {
        return accumulate(slot, isAttacker, hourlyLoss, false, true);
    }

    public static int stepHourlyDirectOrgLoss(int slot, boolean isAttacker, double hourlyLoss) {
        return accumulate(slot, isAttacker, hourlyLoss, true, true);
    }

    private static int accumulate(int slot, boolean attacker, double loss, boolean org, boolean direct) {
        if (slot < 0 || slot >= activeCount || !validNumber(loss) || loss <= 0.0) return 0;
        if (loss >= Integer.MAX_VALUE * (direct ? 1.0 : 24.0)) return Integer.MAX_VALUE;
        float[] rem = org ? (attacker ? atkOrgRem : defOrgRem) : (attacker ? atkHpRem : defHpRem);
        double[] correction = org ? (attacker ? atkOrgCorrection : defOrgCorrection)
                : (attacker ? atkCorrection : defCorrection);
        double units = direct ? 1.0 : 24.0;
        double scaled = loss + (rem[slot] * units + (direct ? correction[slot] * (1.0 / 24.0) : correction[slot]));
        int whole = (int) (direct ? scaled : scaled / 24.0);
        double rest = scaled - whole * units;
        double fraction = direct ? rest : rest / 24.0;
        rem[slot] = (float) fraction;
        correction[slot] = direct ? (fraction - rem[slot]) * 24.0 : rest - rem[slot] * 24.0;
        return whole;
    }

    public static void computeHourlyExchange(int slot, int turnId, int hour,
            float atkSoft, float atkHard, float atkBreakthrough, float atkHardness,
            float atkArmor, float atkPiercing, float defSoft, float defHard,
            float defDefense, float defHardness, float defArmor, float defPiercing,
            float atkMult, float defMult, float[] outResult) {
        stepHourlyCombatExchange(slot, turnId, hour, atkSoft, atkHard, atkBreakthrough, atkHardness,
                atkArmor, atkPiercing, defSoft, defHard, defDefense, defHardness, defArmor,
                defPiercing, atkMult, defMult, outResult);
    }

    public static boolean stepHourlyCombatExchange(int slot, int turnId, int hour,
            float atkSoft, float atkHard, float atkBreakthrough, float atkHardness,
            float atkArmor, float atkPiercing, float defSoft, float defHard,
            float defDefense, float defHardness, float defArmor, float defPiercing,
            float atkMult, float defMult, float[] outResult) {
        long absoluteHour = slot >= 0 && slot < activeCount && turnId >= 0 && hour >= 0 && hour < 24
                ? legacyAbsoluteHour(slot, turnId, hour) : -1L;
        return stepHourlyCombatExchange(slot, absoluteHour, atkSoft, atkHard, atkBreakthrough,
                atkHardness, atkArmor, atkPiercing, defSoft, defHard, defDefense, defHardness,
                defArmor, defPiercing, atkMult, defMult, outResult);
    }

    // Callers without native hits can supply the same timestamp as the full exchange.
    public static boolean stepHourlyCombatExchange(int slot, long absoluteHour,
            float atkSoft, float atkHard, float atkBreakthrough, float atkHardness,
            float atkArmor, float atkPiercing, float defSoft, float defHard,
            float defDefense, float defHardness, float defArmor, float defPiercing,
            float atkMult, float defMult, float[] outResult) {
        if (outResult == null || outResult.length < 4) return false;
        outResult[0] = outResult[1] = outResult[2] = outResult[3] = 0.0f;
        if (slot < 0 || slot >= activeCount || absoluteHour <= lastAbsHour[slot]) return false;

        double forward = modifiedHits(atkSoft, atkHard, defHardness, atkMult, defDefense, defMult);
        double counter = modifiedHits(defSoft, defHard, atkHardness, defMult, atkBreakthrough, atkMult);
        boolean a = atkArmor > defPiercing;
        boolean d = defArmor > atkPiercing;
        // v400 damage is already hourly. Keep fractional damage for the caller.
        outResult[0] = clampDamage(Hoi4CombatMath400.hourlyStrDamage(forward, d));
        outResult[1] = clampDamage(Hoi4CombatMath400.hourlyOrgDamage(forward, a, d));
        outResult[2] = clampDamage(Hoi4CombatMath400.hourlyStrDamage(counter, a));
        outResult[3] = clampDamage(Hoi4CombatMath400.hourlyOrgDamage(counter, d, a));
        lastAbsHour[slot] = absoluteHour;
        return true;
    }

    private static long legacyAbsoluteHour(int slot, int turnId, int hour) {
        long start = (long) turnId * 72L;
        int province = provIds[slot];
        long previous = lastAbsHour[slot];
        // Native hits carry the exact day even when a whole day of callbacks was skipped.
        if (province >= 0 && province < nativeDays.length / 3) {
            for (int day = 2; day >= 0; day--) {
                if ((nativeDays[province * 3 + day] >>> 24) == (long) turnId + 1L) {
                    // The exchange guard rejects stale dates without trying another day.
                    return start + day * 24L + hour;
                }
            }
        }
        // The scheduler advances turnId daily. Only standalone calls lack that clock.
        if (hasDailyClock || previous < start || previous >= start + 72L) return start + hour;
        long candidate = start + (previous - start) / 24L * 24L + hour;
        if (previous % 24L == 23L && hour == 0 && candidate + 24L < start + 72L) candidate += 24L;
        return candidate;
    }

    private static double positive(double value) {
        return validNumber(value) && value > 0.0 ? value : 0.0;
    }

    private static double satMul(double a, double b) {
        if (positive(a) == 0.0 || positive(b) == 0.0) return 0.0;
        return Math.min(1e150, a * b);
    }

    private static double modifiedHits(double soft, double hard, double targetHardness,
            double modifier, double protection, double targetModifier) {
        double h = Math.min(1.0, positive(targetHardness));
        double attack = satMul(satMul(soft, 1.0 - h) + satMul(hard, h), modifier);
        return Hoi4CombatMath400.effectiveHits(attack, satMul(protection, targetModifier));
    }

    private static void writeLosses(double hits, double armor, double piercing,
            double targetArmor, double targetPiercing, double str, double maxStr,
            double org, double cap, double[] out, int offset) {
        double strLoss = Hoi4CombatMath400.hourlyStrDamage(hits, false)
                * Hoi4CombatMath400.hourlyArmorStrMultiplier(targetArmor, piercing);
        double orgLoss = Hoi4CombatMath400.hourlyOrgDamage(hits, false, false)
                * Hoi4CombatMath400.hourlyArmorOrgMultiplier(armor, targetPiercing, targetArmor, piercing);
        out[offset] = Hoi4CombatMath400.clampHourlyStrLoss(strLoss, str, maxStr);
        out[offset + 1] = Hoi4CombatMath400.clampHourlyOrgLoss(orgLoss, org, cap);
    }

    /** battleId is the stable key passed to clearBattle, not the movable slot index. */
    public static boolean stepFullHourlyCombatExchange(int battleId, long absoluteHour,
            double atkSoft, double atkHard, double atkBreakthrough, double atkArmor,
            double atkPiercing, double atkHardness, double atkMod, double atkStr,
            double atkMaxStr, double atkOrg, double atkOrgCap,
            double defSoft, double defHard, double defDefense, double defArmor,
            double defPiercing, double defHardness, double defMod, double defStr,
            double defMaxStr, double defOrg, double defOrgCap, double[] out4) {
        if (out4 == null || out4.length < 4) return false;
        out4[0] = out4[1] = out4[2] = out4[3] = 0.0;
        if (battleId < 0 || absoluteHour < 0L) return false;
        int slot = registerOrFindBattle(battleId);
        if (slot < 0 || absoluteHour <= lastAbsHour[slot]) return false;
        double forward = modifiedHits(atkSoft, atkHard, defHardness, atkMod, defDefense, defMod);
        double counter = modifiedHits(defSoft, defHard, atkHardness, defMod, atkBreakthrough, atkMod);
        writeLosses(forward, atkArmor, atkPiercing, defArmor, defPiercing,
                defStr, defMaxStr, defOrg, defOrgCap, out4, 0);
        writeLosses(counter, defArmor, defPiercing, atkArmor, atkPiercing,
                atkStr, atkMaxStr, atkOrg, atkOrgCap, out4, 2);
        lastAbsHour[slot] = absoluteHour;
        return true;
    }

    public static boolean rollHourlyReinforce(long seed, double chance) {
        if (!validNumber(chance) || chance <= 0.0) return false;
        if (chance >= 1.0) return true;
        long z = seed + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return (z >>> 11) * 0x1.0p-53 < chance;
    }

    private static float clampDamage(double v) {
        return validNumber(v) ? (float) Math.min(v, 1e9) : 0f;
    }

    // Each day packs a one-based turn and a 24-bit hour mask. Repeated hits only set the same bit.
    public static void onHour(int provinceId, long absoluteHour) {
        if (provinceId < 0 || provinceId >= Integer.MAX_VALUE / 3 || absoluteHour < 0L) return;
        long turn = absoluteHour / 72L + 1L;
        if (turn > (long) Integer.MAX_VALUE + 1L) return;
        int index = provinceId * 3 + (int) (absoluteHour / 24L % 3L);
        if (index >= nativeDays.length) {
            int capacity = Math.max(provinceId * 3 + 3, Math.max(192, nativeDays.length * 2));
            nativeDays = java.util.Arrays.copyOf(nativeDays, capacity);
        }
        long prior = nativeDays[index];
        if ((prior >>> 24) > turn) return;
        if ((prior >>> 24) != turn) prior = turn << 24;
        nativeDays[index] = prior | (1L << (int) (absoluteHour % 24L));
    }

    public static void onHour(int turnId, int hour) {
        if (hour < 0 || hour >= 24) return;
        if (turnId >= 0) hasDailyClock = true;
        for (int i = 0; i < activeCount; i++) battleHours[i]++;
    }

    // Independent of the compacting legacy battle table. Zero hours marks an unused slot.
    private static final int TACTIC_SLOTS = MAX_BATTLES;
    private static final int[] tProv = new int[TACTIC_SLOTS];
    private static final int[] tAtkCiv = new int[TACTIC_SLOTS];
    private static final int[] tDefCiv = new int[TACTIC_SLOTS];
    private static final long[] tStartAbsHour = new long[TACTIC_SLOTS];
    private static final long[] tLastCycle = new long[TACTIC_SLOTS];
    private static final int[] tAtkTactic = new int[TACTIC_SLOTS];
    private static final int[] tDefTactic = new int[TACTIC_SLOTS];
    private static final int[] tCounteredSide = new int[TACTIC_SLOTS];
    private static final int[] tHoursLeft = new int[TACTIC_SLOTS];
    private static final long[] tLastTouchHour = new long[TACTIC_SLOTS];

    private static final long[] tTouchSeq = new long[TACTIC_SLOTS];
    private static long touchClock;
    // Each binding to a province and combatant pair gets a new opaque handle.
    // Handles are valid only within the issuing session.
    private static int nextHandle;
    private static final int[] tHandle = new int[TACTIC_SLOTS];

    private static final boolean[] fReinfInit = new boolean[TACTIC_SLOTS];
    private static final double[] fMaxWidth = new double[TACTIC_SLOTS];
    private static final double[] fAtkUsedW = new double[TACTIC_SLOTS];
    private static final double[] fDefUsedW = new double[TACTIC_SLOTS];
    private static final int[] fAtkFront = new int[TACTIC_SLOTS];
    private static final int[] fAtkRes = new int[TACTIC_SLOTS];
    private static final int[] fDefFront = new int[TACTIC_SLOTS];
    private static final int[] fDefRes = new int[TACTIC_SLOTS];
    private static final int[] fAtkReinfPct = new int[TACTIC_SLOTS];
    private static final int[] fDefReinfPct = new int[TACTIC_SLOTS];
    private static final long[] fLastReinfHour = new long[TACTIC_SLOTS];
    private static final boolean[] fAtkExtra = new boolean[TACTIC_SLOTS];
    private static final boolean[] fDefExtra = new boolean[TACTIC_SLOTS];

    // Battle cooldowns survive tactical LRU eviction.
    private static long maxWipeHour;
    private static boolean wipeHourInit;
    private static final boolean[] wipeActive538 = new boolean[TACTIC_SLOTS];
    private static final int[] wipeAtk538 = new int[TACTIC_SLOTS];
    private static final int[] wipeDef538 = new int[TACTIC_SLOTS];
    private static final int[] wipeProv538 = new int[TACTIC_SLOTS];
    private static final long[] wipeLastHour538 = new long[TACTIC_SLOTS];

    private static void clearFrontline538(int i) {
        fMaxWidth[i] = fAtkUsedW[i] = fDefUsedW[i] = 0.0;
        fAtkFront[i] = fAtkRes[i] = fDefFront[i] = fDefRes[i] = 0;
        fAtkReinfPct[i] = fDefReinfPct[i] = 0;
        fAtkExtra[i] = fDefExtra[i] = false;
        fReinfInit[i] = false;
        fLastReinfHour[i] = 0L;
    }

    private static void clearTactic538(int i) {
        tProv[i] = tAtkCiv[i] = tDefCiv[i] = tHandle[i] = 0;
        tStartAbsHour[i] = tLastCycle[i] = tLastTouchHour[i] = tTouchSeq[i] = 0L;
        tAtkTactic[i] = tDefTactic[i] = tCounteredSide[i] = tHoursLeft[i] = 0;
        clearFrontline538(i);
    }

    private static void clearWipe538(int i) {
        wipeActive538[i] = false;
        wipeProv538[i] = wipeAtk538[i] = wipeDef538[i] = 0;
        wipeLastHour538[i] = 0L;
    }

    private static synchronized void resetTactics538() {
        touchClock = 0L;
        nextHandle = 0;
        maxWipeHour = 0L;
        wipeHourInit = false;
        for (int i = 0; i < TACTIC_SLOTS; i++) {
            clearTactic538(i);
            clearWipe538(i);
        }
    }

    private static int resolve538(int handle) {
        if (handle < 0) return -1;
        for (int i = 0; i < TACTIC_SLOTS; i++) {
            if (tHoursLeft[i] > 0 && tHandle[i] == handle) return i;
        }
        return -1;
    }

    private static int find538(int provId, int atkCiv, int defCiv) {
        for (int i = 0; i < TACTIC_SLOTS; i++) {
            if (tHoursLeft[i] > 0 && tProv[i] == provId
                    && tAtkCiv[i] == atkCiv && tDefCiv[i] == defCiv) return i;
        }
        return -1;
    }

    private static long battleSeed538(int i, long time) {
        return tProv[i] * 0x9E3779B97F4A7C15L ^ tAtkCiv[i] * 0xBF58476D1CE4E5B9L
                ^ tDefCiv[i] * 0x94D049BB133111EBL ^ time * 0xD1342543DE82EF95L;
    }

    public static synchronized int ensureTactics538(int provId, int atkCiv, int defCiv,
            long absHour, boolean atkHasArmor, int directions, boolean defHasFortOrEntrench) {
        if (provId < 0 || absHour < 0L) return -1;
        int slot = find538(provId, atkCiv, defCiv);
        boolean fresh = slot < 0;
        if (fresh) {
            slot = 0;
            for (int i = 0; i < TACTIC_SLOTS; i++) {
                if (tHoursLeft[i] == 0) {
                    slot = i;
                    break;
                }
                if (tTouchSeq[i] < tTouchSeq[slot]) slot = i;
            }
        } else {
            long last = tLastTouchHour[slot];
            if (absHour < last || absHour < tStartAbsHour[slot]) return -1;
            if (absHour == last) {
                tTouchSeq[slot] = ++touchClock;
                return tHandle[slot];
            }
            fresh = absHour >= last && absHour - last > 24L;
        }
        if (fresh) {
            if (nextHandle < 0) return -1;
            tHandle[slot] = nextHandle++;
            tProv[slot] = provId;
            tAtkCiv[slot] = atkCiv;
            tDefCiv[slot] = defCiv;
            tStartAbsHour[slot] = absHour;
            clearFrontline538(slot);
        }
        long elapsed = absHour - tStartAbsHour[slot];
        long cycle = elapsed / 12L;
        if (fresh || cycle != tLastCycle[slot]) {
            long seed = battleSeed538(slot, cycle);
            int atk = Hoi4CombatMath400.pickAttackerTactic538(seed, atkHasArmor, directions);
            int def = Hoi4CombatMath400.pickDefenderTactic538(~seed, defHasFortOrEntrench);
            int c = Hoi4CombatMath400.tacticCounter538(atk, def);
            tAtkTactic[slot] = atk;
            tDefTactic[slot] = def;
            tCounteredSide[slot] = c < 0 ? 1 : (c > 0 ? 2 : 0);
            tLastCycle[slot] = cycle;
        }
        tHoursLeft[slot] = 12 - (int) (elapsed % 12L);
        tLastTouchHour[slot] = absHour;
        tTouchSeq[slot] = ++touchClock;
        return tHandle[slot];
    }

    public static synchronized double tacticMultiplier538(int slot, boolean forAttacker) {
        slot = resolve538(slot);
        return slot >= 0 ? Hoi4CombatMath400.tacticCombinedMultiplier538(
                tAtkTactic[slot], tDefTactic[slot], forAttacker) : 1.0;
    }

    public static synchronized double tacticWidthFactor538(int slot) {
        slot = resolve538(slot);
        return slot >= 0 ? Hoi4CombatMath400.tacticWidth538(
                tAtkTactic[slot], tDefTactic[slot]) : 1.0;
    }

    public static synchronized int getAtkTactic538(int slot) {
        slot = resolve538(slot);
        return slot >= 0 ? tAtkTactic[slot] : -1;
    }

    public static synchronized int getDefTactic538(int slot) {
        slot = resolve538(slot);
        return slot >= 0 ? tDefTactic[slot] : -1;
    }

    public static synchronized int getCounteredSide538(int slot) {
        slot = resolve538(slot);
        return slot >= 0 ? tCounteredSide[slot] : 0;
    }

    public static synchronized int getTacticHoursLeft538(int slot) {
        slot = resolve538(slot);
        return slot >= 0 ? tHoursLeft[slot] : 0;
    }

    public static synchronized void updateFrontlineReserves538(int slot, long absHour,
            double maxWidth, double atkTotalWidth, int atkDivCount, double atkSupply,
            double defTotalWidth, int defDivCount, double defSupply) {
        slot = resolve538(slot);
        if (slot < 0 || absHour < 0L || absHour != tLastTouchHour[slot]
                || (fReinfInit[slot] && absHour <= fLastReinfHour[slot])) return;
        tTouchSeq[slot] = ++touchClock;
        fMaxWidth[slot] = positive(maxWidth);
        long seed = battleSeed538(slot, absHour);
        updateSide538(slot, atkTotalWidth, atkDivCount, atkSupply, seed,
                fAtkFront, fAtkRes, fAtkUsedW, fAtkReinfPct, fAtkExtra);
        updateSide538(slot, defTotalWidth, defDivCount, defSupply, ~seed,
                fDefFront, fDefRes, fDefUsedW, fDefReinfPct, fDefExtra);
        fReinfInit[slot] = true;
        fLastReinfHour[slot] = absHour;
    }

    private static void updateSide538(int i, double totalWidth, int count, double supply,
            long seed, int[] front, int[] reserves, double[] used,
            int[] pct, boolean[] extra) {
        count = Math.max(0, count);
        double avg = count == 0 ? 4.0 : Math.max(4.0, positive(totalWidth) / count);
        double width = fMaxWidth[i];
        int cap = Math.max(1, (int) Math.floor((width + 0.001) / avg));
        int filled = Math.min(count, cap);
        double chance = Hoi4CombatMath400.hourlyReinforceChance(0.04, 0.02, Math.max(0.25, supply));
        pct[i] = Math.max(1, Math.min(50, rounded538(chance * 100.0)));
        // Keep a promoted division until it no longer fits or the normal line absorbs it.
        boolean fits = filled < count && filled * avg < width && (filled + 1) * avg <= width * 1.15;
        extra[i] = fits && ((extra[i] && front[i] > filled) || rollHourlyReinforce(seed, chance));
        if (extra[i]) filled++;
        front[i] = filled;
        reserves[i] = count - filled;
        used[i] = Math.min(Double.MAX_VALUE, filled * avg);
    }

    private static int rounded538(double value) {
        return (int) Math.min(Integer.MAX_VALUE, Math.round(positive(value)));
    }

    public static synchronized void readFrontlineState538(int handle, int[] out9) {
        readFrontline538(resolve538(handle), out9);
    }

    public static synchronized void readFrontlineState538(int provId, int atkCiv, int defCiv, int[] out9) {
        readFrontline538(find538(provId, atkCiv, defCiv), out9);
    }

    private static void readFrontline538(int slot, int[] out9) {
        if (out9 == null || out9.length < 9) return;
        if (slot < 0) {
            java.util.Arrays.fill(out9, 0, 9, 0);
            return;
        }
        out9[0] = rounded538(fMaxWidth[slot]);
        out9[1] = rounded538(fAtkUsedW[slot]);
        out9[2] = rounded538(fDefUsedW[slot]);
        out9[3] = fAtkFront[slot];
        out9[4] = fAtkRes[slot];
        out9[5] = fDefFront[slot];
        out9[6] = fDefRes[slot];
        out9[7] = fAtkReinfPct[slot];
        out9[8] = fDefReinfPct[slot];
    }

    public static synchronized boolean claimPocketWipe538(int provId, long absHour) {
        // Legacy callers supply no sides. Only infer them for an unambiguous battle.
        int match = -1;
        for (int i = 0; i < TACTIC_SLOTS; i++) {
            if (tHoursLeft[i] > 0 && tProv[i] == provId && tLastTouchHour[i] == absHour) {
                if (match >= 0) return false;
                match = i;
            }
        }
        return match >= 0 && claimPocketWipe538(provId, tAtkCiv[match], tDefCiv[match], absHour);
    }

    public static synchronized boolean claimPocketWipe538(int provId, int atkCiv, int defCiv, long absHour) {
        if (provId < 0 || absHour < 0L || (wipeHourInit && absHour < maxWipeHour)) return false;
        int battle = find538(provId, atkCiv, defCiv);
        if (battle >= 0 && absHour < tLastTouchHour[battle]) return false;
        int slot = -1;
        int oldestExpired = -1;
        for (int i = 0; i < TACTIC_SLOTS; i++) {
            if (!wipeActive538[i]) {
                if (slot < 0) slot = i;
                continue;
            }
            long last = wipeLastHour538[i];
            boolean expired = absHour >= last && absHour - last >= 12L;
            if (wipeProv538[i] == provId && wipeAtk538[i] == atkCiv && wipeDef538[i] == defCiv) {
                if (!expired) return false;
                slot = i;
                break;
            }
            if (expired && (oldestExpired < 0 || last < wipeLastHour538[oldestExpired])) {
                oldestExpired = i;
            }
        }
        if (slot < 0) slot = oldestExpired;
        if (slot < 0) return false;
        wipeActive538[slot] = true;
        wipeProv538[slot] = provId;
        wipeAtk538[slot] = atkCiv;
        wipeDef538[slot] = defCiv;
        wipeLastHour538[slot] = absHour;
        maxWipeHour = absHour;
        wipeHourInit = true;
        return true;
    }
}
