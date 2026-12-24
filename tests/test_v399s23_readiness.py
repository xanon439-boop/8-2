"""Check the s23 chart overlay and replay the s22 snapshot, input and rendering probes."""
import argparse
from hashlib import sha256
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / "scripts"), str(ROOT / "tests")]
import v399s23_readiness as overlay
import test_v399s22_charts as charts
import test_v399s22_scroll as scroll

ARGS = argparse.Namespace(baseline=None, smali=None, jar=None)
SNAPSHOT = ROOT / "tests/v399s22/SnapshotProbe.java"
BOUNDARY = """        issued[1] = 10.199;
        assert first().equipped == 0;
        issued[1] = 10.2;"""
UPDATED = """        issued[1] = 9.599;
        assert first().equipped == 0;
        assert first().below[1] == 1;
        issued[1] = 9.600;
        assert first().equipped == 500;
        assert first().below[1] == 0;
        issued[1] = 10.2;"""


# Also match the caption. Other percentages on the panel can equal 80%.
def fixture(folder, original, old='"85%"', new='"达标线 80%"'):
    source = original.read_text(encoding="utf-8")
    if source.count(old) != 1:
        raise AssertionError(f"Unexpected s22 probe: {original.name}")
    copy = Path(folder) / original.name
    copy.write_text(source.replace(old, new), encoding="utf-8")
    return copy


def files(root):
    package = root / overlay.PKG if (root / overlay.PKG).is_dir() else root
    return [package / (owner + ".smali") for owner in (overlay.DATA, overlay.CHART)]


class Readiness(unittest.TestCase):
    def replay(self, data, chart):
        changed = [data.replace(overlay.OLD, overlay.NEW), chart.replace("85%", "80%")]
        self.assertEqual(changed[0].count("->openingThreshold399s23()D"), 1)
        self.assertEqual(changed[1].count("80%"), 2)
        self.assertEqual(changed[1].count("28%"), 2)
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            package = root / overlay.PKG
            package.mkdir(parents=True)
            paths = files(root)

            def write(texts):
                for path, text in zip(paths, texts):
                    path.write_bytes(text.encode())

            for newline in ("\n", "\r\n"):
                write([text.replace("\n", newline) for text in (data, chart)])
                overlay.patch_all(root)
                for path, result in zip(paths, changed):
                    self.assertEqual(path.read_bytes(), result.replace("\n", newline).encode())
                with patch.object(Path, "write_bytes", side_effect=AssertionError("replay wrote")):
                    overlay.patch_all(package)
                    overlay.patch_all(root)

            for bad in (
                (data, changed[1]), (changed[0], chart),
                (data, chart.replace("85%", "80%", 1)),
                (data, chart.replace("28%", "27%")),
                (data.replace("v19", "v18"), chart),
                (changed[0].replace("move-result-wide v19", "move-result v19"), changed[1]),
                (data + data, chart), (data, chart + "\n# contamination\n"),
            ):
                write(bad)
                with self.assertRaises(ValueError):
                    overlay.patch_all(package)
                self.assertEqual([p.read_bytes() for p in paths], [s.encode() for s in bad])
        return changed

    def test_guards(self):
        # Exercise the same validation without requiring the full disassembly.
        targets, sources = [], []
        for owner, signature, old, new, count, _, _ in overlay.TARGETS:
            body = ".method private " + signature + "\n" + (old + "\n") * count
            body += "28%\n28%\n.end method"
            source = f".class L{overlay.PKG}/{owner};\n" + body + "\n"
            sources.append(source)
            targets.append((owner, signature, old, new, count, sha256(body.encode()).hexdigest(),
                            sha256(source.encode()).hexdigest()))
        with patch.object(overlay, "TARGETS", targets):
            self.replay(*sources)

    def test_exports(self):
        if not ARGS.baseline:
            self.skipTest("Supply --baseline for real s22 smali")
        expected = self.replay(*(p.read_text(encoding="utf-8") for p in files(ARGS.baseline)))
        if ARGS.smali:
            for path, result in zip(files(ARGS.smali), expected):
                self.assertEqual(path.read_text(encoding="utf-8"), result)
            with patch.object(Path, "write_bytes", side_effect=AssertionError("export modified")):
                overlay.patch_all(ARGS.smali)

    def test_probe_copies(self):
        with TemporaryDirectory() as tmp:
            for path in (scroll.CHART, charts.PROBE, SNAPSHOT):
                before = path.read_bytes()
                edits = (BOUNDARY, UPDATED) if path == SNAPSHOT else ()
                copy = fixture(tmp, path, *edits)
                self.assertNotEqual(copy.read_bytes(), before)
                self.assertEqual(path.read_bytes(), before)

    def test_snapshot(self):
        if not ARGS.jar:
            self.skipTest("Supply --jar and --gdx")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        cp = os.pathsep.join(map(str, (ARGS.jar, ARGS.gdx)))
        with TemporaryDirectory() as tmp:
            probe = fixture(tmp, SNAPSHOT, BOUNDARY, UPDATED)
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-cp", cp, "-d", tmp, probe], check=True)
            subprocess.run([shutil.which("java", path=str(jdk)) or "java", "-Xverify:all", "-ea",
                            "-cp", tmp + os.pathsep + cp, "age.of.civilizations2.jakowski.lukasz.SnapshotProbe"],
                           check=True, timeout=90)

    def test_scroll(self):
        if not ARGS.jar:
            self.skipTest("Supply --jar and --gdx")
        with TemporaryDirectory() as tmp:
            with patch.multiple(scroll, CHART=fixture(tmp, scroll.CHART), JAR=ARGS.jar,
                                GDX=ARGS.gdx, API=ARGS.api):
                scroll.NativeChartScroll("test_chart_scroll").test_chart_scroll()

    def test_render(self):
        if not ARGS.jar or not ARGS.output:
            self.skipTest("Supply --jar, --gdx, --api and --output")
        with TemporaryDirectory() as tmp:
            with patch.multiple(charts, PROBE=fixture(tmp, charts.PROBE), ARGS=ARGS):
                charts.NativeCharts("test_render").test_render()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline", "smali", "jar", "gdx", "api", "output"):
        parser.add_argument("--" + option, type=Path)
    ARGS, rest = parser.parse_known_args()
    if ARGS.smali and not ARGS.baseline:
        parser.error("--smali requires --baseline")
    if ARGS.jar and not ARGS.gdx:
        parser.error("--jar requires --gdx")
    if ARGS.output and not (ARGS.jar and ARGS.api):
        parser.error("--output requires --jar, --gdx and --api")
    unittest.main(argv=[sys.argv[0], *rest])
