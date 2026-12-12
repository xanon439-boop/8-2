"""取两个签名 APK 内的实际页面，在隔离的浏览器会话中验证旧项目完整导出与重开。"""
import os
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from tempfile import TemporaryDirectory
from threading import Thread
from zipfile import ZipFile, ZIP_DEFLATED

from playwright.sync_api import expect, sync_playwright


ROOT = Path(__file__).resolve().parents[3]
OLD = ROOT / 'release/studio-1.22/KR-Studio-1.22.apk'
NEW = Path(os.getenv('STUDIO_APK', ROOT / 'release/studio-1.23/KR-Studio-1.23.apk'))


def transfer(work, port):
    source = work / 'kr.zip'
    with ZipFile(source, 'w', ZIP_DEFLATED) as archive:
        for file in sorted((ROOT / 'assets/map/Earth/scenarios/kaissreich').rglob('*')):
            if file.is_file():
                archive.write(file, file.relative_to(ROOT))

    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
        errors = []

        def load(version, archive):
            page = browser.new_page(viewport={'width': 950, 'height': 520}, accept_downloads=True)
            page.set_default_timeout(80000)
            page.on('pageerror', lambda error: errors.append(str(error)))
            page.goto(f'http://127.0.0.1:{port}/test{version}.html')
            expect(page.locator('#draft')).to_contain_text('草稿', timeout=50000)
            page.locator('#open').set_input_files(archive)
            expect(page.locator('#project')).to_contain_text('kaissreich', timeout=80000)
            return page, page.frames[2]

        page, frame = load(0, source)
        frame.evaluate("""()=>studioSaveMany(studioProvinceStatsEdit([3876],'population',123456,'set',6596))""")
        page.locator('#export').click()
        page.locator('dialog[open]').get_by_role('button', name='给他人继续制作', exact=True).click()
        confirm = page.get_by_role('button', name='继续导出完整剧本', exact=True)
        if confirm.count():
            confirm.click()
        link = frame.get_by_role('link', name='下载 kaissreich_完整剧本.zip', exact=True)
        with page.expect_download(timeout=120000) as exported:
            link.click()
        target = work / 'kaissreich_完整剧本.zip'
        exported.value.save_as(target)
        print('PASS 1.22 export', target.stat().st_size)
        page.close()

        page, frame = load(1, target)
        assert frame.evaluate('()=>studioProvinceStatsDocument(6596).provinces[3876].population') == 123456
        print('PASS 1.23 retains 1.22 authored total 123456')
        assert frame.evaluate("""()=>{
            const prior=studioDoc('_Zetvl').bytes;
            studioSaveMany(studioProvinceStatsEdit([1,930],'populationScale',0,'set',6596));
            return prior===studioDoc('_Zetvl').bytes;
        }""")
        assert frame.evaluate("""()=>{
            studioSaveMany(studioProvinceCores([3876],'set',58,'Occupy',35));
            return of(of(studioGraph('_Zetvl').root,'provinceCores')[3876],'lCoreType')[1].name.s;
        }""") == 'Occupy'
        assert not errors, errors
        print('PASS independent scale, synchronized core and no page errors')
        browser.close()


if __name__ == '__main__':
    with TemporaryDirectory() as directory:
        folder = Path(directory)
        for index, apk in enumerate([OLD, NEW]):
            with ZipFile(apk) as archive:
                (folder / f'test{index}.html').write_bytes(archive.read('assets/studio.html'))
        with ThreadingHTTPServer(('127.0.0.1', 0), partial(SimpleHTTPRequestHandler, directory=folder)) as server:
            Thread(target=server.serve_forever, daemon=True).start()
            try:
                transfer(folder, server.server_port)
            finally:
                server.shutdown()
