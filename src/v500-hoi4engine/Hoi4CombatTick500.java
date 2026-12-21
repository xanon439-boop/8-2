package age.of.civilizations2.jakowski.lukasz;

public final class Hoi4CombatTick500 {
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
            battleHours[i] = battleHours[end];
            lastTickKey[i] = lastTickKey[end];
            tickMask[i] = tickMask[end];
        }
        clearSlot(end);
    }

    private static void clearSlot(int i) {
        provIds[i] = battleHours[i] = lastTickKey[i] = tickMask[i] = 0;
        atkHpRem[i] = defHpRem[i] = atkOrgRem[i] = defOrgRem[i] = 0.0f;
        atkCorrection[i] = defCorrection[i] = 0.0;
    }

    public static void resetSession() {
        while (activeCount > 0) clearSlot(--activeCount);
    }

    public static int stepHourlyIntegerLoss(int slot, boolean isDefender, float dailyLoss) {
        if (slot < 0 || slot >= activeCount || !(dailyLoss > 0.0f)) return 0;
        float[] rem = isDefender ? defHpRem : atkHpRem;
        double[] correction = isDefender ? defCorrection : atkCorrection;
        double scaled = dailyLoss + (rem[slot] * 24.0 + correction[slot]);
        double exact = scaled / 24.0;
        int whole = Math.max(0, (int) Math.floor(exact));
        rem[slot] = (float) (exact - whole);
        correction[slot] = (scaled - whole * 24.0) - rem[slot] * 24.0;
        return whole;
    }

    public static float stepHourlyOrgLoss(float dailyOrgLoss) {
        return Math.max(0.0f, dailyOrgLoss / 24.0f);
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
        outResult[0] = (float) Hoi4CombatMath400.hourlyStrDamage(forward, d);
        outResult[1] = (float) Hoi4CombatMath400.hourlyOrgDamage(forward, a, d);
        outResult[2] = (float) Hoi4CombatMath400.hourlyStrDamage(counter, a);
        outResult[3] = (float) Hoi4CombatMath400.hourlyOrgDamage(counter, d, a);
        lastTickKey[slot] = turnId;
        tickMask[slot] = mask | bit;
    }

    public static void onHour(int turnId, int hour) {
        if (hour < 0 || hour >= 24) return;
        for (int i = 0; i < activeCount; i++) battleHours[i]++;
    }
}
