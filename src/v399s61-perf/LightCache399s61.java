package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

public final class LightCache399s61 {
    private static final int LIMIT = 65536;

    private LightCache399s61() {}

    private static final class Angles {
        private static final float[] cosVal = new float[LIMIT];
        private static final float[] sinVal = new float[LIMIT];
        private static final long[] lastArg = new long[LIMIT];
        private static final boolean[] argValid = new boolean[LIMIT];
    }

    private static final class Roots {
        private static final long[] bits = new long[LIMIT];
        private static final double[] values = new double[LIMIT];
        private static final boolean[] valid = new boolean[LIMIT];
    }

    private static void update(int id, double rad) {
        long arg = Double.doubleToLongBits(rad);
        if (Angles.argValid[id] && Angles.lastArg[id] == arg) {
            return;
        }
        Angles.cosVal[id] = (float) Math.cos(rad);
        Angles.sinVal[id] = (float) Math.sin(rad);
        Angles.lastArg[id] = arg;
        Angles.argValid[id] = true;
    }

    public static double cachedCos(int provId, double rad) {
        if (provId < 0 || provId >= LIMIT) return Math.cos(rad);
        update(provId, rad);
        return Angles.cosVal[provId];
    }

    public static double cachedSin(int provId, double rad) {
        if (provId < 0 || provId >= LIMIT) return Math.sin(rad);
        update(provId, rad);
        return Angles.sinVal[provId];
    }

    public static double cachedSqrt(int key, double val) {
        if (key < 0 || key >= LIMIT) return Math.sqrt(val);
        long bits = Double.doubleToLongBits(val);
        if (!Roots.valid[key] || Roots.bits[key] != bits) {
            Roots.values[key] = Math.sqrt(val);
            Roots.bits[key] = bits;
            Roots.valid[key] = true;
        }
        return Roots.values[key];
    }

    public static void reset() {
        Arrays.fill(Angles.argValid, false);
        Arrays.fill(Roots.valid, false);
    }
}
