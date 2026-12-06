import functools
from http.server import ThreadingHTTPServer
import os
from pathlib import Path
import re
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


BUILD = ROOT / "tools/studio-parity/build.py"
SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"


class MapNamesTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix="studio-map-names-")
        self.addCleanup(self.directory.cleanup)
        self.work = Path(self.directory.name)

    def serve(self, root):
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=root))
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        return f"http://127.0.0.1:{server.server_port}/studio.html"

    def test_synthetic_province_and_country_name_priorities(self):
        out_html = self.work / "studio.html"
        subprocess.run(["python3", "-B", str(BUILD), "--output", str(out_html)], check=True)
        url = self.serve(self.work)
        errors = []

        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(viewport={"width": 844, "height": 390})
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(url)
            page.wait_for_function("ready")
            frame = page.frames[2]

            # 1. 验证五级省名优先级
            prov_res = frame.evaluate(
                """() => {
                  const world = { tags: ['GER_保', 'NFA_家'], capitals: [10, 11], owners: [] };
                  const capitalByProvince = new Map([[10, 1], [11, 2], [20, 1]]);
                  const provinceCities = new Map([[10, '柏林'], [12, '汉堡']]);
                  const provinceNames = [];
                  provinceNames[10] = 'Table10';
                  provinceNames[11] = 'Table11';
                  provinceNames[12] = 'Table12';
                  provinceNames[13] = 'Bering Strait';
                  const hostMap = new Map([[10, '宿主柏林']]);
                  const ctx = {
                    world,
                    capitalByProvince,
                    provinceCities,
                    provinceNames,
                    hostProvinceName: id => hostMap.get(id) || '',
                  };
                  return {
                    p1_host: mwProvinceDisplayName(10, ctx),
                    p2_city: mwProvinceDisplayName(12, ctx),
                    p3_cap_zh: mwProvinceDisplayName(20, ctx),
                    p3_cap_base: mwProvinceDisplayName(11, ctx),
                    p4_table: mwProvinceDisplayName(13, ctx),
                    p5_fallback: mwProvinceDisplayName(14, ctx),
                  };
                }"""
            )
            self.assertEqual(prov_res["p1_host"], "宿主柏林 #10")
            self.assertEqual(prov_res["p2_city"], "汉堡 #12")
            self.assertEqual(prov_res["p3_cap_zh"], "德国首都 #20")
            self.assertEqual(prov_res["p3_cap_base"], "NFA首都 #11")
            self.assertEqual(prov_res["p4_table"], "Bering Strait #13")
            self.assertEqual(prov_res["p5_fallback"], "省份 #14")

            # 2. 验证国家显示名四级优先级（含 Bundle 语言包、基础标签、名称字段、无名回退）
            civ_res = frame.evaluate(
                """() => {
                  const enc = new TextEncoder();
                  const origDocs = provinceProject.docs;
                  try {
                    const docs = new Map(origDocs);
                    docs.set('reference:game/languages/civilizations/Bundle.properties', {
                      name: 'game/languages/civilizations/Bundle.properties',
                      bytes: enc.encode('GER = 德意志帝国\\nGER_工 = 德意志联盟\\nNFA = 法兰西共和国\\nNFA_族 = 法兰西民族国\\n'),
                      readOnly: true,
                    });
                    docs.set('reference:game/civilizations_editor/CUS/CUS_NM', {
                      name: 'game/civilizations_editor/CUS/CUS_NM',
                      bytes: enc.encode('自定义国'),
                      readOnly: true,
                    });
                    provinceProject.docs = docs;
                    const world = {
                      tags: ['GER_工', 'NFA_家', 'NFA_族', 'FLD_保', 'CUS_威', 'XYZ_家'],
                      names: ['', '', '', '剧本国名', '', ''],
                      capitals: [],
                      owners: [],
                    };
                    return {
                      exact_map: mwCountryMapLabel(world, 1),
                      exact_disp: mwCountryDisplay(world, 1),
                      base_map: mwCountryMapLabel(world, 2),
                      base_disp: mwCountryDisplay(world, 2),
                      exact2_map: mwCountryMapLabel(world, 3),
                      field_map: mwCountryMapLabel(world, 4),
                      field_disp: mwCountryDisplay(world, 4),
                      custom_map: mwCountryMapLabel(world, 5),
                      custom_disp: mwCountryDisplay(world, 5),
                      fallback_map: mwCountryMapLabel(world, 6),
                      fallback_disp: mwCountryDisplay(world, 6),
                    };
                  } finally {
                    provinceProject.docs = origDocs;
                  }
                }"""
            )
            self.assertEqual(civ_res["exact_map"], "德意志联盟")
            self.assertEqual(civ_res["exact_disp"], "德意志联盟 · GER_工 #1")
            self.assertEqual(civ_res["base_map"], "法兰西共和国")
            self.assertEqual(civ_res["base_disp"], "法兰西共和国 · NFA_家 #2")
            self.assertEqual(civ_res["exact2_map"], "法兰西民族国")
            self.assertEqual(civ_res["field_map"], "剧本国名")
            self.assertEqual(civ_res["field_disp"], "剧本国名 · FLD_保 #4")
            self.assertEqual(civ_res["custom_map"], "自定义国")
            self.assertEqual(civ_res["custom_disp"], "自定义国 · CUS_威 #5")
            self.assertEqual(civ_res["fallback_map"], "XYZ")
            self.assertEqual(civ_res["fallback_disp"], "XYZ_家 #6")

            browser.close()
        self.assertEqual(errors, [])

    def test_real_kr_scenario_names_with_earth(self):
        earth_dir = os.environ.get("STUDIO_GLOBAL_EARTH")
        if not earth_dir:
            self.skipTest("需要设置 STUDIO_GLOBAL_EARTH（包含 combined.zip 的目录）")
        combined = Path(earth_dir) / "combined.zip"
        if not combined.is_file():
            self.skipTest(f"STUDIO_GLOBAL_EARTH 目录下缺少 combined.zip：{combined}")

        out_html = self.work / "studio.html"
        subprocess.run(["python3", "-B", str(BUILD), "--output", str(out_html)], check=True)
        url = self.serve(self.work)
        errors = []

        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(has_touch=True, is_mobile=True, viewport={"width": 844, "height": 390})
            page.set_default_timeout(60000)
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(url)
            expect(page.locator("#creator-start").get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible()

            page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(SCENARIO))
            expect(page.locator("#project")).to_have_text("kaissreich", timeout=60000)
            frame = page.frames[2]

            # 关联 Earth 版图包（含 province_names/names 与 cities/*.json）
            frame.evaluate(
                "() => { const i = document.createElement('input'); i.type = 'file'; i.id = 'names-in'; document.body.append(i); }"
            )
            frame.locator("#names-in").set_input_files(str(combined))
            bound = frame.evaluate(
                """async () => {
                  const f = document.getElementById('names-in').files[0];
                  await atlasBindProjectResource('map', [f]);
                  return {
                    geoSize: geometry.size,
                    namesLen: atlasProvinceNames.length,
                    citiesSize: atlasProvinceCities.size,
                  };
                }"""
            )
            self.assertEqual(bound["geoSize"], 6596)
            self.assertGreater(bound["namesLen"], 935)
            self.assertGreater(bound["citiesSize"], 100)

            page.locator("#creator-map").tap()
            ws = frame.locator("#studio-map-workspace")
            expect(ws).to_be_visible()

            # 1. 柏林所在省（GER 首都）面板标题含城市名“柏林”或“首都”
            ger_cap = frame.evaluate(
                """() => {
                  const w = studioProvinceWorld();
                  const idx = w.tags.findIndex(t => t.toUpperCase().startsWith('GER'));
                  return w.capitals[idx];
                }"""
            )
            frame.evaluate("id => mwActiveInstance.selectProvince(id, true)", ger_cap)
            berlin_title = ws.locator(".mw-panel-title").text_content()
            self.assertIn(f"#{ger_cap}", berlin_title)
            self.assertRegex(berlin_title, r"(柏林|首都)")

            # 2. province_names/names 中的海域省（#935 Bering Strait）
            frame.evaluate("() => mwActiveInstance.selectProvince(935, true)")
            expect(ws.locator(".mw-panel-title")).to_have_text("Bering Strait #935")

            # 3. 国家地图标签：GER 为中文“德国”；NFA_家/MAF_家 不是原始代码（剧本本身无中文名表，回退到基础标签 NFA/MAF）
            labels = frame.evaluate(
                """() => {
                  const list = mwActiveInstance.getCountryLabels();
                  const find = prefix => list.find(x => x.tag.startsWith(prefix)) || null;
                  const opts = Array.from(document.querySelector('#studio-map-workspace select.mw-country-select').options)
                    .map(o => o.textContent);
                  return {
                    ger: find('GER'),
                    nfa: find('NFA'),
                    maf: find('MAF'),
                    gerOpt: opts.find(t => t.includes('GER_保')) || '',
                    nfaOpt: opts.find(t => t.includes('NFA_家')) || '',
                  };
                }"""
            )
            self.assertIsNotNone(labels["ger"])
            self.assertEqual(labels["ger"]["label"], "德国")
            self.assertIn("德国 · GER_保", labels["gerOpt"])

            self.assertIsNotNone(labels["nfa"])
            self.assertNotEqual(labels["nfa"]["label"], labels["nfa"]["tag"])
            self.assertEqual(labels["nfa"]["label"], "NFA")
            self.assertNotIn("_", labels["nfa"]["label"])
            self.assertIn("NFA_家", labels["nfaOpt"])

            self.assertIsNotNone(labels["maf"])
            self.assertNotEqual(labels["maf"]["label"], labels["maf"]["tag"])
            self.assertEqual(labels["maf"]["label"], "MAF")
            self.assertNotIn("_", labels["maf"]["label"])

            browser.close()
        self.assertEqual(errors, [])


if __name__ == "__main__":
    unittest.main()
