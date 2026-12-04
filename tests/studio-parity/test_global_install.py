#!/usr/bin/env python3
"""Cross-check the real APK ZIP writer against startup's native manifest contract."""
import base64
import functools
import hashlib
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import io
import json
import os
from pathlib import Path
import re
from threading import Thread
import tempfile
import unittest
from zipfile import ZipFile, ZIP_DEFLATED

from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[2]
TOOLS = ROOT / "tools/studio-parity"
APK = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"
INSTALL = "assets/studio-global-install.json"
CIV = "game/civilizations_editor/civ/civ_NM"
CIV_MAIN = "game/civilizations_editor/civ/civ"
CIV_INDEX = "game/civilizations_editor/Age_of_Civilizations"
FLAG = "game/flags/civ.png"
LEADER = "game/leaders/civ"
CITY = "map/Earth/data/cities/123"
MAP_INDEX = "map/Age_of_Civilizations.json"


def package(files):
    buffer = io.BytesIO()
    with ZipFile(buffer, "w", ZIP_DEFLATED) as archive:
        for path, data in files.items():
            archive.writestr(path, data)
    return buffer.getvalue()


def digest(text):
    return hashlib.sha256(text.encode()).hexdigest()


def fixture_html():
    with ZipFile(APK) as archive:
        base = archive.read("assets/studio.html").decode()
    payload = re.search(r'<script id="page-events" type="application/octet-stream">([^<]+)</script>', base)
    if not payload:
        raise RuntimeError("missing workbench event layer")
    page = base64.b64decode(payload[1]).decode()
    start = page.index("<script>/*!") + len("<script>")
    end = page.index("const Wire=", start)
    return ('<!DOCTYPE html><meta charset="utf-8"><script>\n' + page[start:end] +
            "const studioEncoder=new TextEncoder(),studioDecoder=new TextDecoder();\n" +
            (TOOLS / "global_zip.js").read_text() + "\n" +
            (TOOLS / "global_workspace.js").read_text() + "</script>")


def map_bundle(data):
    with ZipFile(io.BytesIO(data)) as archive:
        return {key: archive.read(key) for key in archive.namelist() if not key.endswith("/")}


class GlobalInstallBridgeTests(unittest.TestCase):
    def test_browser_rebuild_install_manifest(self):
        original = {
            "AndroidManifest.xml": b"placeholder-manifest",
            "classes.dex": b"placeholder-dex",
            "META-INF/CERT.RSA": b"removed obsolete signature",
            "assets/" + CIV: b"initial civ",
            "assets/" + LEADER: b"old leader",
            "assets/" + CITY: b"initial city",
            "assets/" + MAP_INDEX: b"old map index",
            "assets/map/Earth/scenarios/custom/custom": b"never changed by global edits",
        }
        basenames = {CIV_INDEX: "civ;", CIV: "new civ", CIV_MAIN: "new civ data", FLAG: "new flag",
                     CITY: None, MAP_INDEX: "new map index"}
        with tempfile.TemporaryDirectory() as temp, sync_playwright() as playwright:
            root = Path(temp)
            (root / "test.html").write_text(fixture_html(), encoding="utf-8")
            service = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(SimpleHTTPRequestHandler, directory=root))
            source = Thread(target=service.serve_forever, daemon=True)
            source.start()
            try:
                browser = playwright.chromium.launch(executable_path=os.environ.get("CHROMIUM", "/usr/bin/chromium"),
                                                     args=["--no-sandbox"], headless=True)
                page = browser.new_page()
                page.goto(f"http://127.0.0.1:{service.server_port}/test.html")
                operation = """async ({raw,entries,apk})=>{
                    await globalReady();
                    const file=new File([new Uint8Array(raw)],apk?'game.apk':'game-assets.zip');
                    const loaded=globalIndex(await studioZip.open(file));
                    Object.assign(studioGlobal,loaded,{edits:new Map(),history:[]});
                    const writes=new Map(Object.entries(entries).map(([path,text])=>[path,text===null?null:new TextEncoder().encode(text)]));
                    await globalWriteMany(writes);
                    const result=await globalRebuild();
                    return [...new Uint8Array(await result.arrayBuffer())];
                }"""

                def rebuild(old, edits, apk=True):
                    return bytes(page.evaluate(operation, {"raw": list(old), "entries": edits, "apk": apk}))

                first = rebuild(package(original), basenames)
                result = map_bundle(first)
                rows = {row["path"]: row for row in json.loads(result[INSTALL])["files"]}
                self.assertEqual(set(rows), {CIV, CIV_MAIN, CIV_INDEX, FLAG, CITY})
                self.assertEqual(rows[CIV_INDEX], {"path": CIV_INDEX, "before": None, "after": digest("civ;")})
                self.assertEqual(rows[CIV], {"path": CIV, "before": digest("initial civ"), "after": digest("new civ")})
                self.assertEqual(rows[FLAG]["before"], None)
                self.assertEqual(rows[CITY]["after"], None)
                self.assertNotIn("assets/" + CITY, result)
                self.assertNotIn("META-INF/CERT.RSA", result)
                self.assertEqual(result["classes.dex"], original["classes.dex"])
                self.assertEqual(result["assets/" + MAP_INDEX], b"new map index")
                self.assertEqual(result["assets/map/Earth/scenarios/custom/custom"],
                                 original["assets/map/Earth/scenarios/custom/custom"])

                page.on("dialog", lambda dialog: dialog.accept())
                second = rebuild(first, {CIV: "current civ", FLAG: "current flag", LEADER: "new leader"})
                current = map_bundle(second)
                rows = {row["path"]: row for row in json.loads(current[INSTALL])["files"]}
                self.assertEqual(rows[CIV]["previous"], [digest("initial civ")])
                self.assertEqual(rows[CIV]["before"], digest("new civ"))
                self.assertEqual(rows[CIV]["after"], digest("current civ"))
                self.assertEqual(rows[FLAG]["previous"], [None])
                self.assertEqual(rows[CITY]["after"], None)
                self.assertEqual(current["assets/" + LEADER], b"new leader")

                bad = dict(current)
                bad["assets/" + CIV] = b"changed outside the supplied history"
                with self.assertRaisesRegex(Exception, "资源与安装清单不一致"):
                    rebuild(package(bad), {CIV: "edited"})
                raw = package({key: value for key, value in original.items() if key.startswith("assets/")})
                rebuilt_assets = map_bundle(rebuild(raw, {LEADER: "new leader"}, apk=False))
                self.assertNotIn(INSTALL, rebuilt_assets)
                self.assertEqual(rebuilt_assets["assets/" + LEADER], b"new leader")
                transfer = page.evaluate("""async ({raw,apk,leader})=>{
                    const use=async bytes=>{
                        const loaded=globalIndex(await studioZip.open(new File([new Uint8Array(bytes)],'input.zip')));
                        Object.assign(studioGlobal,loaded,{edits:new Map(),history:[]});
                    };
                    await use(raw);
                    await globalWriteMany(new Map([[leader,new TextEncoder().encode('new leader')]]));
                    const patch=await globalPatch();
                    await use(apk);
                    await globalApplyPatch(new File([patch],'update.zip'));
                    return [...new Uint8Array(await (await globalRebuild()).arrayBuffer())];
                }""", {"raw": list(raw), "apk": list(package(original)), "leader": LEADER})
                transferred = map_bundle(bytes(transfer))
                self.assertEqual(json.loads(transferred[INSTALL])["files"], [
                    {"path": LEADER, "before": digest("old leader"), "after": digest("new leader")}
                ])

                if os.environ.get("AOC2_GLOBAL_INSTALL_FIXTURES"):
                    delivery = Path(os.environ["AOC2_GLOBAL_INSTALL_FIXTURES"])
                    delivery.mkdir(parents=True, exist_ok=True)
                    (delivery / "first.apk").write_bytes(first)
                    (delivery / "second.apk").write_bytes(second)
                browser.close()
            finally:
                service.shutdown()
                service.server_close()
                source.join()


if __name__ == "__main__":
    unittest.main()
