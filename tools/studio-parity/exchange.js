function studioMappedName(doc, target) {
  const suffix=studioSuffix(doc.name,doc.scenario);
  if (suffix===undefined) throw Error('剧本分片的名称与来源不符 · '+doc.name);
  return studioName(suffix,target);
}
function studioProjectExchange(copy) {
  const derived=projectScope?.derivation;
  if(copy?.mode==='update-existing'||!copy&&derived?.mode==='existing-only')return null;
  return copy||(!derived?null:{...derived,workspaceTag:projectScope.tag});
}
projectAPI.derivedPublishPlan=()=>projectScope?.derivation||(projectScope?.handoffWarning
  ?{mode:'existing-only',map:projectScope.map,tag:projectScope.tag,warning:projectScope.handoffWarning}:null);

function studioCopyPart(copy,doc) {
  const suffix=studioSuffix(doc.name,doc.scenario);
  return suffix===''||suffix==='_PD'||copy.firstParts?.includes(suffix)||
    !sameBytes(doc.bytes,doc.original)||suffix?.startsWith('events/');
}
function studioUnrebasedEventSidecar(suffix) {
  return suffix?.startsWith('events/')&&!studioFlatEventFiles.has(suffix.slice(7));
}
function studioExchangeDocuments(copy, fallback) {
  if(!copy?.workspaceTag) {
    // 修改包以载入时的原稿为基线。上次导出只说明写出成功，并不表示游戏已合并。
    const files=new Set(fallback), main=studioDoc('');
    const required=new Set(main?.countrySlots?['',...(main.countryRequired||[])]:[]);
    for(const suffix of ['_C','_Zetvl'])if(files.has(studioDoc(suffix))) {
      required.add('_C');required.add('_Zetvl');
    }
    for(const suffix of required) {
      if(suffix==='events/_E'||suffix==='_FOCUSES.json')continue;
      const doc=studioDoc(suffix);
      if(doc&&!doc.readOnly&&(suffix===''||!sameBytes(doc.bytes,doc.original)))files.add(doc);
    }
    return [...files];
  }
  return [...provinceProject.docs.values()].filter(doc=>!doc.readOnly&&(
    copy.mode==='new-edited'||studioCopyPart(copy,doc)));
}
function studioExchangeOpeningChanged(copy,k,dirty) {
  if(copy?.mode==='new-edited')return true;
  if(!copy?.workspaceTag&&studioDoc('')?.countryRequired?.includes(k==='F'?'_FOCUSES.json':'events/_E'))return true;
  if(!copy?.workspaceTag||dirty)return dirty;
  if(copy.firstParts?.includes(k==='F'?'_FOCUSES.json':'events/_E'))return true;
  const model=k==='E'?M:F, original=originals.get(model);
  if(!original)return false;
  if(k==='F')return JSON.stringify(globalPresetData.gameJSON(original))!==currentJSON();
  return !sameBytes(exportEvent(fileModel(original,schema),true),currentBytes());
}
function studioCreationSlots(intent, local) {
  if(!intent?.handoffSlots)return local;
  return local?intent.handoffSlots.map(id=>id?local[id-1]:0):intent.handoffSlots;
}
async function studioHandoffIntent(source) {
  const intent=projectScope?.derivation;
  if(!intent)return null;
  const {mode,sourceTag}=intent;
  const local=studioDoc('')?.countrySlots;
  const handoffSlots=studioCreationSlots(intent,local);
  if(mode==='new-edited')return {mode,sourceTag,scenario:intent.scenario,handoffSlots:handoffSlots||[1]};
  const donor=intent.donor||projectHost.projects?.current()?.sourceHash;
  if(mode!=='copy'||!studioHandoffDigest(donor)||!source.entries.length)return {mode:'existing-only',sourceTag};
  const base=intent.base||Object.create(null);
  const known=['_FOCUSES.json','events/_E'];
  for(const doc of provinceProject.docs.values())if(!doc.readOnly)known.push(studioSuffix(doc.name,doc.scenario));
  if(!intent.base)for(const suffix of known) {
    const doc=studioDoc(suffix);
    base[suffix]=doc?.original&&!studioUnrebasedEventSidecar(suffix)?await studioExchangeDigest(doc.original):null;
  }
  if(!studioHandoffDigest(base[''])||!studioHandoffDigest(base._PD))return {mode:'existing-only',sourceTag};
  const firstParts=known.filter(suffix=>{
    if(suffix==='_FOCUSES.json'||suffix==='events/_E')
      return studioExchangeOpeningChanged({...intent,workspaceTag:source.tag},suffix==='_FOCUSES.json'?'F':'E',suffix==='_FOCUSES.json'?editedF:editedE);
    return studioCopyPart(intent,studioDoc(suffix));
  });
  const oldCivs=of(Wire.parse(studioDoc('').original).root,'lCivsTags').length;
  return {mode,sourceTag,donor,base,firstParts,handoffSlots:handoffSlots||Array.from({length:oldCivs},(_,index)=>index+1)};
}
function studioCountryBatch(selected) {
  const main=studioDoc('');
  const present=new Set(selected.map(row=>row.k==='F'?'_FOCUSES.json':row.k==='E'?'events/_E':studioSuffix(row.doc.name,row.doc.scenario)));
  if(present.has('_C')!==present.has('_Zetvl')) {
    const linked=['_C','_Zetvl'].every(s=>{
      const doc=studioDoc(s);
      return doc&&!sameBytes(doc.bytes,doc.original);
    });
    if(linked)throw Error('核心与历史覆盖均有修改，请一并勾选 _C 和 _Zetvl。');
  }
  if (!main?.countrySlots) return null;
  const required=new Set(['',...(main.countryRequired||[])]);
  if (![...present].some(s=>required.has(s))) return null;
  const missing=[...required].filter(s=>{
    const doc=studioDoc(s);
    return doc && (s==='' || !sameBytes(doc.bytes,doc.original)) && !present.has(s);
  });
  if (missing.length) throw Error('国家编号已变动，请一并勾选 '+missing.map(s=>studioName(s,projectScope.tag)).join('、'));
  return main.countrySlots;
}
function studioIsBlockedGameFocusPath(path, root) {
  const normalized=String(path||'').replace(/^\/+/,'');
  if (/^(?:assets\/)?frontline\/focus(?:es)?\.json$/i.test(normalized)) return true;
  if (root && normalized.startsWith(root)) {
    const tail=normalized.slice(root.length);
    if (/^focus(?:es)?\.json$/i.test(tail)) return true;
  }
  return false;
}
function studioStripGameFocusConflicts(zip, selected, map, tag) {
  const root=studioHandoffRoot(map,tag);
  for (const name of Object.keys(zip.files)) {
    if (!zip.files[name].dir && studioIsBlockedGameFocusPath(name,root)) zip.remove(name);
  }
  for (let i=selected.length-1; i>=0; i--) {
    if (studioIsBlockedGameFocusPath(selected[i]?.path,root)) selected.splice(i,1);
  }
}
async function studioBaselines(zip,selected,map,tag,copy) {
  studioStripGameFocusConflicts(zip,selected,map,tag);
  const localSlots=studioCountryBatch(selected);
  const ownersPath=studioHandoffRoot(map,tag)+studioName('_PD',tag);
  if (localSlots && !selected.some(row=>row.path===ownersPath)) {
    const doc=studioDoc('_PD');
    if (!doc?.bytes) throw Error('国家编号已变动，缺少省份归属表。');
    zip.file(ownersPath,doc.bytes);
    selected.push({doc,path:ownersPath});
  }
  const slots=studioCreationSlots(copy,localSlots);
  if(copy?.mode==='new-edited') {
    const prefix='assets/map/'+map+'/scenarios/'+tag+'/';
    if(!zip.file(prefix+tag)||!zip.file(prefix+tag+'_PD'))
      throw Error('首次导入空白项目，必须勾选剧本主档和省份归属表。');
    const files=Object.create(null);
    for(const entry of Object.values(zip.files))if(!entry.dir)
      files[entry.name]=await studioExchangeDigest(await entry.async('uint8array'));
    zip.file('studio-base.json',JSON.stringify({version:2,mode:'new-edited',map,tag,
      sourceTag:copy.sourceTag,scenario:copy.scenario,files,...(slots?{countrySlots:slots}:{})},null,2));
    return;
  }
  if(copy?.workspaceTag&&copy.mode==='copy') {
    const prefix=studioHandoffRoot(map,tag);
    if(!zip.file(prefix+tag)||!zip.file(prefix+tag+'_PD'))
      throw Error('首次导入副本，必须勾选剧本主档和省份归属表以核对原模板。');
  }
  if (!copy && !slots && !selected.some(r=>r.doc && !r.doc.original)) {
    return addBaselines(zip,selected,map,tag);
  }
  const files=Object.create(null);
  for (const row of selected) {
    const suffix=row.k==='F'?'_FOCUSES.json':row.k==='E'?'events/_E':studioSuffix(row.doc.name,row.doc.scenario);
    if(copy?.base) {
      files[row.path]=Object.hasOwn(copy.base,suffix)?copy.base[suffix]:null;
      continue;
    }
    const model=row.k==='E'?M:F;
    const source=row.doc ? row.doc.original : baselineKinds[row.k]==='original'?originals.get(model):null;
    const trusted=row.doc || baselineKinds[row.k]==='new' || baselineKinds[row.k]==='original';
    if (!trusted && (copy || slots)) throw Error('缺少文件来源，请重新打开游戏导出的完整剧本 · '+row.path);
    if (!trusted) continue;
    const unrebased=copy&&studioUnrebasedEventSidecar(suffix);
    files[row.path]=source&&!unrebased?await studioExchangeDigest(source):null;
  }
  if(copy) {
    const source=projectHost.projects?.source?projectHost.projects.source():projectHost.scenarioRuleExportSource;
    const destination=studioHandoffRoot(map,tag);
    const focusArt='assets/frontline/focuses/scenario/';
    const assets='assets/';
    for(const entry of Object.values(zip.files)) {
      if(entry.dir||Object.hasOwn(files,entry.name))continue;
      const path=entry.name;
      let relative=null;
      if(path.startsWith(destination))relative=path.slice(destination.length);
      else if(path.startsWith(focusArt))relative=path.slice(focusArt.length);
      else if(path.startsWith(assets))relative='studio-assets/'+path.slice(assets.length);
      const original=relative&&source?.entries?.find(item=>item.name===source.folder+relative);
      files[path]=original?await studioExchangeDigest(await original.async('uint8array')):null;
    }
  }
  const result=copy?{version:2,map,sourceTag:copy.sourceTag,tag,mode:'copy',files}:{version:1,map,tag,files};
  if (slots) result.countrySlots=slots;
  zip.file('studio-base.json',JSON.stringify(result,null,2));
}
