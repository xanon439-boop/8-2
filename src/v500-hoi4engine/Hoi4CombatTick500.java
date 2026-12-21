package age.of.civilizations2.jakowski.lukasz;

public final class Hoi4CombatTick500 {
    private static boolean isFinite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    private static boolean isFinite(float v) {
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
    private static final int[] lastTickKey = new int[MAX_BATTLES];
    private static final int[] tickMask = new int[MAX_BATTLES];
    private static int activeCount;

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
            lastTickKey[i] = lastTickKey[end];
            tickMask[i] = tickMask[end];
        }
        clearSlot(end);
    }

    private static void clearSlot(int i) {
        provIds[i] = battleHours[i] = lastTickKey[i] = tickMask[i] = 0;
        atkHpRem[i] = defHpRem[i] = atkOrgRem[i] = defOrgRem[i] = 0.0f;
        atkOrgCorrection[i] = defOrgCorrection[i] = 0.0;
        atkCorrection[i] = defCorrection[i] = 0.0;
    }

    public static void resetSession() {
        while (activeCount > 0) clearSlot(--activeCount);
    }

    public static int stepHourlyIntegerLoss(int slot, boolean isDefender, float dailyLoss) {
        return stepHourlyStrengthLoss(slot, !isDefender, dailyLoss);
    }

    public static float stepHourlyOrgLoss(float dailyOrgLoss) {
        return isFinite(dailyOrgLoss) && dailyOrgLoss > 0.0f ? dailyOrgLoss / 24.0f : 0.0f;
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
        if (slot < 0 || slot >= activeCount || !isFinite(loss) || loss <= 0.0) return 0;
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

    private static double hits(float soft, float hard, float hardness, float mult, float defense) {
        double h = Math.max(0.0, Math.min(1.0, hardness));
        return Hoi4CombatMath400.effectiveHits((soft * (1.0 - h) + hard * h) * mult, defense);
    }

    public static void computeHourlyExchange(int slot, int turnId, int hour,
            float atkSoft, float atkHard, float atkBreakthrough, float atkHardness,
            float atkArmor, float atkPiercing, float defSoft, float defHard,
            float defDefense, float defHardness, float defArmor, float defPiercing,
            float atkMult, float defMult, float[] outResult) {
        if (outResult == null || outResult.length < 4) return;
        outResult[0] = outResult[1] = outResult[2] = outResult[3] = 0.0f;
        if (slot < 0 || slot >= activeCount || hour < 0 || hour >= 24) return;
        int bit = 1 << hour;
        int mask = lastTickKey[slot] == turnId ? tickMask[slot] : 0;
        if ((mask & bit) != 0 || (tickMask[slot] != 0 && turnId < lastTickKey[slot])) return;

        double forward = hits(atkSoft, atkHard, defHardness, atkMult, defDefense);
        double counter = hits(defSoft, defHard, atkHardness, defMult, atkBreakthrough);
        boolean a = atkArmor > defPiercing;
        boolean d = defArmor > atkPiercing;
        // v400 damage is already hourly. Keep fractional damage for the caller.
        outResult[0] = clampDamage(Hoi4CombatMath400.hourlyStrDamage(forward, d));
        outResult[1] = clampDamage(Hoi4CombatMath400.hourlyOrgDamage(forward, a, d));
        outResult[2] = clampDamage(Hoi4CombatMath400.hourlyStrDamage(counter, a));
        outResult[3] = clampDamage(Hoi4CombatMath400.hourlyOrgDamage(counter, d, a));
        lastTickKey[slot] = turnId;
        tickMask[slot] = mask | bit;
    }

    private static float clampDamage(double v) {
        return isFinite(v) ? (float) Math.min(v, 1e9) : 0f;
    }

    public static void onHour(int turnId, int hour) {
        if (hour < 0 || hour >= 24) return;
        for (int i = 0; i < activeCount; i++) battleHours[i]++;
    }
}
