const atlasResourcesDatabase=(()=>{
  let opening;
  return ()=>opening||=(new Promise((resolve,reject)=>{
    const request=indexedDB.open('aoc2-atlas-project',1);
    request.onupgradeneeded=()=>{
      for(const store of ['bindings','archives','geometry'])request.result.createObjectStore(store);
    };
    request.onsuccess=()=>resolve(request.result);
    request.onerror=()=>reject(request.error);
  })).catch(error=>{opening=null;throw error;});
})();
const atlasGeometryMemory=new Map();
const atlasNavyProvincesMemory=new Map();
const atlasGameLoads=new Map();
const atlasGameErrors=new Map();
const atlasColorMemory=new Map();
let atlasProvinceNames=[];
let atlasProvinceCities=new Map();
const atlasUncachedNotice='省份轮廓在本次会话可用。设备未能保存轮廓缓存，下次将从版图包重新读取。';
const atlasBuiltinArchiveName='KR-Studio 内置 Earth 6596.zip';
const atlasBuiltinErrors=new Map();
const atlasBuiltinAttempted=new Set();
const atlasBuiltinPending=new Map();
let atlasBuiltinFileCache=null;

function atlasBuiltinSpec() {
  const node=parent.document?.getElementById('studio-builtin-earth');
  if(!node)return null;
  const text=node.textContent?.trim();
  if(!text)return null;
  return {
    node,
    map:node.dataset.map||'Earth',
    provinces:Number(node.dataset.provinces||0),
    sha256:node.dataset.sha256||'',
  };
}

function atlasBuiltinMatches(layout,spec=atlasBuiltinSpec()) {
  return !!(spec&&layout&&layout.map===spec.map&&layout.count===spec.provinces);
}

function atlasBuiltinFile() {
  const spec=atlasBuiltinSpec();
  if(!spec)return null;
  if(atlasBuiltinFileCache)return atlasBuiltinFileCache;
  const binary=atob(spec.node.textContent.trim());
  const bytes=new Uint8Array(binary.length);
  for(let i=0;i<binary.length;i++)bytes[i]=binary.charCodeAt(i);
  atlasBuiltinFileCache=new File([bytes],atlasBuiltinArchiveName,{type:'application/zip'});
  return atlasBuiltinFileCache;
}

function atlasSetDraftStatus(text) {
  const node=parent.document?.getElementById('draft');
  if(node)node.textContent=text;
}

async function atlasGet(store,key) {
  const db=await atlasResourcesDatabase();
  return new Promise((resolve,reject)=>{
    const request=db.transaction(store,'readonly').objectStore(store).get(key);
    request.onsuccess=()=>resolve(request.result||null);
    request.onerror=()=>reject(request.error);
  });
}

async function atlasArchivePresent(key) {
  const db=await atlasResourcesDatabase();
  return new Promise((resolve,reject)=>{
    const request=db.transaction('archives','readonly').objectStore('archives').getKey(key);
    request.onsuccess=()=>resolve(request.result!==undefined);
    request.onerror=()=>reject(request.error);
  });
}

async function atlasStoreBinding(id,role,value,archive) {
  const db=await atlasResourcesDatabase();
  await new Promise((resolve,reject)=>{
    const transaction=db.transaction(['bindings','archives'],'readwrite');
    const bindings=transaction.objectStore('bindings'),archives=transaction.objectStore('archives');
    const current=bindings.getAll(),keys=bindings.getAllKeys();
    transaction.oncomplete=resolve;
    let failure;
    transaction.onabort=()=>reject(failure||transaction.error||current.error||keys.error||Error('资源绑定写入失败'));
    const change=()=>{
      if(current.readyState!=='done'||keys.readyState!=='done')return;
      const prior=current.result[keys.result.indexOf(id)]||{};
      const next={...prior,[role]:value};
      const remaining=current.result.filter((_,index)=>keys.result[index]!==id);
      if(archive) {
        const exists=archives.getKey(value.archiveId);
        exists.onsuccess=()=>{
          if(exists.result!==undefined)return;
          try {archives.put(archive,value.archiveId);}
          catch(error){failure=error;transaction.abort();}
        };
      }
      if(next.map||next.game)bindings.put(next,id);
      else bindings.delete(id);
      const displaced=prior[role]?.archiveId;
      if(displaced&&displaced!==value?.archiveId&&
          ![next,...remaining].some(binding=>binding.map?.archiveId===displaced||binding.game?.archiveId===displaced))
        archives.delete(displaced);
    };
    current.onsuccess=keys.onsuccess=change;
  });
  parent.dispatchEvent(new Event('studio-atlas-bindings-changed'));
}

async function atlasCurrentProject() {
  const projects=projectHost.projects;
  if(projects?.current)return projects.current();
  const list=await projects?.list();
  return list?.projects.find(item=>item.id===list.currentId)||null;
}

function atlasScenarioLayout() {
  if(!projectScope||!studioDoc('_PD'))fail('请先打开含省份归属的完整剧本');
  const main=studioGraph('').root;
  const marker=hasField(main,'depositsMapKey')?get(main,'depositsMapKey')?.s:null;
  const layout=/^([^:|]+):\d+:shape-([a-f\d]{1,16})(?:\||$)/.exec(marker||'');
  return {map:projectScope.map||layout?.[1]||'',count:of(studioGraph('_PD').root,'lProvinceOwners').length,
    shape:layout?.[2]||null};
}

async function atlasArchiveFingerprint(archive,files) {
  const digest=[], span=4*1024*1024;
  for(let offset=0;offset<archive.file.size;offset+=span){
    digest.push(await globalDigest(new Uint8Array(await archive.file.slice(offset,offset+span).arrayBuffer())));
  }
  return globalDigest(studioEncoder.encode(JSON.stringify([files.map(file=>[file.name,file.size]).sort(),digest])));
}

async function atlasArchiveWorkspace(binding) {
  const archived=await atlasGet('archives',binding.archiveId);
  if(!archived)fail('此项目的资源缓存已缺失，请重新关联原文件');
  return {...globalIndex(await studioZip.open(archived.files)),edits:new Map()};
}

async function atlasGeometryKey(workspace,layout) {
  const source=studioGlobalGeometrySource(layout.map,layout.count,workspace);
  const loose=source.root+'/data/provinces/';
  const names=source.path?[source.path]:globalFiles(loose,workspace).filter(path=>/^\d+$/.test(path.slice(loose.length)));
  if(source.path==='map/Earth/data/Earth_6596.dat'&&workspace.visible.has('map/Earth/data/Earth_6596.idx'))
    names.push('map/Earth/data/Earth_6596.idx');
  const digest=[];
  for(const path of names){
    const entry=workspace.visible.get(path);
    if(!entry)fail('资源包缺少省份文件 · '+path);
    digest.push([path,entry.length,entry.crc]);
  }
  return globalDigest(studioEncoder.encode(JSON.stringify([1,layout.map,layout.count,digest])));
}

function atlasPointInPolygon(x,y,points) {
  let inside=false;
  for(let i=0,j=points.length-1;i<points.length;j=i++){
    const xi=points[i][0],yi=points[i][1],xj=points[j][0],yj=points[j][1];
    if(((yi>y)!==(yj>y))&&(x<(xj-xi)*(y-yi)/(yj-yi)+xi))inside=!inside;
  }
  return inside;
}

async function atlasReadProvinceMeta(workspace,mapName,shapes) {
  const root='map/'+mapName+'/';
  let provinceNames=[];
  try {
    const data=await globalRead(root+'province_names/names',workspace);
    const text=typeof globalMapSetData==='object'&&globalMapSetData
      ?globalMapSetData.readText(data)
      :(data?studioDecoder.decode(data):'');
    if(text){
      provinceNames=text.split(/\r?\n/);
      if(provinceNames.at(-1)==='')provinceNames.pop();
    }
  }catch{}
  const provinceCities=new Map();
  if(shapes&&shapes.size&&typeof globalMapSetData==='object'&&globalMapSetData){
    const landRows=[];
    for(const row of shapes.values()){
      if(row&&row.sea!==true&&Array.isArray(row.points)&&row.points.length>=3)landRows.push(row);
    }
    for(let level=0;level<=4;level++){
      let catalogue;
      try {
        const raw=await globalRead(globalMapSetData.cityPath(root,level),workspace);
        if(!raw)continue;
        catalogue=globalMapSetData.cityCatalogue(raw);
      }catch{continue;}
      for(const city of catalogue.cities){
        const name=city?.Name?.trim();
        if(!name)continue;
        const cx=city.x,cy=city.y;
        for(let i=0;i<landRows.length;i++){
          const row=landRows[i];
          if(cx<row.minX||cx>row.maxX||cy<row.minY||cy>row.maxY)continue;
          if(atlasPointInPolygon(cx,cy,row.points)){
            if(!provinceCities.has(row.id))provinceCities.set(row.id,name);
            break;
          }
        }
      }
    }
  }
  return {provinceNames,provinceCities};
}

function atlasApplyProvinceMeta(record) {
  atlasProvinceNames=Array.isArray(record?.provinceNames)?record.provinceNames:[];
  atlasProvinceCities=record?.provinceCities instanceof Map?record.provinceCities:new Map();
}

async function atlasGeometryRecord(workspace,layout,progress) {
  const key=await atlasGeometryKey(workspace,layout);
  let record=atlasGeometryMemory.get(key)||await atlasGet('geometry',key).catch(()=>null);
  if(record){
    atlasCheckGeometryRecord(record,key,layout);
    if(!Array.isArray(record.provinceNames)||!(record.provinceCities instanceof Map)){
      const meta=await atlasReadProvinceMeta(workspace,layout.map,record.shapes);
      record={...record,provinceNames:meta.provinceNames,provinceCities:meta.provinceCities};
    }
  }
  else {
    const shapes=new Map();
    let shape;
    await studioGlobalGeometry(layout.map,layout.count,row=>shapes.set(row.id,row),progress,workspace,
      model=>{shape=studioMapStableGeometry(model)});
    if(!shapes.size)fail('版图没有可绘制的省份轮廓');
    const meta=await atlasReadProvinceMeta(workspace,layout.map,shapes);
    record={key,shape,shapes,map:layout.map,count:layout.count,
      provinceNames:meta.provinceNames,provinceCities:meta.provinceCities};
  }
  atlasGeometryMemory.delete(key);
  atlasGeometryMemory.set(key,record);
  if(atlasGeometryMemory.size>2)atlasGeometryMemory.delete(atlasGeometryMemory.keys().next().value);
  return record;
}

function atlasCheckGeometryRecord(record,key,layout) {
  if(record.key!==key||record.map!==layout.map||record.count!==layout.count||
     !/^[a-f\d]{1,16}$/.test(record.shape)||!(record.shapes instanceof Map)||!record.shapes.size)
    fail('省份轮廓缓存格式无效，请重新关联版图');
}

async function atlasValidateLayout(workspace,layout,record) {
  if(!layout.shape||layout.shape===record.shape)return;
  const bytes=await globalRead('map/'+layout.map+'/data/studio-map-layout.json',workspace);
  const lineage=bytes&&bytes.length<=8192?JSON.parse(studioDecoder.decode(bytes)):null;
  if(lineage?.version!==1||lineage.map!==layout.map||lineage.provinces!==layout.count||lineage.shape!==record.shape||
      !Array.isArray(lineage.previous)||!lineage.previous.includes(layout.shape))
    fail('同名版图的省号布局与剧本不符，请关联该剧本使用的原版图');
}

async function atlasRememberGeometry(record) {
  try {
    const db=await atlasResourcesDatabase();
    await new Promise((resolve,reject)=>{
      const transaction=db.transaction('geometry','readwrite'),store=transaction.objectStore('geometry');
      const keys=store.getAllKeys();
      keys.onsuccess=()=>{
        const older=keys.result.filter(key=>key!==record.key);
        for(const key of older.slice(0,Math.max(0,older.length-3)))store.delete(key);
        store.put(record,record.key);
      };
      transaction.oncomplete=resolve;
      transaction.onabort=()=>reject(transaction.error||keys.error);
    });
    return true;
  }catch{return false;}
}

async function atlasRestoreGeometry(progress=()=>{},notice=()=>{}) {
  const scope=projectScope, project=await atlasCurrentProject();
  if(!project?.id||scope!==projectScope)return false;
  const layout=atlasScenarioLayout(),binding=(await atlasGet('bindings',project.id))?.map;
  if(!binding)return false;
  if(layout.map&&binding.map!==layout.map||binding.provinces!==layout.count||
     layout.shape!==binding.scenarioShape&&layout.shape!==binding.shape)
    fail('已关联的版图与当前剧本布局不符，请重新关联');
  layout.map=binding.map;
  if(!await atlasArchivePresent(binding.archiveId))fail('已关联的版图包缓存缺失，请重新关联原文件');
  let record=atlasGeometryMemory.get(binding.geometryKey)||await atlasGet('geometry',binding.geometryKey).catch(()=>null);
  if(record){
    atlasCheckGeometryRecord(record,binding.geometryKey,layout);
    if(!Array.isArray(record.provinceNames)||!(record.provinceCities instanceof Map)){
      const workspace=await atlasArchiveWorkspace(binding);
      const meta=await atlasReadProvinceMeta(workspace,layout.map,record.shapes);
      record={...record,provinceNames:meta.provinceNames,provinceCities:meta.provinceCities};
      atlasGeometryMemory.set(binding.geometryKey,record);
      await atlasRememberGeometry(record);
    }
  }
  else{
    const workspace=await atlasArchiveWorkspace(binding);
    record=await atlasGeometryRecord(workspace,layout,progress);
    await atlasValidateLayout(workspace,layout,record);
    if(!await atlasRememberGeometry(record))notice(atlasUncachedNotice);
  }
  if(scope!==projectScope||(await atlasCurrentProject())?.id!==project.id||
     (await atlasGet('bindings',project.id))?.map?.geometryKey!==binding.geometryKey)return false;
  geometry=record.shapes;
  atlasApplyProvinceMeta(record);
  studioGlobalGeometryToken=null;
  await projectAPI.adoptDerivedAtlasLayout?.(record);
  parent.dispatchEvent(new Event('studio-atlas-geometry-ready'));
  return true;
}

const atlasGamePaths=path=>/^(?:frontline\/(?:parties|political_rules)\.json|game\/(?:Ages\.json|Governments\.json|civilizations(?:_editor)?\/Age_of_Civilizations|pallets_of_civs_colors\/(?:[^/]+\/)?Age_of_Civilizations|languages\/civilizations\/Bundle[^/]*\.properties))$/.test(path);

async function atlasReadGameRegistry(workspace) {
  const paths=globalFiles('',workspace).filter(atlasGamePaths);
  if(!paths.length)fail('游戏资源包缺少可读取的文明名册、政体或时代配置');
  return Promise.all(paths.map(async path=>[path,await globalRead(path,workspace)]));
}

function atlasApplyGameRegistry(entries,archiveId) {
  const next=new Map(provinceProject.docs);
  const added=new Set();
  let changed=false;
  for(const [path,bytes] of entries){
    const key='reference:'+path,current=next.get(key);
    if(!bytes||current&&!current.referenceOrigin)continue;
    added.add(key);
    if(current?.referenceOrigin==='atlas-game'&&current.referenceArchive===archiveId&&sameBytes(current.bytes,bytes))continue;
    next.set(key,{name:path,bytes,original:bytes,saved:bytes,readOnly:true,referenceOrigin:'atlas-game',referenceArchive:archiveId});
    changed=true;
  }
  for(const [key,doc] of next)if(doc.referenceOrigin==='atlas-game'&&!added.has(key)){
    next.delete(key);changed=true;
  }
  if(changed){provinceProject.docs=next;projectHost.changed(window);}
}

async function atlasRestoreGameRegistry() {
  const project=await atlasCurrentProject(),scope=projectScope;
  if(!project?.id||!scope)return;
  const game=(await atlasGet('bindings',project.id))?.game;
  if(!game)return;
  try {
    if(game.paths?.every(path=>{
      const document=provinceProject.docs.get('reference:'+path);
      return document&&(!document.referenceOrigin||document.referenceArchive===game.archiveId);
    }))return;
    const key=game.archiveId;
    if(!atlasGameLoads.has(key))atlasGameLoads.set(key,
      atlasArchiveWorkspace(game).then(atlasReadGameRegistry).finally(()=>atlasGameLoads.delete(key)));
    const entries=await atlasGameLoads.get(key);
    if(scope!==projectScope||(await atlasCurrentProject())?.id!==project.id||
       (await atlasGet('bindings',project.id))?.game?.archiveId!==key)return;
    atlasGameErrors.delete(project.id);
    atlasApplyGameRegistry(entries,key);
  }catch(error){atlasGameErrors.set(project.id,error.message);}
}

async function atlasBindProjectResource(role,files,progress=()=>{}) {
  const project=await atlasCurrentProject(), scope=projectScope;
  if(!project?.id||!project.persisted||!scope)fail('请先打开可以保存草稿的剧本项目');
  const archive=await studioZip.open(files);
  const workspace={...globalIndex(archive),edits:new Map()};
  const identity=await atlasArchiveFingerprint(archive,files);
  const binding={archiveId:identity,name:archive.name,volumes:files.length,bytes:archive.file.size};
  let record,registries;
  if(role==='map'){
    const layout=atlasScenarioLayout();
    if(!layout.map){
      const maps=new Set(globalMapSources(workspace).map(source=>source.root.split('/').at(-1)));
      if(maps.size!==1)fail('这份旧剧本没有地图目录标记，请关联只包含目标地图的版图包');
      layout.map=maps.values().next().value;
    }
    record=await atlasGeometryRecord(workspace,layout,progress);
    await atlasValidateLayout(workspace,layout,record);
    Object.assign(binding,{map:layout.map,provinces:layout.count,shape:record.shape,scenarioShape:layout.shape,geometryKey:record.key});
  }else if(role==='game'){
    registries=await atlasReadGameRegistry(workspace);
    binding.registries=registries.length;
    binding.paths=registries.map(([path])=>path);
  }else fail('未知的项目资源类型');
  if(scope!==projectScope||(await atlasCurrentProject())?.id!==project.id)fail('剧本项目已切换，请在当前项目重新关联');
  try {await atlasStoreBinding(project.id,role,binding,{files:[...files]});}
  catch(error){throw Error('设备未能保存本次资源绑定 · '+error.message);}
  if(record){
    atlasBuiltinErrors.delete(project.id);
    const cached=await atlasRememberGeometry(record);
    if(scope===projectScope&&(await atlasCurrentProject())?.id===project.id){
      geometry=record.shapes;
      atlasApplyProvinceMeta(record);
      studioGlobalGeometryToken=null;
      await projectAPI.adoptDerivedAtlasLayout?.(record);
      parent.dispatchEvent(new Event('studio-atlas-geometry-ready'));
    }
    return {binding,cached};
  }
  if(scope===projectScope&&(await atlasCurrentProject())?.id===project.id)atlasApplyGameRegistry(registries,binding.archiveId);
  atlasGameErrors.delete(project.id);
  return {binding,cached:true};
}

async function atlasDetachProjectResource(role) {
  const project=await atlasCurrentProject(),scope=projectScope;
  if(!project?.id)return;
  await atlasStoreBinding(project.id,role,null,null);
  if(scope!==projectScope||(await atlasCurrentProject())?.id!==project.id)return;
  if(role==='map'){
    atlasBuiltinAttempted.add(project.id);
    atlasBuiltinErrors.delete(project.id);
    atlasApplyProvinceMeta(null);
    clearGeometry();studioGlobalGeometryToken=null;
  }else{
    atlasGameErrors.delete(project.id);
    provinceProject.docs=new Map([...provinceProject.docs].filter(([,doc])=>doc.referenceOrigin!=='atlas-game'));
    projectHost.changed(window);
  }
}

async function atlasStatus(projectId,mapTag) {
  if(!projectId)return {map:null,game:null};
  const row=await atlasGet('bindings',projectId);
  const present=async value=>value?{...value,missing:!await atlasArchivePresent(value.archiveId)}:null;
  const [map,game]=await Promise.all([present(row?.map),present(row?.game)]);
  if(game&&atlasGameErrors.has(projectId))game.error=atlasGameErrors.get(projectId);
  return {map:map&&mapTag&&map.map!==mapTag?{...map,mismatched:true}:map,game};
}

async function atlasInherit(sourceId,targetId) {
  const project=await atlasCurrentProject(),scope=projectScope;
  if(!sourceId||sourceId===targetId||project?.id!==targetId||!project.persisted)return false;
  const {map,game}=await atlasStatus(sourceId);
  const layout=atlasScenarioLayout();
  let changed=false;
  if(map&&!map.missing&&(!layout.map||layout.map===map.map)&&layout.count===map.provinces&&
      (!layout.shape||layout.shape===map.shape||layout.shape===map.scenarioShape)){
    await atlasStoreBinding(targetId,'map',{...map,scenarioShape:layout.shape},null);
    if(scope===projectScope&&(await atlasCurrentProject())?.id===targetId)await atlasRestoreGeometry();
    changed=true;
  }
  if(game&&!game.missing){
    const entries=await atlasReadGameRegistry(await atlasArchiveWorkspace(game));
    await atlasStoreBinding(targetId,'game',game,null);
    if(scope===projectScope&&(await atlasCurrentProject())?.id===targetId)atlasApplyGameRegistry(entries,game.archiveId);
    changed=true;
  }
  return changed;
}

function atlasProjectPanel(panel,onGeometryReady=()=>{}) {
  const box=el('fieldset',panel);box.dataset.atlasResources='';
  el('legend',box,'项目资源');
  const state=el('p',box);state.setAttribute('role','status');
  const rows=new Map();
  let busy=false,builtinStatus=null,builtinUse=null;
  const builtinSpec=atlasBuiltinSpec();
  let builtinEligible=false;
  if(builtinSpec){
    try {builtinEligible=atlasBuiltinMatches(atlasScenarioLayout(),builtinSpec);}catch{}
  }
  for(const [role,title,btnLabel,emptyHint] of [
    ['map','版图包','选择版图包','可直接选游戏 APK、含 map/ 的 ZIP 或全部分卷'],
    ['game','游戏注册资料（可选）','选择游戏资料包','可直接选游戏 APK 或含 game/、frontline/ 的 ZIP'],
  ]){
    const row=el('div',box),caption=el('strong',row,title);
    const description=el('small',row);
    const picker=typeof studioFileButton==='function'
      ? studioFileButton(row,btnLabel,'',{multiple:true,ariaLabel:'关联'+title+' ZIP 或全部分卷',dataset:{atlasBind:role}})
      : {input:input(row,'关联'+title+' ZIP 或全部分卷','',null,'file'),button:null};
    const loader=picker.input;
    const loaderBtn=picker.button;
    loader.multiple=true;loader.dataset.atlasBind=role;loader.dataset.studioNav='1';
    const remove=btn(row,'解除'+(role==='map'?'版图':'游戏资料')+'关联',()=>run(async()=>{
      await atlasDetachProjectResource(role);
      if(role==='map')onGeometryReady();
      return '已解除'+caption.textContent+'关联';
    }));
    loader.disabled=remove.disabled=true;
    if(loaderBtn)loaderBtn.disabled=true;
    rows.set(role,{description,loader,loaderBtn,remove,emptyHint});
    loader.onchange=()=>{
      const files=Array.from(loader.files||[]);loader.value='';
      if(!files.length)return;
      run(async()=>{
        const {cached}=await atlasBindProjectResource(role,files,(count,total)=>{
          state.textContent='正在读取省份轮廓 · '+count+' / '+total;
        });
        if(role==='map')onGeometryReady();
        return cached?'项目资源已关联':'项目资源已关联。'+atlasUncachedNotice;
      });
    };
    if(role==='map'&&builtinEligible){
      const builtinRow=el('div',box);builtinRow.dataset.atlasBuiltin='map';
      el('strong',builtinRow,'内置 '+builtinSpec.map+' '+builtinSpec.provinces+' 地图');
      builtinStatus=el('small',builtinRow);
      builtinUse=btn(builtinRow,'使用内置地图',()=>run(async()=>{
        const file=atlasBuiltinFile();
        if(!file)fail('当前页面未包含内置地图');
        const {cached}=await atlasBindProjectResource('map',[file],(count,total)=>{
          state.textContent='正在载入内置 '+builtinSpec.map+' 地图 · '+count+' / '+total;
        });
        onGeometryReady();
        atlasSetDraftStatus('已使用内置 '+builtinSpec.map+' 地图');
        return cached?'已使用内置 '+builtinSpec.map+' 地图':'已使用内置 '+builtinSpec.map+' 地图。'+atlasUncachedNotice;
      }));
      builtinUse.disabled=true;
    }
  }
  const refresh=async()=>{
    const project=await atlasCurrentProject();
    const latest=await atlasStatus(project?.id,projectScope?.map);
    for(const [role,{description,loader,loaderBtn,remove,emptyHint}] of rows){
      const binding=latest[role];
      description.textContent=binding
        ?' · '+binding.name+(binding.volumes>1?' · '+binding.volumes+' 卷':'')+
          (role==='map'?' · '+binding.map+' · '+binding.provinces+' 省'+(binding.mismatched?' · 地图不匹配':
            !binding.scenarioShape?' · 旧剧本按地图名和省数核对':''):
            ' · '+binding.registries+' 项注册资料')+(binding.missing?' · 原包缓存缺失，请重新关联':'')+
            (binding.error?' · '+binding.error:'')
        :' · 待关联（'+emptyHint+'）';
      loader.disabled=busy||!project?.persisted;
      if(loaderBtn)loaderBtn.disabled=loader.disabled;
      remove.disabled=busy||!binding;
    }
    if(builtinStatus&&builtinUse){
      const usingBuiltin=!!(latest.map&&latest.map.name===atlasBuiltinArchiveName&&!latest.map.missing);
      const autoLoading=atlasBuiltinPending.has(project?.id);
      const autoError=atlasBuiltinErrors.get(project?.id);
      builtinStatus.textContent=(usingBuiltin?' · 使用中':autoLoading?' · 正在载入…':' · 可用')+
        (autoError&&!latest.map?' · 自动关联失败：'+autoError:'');
      if(autoError&&!latest.map&&!state.textContent)state.textContent='内置 '+builtinSpec.map+' 地图未能自动关联 · '+autoError;
      builtinUse.disabled=busy||autoLoading||!project?.persisted||usingBuiltin;
    }
  };
  async function run(action){
    if(busy)return;
    busy=true;
    for(const {loader,loaderBtn,remove} of rows.values()){
      loader.disabled=remove.disabled=true;
      if(loaderBtn)loaderBtn.disabled=true;
    }
    if(builtinUse)builtinUse.disabled=true;
    state.textContent='正在核对项目资源…';
    try {state.textContent=await action();}
    catch(error) {state.textContent=error.message;}
    finally {busy=false;await refresh().catch(error=>{state.textContent=error.message;});}
  }
  const onBindingsChanged=()=>{
    if(!box.isConnected){parent.removeEventListener('studio-atlas-bindings-changed',onBindingsChanged);return;}
    if(!busy)refresh().then(()=>{if(geometry.size)onGeometryReady();}).catch(error=>{state.textContent=error.message;});
  };
  parent.addEventListener('studio-atlas-bindings-changed',onBindingsChanged);
  refresh().catch(error=>{state.textContent=error.message;});
  return box;
}

async function atlasCurrentColors(tags) {
  const project=await atlasCurrentProject();
  if(!project?.id)return {colors:new Map()};
  const game=(await atlasGet('bindings',project.id))?.game;
  if(!game)return {colors:new Map()};
  const cached=atlasColorMemory.get(game.archiveId)||new Map();
  const unknown=[...new Set(tags)].filter(tag=>!cached.has(tag));
  let unreadable=0;
  if(unknown.length){
    const workspace=await atlasArchiveWorkspace(game);
    const catalog=globalCivData;
    for(let offset=0;offset<unknown.length;offset+=16)await Promise.all(unknown.slice(offset,offset+16).map(async tag=>{
      const base=tag.split('_')[0];
      const path=[catalog.customFile(tag),catalog.stock+tag,catalog.stock+tag.toLowerCase(),
        catalog.customFile(base),catalog.stock+base,catalog.stock+base.toLowerCase()].find(path=>workspace.visible.has(path));
      if(!path){cached.set(tag,null);return;}
      try{
        const civilization=catalog.readType(await globalRead(path,workspace),['Civilization_GameData','Civilization_GameData3']);
        cached.set(tag,catalog.hex(['iR','iG','iB'].map(field=>val(civilization,field))));
      }catch{unreadable++;}
    }));
    atlasColorMemory.delete(game.archiveId);atlasColorMemory.set(game.archiveId,cached);
    if(atlasColorMemory.size>2)atlasColorMemory.delete(atlasColorMemory.keys().next().value);
  }
  return {colors:new Map(tags.flatMap((tag,index)=>cached.get(tag)?[[index+1,cached.get(tag)]]:[])),
    notice:unreadable?'有 '+unreadable+' 项文明配色无法读取，已使用国家分色显示。':''};
}

function atlasProvinceColor(row,owner,colors) {
  return row.sea?'#9ebdce':owner?(colors?.get(owner)||'hsl('+((owner*137.5)%360)+' 34% 62%)'):'#d7e2d4';
}

function atlasProvinceLegend(modal,options) {
  for(const warning of options.notices||[])if(warning)el('p',modal,warning).setAttribute('role','status');
  const legend=el('details',modal);legend.className='studio-atlas-legend';
  el('summary',legend,'地图图例');
  const rows=el('ul',legend);
  const line=(label,color)=>{
    const li=el('li',rows),mark=el('span',li);mark.style.background=color;
    el('span',li,label);
  };
  line('中立土地',atlasProvinceColor({},0));
  line('海区',atlasProvinceColor({sea:true},0));
  line('所选省份（描边）','#8b410c');
  line('首都','#f8d76e');
  line('荒地（点划边）','#4e4236');
  for(const [slot,tag] of options.tags.entries())
    line(String(slot+1)+' · '+tag,atlasProvinceColor({},slot+1,options.colors));
}

projectAPI.atlasStatus=atlasStatus;
projectAPI.atlasInherit=atlasInherit;
projectAPI.atlasOpen=role=>{
  studioOpen('省份与地图');
  if(role==='map'||role==='game')
    document.querySelector('dialog[open] input[data-atlas-bind="'+role+'"]')?.scrollIntoView({block:'nearest'});
};
projectAPI.atlasForget=async id=>{
  await atlasStoreBinding(id,'map',null,null);
  await atlasStoreBinding(id,'game',null,null);
};
async function atlasAutoBindBuiltin() {
  const project=await atlasCurrentProject(), scope=projectScope;
  if(!project?.id||!scope||!studioDoc('_PD'))return;
  const binding=(await atlasGet('bindings',project.id))?.map;
  if(binding){
    if(!geometry.size&&binding.geometryKey&&await atlasGet('geometry',binding.geometryKey).catch(()=>null)){
      await atlasRestoreGeometry().catch(()=>{});
    }
    return;
  }
  const spec=atlasBuiltinSpec();
  if(!spec||!project.persisted)return;
  if(atlasBuiltinAttempted.has(project.id)||atlasBuiltinPending.has(project.id))return;
  let layout;
  try {layout=atlasScenarioLayout();}catch{return;}
  if(!atlasBuiltinMatches(layout,spec))return;
  atlasBuiltinAttempted.add(project.id);
  const task=(async()=>{
    atlasSetDraftStatus('正在载入内置 '+spec.map+' 地图…');
    try {
      const file=atlasBuiltinFile();
      if(!file)return;
      await atlasBindProjectResource('map',[file],()=>{});
      atlasBuiltinErrors.delete(project.id);
      if(scope===projectScope&&(await atlasCurrentProject())?.id===project.id){
        atlasSetDraftStatus('已使用内置 '+spec.map+' 地图');
      }
    } catch(error) {
      atlasBuiltinErrors.set(project.id,error.message);
      const draftNode=parent.document?.getElementById('draft');
      if(draftNode&&draftNode.textContent==='正在载入内置 '+spec.map+' 地图…'){
        draftNode.textContent='内置 '+spec.map+' 地图未能自动关联，请在版图面板查看原因';
      }
      parent.dispatchEvent(new Event('studio-atlas-bindings-changed'));
    } finally {
      atlasBuiltinPending.delete(project.id);
    }
  })();
  atlasBuiltinPending.set(project.id,task);
  return task;
}

async function atlasBoundMapProvinces(count,mapName) {
  const project=await atlasCurrentProject();
  if(!project?.id)return null;
  if(atlasBuiltinPending.has(project.id)){
    try {await atlasBuiltinPending.get(project.id);}catch{}
  }
  const binding=(await atlasGet('bindings',project.id))?.map;
  if(!binding||binding.provinces!==count||(mapName&&binding.map!==mapName))return null;
  if(!await atlasArchivePresent(binding.archiveId))return null;
  const cacheKey=binding.geometryKey||binding.archiveId;
  const cached=atlasNavyProvincesMemory.get(cacheKey);
  if(cached&&cached.size===count)return {provinces:cached,name:binding.name};
  const workspace=await atlasArchiveWorkspace(binding);
  const source=studioGlobalGeometrySource(binding.map,count,workspace);
  const provinces=new Map();
  const parseProvince=(item,id)=>{
    if(!Number.isInteger(id)||id<0||id>=count||provinces.has(id))return;
    if(item?.d?.name!==P+'Province_GameData2')return;
    const edges=['lNeighboringProvinces','lNeighboringSeaProvinces'].flatMap(key=>
      studioForcesData.seq(studioForcesData.field(item,key)).map(node=>{
        const raw=get(node,'value');
        return raw.byteLength===2?new DataView(raw.buffer,raw.byteOffset,2).getInt16(0):val(node,'value');
      }));
    if(edges.some(neighbor=>neighbor<0||neighbor>=count))return;
    provinces.set(id,{port:val(item,'iLevelOfPort'),edges});
  };
  if(source.path){
    const bytes=await globalRead(source.path,workspace);
    if(bytes[0]===0xac&&bytes[1]===0xed){
      const root=Wire.parse(bytes).root;
      if(root.d.name===P+'Provinces_PackageData'){
        studioForcesData.seq(get(root,'lProvincesData')).forEach(parseProvince);
      }
    }else if(typeof globalMapReadPack==='function'){
      const {parts,gzip}=globalMapReadPack(bytes);
      const entries=[...parts];
      for(let start=0;start<entries.length;start+=16){
        const batch=await Promise.all(entries.slice(start,start+16).map(async([id,payload])=>
          [id,Wire.parse(gzip?await globalMapTransform(payload,'gzip'):payload).root]));
        for(const [id,root] of batch)parseProvince(root,id);
      }
    }
  }else{
    const loose=source.root+'/data/provinces/';
    const paths=globalFiles(loose,workspace).filter(path=>/^\d+$/.test(path.slice(loose.length)));
    for(let start=0;start<paths.length;start+=16){
      const batch=await Promise.all(paths.slice(start,start+16).map(async path=>
        [Number(path.slice(loose.length)),Wire.parse(await globalRead(path,workspace)).root]));
      for(const [id,root] of batch)parseProvince(root,id);
    }
  }
  if(provinces.size!==count)return null;
  atlasNavyProvincesMemory.delete(cacheKey);
  atlasNavyProvincesMemory.set(cacheKey,provinces);
  if(atlasNavyProvincesMemory.size>2)atlasNavyProvincesMemory.delete(atlasNavyProvincesMemory.keys().next().value);
  return {provinces,name:binding.name};
}

parent.addEventListener('studio-projects-changed',()=>{
  atlasRestoreGameRegistry().catch(error=>status(error.message,true));
  atlasAutoBindBuiltin().catch(()=>{});
});
