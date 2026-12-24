package studio.scenario.files;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class StudioBridgeLimitProbe {
    private static final int MIB = 1024 * 1024;

    public static final class CacheActivity extends Studio {
        static File cache;

        @Override public File getCacheDir() {
            return cache;
        }
    }

    public static void main(String[] args) throws Exception {
        CacheActivity.cache = new File(args[0]);
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field singleton = unsafe.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        Studio activity = (Studio) unsafe.getMethod("allocateInstance", Class.class)
                .invoke(singleton.get(null), CacheActivity.class);
        Class<?> bridge = Class.forName("studio.scenario.files.Studio$Bridge");
        Object instance = bridge.getConstructor(Studio.class).newInstance(activity);
        Method limit = bridge.getDeclaredMethod("exportLimit", int.class);
        Method begin = bridge.getDeclaredMethod("begin", String.class, String.class, int.class);
        Method beginExport = bridge.getDeclaredMethod("beginExport", String.class, String.class, int.class, int.class);
        Method cancel = bridge.getDeclaredMethod("cancel", String.class);
        String token = "000000000000000000000001";

        int[] limits = {0, 160 * MIB, Integer.MAX_VALUE, Integer.MAX_VALUE, 128 * MIB, 0};
        for (int kind = 0; kind < limits.length; kind++) {
            int max = limits[kind];
            if ((Integer) limit.invoke(instance, kind) != max) throw new AssertionError("Wrong limit " + kind);
            if (max > 0) {
                assertAdmission(beginExport, instance, true, token, "项目.zip", max, kind);
                cancel.invoke(instance, token);
            }
            if (max != Integer.MAX_VALUE) {
                assertAdmission(beginExport, instance, false, token, "Fake-global-resources.zip", max + 1, kind);
            }
            assertAdmission(beginExport, instance, false, token, "项目.zip", 0, kind);
        }
        assertAdmission(begin, instance, true, token, "项目.zip", 128 * MIB);
        cancel.invoke(instance, token);
        assertAdmission(begin, instance, false, token, "项目.zip", 128 * MIB + 1);
        assertAdmission(begin, instance, true, token, "Earth-global-resources.zip", 128 * MIB + 1);
        cancel.invoke(instance, token);
        System.out.println("PASS Android export limits by kind and existing begin compatibility");
    }

    private static void assertAdmission(Method method, Object bridge, boolean expected, Object... args) throws Exception {
        if ((Boolean) method.invoke(bridge, args) != expected) {
            throw new AssertionError("Wrong bridge admission " + method.getName() + ": " + args[1] + " / " + args[2]);
        }
    }
}
