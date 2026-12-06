import functools
from http.server import ThreadingHTTPServer
import os
from pathlib import Path
import subprocess
import tempfile
from threading import Thread
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


BUILD = ROOT / "tools/studio-parity/build.py"
SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"


class BuiltinEarthTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix="studio-builtin-earth-")
        self.addCleanup(self.directory.cleanup)
        self.work = Path(self.directory.name)

    def serve(self, root):
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=root))
        Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        return f"http://127.0.0.1:{server.server_port}/studio.html"

    def test_default_build_reproducible_without_builtin_earth(self):
        first = self.work / "plain-1.html"
        second = self.work / "plain-2.html"
        subprocess.run(["python3", "-B", str(BUILD), "--output", str(first)], check=True)
        subprocess.run(["python3", "-B", str(BUILD), "--output", str(second)], check=True)
        data = first.read_bytes()
        self.assertEqual(data, second.read_bytes())
        self.assertNotIn(b'id="studio-builtin-earth"', data)

        (self.work / "studio.html").write_bytes(data)
        url = self.serve(self.work)
        errors = []
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(viewport={"width": 844, "height": 390})
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(url)
            page.wait_for_function("ready")
            self.assertEqual(page.locator("#studio-builtin-earth").count(), 0)
            browser.close()
        self.assertEqual(errors, [])

    def test_builtin_earth_auto_bind_and_reload_cache(self):
        earth_dir = os.environ.get("STUDIO_GLOBAL_EARTH")
        if not earth_dir:
            self.skipTest("需要设置 STUDIO_GLOBAL_EARTH（包含 combined.zip 的目录）")
        combined = Path(earth_dir) / "combined.zip"
        if not combined.is_file():
            self.skipTest(f"STUDIO_GLOBAL_EARTH 目录下缺少 combined.zip：{combined}")

        first = self.work / "studio.html"
        second = self.work / "studio-repeat.html"
        subprocess.run(
            ["python3", "-B", str(BUILD), "--earth-geometry", str(combined), "--output", str(first)],
            check=True,
        )
        subprocess.run(
            ["python3", "-B", str(BUILD), "--earth-geometry", str(earth_dir), "--output", str(second)],
            check=True,
        )
        self.assertEqual(first.read_bytes(), second.read_bytes())

        url = self.serve(self.work)
        errors = []
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(viewport={"width": 844, "height": 390})
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(url)
            page.wait_for_function("ready")

            node = page.locator("#studio-builtin-earth")
            self.assertEqual(node.count(), 1)
            self.assertEqual(node.get_attribute("data-map"), "Earth")
            self.assertEqual(node.get_attribute("data-provinces"), "6596")
            self.assertRegex(node.get_attribute("data-sha256") or "", r"^[0-9a-f]{64}$")

            previous = page.evaluate("workbench.projects.current()?.id || null")
            page.locator("#open").set_input_files(SCENARIO)
            page.wait_for_function(
                """previous=>workbench.projects.current()?.persisted&&!busy&&
                workbench.projects.current().id!==previous&&!document.querySelector('#open').files.length""",
                arg=previous,
                timeout=120_000,
            )

            expect(page.locator("#draft")).to_have_text("已使用内置 Earth 地图", timeout=180_000)
            frame = page.frames[2]
            self.assertEqual(frame.evaluate("geometry.size"), 6596)
            self.assertEqual(frame.evaluate("mwProvinceDisplayName(935)"), "Bering Strait #935")

            page.evaluate("go('events');api('events').atlasOpen()")
            panel = frame.locator("dialog[data-section='省份与地图'][open]")
            expect(panel.locator("[data-atlas-builtin='map']")).to_contain_text("内置 Earth 6596 地图")
            expect(panel.locator("[data-atlas-builtin='map']")).to_contain_text("使用中")
            expect(panel.get_by_role("button", name="使用内置地图", exact=True)).to_be_disabled()
            expect(panel.get_by_role("button", name="地图点选 / 涂选", exact=True)).to_be_enabled()
            panel.get_by_role("button", name="关闭", exact=True).click()

            page.evaluate("flushDraft()")
            page.reload()
            page.wait_for_function("ready")
            frame = page.frames[2]
            frame.wait_for_function("() => geometry.size === 6596", timeout=60_000)
            self.assertEqual(frame.evaluate("geometry.size"), 6596)
            self.assertEqual(frame.evaluate("mwProvinceDisplayName(935)"), "Bering Strait #935")

            page.evaluate("go('events');api('events').atlasOpen()")
            panel = frame.locator("dialog[data-section='省份与地图'][open]")
            expect(panel.locator("[data-atlas-builtin='map']")).to_contain_text("使用中")
            expect(panel.get_by_role("button", name="地图点选 / 涂选", exact=True)).to_be_enabled()
            browser.close()
        self.assertEqual(errors, [])


if __name__ == "__main__":
    unittest.main()
