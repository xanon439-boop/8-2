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
const studioFlatEventFiles = new Set([
  '_E', '_E.json', '_KR399f.json', '_KR399g.json', '_KR_event_archive.json',
  '_KR_event_hooks.json', '_equivalent_events.json'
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
function studioScenarioArchivePath(name,tag) {
  return name.startsWith(tag)&&studioFlatEventFiles.has(name.slice(tag.length))?'events/'+name:name;
}
function studioDiscoverScenarioProjects(entries) {
  const projects=new Map(), claimed=new Set();
  const candidates=entries.filter(entry=>!studioSharedArchiveFile(entry.name));
  const paths=new Map(candidates.map(entry=>[entry.name,entry]));
  const anchors=['','_PD','_C','_A','_CONTENT.json','_FOCUSES.json','_INFO.json'];
  function add(entry,tag,folder,map,key) {
    if(!safePart(tag)||map&&!safePart(map))throw Error('地图或剧本目录名无效 · '+entry.name);
    const id=JSON.stringify([folder,tag]);
    if(!projects.has(id))projects.set(id,{id,tag,folder,map,docs:{}});
    const project=projects.get(id);
    if(project.docs[key]&&project.docs[key]!==entry)throw Error('剧本文件重名 · '+entry.name);
    project.docs[key]=entry;
  }
  function keyOf(name,tag) {
    if(name===tag+'_E'||name==='events/'+tag+'_E')return 'E';
    return anchors.find(suffix=>name===tag+suffix);
  }
  function location(name) {
    const scoped=/(?:^|\/)(?:map\/([^/]+)\/|(Earth)\/)?scenarios\/([^/]+)\/(.+)$/.exec(name);
    if(scoped) {
      const [,map,earth,tag,tail]=scoped;
      return {folder:name.slice(0,-tail.length),map:map||earth||'',tag,tail};
    }
    const tail=name.slice(name.lastIndexOf('/')+1);
    return {folder:name.slice(0,-tail.length),map:'',tail};
  }
  // A main/owners pair establishes identity before a filename can be treated as a sidecar.
  const paired=[];
  for(const entry of candidates) {
    const owners=paths.get(entry.name+'_PD');
    if(!owners)continue;
    const {folder,map,tail}=location(entry.name);
    if(!safePart(tail))continue;
    paired.push({entry,owners,folder,map,tag:tail});
  }
  // When a sidecar also has a matching suffix, the outermost complete pair owns it.
  paired.sort((a,b)=>a.tag.length-b.tag.length);
  for(const {entry,owners,folder,map,tag} of paired) {
    if(claimed.has(entry))continue;
    add(entry,tag,folder,map,'');
    add(owners,tag,folder,map,'_PD');
    claimed.add(entry);
    claimed.add(owners);
  }
  for(const entry of candidates) {
    if(claimed.has(entry))continue;
    const {folder,map,tag,tail}=location(entry.name);
    if(tag) {
      const key=keyOf(tail,tag);
      if(key!==undefined) {
        add(entry,tag,folder,map,key);
        continue;
      }
      if(tail.includes('/')&&!tail.startsWith('events/'))continue;
    }
    const loose=/^(.+)(_FOCUSES\.json|_CONTENT\.json|_INFO\.json|_PD|_E)$/.exec(tail.replace(/^events\//,''));
    if(!loose)continue;
    const [,looseTag,key]=loose;
    const root=key==='_E'?folder.replace(/(?:^|\/)events\/$/,match=>match.startsWith('/')?'/':''):folder;
    add(entry,looseTag,root,map,key==='_E'?'E':key);
  }
  return [...projects.values()];
}

async function studioNameScenarioOptions(projects) {
  await Promise.all(projects.map(async project=>{
    const info=project.docs['_INFO.json'];
    if(!info)return;
    try {
      if(info._data?.uncompressedSize>256*1024)throw Error('超过选择器可读取的 256 KiB');
      const row=jsonDocument(await info.async('uint8array'))?.Data_Scenario_Info?.[0];
      if(!row||typeof row!=='object'||Array.isArray(row))throw Error('缺少 Data_Scenario_Info 首条记录');
      if(row.Name!=null&&typeof row.Name!=='string')throw Error('剧本名称不是文本');
      if(row.Name)project.title=row.Name.trim().replace(/\s+/g,' ').slice(0,120);
    } catch(error) {
      project.infoWarning=info.name+' · '+error.message;
    }
  }));
  return projects;
}

function studioReferencePath(full) {
  return !full.includes('/scenarios/')&&
    /^(?:frontline\/(?:parties|political_rules|focus(?:es)?|focus392\/catalog)\.json$|game\/(?:Ages\.json$|civilizations(?:_editor)?\/Age_of_Civilizations$|ideologies(?:[./]|$)|Governments\.json$|pallets_of_civs_colors\/)|map\/[^/]+\/(?:data\/)?(?:regions|continents)(?:[./]|$))/.test(full);
}

function studioSharedArchiveFile(name) {
  const path=name.replace(/^assets\//,'');
  return studioReferencePath(path)||
    (/^(?:frontline\/(?:focuses|focus392)\/|game\/(?:leaders|leadersIMG)\/|(?:gfx|UI)\/events\/)/.test(path)&&
      cleanArtPath(path)===path);
}

function studioAttachmentWarning(paths) {
  if(!paths.length)return '';
  const summary=paths.slice(0,3).join('、')+(paths.length>3?' 等 '+paths.length+' 项':'');
  return '原包同目录含多个剧本，未带入归属不明的附件：'+summary+'。请放到独立剧本目录后重新打开。';
}

function studioScenarioVisibleEntries(entries,project,projects,ambiguous=[]) {
  const peers=projects.filter(other=>other.folder===project.folder)
    .sort((a,b)=>b.tag.length-a.tag.length);
  const nested=projects.filter(other=>other!==project&&other.folder&&other.folder!==project.folder);
  return entries.filter(entry=>{
    const name=entry.name;
    if(/(?:^|\/)scenarios\/[^/]+\//.test(name)&&
       (!project.folder||!name.startsWith(project.folder)))return false;
    if(nested.some(other=>name.startsWith(other.folder)&&
       (!name.startsWith(project.folder)||other.folder.length>project.folder.length)))return false;
    if(peers.length<2||!name.startsWith(project.folder))return true;
    const relative=name.slice(project.folder.length);
    if(!project.folder&&studioSharedArchiveFile(relative))return true;
    for(const part of relative.split('/')) {
      const owner=peers.find(({tag})=>part===tag||part.startsWith(tag+'_'));
      if(owner)return owner===project;
    }
    if(!['Age_of_Civilizations','studio-base.json',studioHandoffName].includes(relative))ambiguous.push(relative);
    return false;
  });
}

async function studioCollectScenarioArt(entries,project,scope) {
  const scopedMedia=[],aliases=new Map();
  const originalArt=entries.flatMap(entry=>{
    const local=scope?.map&&entry.name.startsWith(project.folder);
    let path=entry.name;
    if(local) {
      const relative=path.slice(project.folder.length);
      const art=cleanArtPath(path);
      const shared=!project.folder&&art&&(path===art||path==='assets/'+art)&&!art.includes('/scenarios/');
      if(!shared)path=scopeRoot(scope.map,scope.tag)+relative;
      if(relative==='preview.png')return [];
      const media=/^studio-assets\/((?:frontline\/(?:focuses|focus392)|game\/(?:leaders|leadersIMG)|(?:gfx|UI)\/events)\/.+)$/.exec(relative)?.[1];
      if(media&&cleanArtPath(media)) {
        scopedMedia.push({path:media,size:entry._data?.uncompressedSize||0,entry});
        const localPath=cleanArtPath(path);
        if(localPath)aliases.set(localPath,media);
        return [];
      }
    }
    return [{path,size:entry._data?.uncompressedSize||0,entry}];
  });
  const art=await collectArt([...originalArt,...scopedMedia],item=>item.entry.async('uint8array'));
  const files=new Map(art.files);
  for(const [path,key] of aliases)if(files.has(key))files.set(path,files.get(key));
  return {...art,files:[...files]};
}
const studioHandoffName='studio-project.json';
const studioHandoffKind='aoc2-studio-project';
const studioHandoffDigest=value=>typeof value==='string'&&/^[0-9a-f]{64}$/.test(value);
const studioHandoffObject=value=>value!==null&&typeof value==='object'&&!Array.isArray(value);
const studioHandoffRoot=(map,tag)=>'assets/map/'+map+'/scenarios/'+tag+'/';
async function studioExchangeDigest(bytes) {
  if(!globalThis.crypto?.subtle)throw Error('当前 WebView 不支持文件校验。请更新 Android System WebView 后再操作。');
  const sum=new Uint8Array(await crypto.subtle.digest('SHA-256',bytes));
  return Array.from(sum,b=>b.toString(16).padStart(2,'0')).join('');
}
function studioHandoffSuffix(value) {
  return typeof value==='string'&&(Object.hasOwn(studioCoreNames,value)||studioAdditional.has(value)||
    value==='_FOCUSES.json'||value==='events/_E'||/^events\/_[A-Za-z0-9_-]+\.json$/.test(value));
}
function studioCheckHandoffSlots(slots,current) {
  if(!Array.isArray(slots)||!slots.length||slots.length>10000)return false;
  let previous=0;
  return slots.every(id=>Number.isInteger(id)&&id>=0&&id<=current&&(id===0||id===++previous));
}
async function studioRestoreHandoff(project,entries,docs,scope) {
  const entry=entries.find(item=>item.name===studioHandoffName);
  if(!entry)return;
  const invalid=detail=>Error('完整剧本的制作台交接记录无法核对 · '+detail);
  if(entry._data?.uncompressedSize>8*1024*1024)return;
  let text;
  try {text=studioDecoder.decode(await entry.async('uint8array'));}
  catch(error){if(error instanceof TypeError)return;throw error;}
  let record;
  try {record=JSON.parse(text);}
  catch(error){if(!text.includes(studioHandoffKind))return;throw invalid(error.message);}
  if(record?.format!==studioHandoffKind)return;
  if(!scope||!safePart(scope.map)||!safePart(scope.tag)||record.version!==1||record.map!==scope.map||
     record.tag!==scope.tag||project.folder!==studioHandoffRoot(scope.map,scope.tag)||!studioHandoffObject(record.files)||
     !studioHandoffObject(record.intent))throw invalid('地图、剧本目录或清单版本不符');
  const {mode,sourceTag,scenario,handoffSlots,base,firstParts,donor}=record.intent;
  if(!['new-edited','copy','existing-only'].includes(mode)||!safePart(sourceTag)||sourceTag===scope.tag)
    throw invalid('游戏原模板无效');
  const find=key=>docs.find(([id])=>id===studioKey(key))?.[1];
  if(!find('')||!find('_PD')||!find('_INFO.json'))throw invalid('缺少剧本主档、归属表或标题');
  const root=Wire.parse(find('').bytes).root, provinces=of(Wire.parse(find('_PD').bytes).root,'lProvinceOwners').length;
  const civs=of(root,'lCivsTags').length;
  if(mode==='new-edited') {
    const layoutKey=hasField(root,'depositsMapKey')?get(root,'depositsMapKey')?.s?.split('|')[0]:null;
    const pattern=new RegExp('^'+String(provinces)+':shape-[0-9a-f]{1,16}$');
    const matches=layout=>typeof layout==='string'&&layout.startsWith(scope.map+':')&&pattern.test(layout.slice(scope.map.length+1));
    if(!studioHandoffObject(scenario)||scenario.provinces!==provinces||!studioCheckHandoffSlots(handoffSlots,civs)||
       handoffSlots.length!==1||typeof scenario.name!=='string'||!scenario.name.trim()||scenario.name.length>256||
       typeof scenario.author!=='string'||scenario.author.length>256||
       typeof scenario.civ!=='string'||!/^[A-Za-z0-9][A-Za-z0-9-]{0,63}(?:_[\p{L}\p{N}]{1,16})?$/u.test(scenario.civ)||
       !Number.isInteger(scenario.capital)||scenario.capital<0||scenario.capital>=provinces||
       ![scenario.year,scenario.month,scenario.day,scenario.age].every(Number.isInteger)||
       scenario.year< -9999999||scenario.year>9999999||scenario.month<1||scenario.month>12||
       scenario.day<1||scenario.day>[31,28,31,30,31,30,31,31,30,31,30,31][scenario.month-1]||scenario.age<0||
       (scenario.layout!==undefined ? !matches(scenario.layout)||layoutKey!==scenario.layout||scenario.template!==undefined
         : !studioHandoffObject(scenario.template)||!studioHandoffDigest(scenario.template.main)||
           !studioHandoffDigest(scenario.template.owners)||(layoutKey&&!matches(layoutKey))))
      throw invalid('空白剧本的原始地图、身份或国家映射不符');
  } else if(mode==='copy') {
    if(!studioHandoffDigest(donor)||!studioHandoffObject(base)||!studioHandoffDigest(base[''])||
       !studioHandoffDigest(base._PD)||!studioCheckHandoffSlots(handoffSlots,civs)||!Array.isArray(firstParts)||
       new Set(firstParts).size!==firstParts.length||!firstParts.includes('')||!firstParts.includes('_PD')||
       !firstParts.every(studioHandoffSuffix)||!Object.entries(base).every(([suffix,sha])=>studioHandoffSuffix(suffix)&&
         (sha===null||studioHandoffDigest(sha))))throw invalid('副本缺少可核实的完整供体');
  }
  const scopeEntries=entries.filter(item=>item!==entry);
  const names=Object.keys(record.files);
  if(scopeEntries.length!==names.length||scopeEntries.some(file=>!(file.name.startsWith(project.folder)||studioSharedArchiveFile(file.name))||
      file.unsafeOriginalName&&file.unsafeOriginalName!==file.name))throw invalid('完整剧本的文件列表不符');
  let total=0;
  for(const file of scopeEntries) {
    const saved=record.files[file.name], size=file._data?.uncompressedSize;
    if(!Object.hasOwn(record.files,file.name)||!studioHandoffDigest(saved)||!Number.isSafeInteger(size)||
       size<0||size>64*1024*1024||(total+=size)>160*1024*1024||
       saved!==await studioExchangeDigest(await file.async('uint8array')))throw invalid('文件校验不同 · '+file.name);
  }
  scope.derivation={mode,map:scope.map,tag:scope.tag,sourceTag,...(mode==='new-edited'?{scenario,handoffSlots}:
    mode==='copy'?{base,firstParts,donor,handoffSlots}:{})};
}
function studioProjectArchiveEntries(entries, folder) {
  return entries.filter(entry => !entry.dir && entry.name.startsWith(folder) &&
    entry.name !== studioHandoffName && entry.name !== 'studio-base.json' && entry.name !== folder + 'studio-base.json' &&
    (folder || !studioSharedArchiveFile(entry.name)) &&
    !entry.name.startsWith('__MACOSX/'));
}
function studioPartialArchive(entries,folder) {
  return entries.some(entry=>entry.name==='studio-base.json'||entry.name===folder+'studio-base.json');
}
function studioDescribeProjectArchive(project, entries, docs, scope, archiveEntries) {
  const main = docs.find(([key]) => key === 'Scenario_GameData')?.[1];
  if (!scope || !main?.original || !docs.some(([key]) => key === 'Scenario_GameData_Province2')) return null;
  return {map:scope.map, tag:scope.tag, folder:project.folder, main:main.original,
    entries:studioProjectArchiveEntries(entries,project.folder),partial:studioPartialArchive(archiveEntries,project.folder),
    attachmentWarning:scope.attachmentWarning};
}
async function studioRestoreProjectArchive(file, source) {
  const zip = await JSZip.loadAsync(new Uint8Array(await file.arrayBuffer()));
  const entry = zip.file(source.folder + source.tag);
  if (!entry || !zip.file(source.folder + source.tag + '_PD')) throw Error('已关联原包缺少主档或省份归属');
  const entries=Object.values(zip.files).filter(entry=>!entry.dir&&!entry.name.startsWith('__MACOSX/'));
  const projects=studioDiscoverScenarioProjects(entries);
  const project=projects.find(candidate=>candidate.folder===source.folder&&candidate.tag===source.tag);
  const ambiguous=[];
  const selected=project?studioScenarioVisibleEntries(entries,project,projects,ambiguous):entries;
  return {map:source.map, tag:source.tag, folder:source.folder, main:await entry.async('uint8array'),
    entries:studioProjectArchiveEntries(selected,source.folder),partial:studioPartialArchive(entries,source.folder),
    attachmentWarning:studioAttachmentWarning(ambiguous)};
}
projectAPI.restoreProjectArchive=studioRestoreProjectArchive;
async function studioExtraFiles(project, entries, read, docs, scope, archiveEntries) {
  if (!scope) return;
  if (!project.map && project.docs['']) {
    const main = docs.find(([key])=>key==='Scenario_GameData')?.[1];
    if (main) {
      const root = Wire.parse(main.bytes).root;
      const field = root.parts.find(p=>Object.hasOwn(p.vals,'depositsMapKey'));
      const hint = field?.vals.depositsMapKey?.s?.split(':');
      const map=hint?.length>1&&safePart(hint[0]) ? hint[0] : project.docs._PD ? 'Earth' : '';
      if (map) {
        scope.map = project.map = map;
        for (const [,doc] of docs) doc.map = project.map;
      }
    }
  }
  const seen = new Set(docs.map(([key])=>key));
  for (const entry of entries) {
    const full = entry.name.replace(/^assets\//,'');
    if (studioReferencePath(full)) {
      const key = 'reference:' + full;
      if (seen.has(key)) throw Error('资料文件重名 · '+entry.name);
      seen.add(key);
      const bytes = await read(entry);
      docs.push([key,{name:full, bytes,original:bytes,saved:bytes,readOnly:true}]);
      continue;
    }
    if (!entry.name.startsWith(project.folder)) continue;
    const name = studioScenarioArchivePath(entry.name.slice(project.folder.length),project.tag);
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
  try {await studioRestoreHandoff(project,archiveEntries,docs,scope);}
  catch(error) {
    scope.handoffWarning='交接记录与文件不同，已按实际剧本打开。首次创建需重新关联原模板。'+error.message;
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
projectAPI.previewBytes=()=>studioDoc('preview.png')?.bytes;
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
const studioRedoHistory = [];
const studioDirtyHooks = new Set();
function studioClearDirty() {
  for (const fn of studioDirtyHooks) {
    try { fn(); } catch {}
  }
}
function studioSnapshotMatches(documents, expected, opening, expectedOpening) {
  const editable=[...documents.values()].filter(doc=>!doc.readOnly);
  return expected.size===editable.length && ![...expected].some(([key, saved])=>{
    const current=documents.get(key);
    return !current || !sameBytes(current.bytes,saved.bytes) || !sameBytes(current.saved||null,saved.saved);
  }) && opening.focuses===expectedOpening.focuses && sameBytes(opening.events,expectedOpening.events)
     && opening.focusDirty===expectedOpening.focusDirty && opening.eventDirty===expectedOpening.eventDirty;
}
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
  if (!any) { studioClearDirty(); return false; }
  const changedMain = next.get(studioKey('')) !== studioDoc('');
  let tags;
  if (changedMain) tags=of(Wire.parse(next.get(studioKey('')).bytes).root,'lCivsTags').map(t=>t.s);
  if (special) { if (tags) special.tags=tags; receive(special); }
  studioHistory.push({
    before:new Map(Array.from(provinceProject.docs, ([key, doc]) => [key, {...doc}])),
    after:studioDocumentSnapshot(next), state:previous, opening:studioOpeningSnapshot()
  });
  if (studioHistory.length>12) studioHistory.shift();
  studioRedoHistory.length=0;
  provinceProject.docs=next;
  if (tags) scenarioInfo.tags=tags;
  provinceProject.undo=[]; provinceProject.epoch++;
  studioClearDirty();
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
  if (!studioSnapshotMatches(documents, last.after, opening, last.opening)) {
    throw Error('此后已有编辑或导出，请先保留当前版本');
  }
  const redoTarget=new Map(Array.from(documents, ([key, doc]) => [key, {...doc}]));
  const redoState=last.state ? projectState() : null;
  studioHistory.pop();
  if (last.state) receive(last.state);
  const restored=new Map([...last.before].filter(([,doc])=>!doc.readOnly));
  for (const [key,doc] of documents) if (doc.readOnly) restored.set(key,doc);
  provinceProject.docs=restored;
  const main=studioDoc('');
  if (main) scenarioInfo.tags=of(Wire.parse(main.bytes).root,'lCivsTags').map(t=>t.s);
  studioRedoHistory.push({
    target:redoTarget, state:redoState,
    expected:studioDocumentSnapshot(restored), opening:studioOpeningSnapshot()
  });
  if (studioRedoHistory.length>12) studioRedoHistory.shift();
  provinceProject.undo=[]; provinceProject.epoch++;
  studioClearDirty();
  projectHost.changed(window);
  return true;
}
function studioRedo() {
  const entry=studioRedoHistory.at(-1);
  if (!entry) return false;
  const documents=provinceProject.docs, opening=studioOpeningSnapshot();
  if (!studioSnapshotMatches(documents, entry.expected, opening, entry.opening)) {
    throw Error('此后已有编辑或导出，请先保留当前版本');
  }
  const undoBefore=new Map(Array.from(documents, ([key, doc]) => [key, {...doc}]));
  const undoState=entry.state ? projectState() : null;
  studioRedoHistory.pop();
  if (entry.state) receive(entry.state);
  const restored=new Map([...entry.target].filter(([,doc])=>!doc.readOnly));
  for (const [key,doc] of documents) if (doc.readOnly) restored.set(key,doc);
  provinceProject.docs=restored;
  const main=studioDoc('');
  if (main) scenarioInfo.tags=of(Wire.parse(main.bytes).root,'lCivsTags').map(t=>t.s);
  studioHistory.push({
    before:undoBefore, after:studioDocumentSnapshot(restored),
    state:undoState, opening:studioOpeningSnapshot()
  });
  if (studioHistory.length>12) studioHistory.shift();
  provinceProject.undo=[]; provinceProject.epoch++;
  studioClearDirty();
  projectHost.changed(window);
  return true;
}
