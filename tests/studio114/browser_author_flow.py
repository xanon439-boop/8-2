"""Exercise independent author projects and save their game imports in Chromium."""

import argparse
import hashlib
import json
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from zipfile import ZipFile

from playwright.sync_api import expect, sync_playwright


class OfflineHandler(SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass


def run(page_file, template, output, legacy, atlas, handoff):
    output.mkdir(parents=True, exist_ok=True)
    server = ThreadingHTTPServer(("127.0.0.1", 0), partial(OfflineHandler, directory=page_file.parent))
    Thread(target=server.serve_forever, daemon=True).start()
    try:
        with sync_playwright() as pw:
            browser = pw.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            context = browser.new_context(accept_downloads=True)
            page = context.new_page()
            page.set_default_timeout(12000)
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            page.goto(f"http://127.0.0.1:{server.server_port}/{page_file.name}")
            expect(page.locator("#draft")).to_contain_text("草稿")
            page.locator("#open").set_input_files(str(template))
            expect(page.locator("#project")).to_contain_text("1440" if legacy else "kaissreich", timeout=30000)
            events = page.frames[2]

            def current():
                return page.evaluate("workbench.projects.current()")

            def form(mode):
                page.evaluate("(mode) => {go('events'); api('events').newScenario(mode);}", mode)
                return events.locator("dialog[data-derived-scenario][open]")

            def download(mode, dest, update=False):
                page.wait_for_function("!busy && !openOwner && !exportOwner")
                if update:
                    page.evaluate("() => workbench.creatorChecks.open(frames.events.contentWindow,{export:true,target:'game',copy:{mode:'update-existing'}})")
                else:
                    page.evaluate("() => api('events').bundle()")
                report = page.locator("dialog[data-creator-checks][open]")
                if report.count():
                    choose = report.get_by_role("button", name="选择导出文件", exact=True)
                    assert choose.count(), report.inner_text()
                    choose.click()
                dialog = events.locator("dialog[data-studio-bundle][open]")
                dialog.get_by_role("button", name="生成修改包", exact=True).click()
                link = events.locator("a[download]:visible").last
                try:
                    link.wait_for(state="visible", timeout=15000)
                except Exception as exc:
                    raise AssertionError(dialog.inner_text() if dialog.count() else str(errors)) from exc
                with page.expect_download() as pending:
                    link.click()
                pending.value.save_as(dest)
                events.locator("dialog[open]").last.get_by_role("button", name="关闭", exact=True).click()
                with ZipFile(dest) as bundle:
                    manifest = json.loads(bundle.read("studio-base.json"))
                    if update:
                        assert manifest["version"] == 1 and "mode" not in manifest, manifest
                    else:
                        assert manifest["mode"] == mode, manifest
                        assert set(manifest["files"]) == {
                            member.filename for member in bundle.infolist()
                            if not member.is_dir() and member.filename != "studio-base.json"
                        }, manifest
                        if mode == "new-edited":
                            assert all(hashlib.sha256(bundle.read(name)).hexdigest() == digest
                                       for name, digest in manifest["files"].items())
                return manifest

            def full_zip(dest):
                page.wait_for_function("!busy && !openOwner && !exportOwner")
                page.evaluate("() => {go('events'); api('events').fullScenarioExport(true);}")
                link = events.locator("a[download]:visible").last
                link.wait_for(state="visible", timeout=20000)
                with page.expect_download() as pending:
                    link.click()
                pending.value.save_as(dest)
                events.locator("dialog[open]").last.get_by_role("button", name="关闭", exact=True).click()
                events.locator("dialog[data-studio-full-export][open]").get_by_role("button", name="关闭", exact=True).click()

            source = current()
            closed = form("new")
            closed.get_by_role("button", name="关闭", exact=True).click()
            assert current()["id"] == source["id"]
            clone = form("copy")
            clone.get_by_label("剧本名称", exact=True).fill("本地副本")
            assert clone.get_by_label("新剧本目录名", exact=True).input_value().startswith("scenario-")
            clone.get_by_label("新剧本目录名", exact=True).fill("author-clone")
            if legacy:
                clone.get_by_label("地图目录", exact=True).fill("Earth")
            clone.get_by_role("button", name="复制并打开项目", exact=True).click()
            expect(page.locator("#project")).to_contain_text("本地副本")
            copy = current()
            assert copy["id"] != source["id"] and copy["sourceHash"] == source["sourceHash"]
            copy_manifest = download("copy", output / "copy.zip")
            assert copy_manifest["sourceTag"] == source["tag"]
            if handoff:
                full_zip(output / "copy-author.zip")
            page.evaluate("(id) => workbench.projects.activate(id)", source["id"])
            assert current()["id"] == source["id"]

            blank = form("new")
            blank.get_by_label("剧本名称", exact=True).fill("离线空白开局")
            blank.get_by_label("新剧本目录名", exact=True).fill("offline-authored")
            if legacy:
                blank.get_by_label("地图目录", exact=True).fill("Earth")
            blank.get_by_label("第一个国家的标签", exact=True).fill("GER")
            blank.get_by_label("首都省份编号", exact=True).fill("11")
            blank.get_by_role("button", name="创建并打开项目", exact=True).click()
            try:
                expect(page.locator("#project")).to_contain_text("离线空白开局")
            except Exception as exc:
                raise AssertionError(blank.inner_text() if blank.count() else str(errors)) from exc
            independent = current()
            assert independent["id"] not in {source["id"], copy["id"]}
            initial = events.evaluate("""() => ({
                tags:countryTags(), count:M.native.length,
                assigned:of(studioGraph('_PD').root,'lProvinceOwners')
                  .map((item,index)=>[index,val(item,'value')]).filter(([,id])=>id),
                attachments: snapshotDocs().filter(([key])=>key.startsWith('studio:events')).length
            })""")
            assert initial == {"tags": ["GER"], "count": 0, "assigned": [[11, 1]], "attachments": 0}, initial
            events.evaluate("""() => {
                const main=studioGraph(''), owners=studioGraph('_PD').root;
                studioCountryAppend(main,of(main.root,'lCivsTags'),owners,'FRA',12);
                const next=studioGraph('_PD').root, rows=of(next,'lProvinceOwners');
                rows[13]=boxed(2);
                replace(next,'lProvinceOwners',rows);
                studioSave('_PD',Wire.pack(next));
            }""")
            if atlas:
                page.locator("#creator-map").click()
                editor = events.locator("dialog.studio-parity[open]")
                editor.locator("input[data-atlas-bind=map]").set_input_files(atlas)
                expect(editor.locator("fieldset[data-atlas-resources] > p")).to_contain_text("项目资源已关联", timeout=45000)
                assert events.evaluate("get(studioGraph('').root,'depositsMapKey').s.includes(':shape-')")
                events.evaluate("studioSaveMany(studioProvinceResourceEdit([13],0,4,'set'))")
                editor.get_by_role("button", name="关闭", exact=True).click()
            events.locator("#new").click()
            event_title = events.locator("#editor").get_by_label("标题", exact=True)
            if event_title.count():
                event_title.fill("作者离线事件")
                event_title.dispatch_event("change")
            assert events.evaluate("M.native.length") == 1
            assert events.evaluate("countryTags()") == ["GER", "FRA"]
            manifest = download("new-edited", output / "new-edited.zip")
            assert manifest["sourceTag"] == source["tag"] and manifest["countrySlots"] == [1], manifest
            assert ("template" if legacy else "layout") in manifest["scenario"], manifest
            page.evaluate("() => window.flushDraft()")
            page.reload()
            expect(page.locator("#project")).to_contain_text("离线空白开局", timeout=30000)
            events = page.frames[2]
            assert current()["id"] == independent["id"]
            assert events.evaluate("countryTags()") == ["GER", "FRA"]
            assert events.evaluate("M.native.length") == 1
            assert not errors, errors
            print("PASS cancel and original, independent copy, offline two nations/owners/event, verified ZIP and reload")
            if handoff:
                original_author_zip = output / "first-author.zip"
                full_zip(original_author_zip)
                with ZipFile(original_author_zip) as original:
                    entries = {item.filename: original.read(item) for item in original.infolist() if not item.is_dir()}
                with ZipFile(output / "new-edited.zip") as first_game_zip:
                    focus_path = next(path for path in entries if path.endswith("_FOCUSES.json"))
                    assert first_game_zip.read(focus_path) == entries[focus_path]
                manifest = json.loads(entries["studio-project.json"])
                assert manifest["intent"]["mode"] == "new-edited" and manifest["intent"]["handoffSlots"] == [1]

                context2 = browser.new_context(accept_downloads=True)
                page = context2.new_page()
                page.set_default_timeout(12000)
                page.goto(f"http://127.0.0.1:{server.server_port}/{page_file.name}")

                def open_new_context(filename, name):
                    page.wait_for_function("!busy && !openOwner && !exportOwner")
                    previous = current()
                    page.locator("#open").set_input_files(str(filename))
                    expect(page.locator("#project")).to_contain_text(name, timeout=30000)
                    page.wait_for_function("older => workbench.projects.current()?.id !== older", arg=previous and previous["id"])
                    page.wait_for_function("!busy && !openOwner && !exportOwner")
                    page.evaluate("() => go('events')")
                    return page.frames[2]

                events = open_new_context(output / "copy-author.zip", "author-clone")
                assert events.evaluate("projectAPI.derivedPublishPlan().mode") == "copy"
                copied = download("copy", output / "copy-after-handoff.zip")
                copy_root = "assets/map/Earth/scenarios/author-clone/author-clone"
                assert copied["files"][copy_root] == copy_manifest["files"][copy_root]
                assert copied["files"][copy_root + "_PD"] == copy_manifest["files"][copy_root + "_PD"]

                events = open_new_context(original_author_zip, "offline-authored")
                assert events.evaluate("projectAPI.derivedPublishPlan().mode") == "new-edited"
                events.evaluate("""() => {
                    studioSave('_FOCUSES.json',studioEncoder.encode(JSON.stringify({trees:{ger:[{
                        id:'handoff_focus',name:'交接后国策',turns:2,col:0,row:0
                    }]}})));
                }""")
                v1 = download("patch", output / "existing-after-handoff.zip", update=True)
                assert v1["tag"] == "offline-authored"
                if atlas:
                    events.evaluate("studioSaveMany(studioProvinceResourceEdit([13],0,7,'set'))")
                later = download("new-edited", output / "new-edited-after-handoff.zip")
                assert later["sourceTag"] == source["tag"] and later["countrySlots"] == [1]

                info_path = next(path for path in entries if path.endswith("offline-authored_INFO.json"))
                altered = json.loads(entries[info_path])
                altered["Data_Scenario_Info"][0]["Name"] = "作者手工修订"
                entries[info_path] = json.dumps(altered, ensure_ascii=False).encode()
                tampered = output / "manually-edited-author.zip"
                with ZipFile(tampered, "w") as archive:
                    for path, data in entries.items():
                        archive.writestr(path, data)
                events = open_new_context(tampered, "offline-authored")
                assert events.evaluate("projectAPI.derivedPublishPlan().mode") == "existing-only"
                assert events.evaluate("projectScope.handoffWarning.includes('已按实际剧本打开')")
                assert events.evaluate("studioSettingsData.metadata(studioDoc('_INFO.json').bytes).row.Name") == "作者手工修订"
                assert events.evaluate("studioScenarioCalendarDate()")
                assert events.evaluate("studioSave('_FOCUSES.json',studioEncoder.encode('{\"trees\":{\"ger\":[]}}'))")

                foreign = output / "foreign-annotation.zip"
                entries["studio-project.json"] = b'{"author_note":"same filename, independent format"}'
                with ZipFile(foreign, "w") as archive:
                    for path, data in entries.items():
                        archive.writestr(path, data)
                events = open_new_context(foreign, "offline-authored")
                assert events.evaluate("projectAPI.derivedPublishPlan()") is None
                print("PASS independent device restores both first-install intents, updates v1, preserves authored content after handoff, and ignores stale intent")
    finally:
        server.shutdown()


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("page", type=Path)
    ap.add_argument("template", type=Path)
    ap.add_argument("output", type=Path)
    ap.add_argument("--legacy", action="store_true")
    ap.add_argument("--atlas", type=Path)
    ap.add_argument("--handoff", action="store_true")
    args = ap.parse_args()
    run(args.page.resolve(), args.template.resolve(), args.output.resolve(), args.legacy, args.atlas, args.handoff)
