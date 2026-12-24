import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import re
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler
from test_studio118 import collect_undersized_controls


SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"


class MapWorkspaceTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix="studio-map-ws-")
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
        """Return viewport (clientX, clientY) of grid cell (col, row) on the map canvas."""
        return frame.evaluate(
            """({col, row}) => {
              const canvas = document.querySelector('#studio-map-workspace canvas.mw-canvas');
              const rect = canvas.getBoundingClientRect();
              // 6x6 grid covers [0, 600] x [0, 600], centered at (300, 300), fit scale = min(w,h)/600 * 0.96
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

    def test_map_workspace_full_flow(self):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(has_touch=True, is_mobile=True, viewport={"width": 844, "height": 390})
            page.set_default_timeout(20000)
            errors = []
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(self.url)

            home = page.locator("#creator-start")
            expect(home.get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible(timeout=30000)

            # 1. 未打开剧本时点顶栏“地图” -> 提示“请先打开剧本”并给出打开快捷按钮，关闭后留在首页
            page.locator("#creator-map").tap()
            expect(page.locator("#draft")).to_contain_text("请先打开剧本")
            empty_map = page.locator("dialog.creator-dialog[open]")
            expect(empty_map.get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible()
            empty_map.get_by_role("button", name="关闭", exact=True).tap()
            expect(home).to_be_visible()

            # 打开测试剧本
            page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(SCENARIO))
            expect(page.locator("#project")).to_have_text("kaissreich", timeout=45000)
            expect(home).to_be_hidden()

            events = page.frames[2]

            # 2. 无轮廓时进入工作台 -> 显示“关联版图包”和按省号编辑退路
            page.locator("#creator-map").tap()
            ws = events.locator("#studio-map-workspace")
            expect(ws).to_be_visible()
            expect(ws.locator(".mw-empty")).to_be_visible()
            expect(ws.get_by_text("关联版图包", exact=True)).to_be_visible()
            fallback_input = ws.get_by_label("按省号编辑", exact=True)
            expect(fallback_input).to_be_visible()
            fallback_input.fill("20")
            ws.get_by_role("button", name="打开省份", exact=True).tap()
            expect(ws.locator(".mw-panel-title")).to_contain_text("#20")
            # 点返回关闭工作台
            ws.locator(".mw-back").tap()
            expect(ws).to_have_count(0)

            # 3. 构造 6x6 合成网格 geometry（含陆地、海、荒地、首都与别国省）
            setup = events.evaluate(
                """() => {
                  const world = studioProvinceWorld();
                  const caps = new Set(world.capitals.filter(id => id >= 0));
                  const wastes = studioProvinceClosed();
                  // 找两个有效国家：targetCiv (如 79) 和 otherCiv (如 103)
                  const targetCiv = 79;
                  const otherCiv = 103;
                  // 找一个真实首都（非 targetCiv 的首都更好）
                  let capId = world.capitals[otherCiv - 1];
                  if (capId < 0) capId = world.capitals.find(id => id >= 0);
                  const capOwner = world.owners[capId];

                  // 找一个属于 otherCiv 且非首都、非荒地的陆地省（用于吸管）
                  let otherProv = -1;
                  for (let id = 0; id < world.owners.length; id++) {
                    if (world.owners[id] === otherCiv && !caps.has(id) && !wastes.has(id)) {
                      otherProv = id;
                      break;
                    }
                  }

                  // 找 34 个中立（owner === 0）、非首都、非荒地的省作为网格其余格
                  const neutrals = [];
                  for (let id = 0; id < world.owners.length && neutrals.length < 34; id++) {
                    if (world.owners[id] === 0 && !caps.has(id) && !wastes.has(id) && id !== capId && id !== otherProv) {
                      neutrals.push(id);
                    }
                  }

                  // 6x6 布局 (row 0..5, col 0..5):
                  // Row 0: [land0, land1, land2, sea0, cap, otherProv]  -> 涂色测试拖过 col 0..4 (3 陆 + 1 海 + 1 首都)
                  // Row 1: [land,  land,  land,  land, land, land]     -> 填充上半区（连通中立陆地）
                  // Row 2: [sea,   sea,   sea,   sea,  sea,  sea]      -> 海峡隔断上下两区
                  // Row 3: [land,  land,  waste, land, land, land]     -> 填充下半区（被海隔开，不应被填充）
                  // Row 4..5: [land ...]
                  const grid = [];
                  let ni = 0;
                  const nextNeutral = () => neutrals[ni++];
                  const geo = new Map();
                  let wasteId = -1;
                  const seaIds = [];
                  const topFillIds = [];
                  const bottomLandIds = [];

                  for (let r = 0; r < 6; r++) {
                    const rowIds = [];
                    for (let c = 0; c < 6; c++) {
                      let id, sea = false;
                      if (r === 0 && c === 4) {
                        id = capId;
                      } else if (r === 0 && c === 5) {
                        id = otherProv;
                      } else {
                        id = nextNeutral();
                        if ((r === 0 && c === 3) || r === 2) {
                          sea = true;
                          seaIds.push(id);
                        } else if (r === 3 && c === 2) {
                          wasteId = id;
                        }
                      }
                      const x0 = c * 100, y0 = r * 100;
                      geo.set(id, {
                        id,
                        sea,
                        minX: x0, minY: y0, maxX: x0 + 100, maxY: y0 + 100,
                        points: [[x0, y0], [x0 + 100, y0], [x0 + 100, y0 + 100], [x0, y0 + 100]],
                      });
                      rowIds.push(id);
                      if (r === 1) topFillIds.push(id);
                      if (r >= 3 && !sea && id !== wasteId) bottomLandIds.push(id);
                    }
                    grid.push(rowIds);
                  }
                  if (wasteId >= 0) {
                    const w = studioProvinceWasteland([wasteId], 'set');
                    if (w.size) studioSaveMany(w);
                  }
                  geometry = geo;
                  return {
                    targetCiv,
                    otherCiv,
                    capId,
                    capOwner,
                    otherProv,
                    wasteId,
                    grid,
                    paintLands: [grid[0][0], grid[0][1], grid[0][2]],
                    paintSea: grid[0][3],
                    topFillIds,
                    bottomLandIds,
                  };
                }"""
            )

            # 进入工作台
            page.locator("#creator-map").tap()
            expect(ws).to_be_visible()
            expect(ws.locator(".mw-toolbar")).to_be_visible()
            expect(ws.locator("canvas.mw-canvas")).to_be_visible()
            expect(ws.locator(".mw-panel")).to_be_visible()

            # 等待填充邻接计算完成
            fill_btn = ws.locator('button[data-tool="fill"]')
            expect(fill_btn).to_have_text("填充", timeout=10000)
            expect(fill_btn).to_be_enabled()

            # 844x390 截图保存到临时目录（不入库）
            shot_path = self.work / "map_workspace_844x390.png"
            page.screenshot(path=str(shot_path))
            self.assertTrue(shot_path.exists() and shot_path.stat().st_size > 0)

            # 断言所有可见控件高度 >= 44 且无横向溢出
            self.assertEqual(collect_undersized_controls(page), [])
            self.assertEqual(collect_undersized_controls(events), [])
            self.assertLessEqual(page.evaluate("document.documentElement.scrollWidth"), 844)
            self.assertLessEqual(events.evaluate("document.documentElement.scrollWidth"), 844)

            # W5b 新增：回退配色下相邻编号两国颜色不同且与海色不同
            palette = events.evaluate(
                """() => ({
                  sea: mwFill({ sea: true }, 0, new Map(), false),
                  neutral: mwFill({ sea: false }, 0, new Map(), false),
                  waste: mwFill({ sea: false }, 0, new Map(), true),
                  c1: mwFill({ sea: false }, 1, new Map(), false),
                  c2: mwFill({ sea: false }, 2, new Map(), false),
                  c3: mwFill({ sea: false }, 3, new Map(), false),
                })"""
            )
            self.assertEqual(palette["sea"], "#a9cbe0")
            self.assertEqual(palette["neutral"], "#e6e1d3")
            self.assertEqual(palette["waste"], "#cfc8b8")
            self.assertNotEqual(palette["c1"], palette["c2"])
            self.assertNotEqual(palette["c2"], palette["c3"])
            self.assertNotEqual(palette["c1"], palette["sea"])
            self.assertNotEqual(palette["c2"], palette["sea"])

            # W5b 新增：844x390 下顶栏按钮与悬浮按钮均可见且 >=44px
            fab_sizes = events.evaluate(
                """() => Array.from(document.querySelectorAll('#studio-map-workspace .mw-fab')).map(b => {
                  const r = b.getBoundingClientRect();
                  return { text: b.textContent, w: r.width, h: r.height };
                })"""
            )
            self.assertEqual(len(fab_sizes), 4)
            for item in fab_sizes:
                self.assertGreaterEqual(item["w"], 44)
                self.assertGreaterEqual(item["h"], 44)

            # 选择当前国家为 targetCiv
            ws.locator("select.mw-country-select").select_option(str(setup["targetCiv"]))

            # 4. 涂色：拖动经过 3 个陆地省 (0,0)-(2,0)、1 个海省 (3,0)、1 个首都 (4,0)
            ws.locator('button[data-tool="paint"]').tap()
            p0 = self._cell_center(events, 0, 0)
            p1 = self._cell_center(events, 1, 0)
            p2 = self._cell_center(events, 2, 0)
            p3 = self._cell_center(events, 3, 0)
            p4 = self._cell_center(events, 4, 0)
            self._dispatch_pointer(events, "pointerdown", p0["x"], p0["y"])
            self._dispatch_pointer(events, "pointermove", p1["x"], p1["y"])
            self._dispatch_pointer(events, "pointermove", p2["x"], p2["y"])
            self._dispatch_pointer(events, "pointermove", p3["x"], p3["y"])
            self._dispatch_pointer(events, "pointermove", p4["x"], p4["y"])
            self._dispatch_pointer(events, "pointerup", p4["x"], p4["y"])

            owners_after_paint = events.evaluate("studioProvinceWorld().owners")
            for pid in setup["paintLands"]:
                self.assertEqual(owners_after_paint[pid], setup["targetCiv"])
            self.assertEqual(owners_after_paint[setup["paintSea"]], 0)
            self.assertEqual(owners_after_paint[setup["capId"]], setup["capOwner"])

            # 撤销一笔 -> 全部恢复
            ws.locator(".mw-undo").tap()
            owners_after_undo = events.evaluate("studioProvinceWorld().owners")
            for pid in setup["paintLands"]:
                self.assertEqual(owners_after_undo[pid], 0)

            # 重做 -> 再次一致
            ws.locator(".mw-redo").tap()
            owners_after_redo = events.evaluate("studioProvinceWorld().owners")
            for pid in setup["paintLands"]:
                self.assertEqual(owners_after_redo[pid], setup["targetCiv"])

            # 5. 填充：点 row=1, col=0（中立陆地），整行 6 格应全部变为 targetCiv；
            #    row=2 是海隔断，所以 row>=3 不变；capId 不变；整次一笔可撤销。
            fill_btn.tap()
            pf = self._cell_center(events, 0, 1)
            self._dispatch_pointer(events, "pointerdown", pf["x"], pf["y"])
            self._dispatch_pointer(events, "pointerup", pf["x"], pf["y"])

            owners_after_fill = events.evaluate("studioProvinceWorld().owners")
            for pid in setup["topFillIds"]:
                self.assertEqual(owners_after_fill[pid], setup["targetCiv"])
            for pid in setup["bottomLandIds"]:
                self.assertEqual(owners_after_fill[pid], 0)
            self.assertEqual(owners_after_fill[setup["capId"]], setup["capOwner"])

            # 撤销填充 -> topFillIds 全部恢复为 0
            ws.locator(".mw-undo").tap()
            owners_undo_fill = events.evaluate("studioProvinceWorld().owners")
            for pid in setup["topFillIds"]:
                self.assertEqual(owners_undo_fill[pid], 0)

            # 6. 吸管：点别国省 (col=5, row=0) 后当前国家切换为 otherCiv，工具自动切回涂色
            ws.locator('button[data-tool="eyedropper"]').tap()
            pe = self._cell_center(events, 5, 0)
            self._dispatch_pointer(events, "pointerdown", pe["x"], pe["y"])
            self._dispatch_pointer(events, "pointerup", pe["x"], pe["y"])

            expect(ws.locator("select.mw-country-select")).to_have_value(str(setup["otherCiv"]))
            expect(ws.locator('button[data-tool="paint"]')).to_have_attribute("aria-pressed", "true")

            # W5b 新增：切换当前国家后视图中心靠近其首都 (col=4, row=0 -> 450, 50)
            view_after_focus = events.evaluate("projectAPI.getMapWorkspaceView()")
            self.assertIsNotNone(view_after_focus)
            self.assertAlmostEqual(view_after_focus["viewX"], 450, delta=5)
            self.assertAlmostEqual(view_after_focus["viewY"], 50, delta=5)
            self.assertGreater(view_after_focus["zoom"], 1.0)

            # W5b 新增：悬浮“＋”使缩放变大，“全图”恢复到全图视图
            ws.locator(".mw-fab-zoom-in").tap()
            view_after_zoom_in = events.evaluate("projectAPI.getMapWorkspaceView()")
            self.assertGreater(view_after_zoom_in["zoom"], view_after_focus["zoom"])

            ws.locator(".mw-fab-fit").tap()
            view_after_fit = events.evaluate("projectAPI.getMapWorkspaceView()")
            self.assertAlmostEqual(view_after_fit["zoom"], 1.0, delta=0.01)
            self.assertAlmostEqual(view_after_fit["viewX"], 300, delta=5)
            self.assertAlmostEqual(view_after_fit["viewY"], 300, delta=5)

            # 7. 右侧面板：查看模式点击已涂成 targetCiv 的省 (col=0, row=0)
            ws.locator('button[data-tool="view"]').tap()
            self._dispatch_pointer(events, "pointerdown", p0["x"], p0["y"])
            self._dispatch_pointer(events, "pointerup", p0["x"], p0["y"])

            p0_id = setup["paintLands"][0]
            expect(ws.locator(".mw-panel-title")).to_contain_text(f"#{p0_id}")
            expect(ws.locator(".mw-panel-title")).to_have_text(re.compile(rf"^(?:.+|省份) #{p0_id}$"))
            expect(ws.locator(".mw-panel")).to_contain_text(f"#{setup['targetCiv']}")

            # 设为该国首都 -> 生效并可撤销
            ws.get_by_role("button", name="设为该国首都", exact=True).tap()
            self.assertEqual(events.evaluate("studioProvinceWorld().capitals")[setup["targetCiv"] - 1], p0_id)
            expect(ws.locator(".mw-panel")).to_contain_text("的首都")
            ws.locator(".mw-undo").tap()
            self.assertNotEqual(events.evaluate("studioProvinceWorld().capitals")[setup["targetCiv"] - 1], p0_id)

            # 加当前国家核心（此时当前国家是 otherCiv）-> 生效并可撤销
            ws.get_by_role("button", name="加当前国家核心", exact=True).tap()
            has_core = events.evaluate(
                """({id, civ}) => {
                  const row = of(studioGraph('_C').root, 'lProvinces').find(r => val(r, 'iProvinceID') === id);
                  return !!row && of(row, 'lCores').some(c => val(c, 'iCivID') === civ);
                }""",
                {"id": p0_id, "civ": setup["otherCiv"]},
            )
            self.assertTrue(has_core)
            ws.locator(".mw-undo").tap()
            has_core_after_undo = events.evaluate(
                """({id, civ}) => {
                  const row = of(studioGraph('_C').root, 'lProvinces').find(r => val(r, 'iProvinceID') === id);
                  return !!row && of(row, 'lCores').some(c => val(c, 'iCivID') === civ);
                }""",
                {"id": p0_id, "civ": setup["otherCiv"]},
            )
            self.assertFalse(has_core_after_undo)

            # 8. 返回按钮回到原界面；再验证从 <dialog> 打开普通工作台也能完整覆盖视口且关闭后恢复焦点
            ws_cov = events.evaluate(
                """() => {
                  const ws = document.getElementById('studio-map-workspace');
                  const w = window.innerWidth, h = window.innerHeight;
                  return [[2, 2], [w - 2, 2], [2, h - 2], [w - 2, h - 2]].every(([x, y]) => {
                    const el = document.elementFromPoint(x, y);
                    return !!el && ws.contains(el);
                  });
                }"""
            )
            self.assertTrue(ws_cov)
            ws.locator(".mw-back").tap()
            expect(ws).to_have_count(0)

            page.locator("#events").tap()
            events.evaluate(
                """() => {
                  const d = document.createElement('dialog');
                  d.id = 'test-event-dlg';
                  const b = document.createElement('button');
                  b.id = 'test-open-ws-btn';
                  b.textContent = '打开地图';
                  b.addEventListener('click', () => projectAPI.openMapWorkspace());
                  d.append(b);
                  document.body.append(d);
                  d.showModal();
                  b.focus();
                }"""
            )
            events.locator("#test-open-ws-btn").tap()
            expect(ws).to_be_visible()
            modal_cov = events.evaluate(
                """() => {
                  const ws = document.getElementById('studio-map-workspace');
                  const w = window.innerWidth, h = window.innerHeight;
                  return {
                    isDialog: ws.tagName === 'DIALOG' && ws.open,
                    corners: [[2, 2], [w - 2, 2], [2, h - 2], [w - 2, h - 2]].every(([x, y]) => {
                      const el = document.elementFromPoint(x, y);
                      return !!el && ws.contains(el);
                    }),
                  };
                }"""
            )
            self.assertTrue(modal_cov["isDialog"])
            self.assertTrue(modal_cov["corners"])
            ws.locator(".mw-back").tap()
            expect(ws).to_have_count(0)
            self.assertEqual(events.evaluate("document.activeElement?.id"), "test-open-ws-btn")
            events.evaluate("() => { const d = document.getElementById('test-event-dlg'); d?.close(); d?.remove(); }")

            self.assertEqual(errors, [])
            browser.close()


if __name__ == "__main__":
    unittest.main()
