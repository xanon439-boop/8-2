"""Check either --keep-smali or a fresh disassembly of the delivered DEX."""
import argparse
import json
from pathlib import Path
import re
import sys
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s19_modes as modes

SMALI = None


def read(name):
    return (SMALI / (name + ".smali")).read_text(encoding="utf-8")


def method(source, name):
    bodies = re.findall(r"(?ms)^\.method [^\n]* " + name + r"\(.*?^\.end method$", source)
    if len(bodies) != 1:
        raise AssertionError("Expected one " + name)
    return bodies[0]


class Modes(unittest.TestCase):
    def test_source(self):
        src = (ROOT / "src/v399s19-gameplay/MapModes399s19.java").read_text(encoding="utf-8")
        self.assertNotRegex(src, r"->|::|\ufffd|\?\?")
        self.assertNotRegex(src, r"(setVisible|setActiveViewID|setCurrent|setCheckboxState)\(")
        self.assertEqual(src.count("sb.setColor(SAVED)"), 2)
        self.assertIn("font.setColor(FONT)", src)
        self.assertIn("setScale(sx, sy)", src)
        self.assertIn("HEADING.width + VALUE.width <= room", src)
        self.assertIn("w - close - pad", src)
        self.assertIn("Images.btn_close", src)
        config = "UI/v399s16_visual/visual_overhaul_config.json"
        self.assertIn(config, src)
        flags = json.loads((ROOT / "assets" / config).read_text(encoding="utf-8"))
        for key in ("enabled", "hud_steel_skin"):
            self.assertIs(type(flags[key]), bool)
            self.assertIn('getBoolean("' + key + '"', src)

    def setUp(self):
        if self._testMethodName != "test_source" and SMALI is None:
            self.skipTest("supply --smali for bytecode checks")

    def test_branch_targets(self):
        helper = read("MapModes399s19")
        for owner, name, _, new, _ in modes.TARGETS:
            source = read(owner)
            body = method(source, name)
            self.assertEqual(source.count(modes.HOOK), 1, owner)
            # A DEX round trip renames branch labels, but the same branch must
            # still terminate immediately before the correct native call.
            label = ":keep_pressure_399s19" if owner == "Game_Render" else ":native_modes_399s19"
            actual = re.search(r"if-(?:eq|ne)z v0, (:\w+)", body)[1]
            self.assertIn(new.replace(label, actual), body)
            self.assertEqual(body.count("\n    " + actual + "\n"), 1)
            signature = new.split(modes.HOOK)[1].splitlines()[0]
            self.assertIn(".method public static " + signature + "\n", helper)
        render = method(read("Game_Render"), "draw")
        order = ("Relief394;->draw", modes.HOOK, "Map394;->sea", "Map394;->clouds",
                 "Light397;->draw", "Map394;->capitals")
        offsets = [render.index(item) for item in order]
        self.assertEqual(offsets, sorted(offsets))
        self.assertEqual(render.count("Map394;->sea"), 1)

    def test_live_state(self):
        helper = read("MapModes399s19")
        callers = {method(helper, name) for name in ("pressure", "current", "title", "row",
                                                     "rect", "mode", "pixel", "inGame", "fit")}
        for body in callers:
            self.assertNotRegex(body, r"new-(instance|array)|filled-new-array")
        self.assertIn("->getInGameView()Z", method(helper, "inGame"))
        for item in ("Desk348;->navy:Z", "OccMap340;->active()Z", "Desk348;->observer()I",
                     "NavalPressureMap;->session:", "->enabled:Z"):
            self.assertIn(item, method(helper, "pressure"))
        classes = set(re.findall(r"instance-of .*?, " + modes.P + r"([^;]+);", method(helper, "mode")))
        self.assertEqual(classes, {"Menu_InGame_MapModes$" + n for n in "1234"} |
                         {"Desk348$Mode", "Stance354$Mode"})
        for name in ("current", "row"):
            self.assertIn("->getCheckboxState()Z", method(helper, name))
        current = method(helper, "current")
        self.assertIn("->getMenuElementsSize()", current)
        self.assertIn("->getVisible()", current)
        self.assertNotIn("InView", current)
        self.assertIn("->current(", method(helper, "title"))
        self.assertIn("->getClickable()Z", method(helper, "row"))
        self.assertIn("->getIsHovered()Z", method(helper, "row"))
        button = read("Button")
        self.assertLess(button.index("->drawButtonBG("), button.index("->drawCheckBox("))
        self.assertLess(button.index("->drawCheckBox("), button.index("->drawText("))
        self.assertIn("Desk348;->seaLayer(", method(read("OccMap340"), "land"))

    def test_patch_round_trip(self):
        installed, native = {}, {}
        for owner, _, old, new, _ in modes.TARGETS:
            path = SMALI / (owner + ".smali")
            text = read(owner)
            if new not in text:
                self.skipTest("original label names require --keep-smali")
            installed[path] = text.encode()
            native[path] = text.replace(new, old).encode()
        data = native.copy()
        with patch.object(Path, "read_bytes", lambda path: data[path]), \
                patch.object(Path, "write_bytes", lambda path, raw: data.__setitem__(path, raw)):
            modes.patch_all(SMALI)
            self.assertEqual(data, installed)
            modes.patch_all(SMALI)
            self.assertEqual(data, installed)
            last = SMALI / "Game_Render.smali"
            for bad in (installed[last], native[last].replace(b".registers 3", b".registers 4"),
                        installed[last].replace(b"if-nez v0, :keep_", b"if-eqz v0, :keep_")):
                data.update(native)
                data[last] = bad
                before = data.copy()
                with self.assertRaises(ValueError):
                    modes.patch_all(SMALI)
                self.assertEqual(before, data)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    args, other = parser.parse_known_args()
    SMALI = args.smali
    if SMALI and (SMALI / modes.PKG).is_dir():
        SMALI = SMALI / modes.PKG
    unittest.main(argv=[sys.argv[0], *other])
