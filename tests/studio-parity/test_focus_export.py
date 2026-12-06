import functools
from http.server import ThreadingHTTPServer
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
from threading import Thread
import unittest
from zipfile import ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


KR_STUDIO_ZIP = ROOT / "release/v399s6/kaissreich-Studio.zip"
KR_SCENARIO_ZIP = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"
CANONICAL_FOCUS = "assets/map/Earth/scenarios/kaissreich/kaissreich_FOCUSES.json"
SCENARIO_MIRROR_FOCUS = "assets/map/Earth/scenarios/kaissreich/focuses.json"
SHARED_FOCUS = "assets/frontline/focuses.json"
BLOCKED_FOCUS_NAMES = {
    "assets/frontline/focuses.json",
    "assets/frontline/focus.json",
    "frontline/focuses.json",
    "frontline/focus.json",
    SCENARIO_MIRROR_FOCUS,
    "assets/map/Earth/scenarios/kaissreich/focus.json",
}


def load_jsonc(raw):
    text = raw.decode("utf-8-sig")
    text = re.sub(r"^[ \t]*//[^\r\n]*", "", text, flags=re.M)
    return json.loads(text)


class FocusExportTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        for archive in (KR_STUDIO_ZIP, KR_SCENARIO_ZIP):
            if not archive.is_file():
                raise unittest.SkipTest(f"Missing real KR archive: {archive}")
        temp = tempfile.TemporaryDirectory(prefix="studio-focus-export-")
        cls.addClassCleanup(temp.cleanup)
        cls.work = Path(temp.name)
        output = cls.work / "studio.html"
        packaged = os.environ.get("STUDIO_NATIVE_TEST_APK")
        published = os.environ.get("STUDIO_NATIVE_TEST_HTML")
        if packaged:
            with ZipFile(packaged) as archive:
                output.write_bytes(archive.read("assets/studio.html"))
        elif published:
            output.write_bytes(Path(published).read_bytes())
        else:
            subprocess.run(
                ["python3", "-B", str(ROOT / "tools/studio-parity/build.py"), "--output", str(output)],
                check=True,
            )
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=cls.work))
        Thread(target=server.serve_forever, daemon=True).start()
        cls.addClassCleanup(server.server_close)
        cls.addClassCleanup(server.shutdown)
        cls.url = f"http://127.0.0.1:{server.server_port}/studio.html"

    def launch_browser(self, tools):
        return tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])

    def open_page(self, browser):
        page = browser.new_page(viewport={"width": 1000, "height": 650}, accept_downloads=True)
        page.set_default_timeout(30000)
        page_errors = []
        page.on("pageerror", lambda error: page_errors.append(str(error)))
        page.goto(self.url)
        page.wait_for_function("ready && !busy && !openOwner && !exportOwner")
        return page, page.frames[1], page.frames[2], page_errors

    def open_kr_archive(self, page, archive_path):
        previous = page.evaluate("workbench.projects.current()?.id || null")
        page.locator("#open").set_input_files(str(archive_path))
        expect(page.locator("#project"), f"opening {archive_path}").to_have_text("kaissreich", timeout=60000)
        page.wait_for_function(
            """previous=>!busy&&workbench.projects.current()?.persisted&&
               workbench.projects.current().id!==previous""",
            arg=previous,
            timeout=60000,
        )

    def export_game_patch(self, page, events, filename):
        page.get_by_role("button", name="检查与导出", exact=True).click()
        publish = page.locator("dialog[open]").filter(has_text="检查与导出")
        publish.get_by_role("button", name=re.compile("^给游戏导入")).click()
        page.wait_for_function("""() =>
          document.querySelector('dialog[data-creator-checks=game][open]') ||
          document.querySelector('iframe[title="剧本事件"]').contentDocument.querySelector('dialog[data-studio-bundle][open]')
        """)
        review = page.locator("dialog[data-creator-checks=game][open]")
        if review.is_visible():
            review.get_by_role("button", name="选择导出文件", exact=True).click()
        bundle = events.locator("dialog[data-studio-bundle][open]")
        expect(bundle).to_be_visible()
        bundle.get_by_role("button", name="生成修改包", exact=True).click()
        link = events.locator("a[download]:visible").last
        expect(link).to_be_visible(timeout=30000)
        with page.expect_download() as pending:
            link.click()
        target = self.work / filename
        pending.value.save_as(target)
        return target

    def export_full_handoff(self, page, events, filename):
        page.get_by_role("button", name="检查与导出", exact=True).click()
        publish = page.locator("dialog[open]").filter(has_text="检查与导出")
        publish.get_by_role("button", name=re.compile("^给他人继续制作")).click()
        review = page.locator("dialog[data-creator-checks=full][open]")
        if review.is_visible():
            action = review.get_by_role("button", name="继续导出完整剧本", exact=True)
            self.assertTrue(action.is_visible(), review.inner_text())
            action.click()
        link = events.locator("a[download]:visible").last
        failure = events.locator("dialog[data-studio-full-export][open] .error").first
        expect(link.or_(failure).first).to_be_visible(timeout=30000)
        self.assertTrue(link.is_visible(), failure.all_inner_texts())
        with page.expect_download() as pending:
            link.click()
        target = self.work / filename
        pending.value.save_as(target)
        return target

    def test_game_export_excludes_shared_focus_table_on_unrelated_edit(self):
        with sync_playwright() as tools:
            browser = self.launch_browser(tools)
            for label, archive_path in (
                ("kaissreich-studio", KR_STUDIO_ZIP),
                ("kaiserreich-6596", KR_SCENARIO_ZIP),
            ):
                with self.subTest(archive=label):
                    page, _, events, page_errors = self.open_page(browser)
                    self.open_kr_archive(page, archive_path)
                    events.evaluate("""() => {
                        const doc = studioDoc('_INFO.json');
                        const data = JSON.parse(new TextDecoder().decode(doc.bytes));
                        data.Data_Scenario_Info[0].Author = 'FocusExportCheck';
                        studioSave('_INFO.json', studioEncoder.encode(JSON.stringify(data, null, 2)));
                    }""")
                    exported = self.export_game_patch(page, events, f"{label}-unrelated-game.zip")
                    with ZipFile(exported) as zf:
                        names = {entry.filename for entry in zf.infolist() if not entry.is_dir()}
                        self.assertEqual(names & BLOCKED_FOCUS_NAMES, set(), f"Unexpected focus files: {names}")
                        self.assertNotIn(CANONICAL_FOCUS, names)
                        self.assertIn("assets/map/Earth/scenarios/kaissreich/kaissreich_INFO.json", names)
                        manifest = json.loads(zf.read("studio-base.json"))
                        self.assertEqual(set(manifest["files"].keys()) & BLOCKED_FOCUS_NAMES, set())
                        self.assertIn("assets/map/Earth/scenarios/kaissreich/kaissreich_INFO.json", manifest["files"])
                    self.assertEqual(page_errors, [])
                    page.close()
            browser.close()

    def test_game_export_focus_edit_preserves_kr_rus_tree_without_shared_table(self):
        with sync_playwright() as tools:
            browser = self.launch_browser(tools)
            for label, archive_path in (
                ("kaissreich-studio", KR_STUDIO_ZIP),
                ("kaiserreich-6596", KR_SCENARIO_ZIP),
            ):
                with self.subTest(archive=label):
                    page, focus, events, page_errors = self.open_page(browser)
                    self.open_kr_archive(page, archive_path)
                    page.locator("#focus").click()
                    title = focus.get_by_label("国策名称", exact=True)
                    expect(title).to_be_visible(timeout=30000)
                    original_title = title.input_value()
                    title.fill(original_title + " · 核验")
                    title.press("Tab")
                    exported = self.export_game_patch(page, events, f"{label}-focus-game.zip")
                    with ZipFile(exported) as zf:
                        names = {entry.filename for entry in zf.infolist() if not entry.is_dir()}
                        self.assertEqual(names & BLOCKED_FOCUS_NAMES, set(), f"Unexpected focus files: {names}")
                        self.assertIn(CANONICAL_FOCUS, names)
                        focus_data = load_jsonc(zf.read(CANONICAL_FOCUS))
                        self.assertIn("rus", focus_data["trees"])
                        self.assertEqual(len(focus_data["trees"]["rus"]), 450)
                        manifest = json.loads(zf.read("studio-base.json"))
                        self.assertEqual(set(manifest["files"].keys()) & BLOCKED_FOCUS_NAMES, set())
                        self.assertIn(CANONICAL_FOCUS, manifest["files"])
                    self.assertEqual(page_errors, [])
                    page.close()
            browser.close()

    def test_full_handoff_export_preserves_shared_focus_table(self):
        with ZipFile(KR_STUDIO_ZIP) as original:
            expected_shared = original.read(SHARED_FOCUS)
        with sync_playwright() as tools:
            browser = self.launch_browser(tools)
            page, _, events, page_errors = self.open_page(browser)
            self.open_kr_archive(page, KR_STUDIO_ZIP)
            exported = self.export_full_handoff(page, events, "kaissreich-studio-handoff.zip")
            with ZipFile(exported) as zf:
                self.assertIn(SHARED_FOCUS, zf.namelist())
                self.assertEqual(zf.read(SHARED_FOCUS), expected_shared)
                focus_data = load_jsonc(zf.read("kaissreich/kaissreich_FOCUSES.json"))
                self.assertEqual(len(focus_data["trees"]["rus"]), 450)
            self.assertEqual(page_errors, [])
            page.close()
            browser.close()

    def test_studio_baselines_strips_shared_and_mirror_focus_conflicts(self):
        with sync_playwright() as tools:
            browser = self.launch_browser(tools)
            page, _, events, page_errors = self.open_page(browser)
            self.open_kr_archive(page, KR_STUDIO_ZIP)
            result = events.evaluate("""async () => {
                const zip = new JSZip();
                const canonical = 'assets/map/Earth/scenarios/kaissreich/kaissreich_FOCUSES.json';
                const mirror = 'assets/map/Earth/scenarios/kaissreich/focuses.json';
                const shared = 'assets/frontline/focuses.json';
                const legacyShared = 'assets/frontline/focus.json';
                zip.file(canonical, studioEncoder.encode(currentJSON()));
                zip.file(mirror, studioEncoder.encode('{"trees":{"any":[]}}'));
                zip.file(shared, studioEncoder.encode('{"trees":{"any":[]}}'));
                zip.file(legacyShared, studioEncoder.encode('{"trees":{"any":[]}}'));
                const selected = [
                    {k: 'F', path: canonical},
                    {path: mirror, doc: {name: 'focuses.json', scenario: 'kaissreich', original: studioEncoder.encode('{}')}},
                    {path: shared, doc: {name: 'focuses.json', scenario: 'kaissreich', original: studioEncoder.encode('{}')}},
                ];
                await studioBaselines(zip, selected, 'Earth', 'kaissreich', null);
                const files = Object.keys(zip.files).filter(name => !zip.files[name].dir);
                const manifest = JSON.parse(await zip.file('studio-base.json').async('string'));
                return {files, manifestFiles: Object.keys(manifest.files)};
            }""")
            self.assertEqual(set(result["files"]) & BLOCKED_FOCUS_NAMES, set())
            self.assertEqual(set(result["manifestFiles"]) & BLOCKED_FOCUS_NAMES, set())
            self.assertIn(CANONICAL_FOCUS, result["files"])
            self.assertIn(CANONICAL_FOCUS, result["manifestFiles"])
            self.assertEqual(page_errors, [])
            page.close()
            browser.close()


if __name__ == "__main__":
    unittest.main()
