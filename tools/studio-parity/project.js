const studioEncoder = new TextEncoder();
const studioDecoder = new TextDecoder('utf-8', {fatal:true});
const studioCoreNames = {
  '':'Scenario_GameData', '_PD':'Scenario_GameData_Province2',
  '_A':'Scenario_GameData_Armies', '_C':'Province_Cores_GameData'
};
const studioAdditional = new Set([
  '_D', '_W', '_HRE', '_Zetvl', '_PB', '_INFO.json', 'preview.png',
  '_PROVINCES.json', '_RAIL.json', '_BOOKMARK.json', '_COMMANDERS.json', '_CONTENT.json', '_RULES.json', '_COMPAT.json', '_RESEARCH.json', '_NAVY.json', '_ECONOMY.json'
]);
const studioJavaTypes = {
  ...studioCoreNames, '_D':'Scenario_GameData_Diplomacy2', '_W':'Scenario_WastelandProvinces_GameData',
  '_HRE':'HolyRomanEmpire_GameData', '_Zetvl':'Save_Scenarios_Zetvl', '_PB':'ProvinceBuffs_GameData'
};
function studioName(suffix, tag) {
  if (suffix === 'preview.png') return suffix;
  if (suffix.startsWith('events/')) return 'events/' + tag + suffix.slice(7);
  return tag + suffix;
}
function studioSuffix(name, tag) {
  if (name === 'preview.png') return name;
  if (name.startsWith('events/' + tag + '_')) return 'events/' + name.slice(7 + tag.length);
  if (name === tag || name.startsWith(tag + '_')) return name.slice(tag.length);
}
function studioKey(suffix) {
  return studioCoreNames[suffix] || 'studio:' + suffix;
}
async function studioExtraFiles(project, entries, read, docs, scope) {
  if (!scope) return;
  if (!project.map && project.docs['']) {
    const main = docs.find(([key])=>key==='Scenario_GameData')?.[1];
    if (main) {
      const root = Wire.parse(main.bytes).root;
      const field = root.parts.find(p=>Object.hasOwn(p.vals,'depositsMapKey'));
      const hint = field?.vals.depositsMapKey?.s?.split(':');
      if (hint?.length > 1 && safePart(hint[0])) {
        scope.map = project.map = hint[0];
        for (const [,doc] of docs) doc.map = project.map;
      }
    }
  }
  const seen = new Set(docs.map(([key])=>key));
  for (const entry of entries) {
    const full = entry.name.replace(/^assets\//,'');
    const reference = /^(?:frontline\/(?:parties|political_rules)\.json$|game\/(?:Ages\.json$|civilizations(?:_editor)?\/Age_of_Civilizations$|ideologies(?:[./]|$)|Governments\.json$|pallets_of_civs_colors\/)|map\/[^/]+\/(?:data\/)?(?:regions|continents)(?:[./]|$))/.test(full);
    if (reference && !full.includes('/scenarios/')) {
      const key = 'reference:' + full;
      if (seen.has(key)) throw Error('资料文件重名 · '+entry.name);
      seen.add(key);
      const bytes = await read(entry);
      docs.push([key,{name:full, bytes,original:bytes,saved:bytes,readOnly:true}]);
      continue;
    }
    if (!entry.name.startsWith(project.folder)) continue;
    const name = entry.name.slice(project.folder.length);
    const suffix = studioSuffix(name,project.tag);
    if (!suffix || !(studioAdditional.has(suffix) || /^events\/_[A-Za-z0-9_-]+\.json$/.test(suffix))) continue;
    const key = studioKey(suffix);
    if (seen.has(key)) throw Error('剧本文件重名 · '+entry.name);
    seen.add(key);
    const bytes = await read(entry);
    if (studioJavaTypes[suffix] && Wire.parse(bytes).root.d?.name !== P+studioJavaTypes[suffix]) {
      throw Error('剧本文件与类型不符 · '+name);
    }
    docs.push([key,{name,bytes,original:bytes,saved:bytes,map:scope.map,scenario:scope.tag}]);
  }
}

function studioDoc(suffix) {
  if (suffix === 'events/_E' || suffix === '_FOCUSES.json') {
    if (!projectScope) return;
    const focus = suffix === '_FOCUSES.json', model = focus ? F : M;
    if (!model) return;
    const dirty = focus ? editedF : editedE;
    const original = originals.get(model) || null;
    const bytes = focus ? studioEncoder.encode(currentJSON()) : currentBytes();
    return {name:studioName(suffix,projectScope.tag),scenario:projectScope.tag,map:projectScope.map,
            bytes,original,saved:dirty?original:bytes};
  }
  return provinceProject.docs.get(studioKey(suffix));
}
function studioReference(path) {
  return provinceProject.docs.get('reference:'+path.replace(/^assets\//,''))?.bytes;
}
async function studioUseGlobalReferences() {
  await globalReady();
  if (!studioGlobal.archive) throw Error('请先在顶部的全局编辑器打开游戏 APK 或游戏资源 ZIP');
  const scope=projectScope, token=studioGlobal.token;
  if (!scope || !studioDoc('')) throw Error('请先打开完整剧本 ZIP');
  const game=new Set([
    'game/Governments.json', 'game/Ages.json', 'frontline/parties.json', 'frontline/political_rules.json',
    'game/civilizations/Age_of_Civilizations', 'game/civilizations_editor/Age_of_Civilizations'
  ]);
  const mapRoot=scope.map?'map/'+scope.map+'/':'';
  const paths=globalFiles().filter(path=>game.has(path) ||
    /^game\/pallets_of_civs_colors\/(?:[^/]+\/)?Age_of_Civilizations$/.test(path) ||
    mapRoot && path.startsWith(mapRoot) && /^(?:data\/)?(?:regions|continents)(?:[./]|$)/.test(path.slice(mapRoot.length)));
  const matches=await Promise.all(paths.map(async path=>[path,await globalRead(path)]));
  if (scope!==projectScope || token!==studioGlobal.token) throw Error('剧本或全局工作区已变化，请重新读取资料');
  const next=new Map(provinceProject.docs);
  const used=new Set();
  let loaded=0,reused=0;
  for (const [path,bytes] of matches) {
    if (!bytes) continue;
    const key='reference:'+path, current=next.get(key);
    used.add(key);
    if (current && current.referenceOrigin!=='global') { reused++; continue; }
    if (current && sameBytes(current.bytes,bytes)) { reused++; continue; }
    next.set(key,{name:path,bytes,original:bytes,saved:bytes,readOnly:true,referenceOrigin:'global'});
    loaded++;
  }
  let removed=0;
  for (const [key,doc] of next) if (doc.referenceOrigin==='global' && !used.has(key)) {
    next.delete(key);removed++;
  }
  if (loaded||removed) {
    provinceProject.docs=next;
    projectHost.changed(window);
  }
  return {loaded,reused,removed};
}
function studioGraph(suffix) {
  const doc = studioDoc(suffix);
  if (!doc) throw Error('剧本中缺少 '+studioName(suffix,projectScope?.tag||''));
  return Wire.parse(doc.bytes);
}

const studioHistory = [];
function studioDocumentSnapshot(docs) {
  return new Map([...docs]
    .filter(([,doc])=>!doc.readOnly)
    .map(([key,doc])=>[key,{bytes:doc.bytes.slice(),saved:doc.saved?.slice()||null}]));
}
function studioOpeningSnapshot() {
  return {events:currentBytes()?.slice() || null, focuses:currentJSON(),
          eventDirty:editedE, focusDirty:editedF};
}
function studioSaveMany(entries, options={}) {
  if (!projectScope || !studioDoc('')) throw Error('请先打开包含主文件的剧本 ZIP');
  const next = new Map(provinceProject.docs);
  let special, previous, any = false;
  for (const [suffix,bytes] of entries) {
    if (suffix === 'preview.png' && bytes === null) {
      const current = studioDoc(suffix);
      if (!current) continue;
      if (current.original || current.saved) throw Error('请恢复已载入的原预览图');
      next.delete(studioKey(suffix));
      any=true;
      continue;
    }
    if (!(bytes instanceof Uint8Array) || !bytes.length) throw Error('剧本修改没有有效内容 · '+suffix);
    if (suffix !== 'events/_E' && suffix !== '_FOCUSES.json' && !Object.hasOwn(studioCoreNames,suffix)
        && !studioAdditional.has(suffix) && !/^events\/_[A-Za-z0-9_-]+\.json$/.test(suffix)) {
      throw Error('不支持的剧本文件 · '+suffix);
    }
    const current = studioDoc(suffix);
    if (current && sameBytes(current.bytes,bytes)) continue;
    if (suffix === 'events/_E' || suffix === '_FOCUSES.json') {
      if (!previous) { previous = projectState(); special = {...previous}; }
      if (suffix === 'events/_E') {
        fileModel(bytes,schema);
        special.e=bytes; special.de=true;
      } else {
        special.f=studioDecoder.decode(bytes);
        baseChecks(JSON.parse(special.f)); special.df=true;
      }
    } else {
      const info=current||{name:studioName(suffix,projectScope.tag),map:projectScope.map,scenario:projectScope.tag,original:null,saved:null};
      const replacement=info.saved && sameBytes(bytes,info.saved) ? info.saved : bytes;
      next.set(studioKey(suffix),{...info,bytes:replacement});
    }
    any=true;
  }
  if (options.countrySlots) {
    const info=next.get(studioKey(''));
    next.set(studioKey(''),{...info,countrySlots:[...options.countrySlots],countryRequired:[...new Set(options.required||[])]});
    any=true;
  }
  if (!any) return false;
  const changedMain = next.get(studioKey('')) !== studioDoc('');
  let tags;
  if (changedMain) tags=of(Wire.parse(next.get(studioKey('')).bytes).root,'lCivsTags').map(t=>t.s);
  if (special) { if (tags) special.tags=tags; receive(special); }
  studioHistory.push({
    before:new Map(Array.from(provinceProject.docs, ([key, doc]) => [key, {...doc}])),
    after:studioDocumentSnapshot(next), state:previous, opening:studioOpeningSnapshot()
  });
  if (studioHistory.length>12) studioHistory.shift();
  provinceProject.docs=next;
  if (tags) scenarioInfo.tags=tags;
  provinceProject.undo=[]; provinceProject.epoch++;
  projectHost.changed(window);
  return true;
}
function studioSave(suffix,bytes) {
  return studioSaveMany(new Map([[suffix,bytes]]));
}
function studioUndo() {
  const last=studioHistory.at(-1);
  if (!last) return false;
  const documents=provinceProject.docs, opening=studioOpeningSnapshot();
  const editable=[...documents.values()].filter(doc=>!doc.readOnly);
  if (last.after.size!==editable.length || [...last.after].some(([key, saved])=>{
    const current=documents.get(key);
    return !current || !sameBytes(current.bytes,saved.bytes) || !sameBytes(current.saved||null,saved.saved);
  }) || opening.focuses!==last.opening.focuses || !sameBytes(opening.events,last.opening.events)
      || opening.focusDirty!==last.opening.focusDirty || opening.eventDirty!==last.opening.eventDirty) {
    throw Error('此后已有编辑或导出，请先保留当前版本');
  }
  studioHistory.pop();
  if (last.state) receive(last.state);
  const restored=new Map([...last.before].filter(([,doc])=>!doc.readOnly));
  for (const [key,doc] of documents) if (doc.readOnly) restored.set(key,doc);
  provinceProject.docs=restored;
  const main=studioDoc('');
  if (main) scenarioInfo.tags=of(Wire.parse(main.bytes).root,'lCivsTags').map(t=>t.s);
  provinceProject.undo=[]; provinceProject.epoch++;
  projectHost.changed(window);
  return true;
}
