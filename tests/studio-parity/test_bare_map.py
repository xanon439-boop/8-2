#!/usr/bin/env python3
"""Verify a four-volume Earth ZIP and a game APK with the same assets/map/Earth files.

Run with AOC2_EARTH_FIXTURE=/path/to/four-volumes AOC2_EARTH_TARGET_APK=/path/to/game.apk.
The fixture folder also contains combined.zip, produced with `zip -s 0 Earth.zip --out combined.zip`.
"""
import functools
import hashlib
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
from threading import Thread
import tempfile
import unittest
from zipfile import ZipFile

from playwright.sync_api import sync_playwright

from test_global_install import INSTALL, TOOLS, fixture_html


EDIT = 'map/Earth/army_boxes/1000'
REMOVE = 'map/Earth/army_boxes/1001'
CREATE = 'map/Earth/army_boxes/1822'
SCENARIO = 'map/Earth/scenarios/kaissreich/kaissreich'


def sha(data):
    return hashlib.sha256(data).hexdigest()


def file_sha(path):
    with path.open('rb') as source:
        return hashlib.file_digest(source, 'sha256').hexdigest()


class BareMapTests(unittest.TestCase):
    @unittest.skipUnless(os.environ.get('AOC2_EARTH_FIXTURE') and os.environ.get('AOC2_EARTH_TARGET_APK'),
                         'supply original Earth four-volume files/combined.zip and a compatible game APK')
    def test_real_split_map_and_apk_round_trip(self):
        input_dir = Path(os.environ['AOC2_EARTH_FIXTURE']).resolve()
        target = Path(os.environ['AOC2_EARTH_TARGET_APK']).resolve()
        volumes = [input_dir / name for name in ('Earth.z01', 'Earth.z02', 'Earth.z03', 'Earth.zip')]
        originals = volumes + [input_dir / 'combined.zip', target]
        before = {file: file_sha(file) for file in originals}
        with tempfile.TemporaryDirectory() as temp, sync_playwright() as playwright:
            root = Path(temp)
            for file in volumes + [input_dir / 'combined.zip']:
                (root / file.name).symlink_to(file)
            (root / 'game.apk').symlink_to(target)
            adapter = (TOOLS / 'global_map.js').read_text().split('function globalMapHas(')[0]
            helper = """
              async function fixtureFetch(name) {
                const r=await fetch(name); if(!r.ok) throw Error('fixture '+name+' '+r.status);
                return new File([await r.blob()],name);
              }
              function fixtureDownload(blob,name) {
                const a=document.createElement('a'); a.href=URL.createObjectURL(blob);a.download=name;a.click();
              }
            """
            (root / 'test.html').write_text(fixture_html() + '<script>' + adapter + helper + '</script>', encoding='utf-8')
            service = ThreadingHTTPServer(('127.0.0.1', 0), functools.partial(SimpleHTTPRequestHandler, directory=root))
            server = Thread(target=service.serve_forever, daemon=True)
            server.start()
            try:
                browser = playwright.chromium.launch(executable_path=os.environ.get('CHROMIUM','/usr/bin/chromium'),
                                                     args=['--no-sandbox'], headless=True)
                page = browser.new_page(accept_downloads=True)
                page.set_default_timeout(120_000)
                page.on('dialog', lambda dialog: dialog.accept())
                page.goto(f'http://127.0.0.1:{service.server_port}/test.html')
                loaded = page.evaluate("""async ({edit,remove,create,scenario})=>{
                  const parts=await Promise.all(['Earth.z03','Earth.zip','Earth.z01','Earth.z02'].map(fixtureFetch));
                  const missing=await studioZip.open(parts.slice(0,2)).then(()=>false,()=>true);
                  await globalLoad(parts);
                  const first=parts[2], entry=studioGlobal.archive.entries.get(globalArchiveName(edit));
                  if(entry.offset>=first.size)throw Error('bad first-volume fixture');
                  const corrupted=new File([first.slice(0,entry.offset),new Uint8Array([0]),first.slice(entry.offset+1)],first.name);
                  const badLocal=await studioZip.open([parts[0],parts[1],corrupted,parts[3]])
                      .then(()=>false,error=>error.message.includes('本地文件头不匹配'));
                  const source=globalMapSources().find(x=>x.path==='map/Earth/data/Earth_6596.dat');
                  const solid=globalFiles('map/Earth/data/provinces/').filter(n=>/\\/\\d+$/.test(n)).length;
                  const starts=globalArchiveName(source.root+'/scenarios/');
                  const snapshots=[...studioGlobal.archive.entries.keys()].filter(name=>name.startsWith(starts)).length;
                  const denied=async path=>globalWriteMany(new Map([[path,new Uint8Array([1])]])).then(()=>false,()=>true);
                  const excluded=await denied(scenario)&&await denied('game/flags/custom.png')&&await denied('map/Other/config.json');
                  const old=await globalRead(edit), alternate=await globalRead(remove);
                  if(!old||!alternate||await globalRead(create))throw Error('unexpected positions baseline');
                  await globalWriteMany(new Map([[edit,alternate],[remove,null],[create,old]]));
                  return {source,solid,snapshots,missing,badLocal,excluded,size:studioGlobal.archive.entries.size,
                          from:globalArchiveName(scenario),visible:globalFiles().includes(scenario),name:studioGlobal.name};
                }""", {'edit': EDIT, 'remove': REMOVE, 'create': CREATE, 'scenario': SCENARIO})
                self.assertEqual(loaded, {
                    'source': {'root': 'map/Earth', 'tag': 'Earth_6596', 'path': 'map/Earth/data/Earth_6596.dat'},
                    'size': 40805, 'solid': 6596, 'snapshots': 38, 'missing': True, 'badLocal': True, 'excluded': True,
                    'from': SCENARIO.removeprefix('map/'), 'visible': False, 'name': 'Earth.zip',
                })
                page.reload()
                self.assertEqual(page.evaluate("""async () => {
                  await globalReady(); return [studioGlobal.archive.split,studioGlobal.bareMap,studioGlobal.edits.size];
                }"""), [True, 'Earth', 3])

                def download(expression, result, name):
                    with page.expect_download() as waiting:
                        page.evaluate(expression, name)
                    waiting.value.save_as(result)

                loose = root / 'rebuilt.zip'
                patch = root / 'earth-delta.zip'
                download('async name=>fixtureDownload(await globalRebuild(),name)', loose, loose.name)
                download('async name=>fixtureDownload(await globalPatch(),name)', patch, patch.name)
                with ZipFile(patch) as archive:
                    config = json.loads(archive.read('global-assets.json'))
                    self.assertEqual({row['path'] for row in config['files']}, {EDIT, CREATE, REMOVE})
                    self.assertEqual(set(archive.namelist()) - {name for name in archive.namelist() if name.endswith('/')},
                                     {'global-assets.json', 'assets/' + EDIT, 'assets/' + CREATE})
                with ZipFile(input_dir / 'combined.zip') as original:
                    expected = {item.filename: (item.CRC, item.file_size) for item in original.infolist()}
                    expected[EDIT[4:]] = expected.pop(REMOVE[4:])
                    expected[CREATE[4:]] = (original.getinfo(EDIT[4:]).CRC, original.getinfo(EDIT[4:]).file_size)
                with ZipFile(loose) as archive:
                    self.assertEqual({item.filename: (item.CRC, item.file_size) for item in archive.infolist()}, expected)
                    self.assertIsNone(archive.testzip())
                self.assertTrue(page.evaluate("""async () => {
                  const separate=globalIndex(await studioZip.open(await fixtureFetch('combined.zip')));
                  return !separate.archive.split&&separate.bareMap==='Earth'&&separate.visible.has('map/Earth/config.json');
                }"""))
                self.assertEqual(page.evaluate("""async () => {
                  await globalLoad(await fixtureFetch('game.apk'));
                  const file=await fixtureFetch('earth-delta.zip');
                  const first=await globalApplyPatch(file),second=await globalApplyPatch(file);
                  return [first,second,studioGlobal.apk,studioGlobal.bareMap,studioGlobal.edits.size];
                }"""), [True, False, True, None, 3])
                rebuilt_apk = root / 'rebuilt.apk'
                download('async name=>fixtureDownload(await globalRebuild(),name)', rebuilt_apk, rebuilt_apk.name)
                with ZipFile(target) as stock, ZipFile(rebuilt_apk) as archive:
                    self.assertEqual(archive.read('classes.dex'), stock.read('classes.dex'))
                    self.assertEqual(archive.read('assets/' + SCENARIO), stock.read('assets/' + SCENARIO))
                    self.assertEqual(archive.read('assets/' + EDIT), stock.read('assets/' + REMOVE))
                    self.assertNotIn('assets/' + REMOVE, archive.namelist())
                    self.assertEqual(archive.read('assets/' + CREATE), stock.read('assets/' + EDIT))
                    rows = {row['path']: row for row in json.loads(archive.read(INSTALL))['files']}
                    self.assertEqual(rows[EDIT]['after'], sha(stock.read('assets/' + REMOVE)))
                    self.assertEqual(rows[CREATE]['before'], None)
                    self.assertEqual(rows[REMOVE]['after'], None)
                    self.assertIsNone(archive.testzip())
                browser.close()
            finally:
                service.shutdown()
                service.server_close()
                server.join()
        self.assertEqual(before, {file: file_sha(file) for file in originals})


if __name__ == '__main__':
    unittest.main()
