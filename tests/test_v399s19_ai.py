"""Run the production AI planners on a simulated map. Pass the v399s19
--keep-smali tree as --smali to also replay and perturb both engine hooks.
"""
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
import v399s19_ally as ally
import v399s19_front as front

SMALI = None


class Planning(unittest.TestCase):
    def test_joint_scenarios(self):
        src = ROOT / "src/v399s19-gameplay"
        files = [src / "AiFront399s19.java", src / "AllyRelief399s19.java",
                 ROOT / "tests/v399s19/ReliefScenarios.java"]
        for path in files:
            self.assertNotRegex(path.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        bins.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(bins)) or name

        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", tmp, *files], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp,
                            front.PKG.replace("/", ".") + ".ReliefScenarios"], check=True)


class Hooks(unittest.TestCase):
    def setUp(self):
        if SMALI is None:
            self.skipTest("pass --smali to verify the patched tree")

    def replay(self, owner, patcher, hook, original, header):
        text = (SMALI / front.PKG / (owner + ".smali")).read_text(encoding="utf-8")
        self.assertEqual(text.count(hook), 1)
        self.assertEqual(text.count(header), 1)
        clean = text.replace(hook, original)
        self.assertEqual(patcher.patch(clean), text)
        self.assertEqual(patcher.patch(text), text)
        for bad in (text.replace(hook, hook + "\n" + hook),
                    text.replace(hook, hook.replace("invoke-static", "invoke-virtual")),
                    text.replace(header, header + "0"), clean.replace(header, header + "0")):
            with self.assertRaises(ValueError):
                patcher.patch(bad)
        return text

    def test_assault(self):
        text = self.replay("BattlePlans", front, front.NEW, front.OLD,
                           ".method static aiCore(I)V\n    .registers 9")
        body = text.split(".method static aiCore(I)V")[1].split(".end method")[0]
        self.assertEqual(body.count("Ai318;->prepare("), 1)
        self.assertLess(body.index("Ai318;->prepare("), body.index("Army333;->turn("))
        self.assertLess(body.index("AiLineCoverage290;->fill("), body.index(front.NEW))
        self.assertIn("AiFront399s19;->prepareAttack(ILjava/util/List;)Ljava/util/Set;"
                      "\n\n    move-result-object v3", body)
        self.assertIn("invoke-static {p0, v2, v3}, " + front.P + "FrontlineAi;->prepare(", body)
        with self.assertRaises(ValueError):
            front.patch(text.replace(front.NEW, front.NEW.replace("v2", "v1")))

    def test_relief(self):
        text = self.replay("Army333", ally, ally.HOOK, "", ally.METHOD + "\n    .registers 15")
        self.assertIn(".method static value(III)D", text)
        self.assertIn(ally.CIV + ally.HOOK + "\n    invoke-virtual {v0, v1}", text)
        self.assertIn("AllyRelief399s19;->handles(I)Z\n    move-result v2\n"
                      "    if-eqz v2, " + ally.LABEL + "\n    return-void", text)
        with self.assertRaises(ValueError):
            ally.patch(text.replace(ally.CIV + ally.HOOK, ally.HOOK + ally.CIV))

        # A two-file hook fixture omits the Java classes. Verify linkage as well
        # when testing the build's --keep-smali output.
        root = SMALI / front.PKG
        ai, relief = root / "AiFront399s19.smali", root / "AllyRelief399s19.smali"
        if ai.exists() or relief.exists():
            send = "send(ILjava/util/List;Ljava/util/Set;Ljava/util/List;)V"
            self.assertIn("AllyRelief399s19;->" + send, ai.read_text(encoding="utf-8"))
            body = relief.read_text(encoding="utf-8")
            self.assertIn(".method public static " + send, body)
            self.assertIn("Army333;->value(III)D", body)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    args, rest = parser.parse_known_args()
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0]] + rest)
