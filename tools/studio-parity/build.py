#!/usr/bin/env python3
"""基于已发布的 1.11 模组版制作台生成离线剧本编辑器。"""
import argparse
import base64
import hashlib
import io
from pathlib import Path
import re
from zipfile import ZIP_STORED, ZipFile, ZipInfo

import atlas_project
import creator_checks
import creator_home
import focus_hooks
import project_drafts
import studio_calendar

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
BASE = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"
BASE_SHA = "5bf1d72866000f7eb062ede8fb037b62eab73667f63ad088dd8da6cceb8409ca"
MODULES = (
    "country_picker", "settings", "scenario_rules", "countries", "provinces", "diplomacy", "industry", "forces", "politics", "spirit_builder",
    "blank_project", "new_scenario", "navigation", "global_zip", "global_workspace", "global_civilizations",
    "global_presets", "global_map", "global_map_migration", "global_map_tools", "global_map_sets", "global_navigation", "map_workspace", "map_layers", "page_layout",
)


def edit(source, old, new):
    if source.count(old) != 1:
        raise ValueError("找不到唯一的工作台 1.11 接入位置 · " + old[:100])
    return source.replace(old, new)


def add_files(source):
    first = "  const base=e=>e.name.split('/').pop(),projects=new Map();"
    last = "  if(!o)return null;"
    if source.count(first) != 1 or source.count(last) != 1:
        raise ValueError("找不到唯一的剧本 ZIP 识别入口")
    start = source.index(first)
    stop = source.index(last, start) + len(last)
    source = source[:start] + """  const options=studioDiscoverScenarioProjects(archiveEntries);
  if(!options.length){
   const tag=file.name.replace(/\\.zip$/i,'');
   if(!safePart(tag))throw Error('剧本名称无效');
   options.push({tag,folder:'',docs:{}});
  }
  const o=options.length===1?options[0]:await choose(await studioNameScenarioOptions(options));
  if(!o)return null;
  const ambiguous=[];
  const entries=studioScenarioVisibleEntries(archiveEntries,o,options,ambiguous);""" + source[stop:]
    source = edit(source, "const z=await JSZip.loadAsync(file),entries=Object.values(z.files).filter(",
                  "const z=await JSZip.loadAsync(file),archiveEntries=Object.values(z.files).filter(")
    source = edit(source, "some(Boolean)?{map:o.map||'',tag:o.tag}:null;", """some(Boolean)?{map:o.map||'',tag:o.tag}:null;
  if(scope&&ambiguous.length)scope.attachmentWarning=studioAttachmentWarning(ambiguous);""")
    source = edit(source, """  const art=await collectArt(entries.filter(e=>(!e.name.includes('/scenarios/')||e.name.startsWith(o.folder))
   &&(e.name!==o.folder+'preview.png'||hasScenarioPreviewIcon(f))).map(e=>({path:e.name,size:e._data?.uncompressedSize||0,entry:e})),r=>r.entry.async('uint8array'));const leaders=art.leaders;""",
                  """  await studioExtraFiles(o,entries,read,docs,scope,archiveEntries);
  const art=await studioCollectScenarioArt(entries,o,scope);const leaders=art.leaders;""")
    source = edit(source, "E: event?.name === folder + 'events/' + tag + '_E' ? 'original'",
                  "E: [folder + 'events/' + tag + '_E', folder + tag + '_E'].includes(event?.name) ? 'original'")
    source = edit(source, "  return {scope,baselines:zipBaselines(o,entry,o.docs.E)", """  const sourceMain=docs.find(([key])=>key==='Scenario_GameData')?.[1];
  if(scope&&sourceMain&&docs.some(([key])=>key==='Scenario_GameData_Province2')){
   projectHost.scenarioRuleExportSource={map:scope.map,tag:scope.tag,folder:o.folder,main:sourceMain.original,
    entries:entries.filter(item=>item.name.startsWith(o.folder)&&item.name!=='studio-base.json'&&item.name!==o.folder+'studio-base.json')};
  }
  return {scope,baselines:zipBaselines(o,entry,o.docs.E)""")
    return edit(source, "const isNew = baselineKinds[k] === 'new'",
                "const isNew = (doc && doc.original == null) || baselineKinds[k] === 'new'")


def preserve_bundle_documents(source):
    source = edit(source, "if(!projectHost.hasLibrary())return result;",
                  "if(!projectHost.hasLibrary()&&!found)return result;")
    return edit(
        source,
        """ if(!backup)for(const [asset,raw] of await parent.workbench.exportArt(selected.map(r=>r.k).filter(Boolean)))z.file(asset,new Uint8Array(raw));""",
        """ if(!backup)for(const [asset,raw] of await parent.workbench.exportArt(selected.map(r=>r.k).filter(Boolean))){
  const origin=scope?.map&&scopeRoot(scope.map,scope.tag);
  const path=origin&&asset.startsWith(origin)?scopeRoot(map,tag)+asset.slice(origin.length):asset;
  if(!z.file(path))z.file(path,new Uint8Array(raw));
 }""",
    )


def studio_archive_host(source):
    source = edit(source, r"""for(const o of options)button(d,o.folder?o.folder.replace(/\/$/,''):o.tag,()=>{resolve(o);d.close()});""",
                  r"""for(const o of options){
 const pick=button(d,o.tag+(o.title?' · '+o.title:'')+(o.folder?' · '+o.folder.replace(/\/$/,''):''),()=>{resolve(o);d.close()});
 if(o.infoWarning){
  const warning=document.createElement('p');warning.textContent='无法读取剧本标题 · '+o.infoWarning;
  pick.insertAdjacentElement('afterend',warning);
 }
}""")
    source = edit(source, "function assetURL(path){const blob=assetMap.get(path);if(!blob)return '';if(!urls.has(path))urls.set(path,URL.createObjectURL(blob));return urls.get(path)}",
                  """let previewAsset;
function previewPath(){const root=focusArtRoot();return root&&root+'preview.png'}
function projectAsset(path) {
 if (path!==previewPath()) return assetMap.get(path);
 const bytes=api('events')?.previewBytes?.();
 if(previewAsset?.bytes!==bytes||previewAsset?.path!==path){
  const url=urls.get(path);
  if(url){URL.revokeObjectURL(url);urls.delete(path)}
  previewAsset={path,bytes,blob:bytes&&new Blob([bytes],{type:'image/png'})};
 }
 return previewAsset.blob;
}
function assetURL(path){
 const blob=projectAsset(path);if(!blob)return '';
 if(!urls.has(path))urls.set(path,URL.createObjectURL(blob));return urls.get(path);
}""")
    source = edit(source, "artRows(kind){return [...assetMap.keys()].filter(k=>", """artRows(kind){
  const paths=new Set(assetMap.keys()),preview=previewPath();
  if(preview){if(projectAsset(preview))paths.add(preview);else paths.delete(preview)}
  return [...paths].filter(k=>""")
    source = edit(source, "imagePaths(kind,ref).find(p=>assetMap.has(p))", "imagePaths(kind,ref).find(p=>projectAsset(p))")
    return edit(source, "const data=assetMap.get(path);if(data?.arrayBuffer)", "const data=projectAsset(path);if(data?.arrayBuffer)")



def add_exchange(source):
    source = edit(source, "window.openBundle=()=>{", "window.openBundle=(copy=null)=>{")
    source = edit(source, "scenario=input(dlg,'剧本目录',scope?.tag||",
                  "scenario=input(dlg,'剧本目录',copy?.tag||scope?.tag||")
    source = edit(source, "r.doc.name}));", "studioMappedName(r.doc,scenario.value)}));")
    source = edit(source, "if(!selected.length)fail('请至少勾选一个文件');",
                  "if(!selected.length&&!copy)fail('请至少勾选一个文件');")
    source = edit(source, "scope.tag!==tag", "scope.tag!==(copy?.sourceTag||tag)")
    source = edit(source, "doc.scenario!==tag||doc.map", "doc.scenario!==(copy?.sourceTag||tag)||doc.map")
    source = edit(source, "await addBaselines(z,selected,map,tag);", "await studioBaselines(z,selected,map,tag,copy);")
    source = edit(source, "doc.name+' · 地图批量修改'", "doc.name+' · 剧本修改'")
    source = edit(source, "if(backupButton)backupButton.disabled=!selected.length",
                  "if(backupButton)backupButton.disabled=!!copy||!selected.length")
    source = edit(source, "needsMap=selected.length>0", "needsMap=!!copy||selected.length>0")
    source = edit(source, "||'请勾选要导出的文件。'",
                  "||(copy?'按来源复制完整剧本。':'请勾选要导出的文件。')")
    source = edit(source, "if(!backup)for(const s of snaps)", "if(!backup&&!copy)for(const s of snaps)")
    source = edit(source, "window.openBundle=(copy=null)=>{", """window.openBundle=(copy=null)=>{
 if(document.querySelector('dialog[data-studio-bundle][open]'))return;""")
    source = edit(source, "const initial=parsedPath(M&&scenarioInfo.paths.get(M)||''),raw=eventScenario(),scope=projectScope;",
                  """dlg.dataset.studioBundle='';
 const initial=parsedPath(M&&scenarioInfo.paths.get(M)||''),raw=eventScenario(),scope=projectScope;""")
    source = edit(source, " let backupButton;\n const update=()=>{const selected=rows(),needsMap=",
                  """ let backupButton, generateButton, generating=false;
 const update=()=>{if(generating)return;const selected=rows(),needsMap=""")
    source = edit(source, " async function generate(backup){try{\n const map=", """ async function generate(backup){
 if(generating||!dlg.open)return;
 generating=true;generateButton.disabled=backupButton.disabled=true;
 summary.textContent='正在生成文件…';
 let failure;
 try{
 const map=""")
    source = edit(source, "if(!backup&&hasScope())await studioBaselines(z,selected,map,tag,copy);",
                  """if(!backup&&hasScope())await studioBaselines(z,selected,map,tag,copy);
 if(!dlg.open)return;""")
    source = edit(source, "const bytes=await z.generateAsync({type:'uint8array',compression:'DEFLATE'});const file=",
                  """if(!dlg.open)return;
 const bytes=await z.generateAsync({type:'uint8array',compression:'DEFLATE'});
 if(!dlg.open)return;
 const file=""")
    source = edit(source, " if(document.querySelector('dialog[data-studio-bundle][open]'))return;",
                  " if(document.querySelector('dialog[data-studio-bundle][open]'))return;\n copy=studioProjectExchange(copy);")
    source = edit(source, "ds=typeof batchFiles==='function'?batchFiles():[]",
                  "ds=studioExchangeDocuments(copy,batchFiles())")
    source = edit(source, "cb.checked=dirty;specs.push({k,cb})",
                  "cb.checked=studioExchangeOpeningChanged(copy,k,dirty);specs.push({k,cb})")
    source = source.replace("(copy?.sourceTag||tag)", "(copy?.workspaceTag||copy?.sourceTag||tag)")
    # The manifest must describe the final event summary and all accompanying media.
    source = edit(source, " if(!backup&&hasScope())await studioBaselines(z,selected,map,tag,copy);\n", "")
    source = edit(source, " const bytes=await z.generateAsync({type:'uint8array',compression:'DEFLATE'});",
                  " if(!backup&&hasScope())await studioBaselines(z,selected,map,tag,copy);\n"
                  " if(!dlg.open)return;\n const bytes=await z.generateAsync({type:'uint8array',compression:'DEFLATE'});")
    return edit(source, """ dlg.close();deliver(file)
 }catch(e){summary.textContent=e.message}}
 btn(dlg,'生成修改包',()=>generate(false));backupButton=btn(dlg,'备份勾选文件的原稿',()=>generate(true));update();btn(dlg,'取消',()=>dlg.close())""",
                """ deliver(file);dlg.close();
 }catch(error){failure=error}
 finally{
  generating=false;
  if(dlg.open){generateButton.disabled=false;update();if(failure)summary.textContent=failure.message;}
 }}
 generateButton=btn(dlg,'生成修改包',()=>generate(false));
 backupButton=btn(dlg,'备份勾选文件的原稿',()=>generate(true));update();btn(dlg,'取消',()=>dlg.close())""")


def map_tools(source):
    source = edit(source, "function showMap(w,multi){", "function showMap(w,multi,options={}){studioCheckGlobalGeometry();")
    source = edit(source, "loader.onchange=async()=>{try{info.textContent='正在读取省份轮廓…';",
                  """const fromWorkspace=btn(modal,'读取全局工作区的同一地图',async()=>{
    fromWorkspace.disabled=loader.disabled=true;
    try {
      info.textContent='正在读取全局工作区地图…';
      const count=await studioLoadGlobalShapes((loaded,total)=>{
        info.textContent='正在读取全局工作区地图 · '+loaded+' / '+total;
      },()=>modal.open);
      if(count&&modal.open){info.textContent='已核对 '+count+' 个省份。点选省份，拖动平移。';fit()}
    } catch(error) { info.textContent=error.message; }
    finally { fromWorkspace.disabled=loader.disabled=false; }
  });
  loader.insertAdjacentElement('afterend',fromWorkspace);
  loader.onchange=async()=>{fromWorkspace.disabled=loader.disabled=true;try{info.textContent='正在读取省份轮廓…';""")
    source = edit(source, "finally{loader.value=''}};modal.showModal();fit();paint()}",
                  "finally{loader.value='';fromWorkspace.disabled=loader.disabled=false}};modal.showModal();fit();paint()}")
    source = edit(source, "  geometry = result;", "  geometry = result; studioGlobalGeometryToken = null;")
    source = edit(source, "multi?'选择多个省份':'选择一个省份'", "options.preview?'剧本地图预览':multi?'选择多个省份':'选择一个省份'")
    source = edit(source, "ctx.fillStyle=selected.has(a.id)?'#d49e49':'#d7e2d4';",
                  """const owner=options.owners?.[a.id];
  ctx.fillStyle=selected.has(a.id)?'#d49e49':owner?'hsl('+((owner*137.5)%360)+' 34% 62%)':'#d7e2d4';""")
    source = edit(source, "ctx.fill(path);ctx.stroke(path)}", """ctx.fill(path);ctx.stroke(path);
  if(options.capitals?.has(a.id)){
   const cx=(a.minX+a.maxX)/2,cy=(a.minY+a.maxY)/2;
   ctx.beginPath();ctx.arc(cx,cy,3/s,0,Math.PI*2);ctx.fillStyle='#f8d76e';ctx.fill();ctx.strokeStyle='#382e1e';ctx.stroke();
  }}""")
    return edit(source, "into.set(id,{id,points:",
                """const info=o.parts.find(part=>Object.hasOwn(part.vals,'provinceInfo'))?.vals.provinceInfo;
    const index=key=>info?.parts.some(part=>Object.hasOwn(part.vals,key))?val(info,key):undefined;
    into.set(id,{id,region:index('iRegionID'),continent:index('iContinentID'),sea:o.parts.some(part=>Object.hasOwn(part.vals,'iLevelOfPort'))&&val(o,'iLevelOfPort')< -1,points:""")


def frame(source, name, modules):
    source = preserve_bundle_documents(add_files(source))
    modules_text = (HERE / "project.js").read_text()
    if name == "events":
        source = add_exchange(map_tools(source))
        source = edit(source, "clearGeometry();provinceProject.docs=new Map((docs||[])", "clearGeometry();studioHistory.length=0;studioRedoHistory.length=0;provinceProject.docs=new Map((docs||[])")
        source = edit(source, "original=new Uint8Array(d.original);", "original=d.original==null?null:new Uint8Array(d.original);")
        source = edit(source, "saved:sameBytes(d.bytes,d.saved)?bytes:new Uint8Array(d.saved)",
                      "saved:d.saved==null?null:sameBytes(d.bytes,d.saved)?bytes:new Uint8Array(d.saved)")
        source = edit(source, "clearGeometry();\n provinceProject.docs=docs;", """clearGeometry();studioHistory.length=0;studioRedoHistory.length=0;
 for(const [key,doc] of provinceProject.docs)if(!docs.has(key)&&(doc.readOnly||doc.map===projectScope.map&&doc.scenario===scenario))docs.set(key,doc);
 provinceProject.docs=docs;""")
        modules_text += "\n" + (HERE / "exchange.js").read_text()
        modules_text += "\n" + "\n".join((HERE / (module + ".js")).read_text() for module in modules)
        source = edit(source, "</style>", (HERE / "editor.css").read_text() + "\n" + (HERE / "map_workspace.css").read_text() + "\n" + (HERE / "map_layers.css").read_text() + "\n</style>")
    else:
        modules_text += "\n" + (HERE / "page_layout.js").read_text()
    source = edit(source, "</style>", (HERE / "page_layout.css").read_text() + "\n</style>")
    # 同一个源码作用域可复用原版 Java 对象流、事件模型和安卓文件桥。
    return edit(source, "</script></html>", modules_text + "\n</script></html>")


def protect_dialogs(source):
    source = edit(source, "</style></head>", """header [aria-disabled=true],header[data-modal] .pick{opacity:.55;cursor:default}
</style></head>""")
    source = edit(source, "function renderHead(){", """const studioHeader = document.querySelector('header');
const studioHeaderControls = Array.from(studioHeader.querySelectorAll('button,input'),
 control => [control, control.getAttribute('tabindex')]);
function lastOpenDialog(doc) {
 const dialogs=doc?.querySelectorAll('dialog[open]');
 return dialogs?.[dialogs.length-1];
}
function activeDialog() {
 return lastOpenDialog(document) || lastOpenDialog(frames[tab]?.contentDocument);
}
function syncHeaderDialogs() {
 const blocked=!ready||!!activeDialog();
 if (studioHeader.hasAttribute('data-modal')===blocked) return;
 studioHeader.toggleAttribute('data-modal',blocked);
 for (const [control,index] of studioHeaderControls) {
  if (blocked) { control.setAttribute('aria-disabled','true'); control.tabIndex=-1; }
  else {
   control.removeAttribute('aria-disabled');
   if (index===null) control.removeAttribute('tabindex'); else control.setAttribute('tabindex',index);
  }
 }
}
function blockHeaderInput(event) {
 if (ready&&!activeDialog()) return;
 event.preventDefault();
 event.stopImmediatePropagation();
}
for (const type of ['pointerdown','click']) studioHeader.addEventListener(type,blockHeaderInput,true);
const studioDialogObserver=new MutationObserver(syncHeaderDialogs);
function watchDialogs(doc) {
 studioDialogObserver.observe(doc.body,{subtree:true,childList:true,attributes:true,attributeFilter:['open']});
}
watchDialogs(document);
syncHeaderDialogs();
function renderHead(){""")
    source = edit(source, "$('delivery').textContent=exported}",
                  "$('delivery').textContent=exported;syncHeaderDialogs()}")
    source = edit(source, "await loaded;\n  if(!api(k)?.ready)",
                  "await loaded;watchDialogs(frame.contentDocument);\n  if(!api(k)?.ready)")
    return edit(source, "const d=document.querySelector('dialog[open]')||frames[tab]?.contentDocument.querySelector('dialog[open]:last-of-type');",
                "const d=activeDialog();")


def builtin_earth_script(path):
    source_zip = path
    if source_zip.is_dir():
        for candidate in ("combined.zip", "Earth.zip"):
            if (source_zip / candidate).is_file():
                source_zip = source_zip / candidate
                break
        else:
            raise ValueError(f"目录中找不到 Earth 合并包（combined.zip 或 Earth.zip）：{path}")
    if not source_zip.is_file():
        raise ValueError(f"找不到 Earth 版图包：{source_zip}")
    with ZipFile(source_zip) as archive:
        names = set(archive.namelist())
        dat_matches = [
            name for name in names
            if name == "Earth/data/Earth_6596.dat" or name.endswith("/Earth/data/Earth_6596.dat")
        ]
        if len(dat_matches) != 1:
            raise ValueError(f"Earth 版图包中找不到唯一的 Earth/data/Earth_6596.dat：{source_zip}")
        dat_path = dat_matches[0]
        prefix = dat_path[:-len("Earth/data/Earth_6596.dat")]
        idx_path = prefix + "Earth/data/Earth_6596.idx"
        if idx_path not in names:
            raise ValueError(f"Earth 版图包缺少 {idx_path}：{source_zip}")
        selected = [dat_path, idx_path]
        config_path = prefix + "Earth/config.json"
        if config_path in names:
            selected.append(config_path)
        elif not prefix:
            raise ValueError(f"裸地图包缺少 {config_path}（globalIndex 识别所需）：{source_zip}")
        layout_path = prefix + "Earth/data/studio-map-layout.json"
        if layout_path in names:
            selected.append(layout_path)
        names_path = prefix + "Earth/province_names/names"
        if names_path in names:
            selected.append(names_path)
        buffer = io.BytesIO()
        with ZipFile(buffer, "w", compression=ZIP_STORED) as out:
            for entry_name in sorted(selected):
                info = ZipInfo(filename=entry_name, date_time=(1980, 1, 1, 0, 0, 0))
                info.compress_type = ZIP_STORED
                info.create_system = 0
                info.external_attr = 0
                info.extra = b""
                info.comment = b""
                out.writestr(info, archive.read(entry_name))
    raw = buffer.getvalue()
    digest = hashlib.sha256(raw).hexdigest()
    encoded = base64.b64encode(raw).decode("ascii")
    return (
        f'<script type="application/octet-stream" id="studio-builtin-earth" '
        f'data-map="Earth" data-provinces="6596" data-sha256="{digest}">{encoded}</script>'
    )


def build(apk, output, earth_geometry=None):
    if hashlib.sha256(apk.read_bytes()).hexdigest() != BASE_SHA:
        raise ValueError("请使用对应发布的 1.11 模组兼容版 APK")
    with ZipFile(apk) as archive:
        source = archive.read("assets/studio.html").decode("utf-8")
    source = edit(source, "exportOwner=w;return true},chunk:",
                  """exportOwner=w;return true},
 exportLimit:typeof native.exportLimit==='function'?k=>native.exportLimit(k):null,
 beginExport:typeof native.beginExport==='function'?(...args)=>{
  if(!native.beginExport(...args))return false;exportOwner=w;return true
 }:null,chunk:""")
    source = edit(source, '正在打开制作台…',
                  '正在打开制作台… 如果无法启动，请更新 Android System WebView 或 Chrome。')
    source = edit(source, '</header><main></main>',
                  """</header><main></main>
<script>
(function () {
  var status = document.getElementById('draft');
  var hasObjectStreams = typeof window.BigInt === 'function' &&
    typeof DataView.prototype.getBigInt64 === 'function' && typeof Object.hasOwn === 'function';
  var hasFileReaders = window.Blob && typeof Blob.prototype.arrayBuffer === 'function' &&
    typeof window.TextDecoder === 'function' && typeof Array.prototype.at === 'function';
  if (!hasObjectStreams || !hasFileReaders) {
    window.workbenchUnsupported = true;
    status.textContent = '当前浏览组件无法启动制作台。请更新 Android System WebView 或 Chrome 后重开。';
  } else {
    status.textContent = '正在打开制作台…';
  }
}());
</script>""")
    source = edit(source, "(async()=>{\n for(const k of ['focus','events'])",
                  "(async()=>{\n if(window.workbenchUnsupported)return;\n for(const k of ['focus','events'])")
    source = edit(source, '<button id="focus">国策画布</button>',
                  '<button id="full-editor">剧本编辑器</button><button id="global-editor">全局编辑器</button>'
                  '<button id="focus">国策画布</button>')
    source = edit(source, "$('focus').onclick=()=>go('focus');",
                  """$('full-editor').onclick=()=>{
 if(!ready||busy||openOwner||exportOwner)return;
 try{if(tab!=='events')go('events');api('events').scenarioEditor()}catch(e){say(e.message)}
};
$('global-editor').onclick=()=>{
 if(!ready||busy||openOwner||exportOwner)return;
 try{if(tab!=='events')go('events');api('events').globalEditor()}catch(e){say(e.message)}
};
$('focus').onclick=()=>go('focus');""")
    source = studio_archive_host(protect_dialogs(source))
    source = edit(source, "async function open(file){", "async function open(file,reportError=false){")
    source = edit(source,
                  "}catch(e){say('未能打开剧本 · '+e.message);return}finally{busy=false;$('open').value=''}touch(frames[tab].contentWindow)",
                  """}catch(e){say('未能打开剧本 · '+e.message);if(reportError)throw e;return false}
 finally{busy=false;$('open').value=''}
 touch(frames[tab].contentWindow);return true;""")
    source = edit(source, "window.workbench={calendar:gameCalendar,",
                  """window.workbench={async openGlobalScenario(w,file){
 if(w!==frames.events?.contentWindow||!checkOwner(w)||!await open(file,true))return false;
 go('events');return true;
},calendar:gameCalendar,""")
    for feature in (project_drafts, studio_calendar, creator_checks, creator_home):
        source = feature.patch_host(source)
    for key in ("focus", "events"):
        pattern = rf'(<script id="page-{key}" type="application/octet-stream">)([^<]+)(</script>)'
        match, = re.finditer(pattern, source)
        html = base64.b64decode(match[2], validate=True).decode("utf-8")
        patched = frame(html, key, MODULES)
        for feature in (project_drafts, studio_calendar, focus_hooks, creator_checks, atlas_project):
            patched = feature.patch_frame(patched, key)
        b64 = base64.b64encode(patched.encode()).decode("ascii")
        source = source[:match.start(2)] + b64 + source[match.end(2):]
    if earth_geometry is not None:
        pattern = r'(<script id="page-events" type="application/octet-stream">[^<]+</script>)'
        match, = re.finditer(pattern, source)
        source = source[:match.end(1)] + builtin_earth_script(earth_geometry) + source[match.end(1):]
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(source.encode("utf-8"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=BASE)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--earth-geometry", type=Path, default=None)
    args = parser.parse_args()
    build(args.base, args.output, args.earth_geometry)
