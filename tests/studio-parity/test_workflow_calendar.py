import functools
from http.server import ThreadingHTTPServer
from io import BytesIO
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import threading
import unittest
from zipfile import ZIP_DEFLATED, ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


sys.path.insert(0, str(ROOT / 'scripts'))
from check_kr_scenario import items, serial_data


SOURCE = ROOT / 'assets/map/Earth/scenarios/kaissreich'
EXTRA = b'"authorExtension": {"large": 900719925474099312345, "array": ["}],", 7]}'
ATTACHMENT = b'author\x00attachment\r\n'


def archive(tag, year=1440, keep_routes=True):
    output = BytesIO()
    with ZipFile(output, 'w', ZIP_DEFLATED) as target:
        for path in sorted(SOURCE.rglob('*')):
            if not path.is_file():
                continue
            local = path.relative_to(SOURCE).as_posix().replace('kaissreich', tag)
            data = path.read_bytes()
            if not keep_routes and local.endswith('_FOCUSES.json'):
                data = b'{"trees":{"any":[]}}'
            if not keep_routes and local.endswith('_RULES.json'):
                rules = json.loads(data)
                for mission in rules.get('missions', {}).values():
                    mission.pop('onDueNative', None)
                data = json.dumps(rules, ensure_ascii=False).encode()
            if local.endswith('_INFO.json'):
                info = json.loads(data)
                row = info['Data_Scenario_Info'][0]
                row.update(Year=year, Month=11, Day=11)
                if year is None:
                    del row['Year']
                info['Data_Scenario_Info'].append({'otherRow': '保留'})
                text = json.dumps(info, ensure_ascii=False, indent=2)
                data = text.replace('"Age": 8', EXTRA.decode() + ', "Age": 8').encode()
            target.writestr(f'{tag}/{local}', data)
        target.writestr(f'{tag}/author/draft.dat', ATTACHMENT)
    return output.getvalue()


def submit(page, data, tag):
    page.get_by_label('打开剧本 ZIP', exact=True).set_input_files({
        'name': tag + '.zip', 'mimeType': 'application/zip', 'buffer': data,
    })
    expect(page.locator('#project')).to_contain_text(tag, timeout=30000)
    expect(page.locator('#open')).to_have_value('')


def read_download(frame, link):
    expect(link).to_be_visible(timeout=30000)
    with frame.page.expect_download() as pending:
        link.click()
    return pending.value.path().read_bytes()


class WorkflowCalendar(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.work = tempfile.TemporaryDirectory(prefix='studio-calendar-')
        cls.addClassCleanup(cls.work.cleanup)
        root = Path(cls.work.name)
        output = root / 'studio.html'
        subprocess.run(['python3', '-B', str(ROOT / 'tools/studio-parity/build.py'),
                        '--output', str(output)], check=True)
        cls.server = ThreadingHTTPServer(('127.0.0.1', 0), functools.partial(ServerHandler, directory=root))
        cls.addClassCleanup(cls.server.server_close)
        worker = threading.Thread(target=cls.server.serve_forever, daemon=True)
        worker.start()
        cls.addClassCleanup(worker.join)
        cls.addClassCleanup(cls.server.shutdown)
        cls.url = f'http://127.0.0.1:{cls.server.server_port}/studio.html'

    def setUp(self):
        self.playwright = sync_playwright().start()
        self.addCleanup(self.playwright.stop)
        self.browser = self.playwright.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
        self.addCleanup(self.browser.close)
        self.page = self.browser.new_page(accept_downloads=True, viewport={'width': 1280, 'height': 900})
        self.page.set_default_timeout(12000)
        self.errors = []
        self.page.on('pageerror', lambda error: self.errors.append(str(error)))
        self.page.on('dialog', lambda dialog: dialog.accept())
        self.page.goto(self.url)
        self.page.wait_for_function("!document.querySelector('#draft').textContent.includes('正在打开')")

    def settings(self):
        self.page.locator('#full-editor').click()
        return self.page.frames[2].locator('dialog.studio-parity[open]')

    def set_date(self, **fields):
        editor = self.settings()
        for name, value in fields.items():
            editor.get_by_label(name, exact=True).fill(str(value))
        editor.get_by_role('button', name='应用剧本设置', exact=True).click()
        expect(editor.get_by_text('已应用剧本设置', exact=True)).to_be_visible()
        editor.evaluate('node => node.close()')

    def check_default(self, opening):
        self.page.locator('#events').click()
        event = self.page.frames[2]
        event.locator('#new').click()
        expect(event.get_by_label('开始日期', exact=True)).to_have_value(opening)
        event.get_by_role('button', name='试跑这条事件链', exact=True).click()
        dialog = event.locator('dialog[open]').last
        for label in ('试跑开始日期', '剧本开局日期（回合基准）'):
            expect(dialog.get_by_label(label, exact=True)).to_have_value(opening)
        dialog.evaluate('node => node.close()')
        return event

    def test_open_switch_restore_manual_and_edited_calendar(self):
        self.assertEqual(self.page.evaluate('workbench.calendar.origin'), '')
        submit(self.page, archive('calendar_1440'), 'calendar_1440')
        event = self.check_default('1440-11-11')
        for field, value in [('开始日期', '1440-11-12'), ('截止日期', '1440-11-12')]:
            date = event.get_by_label(field, exact=True)
            date.fill(value)
            date.dispatch_event('change')
        expect(event.get_by_text('首次核对回合为 1440-11-14，仍需满足真实战局条件。')).to_be_visible()
        self.assertNotIn('截止 1440-11-12 前没有回合落点', event.evaluate('JSON.stringify(examine())'))
        event.get_by_role('button', name='试跑这条事件链', exact=True).click()
        trial = event.locator('dialog[open]').last
        trial.get_by_label('试跑国家标签', exact=True).fill('GER')
        trial.get_by_role('button', name='开始 / 重新试跑', exact=True).click()
        expect(trial.get_by_text('本回合核对该事件的日期资格，仍需满足真实战局条件。')).to_be_visible()
        expect(trial.get_by_text('1440-11-14 · GER · 新剧本事件', exact=True)).to_be_visible()
        trial.evaluate('node => node.close()')
        self.assertEqual(self.page.evaluate("""() => {
          const cal=workbench.calendar, day=cal.day;
          const start='1440-10-10', oneDay='1440-10-11', upcoming=cal.tick(day(start),day(oneDay));
          return [cal.fmt(upcoming),cal.nativeWindowIntersects(oneDay,oneDay,day(start),upcoming),
                  cal.nativeWindowIntersects(oneDay,oneDay,upcoming,upcoming+3),
                  cal.nativeWindowNote('1440-10-11','1440-10-09',start),
                  cal.nativeWindowNote('1440-10-09','1440-10-09',start),
                  cal.windowNote(oneDay,oneDay,start).includes('没有回合落点'),
                  cal.nativeWindowNote('','',start)];
        }"""), ['1440-10-13', True, False, '开始日期晚于截止日期',
                   '截止日期 1440-10-09 早于剧本开局 1440-10-10', True, ''])

        self.page.locator('#focus').click()
        focus = self.page.frames[1]
        focus.locator('#tree').select_option('ger')
        focus.get_by_role('button', name='新建国策', exact=True).click()
        modal = focus.locator('dialog[open]').last
        modal.get_by_label('名称', exact=True).fill('日历试验国策')
        modal.get_by_role('button', name='创建', exact=True).click()
        focus.get_by_role('button', name='关联事件', exact=True).click()
        expect(modal.get_by_label('最早触发日期', exact=True)).to_have_value('1440-11-11')
        modal.evaluate('node => node.close()')

        self.set_date(年份=1450, 月份=12, 日期=22)
        self.assertEqual(self.page.evaluate('workbench.calendar.origin'), '1450-12-22')
        editor = self.settings()
        editor.get_by_role('button', name='撤销上次修改', exact=True).click()
        expect(editor.get_by_text('已撤销', exact=True)).to_be_visible()
        editor.evaluate('node => node.close()')
        self.assertEqual(self.page.evaluate('workbench.calendar.origin'), '1440-11-11')
        self.set_date(**{'纪元 ID': 9})
        self.assertEqual(self.page.evaluate('workbench.calendar.origin'), '1440-11-11')

        event.get_by_role('button', name='校准回合日期', exact=True).click()
        calibration = self.page.locator('dialog[open]').last
        calibration.locator('input[type=date]').fill('1452-02-02')
        calibration.get_by_role('button', name='应用', exact=True).click()
        self.set_date(年份=1461)
        self.assertEqual(self.page.evaluate('workbench.calendar.origin'), '1452-02-02')
        self.assertEqual(self.page.evaluate('workbench.calendar.scenarioOrigin'), '1461-11-11')
        self.page.evaluate('window.flushDraft()')
        self.page.reload()
        self.page.wait_for_function("workbench.calendar.origin === '1452-02-02'")
        expect(self.page.locator('#project')).to_contain_text('calendar_1440')
        event = self.check_default('1452-02-02')
        event.get_by_role('button', name='校准回合日期', exact=True).click()
        self.page.get_by_role('button', name='使用剧本开局日期', exact=True).click()
        self.check_default('1461-11-11')
        submit(self.page, archive('calendar_bce', -20), 'calendar_bce')
        self.check_default('')
        submit(self.page, archive('calendar_missing', None), 'calendar_missing')
        self.check_default('')
        self.assertFalse(self.errors, self.errors)

    def export_complete(self):
        editor = self.settings()
        editor.get_by_text('剧本规则文件', exact=True).first.click()
        editor.get_by_role('button', name='导出完整剧本 ZIP', exact=True).evaluate('button => button.click()')
        review = self.page.locator('dialog[data-creator-checks=full][open]')
        if review.is_visible():
            review.get_by_role('button', name='继续导出完整剧本', exact=True).click()
        event = self.page.frames[2]
        link = event.get_by_role('link', name='下载 kaissreich_完整剧本.zip', exact=True)
        data = read_download(event, link)
        for dialog in reversed(event.locator('dialog[open]').all()):
            dialog.evaluate('node => node.close()')
        return data

    def check_archive(self, data, source_info, count, prefix='', unchanged=False):
        base = prefix + 'kaissreich/'
        with ZipFile(BytesIO(data)) as result:
            metadata = result.read(base + 'kaissreich_INFO.json')
            events = serial_data(result.read(base + 'events/kaissreich_E')).fields
            self.assertEqual(events['iEventsSize'], count)
            self.assertEqual(len(items(events['lEvents'])), count)
            self.assertEqual(json.loads(metadata)['Data_Scenario_Info'][0]['iEventSize'], count)
            initial = json.loads(source_info)['Data_Scenario_Info'][0]['iEventSize']
            self.assertEqual(metadata, source_info.replace(f'"iEventSize": {initial}'.encode(),
                                                          f'"iEventSize": {count}'.encode()))
            if not prefix:
                self.assertEqual(result.read(base + 'author/draft.dat'), ATTACHMENT)
                if unchanged:
                    self.assertEqual(result.read(base + 'events/kaissreich_E'),
                                     (SOURCE / 'events/kaissreich_E').read_bytes())

    def test_complete_and_change_zips_use_final_native_event_counts(self):
        baseline = archive('kaissreich', keep_routes=False)
        with ZipFile(BytesIO(baseline)) as source:
            metadata = source.read('kaissreich/kaissreich_INFO.json')
            native_events = serial_data(source.read('kaissreich/events/kaissreich_E')).fields
            count = len(items(native_events['lEvents']))
        self.assertIn(EXTRA, metadata)
        submit(self.page, baseline, 'kaissreich')
        self.check_archive(self.export_complete(), metadata, count, unchanged=True)
        self.page.locator('#events').click()
        event = self.page.frames[2]
        event.locator('#new').click()
        title = event.get_by_label('事件标题', exact=True)
        title.fill('临时计数事件')
        title.dispatch_event('change')
        self.check_archive(self.export_complete(), metadata, count + 1)
        event.get_by_text('事件排序、复制与删除', exact=True).click()
        event.locator('details[open]').filter(has_text='事件排序、复制与删除').last.get_by_role('button', name='删除', exact=True).click()
        self.check_archive(self.export_complete(), metadata, count)

        event.locator('#newEventFile').click()
        dialog = event.locator('dialog[open]').last
        dialog.get_by_label('第一条事件标题（可留空）', exact=True).fill('最后一条事件')
        dialog.get_by_role('button', name='创建事件文件', exact=True).click()
        event.get_by_text('事件排序、复制与删除', exact=True).click()
        event.locator('details[open]').filter(has_text='事件排序、复制与删除').last.get_by_role('button', name='删除', exact=True).click()
        self.check_archive(self.export_complete(), metadata, 0)
        self.page.locator('#export').click()
        self.page.get_by_role('button', name='给游戏导入', exact=True).click()
        review = self.page.locator('dialog[data-creator-checks=game][open]')
        if review.is_visible():
            self.assertTrue(review.get_by_role('button', name='选择导出文件', exact=True).is_visible(), review.inner_text())
            review.get_by_role('button', name='选择导出文件', exact=True).click()
        bundle = event.locator('dialog[data-studio-bundle][open]')
        try:
            bundle.get_by_role('button', name='生成修改包', exact=True).click()
        except Exception as error:
            raise AssertionError((self.page.locator('dialog[open]').all_text_contents(),
                                  event.locator('dialog[open]').all_text_contents(), self.errors)) from error
        data = read_download(event, event.get_by_role('link', name='下载文件', exact=True))
        self.check_archive(data, metadata, 0, prefix='assets/map/Earth/scenarios/')
        self.assertFalse(self.errors, self.errors)


if __name__ == '__main__':
    unittest.main()
