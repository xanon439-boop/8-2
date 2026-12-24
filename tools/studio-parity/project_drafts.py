"""Install per-project drafts in the 1.14 workbench host and ZIP readers."""
from pathlib import Path

HERE = Path(__file__).resolve().parent


def replace_once(html, old, new):
    if html.count(old) != 1:
        raise ValueError(f"Missing unique project draft anchor: {old[:95]}")
    return html.replace(old, new, 1)


def replace_block(html, start, end, replacement):
    if html.count(start) != 1 or html.count(end) != 1:
        raise ValueError(f"Missing unique project draft block: {start}")
    first = html.index(start)
    last = html.index(end, first)
    return html[:first] + replacement + html[last:]


def patch_host(html):
    code = (HERE / "project_drafts.js").read_text(encoding="utf-8")
    html = replace_once(html, "db,known=null,stopped=false,timer,lastWrite=Promise.resolve(),version=0,", "db,timer,")
    html = replace_once(html, "const views={focus:null,events:null};let previousContent=null;", "const views={focus:null,events:null};")
    html = replace_block(html, "function transact(mode,run){", "function applyProject(s,restoring){", code + "\n")
    html = replace_block(html, "async function open(file,reportError=false){", "function inspect(pre=false){", "")
    html = replace_once(html, "let draft;try{draft=await initDB()}catch(e){say('此环境无法保存自动草稿，请使用导出修改。')}\n if(draft){known=draft.token;applyProject(draft,true)}else if(db)say('草稿就绪');",
                        "await initializeProjectDrafts();")
    html = replace_once(html, "window.flushDraft=saveDraft;", "window.workbench.projects=studioProjects;\nwindow.flushDraft=saveDraft;")
    html = replace_once(html, "window.scenarioBusy=()=>!!(ready&&(api(tab).snapshot().df",
                        "window.scenarioBusy=()=>!!(ready&&(hasVolatileEdits()||api(tab).snapshot().df")
    html = replace_once(html, "return;say('草稿待保存');touch(w)",
                        "return;if(!draftStorageError&&!draftLeaveBlocked)say('草稿待保存');touch(w)")
    return replace_once(html, "window.saveAndLeave=async()=>{try{if(ready){activeBlur();await saveDraft()}}finally{window.ScenarioDocuments?.leaveReady()}};",
                        """window.saveAndLeave=async()=>{
 if(ready){activeBlur();await saveDraft()}
 draftLeaveBlocked=hasVolatileEdits();
 if(draftLeaveBlocked){
  if(draftStorageError)storageFailure(Error(draftStorageError));
  else say(draftLeaveWarning);
  return false;
 }
 window.ScenarioDocuments?.leaveReady();return true;
};""")


def patch_frame(html, key):
    if key not in ("focus", "events"):
        raise ValueError(f"Unknown editor frame: {key}")
    old = """  const sourceMain=docs.find(([key])=>key==='Scenario_GameData')?.[1];
  if(scope&&sourceMain&&docs.some(([key])=>key==='Scenario_GameData_Province2')){
   projectHost.scenarioRuleExportSource={map:scope.map,tag:scope.tag,folder:o.folder,main:sourceMain.original,
    entries:entries.filter(item=>item.name.startsWith(o.folder)&&item.name!=='studio-base.json'&&item.name!==o.folder+'studio-base.json')};
  }
"""
    html = replace_once(html, old, "  const draftSource=studioDescribeProjectArchive(o,entries,docs,scope,archiveEntries);\n")
    return replace_once(html, "return {scope,baselines:zipBaselines(o,entry,o.docs.E)",
                        "return {scope,draftSource,baselines:zipBaselines(o,entry,o.docs.E)")
