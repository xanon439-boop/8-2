"""Country snapshots on the v399s19 ABI, with real serialized country and project data."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/v399s20-gameplay/ObserverCountry399s20.java"
PROBE = ROOT / "tests/v399s20/ObserverCountryProbe.java"
PACKAGE = "age.of.civilizations2.jakowski.lukasz."
API = ROOT.parent / "scratch/v399s19/api.jar"
WHOLE = ROOT.parent / "scratch/v399s20/whole19.jar"
GDX = None


def jdk(tool):
    bins = [Path(os.environ["JAVA_HOME"]) / "bin"] if os.getenv("JAVA_HOME") else []
    bins.extend((ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
    return shutil.which(tool, path=os.pathsep.join([*map(str, bins), os.environ["PATH"]])) or tool


class Country(unittest.TestCase):
    def test_read_only(self):
        source = JAVA.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?|[Ee]vent|[Nn]otice|resultText|systemJournal|[Rr]eceipt")
        self.assertNotRegex(source, r"get(CurrentCiv|Relation|DefensivePact|Truce|Guarantee|NonAggressionPact|MilitaryAccess|ManPower)\(")
        self.assertNotRegex(source, r"IndustryRules\.country|FocusTrees\.(state|treeFor)|Research\.state|PoliticalPower\.get|PartyPolitics\.state")
        self.assertIn("FocusTrees.sessionGame == CFG.game", source)
        self.assertIn("Advisors.sessionGame == CFG.game", source)

    def test_snapshot(self):
        if not API.is_file():
            self.skipTest("pass --api for the v399s19 ABI")
        with tempfile.TemporaryDirectory() as tmp:
            javac = [jdk("javac"), "--release", "8", "-encoding", "UTF-8", "-d", tmp, "-cp"]
            subprocess.run([*javac, str(API), JAVA], check=True)
            bytecode = subprocess.check_output([jdk("javap"), "-p", "-c", "-cp", tmp,
                                                PACKAGE + JAVA.stem], encoding="utf-8")
            self.assertNotRegex(bytecode, r"\b(?:putfield|putstatic|[a-z]astore)\b")
            if not WHOLE.is_file():
                self.skipTest("pass --whole-jar for executable v399s19 records")
            subprocess.run([*javac, os.pathsep.join([tmp, str(API)]), PROBE], check=True)
            # The JVM can resolve libGDX types while verifying CatalogFilesAuthority
            # even though the probe uses only its in-memory research filter.
            runtime = [tmp, str(WHOLE)]
            gdx = GDX or WHOLE.with_name("gdx.jar")
            if GDX is None and not gdx.is_file():
                gdx = ROOT.parent / "scratch/v399s20/d2j/gdx.jar"
            if GDX is not None or gdx.is_file():
                self.assertTrue(gdx.is_file(), f"Missing --gdx jar: {gdx}")
                runtime.append(str(gdx))
            subprocess.run([jdk("java"), "-ea", "-cp", os.pathsep.join(runtime),
                            PACKAGE + PROBE.stem], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--api", type=Path, default=API)
    parser.add_argument("--whole-jar", type=Path, default=WHOLE)
    parser.add_argument("--gdx", type=Path, help="libGDX core jar for the runtime probe")
    args, remaining = parser.parse_known_args()
    API, WHOLE, GDX = args.api, args.whole_jar, args.gdx
    unittest.main(argv=[sys.argv[0]] + remaining)
