package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

public final class LightCache399s61 {
    private static final int LIMIT = 65536;
    private static boolean trigInit, sqrtInit;

    private LightCache399s61() {}

    private static final class Angles {
        private static final double[] cosVal = new double[LIMIT];
        private static final double[] sinVal = new double[LIMIT];
        private static final long[] cosBits = new long[LIMIT];
        private static final long[] sinBits = new long[LIMIT];
        private static final boolean[] cosValid = new boolean[LIMIT];
        private static final boolean[] sinValid = new boolean[LIMIT];
        static { trigInit = true; }
    }

    private static final class Roots {
        private static final long[] bits = new long[LIMIT];
        private static final double[] values = new double[LIMIT];
        private static final boolean[] valid = new boolean[LIMIT];
        static { sqrtInit = true; }
    }

    public static double cachedCos(int provId, double rad) {
        if (provId < 0 || provId >= LIMIT) return Math.cos(rad);
        long bits = Double.doubleToRawLongBits(rad);
        if (!Angles.cosValid[provId] || Angles.cosBits[provId] != bits) {
            Angles.cosVal[provId] = Math.cos(rad);
            Angles.cosBits[provId] = bits;
            Angles.cosValid[provId] = true;
        }
        return Angles.cosVal[provId];
    }

    public static double cachedSin(int provId, double rad) {
        if (provId < 0 || provId >= LIMIT) return Math.sin(rad);
        long bits = Double.doubleToRawLongBits(rad);
        if (!Angles.sinValid[provId] || Angles.sinBits[provId] != bits) {
            Angles.sinVal[provId] = Math.sin(rad);
            Angles.sinBits[provId] = bits;
            Angles.sinValid[provId] = true;
        }
        return Angles.sinVal[provId];
    }

    public static double cachedSqrt(int key, double val) {
        if (key < 0 || key >= LIMIT) return Math.sqrt(val);
        long bits = Double.doubleToRawLongBits(val);
        if (!Roots.valid[key] || Roots.bits[key] != bits) {
            Roots.values[key] = Math.sqrt(val);
            Roots.bits[key] = bits;
            Roots.valid[key] = true;
        }
        return Roots.values[key];
    }

    public static void reset() {
        if (trigInit) {
            Arrays.fill(Angles.cosValid, false);
            Arrays.fill(Angles.sinValid, false);
        }
        if (sqrtInit) Arrays.fill(Roots.valid, false);
    }
}
