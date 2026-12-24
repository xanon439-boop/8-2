package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** v399s6a：IndustryRules.Country 的自定义 readObject 必须读回 scenarioRoster399s4 及其他持久字段。 */
final class CountryRosterProbe {
    private static Field field(String name) throws Exception {
        Field result = IndustryRules.Country.class.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static byte[] snapshot(IndustryRules.Country country) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var stream = new ObjectOutputStream(bytes)) {
            stream.writeObject(country);
        }
        return bytes.toByteArray();
    }

    private static IndustryRules.Country reload(byte[] bytes) throws Exception {
        try (var stream = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (IndustryRules.Country) stream.readObject();
        }
    }

    private static void require(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        System.out.println("ok " + label);
    }

    /** readObject 末尾的 Res322.fix 会把这两个数组补齐到原料种数，哨兵数组长度不同，不做逐项比较。 */
    private static final Set<String> NORMALIZED = Set.of("materialStock148", "materialStockTargets148");

    private static boolean persistent(Field f) {
        return !Modifier.isStatic(f.getModifiers()) && !Modifier.isTransient(f.getModifiers());
    }

    /** 给字段填一个非默认哨兵值；不认识的引用类型返回 false。 */
    private static boolean sentinel(IndustryRules.Country country, Field f, int index) throws Exception {
        Class<?> type = f.getType();
        if (type == boolean.class) f.setBoolean(country, true);
        else if (type == int.class) f.setInt(country, 100 + index);
        else if (type == long.class) f.setLong(country, 1000L + index);
        else if (type == float.class) f.setFloat(country, 0.5f + index);
        else if (type == double.class) f.setDouble(country, 0.25 + index);
        else if (type == String.class) f.set(country, "s" + index);
        else if (type == int[].class) f.set(country, new int[]{index, 7, 9});
        else if (type == double[].class) f.set(country, new double[]{index, 7.5, 9.5});
        else if (type == Map.class) f.set(country, new HashMap<>(Map.of("k" + index, "v")));
        else if (type == HashMap.class) f.set(country, new HashMap<>(Map.of("k" + index, "v")));
        else if (type == Set.class) f.set(country, new HashSet<>(Set.of("a" + index)));
        else if (type == HashSet.class) f.set(country, new HashSet<>(Set.of("a" + index)));
        else if (type == List.class) f.set(country, new ArrayList<>(List.of("e" + index)));
        else if (type == ArrayList.class) f.set(country, new ArrayList<>(List.of("e" + index)));
        else return false;
        return true;
    }

    private static boolean same(Object a, Object b) {
        if (a == null || b == null) return a == b;
        if (a.getClass().isArray()) {
            if (!b.getClass().isArray() || Array.getLength(a) != Array.getLength(b)) return false;
            for (int i = 0; i < Array.getLength(a); i++) if (!same(Array.get(a, i), Array.get(b, i))) return false;
            return true;
        }
        return a.equals(b);
    }

    private static void roundTrip() throws Exception {
        var country = new IndustryRules.Country();
        country.opening398o = true;
        country.scenarioRoster399s4 = true;
        var reloaded = reload(snapshot(country));
        require(reloaded.scenarioRoster399s4, "scenarioRoster399s4=true 序列化后仍为 true");
        require(reloaded.opening398o, "opening398o 同时保留");
        country.scenarioRoster399s4 = false;
        require(!reload(snapshot(country)).scenarioRoster399s4, "scenarioRoster399s4=false 序列化后仍为 false");

        // 逐字段核对：所有非 static、非 transient 字段都必须被 readObject 读回。
        var all = new IndustryRules.Country();
        var skipped = new ArrayList<String>();
        var fields = new ArrayList<Field>();
        int index = 0;
        for (Field f : IndustryRules.Country.class.getDeclaredFields()) {
            if (!persistent(f)) continue;
            f.setAccessible(true);
            if (sentinel(all, f, ++index)) fields.add(f);
            else skipped.add(f.getName());
        }
        var back = reload(snapshot(all));
        var lost = new ArrayList<String>();
        for (Field f : fields) {
            if (NORMALIZED.contains(f.getName())) {
                if (f.get(back) == null) lost.add(f.getName());
            } else if (!same(f.get(all), f.get(back))) lost.add(f.getName());
        }
        System.out.println("核对字段 " + fields.size() + " 个，未能构造哨兵值而跳过 " + skipped);
        require(lost.isEmpty(), "所有可构造的持久字段往返一致" + (lost.isEmpty() ? "" : "，丢失：" + lost));
    }

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "roundtrip" -> roundTrip();
            case "legacy-write" -> {
                // 旧版 DEX 的 Country 没有 scenarioRoster399s4，流里自然不含该字段。
                var original = new IndustryRules.Country();
                original.tradeNoAuto324 = 4;
                Files.write(Path.of(args[1]), snapshot(original));
            }
            case "legacy-read" -> {
                var reloaded = reload(Files.readAllBytes(Path.of(args[1])));
                require(!reloaded.scenarioRoster399s4, "旧档流（无该字段）读出 scenarioRoster399s4=false");
                require(reloaded.tradeNoAuto324 == 4, "旧档流的相邻字段保留");
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }
}
