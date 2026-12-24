"""Replay the city patch and compare the exported city passes on a 6596-province fixture."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s24_cities as cities

ARGS = None

# Run the actual Game value formula, both updateCities methods, TurnWork370
# and both sorts. The fixture supplies map data and records all city writes.
PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.*;

class CFG {
    static Game game;
    static TerrainTypesManager terrainTypesManager = new TerrainTypesManager();
    static SettingsManager settingsManager = new SettingsManager();
    static int getEditorCityLevel(int index) { return index; }
}

class SettingsManager {
    boolean DYNAMIC_CITIES;
    int PERCETANGE_OF_CITIES_ON_MAP;
}

class TerrainTypesManager {
    final Set<Integer> first = new LinkedHashSet<>();
    int reads;
    int getBaseProvinceValue(int id) {
        reads++;
        first.add(id);
        return id % 7 - 3;
    }
}

class Civilization {
    final List<Integer> ids = new ArrayList<>();
    int getNumOfProvinces() { return ids.size(); }
    int getProvinceID(int i) { return ids.get(i); }
    int getCapitalProvinceID() { return ids.isEmpty() ? -1 : ids.get(0); }
}

class City {
    final int id;
    int level;
    City(int id) { this.id = id; level = id % 5; }
    int getCityLevel() { return level; }
    void setCityLevel(int level) {
        this.level = level;
        CitiesProbe.trace.append('L').append(id).append('=').append(level);
    }
}

class Province {
    final int id;
    final List<City> cities = new ArrayList<>();
    boolean capital;
    float development;
    Province(int id) {
        this.id = id;
        for (int i = 0; i < id % 4; i++) cities.add(new City(id * 4 + i));
    }
    int getTerrainTypeID() { return id; }
    boolean getIsCapital() { return capital; }
    float getGrowthRate_Population_WithFarm() { return id % 3 * 0.05f; }
    float getDevelopmentLevel() { return development; }
    boolean isOccupied() { return id % 11 == 0; }
    int getLevelOfPort() { return id % 19 == 0 ? 1 : 0; }
    int getLevelOfArmoury() { return id % 29 == 0 ? 1 : 0; }
    int getCitiesSize() { return cities.size(); }
    City getCity(int index) { return cities.get(index); }
    void setDrawCities(boolean draw) {
        CitiesProbe.trace.append(draw ? 'Y' : 'N').append(id);
    }
    void setDrawCitiesScale(float scale) {
        CitiesProbe.trace.append('S').append(id).append('=').append(Float.floatToIntBits(scale));
    }
}

public final class CitiesProbe {
    static final int N = 6596;
    static final StringBuilder trace = new StringBuilder();
    static final Game_NextTurnUpdate next = new Game_NextTurnUpdate();

    static Field field(String name) throws Exception {
        Field field = Game.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    static void setup(Game game, int count) throws Exception {
        List<Civilization> civs = new ArrayList<>();
        List<Province> provinces = new ArrayList<>();
        for (int i = 0; i < 19; i++) civs.add(new Civilization());
        for (int i = 0; i < count; i++) provinces.add(new Province(i));
        // Reverse order within a country and leave neutral and empty countries.
        for (int i = count - 1; i >= 0; i--) {
            Civilization civ = civs.get(i % 18);
            provinces.get(i).capital = civ.ids.isEmpty();
            civ.ids.add(i);
        }
        field("iCivsSize").set(game, civs.size());
        field("lCivs").set(game, civs);
        field("iProvincesSize").set(game, count);
        field("lProvinces").set(game, provinces);
    }

    static void run(boolean candidate, int percent, boolean dynamic, boolean scheduled)
            throws Exception {
        Game g = CFG.game;
        CFG.settingsManager.DYNAMIC_CITIES = dynamic;
        CFG.settingsManager.PERCETANGE_OF_CITIES_ON_MAP = percent;
        g.getProvince(1).development += 0.5f;
        TerrainTypesManager terrain = CFG.terrainTypesManager;
        terrain.first.clear();
        terrain.reads = 0;
        trace.setLength(0);
        if (candidate && scheduled) Cities399s24.update(next);
        else next.updateCities();

        assert terrain.first.size() == N;
        if (dynamic || (scheduled && candidate)) assert terrain.reads == N;
        else assert terrain.reads > N * 2;
        assert g.provinceValue.size() == N && g.provinceValue.containsValue(0);
        Map<?, ?> sorted = (Map<?, ?>) field("sortedProvinceValue").get(g);
        List<?> keys = (List<?>) field("sortedKeys").get(g);
        assert g.provinceValue.equals(sorted);
        assert new ArrayList<>(sorted.keySet()).equals(keys);
        System.err.println("scheduled=" + scheduled + " dynamic=" + dynamic
                + " percent=" + percent + " valueCalls=" + terrain.reads);
        System.out.println(terrain.first);
        System.out.println(trace);
        System.out.println(sorted);
        System.out.println(keys);
        if (candidate) {
            int before = terrain.reads;
            assert Cities399s24.value(g, 1) == g.provinceValue.get(1);
            assert terrain.reads == before + 1;
        }
    }

    static void checkScope() throws Exception {
        final Game other = new Game();
        setup(other, 3);
        other.getProvince(1).development = 1.0f;
        Game broken = CFG.game = new Game() {
            public void updateValueSort() { throw new IllegalStateException("ordinary"); }
        };
        setup(broken, 3);
        try {
            Cities399s24.update(next);
            throw new AssertionError("failure swallowed");
        } catch (IllegalStateException expected) {
            assert "ordinary".equals(expected.getMessage());
        }
        broken.getProvince(1).development = 1.0f;
        assert Cities399s24.value(broken, 1) == broken.getProvinceValue(1);

        class Nested extends Game {
            boolean nested;
            public void updateValueSort() {
                if (nested) throw new IllegalStateException("nested");
                assert Cities399s24.value(other, 1) == other.getProvinceValue(1);
                try {
                    Cities399s24.value(this, -1);
                    throw new AssertionError("missing bounds error");
                } catch (IndexOutOfBoundsException expected) {}
                int previous = Cities399s24.value(this, 1);
                nested = true;
                try {
                    Cities399s24.update(next);
                    throw new AssertionError("nested failure swallowed");
                } catch (IllegalStateException expected) {
                    assert "nested".equals(expected.getMessage());
                }
                getProvince(1).development += 1.0f;
                assert Cities399s24.value(this, 1) == previous + 20;
                throw new IllegalStateException("outer");
            }
        }
        Game nested = CFG.game = new Nested();
        setup(nested, 3);
        try {
            Cities399s24.update(next);
            throw new AssertionError("outer failure swallowed");
        } catch (IllegalStateException expected) {
            assert "outer".equals(expected.getMessage());
        }
        nested.getProvince(1).development += 1.0f;
        assert Cities399s24.value(nested, 1) == nested.getProvinceValue(1);
    }

    public static void main(String[] args) throws Exception {
        boolean candidate = Boolean.parseBoolean(args[0]);
        setup(CFG.game = new Game(), N);
        run(candidate, 24, false, true);
        run(candidate, 0, false, true);
        run(candidate, 100, false, true);
        run(candidate, 24, true, true);
        run(candidate, 24, false, false);
        if (candidate) checkScope();
    }
}
"""


class Cities(unittest.TestCase):
    def setUp(self):
        if ARGS is None:
            self.skipTest("Provide the two smali trees, exported JARs and gdx")

    def test_patch(self):
        paths = [Path(cities.PKG) / (name + ".smali") for name, *_ in cities.TARGETS]
        initial = [(ARGS.baseline / p).read_bytes() for p in paths]
        expected = [(ARGS.smali / p).read_bytes() for p in paths]
        with tempfile.TemporaryDirectory() as tmp:
            tree = Path(tmp)
            (tree / cities.PKG).mkdir(parents=True)

            def read():
                return [(tree / p).read_bytes() for p in paths]

            def write(files):
                for path, content in zip(paths, files):
                    (tree / path).write_bytes(content)

            write(initial)
            for _ in range(2):
                cities.patch_all(tree)
                self.assertEqual(read(), expected)
            for i, (_, _, edits, _) in enumerate(cities.TARGETS):
                old, new = edits[0]
                mixed = initial.copy()
                mixed[i] = mixed[i].replace(old.encode(), new.encode(), 1)
                drift = expected.copy()
                drift[i] += b"# drift"
                for invalid in (mixed, drift):
                    write(invalid)
                    with self.assertRaises(ValueError):
                        cities.patch_all(tree)
                    self.assertEqual(read(), invalid)

    def test_exports(self):
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        with tempfile.TemporaryDirectory() as tmp:
            source = Path(tmp) / "CitiesProbe.java"
            source.write_text(PROBE, encoding="utf-8")
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-cp", os.pathsep.join(map(str, (ARGS.jar, ARGS.gdx))),
                            "-d", tmp, source], check=True)
            outputs = []
            for jar, candidate in ((ARGS.baseline_jar, "false"), (ARGS.jar, "true")):
                print(jar, flush=True)
                result = subprocess.run([shutil.which("java", path=str(jdk)) or "java",
                                         "-Xverify:all", "-ea", "-cp",
                                         os.pathsep.join(map(str, (tmp, jar, ARGS.gdx))),
                                         cities.PKG.replace("/", ".") + ".CitiesProbe", candidate],
                                        check=True, stdout=subprocess.PIPE, timeout=90)
                outputs.append(result.stdout)
            self.assertTrue(outputs[0])
            self.assertTrue(outputs[0] == outputs[1], "City reads, writes or sort order changed")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx", "baseline", "smali"):
        parser.add_argument("--" + name, required=True, type=Path)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
