"""用发布 APK 的实际内嵌页面与同源 IndexedDB 核对 W01–W05。"""
import os
from functools import partial
from hashlib import sha256
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from tempfile import TemporaryDirectory
from threading import Thread
from zipfile import ZipFile

from playwright.sync_api import expect, sync_playwright

ROOT = Path(__file__).resolve().parents[3]
OLD = ROOT / 'release/studio-1.23/KR-Studio-1.23.apk'
NEW = Path(os.getenv('STUDIO_APK', ROOT / 'release/studio-1.24/KR-Studio-1.24.apk'))
KR = Path(os.getenv('STUDIO_KR', ROOT / 'release/v399s9c/kaissreich.zip'))
EDIT = "n=>studioSaveMany(studioProvinceStatsEdit([3876],'population',n,'set',6596))"
READ = """async()=>{const {data}=await draftStoredProject(activeProject.id);
    const doc=data.docs.find(([k,v])=>v.name.endsWith('_PROVINCES.json'))[1];
    return JSON.parse(new TextDecoder().decode(doc.bytes)).provinces[3876].population}"""
MAP = "()=>document.querySelector('#studio-map-workspace .mw-empty')?.hidden && geometry.size===6596"


class Handler(SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass


def launch(context, errors, url):
    page = context.new_page()
    page.on('pageerror', lambda error: errors.append(str(error)))
    page.set_default_timeout(120000)
    page.goto(url)
    page.wait_for_function('()=>ready&&!busy')
    return page, page.frames[2]


def play(port):
    errors = []
    url = 'http://127.0.0.1:' + str(port)
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
        context = browser.new_context(viewport={'width': 950, 'height': 520})
        page, frame = launch(context, errors, url+'/old.html')
        page.locator('#open').set_input_files(KR)
        page.wait_for_function("()=>!!activeProject&&!busy&&tab==='events'")
        first = page.evaluate('activeProject.id')
        assert frame.evaluate(EDIT, 101001)
        assert page.evaluate('flushDraft()')
        page.close()
        page, frame = launch(context, errors, url+'/new.html')
        assert page.evaluate('activeProject.id') == first
        assert page.evaluate(READ) == 101001
        print('PASS 1.23 -> 1.24 同源草稿恢复，活动项目与人口 101001 保留')

        def select_province(owner):
            frame.wait_for_function(MAP)
            assert frame.evaluate("""()=>{mwActiveInstance.selectProvince(1,true);
                return studioProvinceWorld().owners[1]}""") == owner
            expect(frame.locator('.mw-panel')).to_contain_text(' #' + str(owner))

        page.locator('#creator-map').click()
        select_province(17)
        frame.evaluate('()=>{window.oldMap=mwActiveInstance}')
        change = frame.get_by_role('button', name='改为当前国家', exact=True)
        change.click()
        assert frame.evaluate('studioProvinceWorld().owners[1]') == 1
        page.locator('#creator-projects').click()
        page.locator('dialog[open] input[aria-label="打开剧本 ZIP"]').set_input_files(KR)
        page.wait_for_function("a=>activeProject.id!==a&&!busy&&tab==='events'", arg=first)
        second = page.evaluate('activeProject.id')
        select_province(17)
        assert frame.evaluate('window.oldMap!==mwActiveInstance')
        for _ in range(3):
            page.locator('#creator-map').click()
        assert page.evaluate("tab==='events'&&!frames.events.hidden")
        select_province(17)
        assert change.is_enabled()
        frame.locator('.mw-country-select').first.select_option('2')
        change.click()
        assert page.evaluate('flushDraft()')
        assert frame.evaluate("""async()=>{const data=(await parent.draftStoredProject(projectHost.projects.current().id)).data;
            const doc=data.docs.find(([k,d])=>d.name.endsWith('_PD'))[1];
            return val(of(Wire.parse(new Uint8Array(doc.bytes)).root,'lProvinceOwners')[1],'value')}""") == 2
        for project, owner in [(first, 1), (second, 2)]:
            assert page.evaluate('id=>workbench.projects.activate(id)', project)
            assert not frame.evaluate('projectAPI.isMapWorkspaceOpen()')
            page.locator('#creator-map').click()
            select_province(owner)
        print('PASS W01 同标签分项目 A=1，B=17→2，往返恢复，连续三次点地图可用')

        def back():
            assert page.evaluate('dismissEditorLayer()')

        def button(title):
            return frame.locator('dialog[open].studio-parity').get_by_role('button', name=title, exact=True)

        def confirm(accept):
            modal = frame.locator('dialog.studio-confirm[open]')
            expect(modal).to_be_visible()
            modal.get_by_role('button', name='放弃修改' if accept else '继续编辑', exact=True).click()
            expect(modal).to_have_count(0)

        page.evaluate("creatorOpenSection('国家开局')")
        money = frame.locator('input[aria-label^="国家起始资金"]:visible').first
        money.fill('987654')
        frame.get_by_label('出生人口省份 ID', exact=True).fill('930')
        frame.locator('input[aria-label^="该省出生人口倍率"]').fill('36')
        button('应用该省倍率').click()
        assert frame.evaluate('studioProvinceStatsDocument(6596).provinces[930].populationScale') == 36
        back()
        confirm(False)
        assert money.input_value() == '987654'
        button('应用此国开局修改').click()
        back()
        expect(frame.locator('dialog[open]')).to_have_count(0)
        page.evaluate("creatorOpenSection('国家开局')")
        assert money.input_value() == '987654'
        print('PASS W04 仅应用省份倍率后保留资金提示，分别提交后可直接返回')
        for label, new, restored in [('撤销上次修改','876543','0'), ('重做','765432','987654')]:
            money.fill(new)
            stack = '()=>[studioHistory.length,studioRedoHistory.length]'
            before = frame.evaluate(stack)
            button(label).click()
            confirm(False)
            assert frame.evaluate(stack) == before and money.input_value() == new
            button(label).click()
            confirm(True)
            assert money.input_value() == restored
            assert frame.evaluate(stack) != before
        back()
        print('PASS W05 撤销和重做的取消均保留输入与栈，确认后各执行一次')

        assert frame.evaluate("""async id=>{
            studioSaveMany(studioProvinceStatsEdit([3876],'population',202002,'set',6596));
            return parent.workbench.projects.remove(id);
        }""", first)
        assert page.evaluate(READ) == 202002
        assert frame.evaluate(EDIT, 303003)
        assert not page.evaluate("open(new File(['invalid'],'invalid.zip'))")
        assert page.evaluate(READ) == 303003
        print('PASS W02 编辑后同一轮删除非活动项目、导入损坏 ZIP，分别保存 202002、303003')

        assert frame.evaluate(EDIT, 404004)
        results = page.evaluate("""async()=>{
          let count=0;
          window.ScenarioDocuments={leaveReady(){count++}};
          const attempt=open(new File(['abc'],'bad.zip'));
          await Promise.resolve();
          const during=busy, a=saveAndLeave(), b=saveAndLeave();
          const [ok,left,again]=await Promise.all([attempt,a,b]);
          delete window.ScenarioDocuments;
          return [during,ok,left,again,count,busy]
        }""")
        assert results == [True, False, True, True, 1, False], results
        assert page.evaluate(READ) == 404004
        page.close()
        page, frame = launch(context, errors, url+'/new.html')
        assert page.evaluate(READ) == 404004 and page.evaluate('activeProject.id') == second
        assert frame.evaluate(EDIT, 505005)
        assert page.evaluate("""async()=>{
            let count=0;
            window.ScenarioDocuments={leaveReady(){count++}};
            db.close();
            return [await saveAndLeave(), count, hasVolatileEdits()]
        }""") == [False, 0, True]
        assert not errors, errors
        print('PASS W03 忙时退出等到落盘，重复请求只回调一次，重开保留 404004，拒写不放行')
        browser.close()


if __name__ == '__main__':
    print('Studio', NEW.name, sha256(NEW.read_bytes()).hexdigest())
    with TemporaryDirectory() as directory:
        for name, apk in [('old', OLD), ('new', NEW)]:
            with ZipFile(apk) as archive:
                Path(directory, name+'.html').write_bytes(archive.read('assets/studio.html'))
        with ThreadingHTTPServer(('127.0.0.1', 0), partial(Handler, directory=directory)) as server:
            Thread(target=server.serve_forever, daemon=True).start()
            try:
                play(server.server_port)
            finally:
                server.shutdown()
