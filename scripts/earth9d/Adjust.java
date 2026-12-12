package age.of.civilizations2.jakowski.lukasz;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class Adjust {
    public static void main(String[] args) throws Exception {
        Path dir = Paths.get(args[0]);
        Map<String, Province_GameData2> rows = new LinkedHashMap<>();
        for (String entry : Files.readAllLines(Paths.get(args[1]))) {
            String[] fields = entry.split("\t");
            String id = fields[0];
            if (!rows.containsKey(id)) {
                try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(dir.resolve(id)))) {
                    rows.put(id, (Province_GameData2) in.readObject());
                }
            }
            List<Short> adjacent = rows.get(id).getNeighboringProvinces();
            Short target = Short.valueOf(fields[1]);
            int expected = fields[2].equals("duplicate") ? 2 : 1;
            if (Collections.frequency(adjacent, target) != expected) throw new IOException(entry);
            adjacent.remove(adjacent.lastIndexOf(target));
        }
        java.lang.reflect.Method hash = EarthAlignment386.class.getDeclaredMethod("edgeHash", Province_GameData2.class);
        hash.setAccessible(true);
        for (Map.Entry<String, Province_GameData2> e : rows.entrySet()) {
            try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(dir.resolve(e.getKey())))) {
                out.writeObject(e.getValue());
            }
            System.out.println(e.getKey() + " " + Long.toUnsignedString((Long) hash.invoke(null, e.getValue())));
        }
    }
}
