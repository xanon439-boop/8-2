#!/usr/bin/env python3
import json
from pathlib import Path
from subprocess import run
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
from zipfile import ZIP_STORED, ZipFile

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "scripts"))

from check_kr_scenario import Report, check, check_release_dependencies, json_data, release_layout
from package_v399s5_party import read_catalog
from package_v399s6 import scenario_payload, shared_payload


class ReleaseDependenciesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.scenario, rules, focuses = scenario_payload()
        cls.shared, cls.studio = shared_payload(rules, focuses)

    def findings(self, members, flavor, diagnostic=None):
        with TemporaryDirectory() as folder:
            path = Path(folder) / "check.zip"
            with ZipFile(path, "w", compression=ZIP_STORED) as archive:
                for member, data in members.items():
                    archive.writestr(member, data)
            self.assertEqual(release_layout(path), flavor)
            report = Report()
            check_release_dependencies(report, path, flavor)
            if diagnostic:
                result = run([sys.executable, "-B", ROOT / "scripts/check_kr_scenario.py", path],
                             capture_output=True, text=True, check=False)
                self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
                self.assertIn(diagnostic, result.stdout)
            return report.findings

    def test_studio_checks_the_supplied_political_reference(self):
        original = {**self.scenario, **self.studio}
        self.assertEqual(self.findings(original, "studio"), [])
        self.assertEqual(self.findings({name.removeprefix("assets/"): data for name, data in original.items()}, "studio"), [])
        path = "assets/frontline/political_rules.json"
        politics = json_data(original[path], comments=True)
        politics["parties"]["civic_allaince"] = politics["parties"].pop("civic_alliance")
        changed = {**original, path: json.dumps(politics).encode()}
        self.assertTrue(any("civic_allaince" in row[2] for row in self.findings(changed, "studio", "civic_allaince")))

    def test_declared_assets_are_verified_in_game_and_optional_catalogs_are_supported_in_studio(self):
        game = {"classes.dex": b"fixture", **self.shared,
                **{"assets/map/Earth/scenarios/" + name: data for name, data in self.scenario.items()}}
        self.assertEqual(self.findings(game, "game"), [])
        page = "assets/frontline/focus392/atlas29.png"
        game.pop(page)
        self.assertTrue(any(row[1] == page for row in self.findings(game, "game", "缺少国策图集 PNG")))
        runtime = {"classes.dex": b"fixture", **self.shared}
        self.assertEqual(self.findings(runtime, "runtime"), [])
        runtime.pop("assets/frontline/advisors.json")
        self.assertTrue(any(row[1].endswith("advisors.json") for row in self.findings(runtime, "runtime")))

        studio = {**self.scenario, **self.studio}
        config = "kaissreich/kaissreich_RULES.json"
        rules = json_data(studio[config])
        rules["catalogs"]["parties"] = json_data(studio.pop("assets/frontline/parties.json"), comments=True)
        rules["catalogs"]["politicalRules"] = False
        studio.pop("assets/frontline/political_rules.json")
        studio[config] = json.dumps(rules).encode()
        self.assertEqual(self.findings(studio, "studio"), [])

    def test_existing_party_packager_matches_game_root_types(self):
        with TemporaryDirectory() as folder:
            rules = Path(folder) / "political_rules.json"
            rules.write_text('{"parties":{},"families":{}}')
            with self.assertRaisesRegex(ValueError, "defaults"):
                read_catalog(rules)
            parties = rules.with_name("parties.json")
            parties.write_text('{"parties":[],"countries":[]}')
            with self.assertRaisesRegex(ValueError, "countries"):
                read_catalog(parties)
            for path in (rules, parties):
                original = self.shared["assets/frontline/" + path.name]
                path.write_bytes(original)
                self.assertEqual(read_catalog(path), original)

    def test_native_scenario_does_not_need_the_checkout_but_checks_its_event_links(self):
        with TemporaryDirectory() as folder:
            path = Path(folder) / "native.zip"
            rules = "kaissreich/kaissreich_RULES.json"
            for broken in (False, True):
                members = dict(self.scenario)
                if broken:
                    members[rules] = members[rules].replace(b"kr_rus_land_reform_result_0", b"missing_land_result")
                with ZipFile(path, "w", compression=ZIP_STORED) as archive:
                    for member, data in members.items():
                        archive.writestr(member, data)
                self.assertIsNone(release_layout(path))
                report = Report()
                with patch("check_kr_scenario.ROOT", Path(folder) / "no-checkout"):
                    check(report, path, None)
                if broken:
                    self.assertTrue(any("missing_land_result" in row[2] for row in report.findings))
                else:
                    self.assertEqual(report.findings, [])


if __name__ == "__main__":
    unittest.main()
