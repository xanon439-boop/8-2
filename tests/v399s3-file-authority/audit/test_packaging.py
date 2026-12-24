import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "scripts"))
from install_kaissreich_owners import owner_stream, read_owners, scenario_roster
from package_kr_file_authority import PATCH, SCENARIO, SCENARIO_DIRECTORY, TAG


class Packaging(unittest.TestCase):
    def test_edits_survive_both_distributions_and_rejected_input_preserves_last_release(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source = root / "edited" / TAG
            release = root / "release"
            shutil.copytree(SCENARIO_DIRECTORY, source)
            tags, _ = scenario_roster((source / TAG).read_bytes(), TAG)
            province = source / (TAG + "_PD")
            owners = read_owners(province.read_bytes(), len(tags), province)
            owners[5097] = 0 if owners[5097] else 1
            province.write_bytes(owner_stream(owners))
            (source / (TAG + "_FOCUSES.json")).write_text('{"trees":{}}\n', encoding="utf-8")

            command = [sys.executable, "-B", ROOT / "scripts/package_kr_file_authority.py",
                       "--dex", ROOT / "release/classes.dex", "--output", release, "--scenario-directory", source]
            good = subprocess.run(command, capture_output=True, text=True)
            self.assertEqual(good.returncode, 0, good.stderr + good.stdout)
            with ZipFile(release / SCENARIO) as scenario, ZipFile(release / PATCH) as patch:
                for file in source.rglob("*"):
                    if file.is_file():
                        name = TAG + "/" + file.relative_to(source).as_posix()
                        self.assertEqual(scenario.read(name), file.read_bytes(), name)
                        self.assertEqual(patch.read("assets/map/Earth/scenarios/" + name), file.read_bytes(), name)

            hashes = (release / "SHA256SUMS.txt").read_bytes()
            last_scenario = (release / SCENARIO).read_bytes()
            (source / (TAG + "_CONTENT.json")).write_text("{", encoding="utf-8")
            bad = subprocess.run(command, capture_output=True, text=True)
            self.assertNotEqual(bad.returncode, 0)
            self.assertIn(TAG + "_CONTENT.json", bad.stdout)
            self.assertEqual((release / SCENARIO).read_bytes(), last_scenario)
            self.assertEqual((release / "SHA256SUMS.txt").read_bytes(), hashes)


if __name__ == "__main__":
    unittest.main()
