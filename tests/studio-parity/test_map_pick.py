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


SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"


class MapPickTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix="studio-map-pick-")
        self.addCleanup(self.directory.cleanup)
        self.work = Path(self.directory.name)
        subprocess.run(
            ["python3", "-B", ROOT / "tools/studio-parity/build.py", "--output", self.work / "studio.html"],
            check=True,
        )
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=self.work))
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        self.url = f"http://127.0.0.1:{server.server_port}/studio.html"

    def _cell_center(self, frame, col, row, selector="#studio-map-picker canvas.mw-canvas"):
        return frame.evaluate(
            """({col, row, selector}) => {
              const canvas = document.querySelector(selector);
              const rect = canvas.getBoundingClientRect();
              const view = projectAPI.getMapWorkspaceView();
              const s = view.base * view.zoom;
              const wx = col * 100 + 50;
              const wy = row * 100 + 50;
              return {
                x: rect.left + rect.width / 2 + (wx - view.viewX) * s,
                y: rect.top + rect.height / 2 + (wy - view.viewY) * s,
              };
            }""",
            {"col": col, "row": row, "selector": selector},
        )

    def _tap_cell(self, frame, col, row, selector="#studio-map-picker canvas.mw-canvas"):
        pt = self._cell_center(frame, col, row, selector)
        frame.evaluate(
            """({x, y, selector}) => {
              const canvas = document.querySelector(selector);
              const fire = (type) => canvas.dispatchEvent(new PointerEvent(type, {
                bubbles: true,
                cancelable: true,
                pointerId: 1,
                pointerType: 'touch',
                isPrimary: true,
                button: 0,
                buttons: type === 'pointerup' ? 0 : 1,
                clientX: x,
                clientY: y,
              }));
              fire('pointerdown');
              fire('pointerup');
            }""",
            {"x": pt["x"], "y": pt["y"], "selector": selector},
        )

    def test_map_pick_flow(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(has_touch=True, is_mobile=True, viewport={"width": 844, "height": 390})
            page.set_default_timeout(20000)
            errors = []
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(self.url)

            home = page.locator("#creator-start")
            expect(home.get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible(timeout=30000)

            page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(SCENARIO))
            expect(page.locator("#project")).to_have_text("kaissreich", timeout=45000)
            expect(home).to_be_hidden()

            page.locator("#events").tap()
            events = page.frames[2]

            # 1. 无轮廓时：pickProvinces 返回 null，且 showMap 回退到旧弹窗
            picked_none = events.evaluate("projectAPI.pickProvinces({initial: [], multi: true, title: '测试'})")
            self.assertIsNone(picked_none)
            expect(events.locator("#studio-map-picker")).to_have_count(0)

            events.evaluate(
                """() => {
                  const host = document.createElement('div');
                  host.id = 'test-geo-host';
                  host.style.cssText = 'position:fixed;left:8px;top:8px;z-index:5;background:#fff;padding:6px';
                  const input = document.createElement('input');
                  input.id = 'test-geo-input';
                  input.value = '';
                  host.append(input);
                  document.body.append(host);
                  geoButton(host, input, true);
                }"""
            )
            events.locator("#test-geo-host").get_by_role("button", name="在地图选省", exact=True).tap()
            legacy_dlg = events.locator("dialog[open]").last
            expect(legacy_dlg).to_be_visible()
            expect(events.locator("#studio-map-picker")).to_have_count(0)
            expect(legacy_dlg.get_by_label("载入省份轮廓", exact=True)).to_be_visible()
            legacy_dlg.get_by_role("button", name="取消", exact=True).tap()
            expect(legacy_dlg).to_have_count(0)

            # 2. 构造 6x6 合成网格 geometry
            setup = events.evaluate(
                """() => {
                  const world = studioProvinceWorld();
                  const caps = new Set(world.capitals.filter(id => id >= 0));
                  const wastes = studioProvinceClosed();
                  const otherCiv = 103;
                  const civProvs = [];
                  for (let id = 0; id < world.owners.length && civProvs.length < 4; id++) {
                    if (world.owners[id] === otherCiv && !wastes.has(id)) civProvs.push(id);
                  }
                  const neutrals = [];
                  for (let id = 0; id < world.owners.length && neutrals.length < 40; id++) {
                    if (world.owners[id] === 0 && !caps.has(id) && !wastes.has(id) && !civProvs.includes(id)) {
                      neutrals.push(id);
                    }
                  }
                  const geo = new Map();
                  const grid = [];
                  let ni = 0;
                  for (let r = 0; r < 6; r++) {
                    const rowIds = [];
                    for (let c = 0; c < 6; c++) {
                      let id, sea = false;
                      if (r === 0 && c < civProvs.length) {
                        id = civProvs[c];
                      } else {
                        id = neutrals[ni++];
                        if (r === 2) sea = true;
                      }
                      const x0 = c * 100, y0 = r * 100;
                      geo.set(id, {
                        id,
                        sea,
                        minX: x0, minY: y0, maxX: x0 + 100, maxY: y0 + 100,
                        points: [[x0, y0], [x0 + 100, y0], [x0 + 100, y0 + 100], [x0, y0 + 100]],
                      });
                      rowIds.push(id);
                    }
                    grid.push(rowIds);
                  }
                  geometry = geo;
                  let allCivLand = 0;
                  for (let id = 0; id < world.owners.length; id++) {
                    if (world.owners[id] === otherCiv && geo.get(id)?.sea !== true) allCivLand++;
                  }
                  return { otherCiv, civProvs, grid, allCivLand };
                }"""
            )

            # 3. geoButton 入口点“在地图选省” -> 选择模式 -> 点两个省 -> 完成 -> 写回并触发 change
            events.evaluate(
                """() => {
                  window._geoEvents = [];
                  const inp = document.getElementById('test-geo-input');
                  inp.addEventListener('input', () => window._geoEvents.push('input'));
                  inp.addEventListener('change', () => window._geoEvents.push('change'));
                }"""
            )
            events.locator("#test-geo-host").get_by_role("button", name="在地图选省", exact=True).tap()
            picker = events.locator("#studio-map-picker")
            expect(picker).to_be_visible()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 0 个")
            expect(picker.locator('button[data-tool="paint"]')).to_have_count(0)

            # 844x390 无横向溢出、所有可见按钮 >=44px
            self.assertEqual(collect_undersized_controls(page), [])
            self.assertEqual(collect_undersized_controls(events), [])
            self.assertLessEqual(page.evaluate("document.documentElement.scrollWidth"), 844)
            self.assertLessEqual(events.evaluate("document.documentElement.scrollWidth"), 844)

            p_a = setup["grid"][3][1]
            p_b = setup["grid"][3][2]
            self._tap_cell(events, 1, 3)
            self._tap_cell(events, 2, 3)
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 2 个")

            picker.locator(".mw-pick-done").tap()
            expect(picker).to_have_count(0)

            geo_val = events.evaluate("document.getElementById('test-geo-input').value")
            self.assertEqual(events.evaluate("decodeSeq(document.getElementById('test-geo-input').value)"), [p_a, p_b])
            self.assertEqual(geo_val, f"{p_a}, {p_b}")
            ev_list = events.evaluate("window._geoEvents")
            self.assertIn("input", ev_list)
            self.assertIn("change", ev_list)

            # 再次打开 -> 初始已选 2 个 -> 再点一个 -> 取消不改值
            events.locator("#test-geo-host").get_by_role("button", name="在地图选省", exact=True).tap()
            expect(picker).to_be_visible()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 2 个")
            self._tap_cell(events, 3, 3)
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 3 个")
            picker.locator(".mw-pick-cancel").tap()
            expect(picker).to_have_count(0)
            self.assertEqual(events.evaluate("document.getElementById('test-geo-input').value"), f"{p_a}, {p_b}")

            # 4. 新剧本“在图上选择首都”单选入口
            events.evaluate("studioNewScenario('new')")
            new_dlg = events.locator("dialog[data-derived-scenario][open]")
            expect(new_dlg).to_be_visible()
            new_dlg.get_by_role("button", name="在图上选择首都", exact=True).tap()
            expect(picker).to_be_visible()
            self._tap_cell(events, 1, 4)
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 1 个")
            self._tap_cell(events, 2, 4)
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 1 个")
            picker.locator(".mw-pick-done").tap()
            expect(picker).to_have_count(0)
            cap_val = new_dlg.get_by_label("首都省份编号", exact=True).input_value()
            self.assertEqual(cap_val, str(setup["grid"][4][2]))
            new_dlg.evaluate("d => d.close()")

            # 5. 选区工具：选整国、扩一圈、缩一圈、复制后清空再粘贴恢复、粘贴区间“3-5”
            events.evaluate("() => { window._pickPromise = projectAPI.pickProvinces({initial: [], multi: true, title: '选区测试'}); }")
            expect(picker).to_be_visible()

            # 选当前国家全部领土
            picker.locator("select.mw-country-select").select_option(str(setup["otherCiv"]))
            picker.locator(".mw-pick-tools").tap()
            tools_dlg = events.locator("dialog.mw-pick-tools-dialog[open]")
            expect(tools_dlg).to_be_visible()
            self.assertEqual(collect_undersized_controls(events), [])
            tools_dlg.locator("button", has_text="选当前国家全部领土").tap()
            expect(picker.locator(".mw-pick-count")).to_have_text(f"已选 {setup['allCivLand']} 个")

            # 清空
            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="清空", exact=True).tap()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 0 个")

            # 复位全图，点内部陆地格 (col=2, row=4) -> 扩一圈(5个) -> 缩一圈(回到1个)
            picker.locator(".mw-fab-fit").tap()
            center_id = setup["grid"][4][2]
            self._tap_cell(events, 2, 4)
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 1 个")

            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="向外扩一圈", exact=True).tap()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 5 个")

            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="向内缩一圈", exact=True).tap()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 1 个")
            self.assertEqual(events.evaluate("mwActivePicker.getSelected()"), [center_id])

            # 复制 -> 清空 -> 粘贴恢复
            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="复制省号", exact=True).tap()
            expect(picker.locator(".mw-status-msg")).to_contain_text("已复制 1 个省号")

            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="清空", exact=True).tap()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 0 个")

            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="粘贴省号", exact=True).tap()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 1 个")
            self.assertEqual(events.evaluate("mwActivePicker.getSelected()"), [center_id])

            # 清空 -> 粘贴区间 "3-5"
            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="清空", exact=True).tap()
            events.evaluate("mwPickClipboard = '3-5'")
            picker.locator(".mw-pick-tools").tap()
            tools_dlg.get_by_role("button", name="粘贴省号", exact=True).tap()
            expect(picker.locator(".mw-pick-count")).to_have_text("已选 3 个")
            self.assertEqual(sorted(events.evaluate("mwActivePicker.getSelected()")), [3, 4, 5])

            picker.locator(".mw-pick-cancel").tap()
            expect(picker).to_have_count(0)
            self.assertIsNone(events.evaluate("window._pickPromise"))

            # 6. 规则文本框“在地图选省号”插入（数组内 & 数组外）
            events.evaluate("document.getElementById('test-geo-host')?.remove()")
            events.evaluate("studioOpen('剧本设置')")
            rules_dlg = events.locator("dialog[open]").last
            expect(rules_dlg).to_be_visible()
            rules_dlg.locator("summary", has_text="剧本规则文件").tap()
            rules_ta = rules_dlg.get_by_label("规则文件内容", exact=True)
            expect(rules_ta).to_be_visible()
            rules_btn = rules_dlg.get_by_role("button", name="在地图选省号", exact=True)
            expect(rules_btn).to_be_visible()

            # 6a. 光标在 JSON 数组 [] 内 -> 直接插入数字列表；断言从对话框打开选择模式时完整覆盖视口（含底部 4 个点与 4 个角点）且关闭后焦点回到原入口
            events.evaluate(
                """() => {
                  window._rulesInputCount = 0;
                  const ta = document.querySelector('textarea[aria-label="规则文件内容"]');
                  ta.addEventListener('input', () => window._rulesInputCount++);
                  ta.value = '{"provinceGroups": {"g1": []}}';
                  const pos = ta.value.indexOf('[]') + 1;
                  ta.setSelectionRange(pos, pos);
                }"""
            )
            rules_btn.focus()
            rules_btn.tap()
            expect(picker).to_be_visible()
            coverage = events.evaluate(
                """() => {
                  const picker = document.getElementById('studio-map-picker');
                  const w = window.innerWidth, h = window.innerHeight;
                  const pts = [
                    [2, 2],
                    [w - 2, 2],
                    [2, h - 2],
                    [w - 2, h - 2],
                    [Math.floor(w / 3), h - 2],
                    [Math.floor(w * 2 / 3), h - 2],
                    [2, h - 16],
                    [w - 2, h - 16],
                  ];
                  const rect = picker.getBoundingClientRect();
                  const hits = pts.map(([x, y]) => {
                    const el = document.elementFromPoint(x, y);
                    return { x, y, inside: !!el && picker.contains(el), tag: el ? el.tagName : null };
                  });
                  return {
                    w, h,
                    rect: { left: rect.left, top: rect.top, right: rect.right, bottom: rect.bottom },
                    hits,
                  };
                }"""
            )
            self.assertLessEqual(coverage["rect"]["left"], 0.5)
            self.assertLessEqual(coverage["rect"]["top"], 0.5)
            self.assertGreaterEqual(coverage["rect"]["right"], coverage["w"] - 0.5)
            self.assertGreaterEqual(coverage["rect"]["bottom"], coverage["h"] - 0.5)
            for hit in coverage["hits"]:
                self.assertTrue(hit["inside"], f"point ({hit['x']},{hit['y']}) hit {hit['tag']} outside picker")
            self._tap_cell(events, 0, 3)
            self._tap_cell(events, 1, 3)
            picker.locator(".mw-pick-done").tap()
            expect(picker).to_have_count(0)
            self.assertTrue(
                events.evaluate("document.activeElement?.textContent === '在地图选省号'"),
                "关闭选择模式后焦点应回到原入口按钮",
            )
            p_r1 = setup["grid"][3][0]
            p_r2 = setup["grid"][3][1]
            self.assertEqual(rules_ta.input_value(), f'{{"provinceGroups": {{"g1": [{p_r1}, {p_r2}]}}}}')
            self.assertGreaterEqual(events.evaluate("window._rulesInputCount"), 1)

            # 6b. 光标在数组外 -> 插入 [id]
            events.evaluate(
                """() => {
                  const ta = document.querySelector('textarea[aria-label="规则文件内容"]');
                  ta.value = '{"provinceGroups": {"g2": }}';
                  const pos = ta.value.indexOf(': }}') + 2;
                  ta.setSelectionRange(pos, pos);
                }"""
            )
            rules_btn.tap()
            expect(picker).to_be_visible()
            self._tap_cell(events, 4, 4)
            picker.locator(".mw-pick-done").tap()
            expect(picker).to_have_count(0)
            p_r3 = setup["grid"][4][4]
            self.assertEqual(rules_ta.input_value(), f'{{"provinceGroups": {{"g2": [{p_r3}]}}}}')

            self.assertEqual(errors, [])
            browser.close()


if __name__ == "__main__":
    unittest.main()
