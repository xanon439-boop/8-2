var studioGlobalGeometryToken = null;
function studioCheckGlobalGeometry() {
  if (studioGlobalGeometryToken !== null && studioGlobalGeometryToken !== studioGlobal.token) {
    clearGeometry();
    studioGlobalGeometryToken = null;
  }
}
async function studioLoadGlobalShapes(progress, stillOpen) {
  await globalReady();
  if (!studioGlobal.archive) throw Error('请先在全局编辑器打开含该地图的游戏 APK 或资源 ZIP');
  const scope=projectScope, owners=studioDoc('_PD'), revision=geometryRevision, token=studioGlobal.token;
  if (!scope?.map || !owners || owners.map !== scope.map || owners.scenario !== scope.tag) {
    throw Error('请打开可核对地图和省份归属的完整剧本');
  }
  const count=of(Wire.parse(owners.bytes).root,'lProvinceOwners').length;
  const next=new Map();
  const matched=await studioGlobalGeometry(scope.map,count,record=>next.set(record.id,record),progress);
  if (!stillOpen()) return null;
  if (scope!==projectScope || revision!==geometryRevision || token!==studioGlobal.token || studioDoc('_PD')!==owners) {
    throw Error('剧本或全局工作区已变化，请重新读取地图');
  }
  if (!next.size) throw Error('同一地图没有可绘制的省份轮廓');
  geometry=next;
  studioGlobalGeometryToken=token;
  return matched;
}

const studioSections=[
  ['剧本设置',studioSettings],['国家与首都',studioCountries],['国家开局',studioSettings],
  ['省份与地图',studioProvinces],['省份效果',studioProvinces],['外交',studioDiplomacy],
  ['神圣罗马帝国',studioDiplomacy],['工业与法律',studioIndustry],['战争与和会',studioIndustry],
  ['陆军与编制',studioForces],['海军与船坞',studioForces],['开局政治',studioPolitics],['特殊音乐',studioPolitics],
  ['预览与检查',studioPreview]
];

function studioPreview(panel) {
  const graph=studioGraph('').root;
  const owners=of(studioGraph('_PD').root,'lProvinceOwners').map(n=>val(n,'value'));
  const capitals=of(graph,'lCivsCapitals').map(n=>val(n,'value'));
  const tags=of(graph,'lCivsTags').map(x=>x.s);
  const counts=new Map();
  for (const id of owners) counts.set(id,(counts.get(id)||0)+1);
  const choose=select(panel,'预览国家',[['0','中立地块'],...tags.map((t,i)=>[String(i+1),(i+1)+' · '+t])]);
  choose.dataset.studioNav='1';
  if (typeof studioCountryFilter === 'function') studioCountryFilter(choose);
  const result=el('p',panel);
  const update=()=>{const id=Number(choose.value);
    result.textContent=(counts.get(id)||0)+' 个地块'+(id&&capitals[id-1]>=0?' · 首都 #'+capitals[id-1]:'');};
  choose.onchange=update; update();
  btn(panel,'预览地图',()=>{
    const ids=owners.flatMap((owner,i)=>owner===Number(choose.value)?[i]:[]);
    const w=document.createElement('input');w.value=ids.join(',');
    showMap(w,true,{capitals:new Set(capitals.filter(n=>n>=0)),owners,preview:true});
  });
  studioPreviewPicture(panel);
  btn(panel,'检查国策与事件引用',()=>{panel.closest('dialog').close();parent.document.getElementById('audit').click()});
  const list=el('ul',panel);
  for (const [label,suffix] of [['国家与开局',''],['归属','_PD'],['外交','_D'],['荒地','_W'],['驻军','_A'],['核心','_C'],['原生事件','events/_E']]) {
    const doc=studioDoc(suffix);
    el('li',list,label+' · '+(doc?doc.name+' · '+doc.bytes.length.toLocaleString()+' 字节':'尚未设置'));
  }
}
function studioPreviewPicture(panel) {
  const section=group(panel,'剧本预览图');
  section.open=true;
  const image=el('img',section);
  image.alt='剧本预览图';
  image.className='studio-preview-img';
  const change=input(section,'选择预览图 PNG','',null,'file');
  change.accept='image/png,.png';
  const note=el('output',section);
  note.setAttribute('role','status');
  const restore=btn(section,'恢复原预览图',()=>{
    const doc=studioDoc('preview.png');
    if (!doc) return;
    studioSave('preview.png',doc.original || null);
    show();
    note.textContent='已恢复原预览设置';
  });
  let serial=0;
  change.onchange=async()=>{
    const file=change.files?.[0], ticket=++serial, scope=projectScope;
    change.value='';
    if (!file) return;
    try {
      const bytes=new Uint8Array(await file.arrayBuffer());
      const signature=[137,80,78,71,13,10,26,10];
      if (bytes.length<33 || signature.some((value,i)=>bytes[i]!==value)) throw Error('请选择有效的 PNG 图片');
      const header=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
      const width=header.getUint32(16), height=header.getUint32(20);
      if (header.getUint32(8)!==13 || header.getUint32(12)!==0x49484452 || !width || !height || width*height>16777216) {
        throw Error('剧本预览图尺寸无效或超过 16777216 像素');
      }
      const check=await createImageBitmap(new Blob([bytes],{type:'image/png'}));
      check.close();
      if (ticket!==serial || !section.isConnected || projectScope!==scope) return;
      studioSave('preview.png',bytes);
      show();
      note.textContent='已更新预览图 · '+width+' × '+height;
    } catch(error) { if (ticket===serial && section.isConnected) note.textContent=error.message; }
  };
  function show() {
    const doc=studioDoc('preview.png');
    image.hidden=!doc;
    if (doc) {
      const url=URL.createObjectURL(new Blob([doc.bytes],{type:'image/png'}));
      const drop=()=>URL.revokeObjectURL(url);
      image.src=url;
      image.addEventListener('load',drop,{once:true});
      image.addEventListener('error',drop,{once:true});
    } else image.removeAttribute('src');
    restore.disabled=!doc || (doc.original ? sameBytes(doc.original,doc.bytes) : !!doc.saved);
    note.textContent=doc?'当前预览图':'该剧本没有自定义预览图';
  }
  show();
}
function studioCopyDialog(panel) {
  const d=popupStudio('另存为新剧本');
  const field=input(d,'新剧本目录名','',null);
  el('p',d,'游戏会在同一地图下创建新剧本。导回时，请选中此次导出的来源剧本。');
  btn(d,'选择要导出的文件',()=>{
    const tag=field.value.trim();
    if (!safePart(tag) || tag===projectScope.tag) throw Error('请填写与来源不同的有效剧本目录名');
    const copy={sourceTag:projectScope.tag,tag};
    d.close();panel.closest('dialog').close();window.openBundle(copy);
  });
}
// The dialog keeps the original slot identity even when multiple slots share a tag.
function studioEditorCountry(panel, tags) {
  const country=panel.closest('dialog.studio-parity')?.studioCountry;
  const main=studioDoc('');
  if (!country || country.original!==main?.original) return 1;
  const slots=main.countrySlots;
  if (country.originalSlot) {
    const slot=slots ? slots[country.originalSlot-1] : country.originalSlot;
    return slot>0 && slot<=tags.length ? slot : 1;
  }
  const matches=tags.flatMap((tag,index)=>tag===country.tag ? [index+1] : []);
  return matches.length===1 ? matches[0] : 1;
}
function studioSetEditorCountry(panel, tags, slot) {
  const dialog=panel.closest('dialog.studio-parity'), main=studioDoc('');
  const slots=main.countrySlots;
  dialog.studioCountry={original:main.original, originalSlot:slots ? slots.indexOf(slot)+1 : slot, tag:tags[slot-1]};
}
function studioCountryLinks(panel, goTo, current) {
  const links=el('div',panel);
  links.className='studio-country-links';
  for (const [label,section] of [['首都','国家与首都'],['开局','国家开局'],['工业','工业与法律'],['陆军','陆军与编制'],['海军','海军与船坞']]) {
    const link=btn(links,label,()=>goTo(section));
    link.setAttribute('aria-current',section===current?'page':'false');
  }
}
projectAPI.hasScenarioFiles=()=>!!(projectScope && studioDoc('') && studioDoc('_PD'));
projectAPI.creatorChangeSummary=()=>{
  const details=[];
  const owner=studioDoc('_PD');
  if (owner?.original && !sameBytes(owner.bytes,owner.original)) {
    const before=of(Wire.parse(owner.original).root,'lProvinceOwners'), after=of(studioGraph('_PD').root,'lProvinceOwners');
    let changed=0;
    for (let i=0;i<after.length;i++) if (i>=before.length||val(before[i],'value')!==val(after[i],'value')) changed++;
    details.push('归属已改 '+(changed+Math.max(0,before.length-after.length))+' 省');
  }
  if (M) {
    const original=originals.get(M);
    const before=original?studioNativeEventCount(original):0, after=M.native.length;
    details.push('原生事件 '+(before===after?after+' 条':before+' → '+after+' 条'));
  }
  if (editedF) details.push('国策已修改');
  if (editedE) details.push('事件文件已修改');
  return {scope:projectScope,complete:!!studioRuleExportFor(projectScope),details:details.join(' · ')};
};
function studioOpen(section, options={}) {
  const existing=document.querySelector('dialog.studio-parity[open]');
  if (existing && options?.reuse && typeof existing.studioGoto === 'function') {
    existing.studioGoto(section, options);
    return;
  }
  if (document.querySelector('dialog[open]')) return;
  const hasScenario=!!(projectScope && studioDoc('') && studioDoc('_PD'));
  const dialog=el('dialog',document.body);dialog.className='studio-parity';
  let dirty=false;
  const clearDirty=()=>{dirty=false;};
  if (typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.add(clearDirty);
  const head=el('div',dialog);head.className='studio-head';
  el('strong',head,'剧本编辑器');
  el('span',head,hasScenario?projectScope.map+' / '+projectScope.tag:'尚未打开剧本');
  const draftMirror=el('span',head,'');
  draftMirror.className='studio-draft-status';
  draftMirror.setAttribute('role','status');
  const hostDraft=parent?.document?.getElementById?.('draft');
  const syncDraft=()=>{if (hostDraft) draftMirror.textContent=hostDraft.textContent||'';};
  syncDraft();
  let draftObserver=null;
  if (hostDraft && typeof MutationObserver === 'function') {
    draftObserver=new MutationObserver(syncDraft);
    draftObserver.observe(hostDraft,{childList:true,characterData:true,subtree:true});
  }
  const rawClose=dialog.close.bind(dialog);
  function confirmDiscard(proceed) {
    if (!dirty) { proceed(); return; }
    if (document.querySelector('dialog.studio-confirm[open]')) return;
    const confirm=el('dialog',document.body);
    confirm.className='studio-confirm';
    confirm.onclose=()=>confirm.remove();
    el('p',confirm,'这一页还有未应用的修改。');
    const actions=el('div',confirm);
    actions.className='studio-confirm-actions';
    btn(actions,'放弃修改',()=>{
      dirty=false;
      confirm.close();
      proceed();
    });
    btn(actions,'继续编辑',()=>confirm.close());
    confirm.showModal();
  }
  function closeThen(after) {
    confirmDiscard(()=>{rawClose();if (after) after();});
  }
  dialog.studioCloseThen=closeThen;
  dialog.close=value=>{
    if (!dialog.open) return;
    if (dirty) { confirmDiscard(()=>rawClose(value)); return; }
    rawClose(value);
  };
  dialog.addEventListener('cancel',event=>{
    event.preventDefault();
    dialog.close();
  });
  dialog.onclose=()=>{
    if (draftObserver) draftObserver.disconnect();
    if (typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.delete(clearDirty);
    dialog.remove();
  };
  btn(head,'关闭',()=>dialog.close()).className='studio-close';
  const body=el('div',dialog);body.className='studio-body';
  const nav=el('nav',body);nav.setAttribute('aria-label','剧本编辑项目');
  const main=el('section',body);main.className='studio-fields';
  function onFieldEdit(event) {
    const target=event.target;
    if (!target || target.dataset?.studioNav==='1' || target.type==='search') return;
    if (!main.contains(target)) return;
    dirty=true;
  }
  main.addEventListener('input',onFieldEdit);
  main.addEventListener('change',onFieldEdit);
  const active=new Map();
  function applyTarget(opts={}) {
    if (!hasScenario) return;
    if (Number.isInteger(opts.country) && opts.country>=1) {
      const tags=of(studioGraph('').root,'lCivsTags').map(node=>node.s);
      if (opts.country<=tags.length) studioSetEditorCountry(main,tags,opts.country);
    }
    if (Number.isInteger(opts.province) && opts.province>=0) {
      dialog.studioProvince=opts.province;
    }
  }
  function renderSection(name) {
    const record=studioSections.find(([title])=>title===name);
    if (!record) throw Error('未知编辑项目 '+name);
    dirty=false;
    for (const [label,b] of active) b.setAttribute('aria-current',label===name?'page':'false');
    main.replaceChildren();el('h2',main,name);
    const group=active.get(name).closest('details');
    if (group) group.open=true;
    if (['国家与首都','国家开局','工业与法律','陆军与编制','海军与船坞'].includes(name)) {
      studioCountryLinks(main,openSection,name);
    }
    const fields=el('div',main);
    try { record[1](fields,name); }
    catch(error) { const message=el('p',fields,error.message);message.setAttribute('role','alert'); }
    main.scrollTop=0;dialog.dataset.section=name;
  }
  function openSection(name) {
    if (dialog.dataset.section===name) return;
    confirmDiscard(()=>renderSection(name));
  }
  dialog.studioGoto=(name, opts={})=>{
    confirmDiscard(()=>{
      applyTarget(opts);
      renderSection(name||dialog.dataset.section||'剧本设置');
    });
  };
  const sections=new Map();
  if (hasScenario) {
    for (const title of ['开局与军政','地图与外交规则','项目工具']) {
      const group=el('details',nav);
      const summary=el('summary',group);
      el('span',summary,title);
      sections.set(title,group);
    }
  }
  if (hasScenario) btn(sections.get('项目工具'),'新建剧本',()=>closeThen(()=>studioNewScenario()));
  if (hasScenario) {
    const useReferences=btn(sections.get('项目工具'),'使用已打开的游戏资料',async()=>{
      useReferences.disabled=true;
      notice.textContent='正在读取游戏资料…';
      try {
        const {loaded,reused,removed}=await studioUseGlobalReferences();
        if (!dialog.open) return;
        if (loaded||removed) renderSection(dialog.dataset.section);
        notice.textContent=loaded||reused ? '已载入 '+loaded+' 项资料，保留 '+reused+' 项已有资料'
          : '该资源包缺少可用于本剧本的政治或地图资料';
      } catch(error) { notice.textContent=error.message; }
      finally { useReferences.disabled=false; }
    });
  }
  if (hasScenario) {
    const mainPages=['剧本设置','省份与地图','国家与首都','预览与检查'];
    for (const title of mainPages) {
      const item=btn(nav,title,()=>openSection(title));
      nav.insertBefore(item,nav.querySelector('details'));
      active.set(title,item);
    }
    for (const [title] of studioSections) {
      if (active.has(title)) continue;
      const group=['国家开局','工业与法律','陆军与编制','海军与船坞','开局政治'].includes(title)?'开局与军政':'地图与外交规则';
      active.set(title,btn(sections.get(group),title,()=>openSection(title)));
    }
    btn(sections.get('项目工具'),'国策画布',()=>closeThen(()=>parent.document.getElementById('focus').click()));
    btn(sections.get('项目工具'),'事件编辑',()=>closeThen());
    for (const group of sections.values()) {
      const badge=el('span',group.querySelector('summary'),'（'+group.querySelectorAll('button').length+'）');
      badge.className='studio-count';
    }
  }
  const footer=el('div',dialog);footer.className='studio-footer';
  const notice=el('output',footer);
  if (hasScenario) {
    btn(footer,'撤销上次修改',()=>{
      try {
        const changed=studioUndo();
        if(changed)renderSection(dialog.dataset.section);
        notice.textContent=changed?'已撤销':'没有可撤销的编辑';
      } catch(error) { notice.textContent=error.message; }
    });
    btn(footer,'重做',()=>{
      try {
        const changed=studioRedo();
        if(changed)renderSection(dialog.dataset.section);
        notice.textContent=changed?'已重做':'没有可重做的编辑';
      } catch(error) { notice.textContent=error.message; }
    });
    btn(footer,'查找',()=>{
      if (typeof parent?.creatorSearch === 'function') parent.creatorSearch({allowModal:true});
    });
    btn(footer,'另存为新剧本',()=>studioCopyDialog(main));
    btn(footer,'检查与导出',()=>closeThen(()=>parent.document.getElementById('export').click()));
  } else {
    btn(footer,'查找',()=>{notice.textContent='请先打开剧本';});
  }
  dialog.showModal();
  if (hasScenario) {
    applyTarget(options);
    renderSection(section||'剧本设置');
  }
  else el('p',main,'请在顶部打开同一地图的完整剧本 ZIP。可编辑该剧本，也可把地图作为新建剧本的模板。');
}
projectAPI.scenarioEditor=studioOpen;
projectAPI.closeScenarioEditor=(after)=>{
  const existing=document.querySelector('dialog.studio-parity[open]');
  if (!existing) { if (after) after(); return; }
  if (typeof existing.studioCloseThen === 'function') existing.studioCloseThen(after);
  else { existing.close(); if (after) after(); }
};
projectAPI.searchIndex=()=>{
  const hasScenario=!!(projectScope && (studioDoc('') || studioDoc('_PD')));
  const countries=[], provinces=[], focuses=[], events=[];
  if (studioDoc('')) {
    const tags=of(studioGraph('').root,'lCivsTags').map(node=>node.s);
    for (let i=0;i<tags.length;i++) {
      const tag=tags[i];
      const zh=(typeof countryNames==='object'&&countryNames&&typeof countryAlias==='function')
        ?(countryNames[countryAlias(tag)]||''):'';
      countries.push({kind:'country',slot:i+1,tag,name:zh});
    }
  }
  if (studioDoc('_PD')) {
    const count=of(studioGraph('_PD').root,'lProvinceOwners').length;
    for (let i=0;i<count;i++) {
      const pname=projectHost?.provinceName?.(i)||'';
      provinces.push({kind:'province',id:i,name:pname});
    }
  }
  if (F?.trees) {
    for (const [tree,nodes] of Object.entries(F.trees)) {
      if (!Array.isArray(nodes)) continue;
      for (const node of nodes) {
        if (node && typeof node==='object' && node.id) {
          focuses.push({kind:'focus',tree,id:String(node.id),name:node.name?String(node.name):''});
        }
      }
    }
  }
  if (M?.native) {
    for (const row of M.native) {
      const id=val(row,'sEventTag');
      if (id) events.push({kind:'event',id:String(id),title:String(val(row,'sEventName')||'')});
    }
  }
  return {hasScenario,countries,provinces,focuses,events};
};
