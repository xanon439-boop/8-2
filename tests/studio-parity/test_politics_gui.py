import functools
from http.server import ThreadingHTTPServer
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import threading
import unittest
from zipfile import ZIP_DEFLATED, ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


RULES = "kaissreich/kaissreich_RULES.json"
PARTIES = "assets/frontline/parties.json"
POLICY = "assets/frontline/political_rules.json"
GERMAN_RULER = "kr_ger_social_conservative"
INLINE_NAME = "作者内联测试党"


def game_json(raw):
    return json.loads(re.sub(r"^[ \t]*//[^\n]*", "", raw.decode("utf-8"), flags=re.M))


class StudioPoliticsGuiTest(unittest.TestCase):
    def test_sources_preset_unsaved_form_and_errors(self):
        with tempfile.TemporaryDirectory(prefix="studio-politics-gui-") as directory:
            root = Path(directory)
            app = os.environ.get("STUDIO_POLITICS_TEST_APK")
            html = root / "studio.html"
            if app:
                with ZipFile(app) as apk:
                    html.write_bytes(apk.read("assets/studio.html"))
            else:
                subprocess.run(["python3", "-B", str(ROOT / "tools/studio-parity/build.py"),
                                "--output", str(html)], check=True)
            with ZipFile(ROOT / "release/v399s5-party/kaissreich-Party-Studio.zip") as archive:
                source = {name: archive.read(name) for name in archive.namelist()}
            rules = game_json(source[RULES])
            inline = game_json(source[PARTIES])
            for row in inline["parties"]:
                if row["id"] == GERMAN_RULER:
                    row.update(name=INLINE_NAME, color="#112233")
            political = {key: {} for key in ("defaults", "countries", "parties", "families", "advisors", "focusParties")}
            political["defaults"]["electionYears"] = 9
            fixtures = {}
            for name, catalogs, shared in (
                ("inline-only", {"parties": inline, "politicalRules": political}, False),
                ("inline-with-shared", {"parties": inline, "politicalRules": political}, True),
                ("disabled", {"parties": False, "politicalRules": False}, True),
                ("shared", {"parties": True, "politicalRules": True}, True),
            ):
                path = root / (name + ".zip")
                patched = dict(source)
                patched[RULES] = json.dumps({**rules, "catalogs": catalogs}, ensure_ascii=False).encode()
                if not shared:
                    patched.pop(PARTIES)
                    patched.pop(POLICY)
                with ZipFile(path, "w", ZIP_DEFLATED) as archive:
                    for member, data in patched.items():
                        archive.writestr(member, data)
                fixtures[name] = path
            server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=directory))
            worker = threading.Thread(target=server.serve_forever, daemon=True)
            worker.start()
            try:
                self.mobile_cases(fixtures, f"http://127.0.0.1:{server.server_port}/studio.html")
            finally:
                server.shutdown()
                server.server_close()
                worker.join()

    def mobile_cases(self, fixtures, url):
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            try:
                for name, fixture in fixtures.items():
                    with self.subTest(name=name):
                        context = browser.new_context(
                            viewport={"width": 844, "height": 390} if name == "inline-with-shared"
                            else {"width": 390, "height": 844}, has_touch=True, is_mobile=True,
                            accept_downloads=True,
                        )
                        try:
                            self.inspect(context, name, fixture, url)
                        finally:
                            context.close()
            finally:
                browser.close()

    def inspect(self, context, name, fixture, url):
        page = context.new_page()
        errors = []
        page.on("pageerror", lambda error: errors.append(str(error)))
        page.set_default_timeout(45000)
        page.goto(url)
        page.locator("#open").set_input_files(fixture)
        expect(page.locator("#project")).to_have_text("kaissreich", timeout=60000)
        page.wait_for_function("!busy && workbench.projects.current()?.persisted")
        page.locator("#full-editor").tap()
        events = page.frames[2]
        editor = events.locator("dialog.studio-parity[open]")
        editor.locator("nav").get_by_text("开局与军政", exact=True).tap()
        editor.locator("nav").get_by_role("button", name="开局政治", exact=True).tap()
        source = editor.get_by_label("新政党", exact=True)
        join = editor.get_by_role("button", name="加入名单", exact=True)
        if name == "disabled":
            expect(join).to_be_disabled()
            expect(source.locator("option")).to_have_count(1)
            expect(editor.get_by_text(GERMAN_RULER + " · 21.0%", exact=True)).to_be_visible()
        elif name.startswith("inline"):
            expect(join).to_be_enabled()
            expect(source.locator(f'option[value="{GERMAN_RULER}"]')).to_have_text(INLINE_NAME)
            expect(editor.locator('summary [title="#112233"]')).to_be_visible()
            editor.locator("summary").filter(has_text="本剧本的政治规则").tap()
            option = editor.get_by_label("选举周期（年）", exact=True)
            expect(option).to_have_attribute("placeholder", "沿用 9")
        else:
            expect(join).to_be_enabled()
            expect(source.locator(f'option[value="{GERMAN_RULER}"]')).to_have_text("三月联盟·迪尔克森内阁")
            self.edit_then_switch(editor)
        self.assertEqual(errors, [])

    def edit_then_switch(self, editor):
        def ruling_row():
            heading = editor.locator("summary").filter(has_text="三月联盟·迪尔克森内阁")
            row = heading.locator("xpath=parent::details")
            if not row.evaluate("node => node.open"):
                heading.tap()
            return row

        country = editor.get_by_label("国家", exact=True)
        ruling_row().get_by_label("意识形态阵营", exact=True).select_option("fascist")
        country.select_option("2")
        country.select_option("1")
        expect(ruling_row().get_by_label("意识形态阵营", exact=True)).to_have_value("fascist")
        save = editor.get_by_role("button", name="保存开局政党", exact=True)
        save.tap()
        expect(editor.get_by_text("已保存开局政党", exact=True)).to_be_visible()
        editor.get_by_role("button", name="读取所选政党资料中的开局预设", exact=True).tap()
        expect(ruling_row().get_by_label("意识形态阵营", exact=True)).to_have_value("fascist")
        save.tap()
        expect(ruling_row().get_by_label("意识形态阵营", exact=True)).to_have_value("fascist")
        support = ruling_row().get_by_label("支持率（%）", exact=True)
        support.fill("22")
        save.tap()
        expect(editor.get_by_role("alert")).to_contain_text("当前 101.0%，超出 1.0")
        expect(support).to_be_focused()
        expect(support).to_have_value("22")


if __name__ == "__main__":
    unittest.main()
