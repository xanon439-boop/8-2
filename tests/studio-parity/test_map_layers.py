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


class MapLayersTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix="studio-map-layers-")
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

    def _cell_center(self, frame, col, row):
        return frame.evaluate(
            """({col, row}) => {
              const canvas = document.querySelector('#studio-map-workspace canvas.mw-canvas');
              const rect = canvas.getBoundingClientRect();
              const s = Math.min(rect.width / 600, rect.height / 600) * 0.96;
              const wx = col * 100 + 50;
              const wy = row * 100 + 50;
              return {
                x: rect.left + rect.width / 2 + (wx - 300) * s,
                y: rect.top + rect.height / 2 + (wy - 300) * s,
              };
            }""",
            {"col": col, "row": row},
        )

    def _dispatch_pointer(self, frame, event_type, x, y, pointer_id=1):
        frame.evaluate(
            """({type, x, y, pointerId}) => {
              const canvas = document.querySelector('#studio-map-workspace canvas.mw-canvas');
              const ev = new PointerEvent(type, {
                bubbles: true,
                cancelable: true,
                pointerId,
                pointerType: 'touch',
                isPrimary: true,
                button: 0,
                buttons: type === 'pointerup' ? 0 : 1,
                clientX: x,
                clientY: y,
              });
              canvas.dispatchEvent(ev);
            }""",
            {"type": event_type, "x": x, "y": y, "pointerId": pointer_id},
        )

    def _drag_cells(self, frame, coords):
        pts = [self._cell_center(frame, c, r) for c, r in coords]
        self._dispatch_pointer(frame, "pointerdown", pts[0]["x"], pts[0]["y"])
        for pt in pts[1:]:
            self._dispatch_pointer(frame, "pointermove", pt["x"], pt["y"])
        self._dispatch_pointer(frame, "pointerup", pts[-1]["x"], pts[-1]["y"])

    def _tap_cell(self, frame, col, row):
        pt = self._cell_center(frame, col, row)
        self._dispatch_pointer(frame, "pointerdown", pt["x"], pt["y"])
        self._dispatch_pointer(frame, "pointerup", pt["x"], pt["y"])

    def test_map_layers_and_brushes(self):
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
            events = page.frames[2]

            # 构造 6x6 合成网格：包含多个有主非首都陆省、1 个首都、1 个海省、以及中立省
            setup = events.evaluate(
                """() => {
                  const world = studioProvinceWorld();
                  const caps = new Set(world.capitals.filter(id => id >= 0));
                  const wastes = studioProvinceClosed();
                  const armyMap = new Map();
                  for (const row of of(studioGraph('_A').root, 'lArmies')) {
                    const pid = val(row, 'iProvinceID');
                    armyMap.set(pid, (armyMap.get(pid) || 0) + val(row, 'iArmy'));
                  }
                  const hubMap = get(world.main, 'supplyHubs');
                  const hubRows = hubMap ? mapEntries(hubMap) : new Map();
                  const railDoc = studioDoc('_RAIL.json');
                  const hubs = studioProvinceHubLevels(world, hubRows, railDoc ? studioProvinceRail(railDoc.bytes) : null);

                  const targetCiv = 79;
                  let capId = world.capitals[targetCiv - 1];
                  if (capId < 0) capId = world.capitals.find(id => id >= 0);

                  // 找 12 个属于有主国家、非首都、非荒地、无现有补给中心的省
                  const ownedLands = [];
                  for (let id = 0; id < world.owners.length && ownedLands.length < 12; id++) {
                    if (world.owners[id] > 0 && !caps.has(id) && !wastes.has(id) && hubs.level(id) === 0) {
                      ownedLands.push(id);
                    }
                  }
                  // 找 23 个中立、非首都、非荒地的省
                  const others = [];
                  const used = new Set([capId, ...ownedLands]);
                  for (let id = 0; id < world.owners.length && others.length < 23; id++) {
                    if (!used.has(id) && !caps.has(id) && !wastes.has(id)) {
                      others.push(id);
                      used.add(id);
                    }
                  }

                  // Row 0: [owned0, owned1, owned2, capId, sea0, owned3]
                  // Row 1: [owned4, owned5, owned6, owned7, owned8, owned9]
                  const grid = [];
                  const geo = new Map();
                  let oi = 0, xi = 0;
                  for (let r = 0; r < 6; r++) {
                    const rowIds = [];
                    for (let c = 0; c < 6; c++) {
                      let id, sea = false;
                      if (r === 0 && c === 3) {
                        id = capId;
                      } else if (r === 0 && c === 4) {
                        id = others[xi++];
                        sea = true;
                      } else if (oi < ownedLands.length) {
                        id = ownedLands[oi++];
                      } else {
                        id = others[xi++];
                      }
                      const x0 = c * 100, y0 = r * 100;
                      geo.set(id, {
                        id, sea,
                        minX: x0, minY: y0, maxX: x0 + 100, maxY: y0 + 100,
                        points: [[x0, y0], [x0 + 100, y0], [x0 + 100, y0 + 100], [x0, y0 + 100]],
                      });
                      rowIds.push(id);
                    }
                    grid.push(rowIds);
                  }
                  geometry = geo;
                  return {
                    grid,
                    capId,
                    seaId: grid[0][4],
                    armyIds: [grid[0][0], grid[0][1], grid[0][2]],
                    armyBefore: [grid[0][0], grid[0][1], grid[0][2]].map(id => armyMap.get(id) || 0),
                    hubId: grid[1][0],
                    resIds: [grid[1][1], grid[1][2]],
                    wasteIds: [grid[1][3], grid[1][4]],
                    statsId: grid[1][5],
                  };
                }"""
            )

            page.locator("#creator-map").tap()
            ws = events.locator("#studio-map-workspace")
            expect(ws).to_be_visible()
            layer_sel = ws.locator("select.mw-layer-select")
            legend = ws.locator(".mw-legend")

            # 1. 矮屏下默认收起图例，展开后每个图层切换无 pageerror、有图例、844x390 无横向溢出、所有可见控件 >= 44px
            expect(legend).to_be_visible()
            expect(legend.locator(".mw-legend-items")).to_be_hidden()
            legend.locator(".mw-legend-toggle").tap()
            expect(legend.locator(".mw-legend-items")).to_be_visible()

            for layer_key in ("owner", "army", "hubs", "resources", "waste", "stats"):
                layer_sel.select_option(layer_key)
                expect(legend).to_be_visible()
                expect(legend.locator(".mw-legend-item").first).to_be_visible()
                self.assertEqual(collect_undersized_controls(page), [], f"layer={layer_key} host")
                self.assertEqual(collect_undersized_controls(events), [], f"layer={layer_key} events")
                self.assertLessEqual(page.evaluate("document.documentElement.scrollWidth"), 844)
                self.assertLessEqual(events.evaluate("document.documentElement.scrollWidth"), 844)

            # 图例可收起/展开
            legend.locator(".mw-legend-toggle").tap()
            expect(legend.locator(".mw-legend-items")).to_be_hidden()
            legend.locator(".mw-legend-toggle").tap()
            expect(legend.locator(".mw-legend-items")).to_be_visible()

            # 2. 驻军笔：划过 3 个省 (0,0)-(2,0)，_A 中这 3 省数值为 2500，撤销恢复
            layer_sel.select_option("army")
            ws.locator('button[data-tool="paint"]').tap()
            ws.get_by_label("驻军画笔数量", exact=True).fill("2500")
            self._drag_cells(events, [(0, 0), (1, 0), (2, 0)])

            armies_after = events.evaluate(
                """(ids) => {
                  const map = new Map();
                  for (const row of of(studioGraph('_A').root, 'lArmies')) {
                    const pid = val(row, 'iProvinceID');
                    map.set(pid, (map.get(pid) || 0) + val(row, 'iArmy'));
                  }
                  return ids.map(id => map.get(id) || 0);
                }""",
                setup["armyIds"],
            )
            self.assertEqual(armies_after, [2500, 2500, 2500])

            # 2b. 断言驻军数字标签与国家名标签共用碰撞表不重叠、不落入悬浮按钮组区域，且窄省不画数字
            label_check = events.evaluate(
                """() => new Promise(resolve => {
                  const canvas = document.querySelector('#studio-map-workspace canvas.mw-canvas');
                  const fab = document.querySelector('#studio-map-workspace .mw-fab-group');
                  const cRect = canvas.getBoundingClientRect();
                  const fRect = fab.getBoundingClientRect();
                  const fabBox = [
                    fRect.left - cRect.left,
                    fRect.top - cRect.top,
                    fRect.right - cRect.left,
                    fRect.bottom - cRect.top,
                  ];
                  const drawn = [];
                  const origFillText = CanvasRenderingContext2D.prototype.fillText;
                  CanvasRenderingContext2D.prototype.fillText = function(text, x, y, ...rest) {
                    if (this.canvas === canvas) {
                      const w = this.measureText(String(text)).width;
                      const m = /(\\d+)px/.exec(this.font);
                      const h = m ? Number(m[1]) : 11;
                      drawn.push({
                        text: String(text),
                        x1: x - w * 0.5,
                        y1: y - h * 0.5,
                        x2: x + w * 0.5,
                        y2: y + h * 0.5,
                      });
                    }
                    return origFillText.call(this, text, x, y, ...rest);
                  };
                  window.dispatchEvent(new Event('resize'));
                  requestAnimationFrame(() => requestAnimationFrame(() => {
                    CanvasRenderingContext2D.prototype.fillText = origFillText;
                    const overlaps = (a, b) => a.x1 < b.x2 && a.x2 > b.x1 && a.y1 < b.y2 && a.y2 > b.y1;
                    let pairOverlap = false;
                    for (let i = 0; i < drawn.length; i++) {
                      for (let j = i + 1; j < drawn.length; j++) {
                        if (overlaps(drawn[i], drawn[j])) pairOverlap = true;
                      }
                    }
                    const fabOverlap = drawn.some(d => d.x1 < fabBox[2] && d.x2 > fabBox[0] && d.y1 < fabBox[3] && d.y2 > fabBox[1]);
                    resolve({ count: drawn.length, pairOverlap, fabOverlap, texts: drawn.map(d => d.text) });
                  }));
                })"""
            )
            self.assertGreater(label_check["count"], 0)
            self.assertFalse(label_check["pairOverlap"], f"labels overlapped: {label_check['texts']}")
            self.assertFalse(label_check["fabOverlap"], f"label overlapped fab: {label_check['texts']}")

            # 缩小到省份屏幕宽度 < 数字宽度时，不绘制数字标签
            ws.locator(".mw-fab-zoom-out").tap()
            ws.locator(".mw-fab-zoom-out").tap()
            narrow_check = events.evaluate(
                """() => new Promise(resolve => {
                  const canvas = document.querySelector('#studio-map-workspace canvas.mw-canvas');
                  const drawn = [];
                  const origFillText = CanvasRenderingContext2D.prototype.fillText;
                  CanvasRenderingContext2D.prototype.fillText = function(text, x, y, ...rest) {
                    if (this.canvas === canvas) drawn.push(String(text));
                    return origFillText.call(this, text, x, y, ...rest);
                  };
                  window.dispatchEvent(new Event('resize'));
                  requestAnimationFrame(() => requestAnimationFrame(() => {
                    CanvasRenderingContext2D.prototype.fillText = origFillText;
                    resolve(drawn);
                  }));
                })"""
            )
            self.assertNotIn("2500", narrow_check)
            ws.locator(".mw-fab-fit").tap()

            # 吸管取值：把画笔改成 100，再吸取 (0,0) 应恢复为 2500
            ws.get_by_label("驻军画笔数量", exact=True).fill("100")
            ws.locator('button[data-tool="eyedropper"]').tap()
            self._tap_cell(events, 0, 0)
            self.assertEqual(ws.get_by_label("驻军画笔数量", exact=True).input_value(), "2500")

            # 收起面板时参数缩成一行摘要，点击摘要可展开面板
            ws.locator(".mw-panel-toggle").tap()
            summary = ws.locator(".mw-brush-summary")
            expect(summary).to_be_visible()
            expect(summary).to_contain_text("2500")
            summary.tap()
            expect(summary).to_be_hidden()

            # 撤销驻军一笔 -> 恢复原值
            ws.locator(".mw-undo").tap()
            armies_undo = events.evaluate(
                """(ids) => {
                  const map = new Map();
                  for (const row of of(studioGraph('_A').root, 'lArmies')) {
                    const pid = val(row, 'iProvinceID');
                    map.set(pid, (map.get(pid) || 0) + val(row, 'iArmy'));
                  }
                  return ids.map(id => map.get(id) || 0);
                }""",
                setup["armyIds"],
            )
            self.assertEqual(armies_undo, setup["armyBefore"])

            # 3. 补给中心：放置等级 2 范围 2 后 studioProvinceHubLevels 读到等级 2，拆除后消失
            layer_sel.select_option("hubs")
            ws.locator('button[data-tool="paint"]').tap()
            ws.get_by_label("补给中心等级", exact=True).select_option("2")
            ws.get_by_label("补给中心范围", exact=True).select_option("2")
            self._tap_cell(events, 0, 1)

            hub_after = events.evaluate(
                """(id) => {
                  const w = studioProvinceWorld();
                  const map = get(w.main, 'supplyHubs');
                  const rows = map ? mapEntries(map) : new Map();
                  const railDoc = studioDoc('_RAIL.json');
                  const h = studioProvinceHubLevels(w, rows, railDoc ? studioProvinceRail(railDoc.bytes) : null);
                  return { level: h.level(id), range: h.range(id) };
                }""",
                setup["hubId"],
            )
            self.assertEqual(hub_after["level"], 2)
            self.assertEqual(hub_after["range"], 2)

            # 拆除补给中心（统一“擦”按钮）
            ws.locator('button[data-tool="erase"]').tap()
            self._tap_cell(events, 0, 1)
            hub_removed = events.evaluate(
                """(id) => {
                  const w = studioProvinceWorld();
                  const map = get(w.main, 'supplyHubs');
                  const rows = map ? mapEntries(map) : new Map();
                  const railDoc = studioDoc('_RAIL.json');
                  const h = studioProvinceHubLevels(w, rows, railDoc ? studioProvinceRail(railDoc.bytes) : null);
                  return h.level(id);
                }""",
                setup["hubId"],
            )
            self.assertEqual(hub_removed, 0)

            # 4. 资源笔：设为 42，划过 (1,1)-(2,1)，studioProvinceResourceAmounts 读到 42；吸管取到 42
            layer_sel.select_option("resources")
            ws.locator('button[data-tool="paint"]').tap()
            ws.get_by_label("资源画笔数量", exact=True).fill("42")
            self._drag_cells(events, [(1, 1), (2, 1)])

            res_after = events.evaluate(
                """(ids) => {
                  const reader = studioProvinceResourceAmounts(studioGraph('').root, 0);
                  return ids.map(id => reader(id).value);
                }""",
                setup["resIds"],
            )
            self.assertEqual(res_after, [42, 42])

            ws.get_by_label("资源画笔数量", exact=True).fill("5")
            ws.locator('button[data-tool="eyedropper"]').tap()
            self._tap_cell(events, 1, 1)
            self.assertEqual(ws.get_by_label("资源画笔数量", exact=True).input_value(), "42")

            # 5. 荒地笔：划过 (3,1)-(4,1) 及首都 (3,0) 与海 (4,0)，studioProvinceClosed 含两陆省且首都和海被跳过
            layer_sel.select_option("waste")
            ws.locator('button[data-tool="paint"]').tap()
            self._drag_cells(events, [(3, 1), (4, 1), (3, 0), (4, 0)])

            closed_check = events.evaluate(
                """({wasteIds, capId, seaId}) => {
                  const closed = studioProvinceClosed();
                  return {
                    hasLands: wasteIds.every(id => closed.has(id)),
                    hasCap: closed.has(capId),
                    hasSea: closed.has(seaId),
                  };
                }""",
                {"wasteIds": setup["wasteIds"], "capId": setup["capId"], "seaId": setup["seaId"]},
            )
            self.assertTrue(closed_check["hasLands"])
            self.assertFalse(closed_check["hasCap"])
            self.assertFalse(closed_check["hasSea"])

            # 6. 开局数值：单省“仅改此省”写入后 studioProvinceStatsDocument 读到
            layer_sel.select_option("stats")
            ws.locator('button[data-tool="view"]').tap()
            self._tap_cell(events, 5, 1)
            ws.get_by_label("此省开局数值", exact=True).fill("777")
            ws.locator(".mw-layer-province-sec").get_by_role("button", name="仅改此省", exact=True).tap()
            stats_val = events.evaluate(
                """(id) => studioProvinceStatsDocument(studioProvinceWorld().owners.length).provinces[id]?.economy""",
                setup["statsId"],
            )
            self.assertEqual(stats_val, 777)

            self.assertEqual(errors, [])
            browser.close()


if __name__ == "__main__":
    unittest.main()
