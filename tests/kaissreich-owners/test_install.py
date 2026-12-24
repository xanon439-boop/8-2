"""Install/repair fixtures using the released Earth6596e scenario."""
import hashlib
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from zipfile import ZipFile

REPO = Path(__file__).resolve().parents[2]
SOURCE = REPO / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
sys.dont_write_bytecode = True
sys.path.insert(0, str(REPO / "scripts"))
import install_kaissreich_owners as installer


class InstallTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with ZipFile(SOURCE) as archive:
            cls.members = installer.zip_members(archive)
            cls.tags, cls.owners, cls.donor_bytes = installer.owner_source(archive, cls.members)

    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.workspace = Path(work.name)

    def root(self, name, populated=False):
        root = self.workspace / name / "map/Earth/scenarios"
        root.mkdir(parents=True)
        if populated:
            with ZipFile(SOURCE) as archive:
                for member in self.members.values():
                    archive.extract(member, root)
        return root

    def install(self, *roots, options=()):
        command = [sys.executable, "-B", str(REPO / "scripts/install_kaissreich_owners.py"),
                   "--source", str(SOURCE)]
        for root in roots:
            command.extend(("--scenarios", str(root)))
        return subprocess.run([*command, *options], capture_output=True, text=True)

    def test_new_scenario_and_index(self):
        root = self.root("APK assets")
        index = root / installer.INDEX
        existing = "東方;été;\r\n".encode()
        index.write_bytes(existing)
        run = self.install(root)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual("東方;été;kaissreich;\r\n".encode(), index.read_bytes())
        for path in self.members:
            self.assertTrue((root / "kaissreich" / path).is_file())
        source_sha = "77974e04f05e1e2f44834ab3615b313962e028e2b03d8f17e4328e2b05762440"
        self.assertEqual(source_sha, hashlib.sha256((root / "kaissreich/kaissreich_PD").read_bytes()).hexdigest())

    def test_explicit_migrations_preserve_other_neutral_rows_and_main(self):
        legacy = self.root("APK assets", populated=True)
        modern = self.root("device local", populated=True)
        legacy_owners = list(self.owners[:installer.LEGACY_COUNT])
        legacy_owners[0] = 2
        legacy_owners[1822] = 0
        modern_owners = list(self.owners)
        modern_owners[1] = 2
        modern_owners[1822] = 0
        modern_owners[4397] = 0
        modern_owners[5097] = 0
        modern_owners[5000] = 1
        cases = {
            legacy: (legacy_owners, legacy_owners[:1822] + [1] + legacy_owners[1823:] + self.owners[4397:]),
            modern: (modern_owners, modern_owners[:1822] + [1] + modern_owners[1823:4397]
                     + [self.owners[4397]] + modern_owners[4398:]),
        }
        before = {}
        for root, (owners, _) in cases.items():
            path = root / "kaissreich/kaissreich_PD"
            before[root] = installer.owner_stream(owners)
            path.write_bytes(before[root])
        other_files = {file: file.read_bytes() for root in cases for file in root.rglob("*")
                       if file.is_file() and file.name != installer.OWNER_FILE}

        run = self.install(*cases)
        self.assertEqual(1, run.returncode)
        self.assertIn("--extend-short", run.stderr)
        for root in cases:
            self.assertEqual(before[root], (root / "kaissreich/kaissreich_PD").read_bytes())
        options = ("--extend-short", "--repair-neutral", "1822", "--repair-neutral", "4397")
        run = self.install(*cases, options=options)
        self.assertEqual(0, run.returncode, run.stderr)
        for root, (_, expected) in cases.items():
            path = root / "kaissreich/kaissreich_PD"
            self.assertEqual(expected, installer.read_owners(path.read_bytes(), len(self.tags), path))
            backups = list(path.parent.glob("kaissreich_PD.before-owners-*.bak"))
            self.assertEqual(1, len(backups))
            self.assertEqual(before[root], backups[0].read_bytes())
        self.assertEqual(other_files, {file: file.read_bytes() for file in other_files})
        before = {file: file.stat().st_mtime_ns for file in self.workspace.rglob("*") if file.is_file()}
        run = self.install(*cases, options=options)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(before, {file: file.stat().st_mtime_ns for file in before})

    def test_wrong_map_main_is_preserved_even_with_explicit_migration(self):
        root = self.root("Earth 4397", populated=True)
        main = root / "kaissreich/kaissreich"
        main.write_bytes((REPO / "release/kaissreich/kaissreich").read_bytes())
        path = root / "kaissreich/kaissreich_PD"
        before = installer.owner_stream(self.owners[:installer.LEGACY_COUNT])
        path.write_bytes(before)
        run = self.install(root, options=("--extend-short",))
        self.assertEqual(1, run.returncode)
        self.assertIn("Earth 4397", run.stderr)
        self.assertEqual(before, path.read_bytes())
        self.assertFalse(list(path.parent.glob("*.bak")))

    def test_full_table_without_editor_marker_is_used_as_written(self):
        root = self.root("custom", populated=True)
        path = root / "kaissreich/kaissreich_PD"
        owners = list(self.owners)
        for province in (1822, 5097):
            self.assertGreater(owners[province], 0)
            owners[province] = 0
        before = installer.owner_stream(owners)
        path.write_bytes(before)
        run = self.install(root)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(before, path.read_bytes())
        self.assertFalse(list(path.parent.glob("*.bak")))

    def test_explicit_migration_matches_reordered_country_slots(self):
        root = self.root("reordered", populated=True)
        main = root / "kaissreich/kaissreich"
        first, second = self.tags[73], self.tags[126]

        def encoded(tag):
            raw = tag.encode("utf-8")
            return b"\x74" + len(raw).to_bytes(2, "big") + raw

        source = main.read_bytes()
        self.assertEqual(1, source.count(encoded(first)))
        self.assertEqual(1, source.count(encoded(second)))
        placeholder = b"\x00ROSTER_SWAP\x00"
        main.write_bytes(source.replace(encoded(first), placeholder).replace(encoded(second), encoded(first))
                         .replace(placeholder, encoded(second)))
        remapped = [127 if owner == 74 else 74 if owner == 127 else owner for owner in self.owners]
        path = root / "kaissreich/kaissreich_PD"
        path.write_bytes(installer.owner_stream(remapped[:installer.LEGACY_COUNT]))
        run = self.install(root, options=("--extend-short",))
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(remapped, installer.read_owners(path.read_bytes(), len(self.tags), path))

    def test_mismatched_roster_prevents_writes_to_all_roots(self):
        fresh = self.root("fresh")
        wrong = self.root("wrong roster", populated=True)
        main = wrong / "kaissreich/kaissreich"
        tag = b"\x74\x00\x07GER_" + "保".encode()
        data = main.read_bytes()
        self.assertEqual(1, data.count(tag))
        main.write_bytes(data.replace(tag, tag.replace(b"GER_", b"XYZ_")))
        run = self.install(fresh, wrong)
        self.assertEqual(1, run.returncode)
        self.assertIn("国家槽位", run.stderr)
        self.assertEqual([], list(fresh.iterdir()))

    def test_keeps_neutral_provinces_from_marked_editor_save(self):
        root = self.root("edited", populated=True)
        path = root / "kaissreich/kaissreich_PD"
        before = (Path(__file__).parent / "fixtures/edited-neutral_PD").read_bytes()
        owners = installer.read_owners(before, len(self.tags), path)
        for province in (1822, 5468):
            self.assertEqual(0, owners[province])
            self.assertGreater(self.owners[province], 0)
        path.write_bytes(before)
        run = self.install(root)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(before, path.read_bytes())
        self.assertFalse(list(path.parent.glob("*.bak")))

    def test_repair_reuses_original_zip_bytes_and_keeps_padded_index(self):
        root = self.root("padded", populated=True)
        index = root / installer.INDEX
        padded = b"other;\r\nkaissreich ;\r\n"
        index.write_bytes(padded)
        owners = root / "kaissreich/kaissreich_PD"
        owners.write_bytes(installer.owner_stream(self.owners[:4397]))
        run = self.install(root, options=("--extend-short",))
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(padded, index.read_bytes())
        self.assertEqual(self.donor_bytes, owners.read_bytes())

        (root / "\r\nkaissreich ").mkdir()
        run = self.install(root)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(b"other;\r\nkaissreich ;kaissreich;\r\n", index.read_bytes())

    def test_partial_same_name_directory_is_preserved(self):
        root = self.root("partial")
        scenario = root / "kaissreich"
        scenario.mkdir()
        sentinel = scenario / "my-notes"
        sentinel.write_text("preserve", encoding="utf-8")
        run = self.install(root)
        self.assertEqual(1, run.returncode)
        self.assertEqual("preserve", sentinel.read_text(encoding="utf-8"))
        self.assertEqual([sentinel], list(scenario.iterdir()))
        self.assertFalse((root / installer.INDEX).exists())

    def test_registered_minimal_local_overlay_can_be_repaired(self):
        root = self.root("valid local overlay")
        scenario = root / installer.TAG
        scenario.mkdir()
        with ZipFile(SOURCE) as archive:
            for name in installer.LOCAL_FILES:
                (scenario / name).write_bytes(archive.read(f"kaissreich/{name}"))
        path = scenario / installer.OWNER_FILE
        path.write_bytes(installer.owner_stream(self.owners[:installer.LEGACY_COUNT]))
        run = self.install(root, options=("--extend-short",))
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(self.donor_bytes, path.read_bytes())
        self.assertFalse((scenario / "kaissreich_A").exists())

    def test_missing_owner_file_is_restored_to_an_identified_scenario(self):
        root = self.root("missing owner file", populated=True)
        owners = root / installer.TAG / installer.OWNER_FILE
        owners.unlink()
        run = self.install(root)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(self.donor_bytes, owners.read_bytes())
        self.assertFalse(list(owners.parent.glob("*.bak")))


if __name__ == "__main__":
    unittest.main()
