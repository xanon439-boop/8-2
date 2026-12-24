"""Synthetic APKs only. No extraction or execution."""
import contextlib
from hashlib import sha1, sha256
import io
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch
import warnings
from zipfile import ZipFile
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import audit_v399s23_apk as audit


def dex(classes):
    # Minimal string/type/class tables for the inventory reader.
    count = len(classes)
    data = bytearray(112 + 40 * count)
    data[:8] = b"dex\n035\0"
    struct.pack_into("<4I", data, 56, count, 112, count, 112 + 4 * count)
    struct.pack_into("<2I", data, 96, count, 112 + 8 * count)
    for i, cls in enumerate(classes):
        struct.pack_into("<I", data, 112 + 4 * i, len(data))
        struct.pack_into("<I", data, 112 + 4 * count + 4 * i, i)
        struct.pack_into("<I", data, 112 + 8 * count + 32 * i, i)
        name = f"Lage/of/civilizations2/jakowski/lukasz/{cls};".encode()
        data.extend(bytes([len(name)]) + name + b"\0")
    struct.pack_into("<III", data, 32, len(data), 112, 0x12345678)
    data[12:32] = sha1(data[32:]).digest()
    struct.pack_into("<I", data, 8, zlib.adler32(data[12:]))
    return bytes(data)


class ApkTest(unittest.TestCase):
    scenario_files = tuple("assets/map/Earth/scenarios/kaissreich/" + name for name in (
        "kaissreich_PD", "kaissreich_W", "events/kaissreich_E",
        "kaissreich_RAIL.json", "kaissreich_BOOKMARK.json",
    ))

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.apk = Path(tmp.name) / "game.apk"
        self.entries = {n: b"x" for n in audit.REQUIRED}
        self.entries.update({name: b"data" for name in self.scenario_files})
        self.entries.update({audit.PROVINCES + str(i): b"p" for i in range(6596)})
        for name in audit.CONFIGS | {audit.INFO, audit.OWNER}:
            self.entries[name] = (audit.ROOT / name).read_bytes()
        self.entries[audit.INDEX] = b"other;kaissreich;"
        self.entries["res/icon.png"] = b"icon"
        for lib in audit.LIBS:
            self.entries["lib/arm64-v8a/" + lib] = b"\x7fELF\x02\x01" + bytes(12) + b"\xb7\0"
        self.entries["classes.dex"] = dex(audit.CLASSES)
        self.entries["classes2.dex"] = dex(["Spirit"])
        refs = {k: {"sample": sha256(v).hexdigest()} for k, v in self.entries.items() if k.endswith(".dex")}
        mock = patch.object(audit, "dex_references", return_value=refs)
        mock.start()
        self.addCleanup(mock.stop)

    def write(self, duplicate=False):
        with ZipFile(self.apk, "w") as archive:
            for name, data in self.entries.items():
                archive.writestr(name, data)
            if duplicate:
                with warnings.catch_warnings():
                    warnings.simplefilter("ignore", UserWarning)
                    archive.writestr("res/icon.png", b"replacement")

    def test_read_only_report_and_aliases(self):
        self.entries.update({"flags/ABC": b"1", "flags/abc": b"2"})
        self.write()
        before = self.apk.read_bytes()
        output = self.apk.with_suffix(".json")
        args = ["--apk", str(self.apk), "--output", str(output)]
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(audit.main(args), 0)
        report = json.loads(output.read_text())
        self.assertEqual(report["sha256"], sha256(before).hexdigest())
        self.assertEqual(report["zip"]["case_collision_groups"], 1)
        self.assertEqual(report["zip"]["crc_checked"], len(self.entries))
        self.assertEqual(len(report["ui_enabled"]), 5)
        self.assertEqual(report["scenario"]["date"], [1936, 1, 1])
        with contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit):
            audit.main(args[:-1] + [str(self.apk)])
        self.assertEqual(self.apk.read_bytes(), before)

    def test_crc_and_duplicate(self):
        self.write(duplicate=True)
        raw = self.apk.read_bytes()
        self.apk.write_bytes(raw.replace(b"replacement", b"corruption!", 1))
        report = audit.audit(self.apk)
        self.assertEqual(report["status"], "error")
        self.assertEqual(report["zip"]["read_or_crc_errors"], 1)
        self.assertEqual(report["zip"]["duplicate_names"], 1)

    def test_gaps_config_and_incomplete_abi(self):
        self.entries[audit.PROVINCES + "22"] = b""
        self.entries[audit.PROVINCES + "6596"] = b"x"
        self.entries[audit.INDEX] = b"notkaissreich;"
        self.entries[audit.OWNER] = b"{}"
        self.entries[next(iter(audit.CONFIGS))] = b'{"enabled":"false"}'
        del self.entries["lib/arm64-v8a/libgdx.so"]
        self.write()
        report = audit.audit(self.apk)
        self.assertEqual(report["status"], "error")
        self.assertEqual(report["provinces"]["first_missing"], [22])
        self.assertFalse(report["scenario"]["indexed"])
        self.assertEqual(len(report["ui_enabled"]), 4)
        self.assertIn("Missing native libraries", report["errors"])
        self.assertTrue(any(audit.OWNER in msg for msg in report["errors"]))

    def test_missing_or_blank_scenario_data_needs_review(self):
        for name in self.scenario_files:
            del self.entries[name]
        for blank in (None, b"", b"\xef\xbb\xbf \n\t"):
            with self.subTest(blank=blank):
                if blank is not None:
                    self.entries.update({name: blank for name in self.scenario_files})
                self.write()
                report = audit.audit(self.apk)
                self.assertEqual(report["status"], "review")
                self.assertEqual(report["scenario"]["missing_or_empty"], sorted(self.scenario_files))

    def test_blank_resources(self):
        self.entries["res/extra.png"] = b""
        self.write()
        self.assertEqual(audit.audit(self.apk)["status"], "review")
        self.entries[audit.SCENARIO] = b" \t"
        self.entries["assets/UI/H/buttons/menu.png"] = b""
        self.write()
        report = audit.audit(self.apk)
        self.assertEqual(report["status"], "error")
        self.assertIn(audit.SCENARIO, report["missing_or_empty"])
        self.assertIn("assets/UI/H/buttons/menu.png", report["missing_or_empty"])

    def test_unrecognized_dex(self):
        self.entries["classes.dex"] = dex((*audit.CLASSES, "Extra"))
        self.write()
        self.assertEqual(audit.audit(self.apk)["status"], "review")

    def test_missing_definition_bad_secondary(self):
        self.entries["classes.dex"] = dex(audit.CLASSES[1:])
        self.entries["classes2.dex"] += b"x"
        self.write()
        report = audit.audit(self.apk)
        self.assertEqual(report["status"], "error")
        self.assertEqual(report["dex"]["classes.dex"]["missing_classes"], ["AndroidLauncher"])
        for check in ("sha1", "adler32", "file_size"):
            self.assertFalse(report["dex"]["classes2.dex"]["checks"][check])


if __name__ == "__main__":
    unittest.main()
