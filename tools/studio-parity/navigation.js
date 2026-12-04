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
  image.style.cssText='max-width:100%;max-height:240px;object-fit:contain';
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
function studioOpen(section) {
  if (document.querySelector('dialog[open]')) return;
  const hasScenario=!!(projectScope && studioDoc('') && studioDoc('_PD'));
  const dialog=el('dialog',document.body);dialog.className='studio-parity';
  dialog.onclose=()=>dialog.remove();
  const head=el('div',dialog);head.className='studio-head';
  el('strong',head,'剧本编辑器');
  el('span',head,hasScenario?projectScope.map+' / '+projectScope.tag:'尚未打开剧本');
  btn(head,'关闭',()=>dialog.close()).className='studio-close';
  const body=el('div',dialog);body.className='studio-body';
  const nav=el('nav',body);nav.setAttribute('aria-label','剧本编辑项目');
  const main=el('section',body);main.className='studio-fields';
  const active=new Map();
  function openSection(name) {
    const record=studioSections.find(([title])=>title===name);
    if (!record) throw Error('未知编辑项目 '+name);
    for (const [label,b] of active) b.setAttribute('aria-current',label===name?'page':'false');
    main.replaceChildren();el('h2',main,name);
    try { record[1](main,name); }
    catch(error) { const message=el('p',main,error.message);message.setAttribute('role','alert'); }
    main.scrollTop=0;dialog.dataset.section=name;
  }
  if (hasScenario) btn(nav,'新建剧本',()=>{dialog.close();studioNewScenario()});
  if (hasScenario) {
    const useReferences=btn(nav,'使用已打开的游戏资料',async()=>{
      useReferences.disabled=true;
      notice.textContent='正在读取游戏资料…';
      try {
        const {loaded,reused,removed}=await studioUseGlobalReferences();
        if (!dialog.open) return;
        if (loaded||removed) openSection(dialog.dataset.section);
        notice.textContent=loaded||reused ? '已载入 '+loaded+' 项资料，保留 '+reused+' 项已有资料'
          : '该资源包缺少可用于本剧本的政治或地图资料';
      } catch(error) { notice.textContent=error.message; }
      finally { useReferences.disabled=false; }
    });
  }
  if (hasScenario) {
    for (const [name] of studioSections) active.set(name,btn(nav,name,()=>openSection(name)));
    btn(nav,'国策画布',()=>{dialog.close();parent.document.getElementById('focus').click()});
    btn(nav,'事件编辑',()=>dialog.close());
  }
  const footer=el('div',dialog);footer.className='studio-footer';
  const notice=el('output',footer);
  if (hasScenario) {
    btn(footer,'撤销上次修改',()=>{
      try {
        const changed=studioUndo();
        if(changed)openSection(dialog.dataset.section);
        notice.textContent=changed?'已撤销':'没有可撤销的编辑';
      } catch(error) { notice.textContent=error.message; }
    });
    btn(footer,'另存为新剧本',()=>studioCopyDialog(main));
    btn(footer,'导出修改',()=>{dialog.close();window.openBundle()});
  }
  dialog.showModal();
  if (hasScenario) openSection(section||'剧本设置');
  else el('p',main,'请在顶部打开同一地图的完整剧本 ZIP。可编辑该剧本，也可把地图作为新建剧本的模板。');
}
projectAPI.scenarioEditor=studioOpen;
