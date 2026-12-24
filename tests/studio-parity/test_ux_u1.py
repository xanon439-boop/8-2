import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


class UxU1LayoutTest(unittest.TestCase):
    def test_focus_and_events_compact_layout_on_landscape_mobile(self):
        with tempfile.TemporaryDirectory() as location:
            html = Path(location) / "studio.html"
            subprocess.run(
                ["python3", "-B", ROOT / "tools/studio-parity/build.py", "--output", html],
                check=True,
            )
            server = ThreadingHTTPServer(
                ("127.0.0.1", 0),
                functools.partial(ServerHandler, directory=location),
            )
            threading.Thread(target=server.serve_forever, daemon=True).start()
            self.addCleanup(server.server_close)
            self.addCleanup(server.shutdown)
            url = f"http://127.0.0.1:{server.server_port}/studio.html"

            with sync_playwright() as playwright:
                browser = playwright.chromium.launch(
                    executable_path="/usr/bin/chromium",
                    args=["--no-sandbox"],
                )
                page = browser.new_page(
                    has_touch=True,
                    is_mobile=True,
                    viewport={"width": 844, "height": 390},
                    device_scale_factor=2,
                )
                page.set_default_timeout(30000)
                errors = []
                page.on("pageerror", lambda error: errors.append(str(error)))
                page.goto(url)

                home = page.locator("#creator-start")
                expect(home.get_by_role("button", name="操作帮助", exact=True)).to_be_visible(timeout=30000)

                scenario = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"
                page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(scenario))
                expect(page.locator("#project")).to_have_text("kaissreich", timeout=60000)
                expect(home).to_be_hidden()

                # 1. 国策页验收
                page.locator("#focus").tap()
                focus = page.frames[1]
                expect(focus.locator("#canvas")).to_be_visible()

                focus_metrics = focus.evaluate("""() => {
                  const h1 = document.querySelector('header > h1');
                  const header = document.querySelector('header');
                  const saveF = document.getElementById('saveF');
                  const canvas = document.getElementById('canvas');
                  const editor = document.getElementById('editor');
                  const hr = header.getBoundingClientRect();
                  const sr = saveF.getBoundingClientRect();
                  const cr = canvas.getBoundingClientRect();
                  const er = editor.getBoundingClientRect();
                  const visibleControls = [...document.querySelectorAll('header button, .pl-focus-bar button, .pl-focus-bar select')]
                    .filter(el => {
                      const r = el.getBoundingClientRect();
                      return r.width > 0 && r.height > 0 && getComputedStyle(el).visibility !== 'hidden';
                    });
                  const minControlHeight = Math.min(...visibleControls.map(el => el.getBoundingClientRect().height));
                  return {
                    h1Hidden: getComputedStyle(h1).display === 'none',
                    headerHeight: hr.height,
                    saveText: saveF.textContent.trim(),
                    savePrimary: saveF.classList.contains('primary'),
                    saveRightGap: hr.right - sr.right,
                    saveHeight: sr.height,
                    canvasHeight: cr.height,
                    canvasWidth: cr.width,
                    editorWidth: er.width,
                    overflowX: document.documentElement.scrollWidth - document.documentElement.clientWidth,
                    minControlHeight,
                  };
                }""")
                self.assertTrue(focus_metrics["h1Hidden"])
                self.assertLessEqual(focus_metrics["headerHeight"], 52)
                self.assertEqual(focus_metrics["saveText"], "保存国策文件")
                self.assertTrue(focus_metrics["savePrimary"])
                self.assertLessEqual(focus_metrics["saveRightGap"], 16)
                self.assertGreaterEqual(focus_metrics["saveHeight"], 44)
                self.assertGreaterEqual(focus_metrics["canvasHeight"], 200)
                self.assertLessEqual(focus_metrics["overflowX"], 1)
                self.assertGreaterEqual(focus_metrics["minControlHeight"], 44)

                # 国策页「文件 ▾」下拉与中文文件按钮
                focus.locator(".pl-file-trigger").tap()
                focus_menu = focus.locator(".pl-file-menu")
                expect(focus_menu).to_be_visible()
                expect(focus_menu.get_by_role("button", name="选择国策文件", exact=True)).to_be_visible()
                expect(focus_menu.get_by_role("button", name="导出本次修改", exact=True)).to_be_visible()
                expect(focus_menu.locator(".pl-file-name").first).to_contain_text("kaissreich_FOCUSES.json")
                # 原生 input[type=file] 已视觉隐藏（不露出 Choose File）
                native_file_box = focus.locator("#inF").bounding_box()
                self.assertLessEqual(native_file_box["width"], 2)
                self.assertLessEqual(native_file_box["height"], 2)
                focus.locator(".pl-file-trigger").tap()
                expect(focus_menu).to_be_hidden()

                # 国策页属性栏收起/展开让画布占满宽度
                before_canvas_w = focus_metrics["canvasWidth"]
                focus.locator(".pl-editor-toggle").tap()
                expect(focus.locator("#editor")).to_be_hidden()
                expanded_canvas_w = focus.locator("#canvas").bounding_box()["width"]
                self.assertGreater(expanded_canvas_w, before_canvas_w + 180)
                focus.locator(".pl-editor-toggle").tap()
                expect(focus.locator("#editor")).to_be_visible()

                # 国策页「画布工具 ▾」下拉包含查找与视图按钮
                focus.locator(".pl-tools-trigger").tap()
                tools_menu = focus.locator(".pl-focus-tools-menu")
                expect(tools_menu).to_be_visible()
                expect(tools_menu.locator("#search")).to_be_visible()
                expect(tools_menu.get_by_role("button", name="显示整棵树", exact=True)).to_be_visible()
                focus.locator(".pl-tools-trigger").tap()
                expect(tools_menu).to_be_hidden()

                # 2. 事件页验收
                page.locator("#events").tap()
                events = page.frames[2]
                expect(events.locator("#list button").first).to_be_visible()

                events_metrics = events.evaluate("""() => {
                  const h1 = document.querySelector('header > h1');
                  const header = document.querySelector('header');
                  const saveE = document.getElementById('saveE');
                  const aside = document.querySelector('main > aside');
                  const editor = document.getElementById('editor');
                  const search = document.getElementById('search');
                  const inE = document.getElementById('inE');
                  const hr = header.getBoundingClientRect();
                  const sr = saveE.getBoundingClientRect();
                  const ar = aside.getBoundingClientRect();
                  const er = editor.getBoundingClientRect();
                  const visibleControls = [...document.querySelectorAll('header button, main > aside button, main > aside input, main > aside select')]
                    .filter(el => {
                      const r = el.getBoundingClientRect();
                      return r.width > 0 && r.height > 0 && getComputedStyle(el).visibility !== 'hidden';
                    });
                  const minControlHeight = Math.min(...visibleControls.map(el => el.getBoundingClientRect().height));
                  return {
                    h1Hidden: getComputedStyle(h1).display === 'none',
                    headerHeight: hr.height,
                    saveText: saveE.textContent.trim(),
                    savePrimary: saveE.classList.contains('primary'),
                    saveRightGap: hr.right - sr.right,
                    saveHeight: sr.height,
                    inEAriaLabel: inE.getAttribute('aria-label'),
                    asideWidth: ar.width,
                    asideHeight: ar.height,
                    editorHeight: er.height,
                    asideOverflowY: getComputedStyle(aside).overflowY,
                    editorOverflowY: getComputedStyle(editor).overflowY,
                    stickyPosition: getComputedStyle(search.closest('.pl-aside-sticky')).position,
                    overflowX: document.documentElement.scrollWidth - document.documentElement.clientWidth,
                    minControlHeight,
                  };
                }""")
                self.assertTrue(events_metrics["h1Hidden"])
                self.assertLessEqual(events_metrics["headerHeight"], 52)
                self.assertEqual(events_metrics["saveText"], "保存事件文件")
                self.assertTrue(events_metrics["savePrimary"])
                self.assertLessEqual(events_metrics["saveRightGap"], 16)
                self.assertGreaterEqual(events_metrics["saveHeight"], 44)
                self.assertEqual(events_metrics["inEAriaLabel"], "打开事件文件")
                self.assertGreaterEqual(events_metrics["asideWidth"], 220)
                self.assertLessEqual(events_metrics["asideWidth"], 260)
                self.assertGreaterEqual(events_metrics["asideHeight"], 250)
                self.assertGreaterEqual(events_metrics["editorHeight"], 250)
                self.assertIn(events_metrics["asideOverflowY"], ("auto", "scroll"))
                self.assertIn(events_metrics["editorOverflowY"], ("auto", "scroll"))
                self.assertEqual(events_metrics["stickyPosition"], "sticky")
                self.assertLessEqual(events_metrics["overflowX"], 1)
                self.assertGreaterEqual(events_metrics["minControlHeight"], 44)

                # 验证左右独立滚动与搜索框吸顶
                scroll_check = events.evaluate("""() => {
                  const aside = document.querySelector('main > aside');
                  const editor = document.getElementById('editor');
                  const search = document.getElementById('search');
                  const beforeSearchTop = search.getBoundingClientRect().top;
                  aside.scrollTop = 180;
                  const asideAfter = aside.scrollTop;
                  const afterSearchTop = search.getBoundingClientRect().top;
                  const editorBefore = editor.scrollTop;
                  editor.scrollTop = 220;
                  const editorAfter = editor.scrollTop;
                  const asideStill = aside.scrollTop;
                  return {
                    asideScrollable: aside.scrollHeight > aside.clientHeight,
                    editorScrollable: editor.scrollHeight > editor.clientHeight,
                    asideAfter,
                    editorBefore,
                    editorAfter,
                    asideStill,
                    searchTopDelta: Math.abs(afterSearchTop - beforeSearchTop),
                  };
                }""")
                self.assertTrue(scroll_check["asideScrollable"])
                self.assertTrue(scroll_check["editorScrollable"])
                self.assertGreater(scroll_check["asideAfter"], 0)
                self.assertEqual(scroll_check["editorBefore"], 0)
                self.assertGreater(scroll_check["editorAfter"], 0)
                self.assertEqual(scroll_check["asideStill"], scroll_check["asideAfter"])
                self.assertLessEqual(scroll_check["searchTopDelta"], 2)

                # 事件页「文件 ▾」下拉与中文文件按钮，顶栏保留新建事件文件与最右主色保存按钮
                expect(events.locator("header").get_by_role("button", name="新建事件文件", exact=True)).to_be_visible()
                events.locator(".pl-file-trigger").tap()
                events_menu = events.locator(".pl-file-menu")
                expect(events_menu).to_be_visible()
                expect(events_menu.get_by_role("button", name="选择事件文件", exact=True)).to_be_visible()
                expect(events_menu.get_by_role("button", name="导出本次修改", exact=True)).to_be_visible()
                expect(events_menu.locator(".pl-file-name").first).to_contain_text("kaissreich_E")
                native_ev_box = events.locator("#inE").bounding_box()
                self.assertLessEqual(native_ev_box["width"], 2)
                self.assertLessEqual(native_ev_box["height"], 2)
                events.locator(".pl-file-trigger").tap()
                expect(events_menu).to_be_hidden()

                # 事件页左栏收起与展开
                before_editor_w = events.locator("#editor").bounding_box()["width"]
                events.locator(".pl-aside-toggle").tap()
                expect(events.locator("main > aside")).to_be_hidden()
                expanded_editor_w = events.locator("#editor").bounding_box()["width"]
                self.assertGreater(expanded_editor_w, before_editor_w + 180)
                events.locator(".pl-aside-toggle").tap()
                expect(events.locator("main > aside")).to_be_visible()

                self.assertEqual(errors, [])
                browser.close()


if __name__ == "__main__":
    unittest.main()
