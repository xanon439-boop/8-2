import functools
import io
import json
from http.server import ThreadingHTTPServer
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest
from zipfile import ZIP_DEFLATED, ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler, image


def global_fixture():
    fixture = io.BytesIO()
    with ZipFile(fixture, "w", ZIP_DEFLATED) as archive:
        archive.writestr("assets/game/terrain_types/Age_of_Civilizations", "plain;")
        archive.writestr(
            "assets/game/terrain_types/plain.json",
            "{sName:Plains\nsIconName:plain\noColor:{fR:0.12,fG:0.8,fB:0.4,}\nfMovementCost:0.1,}",
        )
        archive.writestr("assets/game/lines/Age_of_Civilizations", "")
        archive.writestr("assets/game/lines/stripe.png", image(12, 8, [90, 60, 30, 255]))
    return fixture.getvalue()


class StudioIntegrationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="studio-parity-integration-")
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name)
        subprocess.run(
            ["python3", "-B", str(ROOT / "tools/studio-parity/build.py"), "--output", str(self.path / "studio.html")],
            check=True,
        )
        handler = functools.partial(ServerHandler, directory=self.temp.name)
        server = ThreadingHTTPServer(("127.0.0.1", 0), handler)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        self.url = f"http://127.0.0.1:{server.server_port}/studio.html"

    def open_workbench(self, page):
        page.goto(self.url)
        expect(page.locator("#draft")).to_contain_text("草稿")
        self.assertEqual(len(page.frames), 3)
        return page.frames[2]

    def choose_game_export_files(self, page, events):
        page.wait_for_function("""() =>
          document.querySelector('dialog[data-creator-checks=game][open]') ||
          document.querySelector('iframe[title="剧本事件"]').contentDocument.querySelector('dialog[data-studio-bundle][open]')
        """)
        review = page.locator("dialog[data-creator-checks=game][open]")
        if review.is_visible():
            proceed = review.get_by_role("button", name="选择导出文件", exact=True)
            self.assertEqual(proceed.count(), 1, review.inner_text())
            proceed.click()
        bundle = events.locator("dialog[data-studio-bundle][open]")
        expect(bundle).to_be_visible()
        return bundle

    def test_startup_explains_unsupported_webview(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page()
            page.add_init_script("Object.hasOwn = undefined")
            page.goto(self.url)
            expect(page.locator("#draft")).to_contain_text("请更新 Android System WebView 或 Chrome")
            self.assertEqual(page.locator("iframe").count(), 0)
            browser.close()

    def test_touch_keeps_one_editor_and_back_closes_top_layer(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(has_touch=True, is_mobile=True, viewport={"width": 980, "height": 720})
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            events = self.open_workbench(page)
            scenario = ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
            page.locator("#open").set_input_files(str(scenario))
            expect(page.locator("#project")).to_contain_text("kaissreich")

            def tap(selector):
                bounds = page.locator(selector).bounding_box()
                self.assertIsNotNone(bounds, selector)
                page.touchscreen.tap(bounds["x"] + bounds["width"] / 2, bounds["y"] + bounds["height"] / 2)

            tap("#full-editor")
            dialogs = events.locator("dialog[open]")
            editor = dialogs.filter(has_text="剧本编辑器")
            expect(editor).to_have_count(1)
            author = editor.get_by_label("作者", exact=True)
            author.fill("触屏连点草稿")
            editor.get_by_role("button", name="应用剧本设置", exact=True).tap()
            expect(editor.get_by_text("已应用剧本设置", exact=True)).to_be_visible()
            author.focus()
            for selector in ("#full-editor", "#full-editor", "#full-editor", "#global-editor", "#focus",
                             "#events", "#audit", "#library", "#open", "#export"):
                tap(selector)
                expect(dialogs).to_have_count(1)
                expect(page.locator("dialog[open]")).to_have_count(0)
            expect(author).to_be_focused()
            expect(author).to_have_value("触屏连点草稿")
            expect(page.locator("#global-editor")).to_have_attribute("aria-disabled", "true")
            self.assertEqual(page.locator("#global-editor").evaluate("button => button.tabIndex"), -1)
            self.assertEqual(page.evaluate("workbench.tab"), "events")
            page.locator("#global-editor").focus()
            page.keyboard.press("Enter")
            expect(dialogs).to_have_count(1)

            events.evaluate("() => { projectAPI.scenarioEditor(); projectAPI.globalEditor(); }")
            expect(dialogs).to_have_count(1)
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            expect(dialogs).to_have_count(0)
            expect(page.locator("#global-editor")).not_to_have_attribute("aria-disabled", "true")
            tap("#export")
            page.locator("dialog[open]").get_by_role("button", name="另存为新剧本", exact=True).tap()
            expect(page.locator("dialog[open]")).to_have_count(0)
            expect(dialogs).to_have_count(1)
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            expect(dialogs).to_have_count(0)
            expect(page.locator("#global-editor")).not_to_have_attribute("aria-disabled", "true")

            tap("#global-editor")
            expect(dialogs).to_have_count(1)
            expect(dialogs.locator("strong").first).to_have_text("全局编辑器")
            for selector in ("#global-editor", "#global-editor", "#full-editor"):
                tap(selector)
                expect(dialogs).to_have_count(1)
            dialogs.locator(".studio-back").tap()
            expect(dialogs).to_have_count(0)
            page.add_init_script("""if (window === top) {
                const original = crypto.subtle.digest.bind(crypto.subtle);
                crypto.subtle.digest = async (...args) => {
                    crypto.subtle.digest = original;
                    await new Promise(resolve => { window.releaseProjectArchiveDigest = resolve; });
                    return original(...args);
                };
            }""")
            self.assertTrue(page.evaluate("draftSaveCurrent(false)"))
            page.reload()
            events = self.open_workbench(page)
            page.wait_for_function("typeof releaseProjectArchiveDigest === 'function'")
            expect(page.locator("#draft")).to_have_text("已恢复上次草稿")
            editor_button = page.locator("#full-editor")
            expect(editor_button).to_have_attribute("aria-disabled", "true")
            tap("#full-editor")
            expect(events.locator("dialog[open]")).to_have_count(0)
            page.evaluate("releaseProjectArchiveDigest()")
            expect(editor_button).not_to_have_attribute("aria-disabled", "true", timeout=30000)
            tap("#full-editor")
            expect(events.get_by_label("作者", exact=True)).to_have_value("触屏连点草稿")
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            tap("#audit")
            host_dialogs = page.locator("dialog[open]")
            host_dialogs.get_by_role("button", name="校准回合日 · 1936-01-01", exact=True).tap()
            expect(host_dialogs).to_have_count(1)
            expect(host_dialogs.last.locator('input[type="date"]')).to_have_value("1936-01-01")
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            expect(host_dialogs).to_have_count(1)
            expect(host_dialogs.locator("h2")).to_have_text("剧本检查")
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            expect(host_dialogs).to_have_count(0)
            self.assertEqual(errors, [])
            browser.close()

    def test_scenario_export_ignores_repeat_taps_and_cancelled_compression(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(has_touch=True, is_mobile=True, viewport={"width": 980, "height": 720})
            events = self.open_workbench(page)
            page.locator("#open").set_input_files(str(ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"))
            expect(page.locator("#project")).to_contain_text("kaissreich", timeout=60000)
            page.wait_for_function("ready && !busy && !openOwner")
            page.locator("#full-editor").tap()
            editor = events.locator("dialog.studio-parity[open]")
            editor.get_by_label("作者", exact=True).fill("验证导出连点")
            editor.get_by_role("button", name="应用剧本设置", exact=True).tap()
            expect(editor.get_by_text("已应用剧本设置", exact=True)).to_be_visible()
            events.evaluate("""() => {
                const original=JSZip.prototype.generateAsync;
                window.compressions=[];
                JSZip.prototype.generateAsync=function(...args){
                    return new Promise((resolve,reject)=>compressions.push({
                      finish:()=>original.apply(this,args).then(resolve,reject),
                      fail:()=>reject(Error('测试压缩失败'))
                    }));
                };
            }""")

            def open_bundle():
                editor.get_by_role("button", name="检查与导出", exact=True).tap()
                page.locator("dialog[open]").get_by_role("button", name="给游戏导入", exact=True).tap()
                return self.choose_game_export_files(page, events)

            def tap_repeat(locator):
                bounds = locator.bounding_box()
                page.touchscreen.tap(bounds["x"] + bounds["width"] / 2, bounds["y"] + bounds["height"] / 2)

            bundle = open_bundle()
            generate = bundle.get_by_role("button", name="生成修改包", exact=True)
            backup = bundle.get_by_role("button", name="备份勾选文件的原稿", exact=True)
            expect(backup).to_be_enabled()
            generate.tap()
            for button in (generate, generate, backup):
                tap_repeat(button)
            self.assertEqual(events.evaluate("compressions.length"), 1)
            expect(generate).to_be_disabled()
            expect(backup).to_be_disabled()
            events.evaluate("compressions[0].fail()")
            expect(bundle.get_by_text("测试压缩失败", exact=True)).to_be_visible()
            expect(generate).to_be_enabled()
            expect(backup).to_be_enabled()

            backup.tap()
            self.assertEqual(events.evaluate("compressions.length"), 2)
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            page.locator("#full-editor").tap()
            bundle = open_bundle()
            bundle.get_by_role("button", name="生成修改包", exact=True).tap()
            self.assertEqual(events.evaluate("compressions.length"), 3)
            events.evaluate("compressions[1].finish()")
            expect(events.locator("dialog[open]")).to_have_count(1)
            expect(bundle).to_be_visible()
            self.assertTrue(events.evaluate("studioDoc('_INFO.json').bytes !== studioDoc('_INFO.json').saved"))
            events.evaluate("compressions[2].finish()")
            expect(events.locator("dialog[open] h2")).to_have_text("保存 kaissreich_剧本修改.zip")
            expect(events.locator("dialog[open]")).to_have_count(1)
            browser.close()

    def test_global_export_cancel_respects_native_save_lifecycle(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(has_touch=True, is_mobile=True, viewport={"width": 980, "height": 720})
            page.add_init_script("""if (window === top) {
                window.saveCalls=[];
                window.ScenarioDocuments={
                  begin(token,name){ saveCalls.push(['begin',token,name]);return true; },
                  chunk(token){ saveCalls.push(['chunk',token]);return true; },
                  choose(token){ saveCalls.push(['choose',token]);return true; },
                  cancel(token){ saveCalls.push(['cancel',token]); }
                };
            }""")
            events = self.open_workbench(page)
            dialog = events.locator("dialog.studio-parity[open]")
            repack = dialog.get_by_role("button", name="导出重打包资源", exact=True)

            page.locator("#global-editor").tap()
            dialog.get_by_label("打开完整游戏 APK 或资源 ZIP", exact=True).set_input_files({
                "name": "native.zip", "mimeType": "application/zip", "buffer": global_fixture(),
            })
            expect(dialog.get_by_role("status")).to_contain_text("已打开 native.zip")
            events.evaluate("""() => {
                const rebuild=globalRebuild;
                let signalRepack;
                window.repackReady=new Promise(resolve=>{signalRepack=resolve;});
                globalRebuild=async()=>{
                  const blob=await rebuild();
                  return new Promise(resolve=>{
                    window.finishRepack=()=>{globalRebuild=rebuild;resolve(blob);};
                    signalRepack();
                  });
                };
            }""")
            repack.tap()
            events.evaluate("() => window.repackReady")
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            events.evaluate("async () => { finishRepack(); await new Promise(resolve=>setTimeout(resolve,0)); }")
            self.assertEqual(page.evaluate("saveCalls"), [])
            expect(events.locator("dialog[open]")).to_have_count(0)

            page.locator("#global-editor").tap()
            events.evaluate("""() => {
                const rebuild=globalRebuild;
                let signalFirstChunk;
                window.firstChunkStarted=new Promise(resolve=>{signalFirstChunk=resolve;});
                globalRebuild=async()=>{
                  const blob=await rebuild();
                  globalRebuild=rebuild;
                  blob.slice=(start,end)=>{
                    const part=Blob.prototype.slice.call(blob,start,end);
                    if(start===0){
                      const read=()=>Blob.prototype.arrayBuffer.call(part);
                      part.arrayBuffer=async()=>{
                        const bytes=await read();
                        return new Promise(resolve=>{
                          window.finishChunk=()=>resolve(bytes);
                          signalFirstChunk();
                        });
                      };
                    }
                    return part;
                  };
                  return blob;
                };
            }""")
            repack.tap()
            events.evaluate("() => window.firstChunkStarted")
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            events.evaluate("async () => { finishChunk(); await new Promise(resolve=>setTimeout(resolve,0)); }")
            calls = page.evaluate("saveCalls")
            self.assertEqual([entry[0] for entry in calls], ["begin", "cancel"])
            self.assertEqual(calls[0][1], calls[1][1])
            self.assertTrue(events.evaluate("studioGlobalExport == null"))

            page.locator("#global-editor").tap()
            repack.tap()
            page.wait_for_function("saveCalls.some(([kind])=>kind==='choose')")
            calls = page.evaluate("saveCalls.slice(2)")
            self.assertEqual([entry[0] for entry in calls], ["begin", "chunk", "choose"])
            self.assertTrue(all(entry[1] == calls[0][1] for entry in calls))
            self.assertTrue(page.evaluate("dismissEditorLayer()"))
            page.evaluate("([token,name])=>scenarioSaved(token,true,name)", calls[0][1:])
            self.assertTrue(events.evaluate("studioGlobalExport == null"))
            self.assertEqual(page.evaluate("saveCalls.length"), 5)
            browser.close()

    def test_global_presets_export_and_reopen_without_scenario(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(accept_downloads=True)
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            events = self.open_workbench(page)
            page.locator("#global-editor").click()
            dialog = events.locator("dialog.studio-parity[open]")
            expect(dialog).to_be_visible()
            dialog.get_by_label("打开完整游戏 APK 或资源 ZIP", exact=True).set_input_files({
                "name": "author.zip", "mimeType": "application/zip", "buffer": global_fixture(),
            })
            expect(dialog.get_by_role("status")).to_contain_text("已打开 author.zip")
            dialog.get_by_role("button", name="游戏规则与预设", exact=True).click()
            dialog.get_by_label("地形类型", exact=True).select_option("plain")
            dialog.get_by_label("移动花费", exact=True).fill("0.25")
            dialog.get_by_role("button", name="保存预设", exact=True).click()
            expect(dialog.get_by_text("已保存游戏预设", exact=True)).to_be_visible()
            dialog.get_by_label("项目", exact=True).select_option("lines")
            dialog.get_by_role("button", name="新增线条样式").click()
            dialog.get_by_label("资源标签", exact=True).fill("studio_line")
            dialog.get_by_label("纹理文件", exact=True).fill("stripe")
            dialog.get_by_text("水平镜像", exact=True).click()
            dialog.get_by_role("button", name="保存预设", exact=True).click()
            expect(dialog.get_by_text("已保存游戏预设", exact=True)).to_be_visible()
            self.assertEqual(events.evaluate("""async () => {
                const raw=await globalRead('game/lines/studio_line'), data=Wire.parse(raw).root;
                return [classId(data), val(data,'sImageName'), val(data,'flipX'),
                        new TextDecoder().decode(await globalRead('game/lines/Age_of_Civilizations'))];
            }"""), ["Line_GameData", "stripe", 1, "studio_line;"])
            dialog.get_by_role("button", name="资源与修改", exact=True).click()
            expect(dialog.get_by_text("game/lines/studio_line", exact=True)).to_be_visible()
            dialog.get_by_role("button", name="导出全局修改包", exact=True).click()
            with page.expect_download() as exported:
                events.get_by_role("link", name="下载 author_全局修改.zip", exact=True).click()
            patch_path = self.path / "preset-delta.zip"
            exported.value.save_as(patch_path)
            events.get_by_role("dialog").filter(has_text="保存全局编辑结果").get_by_role("button", name="关闭").click()
            dialog.get_by_role("button", name="导出重打包资源", exact=True).click()
            with page.expect_download() as rebuilt:
                events.get_by_role("link", name="下载 author-global-resources.zip", exact=True).click()
            repacked = self.path / "repacked.zip"
            rebuilt.value.save_as(repacked)
            with ZipFile(repacked) as archive:
                self.assertEqual(archive.read("assets/game/lines/Age_of_Civilizations"), b"studio_line;")
                line = archive.read("assets/game/lines/studio_line")
                self.assertEqual(line[:4], b"\xac\xed\x00\x05")
                terrain = json.loads(archive.read("assets/game/terrain_types/plain.json"))
                self.assertEqual(terrain["fMovementCost"], 0.25)
                self.assertEqual(terrain["oColor"], {"fR": 0.12, "fG": 0.8, "fB": 0.4})
            with ZipFile(patch_path) as archive:
                changes = json.loads(archive.read("global-assets.json"))["files"]
                self.assertEqual(len(changes), 3)
                self.assertEqual(archive.read("assets/game/lines/studio_line"), line)
            events = self.open_workbench(page)
            page.locator("#global-editor").click()
            dialog = events.locator("dialog.studio-parity[open]")
            expect(dialog.get_by_text("game/lines/studio_line", exact=True)).to_be_visible()
            page.on("dialog", lambda browser_dialog: browser_dialog.accept())
            dialog.get_by_label("打开完整游戏 APK 或资源 ZIP", exact=True).set_input_files({
                "name": "author.zip", "mimeType": "application/zip", "buffer": global_fixture(),
            })
            expect(dialog.get_by_role("status")).to_contain_text("已打开 author.zip")
            expect(dialog.get_by_text("当前没有全局文件改动。")).to_be_visible()
            dialog.get_by_label("导入全局修改包", exact=True).set_input_files(str(patch_path))
            expect(dialog.get_by_role("status")).to_contain_text("已导入全局修改包")
            expect(dialog.get_by_text("game/lines/studio_line", exact=True)).to_be_visible()
            dialog.get_by_role("button", name="撤销上次修改", exact=True).click()
            expect(dialog.get_by_text("当前没有全局文件改动。")).to_be_visible()
            self.assertEqual(errors, [])
            browser.close()

    def test_real_split_assets_edit_export_and_reopen(self):
        shared = os.environ.get("STUDIO_SPLIT_GAME_DIR")
        if not shared:
            self.skipTest("Set STUDIO_SPLIT_GAME_DIR to the original game.z01/game.z02/game.zip directory")
        source = Path(shared)
        parts = [source / name for name in ("game.z01", "game.z02", "game.zip")]
        original = source / "combined.zip"
        with sync_playwright() as playwright, ZipFile(original) as baseline:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(accept_downloads=True)
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            events = self.open_workbench(page)
            page.locator("#global-editor").click()
            dialog = events.locator("dialog.studio-parity[open]")
            chooser = dialog.get_by_label("打开完整游戏 APK 或资源 ZIP", exact=True)
            chooser.set_input_files(str(parts[2]))
            expect(dialog.get_by_role("status")).to_contain_text("同时选择全部分卷")
            chooser.set_input_files([str(parts[2]), str(parts[0])])
            expect(dialog.get_by_role("status")).to_contain_text("同时选择全部分卷")
            truncated = self.path / "game.z02"
            truncated.write_bytes(parts[1].read_bytes()[:-4096])
            chooser.set_input_files([str(parts[0]), str(truncated), str(parts[2])])
            expect(dialog.get_by_role("status")).to_contain_text("ZIP 文件数据被截断", timeout=20000)
            chooser.set_input_files([str(parts[2]), str(parts[0]), str(parts[1])])
            expect(dialog.get_by_role("status")).to_contain_text("已打开 game.zip", timeout=20000)
            self.assertEqual(events.evaluate("() => studioGlobal.archive.entries.size"), len(baseline.infolist()))
            samples = ["game/terrain_types/山地.json", "game/diplomacy_colors/packages/DEFAULT", "game/Governments.json", "game/unions/data"]
            hashes = events.evaluate("async paths=>Promise.all(paths.map(async path=>globalDigest(await globalRead(path))))", samples)
            self.assertEqual(hashes, [hashlib.sha256(baseline.read(path)).hexdigest() for path in samples])
            presets = events.evaluate("""async()=>{
              const rows=[];
              for(const [kind,path] of [
                ['allianceNames','game/alliance_names/1486597877665uvcwiurd'],
                ['ribbons','game/service_ribbons/0'], ['unions','game/unions/data'],
                ['diplomacy','game/diplomacy_colors/packages/DEFAULT'], ['lines','game/lines/1'],
                ['palette','game/pallets_of_civs_colors/1542232983034yzajpcwr/ger_f'],
                ['playable','game/civilizations/ADA']
              ]){
                const definition=globalPresetData.sections[kind];
                const model=globalPresetData.read(definition,await globalRead(path),'');
                const copy=globalPresetData.write(definition,model,path.split('/').at(-1));
                rows.push([kind,globalPresetData.read(definition,copy,'').schema]);
              }
              return rows;
            }""")
            self.assertEqual(dict(presets), {
                "allianceNames": "Alliances_Names_GameData", "ribbons": "ServiceRibbon_GameData",
                "unions": "Unions_GameData", "diplomacy": "DiplomacyColors_GameData2", "lines": "Line_GameData",
                "palette": "PalletOfCivsColors_Civ_GameData", "playable": "Civilization_GameData3",
            })
            dialog.get_by_role("button", name="游戏规则与预设", exact=True).click()
            dialog.get_by_label("地形类型", exact=True).select_option("山地")
            expect(dialog.get_by_label("基础发展修正", exact=True)).to_have_value("-0.02")
            dialog.get_by_label("移动花费", exact=True).fill("0.28")
            dialog.get_by_role("button", name="保存预设", exact=True).click()
            expect(dialog.get_by_text("已保存游戏预设", exact=True)).to_be_visible()
            dialog.get_by_role("button", name="导出全局修改包", exact=True).click()
            with page.expect_download() as exported:
                events.get_by_role("link", name="下载 game_全局修改.zip", exact=True).click()
            target = self.path / "split-edited.zip"
            exported.value.save_as(target)
            with ZipFile(target) as downloaded:
                path = "game/terrain_types/山地.json"
                changed = json.loads(downloaded.read("assets/" + path))
                inventory = json.loads(downloaded.read("global-assets.json"))["files"]
                self.assertEqual(changed["fMovementCost"], 0.28)
                self.assertEqual(changed["fBaseDevelopmentLevel"], -0.02)
                self.assertEqual(inventory[0]["before"], hashes[0])
            events = self.open_workbench(page)
            page.locator("#global-editor").click()
            expect(events.get_by_text("game/terrain_types/山地.json", exact=True)).to_be_visible(timeout=20000)
            self.assertEqual(events.evaluate("() => studioGlobal.archive.entries.size"), len(baseline.infolist()))
            dialog = events.locator("dialog.studio-parity[open]")
            dialog.get_by_role("button", name="关闭", exact=True).click()
            scenario = ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
            page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(scenario))
            expect(page.locator("#project")).to_contain_text("kaissreich", timeout=60000)
            page.wait_for_function("ready && !busy && !openOwner")
            page.locator("#full-editor").click()
            dialog = events.locator("dialog.studio-parity[open]")
            dialog.get_by_role("button", name="国家与首都", exact=True).click()
            self.assertIsNone(events.evaluate("() => studioReference('game/Governments.json') || null"))
            dialog.get_by_text("项目工具", exact=True).click()
            dialog.get_by_role("button", name="使用已打开的游戏资料", exact=True).click()
            expect(dialog.get_by_role("status")).to_contain_text("已载入")
            self.assertEqual(
                dialog.get_by_label("政府／意识形态", exact=True).locator("option[value='_威']").inner_text(),
                "威权民主主义 · _威",
            )
            expect(dialog.locator("#studio-country-tags option[value='ADA']")).to_have_count(1)
            self.assertEqual(events.evaluate("""async()=>{
               const doc=provinceProject.docs.get('reference:game/Governments.json');
               return [doc.readOnly,doc.referenceOrigin,await globalDigest(doc.bytes)];
            }"""), [True, "global", hashes[2]])
            self.assertEqual(errors, [])
            browser.close()

    def test_open_one_embedded_scenario_from_bare_split_map(self):
        shared = os.environ.get("STUDIO_SPLIT_EARTH_DIR")
        if not shared:
            self.skipTest("Set STUDIO_SPLIT_EARTH_DIR to the four original Earth map archive volumes")
        source = Path(shared)
        volumes = [source / ("Earth." + suffix) for suffix in ("zip", "z03", "z01", "z02")]
        with sync_playwright() as playwright, ZipFile(source / "combined.zip") as baseline:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(accept_downloads=True)
            page.set_default_timeout(30000)
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            events = self.open_workbench(page)
            page.locator("#global-editor").click()
            global_view = events.locator("dialog.studio-parity[open]")
            global_view.get_by_label("打开完整游戏 APK 或资源 ZIP", exact=True).set_input_files([str(p) for p in volumes])
            expect(global_view.get_by_role("status")).to_contain_text("已打开 Earth.zip", timeout=60000)
            choose = global_view.get_by_label("选择剧本", exact=True)
            self.assertEqual(choose.locator("option").all_text_contents(), ["Earth/1440", "Earth/kaissreich"])
            token = events.evaluate("""async () => {
                await globalWriteMany(new Map([['map/Earth/test-keep.txt',new TextEncoder().encode('draft')]]));
                return studioGlobal.token;
            }""")
            expect(global_view.get_by_text("map/Earth/test-keep.txt", exact=True)).to_be_visible()

            def select_scenario(tag):
                global_view.get_by_label("选择剧本", exact=True).select_option("Earth/" + tag)
                global_view.get_by_role("button", name="编辑此剧本", exact=True).click()

            def assert_scenario(tag, country_count, preview_width, expected_preview=None):
                expect(page.locator("#project")).to_have_text(tag, timeout=30000)
                pane = events.locator("dialog.studio-parity[open]").filter(has_text="Earth / " + tag)
                expect(pane).to_be_visible(timeout=30000)
                pane.get_by_role("button", name="预览与检查", exact=True).click()
                expect(pane.get_by_alt_text("剧本预览图", exact=True)).to_be_visible()
                self.assertTrue(pane.get_by_alt_text("剧本预览图", exact=True).evaluate(
                    "img=>img.decode().then(()=>img.naturalWidth===" + str(preview_width) + ")"
                ))
                result = events.evaluate("""async ()=>[
                    projectScope.map,projectScope.tag,
                    of(studioGraph('').root,'lCivsTags').length,
                    of(studioGraph('_PD').root,'lProvinceOwners').length,
                    await globalDigest(studioDoc('preview.png').bytes),
                    [...provinceProject.docs.values()].filter(x=>!x.readOnly).every(x=>x.scenario===projectScope.tag),
                    studioGlobal.token,studioGlobal.edits.size
                ]""")
                original = baseline.read("Earth/scenarios/" + tag + "/preview.png")
                expected = hashlib.sha256(expected_preview if expected_preview is not None else original).hexdigest()
                self.assertEqual(result, ["Earth", tag, country_count, 6596, expected, True, token, 1])
                return pane

            select_scenario("kaissreich")
            pane = assert_scenario("kaissreich", 184, 500)
            png = image(30, 20, [170, 90, 60, 255])
            pane.get_by_label("选择预览图 PNG").set_input_files({
                "name": "edited.png", "mimeType": "image/png", "buffer": png,
            })
            expect(pane.get_by_text("已更新预览图 · 30 × 20")).to_be_visible()
            while pane.count() > 0:
                pane.locator(".studio-back").click()
            page.locator("#global-editor").click()

            prompts = []

            def capture(prompt):
                prompts.append(prompt.message)
                prompt.dismiss()

            page.on("dialog", capture)
            select_scenario("1440")
            pane = assert_scenario("1440", 2, 327)
            self.assertTrue(events.evaluate("() => sameBytes(studioDoc('preview.png').original,studioDoc('preview.png').bytes)"))

            def switch_project(tag):
                while pane.count() > 0:
                    pane.locator(".studio-back").click()
                page.locator("#creator-projects").click()
                project_list = page.locator("dialog[open]")
                project_list.get_by_role("button", name="Earth / " + tag).click()

            switch_project("kaissreich")
            pane = assert_scenario("kaissreich", 184, 30, png)
            self.assertTrue(events.evaluate("() => !sameBytes(studioDoc('preview.png').original,studioDoc('preview.png').bytes)"))
            switch_project("1440")
            pane = assert_scenario("1440", 2, 327)
            self.assertTrue(events.evaluate("() => sameBytes(studioDoc('preview.png').original,studioDoc('preview.png').bytes)"))
            pane.get_by_label("选择预览图 PNG").set_input_files({
                "name": "edited.png", "mimeType": "image/png", "buffer": png,
            })
            expect(pane.get_by_text("已更新预览图 · 30 × 20")).to_be_visible()
            pane.get_by_role("button", name="检查与导出", exact=True).click()
            page.locator("dialog[open]").get_by_role("button", name="给游戏导入", exact=True).click()
            bundle = self.choose_game_export_files(page, events)
            bundle.get_by_role("button", name="生成修改包", exact=True).click()
            with page.expect_download() as exported:
                events.get_by_role("link", name="下载文件", exact=True).click()
            target = self.path / "selected-scenario.zip"
            exported.value.save_as(target)
            with ZipFile(target) as result:
                data = json.loads(result.read("studio-base.json"))
                self.assertEqual((data["map"], data["tag"]), ("Earth", "1440"))
                self.assertEqual(result.read("assets/map/Earth/scenarios/1440/preview.png"), png)
                self.assertFalse(any("kaissreich" in entry for entry in result.namelist()))
            self.assertEqual(prompts, [])
            self.assertEqual(errors, [])
            browser.close()

    def test_preview_undo_copy_keeps_source_dirty(self):
        scenario = ROOT / "release/v399s3-file-authority/kaissreich_6596_文件化完整剧本.zip"
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(accept_downloads=True)
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            events = self.open_workbench(page)
            page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(scenario))
            expect(page.locator("#project")).to_contain_text("kaissreich", timeout=60000)
            page.locator("#full-editor").click()
            dialog = events.locator("dialog.studio-parity[open]")
            dialog.get_by_role("button", name="预览与检查", exact=True).click()
            photo = image(48, 24, [28, 90, 42, 255])
            png = {"name": "test-preview.png", "mimeType": "image/png", "buffer": photo}
            dialog.get_by_label("选择预览图 PNG").set_input_files(png)
            expect(dialog.get_by_text("已更新预览图 · 48 × 24")).to_be_visible()
            self.assertTrue(events.evaluate("() => !sameBytes(studioDoc('preview.png').original,studioDoc('preview.png').bytes)"))
            self.assertTrue(events.evaluate("""() => {
              const doc=provinceProject.docs.get('Scenario_GameData');
              const original=doc.bytes;
              doc.bytes=original.slice();
              doc.bytes[doc.bytes.length-1]^=1;
              try {studioUndo();return false}
              catch(error) {return /编辑或导出/.test(error.message)}
              finally {doc.bytes=original}
            }"""))
            dialog.get_by_role("button", name="撤销上次修改", exact=True).click()
            self.assertTrue(events.evaluate("() => sameBytes(studioDoc('preview.png').original,studioDoc('preview.png').bytes)"))
            dialog.get_by_label("选择预览图 PNG").set_input_files(png)
            expect(dialog.get_by_text("已更新预览图 · 48 × 24")).to_be_visible()
            dialog.get_by_role("button", name="检查与导出", exact=True).click()
            page.locator("dialog[open]").get_by_role("button", name="另存为新剧本", exact=True).click()
            events.get_by_label("新剧本目录名", exact=True).fill("studio_copy")
            events.get_by_role("button", name="选择要导出的文件", exact=True).click()
            bundle = self.choose_game_export_files(page, events)
            preview = bundle.get_by_text("preview.png · 剧本修改", exact=True).locator("input")
            preview.uncheck()
            expect(bundle.get_by_text("按来源复制完整剧本。", exact=True)).to_be_visible()
            preview.check()
            bundle.get_by_role("button", name="生成修改包", exact=True).click()
            with page.expect_download() as exported:
                events.get_by_role("link", name="下载文件", exact=True).click()
            path = self.path / "copy.zip"
            exported.value.save_as(path)
            with ZipFile(path) as archive:
                info = json.loads(archive.read("studio-base.json"))
                self.assertEqual((info["mode"], info["sourceTag"], info["tag"]), ("copy", "kaissreich", "studio_copy"))
                self.assertEqual(archive.read("assets/map/Earth/scenarios/studio_copy/preview.png"), photo)
            events.get_by_label("选择已保存的文件以核对", exact=True).set_input_files(str(path))
            expect(page.locator("#delivery")).to_contain_text("已核对导出")
            self.assertTrue(events.evaluate("() => !sameBytes(studioDoc('preview.png').saved,studioDoc('preview.png').bytes)"))
            browser.close()
            self.assertEqual(errors, [])


if __name__ == "__main__":
    unittest.main()
