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
  btn(panel,'剧本检查',()=>{panel.closest('dialog').close();parent.document.getElementById('audit').click()});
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
  change.parentElement?.classList?.add('studio-file-pick');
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
  for (const open of document.querySelectorAll('dialog[open]:not(.studio-parity)')) open.close();
  const d=popupStudio('另存为新剧本');
  const field=input(d,'新剧本目录名','',null);
  el('p',d,'游戏会在同一地图下创建新剧本。导回时，请选中此次导出的来源剧本。');
  btn(d,'选择要导出的文件',()=>{
    const tag=field.value.trim();
    if (!safePart(tag) || tag===projectScope.tag) throw Error('请填写与来源不同的有效剧本目录名');
    const copy={sourceTag:projectScope.tag,tag};
    d.close();panel?.closest?.('dialog')?.close();window.openBundle(copy);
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
function studioInstallBackHook() {
  try {
    const host=parent;
    if (!host || typeof host.dismissEditorLayer !== 'function' || host.dismissEditorLayer._studioParityWrapped) return;
    const original=host.dismissEditorLayer;
    const wrapped=()=>{
      if (host.document?.querySelector?.('dialog[open]')) return original();
      const dialogs=document.querySelectorAll('dialog[open]');
      const top=dialogs[dialogs.length-1];
      if (top && top.classList?.contains('studio-parity') && typeof top.studioBack === 'function') {
        top.studioBack();
        return true;
      }
      return original();
    };
    wrapped._studioParityWrapped=true;
    host.dismissEditorLayer=wrapped;
  } catch {}
}
function studioAttachNavToggle(dialog, head, nav, main, insertAfter) {
  const isNarrow=()=>(dialog.clientWidth || window.innerWidth) < 700;
  const toggle=document.createElement('button');
  toggle.type='button';
  toggle.className='studio-nav-toggle';
  toggle.textContent='☰ 分区';
  toggle.setAttribute('aria-label','分区');
  const sync=()=>{
    const expanded=dialog.dataset.navOpen==='1' || dialog.dataset.navCollapsed!=='1';
    toggle.setAttribute('aria-expanded',expanded?'true':'false');
  };
  toggle.onclick=()=>{
    if (isNarrow()) {
      if (dialog.dataset.navOpen==='1') {
        delete dialog.dataset.navOpen;
        dialog.dataset.navCollapsed='1';
      } else if (dialog.dataset.navCollapsed==='1') {
        delete dialog.dataset.navCollapsed;
        dialog.dataset.navOpen='1';
      } else {
        dialog.dataset.navCollapsed='1';
      }
    } else {
      delete dialog.dataset.navOpen;
      if (dialog.dataset.navCollapsed==='1') delete dialog.dataset.navCollapsed;
      else dialog.dataset.navCollapsed='1';
    }
    sync();
  };
  if (insertAfter && insertAfter.parentNode===head) insertAfter.insertAdjacentElement('afterend',toggle);
  else head.prepend(toggle);
  const closeDrawer=()=>{
    if (dialog.dataset.navOpen==='1') {
      delete dialog.dataset.navOpen;
      dialog.dataset.navCollapsed='1';
      sync();
    }
  };
  main.addEventListener('pointerdown',()=>{ if (isNarrow()) closeDrawer(); });
  window.addEventListener('resize',sync);
  dialog.addEventListener('close',()=>window.removeEventListener('resize',sync),{once:true});
  sync();
  return {toggle,sync,closeDrawer};
}
function studioOpen(section, options={}) {
  studioInstallBackHook();
  const existing=document.querySelector('dialog.studio-parity[open]');
  if (existing && options?.reuse && typeof existing.studioGoto === 'function') {
    existing.studioGoto(section, options);
    return;
  }
  if (document.querySelector('dialog[open]')) return;
  const hasScenario=!!(projectScope && studioDoc('') && studioDoc('_PD'));
  const dialog=el('dialog',document.body);dialog.className='studio-parity';
  dialog.dataset.editorKind='scenario';
  // 编辑器内同一页可以有多张独立提交的表单，隐藏的国家卡片也要保留未应用状态。
  const dirty=new Set();
  const editGroup=node=>node.closest('[data-studio-apply]')||node.closest('fieldset')||main;
  let actionEvent;
  const sectionHistory=[];
  const MAX_HISTORY=20;
  const syncBackBtn=()=>{
    backBtn.title=sectionHistory.length?'返回上一分区':'返回并关闭剧本编辑器';
  };
  const pushHistory=prev=>{
    if (!prev) return;
    sectionHistory.push(prev);
    if (sectionHistory.length>MAX_HISTORY) sectionHistory.shift();
    syncBackBtn();
  };
  const clearDirty=()=>{
    if (actionEvent?.eventPhase) dirty.delete(editGroup(actionEvent.target));
  };
  if (typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.add(clearDirty);
  const head=el('div',dialog);head.className='studio-head';
  const backBtn=btn(head,'‹ 返回',()=>stepBack());
  backBtn.className='studio-back';
  backBtn.setAttribute('aria-label','返回');
  syncBackBtn();
  const titleBox=el('div',head);titleBox.className='studio-head-title';
  const titleMain=el('div',titleBox);titleMain.className='studio-head-main';
  el('strong',titleMain,'剧本编辑器');
  const scopeSpan=el('span',titleMain,hasScenario?projectScope.map+' / '+projectScope.tag:'尚未打开剧本');
  scopeSpan.className='studio-head-scope';
  const draftMirror=el('span',titleBox,'');
  draftMirror.className='studio-draft-status';
  const hostDraft=parent?.document?.getElementById?.('draft');
  const syncDraft=()=>{if (hostDraft) draftMirror.textContent=hostDraft.textContent||'';};
  syncDraft();
  let draftObserver=null;
  if (hostDraft && typeof MutationObserver === 'function') {
    draftObserver=new MutationObserver(syncDraft);
    draftObserver.observe(hostDraft,{childList:true,characterData:true,subtree:true});
  }
  const headActions=el('div',head);headActions.className='studio-head-actions';
  const rawClose=dialog.close.bind(dialog);
  function confirmDiscard(proceed) {
    if (!dirty.size) { proceed(); return; }
    if (document.querySelector('dialog.studio-confirm[open]')) return;
    for (const open of document.querySelectorAll('dialog[open]:not(.studio-parity)')) open.close();
    const confirm=el('dialog',document.body);
    confirm.className='studio-confirm';
    confirm.onclose=()=>confirm.remove();
    el('p',confirm,'这一页还有未应用的修改。');
    const actions=el('div',confirm);
    actions.className='studio-confirm-actions';
    btn(actions,'放弃修改',()=>{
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
    if (dirty.size) { confirmDiscard(()=>rawClose(value)); return; }
    rawClose(value);
  };
  function stepBack() {
    if (!dialog.open) return;
    if (sectionHistory.length) {
      confirmDiscard(()=>{
        const prev=sectionHistory.pop();
        syncBackBtn();
        if (prev) renderSection(prev);
      });
      return;
    }
    dialog.close();
  }
  dialog.studioBack=stepBack;
  dialog.addEventListener('cancel',event=>{
    event.preventDefault();
    stepBack();
  });
  dialog.onclose=()=>{
    if (draftObserver) draftObserver.disconnect();
    if (typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.delete(clearDirty);
    dialog.remove();
    try { parent?.creatorSyncHeaderState?.(); } catch {}
  };
  const body=el('div',dialog);body.className='studio-body';
  const nav=el('nav',body);nav.setAttribute('aria-label','剧本编辑项目');
  const main=el('section',body);main.className='studio-fields';
  const navCtl=hasScenario ? studioAttachNavToggle(dialog,head,nav,main,backBtn) : null;
  function onFieldEdit(event) {
    const target=event.target;
    if (!target || target.dataset?.studioNav==='1' || target.type==='search') return;
    if (!main.contains(target)) return;
    dirty.add(editGroup(target));
  }
  main.addEventListener('click',event=>{actionEvent=event;},true);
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
    dirty.clear();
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
    if (navCtl) navCtl.closeDrawer();
  }
  function openSection(name) {
    if (dialog.dataset.section===name) { if (navCtl) navCtl.closeDrawer(); return; }
    confirmDiscard(()=>{
      pushHistory(dialog.dataset.section);
      renderSection(name);
    });
  }
  dialog.studioGoto=(name, opts={})=>{
    confirmDiscard(()=>{
      const target=name||dialog.dataset.section||'剧本设置';
      if (dialog.dataset.section && dialog.dataset.section!==target) pushHistory(dialog.dataset.section);
      applyTarget(opts);
      renderSection(target);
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
    for (const group of sections.values()) {
      const badge=el('span',group.querySelector('summary'),'（'+group.querySelectorAll('button').length+'）');
      badge.className='studio-count';
    }
  }
  const footer=el('div',dialog);footer.className='studio-footer studio-footer-slim';
  const notice=el('output',footer);
  if (hasScenario) {
    function editHistory(label,stack,apply) {
      if(!stack.length) { notice.textContent='没有可'+label+'的编辑'; return; }
      confirmDiscard(()=>{
        try {
          if(apply()) {
            renderSection(dialog.dataset.section);
            notice.textContent='已'+label;
          }
        } catch(error) { notice.textContent=error.message; }
      });
    }
    const undoBtn=btn(headActions,'撤销',()=>editHistory('撤销',studioHistory,studioUndo));
    undoBtn.setAttribute('aria-label','撤销上次修改');
    undoBtn.title='撤销上次修改';
    btn(headActions,'重做',()=>editHistory('重做',studioRedoHistory,studioRedo));
    btn(headActions,'查找',()=>{
      if (typeof parent?.creatorSearch === 'function') parent.creatorSearch({allowModal:true});
    });
    const exportBtn=btn(headActions,'导出',()=>closeThen(()=>parent.document.getElementById('export').click()));
    exportBtn.className='studio-primary-action';
    exportBtn.setAttribute('aria-label','检查与导出');
    exportBtn.title='检查与导出';
  } else {
    btn(headActions,'查找',()=>{notice.textContent='请先打开剧本';});
  }
  dialog.showModal();
  try { parent?.creatorSyncHeaderState?.(); } catch {}
  if (navCtl) navCtl.sync();
  if (hasScenario) {
    applyTarget(options);
    renderSection(section||'剧本设置');
  } else {
    el('p',main,'尚未打开剧本。请先打开一份完整剧本 ZIP，或从最近项目中继续制作。');
    const emptyActions=el('div',main);
    emptyActions.className='studio-empty-actions';
    const openBtn=btn(emptyActions,'打开剧本 ZIP',()=>{
      rawClose();
      parent?.document?.getElementById?.('open')?.click();
    });
    openBtn.className='studio-primary-action';
    btn(emptyActions,'最近项目',()=>{
      rawClose();
      parent?.creatorContinue?.();
    });
  }
}
queueMicrotask(()=>{
  if (typeof projectAPI.globalEditor !== 'function' || projectAPI.globalEditor._studioPageWrapped) return;
  const origGlobal=projectAPI.globalEditor;
  const wrappedGlobal=(...args)=>{
    studioInstallBackHook();
    const result=origGlobal(...args);
    const dialog=document.querySelector('dialog.studio-parity[open]');
    if (!dialog || dialog.dataset.studioGlobalEnhanced) return result;
    dialog.dataset.studioGlobalEnhanced='1';
    const head=dialog.querySelector('.studio-head');
    const nav=dialog.querySelector('.studio-body > nav');
    const main=dialog.querySelector('.studio-body > .studio-fields');
    if (head && nav && main) {
      const history=[];
      let steppingBack=false;
      const backBtn=document.createElement('button');
      backBtn.type='button';
      backBtn.className='studio-back';
      backBtn.textContent='‹ 返回';
      backBtn.setAttribute('aria-label','返回');
      head.prepend(backBtn);
      const navCtl=studioAttachNavToggle(dialog,head,nav,main,backBtn);
      nav.addEventListener('click',event=>{
        const target=event.target?.closest?.('button');
        if (!target || target.disabled) return;
        const next=target.textContent;
        const prev=dialog.dataset.section;
        if (!steppingBack && prev && next && prev!==next) {
          history.push(prev);
          if (history.length>20) history.shift();
        }
        navCtl.closeDrawer();
      },true);
      const stepBack=()=>{
        if (!dialog.open) return;
        while (history.length) {
          const prev=history.pop();
          const btnMatch=[...nav.querySelectorAll('button')].find(b=>b.textContent===prev && !b.disabled);
          if (btnMatch) {
            steppingBack=true;
            try { btnMatch.click(); } finally { steppingBack=false; }
            return;
          }
        }
        dialog.close();
      };
      backBtn.onclick=stepBack;
      dialog.studioBack=stepBack;
      dialog.addEventListener('cancel',event=>{
        event.preventDefault();
        stepBack();
      });
    }
    return result;
  };
  wrappedGlobal._studioPageWrapped=true;
  projectAPI.globalEditor=wrappedGlobal;
});
projectAPI.scenarioEditor=studioOpen;
projectAPI.copyScenarioDialog=()=>studioCopyDialog();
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
(function studioInstallViewportAndFocusHelpers() {
  if (typeof document === 'undefined') return;
  document.addEventListener('focusin', event => {
    const target = event.target;
    if (!target || !target.matches?.('input:not([type=file]):not([type=checkbox]):not([type=radio]), textarea, select')) return;
    if (typeof target.scrollIntoView === 'function') {
      setTimeout(() => {
        if (document.activeElement === target) {
          try { target.scrollIntoView({ block: 'center', inline: 'nearest' }); } catch {}
        }
      }, 120);
    }
  });
  const syncViewport = () => {
    const h = window.visualViewport ? window.visualViewport.height : window.innerHeight;
    document.documentElement.classList.toggle('studio-short-viewport', h <= 300);
  };
  if (window.visualViewport) window.visualViewport.addEventListener('resize', syncViewport);
  window.addEventListener('resize', syncViewport);
  syncViewport();
})();
