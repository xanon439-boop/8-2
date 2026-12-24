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
    static {
        java.util.Arrays.fill(lastAbsHour, -1L);
    }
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
        return activeCount++;
    }

    // A removal invalidates the old index of the last battle.
    public static void clearBattle(int provinceId) {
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
        lastAbsHour[i] = -1L;
        atkHpRem[i] = defHpRem[i] = atkOrgRem[i] = defOrgRem[i] = 0.0f;
        atkOrgCorrection[i] = defOrgCorrection[i] = 0.0;
        atkCorrection[i] = defCorrection[i] = 0.0;
    }

    public static void resetSession() {
        hasDailyClock = false;
        java.util.Arrays.fill(nativeDays, 0L);
        while (activeCount > 0) clearSlot(--activeCount);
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
}
