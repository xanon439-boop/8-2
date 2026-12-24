"""Verify spectator economics against the v399s19 ABI and the real game ledgers."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/v399s20-gameplay/ObserverEconomy399s20.java"
PROBE = ROOT / "tests/v399s20/ObserverEconomyProbe.java"
PACKAGE = "age.of.civilizations2.jakowski.lukasz."
API = ROOT.parent / "scratch/v399s19/api.jar"
WHOLE = ROOT.parent / "scratch/v399s20/whole19.jar"


def jdk(tool):
    paths = [Path(os.environ["JAVA_HOME"]) / "bin"] if os.getenv("JAVA_HOME") else []
    paths.extend((ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
    path = os.pathsep.join([*map(str, paths), os.environ["PATH"]])
    return shutil.which(tool, path=path) or tool


class Economy(unittest.TestCase):
    def test_source(self):
        source = JAVA.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?|事件|完成|systemJournal|Notice|[Ee]vent")
        self.assertNotRegex(source, r"IndustryRules\.country|Equipment\.ensure|CampaignTrade\.current")
        self.assertIn("IndustryRules.indexedGame == CFG.game", source)
        self.assertIn("site.controller == civ", source)

    def test_snapshot(self):
        if not API.is_file():
            self.skipTest("pass --api to compile against the v399s19 ABI")
        with tempfile.TemporaryDirectory() as tmp:
            compile_java = [jdk("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-cp", str(API), "-d", tmp]
            # Compile separately so the test shell cannot mask an ABI mismatch.
            subprocess.run([*compile_java, JAVA], check=True)
            bytecode = subprocess.check_output([jdk("javap"), "-p", "-c", "-cp", tmp,
                                                PACKAGE + JAVA.stem], encoding="utf-8")
            self.assertNotRegex(bytecode, r"\b(?:putfield|putstatic|[a-z]astore)\b")
            if not WHOLE.is_file():
                self.skipTest("pass --whole-jar to exercise the v399s19 data classes")
            subprocess.run([jdk("javac"), "--release", "8", "-encoding", "UTF-8", "-cp",
                            os.pathsep.join([tmp, str(API)]), "-d", tmp, PROBE], check=True)
            subprocess.run([jdk("java"), "-ea", "-cp", os.pathsep.join([tmp, str(WHOLE)]),
                            PACKAGE + PROBE.stem], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--api", type=Path, default=API)
    parser.add_argument("--whole-jar", type=Path, default=WHOLE)
    args, rest = parser.parse_known_args()
    API, WHOLE = args.api, args.whole_jar
    unittest.main(argv=[sys.argv[0]] + rest)
