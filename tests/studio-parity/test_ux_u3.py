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


class MapWorkspaceUxU3Test(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix="studio-ux-u3-")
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

    def _cell_center(self, frame, col, row, cols=8, rows=8):
        return frame.evaluate(
            """({col, row, cols, rows}) => {
              const canvas = document.querySelector('#studio-map-workspace canvas.mw-canvas');
              const rect = canvas.getBoundingClientRect();
              const W = cols * 100, H = rows * 100;
              const s = Math.min(rect.width / W, rect.height / H) * 0.96;
              const wx = col * 100 + 50;
              const wy = row * 100 + 50;
              return {
                x: rect.left + rect.width / 2 + (wx - W / 2) * s,
                y: rect.top + rect.height / 2 + (wy - H / 2) * s,
              };
            }""",
            {"col": col, "row": row, "cols": cols, "rows": rows},
        )

    def _tap_cell(self, frame, col, row, cols=8, rows=8):
        pt = self._cell_center(frame, col, row, cols, rows)
        frame.evaluate(
            """({x, y}) => {
              const canvas = document.querySelector('#studio-map-workspace canvas.mw-canvas');
              const fire = (type) => canvas.dispatchEvent(new PointerEvent(type, {
                bubbles: true, cancelable: true, pointerId: 1, pointerType: 'touch',
                isPrimary: true, button: 0, buttons: type === 'pointerup' ? 0 : 1,
                clientX: x, clientY: y,
              }));
              fire('pointerdown');
              fire('pointerup');
            }""",
            pt,
        )

    def test_u3_map_workspace_ergonomics(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(has_touch=True, is_mobile=True, viewport={"width": 844, "height": 390})
            page.set_default_timeout(20000)
            errors = []
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(self.url)

            expect(page.locator("#creator-start").get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible(timeout=30000)
            page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(SCENARIO))
            expect(page.locator("#project")).to_have_text("kaissreich", timeout=45000)
            events = page.frames[2]

            # 构造 8x8 = 64 格连通中立陆省，用于测试 >50 省填充预览与画/擦统一
            setup = events.evaluate(
                """() => {
                  const world = studioProvinceWorld();
                  const caps = new Set(world.capitals.filter(id => id >= 0));
                  const wastes = studioProvinceClosed();
                  const targetCiv = 79;
                  const neutrals = [];
                  for (let id = 0; id < world.owners.length && neutrals.length < 64; id++) {
                    if (world.owners[id] === 0 && !caps.has(id) && !wastes.has(id)) {
                      neutrals.push(id);
                    }
                  }
                  const geo = new Map();
                  const grid = [];
                  let k = 0;
                  for (let r = 0; r < 8; r++) {
                    const rowIds = [];
                    for (let c = 0; c < 8; c++) {
                      const id = neutrals[k++];
                      const x0 = c * 100, y0 = r * 100;
                      geo.set(id, {
                        id, sea: false,
                        minX: x0, minY: y0, maxX: x0 + 100, maxY: y0 + 100,
                        points: [[x0, y0], [x0 + 100, y0], [x0 + 100, y0 + 100], [x0, y0 + 100]],
                      });
                      rowIds.push(id);
                    }
                    grid.push(rowIds);
                  }
                  geometry = geo;
                  return { targetCiv, neutrals, firstId: grid[0][0], secondId: grid[0][1] };
                }"""
            )

            page.locator("#creator-map").tap()
            ws = events.locator("#studio-map-workspace")
            expect(ws).to_be_visible()

            # 1. 矮屏（390px 高）默认收起图例（审查第 23 条）
            legend = ws.locator(".mw-legend")
            expect(legend).to_have_class("mw-legend collapsed")
            expect(legend.locator(".mw-legend-items")).to_be_hidden()
            legend.locator(".mw-legend-toggle").tap()
            expect(legend.locator(".mw-legend-items")).to_be_visible()
            legend.locator(".mw-legend-toggle").tap()
            expect(legend.locator(".mw-legend-items")).to_be_hidden()

            # 2. 844x390 顶栏不裁切、非归属/驻军图层隐藏无用国家框、统一“画/擦”位置与样式（审查第 4、22 条）
            layer_sel = ws.locator("select.mw-layer-select")
            country_box = ws.locator(".mw-country-box")
            paint_btn = ws.locator('button[data-tool="paint"]')
            erase_btn = ws.locator('button[data-tool="erase"]')

            for layer_key in ("owner", "army", "hubs", "resources", "waste", "stats"):
                layer_sel.select_option(layer_key)
                if layer_key in ("owner", "army"):
                    expect(country_box).to_be_visible()
                else:
                    expect(country_box).to_be_hidden()
                expect(paint_btn).to_be_visible()
                expect(erase_btn).to_be_visible()
                expect(paint_btn).to_have_text("画")
                expect(erase_btn).to_have_text("擦")
                # 画、擦在同一位置（紧邻且 paint 在 erase 左侧）
                pos = events.evaluate(
                    """() => {
                      const p = document.querySelector('#studio-map-workspace button[data-tool="paint"]').getBoundingClientRect();
                      const e = document.querySelector('#studio-map-workspace button[data-tool="erase"]').getBoundingClientRect();
                      const m = document.querySelector('#studio-map-workspace .mw-more').getBoundingClientRect();
                      const tb = document.querySelector('#studio-map-workspace .mw-toolbar');
                      return {
                        pRight: p.right, eLeft: e.left, sameRow: Math.abs(p.top - e.top) < 2,
                        moreReachable: m.right <= window.innerWidth + 1 || tb.scrollWidth > tb.clientWidth,
                      };
                    }"""
                )
                self.assertTrue(pos["sameRow"], f"layer={layer_key}")
                self.assertLessEqual(pos["pRight"], pos["eLeft"] + 2, f"layer={layer_key}")
                self.assertTrue(pos["moreReachable"], f"layer={layer_key} more clipped")
                self.assertEqual(collect_undersized_controls(events), [], f"layer={layer_key}")
                self.assertLessEqual(events.evaluate("document.documentElement.scrollWidth"), 844)

            # 3. 切回查看并选中省份，切到资源图层：画笔参数折叠成一行摘要，单省详情不被挤掉（审查第 13 条）
            layer_sel.select_option("owner")
            ws.locator('button[data-tool="view"]').tap()
            self._tap_cell(events, 0, 0)
            expect(ws.locator(".mw-panel-title")).to_contain_text(f"#{setup['firstId']}")

            layer_sel.select_option("resources")
            brush_panel = ws.locator(".mw-brush-panel")
            expect(brush_panel).to_have_class("mw-section mw-brush-panel collapsed")
            expect(brush_panel.locator(".mw-brush-panel-fields")).to_be_hidden()
            prov_sec = ws.locator(".mw-layer-province-sec")
            expect(prov_sec).to_be_visible()
            # 确认单省详情卡片顶部在视口可见区域内（不被画笔参数挤出屏幕）
            prov_top = prov_sec.bounding_box()["y"]
            self.assertLess(prov_top, 300)

            # 点击摘要行可展开，再切画笔也可自动展开，切回查看自动折叠
            brush_panel.locator(".mw-brush-panel-toggle").tap()
            expect(brush_panel.locator(".mw-brush-panel-fields")).to_be_visible()
            ws.locator('button[data-tool="view"]').tap()
            expect(brush_panel.locator(".mw-brush-panel-fields")).to_be_hidden()
            paint_btn.tap()
            expect(brush_panel.locator(".mw-brush-panel-fields")).to_be_visible()

            # 4. 查看/画/擦/填充模式醒目区分（画布 data-mode + 角标）（审查第 12 条）
            layer_sel.select_option("owner")
            fill_btn = ws.locator('button[data-tool="fill"]')
            expect(fill_btn).to_be_enabled(timeout=10000)
            canvas_wrap = ws.locator(".mw-canvas-wrap")
            badge = ws.locator(".mw-mode-badge")
            for t, expected_word in [("view", "查看"), ("paint", "涂色"), ("erase", "擦除"), ("fill", "填充")]:
                ws.locator(f'button[data-tool="{t}"]').tap()
                expect(canvas_wrap).to_have_attribute("data-mode", t)
                expect(badge).to_be_visible()
                expect(badge).to_contain_text(expected_word)

            # 5. 大范围填充（64 省 > 50）：先显示预览高亮并要求点“确认填充”（审查第 12 条）
            ws.locator("select.mw-country-select").select_option(str(setup["targetCiv"]))
            fill_btn.tap()
            self._tap_cell(events, 0, 0)
            confirm_bar = ws.locator(".mw-fill-confirm")
            expect(confirm_bar).to_be_visible()
            expect(confirm_bar).to_contain_text("64")
            # 未点确认前归属尚未写入
            owners_before_confirm = events.evaluate("studioProvinceWorld().owners")
            self.assertEqual(owners_before_confirm[setup["firstId"]], 0)

            # 点取消：不写入
            confirm_bar.get_by_role("button", name="取消", exact=True).tap()
            expect(confirm_bar).to_be_hidden()
            self.assertEqual(events.evaluate("studioProvinceWorld().owners")[setup["firstId"]], 0)

            # 再触发填充并点“确认填充”：64 省全部写入，可一笔撤销
            self._tap_cell(events, 0, 0)
            expect(confirm_bar).to_be_visible()
            confirm_bar.get_by_role("button", name="确认填充", exact=True).tap()
            expect(confirm_bar).to_be_hidden()
            owners_after_confirm = events.evaluate("studioProvinceWorld().owners")
            for pid in setup["neutrals"]:
                self.assertEqual(owners_after_confirm[pid], setup["targetCiv"])

            # 归属图层“擦”工具：擦除单省恢复无主
            erase_btn.tap()
            self._tap_cell(events, 0, 0)
            self.assertEqual(events.evaluate("studioProvinceWorld().owners")[setup["firstId"]], 0)
            self.assertEqual(events.evaluate("studioProvinceWorld().owners")[setup["secondId"]], setup["targetCiv"])

            # 撤销擦除与填充
            ws.locator(".mw-undo").tap()
            ws.locator(".mw-undo").tap()
            self.assertEqual(events.evaluate("studioProvinceWorld().owners")[setup["firstId"]], 0)

            # 6. 顶栏“更多” -> “查找省份或国家”：选中后定位并选中（审查第 6 条）
            ws.locator(".mw-more").tap()
            more_dlg = events.locator("dialog.mw-more-dialog")
            expect(more_dlg).to_be_visible()
            more_dlg.get_by_role("button", name="查找省份或国家", exact=True).tap()
            search_dlg = events.locator("dialog.mw-search-dialog")
            expect(search_dlg).to_be_visible()
            self.assertEqual(collect_undersized_controls(events), [])

            # 按省号查找并定位
            search_input = search_dlg.locator("input.mw-search-input")
            search_input.fill(str(setup["secondId"]))
            first_result = search_dlg.locator("button.mw-search-item").first
            expect(first_result).to_contain_text(f"#{setup['secondId']}")
            first_result.tap()
            expect(search_dlg).to_have_count(0)
            expect(ws.locator(".mw-panel-title")).to_contain_text(f"#{setup['secondId']}")
            view_after_prov = events.evaluate("projectAPI.getMapWorkspaceView()")
            self.assertAlmostEqual(view_after_prov["viewX"], 150, delta=10)
            self.assertAlmostEqual(view_after_prov["viewY"], 50, delta=10)

            # 按国家查找并定位
            ws.locator(".mw-more").tap()
            events.locator("dialog.mw-more-dialog").get_by_role("button", name="查找省份或国家", exact=True).tap()
            search_dlg = events.locator("dialog.mw-search-dialog")
            search_dlg.locator("input.mw-search-input").fill("GER")
            ger_item = search_dlg.locator("button.mw-search-item").first
            expect(ger_item).to_contain_text("GER")
            ger_item.tap()
            expect(search_dlg).to_have_count(0)
            selected_tag = events.evaluate(
                "() => { const w = studioProvinceWorld(); const v = Number(document.querySelector('#studio-map-workspace select.mw-country-select').value); return w.tags[v - 1] || ''; }"
            )
            self.assertIn("GER", selected_tag.upper())

            self.assertEqual(errors, [])
            browser.close()


if __name__ == "__main__":
    unittest.main()
