import functools
import json
from pathlib import Path
import re
import subprocess
import tempfile
import threading
import unittest
from http.server import ThreadingHTTPServer
from zipfile import ZIP_DEFLATED, ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler


ASSETS = ROOT / "assets/map/Earth/scenarios/kaissreich"
TAG = "kaissreich"
PREFIX = "assets/map/Earth/scenarios/kaissreich/"
COMMITTEE = "GER_interfaction_committee"
OPENING = "kr_ger_committee_opening"
NEGOTIATION = "kr_ger_lvp_negotiation"


class StudioFocusHooksTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory(prefix="studio-focus-hooks-")
        self.addCleanup(temp.cleanup)
        self.directory = Path(temp.name)
        subprocess.run(["python3", "-B", str(ROOT / "tools/studio-parity/build.py"),
                        "--output", str(self.directory / "studio.html")], check=True)
        self.source = self.directory / "fixture.zip"
        with ZipFile(self.source, "w", ZIP_DEFLATED) as archive:
            for name in (TAG, TAG + "_CONTENT.json", TAG + "_INFO.json", "events/" + TAG + "_E"):
                archive.write(ASSETS / name, PREFIX + name)
            text = (ASSETS / (TAG + "_FOCUSES.json")).read_text(encoding="utf-8-sig")
            data = json.loads(re.sub(r"^[ \t]*//[^\r\n]*", "", text, flags=re.MULTILINE))
            node = next(n for n in data["trees"]["ger"] if n["id"] == COMMITTEE)
            node["futureExtension"] = {"payload": ["nativeEvent", OPENING]}
            archive.writestr(PREFIX + TAG + "_FOCUSES.json", json.dumps(data, ensure_ascii=False))
        server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=temp.name))
        worker = threading.Thread(target=server.serve_forever, daemon=True)
        worker.start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        self.url = f"http://127.0.0.1:{server.server_port}/studio.html"

    def open_page(self, playwright, width=1150):
        browser = playwright.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
        page = browser.new_page(viewport={"width": width, "height": 700}, accept_downloads=True)
        page.set_default_timeout(12000)
        self.errors = []
        page.on("pageerror", lambda error: self.errors.append(str(error)))
        page.on("dialog", lambda dialog: dialog.accept())
        page.goto(self.url)
        expect(page.locator("#draft")).to_contain_text("草稿", timeout=30000)
        self.assertEqual(len(page.frames), 3)
        return page, page.frames[1], page.frames[2]

    def open_stock(self, page):
        page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(self.source))
        expect(page.locator("#project")).to_contain_text(TAG, timeout=60000)
        page.evaluate("(id) => workbench.go('focus', {focus:id})", COMMITTEE)

    def edit_stock_event(self, events):
        original_ids = events.evaluate("M.native.map(event=>val(event,'sEventTag'))")
        editor = events.locator("#editor")
        expect(editor.locator("h2")).to_have_text("跨党团委员会开幕")
        incoming = editor.locator("details").filter(has=events.get_by_text("由国策投递", exact=True)).first
        incoming.locator("summary").click()
        expect(incoming.get_by_text(re.compile("实际收件国 · .*GER_保"))).to_be_visible()
        tools = editor.locator("details").filter(has=events.get_by_text("事件排序、复制与删除", exact=True)).first
        tools.locator("summary").click()
        tools.get_by_role("button", name="删除", exact=True).click()
        expect(events.locator("#status")).to_contain_text("onStart[0]")
        new_id = tools.get_by_label("新的事件 ID", exact=True)
        rename = tools.get_by_role("button", name="更改事件 ID 并更新引用", exact=True)
        new_id.fill(NEGOTIATION)
        rename.click()
        expect(events.locator("#status")).to_contain_text("事件 ID 已存在")
        new_id.fill("committee_opening_renamed")
        rename.click()
        refs = events.evaluate("projectAPI.focusHookRefs()")
        self.assertIn("committee_opening_renamed", [row["event"] for row in refs])
        self.assertNotIn(OPENING, [row["event"] for row in refs])
        saved = events.evaluate("""id => {
          const state=projectAPI.snapshot(), found=fileModel(state.e,schema).native;
          const event=found.find(e=>val(e,'sEventTag')===id);
          const node=JSON.parse(state.f).trees.ger.find(n=>n.id==='GER_interfaction_committee');
          return {ids:found.map(row=>val(row,'sEventTag')), target:val(event,'iCivID_Recipient'),
            choice:val(of(event,'lDecisions')[0],'sTitle'), future:node.futureExtension};
        }""", "committee_opening_renamed")
        self.assertEqual(saved["ids"], ["committee_opening_renamed" if tag == OPENING else tag for tag in original_ids])
        self.assertGreater(saved["target"], 0)
        self.assertEqual(saved["choice"], "授权秘书处开始准备")
        self.assertEqual(saved["future"], {"payload": ["nativeEvent", OPENING]})
        self.assertIn(OPENING, events.evaluate("""() => {
          try { studioHookAssertBundle([{k:'E'}]); return ''; }
          catch(error) { return error.message; }
        }"""))
        events.evaluate("studioHookAssertBundle([{k:'F'},{k:'E'}])")
        return len(original_ids)

    def test_real_german_hooks_preview_graph_and_safe_rename(self):
        with sync_playwright() as playwright:
            page, focus, events = self.open_page(playwright, width=390)
            self.open_stock(page)
            refs = focus.evaluate("id => projectAPI.focusHookRefs().filter(row=>row.id===id)", COMMITTEE)
            self.assertEqual([(row["phase"], row["event"]) for row in refs],
                             [("onStart", OPENING), ("onComplete", NEGOTIATION)])
            self.assertEqual(refs[0]["recipient"], refs[1]["recipient"])
            self.assertIn("GER_保", refs[0]["recipientLabel"])
            self.assertEqual(focus.evaluate("projectAPI.focusHookDiagnostics()"), [])
            focus.locator("#editor").get_by_role("button", name="分支图", exact=True).click()
            graph = focus.locator("dialog[open]")
            expect(graph.get_by_role("button", name="跨党团委员会开幕", exact=True)).to_be_visible()
            expect(graph.get_by_role("button", name="自由人民党的最后答复", exact=True)).to_be_visible()
            graph.get_by_role("button", name="返回编辑", exact=True).click()

            focus.evaluate("id => trial(allNodes().find(([,n])=>n.id===id)[1],true,'GER')", COMMITTEE)
            trial = focus.locator("dialog[open]")
            trial.get_by_role("button", name="假设待定条件成立，继续试跑", exact=True).click()
            expect(trial.get_by_text(re.compile("投递原生事件「跨党团委员会开幕」.*GER_保"))).to_be_visible()
            trial.get_by_role("button", name="继续到 跨党团委员会开幕", exact=True).click()
            trial.get_by_role("button", name="授权秘书处开始准备", exact=True).click()
            trial.get_by_role("button", name="推进到国策完成", exact=True).click()
            expect(trial.get_by_text(re.compile("投递原生事件「自由人民党的最后答复」.*GER_保"))).to_be_visible()
            trial.get_by_role("button", name="继续到 自由人民党的最后答复", exact=True).click()
            trial.get_by_role("button", name="接受全部诉求，维持联盟", exact=True).click()
            trial.get_by_role("button", name="关闭", exact=True).click()

            focus.locator("#editor").get_by_role("button", name="关联事件", exact=True).click()
            quick = focus.locator("dialog[open]")
            expect(quick.get_by_role("button", name=re.compile("打开 · 完工 · 自由人民党的最后答复"))).to_be_visible()
            quick.get_by_role("button", name=re.compile("打开 · 开工 · 跨党团委员会开幕")).click()
            original_count = self.edit_stock_event(events)
            page.evaluate("(id) => workbench.go('focus', {focus:id})", COMMITTEE)
            focus.locator("#editor").get_by_role("button", name="关联事件", exact=True).click()
            quick = focus.locator("dialog[open]")
            quick.get_by_role("button", name="解除开工投递", exact=True).click()
            quick.get_by_role("button", name="关闭", exact=True).click()
            page.evaluate("workbench.go('events',{event:'committee_opening_renamed'})")
            events.locator("#editor").get_by_text("事件排序、复制与删除", exact=True).click()
            events.locator("#editor details").filter(has=events.get_by_text("事件排序、复制与删除", exact=True)).first \
                .get_by_role("button", name="删除", exact=True).click()
            self.assertEqual(events.evaluate("fileModel(projectAPI.snapshot().e,schema).native.length"), original_count - 1)
            self.assertEqual(self.errors, [])

    def test_mission_event_rename_keeps_author_bytes_and_requires_both_files(self):
        rules_path = PREFIX + TAG + '_RULES.json'
        rules = ('// 保留作者注释\n{"missions":{"reform":{"country":"GER","onDueNative":'
                 '[[["all",["ideology","保"]],["nativeEvent","'+OPENING+'"]]]}},'
                 '"other":{"id":"'+OPENING+'","amount":900719925474099312345}}\n')
        with ZipFile(self.source, 'a', ZIP_DEFLATED) as archive:
            archive.write(ASSETS / (TAG + '_PD'), PREFIX + TAG + '_PD')
            archive.writestr(rules_path, rules)
        with sync_playwright() as playwright:
            page, _, events = self.open_page(playwright)
            self.open_stock(page)
            page.evaluate('event => workbench.go("events",{event})', OPENING)
            editor = events.locator('#editor')
            tools = editor.locator('summary').filter(has_text='事件排序、复制与删除').locator('xpath=parent::details')
            tools.locator('summary').click()
            tools.get_by_role('button',name='删除',exact=True).click()
            expect(events.locator('#status')).to_contain_text('reform / onDueNative[0]')
            tools.get_by_label('新的事件 ID',exact=True).fill('committee_mission_renamed')
            tools.get_by_role('button',name='更改事件 ID 并更新引用',exact=True).click()
            expect(events.locator('#status')).to_contain_text('已更改事件 ID 并更新剧本规则')
            current_rules = 'studioDecoder.decode(studioDoc("_RULES.json").bytes)'
            self.assertEqual(events.evaluate(current_rules), rules.replace(OPENING, 'committee_mission_renamed', 1))
            self.assertEqual(events.evaluate('studioMissionEventIssues(studioDoc("_RULES.json").bytes,M)'), [])
            for include_events, include_rules, missing in (
                (True, False, OPENING), (False, True, 'committee_mission_renamed'),
            ):
                message = events.evaluate('''([includeEvents,includeRules]) => {
                  const selection=[{k:'F'}];
                  if(includeEvents)selection.push({k:'E'});
                  if(includeRules)selection.push({doc:studioDoc('_RULES.json')});
                  try { studioHookAssertBundle(selection); return ''; }
                  catch(error) { return error.message; }
                }''', [include_events, include_rules])
                self.assertIn('onDueNative[0]', message)
                self.assertIn(missing, message)
            events.evaluate('studioHookAssertBundle([{k:"F"},{k:"E"},{doc:studioDoc("_RULES.json")}])')
            self.assertTrue(events.evaluate('studioUndo()'))
            self.assertEqual(events.evaluate(current_rules), rules)
            self.assertEqual(events.evaluate('studioMissionEventIssues(studioDoc("_RULES.json").bytes,M)'), [])
            self.assertEqual(self.errors, [])

    def test_diagnostics_and_both_exports_find_a_wrong_id(self):
        with sync_playwright() as playwright:
            page, focus, events = self.open_page(playwright)
            self.open_stock(page)
            issue = focus.evaluate("""id => {
              const state=projectAPI.snapshot(), data=JSON.parse(state.f);
              data.trees.ger.find(node=>node.id===id).onStart[0][1]='typo_opening';
              const broken={...state,f:JSON.stringify(data)};
              projectAPI.receive(broken,true);
              return projectAPI.focusHookDiagnostics(broken);
            }""", COMMITTEE)
            self.assertEqual([(row["severity"], row["path"], row["event"]) for row in issue],
                             [("error", "onStart[0]", "typo_opening")])
            warnings = focus.evaluate("projectAPI.focusHookDiagnostics({...projectAPI.snapshot(),e:null})")
            self.assertEqual({row["severity"] for row in warnings}, {"warning"})
            focus.locator("#saveF").evaluate("button => button.click()")
            expect(focus.locator("#status")).to_contain_text("onStart[0]")
            page.evaluate("workbench.go('events')")
            events.locator("#saveE").click()
            expect(events.locator("#status")).to_contain_text("typo_opening")
            events.get_by_role("button", name="检查剧本", exact=True).click()
            checks = page.locator("dialog[data-creator-checks][open]")
            checks.get_by_role("button", name=re.compile("onStart.*typo_opening")).click()
            self.assertEqual(page.evaluate("workbench.tab"), "focus")
            expect(focus.locator("#editor h2")).to_have_text("恢复跨党团委员会")
            self.assertEqual(self.errors, [])

    def test_create_on_ai_with_an_empty_event_file_and_new_country(self):
        with sync_playwright() as playwright:
            page, focus, events = self.open_page(playwright, width=390)
            self.open_stock(page)
            page.evaluate("""() => {
              const frames=document.querySelectorAll('iframe');
              const api=frames[0].contentWindow.projectAPI;
              const state={f:JSON.stringify({trees:{new_country:[{id:'new_focus',name:'测试国策',krDays:3}]}}),
                e:api.empty(),fName:'fresh_FOCUSES.json',eName:'fresh_E',scope:{map:'Earth',tag:'fresh'},
                country:'fresh',tags:['NEW_COUNTRY'],baselines:{F:'new',E:'new'}};
              for(const frame of frames)frame.contentWindow.projectAPI.receive(state,true);
              workbench.go('focus',{focus:'new_focus'});
            }""")
            self.assertEqual(focus.evaluate("projectAPI.focusHookRefs()"), [])
            focus.locator("#editor").get_by_role("button", name="关联事件", exact=True).click()
            quick = focus.locator("dialog[open]")
            quick.get_by_label("投递时机", exact=True).select_option("onAI")
            quick.get_by_role("button", name="新建并投递原生事件", exact=True).click()
            create = focus.locator("dialog[open]")
            create.get_by_label("事件标题", exact=True).fill("自定义收件事件")
            create.get_by_label("事件收件国 ID", exact=True).fill("1")
            create.get_by_role("button", name="创建并编辑事件", exact=True).click()
            expect(events.locator("#editor h2")).to_have_text("自定义收件事件")
            refs = events.evaluate("projectAPI.focusHookRefs()")
            self.assertEqual(len(refs), 1)
            self.assertEqual(refs[0]["phase"], "onAI")
            self.assertEqual(refs[0]["recipient"], 1)
            self.assertIn("NEW_COUNTRY", refs[0]["recipientLabel"])
            self.assertEqual(events.evaluate("projectAPI.focusHookDiagnostics()"), [])
            expect(events.get_by_label("开始日期", exact=True)).to_have_value("")
            page.evaluate("workbench.go('focus',{focus:'new_focus'})")
            focus.evaluate("trial(allNodes()[0][1],true,'NEW_COUNTRY')")
            trial = focus.locator("dialog[open]")
            expect(trial.get_by_text(re.compile("投递原生事件"))).to_have_count(0)
            trial.get_by_label("试跑开始日期", exact=True).fill("1900-01-01")
            trial.get_by_label("剧本开局日期（回合基准）", exact=True).fill("1900-01-01")
            trial.get_by_label("试跑执行者", exact=True).select_option("ai")
            trial.get_by_role("button", name="开始 / 重新试跑", exact=True).click()
            expect(trial.get_by_text(re.compile("投递原生事件「自定义收件事件」.*NEW_COUNTRY"))).to_be_visible()
            trial.get_by_role("button", name="继续到 自定义收件事件", exact=True).click()
            expect(trial.get_by_text(re.compile(r"^1900-01-01 · [A-Z_]+ · 自定义收件事件$"))).to_be_visible()
            expect(trial.get_by_text(re.compile("缺少开始日期"))).to_have_count(0)
            trial.get_by_role("button", name="关闭", exact=True).click()

            focus.locator("#editor").get_by_role("button", name="关联事件", exact=True).click()
            legacy = focus.locator("dialog[open]")
            legacy.get_by_label("操作", exact=True).select_option("new")
            timing = legacy.get_by_label("触发时机", exact=True)
            expect(timing.locator("option[value=allow]")).to_have_text("国策完成后允许日历触发")
            timing.select_option("delay")
            legacy.get_by_label("事件标题", exact=True).fill("延迟事件")
            legacy.get_by_label("延迟天数", exact=True).fill("6")
            legacy.get_by_role("button", name="关联并编辑事件", exact=True).click()
            expect(events.locator("#editor h2")).to_have_text("延迟事件")
            delayed = events.evaluate("""() => {
              const state=projectAPI.snapshot(), model=fileModel(state.e,schema);
              const node=JSON.parse(state.f).trees.new_country[0];
              const [key]=node.statEffects[0].split(' ');
              const action=model.rules.spec[key][1][1];
              return {action:action[0],delay:action[2],record:val(model.native.at(-1),'sEventTag')};
            }""")
            self.assertEqual((delayed["action"], delayed["delay"]), ("event", 6))
            self.assertTrue(delayed["record"].startswith("krdef:"))
            self.assertEqual(self.errors, [])


if __name__ == "__main__":
    unittest.main()
