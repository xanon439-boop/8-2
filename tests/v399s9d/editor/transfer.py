"""使用签名 APK 自带的页面检查 1.22 → 新版、完整导出、重开与校验清单。"""
import hashlib
import json
import os
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from zipfile import ZipFile, ZIP_DEFLATED

from playwright.sync_api import expect, sync_playwright

ROOT = Path(__file__).resolve().parents[3]
OLD = ROOT / 'release/studio-1.22/KR-Studio-1.22.apk'
NEW = Path(os.environ['STUDIO_APK'])
WORK = Path(os.environ['WORK'])
SCENARIO = Path('assets/map/Earth/scenarios/kaissreich')


def download(page, frame, target):
    page.locator('#export').click()
    page.locator('dialog[open]').get_by_role('button', name='给他人继续制作', exact=True).click()
    confirm = page.get_by_role('button', name='继续导出完整剧本', exact=True)
    if confirm.count():
        confirm.click()
    with page.expect_download(timeout=180000) as exported:
        frame.get_by_role('link', name='下载 kaissreich_完整剧本.zip', exact=True).click()
    exported.value.save_as(target)


def verify(target):
    with ZipFile(target) as archive:
        files = archive.namelist()
        name, = [key for key in files if key.endswith('_OWNER_RECOVERY.json')]
        base = name.rsplit('/', 1)[0] + '/'
        manifest = json.loads(archive.read(name))
        old = json.loads((ROOT / SCENARIO / 'kaissreich_OWNER_RECOVERY.json').read_bytes())
        for suffix, digest in manifest['donorSha256'].items():
            actual = archive.read(base + suffix)
            assert hashlib.sha256(actual).hexdigest() == digest, suffix
            old['donorSha256'][suffix] = digest
        assert manifest == old
        if 'studio-project.json' in files:
            handoff = json.loads(archive.read('studio-project.json'))
            assert handoff['files'][name] == hashlib.sha256(archive.read(name)).hexdigest()
        for key in files:
            if key.startswith(base) and not key.endswith('/'):
                path = WORK / SCENARIO / key[len(base):]
                if not path.resolve().is_relative_to(WORK / SCENARIO):
                    raise ValueError(key)
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(archive.read(key))
        print('PASS E04 donor digests', len(manifest['donorSha256']), 'unchanged policy and donor list')


def transfer(port):
    source = WORK / 'kr.zip'
    with ZipFile(source, 'w', ZIP_DEFLATED) as archive:
        for file in sorted((ROOT / SCENARIO).rglob('*')):
            if file.is_file():
                archive.write(file, file.relative_to(ROOT))

    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
        errors = []

        def load(version, archive):
            page = browser.new_page(viewport={'width': 950, 'height': 520}, accept_downloads=True)
            page.set_default_timeout(180000)
            page.on('pageerror', lambda error: errors.append(str(error)))
            page.goto(f'http://127.0.0.1:{port}/test{version}.html')
            expect(page.locator('#draft')).to_contain_text('草稿', timeout=50000)
            page.locator('#open').set_input_files(archive)
            expect(page.locator('#project')).to_contain_text('kaissreich', timeout=80000)
            return page, page.frames[2]

        page, frame = load(0, source)
        frame.evaluate("""()=>{
            const graph=studioGraph('_Zetvl');
            studioSettingsData.putProvince(graph,187,2.5);
            studioSaveMany(new Map([['_Zetvl',Wire.pack(graph.root)]]));
        }""")
        legacy = WORK / 'legacy.zip'
        download(page, frame, legacy)
        page.close()

        page, frame = load(1, legacy)
        result = frame.evaluate("""()=>{
            const main=studioDoc('').bytes, owners=studioDoc('_PD').bytes, scales=studioDoc('_Zetvl').bytes;
            const add=()=>{
                const g=studioGraph('');
                studioCountryAppend(g,of(g.root,'lCivsTags'),studioCountryRoot('_PD'),'ABC',-1);
            };
            let errors=[];
            for(const op of [add,()=>{
                const g=studioGraph('');
                studioCountryRemove(g,studioCountryRoot('_PD'),of(g.root,'lCivsTags')[1].s,2);
            }]) {
                try {op();} catch(error) { errors.push(error.message); }
            }
            if (main!==studioDoc('').bytes || owners!==studioDoc('_PD').bytes || scales!==studioDoc('_Zetvl').bytes)
                throw Error('拒绝操作时改变了原始数据');
            const g=studioGraph('_Zetvl');
            studioSettingsData.putCountryScale(g,187,null,186);
            studioSettingsData.putCountryScale(g,3,1.25,186);
            studioSaveMany(new Map([['_Zetvl',Wire.pack(g.root)]]));
            const kept=studioDoc('_Zetvl').bytes;
            add();
            return [errors, of(studioGraph('').root,'lCivsTags')[186].s, kept===studioDoc('_Zetvl').bytes];
        }""")
        assert len(result[0]) == 2 and '#187' in result[0][0], result
        # 实际 KR 另有脚本直接引用第二国。原有的删国约束也应在写入前拒绝。
        assert '脚本或事件引用受影响国家' in result[0][1], result
        assert result[1:] == ['ABC', True], result
        print('PASS E03 old key blocked before mutation, manual cleanup accepts append and preserves valid scales')
        page.close()

        page, frame = load(1, source)
        frame.evaluate("""()=>{
            studioSaveMany(studioProvinceCores([3876],'set',58,'Occupy',35));
            studioSaveMany(studioProvinceStatsEdit([3876],'populationScale',70,'set',6596));
        }""")
        target = WORK / 'edited.zip'
        download(page, frame, target)
        verify(target)
        page.close()
        page, frame = load(1, target)
        assert frame.evaluate("""()=>[
            studioProvinceStatsDocument(6596).provinces[3876].populationScale,
            of(of(studioGraph('_Zetvl').root,'provinceCores')[3876],'lCoreType')[1].name.s
        ]""") == [70, 'Occupy']
        assert not errors, errors
        print('PASS E04 reopen edited KR, scale 70 and Occupy')
        browser.close()


if __name__ == '__main__':
    for index, apk in enumerate([OLD, NEW]):
        with ZipFile(apk) as archive:
            (WORK / f'test{index}.html').write_bytes(archive.read('assets/studio.html'))
    with ThreadingHTTPServer(('127.0.0.1', 0), partial(SimpleHTTPRequestHandler, directory=WORK)) as server:
        Thread(target=server.serve_forever, daemon=True).start()
        try:
            transfer(server.server_port)
        finally:
            server.shutdown()
