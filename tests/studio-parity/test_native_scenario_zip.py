import functools
import hashlib
from http.server import ThreadingHTTPServer
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
from threading import Thread
import unittest
from zipfile import ZIP_DEFLATED, ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler, image

sys.path.insert(0, str(ROOT / "tools"))
from jser import Reader


TAGS = ("1440", "kaissreich")
EXISTING_PROJECT = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"
HANDOFF_PROJECT = ROOT / "release/v399s4-studio-1.14/River-1440-Scenario.zip"
RELEASE_KR_SOURCE = ROOT / "assets/map/Earth/scenarios/kaissreich"
NOTE = "author/external-note.txt"
AUTHOR = "保留作者署名 · 复验"


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def native_values(data, kind, field):
    stream = Reader(data)
    record = stream.read()
    if stream.o != len(data) or record.cls.rsplit(".", 1)[-1] != kind:
        raise ValueError("Unexpected native serialized object " + kind)
    values = record.fields[field]
    if values.cls != "java.util.ArrayList" or values.fields["size"] != len(values.fields["_list"]):
        raise ValueError("Unexpected native serialized list " + field)
    return values.fields["_list"]


class NativeScenarioZipTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        earth_setting = os.environ.get("STUDIO_GLOBAL_EARTH")
        if not earth_setting:
            raise unittest.SkipTest("STUDIO_GLOBAL_EARTH must name the original Earth archive or a directory with combined.zip")
        earth = Path(earth_setting)
        if earth.is_dir():
            earth /= "combined.zip"
        if not earth.is_file():
            raise FileNotFoundError(earth)
        temp = tempfile.TemporaryDirectory(prefix="studio-native-scenario-")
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
            subprocess.run(["python3", "-B", ROOT / "tools/studio-parity/build.py", "--output", output], check=True)
        cls.source = {}
        with ZipFile(earth) as archive:
            cls.scenario_index = archive.read("Earth/scenarios/Age_of_Civilizations")
            for tag in TAGS:
                prefix = "Earth/scenarios/" + tag + "/"
                cls.source[tag] = {entry.filename.removeprefix(prefix): archive.read(entry)
                                   for entry in archive.infolist()
                                   if entry.filename.startswith(prefix) and not entry.is_dir()}
                required = {tag, tag + "_PD", tag + "_INFO.json", "events/" + tag + "_E", "preview.png"}
                if not required <= cls.source[tag].keys():
                    raise ValueError("The original Earth sample is missing scenario files for " + tag)
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=cls.work))
        Thread(target=server.serve_forever, daemon=True).start()
        cls.addClassCleanup(server.server_close)
        cls.addClassCleanup(server.shutdown)
        cls.url = f"http://127.0.0.1:{server.server_port}/studio.html"

    def pack(self, file_name, tags, layout, annotate=False):
        path = self.work / file_name
        with ZipFile(path, "w", ZIP_DEFLATED) as archive:
            if len(tags) > 1:
                archive.writestr("Age_of_Civilizations", self.scenario_index)
            for tag in tags:
                files = self.source[tag]
                if annotate:
                    files = {**files, NOTE: ("作者原始附件 · " + tag).encode()}
                    if tag == "kaissreich":
                        files["focuses.json"] = files[tag + "_FOCUSES.json"]
                for name, data in files.items():
                    archive.writestr(layout(tag, name), data)
        return path

    def browser(self, tools):
        return tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])

    def page(self, browser):
        page = browser.new_page(viewport={"width": 1000, "height": 650}, accept_downloads=True)
        page.set_default_timeout(20000)
        page_errors = []
        page.on("pageerror", lambda error: page_errors.append(str(error)))
        page.goto(self.url)
        page.wait_for_function("ready && !busy && !openOwner && !exportOwner")
        return page, page.frames[2], page_errors

    def open_archive(self, page, path, tag, choices=False):
        previous = page.evaluate("workbench.projects.current()?.id || null")
        page.locator("#open").set_input_files(path)
        if choices:
            dialog = page.locator("dialog[open]").filter(has_text="选择要编辑的剧本")
            expect(dialog).to_be_visible()
            buttons = dialog.get_by_role("button")
            options = buttons.all_text_contents()
            self.assertCountEqual([label.split("/")[-1] for label in options], [*TAGS, "取消"])
            for index, label in enumerate(options):
                if label.split("/")[-1] == tag:
                    buttons.nth(index).click()
                    break
            else:
                self.fail("Missing requested scenario " + tag)
        expect(page.locator("#project"), f"opening {path}").to_have_text(tag, timeout=60000)
        page.wait_for_function("""previous=>!busy&&workbench.projects.current()?.persisted&&
            workbench.projects.current().id!==previous""", arg=previous, timeout=60000)
        return page.evaluate("workbench.projects.current().id")

    def assert_native(self, events, tag):
        sample = self.source[tag]
        actual = events.evaluate("""async () => {
          const snapshot=projectAPI.snapshot();
          return {
            scope:[snapshot.scope.map,snapshot.scope.tag],
            countrySlots:snapshot.tags,
            provinces:of(studioGraph('_PD').root,'lProvinceOwners').length,
            main:await globalDigest(studioDoc('').bytes),
            owners:await globalDigest(studioDoc('_PD').bytes),
            preview:await globalDigest(studioDoc('preview.png').bytes),
            events:await globalDigest(snapshot.oe),
            focuses:snapshot.of ? await globalDigest(snapshot.of) : null,
            info:await globalDigest(studioDoc('_INFO.json').original),
            documentTags:[...new Set(projectAPI.docs().filter(([,doc])=>!doc.readOnly).map(([,doc])=>doc.scenario))]
          };
        }""")
        self.assertEqual(actual, {
            "scope": ["Earth", tag],
            "countrySlots": native_values(sample[tag], "Scenario_GameData", "lCivsTags"),
            "provinces": len(native_values(sample[tag + "_PD"], "Scenario_GameData_Province2", "lProvinceOwners")),
            "main": sha256(sample[tag]), "owners": sha256(sample[tag + "_PD"]),
            "preview": sha256(sample["preview.png"]), "events": sha256(sample["events/" + tag + "_E"]),
            "focuses": sha256(sample[tag + "_FOCUSES.json"]) if tag + "_FOCUSES.json" in sample else None,
            "info": sha256(sample[tag + "_INFO.json"]), "documentTags": [tag],
        })

    def export_full(self, page, events, filename):
        page.get_by_role("button", name="检查与导出", exact=True).click()
        publish = page.locator("dialog[open]").filter(has_text="检查与导出")
        publish.get_by_role("button", name=re.compile("^给他人继续制作")).click()
        review = page.locator("dialog[data-creator-checks=full][open]")
        if review.is_visible():
            review.get_by_role("button", name="继续导出完整剧本", exact=True).click()
        link = events.locator("a[download]:visible").last
        expect(link).to_be_visible(timeout=30000)
        with page.expect_download() as pending:
            link.click()
        target = self.work / filename
        pending.value.save_as(target)
        return target

    def assert_game_export(self, page, events, preview):
        review = page.locator("dialog[data-creator-checks=game][open]")
        if review.is_visible():
            review.get_by_role("button", name="选择导出文件", exact=True).click()
        bundle = events.locator("dialog[data-studio-bundle][open]")
        bundle.get_by_role("button", name="生成修改包", exact=True).click()
        link = events.locator("a[download]:visible").last
        expect(link).to_be_visible(timeout=30000)
        with page.expect_download() as pending:
            link.click()
        target = self.work / "author-game.zip"
        pending.value.save_as(target)
        with ZipFile(target) as exported:
            manifest = json.loads(exported.read("studio-base.json"))
            root = "assets/map/Earth/scenarios/1440/"
            member = root + "preview.png"
            info = root + "1440_INFO.json"
            self.assertEqual((manifest["map"], manifest["tag"]), ("Earth", "1440"))
            self.assertEqual(manifest["files"][member], sha256(self.source["1440"]["preview.png"]))
            self.assertEqual(manifest["files"][info], sha256(self.source["1440"]["1440_INFO.json"]))
            self.assertEqual(exported.read(member), preview)
            self.assertEqual(json.loads(exported.read(info))["Data_Scenario_Info"][0]["Author"], AUTHOR)
            self.assertFalse(any("kaissreich" in name for name in exported.namelist()))
        events.locator("dialog[open]").last.get_by_role("button", name="关闭", exact=True).click()

    def test_opens_real_earth_scenario_from_flat_folder_and_full_path(self):
        layouts = {
            "flat.zip": lambda tag, name: name.split("/")[-1],
            "one-folder.zip": lambda tag, name: tag + "/" + name,
            "earth-scenarios.zip": lambda tag, name: "Earth/scenarios/" + tag + "/" + name,
            "full-path.zip": lambda tag, name: "assets/map/Earth/scenarios/" + tag + "/" + name,
        }
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, page_errors = self.page(browser)
            for filename, layout in layouts.items():
                with self.subTest(filename=filename):
                    archive = self.pack(filename, ("1440",), layout)
                    self.open_archive(page, archive, "1440")
                    self.assert_native(events, "1440")
            self.assertEqual(page_errors, [])

    def test_selects_each_real_scenario_in_one_zip_without_mixing_sources(self):
        path = self.pack("two-scenarios.zip", TAGS, lambda tag, name: tag + "/" + name, annotate=True)
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, page_errors = self.page(browser)
            ids = {}
            for tag in TAGS:
                ids[tag] = self.open_archive(page, path, tag, choices=True)
                self.assert_native(events, tag)
            self.assertNotEqual(ids["1440"], ids["kaissreich"])
            page.evaluate("id=>workbench.projects.activate(id)", ids["1440"])
            self.assert_native(events, "1440")
            page.locator("#full-editor").click()
            editor = events.locator("dialog.studio-parity[open]")
            author = editor.get_by_label("作者", exact=True)
            expect(author).to_have_value("Lukasz Jakowski")
            author.fill(AUTHOR)
            editor.get_by_role("button", name="应用剧本设置", exact=True).click()
            expect(editor.get_by_text("已应用剧本设置", exact=True)).to_be_visible()
            editor.get_by_role("button", name="预览与检查", exact=True).click()
            preview = image(30, 20, [170, 90, 60, 255])
            editor.get_by_label("选择预览图 PNG").set_input_files({
                "name": "author-preview.png", "mimeType": "image/png", "buffer": preview,
            })
            expect(editor.get_by_text("已更新预览图 · 30 × 20", exact=True)).to_be_visible()
            editor.get_by_role("button", name="导出修改", exact=True).click()
            self.assert_game_export(page, events, preview)
            target = self.export_full(page, events, "author-roundtrip.zip")
            with ZipFile(target) as exported:
                names = exported.namelist()
                self.assertFalse(any("kaissreich" in name for name in names), names)
                root = "1440/"
                self.assertEqual(exported.read(root + NOTE), "作者原始附件 · 1440".encode())
                self.assertEqual(exported.read(root + "preview.png"), preview)
                source_info = json.loads(self.source["1440"]["1440_INFO.json"])
                source_info["Data_Scenario_Info"][0]["Author"] = AUTHOR
                source_info["Data_Scenario_Info"][0]["iEventSize"] = len(native_values(
                    self.source["1440"]["events/1440_E"], "Events_GameData", "lEvents"))
                self.assertEqual(json.loads(exported.read(root + "1440_INFO.json")), source_info)
                for name in ("1440", "1440_PD", "events/1440_E"):
                    self.assertEqual(exported.read(root + name), self.source["1440"][name])
            reopened, reopened_events, reopened_errors = self.page(browser)
            self.open_archive(reopened, target, "1440")
            reopened.locator("#full-editor").click()
            expect(reopened_events.locator("dialog.studio-parity[open]").get_by_label("作者", exact=True)) \
                .to_have_value(AUTHOR)
            self.assertEqual(reopened_events.evaluate("globalDigest(studioDoc('preview.png').bytes)"), sha256(preview))
            self.assertEqual(page_errors + reopened_errors, [])

    def test_existing_studio_project_keeps_author_data(self):
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, page_errors = self.page(browser)
            self.open_archive(page, EXISTING_PROJECT, "kaissreich")
            self.assertEqual(events.evaluate("""() => {
              const state=projectAPI.snapshot();
              const node=JSON.parse(state.f).trees.ger.find(value=>value.id==='GER_interfaction_committee');
              return [state.scope.map,state.scope.tag,of(studioGraph('_PD').root,'lProvinceOwners').length,
                fileModel(state.oe,schema).native.length,node.onStart[0][1],node.onComplete[0][1]];
            }"""), ["Earth", "kaissreich", 6596, 14, "kr_ger_committee_opening", "kr_ger_lvp_negotiation"])
            self.open_archive(page, HANDOFF_PROJECT, "river-workshop")
            self.assertEqual(events.evaluate("""() => {
              const state=projectAPI.snapshot(), intent=state.scope.derivation;
              const node=JSON.parse(state.f).trees.ger[0];
              return [state.scope.map,state.scope.tag,intent?.mode,intent?.sourceTag,intent?.scenario.author,
                fileModel(state.oe,schema).native.length,node.id,node.onComplete[0][1]];
            }"""), ["Earth", "river-workshop", "new-edited", "1440", "制作台示例", 1,
                    "restore_bridges", "bridge_opening"])
            self.assertEqual(page_errors, [])

    def test_release_kaissreich_zip_contains_the_original_files_and_opens(self):
        fixture = os.environ.get("STUDIO_NATIVE_RELEASE_KR")
        if not fixture:
            self.skipTest("Set STUDIO_NATIVE_RELEASE_KR to the downloaded kaissreich.zip")
        tag = "kaissreich"
        expected = {tag + "/" + str(path.relative_to(RELEASE_KR_SOURCE)): path.read_bytes()
                    for path in RELEASE_KR_SOURCE.rglob("*") if path.is_file()}
        with ZipFile(fixture) as archive:
            members = [entry.filename for entry in archive.infolist() if not entry.is_dir()]
            self.assertEqual(sorted(members), sorted(expected))
            for name in members:
                self.assertEqual(sha256(archive.read(name)), sha256(expected[name]), name)
        focus_text = expected[tag + "/" + tag + "_FOCUSES.json"].decode("utf-8-sig")
        trees = json.loads(re.sub(r"^[ \t]*//[^\r\n]*", "", focus_text, flags=re.MULTILINE))["trees"]
        metadata = json.loads(expected[tag + "/" + tag + "_INFO.json"])["Data_Scenario_Info"][0]
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, page_errors = self.page(browser)
            self.open_archive(page, fixture, tag)
            actual = events.evaluate("""async () => {
              const state=projectAPI.snapshot(), trees=JSON.parse(state.f).trees;
              return [state.scope.map,state.scope.tag,state.tags,
                of(studioGraph('_PD').root,'lProvinceOwners').length,
                Object.values(trees).reduce((sum,tree)=>sum+tree.length,0),fileModel(state.oe,schema).native.length,
                await globalDigest(studioDoc('').bytes),await globalDigest(studioDoc('_PD').bytes),
                await globalDigest(state.of),await globalDigest(state.oe),await globalDigest(studioDoc('preview.png').bytes)];
            }""")
            self.assertEqual(actual, ["Earth", tag,
                native_values(expected[tag + "/" + tag], "Scenario_GameData", "lCivsTags"),
                len(native_values(expected[tag + "/" + tag + "_PD"], "Scenario_GameData_Province2", "lProvinceOwners")),
                sum(len(tree) for tree in trees.values()), metadata["iEventSize"],
                *(sha256(expected[tag + "/" + name]) for name in (tag, tag + "_PD", tag + "_FOCUSES.json",
                                                                  "events/" + tag + "_E", "preview.png"))])
            flat = self.work / "kaissreich-flat.zip"
            with ZipFile(flat, "w", ZIP_DEFLATED) as archive:
                for name, data in expected.items():
                    archive.writestr(name.rsplit("/", 1)[-1], data)
            self.open_archive(page, flat, tag)
            event_prefix = tag + "/events/" + tag
            event_files = {"events/" + name.removeprefix(event_prefix): sha256(data)
                           for name, data in expected.items() if name.startswith(event_prefix)}
            self.assertEqual(events.evaluate("""async names=>Object.fromEntries(await Promise.all(names.map(async name=>{
              const entry=studioDoc(name);
              return [name,entry&&await globalDigest(entry.original)];
            })))""", list(event_files)), event_files)
            self.assertEqual(page_errors, [])
