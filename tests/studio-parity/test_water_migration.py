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


class WaterMigrationTest(unittest.TestCase):
    @unittest.skipUnless(os.environ.get("STUDIO_EARTH_GAME"), "Set STUDIO_EARTH_GAME to the author's Earth assets ZIP")
    def test_author_earth_migration_and_undo(self):
        original = Path(os.environ["STUDIO_EARTH_GAME"])
        with tempfile.TemporaryDirectory() as directory:
            studio = Path(directory) / "studio.html"
            subprocess.run(["python3", ROOT / "tools/studio-parity/build.py", "--output", studio], check=True)
            server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=directory))
            Thread(target=server.serve_forever, daemon=True).start()
            try:
                self.run_migration(server.server_port, original)
            finally:
                server.shutdown()
                server.server_close()

    def run_migration(self, port, original):
        with sync_playwright() as playwright:
            browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            page = browser.new_page(accept_downloads=True)
            page.goto(f"http://127.0.0.1:{port}/studio.html")
            page.wait_for_function("document.querySelectorAll('iframe').length===2 && /草稿/.test(document.querySelector('#draft').textContent)")
            page.locator("#events").click()
            event = page.frames[2]
            event.evaluate("""()=>{
                const file=document.createElement('input');file.type='file';file.id='earth-file';
                const panel=document.createElement('div');panel.id='earth-test';document.body.prepend(panel,file);
                const render=globalMapPanel;
                globalMapPanel=(node,model)=>{globalThis.editModel=model;render(node,model);};
            }""")
            event.locator("#earth-file").set_input_files(original)
            event.evaluate("""async()=>{
                await globalLoad(document.querySelector('#earth-file').files[0]);
                globalMap(document.querySelector('#earth-test'),'地图与省界');
            }""")
            panel = event.locator("#earth-test")
            panel.get_by_label("地图省份源", exact=True).select_option(label="map/Earth/data/Earth_6596.dat")
            panel.get_by_role("button", name="打开地图", exact=True).click()
            current = panel.get_by_label("当前省份编号", exact=True)
            expect(current).to_be_visible(timeout=300_000)
            current.fill("11")
            current.dispatch_event("change")
            panel.get_by_role("button", name="将所选设为水域", exact=True).click()
            preview = panel.get_by_role("button", name="预检剧本迁移", exact=True)
            save = panel.get_by_role("button", name="确认并保存陆海迁移", exact=True)
            expect(save).to_be_disabled()
            preview.click()
            expect(panel.locator("pre")).to_contain_text("需要指定陆地目的地", timeout=60_000)
            self.assertEqual(event.evaluate("studioGlobal.edits.size"), 0)
            panel.get_by_label("kaissreich · 省份迁移", exact=True).fill("11:2028")
            panel.get_by_text("确认拆分无法接通的铁路线并保留陆地段", exact=True).click()
            preview.click()
            expect(panel.locator("pre")).to_contain_text("预检通过，可以保存。", timeout=60_000)
            expect(panel.locator("pre")).to_contain_text("合并工业厂区")
            save.click()
            expect(panel.get_by_role("status")).to_contain_text("已保存到全局资源工作区", timeout=90_000)
            result = event.evaluate("""async()=>{
                const root='map/Earth/scenarios/kaissreich/kaissreich';
                const read=async suffix=>Wire.parse(await globalRead(root+suffix)).root;
                const main=await read(''),owners=await read('_PD'),cores=await read('_C');
                const getRail=async file=>studioProvinceRail(await file(root+'_RAIL.json'));
                const rail=await getRail(globalRead),oldRail=await getRail(globalOriginal);
                const layout=JSON.parse(globalMapText.decode(await globalRead('map/Earth/data/studio-map-layout.json')));
                const recovery=JSON.parse(globalMapText.decode(await globalRead(root+'_OWNER_RECOVERY.json')));
                const hashes=await Promise.all(Object.entries(recovery.donorSha256).map(async ([name,sum])=>{
                    const path=root.slice(0,-'kaissreich'.length)+name;
                    const entry=studioGlobal.archive.entries.get(globalArchiveName(path));
                    const data=studioGlobal.edits.get(path)?.bytes||await studioZip.read(studioGlobal.archive,entry);
                    return await globalDigest(data)===sum;
                }));
                const validate=await globalCheckMapExport().then(()=>true,()=>false);
                return [editModel.attributes(11).sea,val(of(owners,'lProvinceOwners')[11],'value'),
                    get(main,'depositsMapKey').s.split('|')[0],layout.previous,
                    of(cores,'lProvinces').some(row=>val(row,'iProvinceID')===11),
                    rail.rails.some(row=>row.path.includes(11)), oldRail.rails.some(row=>row.path.includes(11)),
                    recovery.targetLayout,hashes.every(Boolean),validate];
            }""")
            self.assertEqual(result, [True, 0, "Earth:6596:shape-76888bb7f250e40f", [], False, False, True,
                                      "Earth:6596:shape-76888bb7f250e40f", True, True])
            self.assertTrue(event.evaluate("""async()=>{
                const path='map/Earth/scenarios/kaissreich/kaissreich';
                await globalWriteMany(new Map([[path,await globalOriginal(path)]]),true);
                const blocked=await globalPatch().then(()=>false,error=>error.message.includes('地图签名未迁移'));
                return blocked&&await globalUndo();
            }"""))
            if folder := os.environ.get("STUDIO_EARTH_MIGRATION_ARTIFACTS"):
                folder = Path(folder)
                folder.mkdir(parents=True, exist_ok=True)
                with page.expect_download(timeout=300_000) as waiting:
                    event.evaluate("""async()=>{
                        const anchor=document.createElement('a');
                        anchor.href=URL.createObjectURL(await globalRebuild());
                        anchor.download='migrated-Earth.zip';anchor.click();
                    }""")
                waiting.value.save_as(folder / "migrated-Earth.zip")
            self.assertTrue(event.evaluate("""async()=>{
                return await globalUndo()&&studioGlobal.edits.size===0&&
                    !(await globalMapOpen(editModel.source)).attributes(11).sea;
            }"""))
            self.assertTrue(event.evaluate("""async()=>{
                const map=await globalMapOpen(editModel.source);
                const read=async tag=>Wire.parse(await globalRead('map/Earth/scenarios/'+tag+'/'+tag+'_PD')).root;
                const options={destinations:new Map([
                    ['1440',globalMapWaterChoices('3809:-1','1440',true)],
                    ['kaissreich',globalMapWaterChoices('3809:@FRA_工','kaissreich',true)],
                ]),closePorts:true};
                await map.commit(globalMapPlanWater(map,[3809],false),{water:options});
                return !map.attributes(3809).sea&&val(of(await read('1440'),'lProvinceOwners')[3809],'value')===0&&
                    val(of(await read('kaissreich'),'lProvinceOwners')[3809],'value')===79;
            }"""))
            browser.close()


if __name__ == "__main__":
    unittest.main()
