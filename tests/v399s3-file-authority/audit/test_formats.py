import struct
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "scripts"))
from check_kr_scenario import Report, check_definitions, check_focus_file, json_data, serial_data
from kr_file_authority.bundles import properties


class Formats(unittest.TestCase):
    def test_distinct_json_dialects_and_duplicate_keys(self):
        self.assertEqual(json_data(b'// lead\n{"x":"https://assets"}', True)["x"], "https://assets")
        for data in [b'// lead\n{}', b'{"x":1,"x":2}', b'{"x": NaN}', b'{"x": 1e999}', b'\xef\xbb\xbf{}']:
            with self.subTest(data=data), self.assertRaises(ValueError):
                json_data(data)

    def test_java_strings_and_broken_handles(self):
        header = bytes.fromhex("aced0005")
        body = bytes.fromhex("c080eda0bdedbaba")
        self.assertEqual(serial_data(header + b"t" + struct.pack(">H", len(body)) + body), "\0\U0001f6ba")
        for body in (b"q\x00\x7d\xff\xff", b"t\x00\x05hi", b"t\x00\x02\xff\xff", b"pX"):
            with self.subTest(body=body), self.assertRaises(ValueError):
                serial_data(header + body)

    def test_properties_escaping_continuations_and_repeated_keys(self):
        raw = "name\\:x = 港口\\n{0}\nnext=ab\\\n   cd\nunicode=\\u4E2D".encode()
        self.assertEqual(properties(raw), {"name:x": "港口\n{0}", "next": "abcd", "unicode": "中"})
        for data in (b"a=1\n\\u0061=2", b"x=\\uZZZZ", b"\xef\xbb\xbfx=y"):
            with self.subTest(data=data), self.assertRaises(ValueError):
                properties(data)

    def test_unreachable_and_alternate_focus_dependencies(self):
        rows = [{"id": key, "name": key, "turns": 1} for key in "ABCD"]
        rows[1]["prereqAny"] = [["A", "C"]]
        rows[2]["prereq"] = ["B"]
        rows[3]["prereq"] = ["missing"]
        report = Report()
        check_definitions(report, rows, "test")
        self.assertEqual({row[1] for row in report.findings}, {"test/D"})
        self.assertEqual({row[0] for row in report.findings}, {"Error/P0", "Warning/P1"})

    def test_legacy_focus_records_are_checked_within_their_own_list(self):
        node = {"id": "same", "name": "同名历史节点", "turns": 2}
        data = {"trees": {"any": [node]}, "legacyFocuses": [node]}
        report = Report()
        self.assertEqual(check_focus_file(report, data, "test"), 1)
        self.assertEqual(report.findings, [])
        data["legacyFocuses"] = [node, node]
        check_focus_file(report, data, "test")
        self.assertIn("test/legacyFocuses", report.findings[0][1])


if __name__ == "__main__":
    unittest.main()
