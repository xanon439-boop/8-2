"""Replay the five call sites and compare real upkeep in two isolated DEX exports."""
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
import v399s24_manpower as mp

ARGS = None


class Manpower(unittest.TestCase):
    def setUp(self):
        if ARGS is None:
            self.skipTest("Supply both smali trees, DEX exports and gdx")

    def test_replay(self):
        owners = {"ManpowerSupport": 1, "MaintenanceSteps": 1, "ArmyAutomation": 2, "Vol343": 1}

        def read(tree):
            return {name: (tree / mp.PKG / (name + ".smali")).read_bytes() for name in owners}

        def normalize(files):
            return {name: data.replace(b"\r\n", b"\n") for name, data in files.items()}

        old = normalize(read(ARGS.baseline))
        new = normalize(read(ARGS.smali))
        with tempfile.TemporaryDirectory() as temp:
            tree = Path(temp)
            (tree / mp.PKG).mkdir(parents=True)

            def write(files):
                for name, data in files.items():
                    (tree / mp.PKG / (name + ".smali")).write_bytes(data)

            for ending in (b"\n", b"\r\n"):
                write({k: v.replace(b"\n", ending) for k, v in old.items()})
                mp.patch_all(tree)
                patched = read(tree)
                for name, count in owners.items():
                    self.assertEqual(patched[name], new[name].replace(b"\n", ending))
                    self.assertEqual(patched[name].count(mp.HOOK.encode()), count)
                mp.patch_all(tree)
                self.assertEqual(read(tree), patched)

            # A partial install or changed register must fail without writing any caller.
            for invalid in (
                dict(old, Vol343=new["Vol343"]),
                dict(old, ArmyAutomation=old["ArmyAutomation"].replace(
                    b"{p0}, " + mp.P.encode() + b"AiRecruit380;->turn",
                    b"{v0}, " + mp.P.encode() + b"AiRecruit380;->turn", 1)),
                dict(new, ArmyAutomation=new["ArmyAutomation"].replace(
                    mp.HOOK.encode(), mp.P.encode() + b"AiRecruit380;->", 1)),
            ):
                write(invalid)
                with self.assertRaises(ValueError):
                    mp.patch_all(tree)
                self.assertEqual(read(tree), invalid)

    def test_exports(self):
        bin_dir = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        javac = shutil.which("javac", path=str(bin_dir)) or "javac"
        java = shutil.which("java", path=str(bin_dir)) or "java"
        source = ROOT / "tests/v399s24"
        with tempfile.TemporaryDirectory() as temp:
            libs = [ARGS.baseline_jar, ARGS.gdx]
            if ARGS.api:
                libs.append(ARGS.api)
            subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-cp",
                            os.pathsep.join(map(str, libs)), "-d", temp,
                            source / "manpower_host.java", source / "ManpowerProbe.java"], check=True)

            def run(jar):
                # Only one DEX export per VM. No compilation stubs in the runtime class path.
                cp = os.pathsep.join(map(str, (temp, jar, ARGS.gdx)))
                probe = mp.PKG.replace("/", ".") + ".ManpowerProbe"
                output = subprocess.run([java, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                                         "-cp", cp, probe], check=True, stdout=subprocess.PIPE,
                                        encoding="utf-8", timeout=90).stdout.splitlines()
                results = [s for s in output if not s.startswith("work ")]
                work = [tuple(map(int, s.split()[1:])) for s in output if s.startswith("work ")]
                self.assertEqual([(n, d) for n, d, _, _ in work], [(100, 300), (500, 400), (1000, 600)])
                self.assertEqual(sum(s.startswith("unit ") for s in results), 1300)
                return results, work

            baseline, before = run(ARGS.baseline_jar)
            candidate, after = run(ARGS.jar)
            self.assertEqual(baseline, candidate)
            for (n, divisions, visits, reads), (_, _, new_visits, new_reads) in zip(before, after):
                self.assertGreaterEqual(reads, n * divisions)
                self.assertEqual(new_reads, n)
                self.assertEqual(visits - reads, new_visits - new_reads)
                self.assertLess(new_visits * 10, visits)
                print(f"provinces={n} divisions={divisions} getProvince={visits}->{new_visits} "
                      f"getPopulation={reads}->{new_reads}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline", "smali", "baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--api", type=Path)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
