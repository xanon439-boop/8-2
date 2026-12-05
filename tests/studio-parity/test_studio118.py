import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


TOUCH_MIN_HEIGHT = 44


def collect_undersized_controls(frame_or_page, selector='button, select, input:not([type=checkbox]):not([type=radio])'):
    return frame_or_page.evaluate(
        """({selector, minHeight}) => {
          const bad = [];
          for (const el of document.querySelectorAll(selector)) {
            const style = getComputedStyle(el);
            if (style.display === 'none' || style.visibility === 'hidden') continue;
            if (el.closest('[hidden], dialog:not([open])')) continue;
            const rect = el.getBoundingClientRect();
            if (rect.width === 0 || rect.height === 0) continue;
            if (rect.height < minHeight - 0.5) {
              bad.push({
                tag: el.tagName,
                id: el.id || '',
                text: (el.textContent || el.getAttribute('aria-label') || '').trim().slice(0, 30),
                height: Math.round(rect.height * 10) / 10,
              });
            }
          }
          return bad;
        }""",
        {'selector': selector, 'minHeight': TOUCH_MIN_HEIGHT},
    )


class Studio118UsabilityTest(unittest.TestCase):
    def test_studio118_usability_batch1(self):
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

                # 1. 首页触控尺寸 >= 44 且无横向溢出
                self.assertEqual(collect_undersized_controls(page), [])
                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)

                # 2. 操作帮助弹窗（首页入口 + 短屏滚动到底部按钮 + 关闭）
                home.get_by_role('button', name='操作帮助', exact=True).tap()
                help_dialog = page.locator('dialog.creator-dialog[open]')
                expect(help_dialog.get_by_role('heading', name='操作帮助', exact=True)).to_be_visible()
                for heading in ('打开或新建剧本', '在哪里编辑', '两种导出方式', '草稿与备份'):
                    expect(help_dialog.get_by_role('heading', name=heading, exact=True)).to_be_visible()
                # 验证在 844x390 下可滚到底部关闭按钮
                help_dialog.evaluate('d => { d.scrollTop = d.scrollHeight; }')
                close_btn = help_dialog.get_by_role('button', name='关闭', exact=True)
                expect(close_btn).to_be_visible()
                close_box = close_btn.bounding_box()
                self.assertIsNotNone(close_box)
                self.assertLessEqual(close_box['y'] + close_box['height'], 390)
                close_btn.tap()
                expect(help_dialog).to_have_count(0)

                # 从“更多工具”也可打开操作帮助
                page.get_by_role('button', name='更多工具').tap()
                more = page.locator('dialog.creator-dialog[open]')
                more.get_by_role('button', name='操作帮助', exact=True).tap()
                expect(page.locator('dialog.creator-dialog[open]').get_by_role('heading', name='操作帮助', exact=True)).to_be_visible()
                page.locator('dialog.creator-dialog[open]').get_by_role('button', name='关闭', exact=True).tap()

                # 3. 打开测试剧本，检查打开剧本后及剧本编辑器内的触控尺寸与横向溢出
                scenario = ROOT / 'release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip'
                page.get_by_label('打开剧本 ZIP', exact=True).set_input_files(str(scenario))
                expect(page.locator('#project')).to_have_text('kaissreich', timeout=45000)
                expect(home).to_be_hidden()
                self.assertEqual(collect_undersized_controls(page), [])
                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)

                # 打开剧本编辑器，检查触控尺寸、左栏分组计数以及底栏“检查与导出”
                page.locator('#full-editor').tap()
                events = page.frames[2]
                editor = events.locator('dialog.studio-parity[open]')
                expect(editor).to_be_visible()
                self.assertEqual(collect_undersized_controls(events), [])
                expect(editor.locator('nav .studio-count').first).to_be_visible()
                expect(editor.locator('nav').get_by_text('开局与军政', exact=True)).to_be_visible()
                expect(editor.get_by_role('button', name='导出修改', exact=True)).to_have_count(0)

                # 4. 剧本编辑器底栏“检查与导出”打开与顶栏相同的目标选择弹窗，且仅模板旧提示时直接导出
                editor.get_by_role('button', name='检查与导出', exact=True).tap()
                targets = page.locator('dialog.creator-dialog[open]')
                expect(targets.get_by_role('heading', name='检查与导出', exact=True)).to_be_visible()
                expect(targets.get_by_text('模板自带 170 条旧提示', exact=False)).to_be_visible(timeout=25000)
                targets.evaluate('d => { d.scrollTop = d.scrollHeight; }')
                expect(targets.get_by_role('button', name='关闭', exact=True)).to_be_visible()
                targets.get_by_role('button', name='给游戏导入', exact=True).tap()
                expect(page.locator('[data-creator-check-summary]')).to_have_count(0)
                bundle = events.locator('dialog[data-studio-bundle][open]')
                expect(bundle).to_be_visible(timeout=25000)
                bundle.get_by_role('button', name='取消', exact=True).tap()
                expect(bundle).to_have_count(0)

                # 5. 项目弹窗删除草稿：取消保留；确认删除后消失并回首页，重载后仍不存在
                page.evaluate('async () => await window.flushDraft()')
                page.locator('#creator-projects').tap()
                proj_dialog = page.locator('dialog.creator-dialog[open]')
                expect(proj_dialog.locator('.creator-project-row')).to_have_count(1)
                proj_dialog.locator('.creator-project-row').first.get_by_role('button', name='删除', exact=True).tap()

                confirm_dialog = page.locator('dialog.creator-dialog[open]').last
                expect(confirm_dialog.get_by_text('删除草稿「Earth / kaissreich」？原始 ZIP 不受影响。', exact=True)).to_be_visible()
                confirm_dialog.get_by_role('button', name='取消', exact=True).tap()
                expect(proj_dialog.locator('.creator-project-row')).to_have_count(1)

                proj_dialog.locator('.creator-project-row').first.get_by_role('button', name='删除', exact=True).tap()
                confirm_dialog = page.locator('dialog.creator-dialog[open]').last
                confirm_dialog.get_by_role('button', name='确认删除', exact=True).tap()
                expect(page.locator('dialog[open]')).to_have_count(0)
                expect(home).to_be_visible()
                self.assertIsNone(page.evaluate('workbench.projects.current()'))

                # 重载页面后草稿仍不存在
                page.reload()
                expect(home.get_by_role('button', name='继续制作', exact=True)).to_be_visible(timeout=30000)
                page.locator('#creator-projects').tap()
                proj_dialog = page.locator('dialog.creator-dialog[open]')
                expect(proj_dialog.get_by_text('打开一份完整剧本 ZIP 即可继续制作。', exact=True)).to_be_visible()
                expect(proj_dialog.locator('.creator-project-row')).to_have_count(0)
                proj_dialog.get_by_role('button', name='关闭', exact=True).tap()

                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)
                self.assertEqual(errors, [])
                browser.close()


if __name__ == '__main__':
    unittest.main()
