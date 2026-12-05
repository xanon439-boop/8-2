import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import subprocess
import tempfile
import threading
import time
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
                self.assertEqual(page.locator('#open').evaluate('el => getComputedStyle(el).opacity'), '0')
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

    def test_studio118_usability_batch2(self):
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

                # 未打开剧本时，更多菜单中的“查找”提示“请先打开剧本”
                page.get_by_role('button', name='更多工具').tap()
                more = page.locator('dialog.creator-dialog[open]')
                more.get_by_role('button', name='查找', exact=True).tap()
                empty_search = page.locator('dialog.creator-dialog[open]')
                expect(empty_search.get_by_text('请先打开剧本', exact=True)).to_be_visible()
                empty_search.get_by_role('button', name='关闭', exact=True).tap()
                expect(empty_search).to_have_count(0)

                # 打开测试剧本
                scenario = ROOT / 'release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip'
                page.get_by_label('打开剧本 ZIP', exact=True).set_input_files(str(scenario))
                expect(page.locator('#project')).to_have_text('kaissreich', timeout=45000)
                expect(home).to_be_hidden()

                # 打开剧本编辑器，检查顶部草稿状态镜像
                page.locator('#full-editor').tap()
                events = page.frames[2]
                editor = events.locator('dialog.studio-parity[open]')
                expect(editor).to_be_visible()
                self.assertEqual(collect_undersized_controls(events), [])
                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)
                deadline = time.monotonic() + 15
                while True:
                    host_draft = page.locator('#draft').inner_text()
                    mirror_draft = editor.locator('.studio-draft-status').inner_text()
                    if host_draft == mirror_draft:
                        break
                    if time.monotonic() >= deadline:
                        self.fail(f'草稿状态镜像不一致: host={host_draft!r}, editor={mirror_draft!r}')
                    time.sleep(0.2)

                # 1. 国家筛选：输入标签后只剩匹配项、select_option 仍可用、同一 select 只插一个筛选框
                editor.locator('nav').get_by_text('开局与军政', exact=True).tap()
                editor.locator('nav').get_by_role('button', name='国家开局', exact=True).tap()
                country_select = editor.get_by_label('国家', exact=True)
                expect(country_select).to_be_visible()
                filter_input = editor.get_by_label('筛选国家', exact=True)
                expect(filter_input).to_have_count(1)
                # 重复调用 studioCountryFilter 不得重复插入
                events.evaluate("() => studioCountryFilter(document.querySelector('dialog.studio-parity select[aria-label=\"国家\"]'))")
                expect(filter_input).to_have_count(1)

                target_option = events.evaluate("""() => {
                  const sel = document.querySelector('dialog.studio-parity select[aria-label="国家"]');
                  const opt = sel.options[2];
                  return {value: opt.value, text: opt.textContent};
                }""")
                tag_token = target_option['text'].split()[-1]
                filter_input.fill(tag_token)
                visible_values = events.evaluate("""() => {
                  const sel = document.querySelector('dialog.studio-parity select[aria-label="国家"]');
                  return Array.from(sel.options).filter(o => !o.hidden).map(o => o.value);
                }""")
                self.assertIn(target_option['value'], visible_values)
                self.assertLess(len(visible_values), 15)
                filter_input.fill('')
                country_select.select_option('1')
                expect(country_select).to_have_value('1')

                # 2. 未保存提醒：改字段切子页弹窗 -> 继续编辑保留值 -> 放弃修改切走 -> 应用后不再提示
                editor.locator('nav').get_by_role('button', name='剧本设置', exact=True).tap()
                author_field = editor.get_by_label('作者', exact=True)
                expect(author_field).to_be_visible()
                original_author = author_field.input_value()

                author_field.fill('W2未保存草稿')
                editor.locator('nav').get_by_role('button', name='国家与首都', exact=True).tap()
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm.get_by_text('这一页还有未应用的修改。', exact=True)).to_be_visible()
                confirm.get_by_role('button', name='继续编辑', exact=True).tap()
                expect(confirm).to_have_count(0)
                expect(author_field).to_have_value('W2未保存草稿')

                editor.locator('nav').get_by_role('button', name='国家与首都', exact=True).tap()
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm).to_be_visible()
                confirm.get_by_role('button', name='放弃修改', exact=True).tap()
                expect(confirm).to_have_count(0)
                expect(editor.locator('h2')).to_have_text('国家与首都')

                # 应用修改后切换不再提示
                editor.locator('nav').get_by_role('button', name='剧本设置', exact=True).tap()
                author_field = editor.get_by_label('作者', exact=True)
                author_field.fill('W2已应用作者')
                editor.get_by_role('button', name='应用剧本设置', exact=True).tap()
                expect(editor.get_by_text('已应用剧本设置', exact=False)).to_be_visible()
                edited_info_bytes = events.evaluate("() => Array.from(studioDoc('_INFO.json').bytes)")
                editor.locator('nav').get_by_role('button', name='国家与首都', exact=True).tap()
                expect(events.locator('dialog.studio-confirm[open]')).to_have_count(0)
                expect(editor.locator('h2')).to_have_text('国家与首都')

                # 3. 重做：撤销 -> 重做，数据与编辑后一致；新编辑后重做不可用
                editor.locator('nav').get_by_role('button', name='剧本设置', exact=True).tap()
                editor.get_by_role('button', name='撤销上次修改', exact=True).tap()
                expect(editor.get_by_label('作者', exact=True)).to_have_value(original_author)
                editor.get_by_role('button', name='重做', exact=True).tap()
                expect(editor.get_by_label('作者', exact=True)).to_have_value('W2已应用作者')
                redone_info_bytes = events.evaluate("() => Array.from(studioDoc('_INFO.json').bytes)")
                self.assertEqual(redone_info_bytes, edited_info_bytes)

                # 新编辑后重做不可用
                editor.get_by_label('作者', exact=True).fill('W2二次编辑')
                editor.get_by_role('button', name='应用剧本设置', exact=True).tap()
                expect(editor.get_by_text('已应用剧本设置', exact=False)).to_be_visible()
                editor.get_by_role('button', name='重做', exact=True).tap()
                expect(editor.locator('.studio-footer output')).to_have_text('没有可重做的编辑')
                expect(editor.get_by_label('作者', exact=True)).to_have_value('W2二次编辑')

                # 4. 全局查找：搜索国家标签和国策 ID 均出现结果并能跳转
                sample = events.evaluate("""() => {
                  const idx = projectAPI.searchIndex();
                  return {country: idx.countries[2], focus: idx.focuses[0]};
                }""")
                self.assertIsNotNone(sample['country'])
                self.assertIsNotNone(sample['focus'])

                editor.get_by_role('button', name='查找', exact=True).tap()
                search_dialog = page.locator('dialog.creator-dialog[data-creator-search][open]')
                expect(search_dialog).to_be_visible()
                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)
                search_input = search_dialog.get_by_label('全局查找', exact=True)
                search_input.fill(sample['country']['tag'])
                country_hit = search_dialog.locator('.creator-search-row').filter(has_text='国家').filter(has_text=sample['country']['tag']).first
                expect(country_hit).to_be_visible()
                country_hit.tap()
                expect(search_dialog).to_have_count(0)
                expect(editor.locator('h2')).to_have_text('国家与首都')
                expect(editor.get_by_label('剧本国家', exact=True)).to_have_value(str(sample['country']['slot']))

                # 关闭剧本编辑器后从顶栏“更多工具”打开查找并跳转到国策
                editor.get_by_role('button', name='关闭', exact=True).tap()
                expect(editor).to_have_count(0)
                page.get_by_role('button', name='更多工具').tap()
                more = page.locator('dialog.creator-dialog[open]')
                more.get_by_role('button', name='查找', exact=True).tap()
                search_dialog = page.locator('dialog.creator-dialog[data-creator-search][open]')
                expect(search_dialog).to_be_visible()
                search_dialog.get_by_label('全局查找', exact=True).fill(sample['focus']['id'])
                focus_hit = search_dialog.locator('.creator-search-row').filter(has_text='国策').filter(has_text=sample['focus']['id']).first
                expect(focus_hit).to_be_visible()
                focus_hit.tap()
                expect(search_dialog).to_have_count(0)
                expect(page.locator('#focus')).to_have_attribute('aria-pressed', 'true')
                self.assertEqual(page.frames[1].evaluate('selected'), sample['focus']['id'])

                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)
                self.assertEqual(errors, [])
                browser.close()

    def test_studio118_scenario_check_and_cores(self):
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

                events = page.frames[2]

                # 1. 首都所在省归属改到别国 -> 导出前检查出现“不在本国领土内”错误行，点“去修改”打开国家与首都并选中该国
                target = events.evaluate("""() => {
                  const world = studioProvinceWorld();
                  const civ = world.capitals.findIndex((cap, idx) => cap >= 0 && world.owners[cap] === idx + 1) + 1;
                  const cap = world.capitals[civ - 1];
                  const other = civ === 1 ? 2 : 1;
                  const pdGraph = studioGraph('_PD');
                  const owners = of(pdGraph.root, 'lProvinceOwners');
                  owners[cap] = boxed(other);
                  replace(pdGraph.root, 'lProvinceOwners', owners);
                  studioSaveMany(new Map([['_PD', Wire.pack(pdGraph.root)]]));
                  return {civ, cap, tag: world.tags[civ - 1]};
                }""")
                self.assertGreaterEqual(target['civ'], 1)

                page.locator('#export').tap()
                targets = page.locator('dialog.creator-dialog[open]')
                targets.get_by_role('button', name='给游戏导入', exact=True).tap()
                checks = page.locator('dialog[data-creator-checks=game][open]')
                expect(checks).to_be_visible(timeout=25000)
                self.assertEqual(collect_undersized_controls(page), [])
                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)

                mismatch_row = checks.locator('[data-creator-check-row="scenario-capital-mismatch"]').filter(
                    has_text='不在本国领土内'
                ).filter(has_text=f"#{target['cap']}").first
                expect(mismatch_row).to_be_visible()
                # 零省国家（可释放/可成立国家）不产生提示
                expect(checks.locator('[data-creator-check-row="scenario-empty-country"]')).to_have_count(0)
                expect(checks.get_by_text('没有任何省份', exact=False)).to_have_count(0)
                mismatch_row.get_by_role('button', name='去修改', exact=True).tap()
                expect(checks).to_have_count(0)

                editor = events.locator('dialog.studio-parity[open]')
                expect(editor).to_be_visible()
                expect(editor.locator('h2')).to_have_text('国家与首都')
                expect(editor.get_by_label('剧本国家', exact=True)).to_have_value(str(target['civ']))

                # 撤销首都归属修改并关闭编辑器
                editor.get_by_role('button', name='撤销上次修改', exact=True).tap()
                editor.get_by_role('button', name='关闭', exact=True).tap()
                expect(editor).to_have_count(0)

                # 2. 空剧本名 -> 出现“剧本名称为空”，点“去修改”打开剧本设置
                events.evaluate("""() => {
                  const patched = studioSettingsData.patchMetadata(studioDoc('_INFO.json').bytes, new Map([['Name', '']]));
                  studioSaveMany(new Map([['_INFO.json', patched]]));
                }""")
                page.locator('#export').tap()
                page.locator('dialog.creator-dialog[open]').get_by_role('button', name='给游戏导入', exact=True).tap()
                checks = page.locator('dialog[data-creator-checks=game][open]')
                expect(checks).to_be_visible(timeout=25000)
                empty_name_row = checks.locator('[data-creator-check-row="scenario-empty-name"]')
                expect(empty_name_row).to_be_visible()
                expect(empty_name_row).to_contain_text('剧本名称为空')
                empty_name_row.get_by_role('button', name='去修改', exact=True).tap()
                expect(checks).to_have_count(0)
                expect(editor).to_be_visible()
                expect(editor.locator('h2')).to_have_text('剧本设置')
                editor.get_by_role('button', name='撤销上次修改', exact=True).tap()

                # 3. 批量核心：准备一国缺失本国领土核心 + 拥有一块失地核心，核对添加/清除/撤销/重做
                setup = events.evaluate("""() => {
                  const world = studioProvinceWorld();
                  let civ = 1, ownedProv = -1, lostProv = -1;
                  for (let c = 1; c <= world.tags.length; c++) {
                    const owned = [];
                    for (let p = 0; p < world.owners.length; p++) {
                      if (world.owners[p] === c) owned.push(p);
                    }
                    if (owned.length >= 2) {
                      civ = c;
                      ownedProv = owned[0];
                      lostProv = world.owners.findIndex(o => o > 0 && o !== c);
                      break;
                    }
                  }
                  const removed = studioProvinceCores([ownedProv], 'remove', civ, null, 0);
                  if (removed.size) studioSaveMany(removed);
                  const added = studioProvinceCores([lostProv], 'set', civ, 'CoreArea', 100);
                  if (added.size) studioSaveMany(added);
                  return {civ, ownedProv, lostProv};
                }""")
                civ = setup['civ']

                editor.locator('nav').get_by_role('button', name='省份与地图', exact=True).tap()
                editor.get_by_label('编辑类型', exact=True).select_option('core')
                self.assertEqual(collect_undersized_controls(events), [])
                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)

                before_add = events.evaluate("() => Array.from(studioDoc('_C').bytes)")
                editor.get_by_label('核心国家', exact=True).select_option(str(civ))
                editor.get_by_role('button', name='全部领土设为核心', exact=True).tap()
                batch_status = editor.locator('[data-studio-core-batch-status]')
                expect(batch_status).to_contain_text('已为')
                expect(batch_status).to_contain_text('个省添加核心')

                missing_after_add = events.evaluate("""(civ) => {
                  const world = studioProvinceWorld();
                  const hasCore = new Set();
                  for (const row of of(studioGraph('_C').root, 'lProvinces')) {
                    if (of(row, 'lCores').some(core => val(core, 'iCivID') === civ)) {
                      hasCore.add(val(row, 'iProvinceID'));
                    }
                  }
                  const missing = [];
                  for (let p = 0; p < world.owners.length; p++) {
                    if (world.owners[p] === civ && geometry.get(p)?.sea !== true && !hasCore.has(p)) missing.push(p);
                  }
                  return missing;
                }""", civ)
                self.assertEqual(missing_after_add, [])
                after_add = events.evaluate("() => Array.from(studioDoc('_C').bytes)")
                self.assertNotEqual(after_add, before_add)

                # 再次点击无改动
                editor.get_by_role('button', name='全部领土设为核心', exact=True).tap()
                expect(batch_status).to_have_text('没有需要改动的省份')

                # 撤销 -> 恢复原样；重做 -> 再次一致
                editor.get_by_role('button', name='撤销上次修改', exact=True).tap()
                self.assertEqual(events.evaluate("() => Array.from(studioDoc('_C').bytes)"), before_add)
                editor.get_by_role('button', name='重做', exact=True).tap()
                self.assertEqual(events.evaluate("() => Array.from(studioDoc('_C').bytes)"), after_add)

                # 清除失地核心 -> 撤销 -> 重做
                editor.get_by_label('编辑类型', exact=True).select_option('core')
                editor.get_by_label('核心国家', exact=True).select_option(str(civ))
                before_clear = events.evaluate("() => Array.from(studioDoc('_C').bytes)")
                editor.get_by_role('button', name='清除失地核心', exact=True).tap()
                batch_status = editor.locator('[data-studio-core-batch-status]')
                expect(batch_status).to_contain_text('已移除')
                expect(batch_status).to_contain_text('个失地核心')

                lost_remaining = events.evaluate("""(civ) => {
                  const world = studioProvinceWorld();
                  const lost = [];
                  for (const row of of(studioGraph('_C').root, 'lProvinces')) {
                    const p = val(row, 'iProvinceID');
                    if (world.owners[p] !== civ && of(row, 'lCores').some(core => val(core, 'iCivID') === civ)) {
                      lost.push(p);
                    }
                  }
                  return lost;
                }""", civ)
                self.assertEqual(lost_remaining, [])
                after_clear = events.evaluate("() => Array.from(studioDoc('_C').bytes)")
                self.assertNotEqual(after_clear, before_clear)

                # 再次点击无改动
                editor.get_by_role('button', name='清除失地核心', exact=True).tap()
                expect(batch_status).to_have_text('没有需要改动的省份')

                # 撤销 -> 恢复原样；重做 -> 再次一致
                editor.get_by_role('button', name='撤销上次修改', exact=True).tap()
                self.assertEqual(events.evaluate("() => Array.from(studioDoc('_C').bytes)"), before_clear)
                editor.get_by_role('button', name='重做', exact=True).tap()
                self.assertEqual(events.evaluate("() => Array.from(studioDoc('_C').bytes)"), after_clear)

                self.assertLessEqual(page.evaluate('document.documentElement.scrollWidth'), 844)
                self.assertEqual(errors, [])
                browser.close()


if __name__ == '__main__':
    unittest.main()
