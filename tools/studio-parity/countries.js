const studioCountryLists = new Map([
  ['lCivsTags', null], ['lCivsCapitals', -1], ['lHappiness', 75],
  ['lStartingMoney', 0], ['lTechnologyLevels', 1], ['lTechnologyByContinents', null],
  ['initialCountrySetup', null], ['initialWarBases', 50],
]);
const studioCountryScriptFiles = [
  'events/_KR399f.json', 'events/_KR399g.json', 'events/_KR_event_archive.json',
  'events/_KR_event_hooks.json', '_BOOKMARK.json', '_COMMANDERS.json',
];

function studioCountrySlots() {
  return studioDoc('')?.countrySlots;
}

function studioCountryRoot(suffix) {
  const graph = studioGraph(suffix);
  return graph?.root || graph;
}

function studioCountryList(root, key) {
  return root && hasField(root,key) && get(root,key) ? of(root,key) : null;
}

function studioCountryBase(tag) {
  return tag.split('_',1)[0];
}

function studioCountryDefaults(graph, field, fallback) {
  if (fallback === null) return null;
  const floats = ['initialWarBases', 'lTechnologyLevels'];
  if (!floats.includes(field)) return boxed(fallback);
  const desc = graph.descs.get('java.lang.Float');
  if (!desc) fail('主文件缺少原生小数类型 · ' + field);
  const node = Wire.instantiate(desc);
  set(node,'value',encodeNum('F',fallback));
  return node;
}

function studioCountryTag(raw, tags, governments, index) {
  const tag = raw.trim();
  if (!/^[A-Za-z0-9][A-Za-z0-9-]{0,63}(?:_[\p{L}\p{N}]{1,16})?$/u.test(tag))
    fail('国家标签无效 · ' + tag);
  if (tags.some((item,i) => i!==index && item.s.toLowerCase()===tag.toLowerCase()))
    fail('该国家标签已经存在 · ' + tag);
  const government = tag.slice(studioCountryBase(tag).length);
  if (government && !governments.has(government)) fail('请从政体列表选择后缀，或载入游戏政体配置文件（Governments.json）。');
  return tag;
}

function studioCountryProvince(raw, owners, capitalOf, civ, append) {
  const number = Number(raw);
  if (!raw.trim() || !Number.isInteger(number) || number < (append?-1:0) || number>=owners.length)
    fail('首都必须使用有效的省份编号。');
  if (number < 0) return number;
  if (capitalOf.includes(number) && capitalOf[civ-1]!==number) fail('该省份已有另一国首都。');
  const wasteland = studioDoc('_W') && studioCountryList(studioCountryRoot('_W'),'lWastelandProvincesIDs');
  if (wasteland?.some(province=>val(province,'value')===number)) fail('不能把无人区设置为首都。');
  const owner = val(owners[number],'value');
  if (append ? owner!==0 : owner!==civ)
    fail(append?'新国家的首都须为中立省份。':'只能在本国现有领土内设置首都。');
  return number;
}

function studioCountryInfo(changes, owners) {
  const info = studioDoc('_INFO.json');
  if (!info) return;
  const value = jsonDocument(info.bytes);
  const rows = value?.Data_Scenario_Info;
  if (!Array.isArray(rows) || !rows.length || !jsonObject(rows[0])) fail('剧本 INFO 的格式无效。');
  const count = new Set(owners.map(owner=>val(owner,'value')).filter(id=>id>0)).size;
  if (rows[0].Civs===count) return;
  rows[0].Civs=count;
  changes.set('_INFO.json',new TextEncoder().encode(JSON.stringify(value,null,2)+'\n'));
}

function studioCountryOwnerFile(changes, root) {
  if (hasField(root,'krOwnersEdited')) set(root,'krOwnersEdited',number('Z',true));
  changes.set('_PD',Wire.pack(root));
}

function studioCountryMapping(count, removed) {
  const current = studioCountrySlots() || Array.from({length:count},(_,index)=>index+1);
  return current.map(id=>id===removed?0:id>removed?id-1:id);
}

function studioCountryScales(root, count) {
  const entries = mapEntries(get(root,'initPopulations'));
  for (const [key] of entries) {
    if (key<0||key>count) fail('请先核对并移除越界的旧版人口倍率键 #'+key);
  }
  return entries;
}

function studioCountryAppend(graph, tags, ownersRoot, tag, capital) {
  // 扩充国家槽前检查旧版按省号写入的倍率，避免越界键被新国家认领。
  if (studioDoc('_Zetvl')) {
    const root=studioCountryRoot('_Zetvl');
    if (hasField(root,'initPopulations') && get(root,'initPopulations')) studioCountryScales(root,tags.length);
  }
  const main = graph.root, id = tags.length+1, owners = of(ownersRoot,'lProvinceOwners');
  const previous = studioCountrySlots() || tags.map((_,index)=>index+1);
  for (const [field, fallback] of studioCountryLists) {
    const values = studioCountryList(main,field);
    if (!values) continue;
    if (values.length!==tags.length) fail('国家列表长度不一致 · '+field);
    const value = field==='lCivsTags'?str(tag):field==='lCivsCapitals'?boxed(capital):
      studioCountryDefaults(graph,field,fallback);
    replace(main,field,[...values,value]);
  }
  const changes = new Map([['',Wire.pack(main)]]);
  if (capital>=0) {
    owners[capital]=boxed(id);
    replace(ownersRoot,'lProvinceOwners',owners);
    studioCountryOwnerFile(changes,ownersRoot);
    studioCountryInfo(changes,owners);
  }
  studioSaveMany(changes,{countrySlots:previous,required:[...new Set([...(studioDoc('')?.countryRequired||[]),...changes.keys()])]});
}

function studioCountryAffectedFields(row, names) {
  return row.parts.flatMap(part=>part.d.fields.filter(field=>field.k==='I'&&names.has(field.name)).map(field=>field.name));
}

function studioCountryReferences(row, names, change) {
  const fields=studioCountryAffectedFields(row,names);
  return fields.every(key=>change(val(row,key))!==null);
}

function studioCountryRewrite(row, names, change) {
  let dirty=false;
  for (const key of studioCountryAffectedFields(row,names)) {
    const before=val(row,key), after=change(before);
    if (after!==null && before!==after) {int(row,key,after);dirty=true}
  }
  return dirty;
}

function studioCountryRewriteRows(root, field, names, change) {
  const rows=studioCountryList(root,field);
  if (!rows) return false;
  let dirty=false;
  const remaining=rows.filter(row=>{
    if (!studioCountryReferences(row,names,change)) {dirty=true;return false}
    dirty=studioCountryRewrite(row,names,change)||dirty;
    return true;
  });
  if (dirty) replace(root,field,remaining);
  return dirty;
}

function studioCountryRemapParallel(root, keys, counts, change) {
  const ids=studioCountryList(root,keys[0]);
  if (!ids) return false;
  const values=ids.map(node=>change(val(node,'value')));
  if (values.every((value,index)=>value===val(ids[index],'value'))) return false;
  const selected=values.flatMap((id,index)=>id===null?[]:[index]);
  for (const [index,key] of keys.entries()) {
    const rows=studioCountryList(root,key);
    if (rows?.length!==ids.length) fail('国家引用的并列列表长度不一致 · '+key);
    replace(root,key,selected.map(i=>index===0?boxed(values[i]):rows[i]));
  }
  for (const key of counts) int(root,key,selected.length);
  return true;
}

function studioCountryDiplomacy(root, change) {
  const names=new Set(['iCivA','iCivB','iCivID','iCivLordID']);
  let dirty=false;
  for (const key of ['lVassals','lRelations','lPacts','lTruces','lMilitaryAccess','lGuarantee','lDefensivePacts','lWars'])
    dirty=studioCountryRewriteRows(root,key,names,change)||dirty;
  const alliances=studioCountryList(root,'lAlliances');
  if (alliances) {
    let altered=false;
    for (const alliance of alliances)
      altered=studioCountryRemapParallel(alliance,['lCivs'],[],change)||altered;
    if (altered) replace(root,'lAlliances',alliances.filter(alliance=>of(alliance,'lCivs').length));
    dirty=altered||dirty;
  }
  return dirty;
}

function studioCountryEmpire(root, change) {
  const princes=studioCountryList(root,'lPrinces') || [];
  const altered=princes.map(node=>change(val(node,'value')));
  if (altered.every((id,index)=>id===val(princes[index],'value'))) return false;
  const remaining=altered.filter(id=>id!==null);
  const newIndex=index=>index===-1?-1:remaining.indexOf(altered[index]);
  const electors=studioCountryList(root,'lElectors') || [];
  const votes=studioCountryList(root,'lVotesFor') || [];
  if (votes.length!==electors.length) fail('神罗选帝侯和投票数量不一致。');
  const validIndex=index=>Number.isInteger(index) && index>=0 && index<princes.length;
  const emperor=val(root,'iEmperorID');
  if (emperor!==-1 && !validIndex(emperor)) fail('神罗皇帝指向不存在的诸侯。');
  const result=electors.flatMap((node,index)=>{
    const oldIndex=val(node,'value');
    if (!validIndex(oldIndex)) fail('神罗选帝侯指向不存在的诸侯。');
    const nextIndex=newIndex(oldIndex);
    return nextIndex<0?[]:[[boxed(nextIndex),boxed(change(val(votes[index],'value'))??remaining[nextIndex])]];
  });
  replace(root,'lPrinces',remaining.map(boxed));
  replace(root,'lElectors',result.map(([index])=>index));
  replace(root,'lVotesFor',result.map(([,vote])=>vote));
  int(root,'iPrincesSize',remaining.length);
  int(root,'iElectorsSize',result.length);
  int(root,'iEmperorID',newIndex(emperor));
  return true;
}
function studioCountryEventRewrite(root, change) {
  const scalar = new Set(['iCivID','iCivID2','iCivID_ControlledBy','country','targetCiv']);
  const events=of(root,'lEvents');
  const discarded=events.filter(event=>change(val(event,'iCivID_Recipient'))===null);
  const discardTags=new Set(discarded.map(event=>val(event,'sEventTag')));
  const remaining=events.filter(event=>!discardTags.has(val(event,'sEventTag')));
  let dirty=remaining.length!==events.length;
  const remapArgument=value=>change(value)??-1;
  for (const event of remaining) {
    dirty=studioCountryRewrite(event,new Set(['iCivID_Recipient']),change)||dirty;
    for (const trigger of of(event,'lTriggers')) {
      const conditions=of(trigger,'lConditions');
      if (conditions.some(condition=>classId(condition)==='Event_Conditions_DecisionTaken'
          && [...discardTags].some(tag=>val(condition,'sTag').startsWith(tag+'_'))))
        fail('原生事件仍引用将删除事件的选项 · '+val(event,'sEventTag'));
      for (const condition of conditions) dirty=studioCountryRewrite(condition,scalar,remapArgument)||dirty;
    }
    for (const decision of of(event,'lDecisions')) {
      if (of(decision,'lOutcomes').some(outcome=>classId(outcome)==='Event_Outcome_TriggerAnotherEvent'
          && discardTags.has(val(outcome,'sText'))))
        fail('原生事件仍触发将删除的事件 · '+val(event,'sEventTag'));
      for (const outcome of of(decision,'lOutcomes')) dirty=studioCountryRewrite(outcome,scalar,remapArgument)||dirty;
    }
  }
  if (dirty) {
    replace(root,'lEvents',remaining);
    int(root,'iEventsSize',remaining.length);
  }
  return dirty;
}

function studioCountryObjectReferences(value, visitor, visited=new Set()) {
  if (!value || typeof value!=='object' || visited.has(value)) return;
  visited.add(value);
  if (value.parts) {
    visitor(value);
    for (const part of value.parts) {
      for (const field of part.d.fields)
        if (field.k==='L' || field.k==='[') studioCountryObjectReferences(part.vals[field.name],visitor,visited);
      for (const member of part.ann) studioCountryObjectReferences(member,visitor,visited);
    }
  } else if (Array.isArray(value.items)) {
    for (const item of value.items) studioCountryObjectReferences(item,visitor,visited);
  } else if (value.s!==undefined) visitor(value);
}

function studioCountryCheckScripts(tag, removed, count) {
  const base=studioCountryBase(tag).toUpperCase();
  const matchesTag=text=>text.split(/[^\p{L}\p{N}_-]+/u).some(word=>studioCountryBase(word).toUpperCase()===base);
  function check(value,path) {
    if (typeof value==='string') {
      if (matchesTag(value) || [...value.matchAll(/#(\d+)\b/g)].some(match=>+match[1]>=removed&&+match[1]<=count))
        fail('脚本或事件引用受影响国家 · '+path+' · '+value.slice(0,90));
    } else if (value && typeof value==='object') {
      for (const [key,item] of Object.entries(value)) {
        if (matchesTag(key) || /(?:country|civ|recipient|controller|emperor)/i.test(key) &&
            Number.isInteger(item) && item>=removed && item<=count)
          fail('脚本或事件引用受影响国家 · '+path+' / '+key);
        check(item,path+'/'+key);
      }
    }
  }
  for (const suffix of studioCountryScriptFiles) {
    const doc=studioDoc(suffix);
    if (doc) check(jsonDocument(doc.bytes),suffix);
  }
  const events=studioDoc('events/_E') ? studioCountryRoot('events/_E') : null;
  if (events) {
    const legacy=optionalField(events,'krContent398j');
    if (legacy) check(JSON.parse(legacy),'events/_E / krContent398j');
    studioCountryObjectReferences(events,value=>{
      if (value.s?.startsWith('krx.')) check(value.s,'events/_E / 内联脚本');
    });
  }
}

function studioCountryBuffs(root, change) {
  let dirty=false;
  const names=new Set(['iCivID']);
  for (const buff of studioCountryList(root,'lBuffs') || []) {
    const id=val(buff,'iCivID');
    if (change(id)===null) fail('省份增益仍限定该国 · '+val(buff,'sName'));
    dirty=studioCountryRewrite(buff,names,change)||dirty;
    dirty=studioCountryRemapParallel(buff,['lOwnerCivIDs'],[],change)||dirty;
  }
  const runtime=studioCountryList(root,'lRuntime');
  if (runtime?.length) fail('省份增益包含运行态数据，无法核对国家重排。');
  return dirty;
}

function studioCountryRemove(graph, ownersRoot, tag, id) {
  const main=graph.root, tags=of(main,'lCivsTags'), count=tags.length;
  if (count<2) fail('剧本至少须保留一个国家。');
  const source=studioRuleExportFor(projectScope);
  if (!source || source.partial) fail('移除国家前请打开完整剧本 ZIP。');
  if (!studioDoc('_PD')?.original) fail('移除国家前请打开完整剧本，缺少省份归属原稿 _PD。');
  const originalNames=new Set(source.entries.map(entry=>
    studioScenarioArchivePath(entry.name.slice(source.folder.length),source.tag)));
  for (const suffix of ['_A','_C','_D','_HRE','_Zetvl','_PB','events/_E',...studioCountryScriptFiles]) {
    if (originalNames.has(studioName(suffix,source.tag)) && !studioDoc(suffix)?.original)
      fail('移除国家前请恢复原稿 '+suffix);
  }
  studioCountryCheckScripts(tag,id,count);
  const change=value=>value===id?null:value>id?value-1:value;
  const changes=new Map();
  const update=(suffix,writer)=>{
    if (!studioDoc(suffix)) return;
    const root=studioCountryRoot(suffix);
    if (writer(root)) changes.set(suffix,Wire.pack(root));
  };
  const mapping=studioCountryMapping(count,id);
  const rules=id===1 ? studioSettingsData.globalRules(graph) : null;
  for (const key of studioCountryLists.keys()) {
    const rows=studioCountryList(main,key);
    if (rows) {
      if (rows.length!==count) fail('国家列表长度不一致 · '+key);
      replace(main,key,rows.filter((_,index)=>index!==id-1));
    }
  }
  if (id===1) studioSettingsData.moveGlobalRules(graph,rules);
  studioCountryRemapParallel(main,['lCampaingCivsIDs'],[],change);
  for (const setup of studioCountryList(main,'initialCountrySetup')||[]) {
    if (!setup) continue;
    studioCountryRemapParallel(setup,['initialClaimTargets'],[],change);
    if (hasField(setup,'initialClaimProgress') && get(setup,'initialClaimProgress')) {
      const progress=get(setup,'initialClaimProgress'), retained=new Map();
      for (const [key,value] of mapEntries(progress)) if (key!==id) retained.set(change(key),value);
      setEntries(progress,retained);
    }
  }
  const actor=new Set(['controller','iCivID','country','targetCiv']);
  studioCountryObjectReferences(hasField(main,'initialCountrySetup') ? get(main,'initialCountrySetup') : null,row=>{
    if (!row.parts) return;
    if (!studioCountryReferences(row,actor,change)) fail('其他国家的初始编制或工业设置仍引用该国 · '+classId(row));
    studioCountryRewrite(row,actor,change);
  });
  changes.set('',Wire.pack(main));
  const owners=of(ownersRoot,'lProvinceOwners');
  if (owners.some(owner=>val(owner,'value')>=id)) {
    const reassigned=new Map();
    replace(ownersRoot,'lProvinceOwners',owners.map(owner=>{
      const old=val(owner,'value'), next=change(old)??0;
      if (old===next) return owner;
      if (!reassigned.has(next)) reassigned.set(next,boxed(next));
      return reassigned.get(next);
    }));
    studioCountryOwnerFile(changes,ownersRoot);
  }
  studioCountryInfo(changes,of(ownersRoot,'lProvinceOwners'));
  const civField=new Set(['iCivID']);
  update('_A',root=>studioCountryRewriteRows(root,'lArmies',civField,change));
  update('_C',root=>{
    let dirty=false;
    for (const province of of(root,'lProvinces')) dirty=studioCountryRewriteRows(province,'lCores',civField,change)||dirty;
    return dirty;
  });
  update('_D',root=>studioCountryDiplomacy(root,change));
  update('_HRE',root=>studioCountryEmpire(root,change));
  update('_Zetvl',root=>{
    let dirty=false;
    if (hasField(root,'initPopulations') && get(root,'initPopulations')) {
      const scales=get(root,'initPopulations'), retained=new Map();
      let maximum=0;
      for (const [key,value] of studioCountryScales(root,count)) {
        if (key>=id) dirty=true;
        if (key===id) continue;
        retained.set(change(key),value);
        maximum=Math.max(maximum,primitive(get(value,'value'),'F'));
      }
      if (dirty) {
        setEntries(scales,retained);
        set(root,'maxInitPop',encodeNum('F',retained.size?maximum:1));
      }
    }
    for (const core of of(root,'provinceCores')) {
      if (!core) continue;
      dirty=studioCountryRemapParallel(core,['lCivs','lCoreType','lSinceTurnID'],['iCivsSize','iCoreTypeSize'],change)||dirty;
      dirty=studioCountryRemapParallel(core,['lOwnership_Civs','lOwnership_NumberOfTurns'],['iOwnership_CivsSize'],change)||dirty;
    }
    return dirty;
  });
  update('_PB',root=>studioCountryBuffs(root,change));
  update('events/_E',root=>studioCountryEventRewrite(root,change));
  const required=[...new Set([...(studioDoc('')?.countryRequired||[]),...changes.keys()])];
  studioSaveMany(changes,{countrySlots:mapping,required});
}

function studioCountries(panel, section) {
  if (section==='原生国策') {
    el('p',panel,'国策编辑使用本剧本的专属国策文件。');
    btn(panel,'打开国策画布',()=>projectHost.go('focus'));
    return;
  }
  let current=studioEditorCountry(panel,of(studioGraph('').root,'lCivsTags').map(tag=>tag.s));
  if (typeof studioEnsureCountryLinks === 'function') studioEnsureCountryLinks(panel, section || '国家与首都');
  const governments=new Map([['','无后缀']]);
  function governmentChoices(doc) {
    if (!Array.isArray(doc.Government)) fail('政体配置文件缺少政体列表（Government）。');
    for (const record of doc.Government) {
      const extra=record.Extra_Tag ?? record.extraTag;
      const suffix=typeof extra==='string' && extra && !extra.startsWith('_') ? '_'+extra : extra;
      if (typeof suffix==='string' && /^_[\p{L}\p{N}]{1,16}$/u.test(suffix))
        governments.set(suffix,(record.Name||record.name||suffix)+' · '+suffix);
    }
  }
  let catalogError='';
  let lastFeedback='';
  const catalog=studioReference('game/Governments.json');
  if (catalog) {
    try {governmentChoices(jsonDocument(catalog))}
    catch(error) {catalogError='政体配置文件（Governments.json）读取失败 · '+error.message}
  }
  const draw=()=>{
    panel.replaceChildren();
    if (!studioDoc('') || !studioDoc('_PD')) {
      el('p',panel,'请打开包含剧本主档和省份归属数据（_PD）的剧本。');
      return;
    }
    const open=()=>[studioGraph(''),studioCountryRoot('_PD')];
    const [graph,ownerRoot]=open(), main=graph.root, tags=of(main,'lCivsTags');
    const caps=of(main,'lCivsCapitals').map(node=>val(node,'value'));
    for (const item of tags) {
      const suffix=item.s.slice(studioCountryBase(item.s).length);
      if (!governments.has(suffix)) {
        const zhSuffix = typeof studioIdeologySuffixLabel === 'function' ? studioIdeologySuffixLabel(suffix) : '';
        governments.set(suffix, zhSuffix ? zhSuffix + ' · ' + suffix : suffix);
      }
    }
    current=Math.min(Math.max(1,current),tags.length);
    studioSetEditorCountry(panel,tags.map(tag=>tag.s),current);
    const chosen=studioCountryBase(tags[current-1].s);
    const formatCountry=(tag,index)=>typeof studioCountryDisplay==='function'
      ? studioCountryDisplay(tag,index+1) : tag+' #'+(index+1);
    const picker=select(panel,'剧本国家',tags.map((tag,index)=>[index+1,formatCountry(tag.s,index)]));
    picker.dataset.studioNav='1';
    picker.value=String(current);
    if (typeof studioCountryFilter === 'function') studioCountryFilter(picker);
    let localDirty=false;
    const markDirty=()=>{localDirty=true;};
    picker.onchange=()=>{
      const next=+picker.value;
      if (next===current) return;
      const proceed=()=>{
        localDirty=false;
        lastFeedback='';
        current=next;
        draw();
      };
      if (localDirty && typeof studioConfirmDialog==='function') {
        studioConfirmDialog({
          title:'切换国家',
          message:'当前国家有未保存的修改，切换国家将放弃这些修改。',
          confirmLabel:'放弃并切换',
          cancelLabel:'继续编辑',
          onConfirm:proceed,
          onCancel:()=>{picker.value=String(current);}
        });
        return;
      }
      proceed();
    };
    const government=select(panel,'政府／意识形态',[...governments]);
    government.value=tags[current-1].s.slice(chosen.length);
    government.addEventListener('change',markDirty);
    const configWrap=typeof studioFileButton==='function'
      ? studioFileButton(panel,'载入政体配置文件','.json',{ariaLabel:'载入政体配置文件'})
      : {input:input(panel,'载入政体配置文件','',null,'file')};
    const config=configWrap.input;
    config.accept='.json';
    el('small',panel,'可选：从游戏目录选择政体配置（Governments.json）以补充完整政体列表。');
    const feedback=el('p',panel,catalogError || lastFeedback);
    feedback.setAttribute('role','status');
    feedback.dataset.studioCountryStatus='';
    const reportStatus=(msg, isError=false)=>{
      const footerOut=panel.closest?.('dialog.studio-parity')?.querySelector?.('.studio-footer output');
      if (footerOut) footerOut.textContent=msg||'';
      if (typeof status==='function' && msg) status(msg, isError);
    };
    const apply=action=>{
      try {
        const msg=action();
        localDirty=false;
        if (typeof studioDirtyHooks!=='undefined') studioDirtyHooks.forEach(fn=>{try{fn();}catch{}});
        lastFeedback=typeof msg==='string'?msg:'已保存修改';
        reportStatus(lastFeedback, false);
        draw();
      } catch (error) {
        feedback.textContent=error.message;
        reportStatus(error.message, true);
      }
    };
    config.onchange=async()=>{
      if (!config.files?.length) return;
      try {
        governmentChoices(jsonDocument(new Uint8Array(await config.files[0].arrayBuffer())));
        catalogError='';
        lastFeedback='已载入政体配置文件';
        if (typeof status==='function') status(lastFeedback);
        draw();
      } catch (error) {feedback.textContent=error.message}
    };
    btn(panel,'应用政府／意识形态',()=>apply(()=>{
      const [working]=open(), rows=of(working.root,'lCivsTags');
      const tag=studioCountryTag(chosen+government.value,rows,governments,current-1);
      if (tag!==rows[current-1].s) {
        rows[current-1]=str(tag);
        replace(working.root,'lCivsTags',rows);
        studioSaveMany(new Map([['',Wire.pack(working.root)]]));
        return '已保存政府／意识形态 · '+tag;
      }
      return '政府／意识形态未改动';
    }));
    const capital=input(panel,'首都省份编号',caps[current-1],null,'number');
    capital.addEventListener('input',markDirty);
    if (typeof geoButton==='function') geoButton(panel,capital,false);
    btn(panel,'设置首都',()=>apply(()=>{
      const [working,owners]=open(), rows=of(working.root,'lCivsCapitals');
      const next=studioCountryProvince(capital.value,of(owners,'lProvinceOwners'),rows.map(node=>val(node,'value')),current,false);
      if (val(rows[current-1],'value')!==next) {
        rows[current-1]=boxed(next);
        replace(working.root,'lCivsCapitals',rows);
        studioSaveMany(new Map([['',Wire.pack(working.root)]]));
        return '已保存首都 · 省份 #'+next;
      }
      return '首都未改动';
    }));
    btn(panel,'移除国家',()=>{
      const targetTag=tags[current-1].s;
      const targetLabel=formatCountry(targetTag,current-1);
      const doRemove=()=>apply(()=>{
        const [working,owners]=open();
        studioCountryRemove(working,owners,targetTag,current);
        return '已移除国家 · '+targetTag;
      });
      if (typeof studioConfirmDialog==='function') {
        studioConfirmDialog({
          title:'确认移除国家',
          message:'确定要移除「'+targetLabel+'」吗？此操作会更新其他国家编号及直接引用。',
          confirmLabel:'确认移除',
          cancelLabel:'取消',
          danger:true,
          onConfirm:doRemove
        });
      } else {
        doRemove();
      }
    });
    const newTag=input(panel,'新增国家标签','',null);
    newTag.addEventListener('input',markDirty);
    const suggestions=el('datalist',panel);
    suggestions.id='studio-country-tags';
    newTag.setAttribute('list',suggestions.id);
    const tagList=new Set();
    for (const path of ['game/civilizations/Age_of_Civilizations','game/civilizations_editor/Age_of_Civilizations']) {
      const data=studioReference(path);
      if (!data) continue;
      for (const tag of new TextDecoder().decode(data).split(';').map(text=>text.trim())) {
        if (!tag || tagList.has(tag) || tags.some(row=>row.s===tag)) continue;
        tagList.add(tag);
        el('option',suggestions).value=tag;
      }
    }
    const newCapital=input(panel,'新增国家首都（-1 为无首都）','',null,'number');
    newCapital.addEventListener('input',markDirty);
    btn(panel,'添加国家',()=>apply(()=>{
      const [working,owners]=open(), rows=of(working.root,'lCivsTags');
      const tag=studioCountryTag(newTag.value,rows,governments);
      const nextCapital=studioCountryProvince(newCapital.value,of(owners,'lProvinceOwners'),
        of(working.root,'lCivsCapitals').map(node=>val(node,'value')),rows.length+1,true);
      studioCountryAppend(working,rows,owners,tag,nextCapital);
      current=rows.length+1;
      return '已添加国家 · '+tag;
    }));
  };
  draw();
}
