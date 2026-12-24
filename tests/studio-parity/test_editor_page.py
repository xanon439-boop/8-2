import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler
from test_studio118 import collect_undersized_controls


SHOT_DIR = Path('/tmp/claude-0/-home-user-8-2/0d2a4fff-a615-5f8a-9fad-e6a3d1f9726b/scratchpad/shot/outb')


class EditorFullPageTest(unittest.TestCase):
    def test_editor_full_page_layout_and_navigation(self):
        with tempfile.TemporaryDirectory() as location:
            html = Path(location) / 'studio.html'
            subprocess.run(['python3', '-B', ROOT / 'tools/studio-parity/build.py', '--output', html], check=True)
            server = ThreadingHTTPServer(('127.0.0.1', 0), functools.partial(ServerHandler, directory=location))
            threading.Thread(target=server.serve_forever, daemon=True).start()
            self.addCleanup(server.server_close)
            self.addCleanup(server.shutdown)
            url = f'http://127.0.0.1:{server.server_port}/studio.html'

            with sync_playwright() as playwright:
                browser = playwright.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
                page = browser.new_page(has_touch=True, is_mobile=True, viewport={'width': 844, 'height': 390})
                page.set_default_timeout(20000)
                errors = []
                page.on('pageerror', lambda error: errors.append(str(error)))
                page.goto(url)

                home = page.locator('#creator-start')
                expect(home.get_by_role('button', name='操作帮助', exact=True)).to_be_visible(timeout=30000)

                scenario = ROOT / 'release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip'
                page.get_by_label('打开剧本 ZIP', exact=True).set_input_files(str(scenario))
                expect(page.locator('#project')).to_have_text('kaissreich', timeout=45000)
                expect(home).to_be_hidden()

                # 打开剧本编辑器
                page.locator('#full-editor').tap()
                events = page.frames[2]
                editor = events.locator('dialog.studio-parity[open]')
                expect(editor).to_be_visible()

                # 1. dialog 的 getBoundingClientRect 等于视口，无圆角/阴影/边框
                geom = events.evaluate("""() => {
                  const d = document.querySelector('dialog.studio-parity[open]');
                  const r = d.getBoundingClientRect();
                  const st = getComputedStyle(d);
                  const nav = d.querySelector('.studio-body > nav');
                  const nr = nav.getBoundingClientRect();
                  const head = d.querySelector('.studio-head');
                  const hr = head.getBoundingClientRect();
                  return {
                    w: window.innerWidth,
                    h: window.innerHeight,
                    rect: {left: r.left, top: r.top, right: r.right, bottom: r.bottom, width: r.width, height: r.height},
                    borderRadius: st.borderRadius,
                    boxShadow: st.boxShadow,
                    borderTopWidth: st.borderTopWidth,
                    navWidth: nr.width,
                    headHeight: hr.height,
                    headTop: hr.top,
                    scrollWidth: d.scrollWidth,
                    clientWidth: d.clientWidth,
                  };
                }""")
                self.assertLessEqual(abs(geom['rect']['left']), 0.5)
                self.assertLessEqual(abs(geom['rect']['top']), 0.5)
                self.assertLessEqual(abs(geom['rect']['right'] - geom['w']), 0.5)
                self.assertLessEqual(abs(geom['rect']['bottom'] - geom['h']), 0.5)
                self.assertEqual(geom['borderRadius'], '0px')
                self.assertEqual(geom['boxShadow'], 'none')
                self.assertEqual(geom['borderTopWidth'], '0px')
                self.assertGreaterEqual(geom['navWidth'], 190)
                self.assertLessEqual(geom['navWidth'], 210)
                self.assertAlmostEqual(geom['headHeight'], 48, delta=1.5)
                self.assertLessEqual(geom['scrollWidth'], geom['clientWidth'] + 1)
                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)
                self.assertEqual(collect_undersized_controls(events), [])

                # 截第 1 张图：编辑器首页
                SHOT_DIR.mkdir(parents=True, exist_ok=True)
                page.screenshot(path=str(SHOT_DIR / '01_editor_home.png'))

                # 2. 页头可见且不随右侧内容滚动
                head_before = editor.locator('.studio-head').bounding_box()
                self.assertIsNotNone(head_before)
                scrolled = events.evaluate("""() => {
                  const main = document.querySelector('dialog.studio-parity[open] .studio-fields');
                  main.scrollTop = main.scrollHeight;
                  return main.scrollTop;
                }""")
                self.assertGreater(scrolled, 0)
                head_after = editor.locator('.studio-head').bounding_box()
                self.assertIsNotNone(head_after)
                self.assertAlmostEqual(head_before['y'], head_after['y'], delta=0.5)
                self.assertAlmostEqual(head_before['height'], head_after['height'], delta=0.5)

                # 3. 切换分区并截第 2 张图（某分区：国家与首都）
                editor.locator('nav').get_by_role('button', name='国家与首都', exact=True).tap()
                expect(editor.locator('h2')).to_have_text('国家与首都')
                self.assertEqual(collect_undersized_controls(events), [])
                page.screenshot(path=str(SHOT_DIR / '02_editor_section.png'))

                # 再切到开局与军政 -> 工业与法律
                editor.locator('nav').get_by_text('开局与军政', exact=True).tap()
                editor.locator('nav').get_by_role('button', name='工业与法律', exact=True).tap()
                expect(editor.locator('h2')).to_have_text('工业与法律')

                # 4. 收起左栏并截第 3 张图
                toggle = editor.locator('.studio-nav-toggle')
                expect(toggle).to_have_attribute('aria-expanded', 'true')
                toggle.tap()
                expect(toggle).to_have_attribute('aria-expanded', 'false')
                expect(editor.locator('.studio-body > nav')).to_be_hidden()
                page.screenshot(path=str(SHOT_DIR / '03_editor_nav_collapsed.png'))
                toggle.tap()
                expect(editor.locator('.studio-body > nav')).to_be_visible()

                # 5. 未保存修改时按返回弹确认；继续编辑保留；放弃修改后退到上一分区
                editor.locator('nav').get_by_role('button', name='剧本设置', exact=True).tap()
                expect(editor.locator('h2')).to_have_text('剧本设置')
                author_field = editor.get_by_label('作者', exact=True)
                author_field.fill('未保存测试作者')

                # 用安卓返回键（dismissEditorLayer）触发返回
                self.assertTrue(page.evaluate('() => window.dismissEditorLayer()'))
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm.get_by_text('这一页还有未应用的修改。', exact=True)).to_be_visible()
                confirm.get_by_role('button', name='继续编辑', exact=True).tap()
                expect(confirm).to_have_count(0)
                expect(editor.locator('h2')).to_have_text('剧本设置')
                expect(author_field).to_have_value('未保存测试作者')

                # 点击 ‹ 返回 -> 放弃修改 -> 回到上一分区（工业与法律）
                editor.locator('.studio-back').tap()
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm).to_be_visible()
                confirm.get_by_role('button', name='放弃修改', exact=True).tap()
                expect(confirm).to_have_count(0)
                expect(editor.locator('h2')).to_have_text('工业与法律')

                # 6. 继续返回：工业与法律 -> 国家与首都 -> 剧本设置 -> 关闭编辑器
                self.assertTrue(page.evaluate('() => window.dismissEditorLayer()'))
                expect(editor.locator('h2')).to_have_text('国家与首都')
                editor.locator('.studio-back').tap()
                expect(editor.locator('h2')).to_have_text('剧本设置')
                self.assertTrue(page.evaluate('() => window.dismissEditorLayer()'))
                expect(editor).to_have_count(0)

                # 7. 窄屏（640x390）下可收起左栏，再点“☰ 分区”以抽屉弹出，选中分区后自动收起
                page.set_viewport_size({'width': 640, 'height': 390})
                page.locator('#full-editor').tap()
                expect(editor).to_be_visible()
                editor.locator('.studio-nav-toggle').tap()
                expect(editor.locator('.studio-body > nav')).to_be_hidden()
                editor.locator('.studio-nav-toggle').tap()
                expect(editor.locator('.studio-body > nav')).to_be_visible()
                editor.locator('nav').get_by_role('button', name='国家与首都', exact=True).tap()
                expect(editor.locator('h2')).to_have_text('国家与首都')
                expect(editor.locator('.studio-body > nav')).to_be_hidden()
                editor.locator('.studio-back').tap()
                expect(editor.locator('h2')).to_have_text('剧本设置')
                editor.locator('.studio-back').tap()
                expect(editor).to_have_count(0)

                # 8. 全局编辑器同样铺满视口并支持返回关闭
                page.set_viewport_size({'width': 844, 'height': 390})
                page.get_by_role('button', name='更多工具').tap()
                more = page.locator('dialog.creator-dialog[open]')
                more.get_by_role('button', name='全局地图、文明与旗帜', exact=True).tap()
                global_editor = events.locator('dialog.studio-parity[open]')
                expect(global_editor).to_be_visible()
                g_geom = events.evaluate("""() => {
                  const d = document.querySelector('dialog.studio-parity[open]');
                  const r = d.getBoundingClientRect();
                  return {w: window.innerWidth, h: window.innerHeight, left: r.left, top: r.top, right: r.right, bottom: r.bottom};
                }""")
                self.assertLessEqual(abs(g_geom['left']), 0.5)
                self.assertLessEqual(abs(g_geom['top']), 0.5)
                self.assertLessEqual(abs(g_geom['right'] - g_geom['w']), 0.5)
                self.assertLessEqual(abs(g_geom['bottom'] - g_geom['h']), 0.5)
                self.assertEqual(collect_undersized_controls(events), [])
                self.assertTrue(page.evaluate('() => window.dismissEditorLayer()'))
                expect(global_editor).to_have_count(0)

                self.assertEqual(errors, [])
                browser.close()


if __name__ == '__main__':
    unittest.main()
