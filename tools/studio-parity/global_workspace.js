const studioGlobal = {archive:null,visible:new Map(),edits:new Map(),prefix:'',bareMap:null,name:'',apk:false,token:'',history:[],busy:false};
const studioGlobalRoots = new Set(['game','map','gfx','UI','ui','music','sounds','sound','frontline','flags','translations','languages','civilizations','font','fonts','zetvl','sr','sr_over','terrain']);
const studioGlobalInstallEntry = 'assets/studio-global-install.json';
const studioGlobalLocalFolders = new Set([
  'civilizations_editor','civilizations','flags','flagsH','leaders','leadersIMG','pallets_of_civs_colors'
]);
const studioGlobalSha = value=>value===null || typeof value==='string' && /^[a-f0-9]{64}$/.test(value);
const studioGlobalDatabase = (() => {
  let pending;
  return () => pending ||= new Promise((resolve,reject)=>{
    const req=indexedDB.open('aoc2-global-editor',1);
    req.onupgradeneeded=()=>{req.result.createObjectStore('state');req.result.createObjectStore('changes');};
    req.onsuccess=()=>resolve(req.result);
    req.onerror=()=>reject(req.error);
  });
})();
const studioGlobalId=()=>Array.from(crypto.getRandomValues(new Uint8Array(16)),b=>b.toString(16).padStart(2,'0')).join('');
const studioGlobalExcluded=part=>['scenarios','saves'].includes(part.toLowerCase());
function globalScenarioPart(path) {
  const match=/^map\/([^/]+)\/scenarios\/([^/]+)\/([^/]+)$/.exec(path);
  if (!match) return false;
  const [,map,tag,file]=match;
  if (!safePart(map)||!safePart(tag)||!file.startsWith(tag)) return false;
  return ['', '_PD', '_A', '_C', '_W', '_Zetvl', '_PB', '_PROVINCES.json', '_RAIL.json',
    '_OWNER_RECOVERY.json'].includes(file.slice(tag.length));
}
function globalPath(path) {
  studioZip.safeName(path);
  const parts=path.split('/');
  if (path.endsWith('/') || !studioGlobalRoots.has(parts[0]) || parts.some(studioGlobalExcluded)&&!globalScenarioPart(path)) {
    throw Error('请选择游戏全局资源路径 · '+path);
  }
  return path;
}
function globalLocalRelevant(path) {
  if (typeof path!=='string' || path.length>1024 || /[\\:\u0000-\u001f\u007f-\u009f]/.test(path))return false;
  const parts=path.split('/');
  if(parts.some(part=>!part || part.length>255 || part.startsWith('.') ||
      ['scenarios','saves'].includes(part.toLowerCase())))return false;
  if (parts[0]==='game')return parts.length>=3 && studioGlobalLocalFolders.has(parts[1]);
  if (parts[0]!=='map' || parts[1]==='data')return false;
  if (parts.length===4)return ['formable_civs','army_boxes'].includes(parts[2]);
  return parts.length===5 && parts[2]==='data' && ['cities','wasteland_maps'].includes(parts[3]);
}
function globalWorkspacePath(name,prefix,bareMap){
  if(bareMap)return name.startsWith(bareMap+'/')?'map/'+name:null;
  return name.startsWith(prefix)?name.slice(prefix.length):null;
}
function globalArchiveName(path,{prefix,bareMap}=studioGlobal){
  if(bareMap)return path.startsWith('map/'+bareMap+'/')?path.slice(4):null;
  return prefix+path;
}
function globalIndex(archive){
  const apk=archive.entries.has('AndroidManifest.xml')&&archive.entries.has('classes.dex');
  const names=[...archive.entries.keys()];
  const matches=new Set();
  for(const name of names){
    const parts=name.split('/'),i=parts.indexOf('assets');
    if(i>=0&&studioGlobalRoots.has(parts[i+1]))matches.add(parts.slice(0,i+1).join('/')+'/');
  }
  if(apk && !matches.has('assets/'))throw Error('此 APK 没有游戏的地图或文明资源');
  if(!apk&&matches.size>1)throw Error('资源包包含多个 assets 根目录，请分别打开');
  let prefix=apk?'assets/':matches.size?[...matches][0]:'';
  let bareMap=null;
  if(!prefix && !names.some(n=>studioGlobalRoots.has(n.split('/')[0]))){
    const wrappers=new Set(names.filter(n=>studioGlobalRoots.has(n.split('/')[1])).map(n=>n.split('/')[0]+'/'));
    if(wrappers.size===1)prefix=[...wrappers][0];
    else if(!wrappers.size){
      const candidates=new Set();
      for(const name of names){
        const match=/^([^/]+)\/data\/(?:[^/]+\.dat|provinces\/\d+)$/.exec(name);
        if(match && archive.entries.has(match[1]+'/config.json'))candidates.add(match[1]);
      }
      if(candidates.size>1)throw Error('资源包包含多个裸地图目录，请分别打开');
      if(candidates.size===1)bareMap=[...candidates][0];
    }
  }
  const visible=new Map();
  for(const [name,e] of archive.entries){
    if(e.name.endsWith('/'))continue;
    const path=globalWorkspacePath(name,prefix,bareMap), parts=path?.split('/');
    if(parts && studioGlobalRoots.has(parts[0]) && !parts.some(studioGlobalExcluded))visible.set(path,e);
  }
  if(!visible.size)throw Error('请打开完整游戏 APK、游戏资源 ZIP 或包含地图原生数据的地图 ZIP');
  return {archive,apk,prefix,bareMap,visible};
}
function globalFiles(prefix='',workspace=studioGlobal){
  const names=new Set(workspace.visible.keys());
  for(const [p,row] of workspace.edits)if(!globalScenarioPart(p)) {
    if(row.bytes===null)names.delete(p);else names.add(p);
  }
  return [...names].filter(p=>p.startsWith(prefix)).sort();
}
async function globalOriginal(path,workspace=studioGlobal){
  const e=workspace.visible.get(path)||(globalScenarioPart(path)&&workspace.archive?.entries.get(globalArchiveName(path,workspace)));
  return e?studioZip.read(workspace.archive,e):null;
}
async function globalRead(path,workspace=studioGlobal){
  globalPath(path);
  const row=workspace.edits.get(path);
  return row?row.bytes===null?null:row.bytes.slice():await globalOriginal(path,workspace);
}
async function globalDigest(bytes){
  if(bytes===null)return null;
  if(!globalThis.crypto?.subtle)throw Error('请更新 Android System WebView 以校验文件');
  const sum=new Uint8Array(await crypto.subtle.digest('SHA-256',bytes));
  return Array.from(sum,n=>n.toString(16).padStart(2,'0')).join('');
}
async function globalPersist(mutations,file){
  const db=await studioGlobalDatabase(),token=studioGlobalId();
  await new Promise((resolve,reject)=>{
    const tx=db.transaction(['state','changes'],'readwrite'),s=tx.objectStore('state'),c=tx.objectStore('changes');
    let conflict=false;
    tx.onabort=()=>reject(conflict?Error('另一个窗口已更新全局草稿，请重新载入'):tx.error||Error('全局草稿写入失败'));
    tx.oncomplete=resolve;
    const current=s.get('revision');current.onsuccess=()=>{
      if((current.result||'')!==studioGlobal.token){conflict=true;tx.abort();return;}
      if(file!==undefined){s.put(file,'source');c.clear();}
      for(const [path,change] of mutations){if(change===undefined)c.delete(path);else c.put(change,path);}
      s.put(token,'revision');
    };
  });
  studioGlobal.token=token;
}
async function globalRestore(){
  const db=await studioGlobalDatabase();
  const request=r=>new Promise((resolve,reject)=>{r.onsuccess=()=>resolve(r.result);r.onerror=()=>reject(r.error);});
  const tx=db.transaction(['state','changes'],'readonly'),s=tx.objectStore('state'),c=tx.objectStore('changes');
  const [file,token,keys,values]=await Promise.all([request(s.get('source')),request(s.get('revision')),request(c.getAllKeys()),request(c.getAll())]);
  if(file){
    const idx=globalIndex(await studioZip.open(file));
    Object.assign(studioGlobal,idx,{name:idx.archive.name||'assets.zip',edits:new Map(keys.map((p,i)=>[p,values[i]])),history:[]});
  }
  studioGlobal.token=token||'';
}
let studioRestorePending;
function globalReady(){return studioRestorePending ||= globalRestore();}
async function globalLoad(file){
  await globalReady();
  if(studioGlobal.busy)throw Error('请等待正在进行的资源操作完成');
  studioGlobal.busy=true;
  try{
    const idx=globalIndex(await studioZip.open(file));
    if(studioGlobal.edits.size && !confirm('打开另一份游戏资源将替换当前全局草稿。已导出需要保留的修改吗？'))return false;
    await globalPersist(new Map(),file);
    Object.assign(studioGlobal,idx,{name:idx.archive.name||'assets.zip',edits:new Map(),history:[]});
    return true;
  }finally{studioGlobal.busy=false;}
}
async function globalWriteMany(changes,scenarioMigration=false){
  if(!studioGlobal.archive)throw Error('请先打开游戏 APK 或全局资源 ZIP');
  if(studioGlobal.busy)throw Error('请等待正在进行的资源操作完成');
  studioGlobal.busy=true;
  try{
    const updates=new Map(),before=new Map();
    for(const [path,value] of changes){
      globalPath(path);
      if(globalScenarioPart(path)&&(!scenarioMigration||value===null))throw Error('请从地图陆海迁移更新剧本 · '+path);
      if(globalArchiveName(path)===null)throw Error('改件不属于已打开的地图 · '+path);
      if(value!==null&&!(value instanceof Uint8Array))throw Error('全局改件必须为文件字节 · '+path);
      const next=value===null?null:new Uint8Array(value);
      const prior=studioGlobal.edits.get(path),old=prior?prior.base:await globalDigest(await globalOriginal(path));
      const hash=await globalDigest(next);
      if(hash===(prior?prior.after:old))continue;
      before.set(path,prior);
      updates.set(path,hash===old?undefined:{base:old,after:hash,bytes:next});
    }
    if(!updates.size)return false;
    await globalPersist(updates);
    for(const [path,row] of updates){if(row===undefined)studioGlobal.edits.delete(path);else studioGlobal.edits.set(path,row);}
    studioGlobal.history.push(before);if(studioGlobal.history.length>12)studioGlobal.history.shift();
    document.dispatchEvent(new Event('global-editor-changed'));
    return true;
  }finally{studioGlobal.busy=false;}
}
async function globalUndo(){
  if(studioGlobal.busy)throw Error('请等待正在进行的资源操作完成');
  const changes=studioGlobal.history.at(-1);if(!changes)return false;
  studioGlobal.busy=true;
  try{
    await globalPersist(changes);
    for(const [path,row] of changes){if(row===undefined)studioGlobal.edits.delete(path);else studioGlobal.edits.set(path,row);}
    studioGlobal.history.pop();document.dispatchEvent(new Event('global-editor-changed'));return true;
  }finally{studioGlobal.busy=false;}
}
async function globalCheckMapExport(){
  const token=studioGlobal.token, archive=studioGlobal.archive;
  const paths=[...studioGlobal.edits.keys()].filter(path=>/^map\/[^/]+\/data\/(?:[^/]+\.dat|provinces\/\d+)$/.test(path));
  if(paths.length)await globalMapValidateWaterExport(paths);
  if(token!==studioGlobal.token||archive!==studioGlobal.archive)throw Error('导出预检期间全局工作区已变化，请重新导出');
}
async function globalPatch(){
  if(!studioGlobal.edits.size)throw Error('当前没有已修改的全局文件');
  await globalCheckMapExport();
  const zip=new JSZip(),files=[];
  for(const [path,row] of [...studioGlobal.edits].sort(([a],[b])=>a.localeCompare(b))){
    files.push({path,before:row.base,after:row.after});
    if(row.bytes!==null)zip.file('assets/'+path,row.bytes);
  }
  zip.file('global-assets.json',JSON.stringify({version:1,files},null,2));
  return zip.generateAsync({type:'blob',compression:'DEFLATE',compressionOptions:{level:5}});
}
async function globalApplyPatch(file){
  if(!studioGlobal.archive)throw Error('请先选择作为基础的游戏资源');
  const a=await studioZip.open(file),meta=a.entries.get('global-assets.json');
  if(!meta || meta.length>16*1024*1024)throw Error('全局修改包缺少有效清单');
  const config=JSON.parse(studioDecoder.decode(await studioZip.read(a,meta)));
  if(config.version!==1||!Array.isArray(config.files)||!config.files.length)throw Error('全局修改清单无效');
  const updates=new Map(),targets=new Set(),expected=new Set(['global-assets.json']),hex=/^[0-9a-f]{64}$/;
  const version=studioGlobal.token;
  for(const row of config.files){
    const path=globalPath(row.path);
    if(globalArchiveName(path)===null)throw Error('改件不属于已打开的地图 · '+path);
    if(targets.has(path)||!(row.before===null||hex.test(row.before))||!(row.after===null||hex.test(row.after)))
      throw Error('全局修改清单路径或校验值无效 · '+path);
    targets.add(path);
    let data=null;
    if(row.after!==null){
      expected.add('assets/'+path);const e=a.entries.get('assets/'+path);if(!e)throw Error('修改包缺文件 · '+path);
      data=await studioZip.read(a,e);if(await globalDigest(data)!==row.after)throw Error('改件校验不符 · '+path);
    }
    const present=await globalDigest(await globalRead(path));
    if(present===row.after)continue;
    if(present!==row.before)throw Error('原文件已改变 · '+path);
    updates.set(path,data);
  }
  if([...a.entries.keys()].some(path=>!path.endsWith('/')&&!expected.has(path)))throw Error('全局修改包有未登记文件');
  if(studioGlobal.token!==version)throw Error('检查过程中全局项目已改变');
  return globalWriteMany(updates,true);
}
async function globalInstallManifest(archive,edits){
  const archiveEntry=archive.entries.get(studioGlobalInstallEntry), rows=new Map();
  if(archiveEntry){
    if(archiveEntry.length>16*1024*1024)throw Error('APK 中的全局安装清单过大');
    const prior=JSON.parse(studioDecoder.decode(await studioZip.read(archive,archiveEntry)));
    if(prior.version!==1||!Array.isArray(prior.files)||Object.keys(prior).length!==2||prior.files.length>12000)
      throw Error('APK 中的全局安装清单格式无效');
    for(const row of prior.files){
      if(!row || !globalLocalRelevant(row.path) || rows.has(row.path) || !studioGlobalSha(row.before)
         || !studioGlobalSha(row.after) || !Object.keys(row).every(key=>['path','before','after','previous'].includes(key)))
        throw Error('APK 中的全局资源路径或校验值无效 · '+row?.path);
      if(Object.hasOwn(row,'previous')&&(!Array.isArray(row.previous)||row.previous.length>96||
         new Set(row.previous).size!==row.previous.length ||
         row.previous.some(hash=>!studioGlobalSha(hash)||hash===row.before||hash===row.after)))
        throw Error('APK 中的全局资源历史记录无效 · '+row.path);
      const asset=archive.entries.get('assets/'+row.path);
      const digest=asset?await globalDigest(await studioZip.read(archive,asset)):null;
      if(digest!==row.after)throw Error('APK 中的资源与安装清单不一致 · '+row.path);
      rows.set(row.path,row);
    }
  }
  for(const [path,edit] of edits){
    if(!globalLocalRelevant(path))continue;
    const prior=rows.get(path);
    const history=prior?[prior.before,...(prior.previous||[])]:[];
    const previous=[...new Set(history)].filter(hash=>hash!==edit.base&&hash!==edit.after);
    if(previous.length>96)throw Error('此资源的历史版本过多 · '+path);
    const row={path,before:edit.base,after:edit.after};
    if(previous.length)row.previous=previous;
    rows.set(path,row);
  }
  if(rows.size>12000)throw Error('APK 全局安装清单含过多改件');
  for(const path of rows.keys()){
    let slash=path.indexOf('/');
    while(slash>=0){
      if(rows.has(path.slice(0,slash)))throw Error('全局安装文件路径冲突 · '+path);
      slash=path.indexOf('/',slash+1);
    }
  }
  if(!rows.size)return null;
  const data=studioEncoder.encode(JSON.stringify({version:1,files:[...rows.values()]
    .sort((a,b)=>a.path.localeCompare(b.path))},null,2)+'\n');
  if(data.length>16*1024*1024)throw Error('APK 全局安装清单过大');
  return data;
}
async function globalRebuild(){
  if(!studioGlobal.archive)throw Error('请先打开游戏资源');
  await globalCheckMapExport();
  const source=studioGlobal, {archive,prefix,bareMap,apk}=source, edits=new Map(source.edits);
  const readPacked=await studioZip.packedWriter(archive);
  const install=apk?await globalInstallManifest(archive,edits):null;
  const emitted=new Set();
  async function* records(){
    for(const [name,e] of archive.entries){
      if(apk&&/^META-INF\/(?:[^/]+\.(?:SF|RSA|DSA|EC)|MANIFEST\.MF)$/i.test(name))continue;
      if(apk&&name===studioGlobalInstallEntry)continue;
      const path=globalWorkspacePath(name,prefix,bareMap);
      if(edits.has(path)){
        const row=edits.get(path);emitted.add(path);
        if(row.bytes!==null)yield await studioZip.replacement(name,row.bytes,e.method!==0,e);
      }else yield {...e,data:await readPacked(e)};
    }
    for(const [path,row] of edits)if(!emitted.has(path)&&row.bytes!==null)
      yield await studioZip.replacement(globalArchiveName(path,{prefix,bareMap}),row.bytes,true);
    if(install)yield await studioZip.replacement(studioGlobalInstallEntry,install,true);
  }
  return studioZip.write(records(),apk);
}

let studioGlobalExport;
const studioOtherSave=window.scenarioSaved;
window.scenarioSaved=function(token,ok,name){
  if(!studioGlobalExport||studioGlobalExport.token!==token)return studioOtherSave?.(token,ok,name);
  const result=studioGlobalExport;studioGlobalExport=null;
  result.notice.textContent=ok?'已保存 · '+name:'已取消或未能保存 · '+(name||'');
};
const studioExportKinds={scenario:1, globalChanges:2, rebuiltResources:3, mapImage:4};
function studioExportLimit(bridge,kind){
  if(!bridge)return null;
  return bridge.exportLimit ? bridge.exportLimit(kind) : kind===studioExportKinds.rebuiltResources ? 2147483647 : 128*1024**2;
}
function studioExportLimitText(kind){
  const limit=studioExportLimit(parent.workbench.bridge(window),kind);
  return limit ? ' · 安卓上限 '+limit.toLocaleString('zh-CN')+' 字节' : '';
}
async function globalDeliver(blob,name,notice,dialog,kind){
  if(!dialog.open)return;
  const bridge=parent.workbench.bridge(window);
  if(bridge){
    if(studioGlobalExport)throw Error('已有正在保存的文件');
    const limit=studioExportLimit(bridge,kind);
    if(!limit)throw Error('安卓桥接无法识别此导出类型。');
    if(!blob.size)throw Error('生成的文件为空。');
    if(blob.size>limit)throw Error('文件超过安卓导出上限 '+limit.toLocaleString('zh-CN')+
      ' 字节，超出 '+(blob.size-limit).toLocaleString('zh-CN')+' 字节。');
    const token=uuid();
    const started=bridge.beginExport ? bridge.beginExport(token,name,blob.size,kind) : bridge.begin(token,name,blob.size);
    if(!started)throw Error('安卓无法准备写入 '+name+'。请结束其他文件操作，或检查可用空间。');
    const operation={token,notice};
    studioGlobalExport=operation;
    const cancel=()=>{
      if(studioGlobalExport!==operation)return;
      studioGlobalExport=null;bridge.cancel(token);
    };
    dialog.addEventListener('close',cancel,{once:true});
    try{
      for(let start=0;start<blob.size;start+=49152){
        const bytes=new Uint8Array(await blob.slice(start,start+49152).arrayBuffer());
        if(!dialog.open){cancel();return;}
        let binary='';for(let i=0;i<bytes.length;i+=8192)binary+=String.fromCharCode(...bytes.subarray(i,i+8192));
        if(!bridge.chunk(token,btoa(binary)))throw Error('安卓未写入完整文件');
        if(start%3145728===0)notice.textContent='准备保存 '+Math.floor(start/blob.size*100)+'%';
      }
      if(!dialog.open){cancel();return;}
      if(!bridge.choose(token))throw Error('无法打开系统保存窗口');
      notice.textContent='请选择保存位置';
    }catch(error){cancel();throw error;}
    finally{dialog.removeEventListener('close',cancel);}
  }else{
    const d=popupStudio('保存全局编辑结果'),url=URL.createObjectURL(blob);
    const link=el('a',d,'下载 '+name);link.href=url;link.download=name;
    d.addEventListener('close',()=>setTimeout(()=>URL.revokeObjectURL(url),30000),{once:true});
    notice.textContent='已生成 · '+name;
  }
}
