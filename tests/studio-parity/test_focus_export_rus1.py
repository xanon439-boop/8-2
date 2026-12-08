import hashlib
import json
from zipfile import ZipFile

import unittest

import test_focus_export as base
from test_focus_export import BLOCKED_FOCUS_NAMES, CANONICAL_FOCUS, ROOT, expect, load_jsonc, sync_playwright

NEW_STUDIO_ZIP = ROOT / "release/v399s6j-kr-studio/kaissreich-Studio.zip"
PHONE_PATCH = ROOT / "release/v399s6i-kr-rules/KR修复_APK覆盖包.zip"


class FocusExportRus1Test(base.FocusExportTest):
    @classmethod
    def setUpClass(cls):
        for archive in (NEW_STUDIO_ZIP, PHONE_PATCH):
            if not archive.is_file():
                raise unittest.SkipTest(f"Missing archive: {archive}")
        super().setUpClass()

    def test_game_export_focus_edit_keeps_rus1_and_phone_base_hash(self):
        with ZipFile(PHONE_PATCH) as patch:
            phone_sha = hashlib.sha256(patch.read(CANONICAL_FOCUS)).hexdigest()
        with sync_playwright() as tools:
            browser = self.launch_browser(tools)
            page, focus, events, page_errors = self.open_page(browser)
            self.open_kr_archive(page, NEW_STUDIO_ZIP)
            page.locator("#focus").click()
            title = focus.get_by_label("国策名称", exact=True)
            expect(title).to_be_visible(timeout=30000)
            title.fill(title.input_value() + " · 核验")
            title.press("Tab")
            exported = self.export_game_patch(page, events, "rus1-focus-game.zip")
            with ZipFile(exported) as zf:
                names = {e.filename for e in zf.infolist() if not e.is_dir()}
                self.assertEqual(names & BLOCKED_FOCUS_NAMES, set(), names)
                self.assertIn(CANONICAL_FOCUS, names)
                trees = load_jsonc(zf.read(CANONICAL_FOCUS))["trees"]
                self.assertEqual(len(trees["rus1"]), 450)
                self.assertEqual(len(trees["cangv"]), 104)
                manifest = json.loads(zf.read("studio-base.json"))
                self.assertEqual(set(manifest["files"]) & BLOCKED_FOCUS_NAMES, set())
                entry = manifest["files"][CANONICAL_FOCUS]
                self.assertIn(phone_sha, json.dumps(entry))
            self.assertEqual(page_errors, [])
            page.close()
            browser.close()

    def test_full_handoff_keeps_rus1(self):
        with sync_playwright() as tools:
            browser = self.launch_browser(tools)
            page, _, events, page_errors = self.open_page(browser)
            self.open_kr_archive(page, NEW_STUDIO_ZIP)
            exported = self.export_full_handoff(page, events, "rus1-handoff.zip")
            with ZipFile(exported) as zf:
                trees = load_jsonc(zf.read("kaissreich/kaissreich_FOCUSES.json"))["trees"]
                self.assertEqual(len(trees["rus1"]), 450)
                self.assertNotIn("rus", trees)
            self.assertEqual(page_errors, [])
            page.close()
            browser.close()


# 基类测试不在本文件重复运行
for _name in [n for n in dir(base.FocusExportTest) if n.startswith("test_")]:
    setattr(FocusExportRus1Test, _name, None)


if __name__ == "__main__":
    unittest.main()
