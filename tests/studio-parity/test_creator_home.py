import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


class CreatorHomeTest(unittest.TestCase):
    def test_landscape_launcher_country_context_and_export_targets(self):
        with tempfile.TemporaryDirectory() as location:
            html = Path(location) / 'studio.html'
            subprocess.run(['python3', '-B', ROOT / 'tools/studio-parity/build.py', '--output', html], check=True)
            server = ThreadingHTTPServer(('127.0.0.1', 0), functools.partial(ServerHandler, directory=location))
            threading.Thread(target=server.serve_forever, daemon=True).start()
            self.addCleanup(server.server_close)
            self.addCleanup(server.shutdown)
            with sync_playwright() as playwright:
                browser = playwright.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
                page = browser.new_page(has_touch=True, is_mobile=True, viewport={'width': 844, 'height': 390})
                page.set_default_timeout(20000)
                errors = []
                page.on('pageerror', lambda error: errors.append(str(error)))
                page.goto(f'http://127.0.0.1:{server.server_port}/studio.html')
                home = page.locator('#creator-start')
                for action in ('打开剧本 ZIP', '从现有剧本复制', '从空白开始'):
                    expect(home.get_by_role('button', name=action, exact=True)).to_be_visible(timeout=30000)
                self.assertLess(page.locator('header').bounding_box()['height'], 64)
                projects = page.locator('#creator-projects').bounding_box()
                center = (projects['x'] + projects['width'] / 2, projects['y'] + projects['height'] / 2)
                page.touchscreen.tap(*center)
                page.touchscreen.tap(*center)
                project_dialog = page.locator('dialog[open]')
                expect(project_dialog).to_have_count(1)
                expect(project_dialog.get_by_role('heading', name='项目', exact=True)).to_be_visible()
                project_dialog.get_by_role('button', name='关闭', exact=True).tap()
                expect(home).to_be_visible()
                page.get_by_role('button', name='更多工具').tap()
                more = page.locator('dialog[open]')
                expect(more.get_by_role('button', name='全局地图、文明与旗帜')).to_be_visible()
                more.get_by_role('button', name='全局地图、文明与旗帜', exact=True).tap()
                global_editor = page.frames[2].locator('dialog.studio-parity[open]')
                expect(global_editor).to_be_visible()
                expect(home).to_be_hidden()
                global_editor.locator('.studio-back').tap()
                expect(home).to_be_visible()
                page.locator('#full-editor').tap()
                empty_editor = page.frames[2].locator('dialog.studio-parity[open]')
                expect(empty_editor.get_by_text('尚未打开剧本', exact=True)).to_be_visible()
                empty_editor.locator('.studio-back').tap()
                expect(home).to_be_visible()
                page.get_by_role('button', name='更多工具').tap()
                more.get_by_role('button', name='素材', exact=True).tap()
                materials = page.frames[1].locator('dialog[open]')
                expect(materials).to_be_visible()
                materials.get_by_role('button', name='关闭', exact=True).tap()
                expect(home).to_be_visible()
                self.assertIsNone(page.evaluate('workbench.projects.current()'))
                page.locator('#focus').tap()
                expect(home).to_be_hidden()
                expect(page.locator('#focus')).to_have_attribute('aria-pressed', 'true')
                page.locator('#events').tap()
                expect(home).to_be_hidden()
                expect(page.locator('#events')).to_have_attribute('aria-pressed', 'true')
                file = ROOT / 'release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip'
                page.get_by_label('打开剧本 ZIP', exact=True).set_input_files(str(file))
                expect(page.locator('#project')).to_have_text('kaissreich', timeout=45000)
                expect(home).to_be_hidden()
                page.locator('#full-editor').tap()
                pane = page.frames[2].locator('dialog.studio-parity[open]')
                pane.locator('nav').get_by_role('button', name='国家与首都', exact=True).tap()
                pane.get_by_label('剧本国家', exact=True).select_option('2')
                for label, field, slot in (
                    ('工业', '编辑国家', '2'), ('陆军', '国家', '2'), ('海军', '国家', '2'),
                    ('开局', '国家', '1'), ('首都', '剧本国家', '2'),
                ):
                    pane.locator('.studio-country-links').get_by_role('button', name=label, exact=True).tap()
                    expect(pane.get_by_label(field, exact=True)).to_have_value(slot)
                while pane.count() > 0:
                    pane.locator('.studio-back').tap()
                page.locator('#export').tap()
                targets = page.locator('dialog[open]')
                expect(targets.get_by_role('button', name='给他人继续制作')).to_be_enabled()
                expect(targets.get_by_text('模板自带 170 条旧提示', exact=False)).to_be_visible(timeout=25000)
                targets.get_by_role('button', name='给游戏导入').tap()
                expect(page.locator('[data-creator-check-summary]')).to_have_count(0)
                bundle = page.frames[2].locator('dialog[data-studio-bundle][open]')
                expect(bundle).to_be_visible(timeout=25000)
                bundle.get_by_role('button', name='取消', exact=True).tap()
                page.get_by_role('button', name='更多工具').tap()
                page.locator('dialog[open]').get_by_role('button', name='剧本检查', exact=True).tap()
                expect(page.locator('[data-creator-check-summary]')).to_contain_text('本次新增 0 / 模板已有 170', timeout=25000)
                page.locator('dialog[open]').get_by_role('button', name='关闭', exact=True).tap()
                page.frames[2].evaluate("() => projectAPI.openDerivedScenario('copy',{tag:'touchcopy',name:'触控副本'})")
                page.locator('#export').tap()
                expect(targets.get_by_text('模板自带 170 条旧提示', exact=False)).to_be_visible(timeout=25000)
                destination = targets.get_by_label('游戏中的目标', exact=True)
                expect(destination).to_have_value('create')
                expect(targets.get_by_text('在游戏里先选 kaissreich。导入后将创建 touchcopy。')).to_be_visible()
                destination.select_option('update')
                expect(targets.get_by_text('在游戏里先选 touchcopy，导入后将更新该剧本。')).to_be_visible()
                targets.locator('details.creator-export-details summary').tap()
                expect(targets.get_by_text('更新会核对原文件；如游戏已重新保存，请以游戏最新导出的完整 ZIP 为底稿。')).to_be_visible()
                targets.get_by_role('button', name='给游戏导入', exact=True).tap()
                expect(page.locator('[data-creator-check-summary]')).to_have_count(0)
                expect(page.frames[2].locator('dialog[data-studio-bundle][open]')).to_be_visible(timeout=25000)
                self.assertEqual(errors, [])
                browser.close()


if __name__ == '__main__':
    unittest.main()
