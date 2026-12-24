import functools
import json
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest
from http.server import ThreadingHTTPServer
from zipfile import ZIP_DEFLATED, ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


SOURCE = ROOT / "release/v399s3-file-authority/kaissreich_6596_文件化完整剧本.zip"
LEGACY_RULES = ROOT / "release/v399s5/kaissreich.zip"
ASSETS = ROOT / "assets/map/Earth/scenarios/kaissreich"
FILES = ("_RULES.json", "_COMPAT.json", "_RESEARCH.json", "_NAVY.json", "_ECONOMY.json")
PREFIX = "kaissreich/kaissreich"


class StudioScenarioRulesTest(unittest.TestCase):
    def test_author_files_validate_export_and_reopen(self):
        with tempfile.TemporaryDirectory(prefix="studio-rules-") as directory:
            work = Path(directory)
            subprocess.run(["python3", "-B", str(ROOT / "tools/studio-parity/build.py"),
                            "--output", str(work / "studio.html")], check=True)
            source = work / "scenario-with-rules.zip"
            with ZipFile(SOURCE) as baseline, ZipFile(source, "w", ZIP_DEFLATED) as archive:
                for name in baseline.namelist():
                    archive.writestr(name, baseline.read(name))
                for suffix in FILES[1:]:
                    archive.writestr(PREFIX + suffix, (ASSETS / ("kaissreich" + suffix)).read_bytes())
                archive.writestr("kaissreich/author/source-note.txt", "保留未知的作者资料\n")

            server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=directory))
            worker = threading.Thread(target=server.serve_forever, daemon=True)
            worker.start()
            try:
                self.browser_check(work, source, f"http://127.0.0.1:{server.server_port}/studio.html")
            finally:
                server.shutdown()
                server.server_close()
                worker.join()

    def browser_check(self, work, source, url):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(accept_downloads=True, viewport={"width": 915, "height": 530})
            page.set_default_timeout(30000)
            expect.set_options(timeout=15000)
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            page.goto(url)
            events = page.frames[2]

            def open_editor(path):
                expect(page.locator("#draft")).to_contain_text("草稿", timeout=30000)
                page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(path))
                expect(page.locator("#project")).to_contain_text("kaissreich", timeout=30000)
                page.locator("#full-editor").click()
                editor = events.locator("dialog.studio-parity[open]")
                editor.get_by_text("剧本规则文件", exact=True).first.click()
                return editor, editor.get_by_label("剧本规则文件", exact=True), editor.get_by_label("规则文件内容", exact=True)

            def paste(control, value):
                control.evaluate("""(node, text) => {
                    node.value = text;
                    node.dispatchEvent(new InputEvent('input', {bubbles: true, inputType: 'insertFromPaste'}));
                }""", value)

            def click(editor, label):
                button = editor.get_by_role("button", name=label, exact=True)
                expect(button).to_be_enabled()
                button.evaluate("node => node.click()")

            editor, selector, code = open_editor(source)
            # This fixture has no native events. Keep its rules clear of later event references.
            with ZipFile(LEGACY_RULES) as released:
                rules = released.read(PREFIX + "_RULES.json").decode("utf-8")
            code.fill('{"calendarOrigin":[1936,2,30]}')
            click(editor, "创建规则文件")
            expect(editor.get_by_text("_RULES.json.calendarOrigin.day 须在 1 至 29 之间且为整数")).to_be_visible()
            expect(editor.get_by_role("button", name="创建规则文件", exact=True)).to_be_visible()
            paste(code, rules)
            click(editor, "创建规则文件")
            expect(editor.get_by_text("已保存规则文件", exact=True)).to_be_visible()

            selector.select_option("_COMPAT.json")
            current_compat = json.loads(code.input_value())
            current_compat["migrationPrefix"] += "qa_"
            paste(code, json.dumps(current_compat, ensure_ascii=False, indent=2) + "\n")
            selector.select_option("_RESEARCH.json")
            research = code.input_value()
            self.assertTrue(research.startswith("//"))
            paste(code, research.replace('"turns": 23', '"turns": 24', 1))
            click(editor, "保存规则文件")
            expect(editor.get_by_text("已保存规则文件", exact=True)).to_be_visible()
            selector.select_option("_COMPAT.json")
            self.assertEqual(json.loads(code.input_value()), current_compat)
            click(editor, "保存规则文件")
            expect(editor.get_by_text("已保存规则文件", exact=True)).to_be_visible()

            selector.select_option("_NAVY.json")
            navy = json.loads(code.input_value())
            code.fill('{"countries":{"GER":{"ships":[1,2,3]}}}')
            click(editor, "校验规则文件")
            expect(editor.get_by_text("_NAVY.json.countries.GER.ships 须为 4 项的数组")).to_be_visible()
            navy["countries"]["GER"]["ships"][0] += 1
            paste(code, json.dumps(navy, ensure_ascii=False, indent=2) + "\n")
            click(editor, "保存规则文件")
            expect(editor.get_by_text("已保存规则文件", exact=True)).to_be_visible()

            selector.select_option("_ECONOMY.json")
            economy = json.loads(code.input_value())
            for legal in ({"industry": {}, "equipmentTargets": []}, {"industry": None},
                          {"equipmentTargets": [0, 0, 0, 0, 0]}):
                code.fill(json.dumps(legal))
                click(editor, "校验规则文件")
                expect(editor.get_by_text("规则文件校验通过", exact=True)).to_be_visible()
                click(editor, "保存规则文件")
                expect(editor.get_by_text("已保存规则文件", exact=True)).to_be_visible()
            code.fill('{"equipmentTargets":[0]}')
            click(editor, "校验规则文件")
            expect(editor.get_by_text("_ECONOMY.json.equipmentTargets 须为 5 项的数组")).to_be_visible()
            economy["industry"]["factoryEfficiency"] = 0.95
            code.fill(json.dumps(economy, ensure_ascii=False) + "\n")
            click(editor, "导出完整剧本 ZIP")
            expect(editor.get_by_text("请先保存规则文件中的草稿")).to_be_visible()
            click(editor, "保存规则文件")
            expect(editor.get_by_text("已保存规则文件", exact=True)).to_be_visible()
            click(editor, "导出完整剧本 ZIP")
            review = page.locator('dialog[data-creator-checks=full][open]')
            if review.is_visible():
                expect(review.get_by_role('button', name='继续导出完整剧本', exact=True)).to_be_enabled()
                review.get_by_role('button', name='继续导出完整剧本', exact=True).click()
            download = events.get_by_role("link", name="下载 kaissreich_完整剧本.zip", exact=True)
            try:
                expect(download).to_be_visible(timeout=30000)
            except AssertionError as failure:
                raise AssertionError(editor.locator("details[open] [role=status]").all_text_contents()) from failure
            with page.expect_download() as exported:
                download.click()
            target = work / "reopen.zip"
            exported.value.save_as(target)

            with ZipFile(source) as baseline, ZipFile(target) as archive:
                for name in baseline.namelist():
                    if name.endswith("/") or name in {PREFIX + suffix for suffix in FILES}:
                        continue
                    expected = baseline.read(name)
                    if name == PREFIX + '_INFO.json':
                        expected = expected.replace(b'"iEventSize": 76', b'"iEventSize": 0')
                    self.assertEqual(archive.read(name), expected, name)
                self.assertEqual(archive.read(PREFIX + "_RULES.json").decode(), rules)
                self.assertEqual(json.loads(archive.read(PREFIX + "_COMPAT.json")), current_compat)
                self.assertEqual(archive.read(PREFIX + "_RESEARCH.json").decode(), research.replace('"turns": 23', '"turns": 24', 1))
                self.assertEqual(json.loads(archive.read(PREFIX + "_NAVY.json")), navy)
                self.assertEqual(json.loads(archive.read(PREFIX + "_ECONOMY.json")), economy)

            page = browser.new_page(viewport={"width": 915, "height": 530})
            page.on("pageerror", lambda error: errors.append(str(error)))
            page.goto(url)
            events = page.frames[2]
            editor, selector, code = open_editor(target)
            for suffix in FILES:
                selector.select_option(suffix)
                with ZipFile(target) as archive:
                    expect(code).to_have_value(archive.read(PREFIX + suffix).decode())
                click(editor, "校验规则文件")
                expect(editor.get_by_text("规则文件校验通过", exact=True)).to_be_visible()
            self.assertEqual(errors, [])
            browser.close()


if __name__ == "__main__":
    unittest.main()
