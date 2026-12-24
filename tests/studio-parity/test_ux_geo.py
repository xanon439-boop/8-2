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


class UxGeoTest(unittest.TestCase):
    def test_workspace_refreshes_after_builtin_bind(self):
        game = os.environ.get("STUDIO_EARTH_GAME")
        if not game or not Path(game).is_file():
            self.skipTest("需要设置 STUDIO_EARTH_GAME（combined.zip）")
        directory = tempfile.TemporaryDirectory(prefix="studio-ux-geo-")
        self.addCleanup(directory.cleanup)
        work = Path(directory.name)
        subprocess.run(
            ["python3", "-B", str(BUILD), "--earth-geometry", game, "--output", str(work / "studio.html")],
            check=True,
        )
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=work))
        Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        url = f"http://127.0.0.1:{server.server_port}/studio.html"
        errors = []
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(viewport={"width": 844, "height": 390})
            page.on("pageerror", lambda err: errors.append(str(err)))
            page.goto(url)
            page.wait_for_function("ready")
            page.locator("#open").set_input_files(SCENARIO)
            page.wait_for_function(
                "()=>[...document.querySelectorAll('iframe')].some(f=>f.contentDocument&&f.contentDocument.querySelector('.mw-root,.mw-empty'))",
                timeout=120_000,
            )
            frame = next(
                f for f in page.frames if f.locator(".mw-empty").count() > 0
            )
            expect(frame.locator(".mw-empty")).to_be_hidden(timeout=90_000)
            expect(frame.locator("canvas").first).to_be_visible(timeout=90_000)

            # 草稿保留后刷新页面，从缓存恢复几何，再手动打开工作台
            page.evaluate("flushDraft()")
            page.reload()
            page.wait_for_function("ready")
            page.evaluate("go('events');api('events').openMapWorkspace({})")
            frame = page.frames[2]
            frame.wait_for_selector(".mw-empty", state="attached", timeout=60_000)
            expect(frame.locator(".mw-empty")).to_be_hidden(timeout=90_000)
            expect(frame.locator("canvas").first).to_be_visible(timeout=90_000)
            browser.close()
        self.assertEqual(errors, [])


if __name__ == "__main__":
    unittest.main()
