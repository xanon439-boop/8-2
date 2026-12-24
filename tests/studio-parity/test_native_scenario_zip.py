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

    def open_archive(self, page, path, tag, choices=None):
        previous = page.evaluate("workbench.projects.current()?.id || null")
        page.locator("#open").set_input_files(path)
        if choices:
            dialog = page.locator("dialog[open]").filter(has_text="选择要编辑的剧本")
            expect(dialog).to_be_visible()
            buttons = dialog.get_by_role("button")
            options = buttons.all_text_contents()
            self.assertCountEqual([label.split(" · ", 1)[0] for label in options], [*choices, "取消"])
            for index, label in enumerate(options):
                if label.split(" · ", 1)[0] == tag:
                    buttons.nth(index).click()
                    break
            else:
                self.fail("Missing requested scenario " + tag)
        expect(page.locator("#project"), f"opening {path}").to_have_text(tag, timeout=60000)
        page.wait_for_function("""previous=>!busy&&workbench.projects.current()?.persisted&&
            workbench.projects.current().id!==previous""", arg=previous, timeout=60000)
        return page.evaluate("workbench.projects.current().id")

    def write_archive(self, filename, files):
        path = self.work / filename
        with ZipFile(path, "w", ZIP_DEFLATED) as archive:
            for name, data in files.items():
                archive.writestr(name, data)
        return path

    def choose_recent(self, page, events, tag):
        page.locator("#creator-projects").click()
        recent = page.get_by_role("dialog").filter(has_text="最近项目")
        recent.get_by_role("button", name=re.compile(r"^(?:当前 · )?Earth \/ " + re.escape(tag) + r"(?=\s|$)")).click()
        expect(page.locator("#project")).to_have_text(tag, timeout=60000)
        page.wait_for_function("!busy && !openOwner && !exportOwner")
        events.locator("dialog.studio-parity[open]").locator(".studio-back").click()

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
                ids[tag] = self.open_archive(page, path, tag, choices=TAGS)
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
            editor.get_by_role("button", name="检查与导出", exact=True).click()
            page.locator("dialog[open]").get_by_role("button", name="给游戏导入", exact=True).click()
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

    def test_shared_folder_selection_isolates_prefixed_sidecars_and_draft_sources(self):
        parent = "作者压缩目录/"
        names = {"border": "1440", "border_workshop": "kaissreich"}
        files = {}
        for tag, source in names.items():
            for name, data in self.source[source].items():
                if name not in {"preview.png", "focuses.json"}:
                    relative = name.replace(source, tag)
                    files[parent + relative] = data
            files[parent + tag + "_author-notes.txt"] = tag.encode()
            files[parent + tag + "_OWNER_RECOVERY.json"] = json.dumps({"owner": tag}).encode()
            files[parent + "attachments/" + tag + "_drawing.txt"] = tag.encode()
        files[parent + "unattributed.txt"] = b"unattributed"
        fixture = self.write_archive("shared-directory.zip", files)
        bad_title = self.write_archive(
            "shared-directory-bad-title.zip",
            {**files, parent + "border_workshop_INFO.json": b'{"Data_Scenario_Info": []}'},
        )
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, errors = self.page(browser)
            page.locator("#open").set_input_files(bad_title)
            options = page.get_by_role("dialog").filter(has_text="选择要编辑的剧本")
            expect(options.get_by_text(re.compile("无法读取剧本标题.*border_workshop_INFO.json.*Data_Scenario_Info"))) \
                .to_be_visible()
            title = json.loads(files[parent + "border_INFO.json"])["Data_Scenario_Info"][0]["Name"]
            expect(options.get_by_role("button", name="border · " + title + " · " + parent.rstrip("/"),
                                       exact=True)).to_be_visible()
            options.get_by_role("button", name="取消", exact=True).click()
            page.wait_for_function("!busy")
            self.open_archive(page, fixture, "border", choices=names)
            self.open_archive(page, fixture, "border_workshop", choices=names)
            for tag in ("border", "border_workshop", "border"):
                self.choose_recent(page, events, tag)
                target = self.export_full(page, events, "selected-" + tag + ".zip")
                expect(events.locator("dialog[data-studio-full-export][open]").get_by_text(
                    re.compile("未带入归属不明的附件.*unattributed.txt")
                )).to_be_visible()
                other = next(name for name in names if name != tag)
                with ZipFile(target) as archive:
                    self.assertEqual(archive.read(parent + tag), self.source[names[tag]][names[tag]])
                    self.assertEqual(archive.read(parent + tag + "_author-notes.txt"), tag.encode())
                    owner = json.loads(archive.read(parent + tag + "_OWNER_RECOVERY.json"))
                    self.assertEqual(owner, {"owner": tag})
                    self.assertEqual(archive.read(parent + "attachments/" + tag + "_drawing.txt"), tag.encode())
                    self.assertNotIn(parent + other + "_OWNER_RECOVERY.json", archive.namelist())
                    self.assertNotIn(parent + "attachments/" + other + "_drawing.txt", archive.namelist())
                    self.assertNotIn(parent + "unattributed.txt", archive.namelist())
                events.get_by_role("dialog").filter(has=events.locator("a[download]")).last \
                    .get_by_role("button", name="关闭", exact=True).click()
                full = events.locator("dialog[data-studio-full-export][open]")
                if full.is_visible():
                    full.get_by_role("button", name="关闭", exact=True).click()
            page.evaluate("""async () => {
              await draftTxn([projectStores.zip], 'readwrite',
                stores => stores[projectStores.zip].delete(activeProject.source.archiveId));
            }""")
            page.reload()
            page.wait_for_function("ready && !busy && !openOwner && !exportOwner")
            expect(page.locator("#draft")).to_contain_text("请重新关联原包")
            page.locator("#creator-projects").click()
            recent = page.get_by_role("dialog").filter(has_text="最近项目")
            row = recent.locator(".creator-project-row").filter(has_text=re.compile(r"Earth \/ border(?!_)"))
            row.get_by_label("重新关联原包", exact=True).set_input_files(fixture)
            expect(page.locator("#draft")).to_contain_text("已核对并关联原始剧本 ZIP", timeout=60000)
            recent.get_by_role("button", name="关闭", exact=True).click()
            page.reload()
            page.wait_for_function("ready && !busy && !openOwner && !exportOwner")
            expect(page.locator("#project")).to_have_text("border", timeout=60000)
            reopened = self.export_full(page, page.frames[2], "selected-after-reload.zip")
            with ZipFile(reopened) as archive:
                self.assertEqual(archive.read(parent + "border"), self.source["1440"]["1440"])
                self.assertNotIn(parent + "border_workshop_OWNER_RECOVERY.json", archive.namelist())
            self.assertEqual(errors, [])

    def test_native_1440_country_slots_and_global_rules(self):
        fixture = self.pack("ordinary-1440.zip", ("1440",), lambda tag, name: tag + "/" + name)
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, errors = self.page(browser)
            self.open_archive(page, fixture, "1440")

            def open_editor():
                page.locator("#full-editor").click()
                editor = events.locator("dialog.studio-parity[open]")
                expect(editor).to_be_visible()
                return editor

            def section(editor, name):
                button = editor.locator("nav").get_by_role("button", name=name, exact=True, include_hidden=True)
                group = button.locator("xpath=ancestor::details")
                if group.count() and not group.evaluate("details=>details.open"):
                    group.locator("summary").click()
                button.click()

            editor = open_editor()
            editor.get_by_label("制造宣称所需回合", exact=True).fill("83")
            editor.get_by_role("button", name="应用剧本设置", exact=True).click()
            expect(editor.get_by_role("status").first).to_have_text("已应用剧本设置")
            section(editor, "国家与首都")
            editor.get_by_label("剧本国家", exact=True).select_option("2")
            expect(editor.get_by_label("首都省份编号", exact=True)).to_have_value("62")
            editor.get_by_role("button", name="开局", exact=True).click()
            expect(editor.get_by_label("国家", exact=True)).to_have_value("1")
            editor.get_by_label("省份开局幸福度（%）", exact=True).filter(visible=True).fill("77")
            editor.get_by_role("button", name="应用此国开局修改", exact=True).filter(visible=True).click()
            expect(editor.get_by_role("status").first).to_contain_text("已应用")
            happiness = "of(studioGraph('').root,'lHappiness').map(row=>val(row,'value'))"
            self.assertEqual(events.evaluate(happiness), [75, 77])
            editor.get_by_role("button", name="工业", exact=True).click()
            expect(editor.get_by_label("编辑国家", exact=True)).to_have_value("2")
            editor.get_by_label("基础战争支持度（%）", exact=True).fill("63")
            editor.get_by_role("button", name="应用国家工业与法案", exact=True).click()
            expect(editor.get_by_role("status").first).to_contain_text("已应用")
            section(editor, "外交")
            editor.get_by_role("button", name="保存关系", exact=True).click()
            expect(editor.get_by_role("alert")).to_contain_text("请选择剧本中存在的国家")
            section(editor, "国家与首都")
            editor.get_by_label("剧本国家", exact=True).select_option("1")
            self.assertFalse(events.evaluate("!!studioDoc('_Zetvl')"))
            editor.get_by_role("button", name="移除国家", exact=True).click()
            events.locator("dialog.studio-confirm[open]").get_by_role("button", name="确认移除", exact=True).click()
            expect(editor.get_by_label("剧本国家", exact=True).locator("option")).to_have_count(1)
            expect(editor.get_by_label("首都省份编号", exact=True)).to_have_value("62")
            self.assertEqual(events.evaluate("studioDoc('').countrySlots"), [0, 1])
            while editor.count() > 0:
                editor.locator(".studio-back").click()
            page.evaluate("flushDraft()")
            page.reload()
            page.wait_for_function("ready && !busy && !openOwner && !exportOwner")
            events = page.frames[2]
            expect(page.locator("#project")).to_have_text("1440")
            editor = open_editor()
            expect(editor.get_by_label("制造宣称所需回合", exact=True)).to_have_value("83")
            self.assertEqual(events.evaluate(happiness), [77])
            self.assertEqual(events.evaluate(
                "studioSettingsData.numberAt(of(studioGraph('').root,'initialWarBases')[0],'value','F')"), 63)
            self.assertEqual(errors, [])
            browser.close()

    def test_country_removal_with_no_optional_files_exports_unchanged_owners(self):
        tag = "1440"
        raw = self.pack("country-owner-original.zip", (tag,), lambda key, name: key + "/" + name)
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, errors = self.page(browser)
            self.open_archive(page, raw, tag)
            owners = bytes(events.evaluate("""()=>{
                const root=studioGraph('_PD').root;
                replace(root,'lProvinceOwners',of(root,'lProvinceOwners')
                    .map(owner=>val(owner,'value')===2?boxed(0):owner));
                return [...Wire.pack(root)];
            }"""))
            source_info = json.loads(self.source[tag][tag + "_INFO.json"])
            source_info["Data_Scenario_Info"][0]["Civs"] = 1
            fixture = self.write_archive("country-owner-no-optional.zip", {
                tag + "/" + tag: self.source[tag][tag],
                tag + "/" + tag + "_PD": owners,
                tag + "/" + tag + "_W": self.source[tag][tag + "_W"],
                tag + "/" + tag + "_INFO.json": json.dumps(source_info).encode(),
            })
            self.open_archive(page, fixture, tag)
            page.locator("#full-editor").click()
            editor = events.locator("dialog.studio-parity[open]")
            button = editor.locator("nav").get_by_role("button", name="国家与首都", exact=True, include_hidden=True)
            group = button.locator("xpath=ancestor::details")
            if group.count() and not group.evaluate("details=>details.open"):
                group.locator("summary").click()
            button.click()
            editor.get_by_label("剧本国家", exact=True).select_option("2")
            editor.get_by_role("button", name="移除国家", exact=True).click()
            events.locator("dialog.studio-confirm[open]").get_by_role("button", name="确认移除", exact=True).click()
            expect(editor.get_by_label("剧本国家", exact=True).locator("option")).to_have_count(1)
            self.assertTrue(events.evaluate("sameBytes(studioDoc('_PD').bytes,studioDoc('_PD').original)"))
            editor.get_by_role("button", name="检查与导出", exact=True).click()
            page.locator("dialog[open]").get_by_role("button", name="给游戏导入", exact=True).click()
            bundle = events.locator("dialog[data-studio-bundle][open]")
            bundle.get_by_role("button", name="生成修改包", exact=True).click()
            link = events.locator("a[download]:visible")
            with page.expect_download() as output:
                link.last.click()
            path = self.work / "country-owner-unchanged-patch.zip"
            output.value.save_as(path)
            with ZipFile(path) as archive:
                owner_path = "assets/map/Earth/scenarios/1440/1440_PD"
                manifest = json.loads(archive.read("studio-base.json"))
                self.assertEqual(manifest["countrySlots"], [1, 0])
                self.assertEqual(manifest["files"][owner_path], sha256(owners))
                self.assertEqual(archive.read(owner_path), owners)
            self.assertEqual(errors, [])
            browser.close()

    def test_primary_file_is_not_a_second_project_when_tag_ends_in_pd(self):
        tag = "border_PD"
        for_prefix = (tag + "/", "", "assets/map/Earth/scenarios/" + tag + "/")
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, errors = self.page(browser)
            for i, prefix in enumerate(for_prefix):
                source = self.source["1440"]
                files = {prefix + name.replace("1440", tag): data for name, data in source.items()}
                fixture = self.write_archive(f"native-suffix-{i}.zip", files)
                self.open_archive(page, fixture, tag)
                expect(page.get_by_role("dialog").filter(has_text="选择要编辑的剧本")).to_have_count(0)
                self.assertEqual(events.evaluate("globalDigest(studioDoc('').bytes)"), sha256(source["1440"]))
            self.assertEqual(errors, [])

    def test_focus_preview_mirror_and_referenced_media_follow_current_documents(self):
        tag = "1440"
        root = "assets/map/Earth/scenarios/1440/"
        icon = "assets/frontline/focuses/audit-icon.png"
        story = "assets/gfx/events/audit-story.png"
        age = "assets/game/Ages.json"
        unused = "assets/frontline/focuses/unused-author-icon.png"
        image_data = image(32, 24, [140, 20, 40, 255])
        story_data = image(42, 23, [40, 100, 80, 255])
        preview = image(30, 20, [210, 80, 20, 255])
        focus_data = json.dumps({"trees": {"ran": [
            {"id": "audit_preview", "name": "原始港口", "col": 0, "row": 0,
             "image": "focuses/scenario/preview.png", "onComplete": [["nativeEvent", "bridge_opening"]]},
            {"id": "audit_icon", "name": "配套图标", "col": 1, "row": 0, "image": "focuses/audit-icon.png"},
        ]}}, ensure_ascii=False).encode()
        files = {root + name: data for name, data in self.source[tag].items()}
        files.update({root + "1440_FOCUSES.json": focus_data, root + "focuses.json": focus_data,
                      icon: image_data, story: story_data, unused: image_data,
                      age: b'{"Age":[{"Name":"Author reference age"}]}'})
        with ZipFile(HANDOFF_PROJECT) as existing:
            files[root + "events/1440_E"] = existing.read(
                "assets/map/Earth/scenarios/river-workshop/events/river-workshop_E")
        fixture = self.write_archive("native-media-and-alias.zip", files)
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, errors = self.page(browser)
            self.open_archive(page, fixture, tag)
            page.get_by_role("button", name="事件", exact=True).click()
            pane = events.locator("#editor")
            expect(pane.get_by_role("heading", name="桥梁通行", exact=True)).to_be_visible()
            pane.get_by_text("重复触发与弹窗设置", exact=True).click()
            story_field = pane.get_by_label("事件配图", exact=True)
            story_field.fill("audit-story.png")
            story_field.press("Tab")
            page.locator("#full-editor").click()
            editor = events.locator("dialog.studio-parity[open]")
            editor.get_by_role("button", name="预览与检查", exact=True).click()
            editor.get_by_label("选择预览图 PNG").set_input_files(
                {"name": "preview.png", "mimeType": "image/png", "buffer": preview})
            expect(editor.get_by_text("已更新预览图 · 30 × 20", exact=True)).to_be_visible()
            while editor.count() > 0:
                editor.locator(".studio-back").click()
            page.get_by_role("button", name="国策", exact=True).click()
            focus = page.frames[1]
            field = focus.get_by_label("国策名称", exact=True)
            field.fill("作者编辑的港口")
            field.press("Tab")
            expect(focus.get_by_role("heading", name="作者编辑的港口", exact=True)).to_be_visible()
            artwork = focus.locator("#editor").get_by_alt_text("focuses/scenario/preview.png", exact=True)
            if not artwork.is_visible():
                focus.get_by_text("更换国策图标", exact=True).click()
            self.assertEqual(artwork.evaluate("img=>img.decode().then(()=>img.naturalWidth)"), 30)
            page.get_by_role("button", name="检查与导出", exact=True).click()
            publish = page.get_by_role("dialog").filter(has_text="检查与导出")
            publish.get_by_role("button", name="给游戏导入", exact=True).click()
            review = page.locator("dialog[data-creator-checks=game][open]")
            if review.is_visible():
                review.get_by_role("button", name="选择导出文件", exact=True).click()
            bundle = events.locator("dialog[data-studio-bundle][open]")
            expect(bundle.get_by_role("checkbox", name=re.compile("国策.*已修改"))).to_be_checked()
            expect(bundle.get_by_role("checkbox", name=re.compile("preview.png.*剧本修改"))).to_be_checked()
            bundle.get_by_role("button", name="生成修改包", exact=True).click()
            game = events.locator("a[download]:visible").last
            with page.expect_download() as pending:
                game.click()
            patch = self.work / "preview-game.zip"
            pending.value.save_as(patch)
            with ZipFile(patch) as archive:
                self.assertEqual(archive.read(root + "preview.png"), preview)
                self.assertEqual(json.loads(archive.read("studio-base.json"))["files"][root + "preview.png"],
                                 sha256(files[root + "preview.png"]))
            events.get_by_role("dialog").filter(has=events.locator("a[download]")).last \
                .get_by_role("button", name="关闭", exact=True).click()
            expect(page.locator("#draft")).to_contain_text("草稿已保存", timeout=15000)
            page.reload()
            page.wait_for_function("ready && !busy && !openOwner && !exportOwner")
            expect(page.locator("#project")).to_have_text(tag, timeout=60000)
            self.assertEqual(page.evaluate("""async () => {
              const path=workbench.resolveArt('focus','focuses/scenario/preview.png');
              return createImageBitmap(await (await fetch(workbench.assetURL(path))).blob()).then(bitmap=>{
                const size=[bitmap.width,bitmap.height];bitmap.close();return size;
              });
            }"""), [30, 20])
            target = self.export_full(page, page.frames[2], "complete-media-with-mirror.zip")
            with ZipFile(target) as archive:
                self.assertEqual(archive.read(root + "preview.png"), preview)
                focuses = archive.read(root + "1440_FOCUSES.json")
                self.assertEqual(archive.read(root + "focuses.json"), focuses)
                self.assertEqual(json.loads(focuses)["trees"]["ran"][0]["name"], "作者编辑的港口")
                self.assertEqual(archive.read(icon), image_data)
                self.assertEqual(archive.read(story), story_data)
                self.assertEqual(archive.read(age), files[age])
                self.assertNotIn(unused, archive.namelist())
            if saved := os.environ.get("STUDIO_CROSS_NATIVE_EXPORT"):
                Path(saved).write_bytes(target.read_bytes())
            reopened, reopened_events, reopened_errors = self.page(browser)
            self.open_archive(reopened, target, tag)
            reopened.get_by_role("button", name="事件", exact=True).click()
            editor = reopened_events.locator("#editor")
            expect(editor.get_by_text("由国策投递", exact=True)).to_have_count(1)
            editor.get_by_text("重复触发与弹窗设置", exact=True).click()
            picture = editor.get_by_alt_text("audit-story.png", exact=True)
            self.assertEqual(picture.evaluate("img=>img.decode().then(()=>img.naturalWidth)"), 42)
            self.assertEqual(reopened.evaluate("""async () => {
              const path=workbench.resolveArt('focus','focuses/audit-icon.png');
              return createImageBitmap(await (await fetch(workbench.assetURL(path))).blob()).then(bitmap=>{
                const width=bitmap.width;bitmap.close();return width;
              });
            }"""), 32)
            self.assertEqual(errors + reopened_errors, [])

    def test_legacy_shared_focus_is_written_to_the_native_handoff(self):
        root = "assets/map/Earth/scenarios/1440/"
        files = {root + name: data for name, data in self.source["1440"].items()
                 if name not in {"1440_FOCUSES.json", "focuses.json", "focus.json", "1440_CONTENT.json"}}
        focus = b'{"trees":{"ran":[{"id":"legacy","name":"Legacy port","col":0,"row":0}]}}'
        files["assets/frontline/focuses.json"] = focus
        fixture = self.write_archive("legacy-shared-focus.zip", files)
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, errors = self.page(browser)
            self.open_archive(page, fixture, "1440")
            page.locator("#focus").click()
            expect(page.frames[1].get_by_role("heading", name="Legacy port", exact=True)).to_be_visible()
            target = self.export_full(page, events, "legacy-shared-focus-handoff.zip")
            with ZipFile(target) as archive:
                self.assertEqual(archive.read(root + "1440_FOCUSES.json"), focus)
                self.assertEqual(archive.read(root + "focuses.json"), focus)
                self.assertEqual(archive.read("assets/frontline/focuses.json"), focus)
            reopened, _, reopened_errors = self.page(browser)
            self.open_archive(reopened, target, "1440")
            reopened.locator("#focus").click()
            expect(reopened.frames[1].get_by_role("heading", name="Legacy port", exact=True)).to_be_visible()
            self.assertEqual(errors + reopened_errors, [])

    def test_independent_focus_sidecar_and_shared_references_survive_edits(self):
        tag = "1440"
        root = "assets/map/Earth/scenarios/1440/"
        canonical = root + "1440_FOCUSES.json"
        sidecar = root + "focuses.json"
        shared = "assets/frontline/focuses.json"
        legacy_shared = "assets/frontline/focus.json"
        catalog = "assets/frontline/focus392/catalog.json"
        files = {root + name: data for name, data in self.source[tag].items()}
        files.update({
            canonical: b'{"trees":{"ran":[{"id":"audit","name":"Native port","col":0,"row":0}]}}',
            sidecar: b'{"trees":{"ran":[{"id":"other","name":"Independent port","col":0,"row":0}]}}\n',
            shared: b'{"trees":{"any":[{"id":"shared","name":"Shared port","col":0,"row":0}]}}\n',
            legacy_shared: b'{"trees":{"any":[{"id":"legacy","name":"Legacy shared port","col":0,"row":0}]}}\n',
            catalog: b'{"audit":{"oldName":"Native port","name":"Catalog port"}}\n',
        })
        fixture = self.write_archive("independent-focus.zip", files)
        with sync_playwright() as tools:
            browser = self.browser(tools)
            page, events, errors = self.page(browser)
            self.open_archive(page, fixture, tag)
            page.locator("#focus").click()
            focus = page.frames[1]
            expect(focus.get_by_role("heading", name="Native port", exact=True)).to_be_visible()
            initial = self.export_full(page, events, "independent-focus-untouched.zip")
            with ZipFile(initial) as archive:
                for name in (canonical, sidecar, shared, legacy_shared, catalog):
                    self.assertEqual(archive.read(name), files[name])

            page.close()
            page, events, edited_errors = self.page(browser)
            self.open_archive(page, initial, tag)
            focus = page.frames[1]
            page.get_by_role("button", name="国策", exact=True).click()
            title = focus.get_by_label("国策名称", exact=True)
            title.fill("Edited port")
            title.press("Tab")
            expect(focus.get_by_role("heading", name="Edited port", exact=True)).to_be_visible()
            edited = self.export_full(page, events, "independent-focus-edited.zip")
            with ZipFile(edited) as archive:
                self.assertEqual(json.loads(archive.read(canonical))["trees"]["ran"][0]["name"], "Edited port")
                for name in (sidecar, shared, legacy_shared, catalog):
                    self.assertEqual(archive.read(name), files[name])
            reopened, _, reopened_errors = self.page(browser)
            self.open_archive(reopened, edited, tag)
            reopened.locator("#focus").click()
            expect(reopened.frames[1].get_by_role("heading", name="Edited port", exact=True)).to_be_visible()
            self.assertEqual(errors + edited_errors + reopened_errors, [])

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
