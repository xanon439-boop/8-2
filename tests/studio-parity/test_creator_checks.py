"""Run the 1.14 creator diagnostics in the production workbench frames."""
import functools
import json
from http.server import ThreadingHTTPServer
from pathlib import Path
import re
import sys
import tempfile
import threading
import unittest
from zipfile import ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


TOOLS = ROOT / "tools/studio-parity"
sys.path.insert(0, str(TOOLS))
from build import BASE, build

SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"


class CreatorChecksTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory(prefix="studio-creator-checks-")
        self.addCleanup(temp.cleanup)
        self.path = Path(temp.name)
        build(BASE, self.path / "studio.html")
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=temp.name))
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        self.url = f"http://127.0.0.1:{server.server_port}/studio.html"

    def open_kr(self, page, scenario=SCENARIO):
        page.set_default_timeout(8000)
        page.goto(self.url)
        expect(page.locator("#draft")).to_contain_text("草稿", timeout=18000)
        page.wait_for_function("ready", timeout=18000)
        page.locator("#open").set_input_files(str(scenario))
        expect(page.locator("#project")).to_contain_text("kaissreich", timeout=22000)
        return page.frames[1:]

    def open_tool(self, page, control):
        button = page.locator(control)
        if button.is_visible():
            button.click()
        else:
            label = button.get_attribute("title") or button.text_content()
            page.locator("#creator-more").click()
            page.locator("dialog[open]").get_by_role("button", name=label, exact=True).click()

    def open_export(self, page, target):
        page.locator("#export").click()
        label = "给游戏导入" if target == "game" else "给他人继续制作"
        page.locator("dialog[open]").get_by_role("button", name=label, exact=True).click()

    def test_actual_kr_province_change_counts_template_warnings(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(viewport={"width": 900, "height": 600})
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            focus, events = self.open_kr(page)
            self.open_tool(page, "#audit")
            checks = page.locator("dialog[data-creator-checks][open]")
            summary = checks.locator("[data-creator-check-summary]")
            expect(summary).to_have_text("本次新增 0 / 模板已有 170")
            details = checks.locator("details").filter(has=page.get_by_text("模板已有提示（170）", exact=True))
            expect(details).not_to_have_attribute("open", "")
            details.locator("summary").click()
            expect(details.get_by_role("button", name=re.compile("坐标重合")).first).to_be_visible()
            expect(details.get_by_role("button", name="继续显示（剩 120）")).to_be_visible()
            checks.get_by_role("button", name="关闭", exact=True).click()

            page.locator("#events").click()
            self.assertTrue(events.evaluate("""() => {
              studioSaveMany(studioProvinceArmies([1822], 'set', -1, 21, studioProvinceWorld()));
              return batchFiles().some(doc=>doc.name.endsWith('_A'));
            }"""))
            self.open_tool(page, "#full-editor")
            editor = events.locator("dialog.studio-parity[open]")
            editor.get_by_role("button", name="检查与导出", exact=True).click()
            targets = page.locator("dialog[open]")
            expect(targets.get_by_text("模板自带 170 条旧提示", exact=False)).to_be_visible()
            targets.get_by_role("button", name="给游戏导入", exact=True).click()
            expect(page.locator("[data-creator-check-summary]")).to_have_count(0)
            bundle = events.locator("dialog[data-studio-bundle][open]")
            expect(bundle).to_be_visible()
            expect(bundle.get_by_text(re.compile(r"kaissreich_A")).first).to_be_visible()
            bundle.get_by_role("button", name="取消", exact=True).click()

            page.evaluate("async () => await window.flushDraft()")
            page.reload()
            expect(page.locator("#project")).to_contain_text("kaissreich", timeout=22000)
            self.open_tool(page, "#audit")
            expect(summary).to_have_text("本次新增 0 / 模板已有 170")
            self.assertEqual(errors, [])
            browser.close()

    def test_new_warnings_and_hard_direct_hook_errors(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page()
            focus, events = self.open_kr(page)
            focus.evaluate("""() => {
              const [tree,node]=allNodes().find(([,n])=>n.id==='GER_interfaction_committee');
              assign(node,'onStart',[['creatorExtension', {author:'free data'}]]);
              assign(node,'image','../not-a-valid-icon.png');
            }""")
            warning = page.evaluate("""() => {
                const {added,errors}=workbench.creatorChecks.collect();
                return {errors:errors.length,added:added.map(x=>[x.id,x.message])};
            }""")
            self.assertEqual(warning["errors"], 0)
            self.assertEqual(len(warning["added"]), 1)
            self.assertEqual(warning["added"][0][0], "GER_interfaction_committee")
            focus.evaluate("""() => {
              const [,node]=allNodes().find(([,n])=>n.id==='GER_interfaction_committee');
              assign(node,'onStart',[['nativeEvent','creator_missing_rail_event']]);
            }""")
            self.open_export(page, "full")
            checks = page.locator("dialog[data-creator-checks=full][open]")
            expect(checks.get_by_text("阻止导出的错误（1）", exact=True)).to_be_visible()
            expect(checks.get_by_role("button", name="继续导出完整剧本")).to_have_count(0)
            checks.get_by_role("button", name=re.compile("creator_missing_rail_event")).click()
            self.assertEqual(focus.evaluate("projectAPI.loc().selected"), "GER_interfaction_committee")
            self.assertEqual(focus.evaluate("projectAPI.loc().treeId"), "ger")
            self.assertEqual(page.evaluate("workbench.tab"), "focus")

            self.open_export(page, "game")
            checks = page.locator("dialog[data-creator-checks=game][open]")
            expect(checks.get_by_role("button", name="选择导出文件")).to_have_count(0)
            checks.get_by_role("button", name="备份原稿", exact=True).click()
            bundle = events.locator("dialog[data-studio-bundle][open]")
            expect(bundle.get_by_role("button", name="生成修改包")).to_be_disabled()
            bundle.get_by_role("button", name="取消", exact=True).click()

            page.locator("#focus").click()
            focus.evaluate("""() => {
              const [,node]=allNodes().find(([,n])=>n.id==='GER_interfaction_committee');
              assign(node,'onStart',[['creatorExtension','still opaque']]);
            }""")
            self.open_export(page, "full")
            checks = page.locator("dialog[data-creator-checks=full][open]")
            expect(checks.get_by_role("button", name="继续导出完整剧本")).to_be_visible()
            checks.get_by_role("button", name="继续导出完整剧本").click()
            expect(events.locator("dialog[data-studio-full-export][open]")).to_be_visible()
            browser.close()


    def test_broken_hook_is_an_error_even_in_the_original(self):
        broken = self.path / "broken.zip"
        with ZipFile(SCENARIO) as original, ZipFile(broken, "w") as fixture:
            for item in original.infolist():
                content = original.read(item)
                if item.filename.endswith("kaissreich_FOCUSES.json"):
                    data = json.loads(re.sub(r"^[ \t]*//[^\r\n]*", "", content.decode("utf-8-sig"), flags=re.M))
                    node = next(node for node in data["trees"]["ger"] if node["id"] == "GER_interfaction_committee")
                    node["onStart"] = [["nativeEvent", "creator_missing_original_event"]]
                    content = json.dumps(data, ensure_ascii=False).encode("utf-8")
                fixture.writestr(item, content)
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page()
            self.open_kr(page, broken)
            self.open_export(page, "game")
            checks = page.locator("dialog[data-creator-checks=game][open]")
            expect(checks.locator("[data-creator-check-summary]")).to_have_text("本次新增 0 / 模板已有 170")
            expect(checks.get_by_role("button", name=re.compile("creator_missing_original_event"))).to_be_visible()
            expect(checks.get_by_role("button", name="选择导出文件")).to_have_count(0)
            browser.close()


if __name__ == "__main__":
    unittest.main()
