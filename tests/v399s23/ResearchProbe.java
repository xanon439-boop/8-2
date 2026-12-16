import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Compare the private method from two isolated DEX exports. */
public final class ResearchProbe {
    private static final double[] EDGE = {0, -0.0, Double.MIN_VALUE, -1, 1, Double.MAX_VALUE,
        Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.longBitsToDouble(0x7ff8000000000001L)};
    private static int cases, baselineReads, patchedReads;

    private static final class Budget extends HashMap<String, Double> {
        int reads;
        public Double get(Object key) {
            reads++;
            return super.get(key);
        }
    }

    private static Method method(ClassLoader loader) throws Exception {
        Class<?> owner = Class.forName("age.of.civilizations2.jakowski.lukasz.ResearchSettlement",
                                      false, loader);
        Method method = owner.getDeclaredMethod("shareBranches", Map.class, String[].class,
                                                double[].class, int.class);
        method.setAccessible(true);
        return method;
    }

    private static long[] bits(double[] values) {
        if (values == null) return null;
        long[] raw = new long[values.length];
        for (int i = 0; i < raw.length; i++) raw[i] = Double.doubleToRawLongBits(values[i]);
        return raw;
    }

    private static Object[] run(Method method, boolean patched, Budget source, String[] keys,
                                double[] input, int priority) throws Exception {
        Budget map = null;
        if (source != null) {
            map = new Budget();
            map.putAll(source);
        }
        double[] left = input == null ? null : input.clone();
        double[] result = null;
        String error = null;
        try {
            result = (double[]) method.invoke(null, map, keys, left, priority);
            if (result == null || result == left) throw new AssertionError("expected fresh array");
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (!(cause instanceof NullPointerException || cause instanceof ArrayIndexOutOfBoundsException))
                throw ex;
            error = cause.getClass().getName();
        }
        if (map != null && map.isEmpty() && keys != null && input != null) {
            if (patched) patchedReads += map.reads;
            else baselineReads += map.reads;
            if (!Arrays.equals(bits(left), bits(input)) ||
                !Arrays.equals(bits(result), new long[input.length]))
                throw new AssertionError("empty branch budget changed settlement");
        }
        return new Object[] {error, bits(result), bits(left)};
    }

    private static void check(Method old, Method next, Budget map, String[] keys, double[] left,
                              int priority) throws Exception {
        cases++;
        Object[] expected = run(old, false, map, keys, left, priority);
        Object[] actual = run(next, true, map, keys, left, priority);
        if (!Arrays.deepEquals(expected, actual))
            throw new AssertionError("case " + cases + " expected " + Arrays.deepToString(expected)
                                     + " got " + Arrays.deepToString(actual));
    }

    public static void main(String[] args) throws Exception {
        try (URLClassLoader a = new URLClassLoader(new URL[]{new File(args[0]).toURI().toURL()});
             URLClassLoader b = new URLClassLoader(new URL[]{new File(args[1]).toURI().toURL()})) {
            Method old = method(a), next = method(b);
            Budget empty = new Budget();
            String[] labels = {"x", null, "x", "y"};
            check(old, next, empty, labels, EDGE, 0);
            check(old, next, empty, null, EDGE, 1);
            check(old, next, empty, labels, null, 0);
            check(old, next, null, labels, EDGE, 0);
            check(old, next, null, new String[]{null}, EDGE, 0);
            for (double value : EDGE) {
                Budget map = new Budget();
                map.put("x", value);
                map.put("y", null);
                check(old, next, map, labels, EDGE, 2);
                check(old, next, map, labels, new double[1], -1);
            }
            Random random = new Random(39923L);
            for (int i = 0; i < 5000; i++) {
                int n = random.nextInt(33);
                String[] keys = new String[n];
                double[] left = new double[n];
                Budget map = new Budget();
                for (int j = 0; j < n; j++) {
                    keys[j] = random.nextInt(5) == 0 ? null : "k" + random.nextInt(8);
                    left[j] = random.nextBoolean() ? random.nextDouble() * 100
                                                   : EDGE[random.nextInt(EDGE.length)];
                    if (i % 2 == 1 && random.nextBoolean()) map.put(keys[j], random.nextDouble() * 50);
                }
                check(old, next, map, keys, left, random.nextInt(n + 2) - 1);
            }
            System.out.println("shareBranches cases=" + cases + " empty Map.get s22="
                               + baselineReads + " s23=" + patchedReads);
            if (baselineReads == 0 || patchedReads != 0) throw new AssertionError("empty lookup count");
        }
    }
}
