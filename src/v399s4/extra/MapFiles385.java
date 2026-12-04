package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.files.FileHandle;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class MapFiles385 {
    static final String MANIFEST = "AoC2_HD.assets.tsv";
    private static final int MAX_ENTRIES = 8192;

    final String[] FILES;
    final int[] LENGTH;
    final int[] CRC;

    private MapFiles385(List<String> paths, List<Integer> lengths, List<Integer> checksums) {
        FILES = paths.toArray(new String[paths.size()]);
        LENGTH = new int[FILES.length];
        CRC = new int[FILES.length];
        for (int i = 0; i < FILES.length; i++) {
            LENGTH[i] = lengths.get(i);
            CRC[i] = checksums.get(i);
        }
    }

    static MapFiles385 load(Files files) {
        FileHandle file = files.internal("map/backgrounds/" + MANIFEST);
        if (!file.exists() || file.isDirectory() || file.length() > 2L * 1024L * 1024L) return null;
        List<String> paths = new ArrayList<>();
        List<Integer> lengths = new ArrayList<>();
        List<Integer> checksums = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try (BufferedReader input = new BufferedReader(file.reader("UTF-8"))) {
            if (!"path\tbytes\tcrc32".equals(input.readLine())) return null;
            for (String line = input.readLine(); line != null; line = input.readLine()) {
                String[] columns = line.split("\t", -1);
                if (paths.size() == MAX_ENTRIES || columns.length != 3 || !relativePath(columns[0])
                        || !columns[1].matches("[1-9][0-9]{0,9}") || !columns[2].matches("[0-9A-Fa-f]{8}")
                        || !seen.add(columns[0])) return null;
                paths.add(columns[0]);
                lengths.add(Integer.parseInt(columns[1]));
                checksums.add((int) Long.parseLong(columns[2], 16));
            }
        } catch (IOException | RuntimeException failure) {
            return null;
        }
        return paths.isEmpty() ? null : new MapFiles385(paths, lengths, checksums);
    }

    private static boolean relativePath(String value) {
        if (value.length() > 255 || !value.matches("[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)*")) return false;
        for (String part : value.split("/")) if (part.startsWith(".")) return false;
        return true;
    }
}
