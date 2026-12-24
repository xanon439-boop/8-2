"""Check the AI hook. Add --smali for the actual tree or --jar and --gdx
for a complete v399s19 or v399s20 DEX translated by dex2jar and a LibGDX jar.
"""
import argparse
from hashlib import sha256
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s20_ai as ai

SMALI = JAR = GDX = None
SRC = ROOT / "src/v399s20-gameplay/AiBreakthrough399s20.java"


class Hook(unittest.TestCase):
    def replay(self, original):
        patched = original.replace(ai.OLD, ai.NEW)
        self.assertEqual(ai.patch(original), patched)
        self.assertEqual(ai.patch(patched), patched)
        for source, call in ((original, ai.OLD), (patched, ai.NEW)):
            for invalid in (source.replace(call, ""),
                            source.replace(call, call + "\n" + call),
                            source.replace(call, call.replace("v3", "v2")),
                            source.replace(call, call.replace("invoke-static", "invoke-virtual")),
                            source.replace(ai.SIG, ai.SIG + "X"),
                            source.replace(".method public static " + ai.SIG + "\n    .registers 9",
                                           ".method public static " + ai.SIG + "\n    .registers 10"),
                            source + "\n" + ai.NEW):
                with self.assertRaises(ValueError):
                    ai.patch(invalid)
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp) / ai.PKG
            folder.mkdir(parents=True)
            f = folder / (ai.OWNER + ".smali")
            for nl in ("\n", "\r\n"):
                f.write_bytes(original.replace("\n", nl).encode())
                ai.patch_all(Path(tmp))
                self.assertEqual(f.read_bytes(), patched.replace("\n", nl).encode())
                with patch.object(Path, "write_bytes", side_effect=AssertionError("second write")):
                    ai.patch_all(folder)

    def test_parser(self):
        method = (f".method public static {ai.SIG}\n    .registers 9\n"
                  f"{ai.OLD}\n    return-object v1\n.end method")
        with patch.object(ai, "ORIGINAL_SHA256", sha256(method.encode()).hexdigest()):
            self.replay(f".class public final L{ai.PKG}/{ai.OWNER};\n\n{method}\n")

    def test_source(self):
        source = SRC.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?")
        self.assertEqual(source.count("AiAssault288.attack("), 1)
        self.assertIn("AiAssault288.attack(civ, available)", source)
        self.assertNotRegex(source, r"attackers\.(remove|clear|add|set|sort)")
        self.assertEqual(source.count("ArmyStock399s20.ready("), 1)
        self.assertEqual(source.count("BattlePlans.coordinated("), 1)
        self.assertEqual(source.count("AiSupplyPlanner399s13.recordAssaultOrder("), 1)
        self.assertNotIn("DivisionModel.order(", source)

    def test_tree(self):
        if SMALI is None:
            self.skipTest("pass --smali to replay the actual method")
        root = SMALI / ai.PKG if (SMALI / ai.PKG).is_dir() else SMALI
        source = (root / (ai.OWNER + ".smali")).read_text(encoding="utf-8")
        self.replay(source.replace(ai.NEW, ai.OLD))
        helper = root / "AiBreakthrough399s20.smali"
        if helper.exists():
            self.assertEqual(source.count(ai.NEW), 1)
            body = helper.read_text(encoding="utf-8")
            self.assertIn(".method public static attack(ILjava/util/List;)I", body)
            self.assertEqual(body.count("AiAssault288;->attack(ILjava/util/List;)I"), 1)
            self.assertEqual(body.count("ArmyStock399s20;->ready("), 1)
            self.assertEqual(body.count("BattlePlans;->coordinated("), 1)
            self.assertEqual(body.count("AiSupplyPlanner399s13;->recordAssaultOrder("), 1)

    def test_dex_orders(self):
        if JAR is None:
            self.skipTest("pass --jar and --gdx to simulate the actual game code")
        self.assertIsNotNone(GDX, "provide --gdx with --jar")
        cp = os.pathsep.join(map(str, (JAR, GDX)))
        bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        bins.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(bins)) or name

        fx = ROOT / "tests/v399s20"
        with ZipFile(JAR) as archive:
            version = "20" if ai.PKG + "/AiBreakthrough399s20.class" in archive.namelist() else "19"
        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                            "-d", tmp, fx / "AiOrderProbe.java", fx / "ai_host.java"], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp + os.pathsep + cp,
                            ai.PKG.replace("/", ".") + ".AiOrderProbe", version], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--jar", type=Path)
    parser.add_argument("--gdx", type=Path)
    args, rest = parser.parse_known_args()
    SMALI, JAR, GDX = args.smali, args.jar, args.gdx
    unittest.main(argv=[sys.argv[0]] + rest)
