package age.of.civilizations2.jakowski.lukasz;

import java.util.LinkedHashMap;
import java.util.Map;

final class FixtureGeometry {
    private static String signature;
    private static Map<Integer, String> shapes = Map.of();

    static void use(String signedTable) {
        if (signedTable == null) {
            signature = null;
            shapes = Map.of();
            return;
        }
        String[] entries = signedTable.split("\\|", 2);
        signature = entries[0].substring(entries[0].indexOf(":shape-") + ":shape-".length());
        shapes = new LinkedHashMap<>();
        for (String entry : entries[1].split(",")) {
            String[] fields = entry.split(":", 2);
            shapes.put(Integer.parseInt(fields[0]), fields[1]);
        }
    }

    static boolean installed() { return signature != null; }
    static String wholeMap() { return signature; }
    static String province(int id) { return shapes.get(id); }
    static int signedProvinceCount() { return shapes.size(); }
}
