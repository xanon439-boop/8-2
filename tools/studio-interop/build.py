#!/usr/bin/env python3

import argparse
import base64
import hashlib
from pathlib import Path
import re
import zipfile

from map_patch import frame_map

APK_SHA256 = "8048ee429dd61980db5ffd7dff5369df0a0ad8713284e21c80278b83614e3016"
HERE = Path(__file__).resolve().parent
ASSET = "assets/studio.html"


def replace(source, before, after):
    if source.count(before) != 1:
        raise ValueError(f"Expected one Studio 1.11 source anchor: {before[:90]}")
    return source.replace(before, after)


def frame(source, checks=None):
    helper = (HERE / "scenario.js").read_text(encoding="utf-8")
    if checks:
        helper = checks + helper
    source = replace(source, "async function scenarioInput(file, kind) {",
                     helper + "\nasync function scenarioInput(file, kind) {")
    source = replace(source, "    : /(?:^|\\/)focus(?:es)?\\.json$/i.test(e.name));",
                     """    : /(?:^|\\/)(?:focus(?:es)?|[^/]+_FOCUSES)\\.json$/i.test(e.name));
  if (kind === 'F') {
    const scoped = projectScope ? matches.filter(e => {
      const scope = scopeOfPath(e.name, 'F');
      return scope?.tag === projectScope.tag && (!scope.map || !projectScope.map || scope.map === projectScope.map);
    }) : matches.filter(e => /_FOCUSES\\.json$/.test(e.name));
    if (scoped.length === 1) matches.splice(0, matches.length, scoped[0]);
    else if (scoped.length > 1) fail('ZIP 里有多个剧本国策文件，请从顶部打开剧本 ZIP。');
    else if (projectScope) matches.splice(0, matches.length, ...matches.filter(e => !/_FOCUSES\\.json$/.test(e.name)));
  }""")
    source = replace(source, "  return setOrigin(new File(chunks, entry.name.split('/').pop()),entry.name);",
                     """  const result = new File(chunks, entry.name.split('/').pop());
  if (kind === 'F') result.studioPath = entry.name;
  return setOrigin(result,entry.name);""")
    if checks:
        source = replace(source, "if(!data.trees)fail('请选择国策树 JSON');", "baseChecks(data);")
        source = replace(source, ".filter(([k,v])=>!k.startsWith('__')||Array.isArray(v))", ".filter(([,v])=>Array.isArray(v))")
        source = replace(source, "F=data;originals.set(F,", "const importedName=importFocusScope(f);baselineKinds={...baselineKinds,F:undefined};F=data;originals.set(F,")
    else:
        source = replace(source, "baseChecks(data);F=data;", "baseChecks(data);const importedName=importFocusScope(f);baselineKinds={...baselineKinds,F:undefined};F=data;")
    source = replace(source, "fName=f.name;", "fName=importedName;")
    if checks:
        source = replace(source, "M=m;cal.setOrigin('');originals.set(M,new Uint8Array(raw));",
                         "const importedName=importedEventName(f);M=m;cal.setOrigin('');originals.set(M,new Uint8Array(raw));")
    else:
        source = replace(source, "else{M=fileModel(new Uint8Array(raw),schema);cal.setOrigin",
                         "else{const parsed=fileModel(new Uint8Array(raw),schema),importedName=importedEventName(f);M=parsed;cal.setOrigin")
    source = replace(source, "eName=f.name;", "eName=importedName;baselineKinds={...baselineKinds,E:undefined};")
    source = replace(source, "root=Wire.parse(await cand[0].async('uint8array')).root;",
                     "checkProjectScope(scopeOfPath(cand[0].name),cand[0].name.split('/').pop());root=Wire.parse(await cand[0].async('uint8array')).root;")
    source = replace(source, "if(root.d.name!==P+'Scenario_GameData'||",
                     "checkProjectScope(null,key);if(root.d.name!==P+'Scenario_GameData'||")
    if checks:
        source = replace(source, "const tag=input(dialog,'剧本目录名',M ? eventScenario() : scenarioInfo.key,null);",
                         "const tag=input(dialog,'剧本目录名',projectScope?.tag||(M?eventScenario():scenarioInfo.key),null);tag.readOnly=!!projectScope;")
        source = replace(source, "eName=id+'_E';editedE=true;",
                         "eName=id+'_E';baselineKinds={...baselineKinds,E:projectScope?undefined:'new'};editedE=true;")
    start = source.index("function focusJSON(data) {")
    end = source.index("\n\nconst originals", start)
    source = source[:start] + """function focusJSON(data) {
  return JSON.stringify(data,null,2);
}""" + source[end:]
    source = replace(source, "of:F&&originals.get(F),oe:M&&originals.get(M),path:",
                     "scope:projectScope,baselines:baselineKinds,of:F&&originals.get(F),oe:M&&originals.get(M),path:")
    source = replace(source, "F=f;M=m;fName=state.fName||'focuses.json';",
                     "F=f;M=m;projectScope=restoreProjectScope(state);baselineKinds=state.baselines||{};fName=projectScope?focusName(projectScope):state.fName||'focuses.json';")
    source = replace(source, "else for(const suf of ['','_PD','_C','_A'])if(tail===tag+suf)",
                     "else for(const suf of ['','_PD','_C','_A','_CONTENT.json','_FOCUSES.json'])if(tail===tag+suf)")
    source = replace(source, "if(/_E$/i.test(base(e))||/_PD$/.test(base(e))){",
                     """if (/_FOCUSES\\.json$/.test(base(e))) {
    const tag=base(e).slice(0,-'_FOCUSES.json'.length),folder=e.name.slice(0,-base(e).length);
    add(e,tag,folder,'','_FOCUSES.json');continue;
   }
   if(/_E$/i.test(base(e))||/_PD$/.test(base(e))){""")
    start = source.index("  const matches=entries.filter(e=>/^(?:focus|focuses)")
    end = source.index("  baseChecks(f);if(efile)fileModel(efile,schema);", start)
    source = source[:start] + """  const scope=Object.values(o.docs).some(Boolean)?{map:o.map||'',tag:o.tag}:null;
  let total=0;async function read(e){if(!e)return null;const size=e._data?.uncompressedSize||0;if(size>128*1024*1024||(total+=size)>160*1024*1024)throw Error('所选剧本文件过大 · '+e.name);return await e.async('uint8array')}
  const {entry,raw:ofile,doc:f}=await scopedFocus(selectFocus(entries,o.folder,o.tag,scope),read);
  const efile=await read(o.docs.E);
  if(!entry&&!Object.values(o.docs).some(Boolean))throw Error('压缩包中未找到国策、事件或剧本主文件');
""" + source[end:]
    source = replace(source, "f:JSON.stringify(f),e:efile||newEventBytes(),of:ofile,oe:efile,df:false,de:false,fName:'focuses.json',",
                     "scope,baselines:zipBaselines(o,entry,o.docs.E),f:JSON.stringify(f),e:efile||(scope?newEventBytes():null),of:ofile,oe:efile,df:false,de:false,fName:focusName(scope),")
    source = replace(source, """ const initial=parsedPath(M&&scenarioInfo.paths.get(M)||''),raw=eventScenario(),base=input(dlg,'地图目录',initial?.[1]||ds[0]?.map||'Earth'),scenario=input(dlg,'剧本目录',initial?.[2]||ds[0]?.scenario||raw);""",
                     """ const initial=parsedPath(M&&scenarioInfo.paths.get(M)||''),raw=eventScenario(),scope=projectScope;
 const base=input(dlg,'地图目录',scope?.map||initial?.[1]||ds[0]?.map||'Earth'),scenario=input(dlg,'剧本目录',scope?.tag||initial?.[2]||ds[0]?.scenario||raw);
 const hasScope=()=>!!(scope||initial||ds.length||scenario.value);
 if(scope?.map)base.readOnly=true;
 if(scope?.tag)scenario.readOnly=true;""")
    source = replace(source, "eName:o.tag+'_E',country:o.tag,tags,docs",
                     "eName:scope?o.tag+'_E':'',country:scope?o.tag:'',name:o.tag,tags,docs")
    source = replace(source, "entries.filter(e=>!e.name.includes('/scenarios/')||e.name.startsWith(o.folder)).map",
                     """entries.filter(e=>(!e.name.includes('/scenarios/')||e.name.startsWith(o.folder))
   &&(e.name!==o.folder+'preview.png'||hasScenarioPreviewIcon(f))).map""")
    source = replace(source, "r.k==='F'?'assets/frontline/focuses.json':r.k==='E'",
                     "r.k==='F'?(hasScope()?scopeRoot(base.value,scenario.value)+focusName({tag:scenario.value}):'assets/frontline/focuses.json'):r.k==='E'")
    source = replace(source, "needsMap=selected.some(r=>r.k!=='F');",
                     "needsMap=selected.length>0;")
    source = replace(source, "if(rows().some(r=>r.k!=='F')&&(!safePart(map)||!safePart(tag)))",
                     "if((hasScope()||rows().some(r=>r.k!=='F'))&&(!safePart(map)||!safePart(tag)||scope&&((scope.map&&scope.map!==map)||scope.tag!==tag)))")
    source = replace(source, " if(!backup)for(const [asset,raw] of await parent.workbench.exportArt",
                     """ if(!backup&&hasScope())await addBaselines(z,selected,map,tag);
 if(!backup)for(const [asset,raw] of await parent.workbench.exportArt""")
    source = replace(source, """ const m=path.match(/(?:^|\\/)((?:frontline\\/focuses\\/|game\\/(?:leadersIMG|leaders)\\/|(?:gfx|UI)\\/events\\/|map\\/[^/]+\\/(?:scenarios\\/[^/]+\\/events\\/|cities\\/|province_names\\/)).+)$/);""",
                     """ const m=path.match(/(?:^|\\/)((?:frontline\\/(?:focuses|focus392)\\/|game\\/(?:leadersIMG|leaders)\\/|(?:gfx|UI)\\/events\\/|map\\/[^/]+\\/(?:scenarios\\/[^/]+\\/|cities\\/|province_names\\/)).+)$/);""")
    if not checks:
        source = replace(source, "图片放入 assets/frontline/focuses/。可填写文件名，如 industry.png；图集可写 atlas00.png#12。",
                         "共享图标位于 assets/frontline/focuses/。剧本内图标可用 scenario/ 相对路径；图集可写 atlas00.png#12。")
    source = replace(source, "p.slice('frontline/'.length):k==='event'",
                     "projectHost.focusArtReference(p):k==='event'")
    source = replace(source, "projectAPI.artContext=()=>({path:M&&scenarioInfo.paths.get(M)||'',scenario:scenarioInfo.key||eventScenario()});",
                     "projectAPI.artContext=()=>({path:M&&scenarioInfo.paths.get(M)||'',scope:projectScope,scenario:scenarioInfo.key||eventScenario()});")
    return frame_map(source, HERE, replace) if checks else source


def parent(source):
    source = replace(source, "'oe','path','country'", "'oe','path','country','scope','baselines'")
    source = replace(source, """ if(kind==='focus')return ['frontline/'+ref.split('#')[0]];""",
                     """ if(kind==='focus'){
  const path=ref.split('#')[0],root=focusArtRoot();
  if(path.startsWith('focuses/scenario/'))return root?[root+path.slice('focuses/scenario/'.length)]:[];
  const suffix=path.replace(/^(?:focuses|focus392)\\//,'');
  return /(?:^|\\/)atlas[^/]*\\.png$/i.test(suffix)
   ? (root?['frontline/focus392/'+suffix,'frontline/focuses/'+suffix]:['frontline/focuses/'+suffix,'frontline/focus392/'+suffix])
   : ['frontline/'+path];
 }""")
    source = replace(source, "function imagePaths(kind,ref){",
                     """function focusArtRoot(){
 const scope=api(tab)?.artContext?.()?.scope;
 return scope?.map?'map/'+scope.map+'/scenarios/'+scope.tag+'/':'';
}
function imagePaths(kind,ref){""")
    source = replace(source, "k.startsWith('frontline/focuses/')", """(k.startsWith('frontline/focuses/')||k.startsWith('frontline/focus392/')||
  (focusArtRoot()&&k.startsWith(focusArtRoot())&&!k.startsWith(focusArtRoot()+'events/')))""")
    source = replace(source, " resolveArt(kind,ref){",
                     """ focusArtReference(path){const root=focusArtRoot();return root&&path.startsWith(root)?'scenario/'+path.slice(root.length):path.slice('frontline/'.length)},
 resolveArt(kind,ref){""")
    return source


def build(apk, output):
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    if digest != APK_SHA256:
        raise ValueError(f"Unsupported Studio APK SHA-256 {digest}")
    with zipfile.ZipFile(apk) as archive:
        original = archive.read(ASSET).decode("utf-8")
    candidate = parent(original)
    checks = None
    for key in ("focus", "events"):
        pattern = rf'(<script id="page-{key}" type="application/octet-stream">)([^<]+)(</script>)'
        match, = re.finditer(pattern, candidate)
        source = base64.b64decode(match[2], validate=True).decode("utf-8")
        document = base64.b64encode(frame(source, checks).encode("utf-8")).decode("ascii")
        if key == "focus":
            checks = "".join(line + "\n" for line in source.splitlines()
                             if line.startswith(("function jsonObject(", "function baseChecks(")))
            if checks.count("\n") != 2:
                raise ValueError("Could not locate the Studio 1.11 focus validator")
        candidate = candidate[:match.start(2)] + document + candidate[match.end(2):]
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(candidate.encode("utf-8"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    build(args.apk, args.output)
