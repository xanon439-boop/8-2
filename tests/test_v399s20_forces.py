"""Read-only army and navy snapshots using the v399s19 ABI and runtime classes."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/v399s20-gameplay/ObserverForces399s20.java"
ECONOMY = JAVA.with_name("ObserverEconomy399s20.java")
PROBE = ROOT / "tests/v399s20/ObserverForcesProbe.java"
PACKAGE = "age.of.civilizations2.jakowski.lukasz."
API = ROOT.parent / "scratch/v399s19/api.jar"
WHOLE = ROOT.parent / "scratch/v399s20/whole19.jar"
LIB = ROOT.parent / "scratch/v399s18/lib"


def jdk(tool):
    paths = [Path(os.environ["JAVA_HOME"]) / "bin"] if os.getenv("JAVA_HOME") else []
    paths.extend((ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
    path = os.pathsep.join([*map(str, paths), os.environ["PATH"]])
    return shutil.which(tool, path=path) or tool


class Forces(unittest.TestCase):
    def test_source(self):
        source = JAVA.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?|systemJournal|Notice|[Ee]vent|logSummary")
        self.assertNotRegex(source, r"IndustryRules\.country|DivisionRuntime\.state|NavalRules\.state"
                                    r"|Equipment\.(sync|ensure)|ensureLists|getManPower|SeaBattle\.status")
        for field in (".divisions", ".armySlots", ".armyMembers", ".battlePlans", ".recruits",
                      ".orders", ".persistedNaval", ".fleets", ".voyages", ".unplacedFleets"):
            self.assertIn(field, source)

    def test_snapshot(self):
        if not API.is_file():
            self.skipTest("pass --api to check the v399s19 ABI")
        with tempfile.TemporaryDirectory() as tmp:
            compile_java = [jdk("javac"), "--release", "8", "-encoding", "UTF-8", "-d", tmp]
            subprocess.run([*compile_java, "-cp", API, ECONOMY, JAVA], check=True)
            bytecode = subprocess.check_output([jdk("javap"), "-p", "-c", "-cp", tmp,
                                                PACKAGE + JAVA.stem], encoding="utf-8")
            # iastore is used only for the local battalion counters.
            self.assertNotRegex(bytecode, r"\b(?:putfield|putstatic|[adflbcs]astore)\b")
            if not WHOLE.is_file() or not LIB.is_dir():
                self.skipTest("pass --whole-jar and --lib to exercise real game data")
            subprocess.run([*compile_java, "-cp", os.pathsep.join([tmp, str(API)]), PROBE], check=True)
            runtime = os.pathsep.join([tmp, str(WHOLE), str(LIB / "*")])
            subprocess.run([jdk("java"), "-ea", "-cp", runtime, PACKAGE + PROBE.stem], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--api", type=Path, default=API)
    parser.add_argument("--whole-jar", type=Path, default=WHOLE)
    parser.add_argument("--lib", type=Path, default=LIB)
    args, rest = parser.parse_known_args()
    API, WHOLE, LIB = args.api, args.whole_jar, args.lib
    unittest.main(argv=[sys.argv[0]] + rest)
