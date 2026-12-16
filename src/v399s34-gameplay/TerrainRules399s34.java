package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

/** Extra land modifiers loaded with the native width table, indexed by terrain ID. */
public final class TerrainRules399s34 {
    private TerrainRules399s34() {}

    private static volatile TerrainTypesManager owner;
    private static volatile float[] values = new float[0];

    public static synchronized void loaded(TerrainTypesManager manager, int id, float attack, float attrition) {
        if (manager == null || id < 0 || id > 32767) return;
        float[] old = manager == owner && id > 1 ? values : new float[0];
        int offset = 2 * id;
        float[] next = Arrays.copyOf(old, Math.max(old.length, offset + 2));
        next[offset] = attack > -1f && attack <= 1f ? attack : 0;
        next[offset + 1] = attrition >= 0 && attrition <= 1f ? attrition : 0;
        values = next;
        owner = manager;
    }

    private static double value(int cell, int slot) {
        if (cell < 0 || owner == null || CFG.terrainTypesManager != owner) return 0;
        Province p = FrontlineRules.province(cell);
        if (p == null || p.getSeaProvince()) return 0;
        int id = p.getTerrainTypeID();
        float[] table = values;
        return id > 0 && id < table.length / 2 ? table[id * 2 + slot] : 0;
    }

    public static double power(int cell, boolean attack, double factor) {
        return attack ? factor * (1.0 + value(cell, 0)) : factor;
    }

    // CombatWear already filters out landings, non-participants and duplicate days.
    public static double wear(double rate) {
        Daily398t$Battle b = (Daily398t$Battle) Daily398t.current.get();
        if (b == null) return rate;
        return Math.min(1.0, rate * (1.0 + value(b.cell, 1)));
    }
}
