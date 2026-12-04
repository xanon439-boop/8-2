import functools
import hashlib
import os
import subprocess
import tempfile
import threading
import unittest
from http.server import ThreadingHTTPServer
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

from playwright.sync_api import Error as PlaywrightError, expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


BASELINE = ROOT / "release/v399s3-file-authority/kaissreich_6596_文件化完整剧本.zip"
LEGACY = ROOT / "release/v399s4-studio-1.13/KR-Studio-1.13.apk"
INFO = "kaissreich/kaissreich_INFO.json"
ATTACHMENT = "kaissreich/author/独立附件.txt"


def project_zip(path, marker, change_baseline=False):
    with ZipFile(BASELINE) as original, ZipFile(path, "w", ZIP_DEFLATED) as archive:
        for entry in original.infolist():
            data = original.read(entry)
            if entry.filename == INFO and change_baseline:
                data += b"\n"
            archive.writestr(entry, data)
        archive.writestr(ATTACHMENT, marker)


def model(page, script, *args):
    return page.frames[2].evaluate(script, *args)


def read_author(page):
    return model(page, "() => studioSettingsData.metadata(studioDoc('_INFO.json').bytes).row.Author")


def edit_author(page, author):
    model(page, """author => {
        const {json,row}=studioSettingsData.metadata(studioDoc('_INFO.json').bytes);
        row.Author=author;
        studioSave('_INFO.json',studioSettingsData.textBytes(json));
    }""", author)


def open_zip(page, path, tag="kaissreich"):
    # The standard button parses the ZIP through the actual focus frame.
    page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(path))
    page.wait_for_function("() => !busy && document.getElementById('open').files.length===0")
    expect(page.locator("#project")).to_contain_text(tag)
    page.locator("#events").evaluate("node => node.click()")
    expect(page.locator("#events")).to_have_attribute("aria-pressed", "true")


def relink(page, project_id, file):
    page.evaluate("""() => {
        document.getElementById('relink-fixture')?.remove();
        const input=document.createElement('input');input.id='relink-fixture';input.type='file';document.body.append(input);
    }""")
    page.locator("#relink-fixture").set_input_files(str(file))
    return page.evaluate("id => workbench.projects.relink(id, document.getElementById('relink-fixture').files[0])", project_id)


class StudioProjectDraftTest(unittest.TestCase):
    def setUp(self):
        self.directory=tempfile.TemporaryDirectory(prefix="studio-projects-")
        self.addCleanup(self.directory.cleanup)
        self.work=Path(self.directory.name)
        with ZipFile(LEGACY) as old:
            (self.work / "legacy.html").write_bytes(old.read("assets/studio.html"))
        html=os.environ.get("STUDIO_PROJECT_DRAFT_HTML")
        if html:
            (self.work / "studio.html").write_bytes(Path(html).read_bytes())
        else:
            subprocess.run(["python3", "-B", str(ROOT / "tools/studio-parity/build.py"),
                            "--output", str(self.work / "studio.html")], check=True)
        self.source_a=self.work / "a.zip"
        self.source_b=self.work / "b.zip"
        self.wrong=self.work / "wrong.zip"
        project_zip(self.source_a, "原包 A 私有附件")
        project_zip(self.source_b, "原包 B 私有附件")
        project_zip(self.wrong, "错误备份", change_baseline=True)
        self.server=ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=self.work))
        thread=threading.Thread(target=self.server.serve_forever, daemon=True)
        thread.start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)
        self.url=f"http://127.0.0.1:{self.server.server_port}"

    def ready(self, page, path="studio.html"):
        page.goto(self.url + "/" + path)
        page.wait_for_function("ready", timeout=30000)
        page.locator("dialog[open]").evaluate_all("rows => rows.forEach(dialog => dialog.close())")

    def download(self, page, output, tag="kaissreich"):
        model(page, "() => studioFullScenarioExport(true)")
        link=page.frames[2].get_by_role("link", name=f"下载 {tag}_完整剧本.zip", exact=True)
        with page.expect_download() as exported:
            link.click()
        target=self.work / output
        exported.value.save_as(target)
        return target

    def test_migrate_link_switch_reload_and_export(self):
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            context=browser.new_context(accept_downloads=True)
            page=context.new_page()
            self.ready(page, "legacy.html")
            open_zip(page, self.source_a)
            edit_author(page, "迁移草稿 A")
            page.evaluate("flushDraft()")
            page.close()
            page=context.new_page()
            self.ready(page)
            self.assertEqual(read_author(page), "迁移草稿 A")
            a=page.evaluate("workbench.projects.current()")
            self.assertFalse(a["sourceLinked"])
            self.assertTrue(a["dirty"])
            with self.assertRaisesRegex(PlaywrightError, "原包底稿不同"):
                relink(page, a["id"], self.wrong)
            self.assertFalse(page.evaluate("workbench.projects.current().sourceLinked"))
            self.assertEqual(read_author(page), "迁移草稿 A")
            self.assertTrue(relink(page, a["id"], self.source_a))
            self.assertEqual(page.evaluate("workbench.projects.current().sourceHash"), hashlib.sha256(self.source_a.read_bytes()).hexdigest())
            page.evaluate("workbench.projects.recordIntent({mode:'copy',tag:'later',sourceTag:'kaissreich'})")

            open_zip(page, self.source_b)
            b=page.evaluate("workbench.projects.current()")
            self.assertNotEqual(a["id"], b["id"])
            self.assertEqual((a["map"],a["tag"]), (b["map"],b["tag"]))
            edit_author(page, "独立草稿 B")
            page.evaluate("id => workbench.projects.activate(id)", a["id"])
            self.assertEqual(read_author(page), "迁移草稿 A")
            self.assertEqual(page.evaluate("workbench.projects.current().intent.tag"), "later")
            page.close()
            page=context.new_page()
            self.ready(page)
            self.assertEqual(page.evaluate("workbench.projects.current().id"), a["id"])
            self.assertEqual(read_author(page), "迁移草稿 A")
            page.locator("#events").evaluate("node => node.click()")
            a_out=self.download(page, "out-a.zip")
            with ZipFile(a_out) as archive:
                self.assertEqual(archive.read(ATTACHMENT).decode(), "原包 A 私有附件")
                self.assertIn("迁移草稿 A", archive.read(INFO).decode())
            page.frames[2].locator("dialog[open]").evaluate_all("nodes => nodes.forEach(node => node.close())")
            page.evaluate("id => workbench.projects.activate(id)", b["id"])
            self.assertEqual(read_author(page), "独立草稿 B")
            self.assertIsNone(page.evaluate("workbench.projects.current().intent"))
            b_out=self.download(page, "out-b.zip")
            with ZipFile(b_out) as archive:
                self.assertEqual(archive.read(ATTACHMENT).decode(), "原包 B 私有附件")
                self.assertIn("独立草稿 B", archive.read(INFO).decode())
            browser.close()

    def test_zip_quota_preserves_edits_and_allows_same_zip_relink(self):
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            context=browser.new_context()
            page=context.new_page()
            self.ready(page)
            page.evaluate("""() => {
                const put=IDBObjectStore.prototype.put;
                IDBObjectStore.prototype.put=function(...args){
                    if(this.name==='projectArchives')throw new DOMException('测试存储配额','QuotaExceededError');
                    return put.apply(this,args);
                };
            }""")
            open_zip(page, self.source_a)
            row=page.evaluate("workbench.projects.current()")
            self.assertTrue(row["persisted"])
            self.assertFalse(row["sourceLinked"])
            expect(page.locator("#draft")).to_contain_text("原包未保留")
            edit_author(page, "配额异常后的编辑")
            page.evaluate("flushDraft()")
            page.close()
            page=context.new_page()
            self.ready(page)
            self.assertEqual(read_author(page), "配额异常后的编辑")
            self.assertFalse(page.evaluate("!!workbench.projects.source()"))
            with self.assertRaisesRegex(PlaywrightError, "SHA-256 不符"):
                relink(page, row["id"], self.source_b)
            self.assertTrue(relink(page, row["id"], self.source_a))
            self.assertEqual(read_author(page), "配额异常后的编辑")
            self.assertTrue(page.evaluate("!!workbench.projects.source()"))
            browser.close()

    def test_concurrent_windows_keep_both_edits(self):
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            context=browser.new_context()
            left=context.new_page()
            self.ready(left)
            open_zip(left, self.source_a)
            original=left.evaluate("workbench.projects.current().id")
            left.evaluate("flushDraft()")
            right=context.new_page()
            self.ready(right)
            self.assertEqual(right.evaluate("workbench.projects.current().id"), original)
            edit_author(left, "先保存的窗口")
            left.evaluate("flushDraft()")
            edit_author(right, "并发窗口草稿")
            right.evaluate("flushDraft()")
            fork=right.evaluate("workbench.projects.current().id")
            self.assertNotEqual(fork,original)
            self.assertEqual(read_author(right), "并发窗口草稿")
            self.assertEqual(len(right.evaluate("workbench.projects.list()")["projects"]),2)
            right.evaluate("id => workbench.projects.activate(id)", original)
            self.assertEqual(read_author(right), "先保存的窗口")
            right.evaluate("id => workbench.projects.activate(id)", fork)
            self.assertEqual(read_author(right), "并发窗口草稿")
            self.assertTrue(right.evaluate("workbench.projects.current().sourceLinked"))
            browser.close()

    def test_denied_storage_keeps_in_session_projects_and_reports_error(self):
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page=browser.new_page()
            page.add_init_script("indexedDB.open=()=>{throw new DOMException('测试存储权限','SecurityError')}")
            self.ready(page)
            expect(page.locator("#draft")).to_contain_text("测试存储权限")
            open_zip(page, self.source_a)
            active=page.evaluate("workbench.projects.current()")
            self.assertFalse(active["persisted"])
            edit_author(page, "权限错误仍保留")
            self.assertFalse(page.evaluate("flushDraft()"))
            open_zip(page, self.source_b)
            page.evaluate("id => workbench.projects.activate(id)", active["id"])
            self.assertEqual(read_author(page), "权限错误仍保留")
            self.assertTrue(page.evaluate("!!workbench.projects.source()"))
            self.assertFalse(page.evaluate("saveAndLeave()"))
            page.evaluate("() => changed(frames[tab].contentWindow)")
            expect(page.locator("#draft")).to_contain_text("仍有未能保存的项目修改")
            self.assertFalse(page.evaluate("flushDraft()"))
            expect(page.locator("#draft")).to_contain_text("仍有未能保存的项目修改")
            expect(page.locator("#draft")).to_contain_text("测试存储权限")
            browser.close()

    def test_derived_projects_keep_their_own_source_after_restart(self):
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            context=browser.new_context(accept_downloads=True)
            page=context.new_page()
            self.ready(page)
            open_zip(page, self.source_a)
            donor=page.evaluate("workbench.projects.current()")
            copy=model(page, "() => projectAPI.openDerivedScenario('copy',{tag:'copyqa',name:'可独立恢复的副本'})")
            self.assertNotEqual(copy, donor["id"])
            self.assertEqual(page.evaluate("workbench.projects.current().sourceHash"), donor["sourceHash"])
            blank=model(page, "() => projectAPI.openDerivedScenario('new',{tag:'blankqa',name:'可恢复的空白剧本',civ:'GER',capital:1})")
            self.assertNotEqual(blank, copy)
            page.close()
            page=context.new_page()
            self.ready(page)
            self.assertEqual(page.evaluate("workbench.projects.current().id"), blank)
            self.assertTrue(page.evaluate("workbench.projects.source().synthetic"))
            blank_out=self.download(page, "blank.zip", "blankqa")
            with ZipFile(blank_out) as archive:
                self.assertIn("assets/map/Earth/scenarios/blankqa/blankqa_PD", archive.namelist())
                self.assertFalse(any(name.endswith("独立附件.txt") for name in archive.namelist()))
            page.frames[2].locator("dialog[open]").evaluate_all("nodes => nodes.forEach(node => node.close())")
            page.evaluate("id => workbench.projects.activate(id)", copy)
            self.assertEqual(page.evaluate("workbench.projects.current().intent.sourceTag"), "kaissreich")
            copy_out=self.download(page, "copy.zip", "copyqa")
            with ZipFile(copy_out) as archive:
                root="assets/map/Earth/scenarios/copyqa/"
                self.assertEqual(archive.read(root + "author/独立附件.txt").decode(), "原包 A 私有附件")
                self.assertIn(root + "copyqa_PD", archive.namelist())
                self.assertNotIn("assets/map/Earth/scenarios/kaissreich/kaissreich", archive.namelist())
            page.frames[2].locator("dialog[open]").evaluate_all("nodes => nodes.forEach(node => node.close())")
            open_zip(page, blank_out, "blankqa")
            reopened=page.evaluate("workbench.projects.current()")
            self.assertEqual(reopened["map"], "Earth")
            self.assertNotEqual(reopened["id"],blank)
            self.assertEqual(reopened["intent"]["mode"], "new-edited")
            self.assertEqual(reopened["intent"]["sourceTag"], "kaissreich")
            edit_author(page, "重开后仍可编辑")
            page.evaluate("id => workbench.projects.activate(id)", blank)
            page.evaluate("id => workbench.projects.activate(id)", reopened["id"])
            self.assertEqual(page.evaluate("workbench.projects.current().intent.mode"), "new-edited")
            self.assertEqual(read_author(page), "重开后仍可编辑")
            browser.close()


if __name__ == "__main__":
    unittest.main()
