import functools
from http.server import ThreadingHTTPServer
import os
from pathlib import Path
import subprocess
import tempfile
from threading import Thread
import unittest
from zipfile import ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"


class AtlasProjectTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix="studio-atlas-")
        self.addCleanup(self.directory.cleanup)
        self.work = Path(self.directory.name)
        subprocess.run(["python3", ROOT / "tools/studio-parity/build.py", "--output", self.work / "studio.html"], check=True)
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=self.work))
        Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        self.url = f"http://127.0.0.1:{server.server_port}/studio.html"

    def open_project(self, page, source):
        previous = page.evaluate("workbench.projects.current()?.id || null")
        page.locator("#open").set_input_files(source)
        page.wait_for_function("""previous=>workbench.projects.current()?.persisted&&!busy&&
            workbench.projects.current().id!==previous&&!document.querySelector('#open').files.length""",
            arg=previous, timeout=120_000)
        return page.evaluate("workbench.projects.current().id")

    def atlas(self, page):
        page.evaluate("go('events');api('events').atlasOpen()")
        frame = page.frames[2]
        panel = frame.locator("dialog[data-section='省份与地图'][open]")
        expect(panel.get_by_text("项目资源", exact=True)).to_be_visible(timeout=120_000)
        return frame, panel

    def test_land_previews_batch_commit_and_undo(self):
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(viewport={"width": 667, "height": 375})
            page.goto(self.url)
            page.wait_for_function("ready")
            self.open_project(page, SCENARIO)
            frame, panel = self.atlas(page)
            frame.evaluate("""()=>{
                geometry=new Map([[20,{id:20,sea:false}],[22,{id:22,sea:false}],[18,{id:18,sea:false}],
                    [3809,{id:3809,sea:true}]]);
                studioSaveMany(studioProvinceWasteland([22],'set'));
            }""")
            operation = panel.get_by_label("编辑类型")
            field = panel.get_by_label("省份编号（逗号分隔）", exact=True)
            preview = panel.get_by_role("button", name="预览本批修改", exact=True)
            apply = panel.get_by_role("button", name="应用到所选省份", exact=True)
            undo = panel.get_by_role("button", name="撤销上一项剧本修改", exact=True)

            operation.select_option(label="分配归属")
            panel.get_by_label("归属国家").select_option("79")
            field.fill("18,22,3809")
            preview.click()
            expect(panel.locator("tr[data-conflict]")).to_have_count(2)
            expect(panel.locator(".studio-atlas-results")).to_contain_text("请先开放荒地")
            expect(panel.locator(".studio-atlas-results")).to_contain_text("海区")
            expect(apply).to_be_disabled()
            panel.get_by_label("归属国家").select_option("103")
            preview.click()
            expect(panel.locator("tr[data-conflict]")).to_have_count(3)
            expect(panel.locator(".studio-atlas-results")).to_contain_text("请先迁都")

            field.fill("20")
            panel.get_by_label("归属国家").select_option("79")
            preview.click()
            expect(panel.locator(".studio-atlas-results")).to_contain_text("SPA_威")
            expect(panel.locator(".studio-atlas-results")).to_contain_text("FRA_工")
            expect(apply).to_be_enabled()
            apply.click()
            self.assertEqual(frame.evaluate("studioProvinceWorld().owners[20]"), 79)
            expect(field).to_have_value("20")

            operation.select_option(label="资源产地")
            panel.get_by_label("资源", exact=True).select_option(label="钢铁")
            panel.get_by_label("每省数量").fill("7")
            preview.click()
            expect(panel.locator(".studio-atlas-results")).to_contain_text("7")
            expect(apply).to_be_enabled()
            panel.get_by_label("每省数量").fill("9")
            expect(panel.locator(".studio-atlas-results")).to_have_count(0)
            preview.click()
            apply.click()
            self.assertEqual(frame.evaluate("studioProvinceResourceAmounts(studioGraph('').root,0)(20).value"), 9)
            undo.click()
            self.assertEqual(frame.evaluate("studioProvinceResourceAmounts(studioGraph('').root,0)(20).value"), 0)
            self.assertEqual(frame.evaluate("studioProvinceWorld().owners[20]"), 79)
            undo.click()
            self.assertEqual(frame.evaluate("studioProvinceWorld().owners[20]"), 103)
            browser.close()

    def test_failed_replacement_keeps_existing_registry_archive(self):
        first, replacement = (self.work / name for name in ("game-first.zip", "game-replacement.zip"))
        for index, path in enumerate((first, replacement)):
            with ZipFile(path, "w") as archive:
                archive.writestr("game/Ages.json", "[" + str(index) + "]")
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page()
            page.goto(self.url)
            page.wait_for_function("ready")
            project_id = self.open_project(page, SCENARIO)
            frame, panel = self.atlas(page)
            loader = panel.locator('[data-atlas-bind="game"]')
            expect(loader).to_be_enabled()
            loader.set_input_files(first)
            expect(panel.get_by_text("项目资源已关联", exact=True)).to_be_visible()
            binding = frame.evaluate("id=>atlasStatus(id)", project_id)["game"]
            frame.evaluate("""()=>{
                const original=IDBObjectStore.prototype.put;
                IDBObjectStore.prototype.put=function(...args){
                    if(this.name==='archives')throw new DOMException('模拟缓存已满','QuotaExceededError');
                    return original.apply(this,args);
                };
            }""")
            loader.set_input_files(replacement)
            expect(panel.locator("[data-atlas-resources] > [role='status']")).to_contain_text("设备未能保存本次资源绑定")
            self.assertEqual(frame.evaluate("id=>atlasStatus(id)", project_id)["game"], binding)
            self.assertEqual(frame.evaluate("studioDecoder.decode(studioReference('game/Ages.json'))"), "[0]")
            browser.close()

    @unittest.skipUnless(os.environ.get("STUDIO_SPLIT_EARTH_DIR") and os.environ.get("STUDIO_GLOBAL_GAME"),
                         "需要作者 Earth 分卷和 game 资源 ZIP")
    def test_split_map_and_game_bindings_reopen_by_project(self):
        earth = Path(os.environ["STUDIO_SPLIT_EARTH_DIR"])
        game = Path(os.environ["STUDIO_GLOBAL_GAME"])
        volumes = [earth / part for part in ("Earth.z01", "Earth.z02", "Earth.z03", "Earth.zip")]
        second = self.work / "independent.zip"
        with ZipFile(SCENARIO) as original, ZipFile(second, "w") as target:
            for entry in original.infolist():
                target.writestr(entry, original.read(entry))
            target.writestr("kaissreich/author/new-source.txt", "作者附件")
        legacy = self.work / "1440-legacy.zip"
        with ZipFile(earth / "combined.zip") as original, ZipFile(legacy, "w") as target:
            for entry in original.infolist():
                if entry.filename.startswith("Earth/scenarios/1440/") and not entry.is_dir():
                    target.writestr(entry.filename.removeprefix("Earth/scenarios/"), original.read(entry))
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(viewport={"width": 915, "height": 412})
            page.goto(self.url)
            page.wait_for_function("ready")
            first_id = self.open_project(page, SCENARIO)
            frame, panel = self.atlas(page)
            game_loader = panel.locator('[data-atlas-bind="game"]')
            expect(game_loader).to_be_enabled()
            game_loader.set_input_files(game)
            expect(panel.get_by_text("项目资源已关联", exact=True)).to_be_visible(timeout=120_000)
            map_loader = panel.locator('[data-atlas-bind="map"]')
            map_loader.set_input_files(volumes)
            expect(panel.get_by_text("Earth.zip · 4 卷 · Earth · 6596 省", exact=False)).to_be_visible(timeout=300_000)
            expect(panel.get_by_role("button", name="地图点选 / 涂选", exact=True)).to_be_enabled()
            self.assertTrue(frame.evaluate("async()=>{await globalReady();return !studioGlobal.archive}"))
            first = frame.evaluate("id=>atlasStatus(id,'Earth')", first_id)
            self.assertEqual(first["map"]["provinces"], 6596)
            self.assertEqual(first["map"]["volumes"], 4)
            self.assertFalse(first["game"]["missing"])
            self.assertRegex(frame.evaluate("async()=> (await atlasCurrentColors(['FRA_工'])).colors.get(1)||''"),
                             r"^#[0-9a-f]{6}$")

            panel.get_by_role("button", name="关闭", exact=True).click()
            second_id = self.open_project(page, second)
            self.assertNotEqual(first_id, second_id)
            frame, panel = self.atlas(page)
            self.assertEqual(frame.evaluate("id=>atlasStatus(id,'Earth')", second_id), {"map": None, "game": None})
            panel.locator('[data-atlas-bind="map"]').set_input_files(volumes)
            expect(panel.get_by_text("Earth.zip · 4 卷 · Earth · 6596 省", exact=False)).to_be_visible(timeout=300_000)
            other = frame.evaluate("id=>atlasStatus(id,'Earth')", second_id)
            self.assertEqual(other["map"]["archiveId"], first["map"]["archiveId"])
            self.assertEqual(other["map"]["geometryKey"], first["map"]["geometryKey"])
            self.assertIsNone(other["game"])

            panel.get_by_role("button", name="关闭", exact=True).click()
            page.evaluate("flushDraft()")
            page.reload()
            page.wait_for_function("ready")
            self.assertEqual(page.evaluate("workbench.projects.current().id"), second_id)
            frame, panel = self.atlas(page)
            expect(panel.get_by_text("Earth.zip · 4 卷 · Earth · 6596 省", exact=False)).to_be_visible()
            panel.get_by_label("省份编号（逗号分隔）", exact=True).fill("20,22")
            panel.get_by_role("button", name="地图点选 / 涂选", exact=True).click()
            picker = frame.locator("dialog.studio-atlas-picker[open]")
            expect(picker.get_by_text("已选 2 个省份", exact=False)).to_be_visible(timeout=120_000)
            picker.get_by_text("地图图例", exact=True).click()
            expect(picker.get_by_text("79 · FRA_工", exact=True)).to_be_visible()
            picker.get_by_role("button", name="应用选择", exact=True).click()
            expect(panel.get_by_label("省份编号（逗号分隔）", exact=True)).to_have_value("20, 22")
            panel.get_by_role("button", name="关闭", exact=True).click()

            legacy_id = self.open_project(page, legacy)
            frame, panel = self.atlas(page)
            self.assertTrue(frame.evaluate("!hasField(studioGraph('').root,'depositsMapKey')"))
            expect(panel.locator('[data-atlas-bind="map"]')).to_be_enabled()
            panel.locator('[data-atlas-bind="map"]').set_input_files(volumes)
            expect(panel.get_by_text("Earth.zip · 4 卷 · Earth · 6596 省", exact=False)).to_be_visible(timeout=300_000)
            legacy_binding = frame.evaluate("id=>atlasStatus(id)", legacy_id)["map"]
            self.assertEqual(legacy_binding["shape"], "afe27708bf02fd6")
            self.assertIsNone(legacy_binding["scenarioShape"])
            self.assertEqual(legacy_binding["geometryKey"], first["map"]["geometryKey"])
            browser.close()


if __name__ == "__main__":
    unittest.main()
