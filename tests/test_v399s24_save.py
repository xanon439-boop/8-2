"""Check the two smali edits and compare save bytes from both translated DEX files."""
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
import v399s24_save as save

ARGS = None

# CFG initializes graphics on first use. Only stub the flag texture loader and
# the missing FreeType dependency. Both serialization paths use real DEX code.
PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;

class UnionFlagsToGenerate_Manager {}

public class SaveProbe {
    private static final String TITLE = "世界大战的遗产\u0000🌍";
    private static int cases;

    private static byte[] serialize(Object value) throws IOException {
        return SERIALIZER.serialize(value);
    }

    private static Object roundTrip(Object value) throws Exception {
        byte[] data = serialize(value);
        Path path = Paths.get("part-" + cases++);
        if (BASELINE) Files.write(path, data);
        else assert Arrays.equals(Files.readAllBytes(path), data) : path;
        return CFG.deserialize(data);
    }

    // Exercise the custom UTF-8 extension in addition to ordinary Java strings.
    private static final class Text implements Serializable {
        private static final long serialVersionUID = 1L;
        transient String text = TITLE;

        private void writeObject(ObjectOutputStream out) throws IOException {
            ((UTF8ObjectOutputStream2) out).writeString(text);
        }

        private void readObject(ObjectInputStream in) throws IOException {
            text = ((UTF8ObjectInputStream2) in).readString();
        }
    }

    private static final class Failure implements Serializable {
        private static final long serialVersionUID = 1L;
        private void writeObject(ObjectOutputStream out) throws IOException {
            out.write(new byte[65536]);
            throw new IOException("save probe failure");
        }
    }

    // JDK 17 thread allocations for one warmed-up shard, including the returned byte[].
    private static void measure(String label, Object shard) throws IOException {
        com.sun.management.ThreadMXBean bean =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        bean.setThreadAllocatedMemoryEnabled(true);
        long id = Thread.currentThread().getId();
        for (int i = 0; i < 3; i++) serialize(shard);
        byte[] expected = serialize(shard);
        long before = bean.getThreadAllocatedBytes(id);
        byte[] bytes = serialize(shard);
        long allocated = bean.getThreadAllocatedBytes(id) - before;
        assert Arrays.equals(bytes, expected);
        System.out.println(label + " " + bytes.length + " " + allocated);
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        assert roundTrip(null) == null;
        assert TITLE.equals(roundTrip(TITLE));
        assert TITLE.equals(((Text) roundTrip(new Text())).text);

        Save_GameData game = new Save_GameData();
        assert roundTrip(game) instanceof Save_GameData;
        measure("empty_game", game);
        game.iTurnID = 12345;
        game.campaignTurnIssues = new String[]{TITLE, null};
        ProvinceBuffs_GameData buffs = new ProvinceBuffs_GameData();
        assert roundTrip(buffs) instanceof ProvinceBuffs_GameData;
        measure("empty_buffs", buffs);
        ProvinceBuff_GameData buff = new ProvinceBuff_GameData();
        buff.sName = TITLE;
        buffs.lBuffs.add(buff);
        buffs.lRuntime.add(buff);
        Object[] graph = {game, buffs, null};
        graph[2] = graph;
        Object[] result = (Object[]) roundTrip(graph);
        assert result[2] == result;
        Save_GameData loaded = (Save_GameData) result[0];
        assert loaded.iTurnID == game.iTurnID;
        assert Arrays.equals(loaded.campaignTurnIssues, game.campaignTurnIssues);
        ProvinceBuffs_GameData restored = (ProvinceBuffs_GameData) result[1];
        assert restored.lBuffs.get(0) == restored.lRuntime.get(0);
        assert TITLE.equals(((ProvinceBuff_GameData) restored.lBuffs.get(0)).sName);

        Random random = new Random(24);
        int header = serialize(new byte[0]).length;
        // Capacity after 256 and 768 bytes, then 2, 4, 8, 16, 32 and 32 KiB pages.
        for (int boundary : new int[]{256, 1024, 3072, 7168, 15360, 31744, 64512, 97280}) {
            for (int delta = -1; delta <= 1; delta++) {
                byte[] data = new byte[boundary + delta - header];
                random.nextBytes(data);
                assert serialize(data).length == boundary + delta;
                assert Arrays.equals(data, (byte[]) roundTrip(data));
                if (delta == 0) measure("boundary_" + boundary, data);
            }
        }
        try {
            serialize(new Object());
            throw new AssertionError("lost NotSerializableException");
        } catch (NotSerializableException expected) {
            assert expected.getMessage().contains("java.lang.Object");
        }
        try {
            serialize(new Failure());
            throw new AssertionError("lost IOException");
        } catch (IOException expected) {
            assert "save probe failure".equals(expected.getMessage());
        }
        assert TITLE.equals(roundTrip(TITLE));

        byte[] large = new byte[4 * 1024 * 1024 + 13];
        random.nextBytes(large);
        assert Arrays.equals(large, (byte[]) roundTrip(large));
        measure("large", large);
        assert cases == 32 : cases;
    }
}
"""


class SaveTest(unittest.TestCase):
    def test_source(self):
        source = ROOT / "src/v399s24-gameplay/SaveBuffer399s24.java"
        self.assertNotRegex(source.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")

    def test_patch(self):
        if ARGS is None:
            self.skipTest("Provide both smali directories")
        old, new = save.OLD.encode(), save.NEW.encode()
        baseline = ARGS.baseline / save.PKG
        candidate = ARGS.smali / save.PKG
        for name in ("SaveSafe", "SaveStore399s", "UTF8ObjectOutputStream", "UTF8ObjectInputStream"):
            filename = name + ".smali"
            self.assertEqual((baseline / filename).read_bytes(), (candidate / filename).read_bytes())
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / save.PKG
            root.mkdir(parents=True)
            for name, count in (("SaveManager.smali", 17), ("PBSaveData.smali", 1)):
                raw = (baseline / name).read_bytes()
                self.assertEqual(raw.count(old), count)
                self.assertEqual(raw.replace(old, new), (candidate / name).read_bytes())
                (root / name).write_bytes(raw)
            manager = root / "SaveManager.smali"
            buffs = root / "PBSaveData.smali"
            first, second = manager.read_bytes(), buffs.read_bytes()
            for a, b in ((first, second + b"# drift"), (first.replace(old, new, 1), second),
                         (first, second.replace(old, new)), (first.replace(b"{v8}", b"{v7}"), second)):
                manager.write_bytes(a)
                buffs.write_bytes(b)
                with self.assertRaises(ValueError):
                    save.patch_all(Path(tmp))
                self.assertEqual((manager.read_bytes(), buffs.read_bytes()), (a, b))
            manager.write_bytes(first)
            buffs.write_bytes(second)
            for _ in range(2):
                save.patch_all(Path(tmp))
                self.assertEqual(manager.read_bytes(), first.replace(old, new))
                self.assertEqual(buffs.read_bytes(), second.replace(old, new))

    def test_dex(self):
        if ARGS is None:
            self.skipTest("Provide exported jars and gdx")
        jdk = Path(os.getenv("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        java = shutil.which("java", path=str(jdk)) or "java"
        with tempfile.TemporaryDirectory() as tmp:
            font = Path(tmp) / "FreeTypeFontGenerator.java"
            font.write_text("package com.badlogic.gdx.graphics.g2d.freetype; "
                            "public class FreeTypeFontGenerator { public static class FreeTypeFontParameter {} }",
                            encoding="utf-8")

            def run(owner, jar):
                source = Path(tmp) / "SaveProbe.java"
                code = PROBE.replace("SERIALIZER", owner).replace("BASELINE", str(owner == "CFG").lower())
                source.write_text(code, encoding="utf-8")
                cp = os.pathsep.join(map(str, (jar.resolve(), ARGS.gdx.resolve())))
                subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", tmp,
                                source, font], check=True)
                result = subprocess.run([java, "-Xverify:all", "-ea", "-cp", tmp + os.pathsep + cp,
                                         save.PKG.replace("/", ".") + ".SaveProbe"],
                                        cwd=tmp, text=True, stdout=subprocess.PIPE, check=True, timeout=90)
                samples = {}
                for row in result.stdout.splitlines():
                    label, size, allocated = row.split()
                    print(f"{owner} {label} shard_bytes={size} allocated_bytes={allocated}")
                    self.assertGreater(int(allocated), int(size))
                    samples[label] = int(allocated)
                self.assertEqual(len(samples), 11)
                return samples

            original = run("CFG", ARGS.baseline_jar)
            changed = run("SaveBuffer399s24", ARGS.jar)
            for label in ("empty_buffs", "empty_game", "large"):
                self.assertLess(changed[label], original[label])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, required=True, type=Path)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
