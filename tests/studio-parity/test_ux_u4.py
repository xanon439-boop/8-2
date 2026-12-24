import functools
from http.server import ThreadingHTTPServer
import os
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


KR_SCENARIO = ROOT / 'release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip'


class StudioUxU4Test(unittest.TestCase):
    def test_u4_form_pages_usability(self):
        with tempfile.TemporaryDirectory() as location:
            html = Path(location) / 'studio.html'
            subprocess.run(
                ['python3', '-B', ROOT / 'tools/studio-parity/build.py', '--output', html],
                check=True,
            )
            server = ThreadingHTTPServer(('127.0.0.1', 0), functools.partial(ServerHandler, directory=location))
            threading.Thread(target=server.serve_forever, daemon=True).start()
            self.addCleanup(server.server_close)
            self.addCleanup(server.shutdown)
            url = f'http://127.0.0.1:{server.server_port}/studio.html'

            with sync_playwright() as playwright:
                browser = playwright.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
                page = browser.new_page(
                    has_touch=True,
                    is_mobile=True,
                    viewport={'width': 844, 'height': 390},
                )
                page.set_default_timeout(45000)
                errors = []
                page.on('pageerror', lambda error: errors.append(str(error)))
                page.goto(url)

                expect(page.locator('#creator-start').get_by_role('button', name='打开剧本 ZIP', exact=True)).to_be_visible()
                page.get_by_label('打开剧本 ZIP', exact=True).set_input_files(str(KR_SCENARIO))
                expect(page.locator('#project')).to_have_text('kaissreich', timeout=60000)
                page.wait_for_function('ready && !busy && !openOwner')
                events = page.frames[2]

                # 打开剧本编辑器 -> 国家与首都
                page.locator('#full-editor').tap()
                editor = events.locator('dialog.studio-parity[open]')
                expect(editor).to_be_visible()
                editor.locator('nav').get_by_role('button', name='国家与首都', exact=True).tap()

                # 1. 第 9 条：国家下拉统一“中文名（意识形态） · 标签 #编号”
                country_sel = editor.get_by_label('剧本国家', exact=True)
                first_opt = country_sel.locator('option').first.inner_text()
                self.assertIn('德国（保守） · GER_保 #1', first_opt)
                # 未知后缀不编造，无中文名用基础标签
                fmt_check = events.evaluate("""() => ({
                  known: studioCountryDisplay('GER_保', 1),
                  noZhKnownSuffix: studioCountryDisplay('ZZZTEST_家', 9),
                  unknownSuffix: studioCountryDisplay('ZZZTEST_宗', 10),
                  plain: studioCountryDisplay('ZZZTEST', 11),
                })""")
                self.assertEqual(fmt_check['known'], '德国（保守） · GER_保 #1')
                self.assertEqual(fmt_check['noZhKnownSuffix'], 'ZZZTEST（家长制） · ZZZTEST_家 #9')
                self.assertEqual(fmt_check['unknownSuffix'], 'ZZZTEST · ZZZTEST_宗 #10')
                self.assertEqual(fmt_check['plain'], 'ZZZTEST #11')

                # 2. 第 21 条：国家筛选框只剩 1 项时不自动 change，高亮唯一项，回车或点选确认
                filter_input = editor.get_by_label('筛选国家', exact=True)
                before_val = country_sel.input_value()
                target_slot = events.evaluate("""() => {
                  const sel = document.querySelector('dialog.studio-parity select[aria-label="剧本国家"]');
                  const opt = Array.from(sel.options).find(o => o.textContent.includes('FRA_工'));
                  return opt ? opt.value : '2';
                }""")
                filter_input.fill('#' + target_slot)
                # 未确认前不得自动切换
                self.assertEqual(country_sel.input_value(), before_val)
                only_btn = editor.locator('.studio-country-filter-only')
                expect(only_btn).to_be_visible()
                self.assertGreaterEqual(only_btn.bounding_box()['height'], 44)
                # 回车确认切换
                filter_input.press('Enter')
                expect(editor.get_by_label('剧本国家', exact=True)).to_have_value(target_slot)

                # 3. 第 14 条：国家页不再裸露 Governments.json 按钮文字与英文 Choose File
                expect(editor.locator('button.studio-file-trigger', has_text='载入政体配置文件')).to_be_visible()
                self.assertEqual(editor.get_by_role('button', name='载入 Governments.json', exact=True).count(), 0)

                # 4. 第 7 条 & 第 11 条：国家页保存后有反馈 + 未保存修改切国家弹窗保护 + 移除国家用自定义二次确认
                cap_field = editor.get_by_label('首都省份编号', exact=True)
                orig_cap = cap_field.input_value()
                cap_field.fill('99999')
                # 切国家应弹出自定义确认弹窗
                editor.get_by_label('剧本国家', exact=True).select_option('1')
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm).to_be_visible()
                confirm.get_by_role('button', name='继续编辑', exact=True).tap()
                expect(confirm).to_have_count(0)
                expect(editor.get_by_label('剧本国家', exact=True)).to_have_value(target_slot)
                cap_field.fill(orig_cap)
                cap_field.blur()
                set_cap_btn = editor.get_by_role('button', name='设置首都', exact=True)
                set_cap_btn.scroll_into_view_if_needed()
                set_cap_btn.click()
                expect(editor.locator('[data-studio-country-status]')).to_contain_text('首都')

                # 移除国家弹自定义确认弹窗，点取消不移除
                editor.get_by_role('button', name='移除国家', exact=True).tap()
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm).to_be_visible()
                confirm.get_by_role('button', name='取消', exact=True).tap()
                expect(confirm).to_have_count(0)

                # 5. 第 5 条 & 第 10 条：国家快捷条一级入口“民族精神”且保留当前国家
                links = editor.locator('.studio-country-links')
                spirit_link = links.get_by_role('button', name='民族精神', exact=True)
                expect(spirit_link).to_be_visible()
                self.assertGreaterEqual(spirit_link.bounding_box()['height'], 44)
                spirit_link.tap()
                expect(editor).to_have_attribute('data-section', '开局政治')
                pol_sel = editor.get_by_label('国家', exact=True)
                expect(pol_sel).to_have_value(target_slot)
                self.assertIn('#' + target_slot, pol_sel.locator(f'option[value="{target_slot}"]').inner_text())

                # 精神表单吸底“保存民族精神” + 表达式可视化 844x390 默认折叠原文
                editor.get_by_role('button', name='添加民族精神', exact=True).tap()
                sticky_bar = editor.locator('.studio-spirit-sticky-bar')
                expect(sticky_bar).to_be_visible()
                self.assertEqual(sticky_bar.evaluate('el => getComputedStyle(el).position'), 'sticky')
                save_spirit_btn = sticky_bar.get_by_role('button', name='保存民族精神', exact=True)
                self.assertGreaterEqual(save_spirit_btn.bounding_box()['height'], 44)

                editor.get_by_role('button', name='可视化编辑效果', exact=True).tap()
                overlay = events.locator('.studio-spirit-overlay')
                expect(overlay).to_be_visible()
                code_details = overlay.locator('.studio-spirit-code-details')
                self.assertFalse(code_details.evaluate('el => el.open'))
                overlay.get_by_role('button', name='取消', exact=True).tap()
                expect(overlay).to_have_count(0)

                # 保存民族精神 -> 状态反馈 -> 移除民族精神二次确认
                editor.get_by_label('精神标签', exact=True).fill('u4_test_spirit')
                editor.get_by_label('精神名称', exact=True).fill('U4测试精神')
                save_spirit_btn.tap()
                expect(editor.locator('[data-studio-spirit-status]')).to_contain_text('已保存民族精神')

                spirit_row = editor.locator('div', has_text='U4测试精神 · u4_test_spirit').last
                spirit_row.get_by_role('button', name='移除', exact=True).tap()
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm).to_be_visible()
                confirm.get_by_role('button', name='确认移除', exact=True).tap()
                expect(editor.locator('[data-studio-spirit-status]')).to_contain_text('已移除民族精神')

                # 6. 第 24 条：特殊音乐页地图选省为单选 (multi === false)
                editor.locator('nav').get_by_text('地图与外交规则', exact=True).tap()
                editor.locator('nav').get_by_role('button', name='特殊音乐', exact=True).tap()
                editor.get_by_role('button', name='新增占领音乐', exact=True).tap()
                multi_arg = events.evaluate("""() => {
                  const orig = window.showMap;
                  let got = null;
                  window.showMap = (el, multi) => { got = multi; };
                  try {
                    const b = Array.from(document.querySelectorAll('dialog.studio-parity button'))
                      .find(x => x.textContent === '在地图上选择目标省份');
                    b.click();
                  } finally {
                    window.showMap = orig;
                  }
                  return got;
                }""")
                self.assertIs(multi_arg, False)
                # 保存并测试删除特殊音乐二次确认
                editor.get_by_label('目标省份编号', exact=True).fill('20')
                editor.get_by_label('占领国家', exact=True).select_option(index=1)
                editor.get_by_label('音乐文件相对路径', exact=True).fill('music/u4_test.ogg')
                editor.get_by_role('button', name='保存音乐规则', exact=True).tap()
                expect(editor.locator('[data-studio-music-status]')).to_contain_text('已保存音乐规则')
                music_row = editor.locator('div', has_text='music/u4_test.ogg').last
                music_row.get_by_role('button', name='删除', exact=True).tap()
                confirm = events.locator('dialog.studio-confirm[open]')
                expect(confirm).to_be_visible()
                confirm.get_by_role('button', name='确认删除', exact=True).tap()
                expect(editor.locator('[data-studio-music-status]')).to_contain_text('已删除音乐规则')

                # 7. 第 15 条：省份与地图无冲突可直接应用，有冲突展示冲突表，传统批改折叠进高级工具
                editor.locator('nav').get_by_role('button', name='省份与地图', exact=True).tap()
                events.evaluate("""() => {
                  geometry = new Map([[20, {id: 20, sea: false}], [3809, {id: 3809, sea: true}]]);
                }""")
                apply_btn = editor.get_by_role('button', name='应用到所选省份', exact=True)
                expect(apply_btn).to_be_enabled()
                # 高级工具默认折叠“地图工厂与传统批改”
                adv = editor.locator('details', has_text='高级工具')
                expect(adv).to_be_visible()
                self.assertFalse(adv.evaluate('el => el.open'))
                # 无冲突直接应用归属
                editor.get_by_label('归属国家', exact=True).select_option('1')
                editor.get_by_label('省份编号（逗号分隔）', exact=True).fill('20')
                apply_btn.tap()
                events.wait_for_function('studioProvinceWorld().owners[20] === 1')
                self.assertEqual(events.evaluate('studioProvinceWorld().owners[20]'), 1)
                # 海区冲突直接点应用 -> 拦截并展示冲突表
                editor.get_by_label('省份编号（逗号分隔）', exact=True).fill('3809')
                apply_btn.tap()
                expect(editor.locator('tr[data-conflict]')).to_have_count(1)

                # 8. 第 14 条：剧本规则文件说明不再暴露内部 JSON 键名，放入详细信息折叠区
                editor.locator('nav').get_by_role('button', name='剧本设置', exact=True).tap()
                discard = events.locator('dialog.studio-confirm[open]')
                if discard.count() > 0:
                    discard.get_by_role('button', name='放弃修改', exact=True).tap()
                rules_details = editor.locator('details', has_text='剧本规则文件')
                rules_details.locator('summary').first.tap()
                rules_sel = rules_details.get_by_label('剧本规则文件', exact=True)
                rules_sel.select_option('_ECONOMY.json')
                visible_desc = rules_details.locator('small').first.inner_text()
                self.assertNotIn('equipmentTargets', visible_desc)
                self.assertNotIn('aiTemplates', visible_desc)
                self.assertIn('装备目标', visible_desc)

                # 9. 第 16 条：海军与船坞入口叫法与说明，且有版图包时自动复用
                editor.locator('nav').get_by_role('button', name='海军与船坞', exact=True).tap()
                navy_summary = editor.locator('summary', has_text='版图包')
                expect(navy_summary).to_be_visible()
                # 检查横屏 844x390 无横向溢出
                overflow = events.evaluate("""() => {
                  const main = document.querySelector('dialog.studio-parity .studio-fields');
                  return main ? main.scrollWidth - main.clientWidth : 0;
                }""")
                self.assertLessEqual(overflow, 2)

                # 若环境提供 Earth 合并包，顺便验证关联版图包后海军页自动复用
                earth_game = os.environ.get('STUDIO_EARTH_GAME')
                if earth_game and Path(earth_game).is_file():
                    editor.locator('nav').get_by_role('button', name='省份与地图', exact=True).tap()
                    editor.locator('input[data-atlas-bind="map"]').set_input_files(earth_game)
                    expect(editor.locator('fieldset[data-atlas-resources] [role="status"]')).to_contain_text(
                        '项目资源已关联', timeout=45000
                    )
                    events.evaluate('studioForcesMap = null;')
                    editor.locator('nav').get_by_role('button', name='海军与船坞', exact=True).tap()
                    expect(editor.locator('summary', has_text='版图包已载入（港口与海区）')).to_be_visible(timeout=45000)

                self.assertEqual(errors, [])
                browser.close()


if __name__ == '__main__':
    unittest.main()
