"""Offline v399s18 checks. Supply build --keep-smali trees for bytecode checks.

python -B tests/test_v399s18.py [--smali S18 [--baseline S17]]
"""
import argparse
from contextlib import redirect_stdout
import importlib
import io
import json
from pathlib import Path
import re
import struct
import sys
import unittest
from unittest.mock import patch
import zlib

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "assets/UI"
PKG = Path("age/of/civilizations2/jakowski/lukasz")
NEW = {"CounterStyle399s18", "MapLabels399s18", "Panel399s18"}
SOURCES = {"v399s16-visual": {"Visual399s16", "MapVisual399s16"},
           "v399s17-mapstyle": {"MapStyle399s17"}, "v399s18-visual": NEW}
SMALI = BASELINE = None


class Assets(unittest.TestCase):
    def test_sources_and_settings(self):
        sources = {}
        for folder, names in SOURCES.items():
            for name in names:
                text = (ROOT / "src" / folder / (name + ".java")).read_text(encoding="utf-8")
                self.assertIn("class " + name, text)
                self.assertNotRegex(text, r"->|::|\ufffd|\?\?", name)
                sources[name] = text

        # Each config lists its boolean switches followed by numeric controls.
        configs = {
            "v399s18_visual/counters.json": ("enabled frontlines", ""),
            "v399s18_visual/labels.json": ("enabled", ""),
            "v399s18_visual/panel.json": ("enabled leader_frame cabinet focus_strip spirits", ""),
            "v399s16_visual/visual_overhaul_config.json": (
                "enabled hud_steel_skin fuel_gauge_overhaul army_dock_overhaul "
                "turn_panel_overhaul map_vignette_enabled",
                "map_vignette_alpha map_warm_paper_tint brass_accent_alpha"),
            "v399s17_mapstyle/map_style_config.json": (
                "enabled political relief border navy_ocean city_lights",
                "saturation political_alpha_far political_alpha_near relief_min_alpha relief_max_alpha "
                "paper_strength_mul border_alpha_mul prov_border_alpha_mul ocean_glint_mul "
                "light_density_far light_density_mid light_density_near light_size_mul light_halo_alpha_mul"),
        }
        max_values = {"paper_strength_mul": 2, "border_alpha_mul": 2, "prov_border_alpha_mul": 2,
                      "light_halo_alpha_mul": 2, "light_size_mul": 1.5}
        for path, (flags, numbers) in configs.items():
            with self.subTest(config=path):
                data = json.loads((UI / path).read_text(encoding="utf-8"))
                self.assertIsInstance(data, dict)
                readers = "".join(s for s in sources.values() if Path(path).name in s)
                self.assertEqual(set(data), set(flags.split() + numbers.split()))
                for key, value in data.items():
                    self.assertIn('"' + key + '"', readers)
                    if key in flags.split():
                        self.assertIs(type(value), bool, key)
                    else:
                        self.assertIn(type(value), (int, float), key)
                        self.assertTrue(0 <= value <= max_values.get(key, 1), key)
                if path.endswith("map_style_config.json"):
                    self.assertLessEqual(data["political_alpha_near"], data["political_alpha_far"])
                    self.assertLessEqual(data["relief_min_alpha"], data["relief_max_alpha"])
                    self.assertLessEqual(data["light_density_far"], data["light_density_mid"])
                    self.assertLessEqual(data["light_density_mid"], data["light_density_near"])

    def test_png(self):
        sizes = {"hud_steel_bar": (512, 64), "hud_nav_btn": (192, 64),
                 "hud_army_card": (256, 96), "hud_turn_btn": (256, 80),
                 "menu_panel": (512, 512), "dispatch_paper": (512, 512),
                 "loading_bar": (512, 64), "startup_crest": (512, 128)}
        for name, size in sizes.items():
            with self.subTest(png=name):
                folder = "v399s16_visual" if name.startswith("hud_") else "v399s9_panel"
                png = (UI / folder / ("hoi4_" + name + ".png")).read_bytes()
                self.assertTrue(png.startswith(b"\x89PNG\r\n\x1a\n\0\0\0\rIHDR"))
                color = 6 if name == "startup_crest" else 2
                self.assertEqual(struct.unpack_from(">IIBBBBB", png, 16), (*size, 8, color, 0, 0, 0))
                pos, tags = 8, []
                while pos < len(png):
                    count, tag = struct.unpack_from(">I4s", png, pos)
                    tags.append(tag)
                    end = pos + 8 + count
                    self.assertEqual(zlib.crc32(png[pos+4:end]), struct.unpack_from(">I", png, end)[0])
                    pos = end + 4
                self.assertEqual(tags[-1], b"IEND")
                self.assertIn(b"IDAT", tags)


# Each negative test corrupts a single instruction in a different patch domain.
DRIFT = {
    "v399s16_visual": ("Command376", "Visual399s16;->drawArmyCardPlate"),
    "v399s17_mapstyle": ("CityLights399a", "cmpl-float v12, v1, v12"),
    "v399s18_counters": ("DivisionCounters", "CounterStyle399s18;->equipment"),
    "v399s18_labels": ("Civilization_Region", "MapLabels399s18;->draw"),
    "v399s18_ui": ("CountryPanelChrome399s9", "Panel399s18;->focus"),
}


class Bytecode(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if not SMALI:
            raise unittest.SkipTest("supply --smali to verify the build")
        with patch.object(sys, "path", [str(ROOT / "scripts"), *sys.path]):
            cls.patches = {k: importlib.import_module(k).patch_all for k in DRIFT}

    def source(self, owner):
        return (SMALI / PKG / (owner + ".smali")).read_text(encoding="utf-8")

    def test_hooks(self):
        # Check both call multiplicity and resolution against the compiled static method.
        expected = {
            "Visual399s16": {
                "Command376": "drawArmyCardPlate " * 3,
                "CommandHud326": "drawSteelBar drawTurnButton turnSurface drawOutlineTab outlineSurface",
                "CommandDrawer$Button": "drawNavButton", "FormationDockUi": "drawArmyCard drawEmptyArmyCard",
                "Decide358": "drawFuelGauge", "Alert397x": "drawAlertPill", "ArmyDesk": "drawSteelBar",
            },
            "MapVisual399s16": {"AoCGame": "drawScreenOverlay"},
            "MapStyle399s17": {
                "Map382": "outerWidth innerWidth innerColor outerColor glowScale innerAlpha "
                          "provinceAlpha politicalFragmentShader",
                "Map394": "oceanFragmentShader", "Relief394": "reliefAlpha", "Light397": "beginLights",
                "CityLights399a": "isCityLights cityDrawFade cityDiameter cityHalo satelliteCount satelliteAlpha",
            },
            "CounterStyle399s18": {
                "DivisionCounters": "shadow frame face divider rim rim stack organization equipment",
                "UprightCounters": "selection", "BattlePlans": "front",
            },
            "MapLabels399s18": {"Civilization_Region": "ink draw ink draw"},
            "Panel399s18": {
                "CountryPanelLive399s9": "leader cabinet", "CountryPanelChrome399s9": "focus",
                "CountrySpirits$View": "spirits",
            },
        }
        for target, callers in expected.items():
            methods = {line.split()[-1] for line in self.source(target).splitlines()
                       if line.startswith(".method ") and " static " in line and " private " not in line}
            pattern = rf"invoke-static[^\n]+ L{PKG.as_posix()}/{target};->(\S+)"
            for owner, names in callers.items():
                with self.subTest(owner=owner, target=target):
                    calls = re.findall(pattern, self.source(owner))
                    self.assertCountEqual((c.split("(")[0] for c in calls), names.split())
                    self.assertEqual(set(calls) - methods, set())

        fade_branch = (r"cityDrawFade\(FIF\)F\s+move-result v1\s+const/4 v12, 0x0\s+"
                       r"cmpl-float v12, v1, v12\s+if-gtz v12, :mapstyle_city_visible")
        self.assertTrue(re.search(fade_branch, self.source("CityLights399a")),
                        "CityLights399a must compare the float fade before branching")

    def test_replay_and_drift(self):
        # All five patchers use Path.read/write_bytes or read/write_text.
        raw_open = Path.open
        changed = None

        def read_only(path, mode="r", *a, **kw):
            if mode not in ("r", "rb"):
                self.fail(f"Unexpected write to {path}")
            if path == changed:
                return io.BytesIO(bad.encode()) if mode == "rb" else io.StringIO(bad)
            return raw_open(path, mode, *a, **kw)

        with patch.object(Path, "open", read_only), redirect_stdout(io.StringIO()):
            for _ in range(2):
                for apply in self.patches.values():
                    apply(SMALI)
            for name, (owner, anchor) in DRIFT.items():
                with self.subTest(module=name):
                    text = self.source(owner)
                    self.assertIn(anchor, text)
                    bad = text.replace(anchor, anchor + "_invalid", 1)
                    changed = SMALI / PKG / (owner + ".smali")
                    with self.assertRaises(ValueError):
                        self.patches[name](SMALI)
                    changed = None

    def test_baseline(self):
        if not BASELINE:
            self.skipTest("supply --baseline for full s17 comparison")

        def inventory(root):
            return {p.relative_to(root) for p in root.rglob("*.smali")}

        def paths(names):
            return {PKG / (n + ".smali") for n in names}

        before, after = inventory(BASELINE), inventory(SMALI)
        self.assertEqual(len(before), 9634, "Expected the full pinned v399s17 tree")
        self.assertEqual(after - before, paths(NEW))
        self.assertFalse(before - after, before - after)
        java = paths({"Visual399s16", "MapVisual399s16", "MapStyle399s17", "MapStyle399s17$Config",
                      "MapStyle399s17$Lazy", "MapStyle399s17$Shader", "MapStyle399s17$1"})
        allowed = paths({"Command376", "CommandHud326", "Map382", "Relief394", "Light397",
                         "CityLights399a", "DivisionCounters", "UprightCounters", "BattlePlans",
                         "Civilization_Region", "CountryPanelLive399s9", "CountryPanelChrome399s9",
                         "CountrySpirits$View"})

        # Reconstruct the permitted smali edits from s17 without modifying either tree.
        edits = {}

        def capture(path, data, **kwargs):
            edits[path.relative_to(BASELINE)] = data.encode() if isinstance(data, str) else data

        with (patch.object(Path, "write_bytes", capture), patch.object(Path, "write_text", capture),
              redirect_stdout(io.StringIO())):
            for apply in self.patches.values():
                apply(BASELINE)
        self.assertEqual(set(edits), allowed)
        for path in sorted(after):
            new = (SMALI / path).read_bytes()
            old = (BASELINE / path).read_bytes() if path in before else b""
            if path in before and path not in java:
                self.assertTrue(new == edits.get(path, old), f"Unexplained changes to {path}")
            if old != new:
                self.assertTrue(b".implements Ljava/io/Serializable;" not in old + new, path)
                self.assertTrue(b"$$ExternalSyntheticLambda" not in new, path)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path, help="v399s18 build --keep-smali output")
    parser.add_argument("--baseline", type=Path, help="v399s17 build --keep-smali output")
    args = parser.parse_args()
    SMALI, BASELINE = args.smali, args.baseline
    if BASELINE and not SMALI:
        parser.error("--baseline requires --smali")
    unittest.main(argv=[sys.argv[0]], verbosity=2)
