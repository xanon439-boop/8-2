const projectStores = {index:'projects', content:'projectContent', zip:'projectArchives', state:'projectWorkspace'};
// Project IDs identify independent edits; archive IDs identify the original ZIP bytes.
const projectIndex = new Map(), volatileProjects = new Map(), loadedArchives = new Map(), invalidProjectSources = new Set();
const sessionProjectSources = new Map();
let activeProject = null, activeContent = null, projectQueue = Promise.resolve(), draftStorageError = '';
let draftLeaveBlocked = false;
const draftLeaveWarning = '仍有未能保存的项目修改。请先切换到这些项目并导出修改。';

function draftTxn(stores, mode, run) {
  return new Promise((resolve,reject)=>{
    const tx = db.transaction(stores,mode);
    let result, failure;
    const fail = error => { failure=error; tx.abort(); };
    tx.oncomplete=()=>resolve(typeof result==='function'?result():result);
    tx.onerror=tx.onabort=()=>reject(failure||tx.error||Error('草稿存储失败'));
    try { result=run(Object.fromEntries(stores.map(key=>[key,tx.objectStore(key)])),fail); }
    catch(error) { fail(error); }
  });
}
function draftGet(store,key) {
  return draftTxn([store],'readonly',s=>{
    const request=s[store].get(key);
    return ()=>request.result;
  });
}
function draftAll(store) {
  return draftTxn([store],'readonly',s=>{
    const request=s[store].getAll();
    return ()=>request.result;
  });
}
function draftId() {
  return Array.from(crypto.getRandomValues(new Uint8Array(16)), byte=>byte.toString(16).padStart(2,'0')).join('');
}
function hasVolatileEdits() { return Array.from(volatileProjects.values()).some(entry=>entry.record.dirty); }
function draftNotice() { window.dispatchEvent(new Event('studio-projects-changed')); }
function storageFailure(error,notify=true) {
  draftStorageError=error?.message||'浏览器拒绝访问草稿存储';
  say((draftLeaveBlocked?draftLeaveWarning+' ':'')+'自动草稿未保存 · '+draftStorageError+'；修改仍在此窗口，请及时导出。');
  if(notify)draftNotice();
}
function draftDo(action) {
  projectQueue=projectQueue.then(action,action);
  return projectQueue;
}
function draftLabel(data) {
  return {map:data.scope?.map||'',tag:data.scope?.tag||'',name:data.name||data.country||'未命名项目'};
}
function draftDirty(data) {
  return !!(data.df||data.de||data.docs?.some(([,doc])=>!doc.readOnly&&!draftSameBytes(doc.bytes,doc.saved)));
}
function draftSameBytes(a,b) {
  return a===b||!!(a&&b&&a.length===b.length&&a.every((value,index)=>value===b[index]));
}
function draftSnapshot() {
  views[tab]=api(tab).loc();
  return {...api(tab).snapshot(),docs:api('events').docs(),leaders:api('focus').leaderFiles(),art:library,
    manualCalendarOrigin:gameCalendar.manualOrigin??gameCalendar.origin,calendarOrigin:(gameCalendar.origin),
    views:{...views},tab,name,from,exported};
}
function draftLocation(data) {
  return {name:data.name,tab:data.tab,from:data.from,exported:data.exported,views:data.views,
    manualCalendarOrigin:data.manualCalendarOrigin,calendarOrigin:data.calendarOrigin};
}
function draftData(data) {
  const {name,tab,from,exported,views,manualCalendarOrigin,calendarOrigin,...content}=data;
  return content;
}
function draftContentChanged(old,data) {
  if (!old||old.art!==data.art||['f','e','fName','eName','df','de','of','oe','path','country','scope','baselines'].some(key=>old[key]!==data[key])) return true;
  if ((old.tags||[]).join('\0')!==(data.tags||[]).join('\0')||old.docs.length!==data.docs.length||old.leaders.length!==data.leaders.length) return true;
  return data.docs.some(([key,doc],index)=>{
    const [oldKey,previous]=old.docs[index];
    return oldKey!==key||Object.keys(doc).length!==Object.keys(previous).length||
      Object.keys(doc).some(field=>previous[field]!==doc[field]);
  })||data.leaders.some(([key,value],index)=>key!==old.leaders[index][0]||value!==old.leaders[index][1]);
}
function draftRecord(data, previous={}) {
  return {...previous,...draftLabel(data),id:previous.id||draftId(),time:Date.now(),dirty:draftDirty(data),
    location:draftLocation(data),source:previous.source||null,intent:previous.intent||null};
}
class DraftConflict extends Error {}
async function draftCommit(data, record, {archive, select=false, saveContent=true}={}) {
  const {index,content,zip,state}=projectStores;
  const next={...record,token:draftId()};
  let persisted=false, sourceWarning='';
  function write(saveZip) {
    const stores=[index,...(saveContent?[content]:[]),...(saveZip?[zip]:[]),...(select?[state]:[])];
    return draftTxn(stores,'readwrite',(s,fail)=>{
      const current=s[index].get(next.id);
      current.onsuccess=()=>{
        try {
          if ((current.result?.token||null)!==(record.token||null)) return fail(new DraftConflict());
          s[index].put(next,next.id);
          if(saveContent)s[content].put(draftData(data),next.id);
          if(saveZip) {
            const key=next.source.archiveId;
            const existing=s[zip].getKey(key);
            existing.onsuccess=()=>{
              try { if(existing.result===undefined)s[zip].put(archive,key); }
              catch(error) { fail(error); }
            };
          }
          if(select)s[state].put(next.id,'active');
        } catch(error) { fail(error); }
      };
    });
  }
  if (db) try {
    if(archive)next.source={...next.source,archiveSaved:true};
    try { await write(!!archive); }
    catch(error) {
      if(error instanceof DraftConflict||!archive)throw error;
      // Keep the draft and the expected hash even when quota prevents storing its ZIP.
      next.source={...next.source,archiveSaved:false};
      sourceWarning=error.message||'浏览器未保留 ZIP';
      await write(false);
    }
    persisted=true;
    draftStorageError='';
  } catch(error) {
    if (error instanceof DraftConflict) throw error;
    storageFailure(error);
  }
  if (!persisted) {
    next.token=record.token;
    next.source=record.source;
    volatileProjects.set(next.id,{record:next,data,archive});
  } else volatileProjects.delete(next.id);
  projectIndex.set(next.id,next);
  return {record:next,persisted,sourceWarning};
}
async function draftSaveCurrent(announce=true) {
  // 只有取得保存快照时才消费定时器，文件任务失败不能取消待保存的修改。
  clearTimeout(timer);
  timer=null;
  const data=draftSnapshot();
  if (!activeProject&&!data.scope&&!data.e&&!data.df&&!data.de&&!data.docs.length) return true;
  const record=draftRecord(data,activeProject||{});
  const pending=volatileProjects.get(record.id);
  const archive=pending?.archive;
  let saved, branched=false;
  try {
    saved=await draftCommit(data,record,{archive,select:!activeProject||(!activeProject.token&&!!db),
      saveContent:!!pending||draftContentChanged(activeContent,data)});
  } catch(error) {
    if (!(error instanceof DraftConflict)) throw error;
    const branch={...record,id:draftId(),token:undefined};
    saved=await draftCommit(data,branch,{archive,select:true});
    if(sessionProjectSources.has(record.id))sessionProjectSources.set(branch.id,sessionProjectSources.get(record.id));
    volatileProjects.delete(record.id);
    branched=true;
  }
  activeProject=saved.record;
  activeContent=data;
  if(draftLeaveBlocked&&!hasVolatileEdits())draftLeaveBlocked=false;
  if(announce&&!timer&&saved.persisted&&!draftLeaveBlocked) say(branched?'原草稿已由另一窗口修改，本窗口已另存为独立草稿。':
    activeProject.source?.archiveSaved===false?'草稿已保存，原包未保留 · '+(saved.sourceWarning||'重开后请重新关联原包。'):
      '草稿已保存 · '+new Date(record.time).toLocaleTimeString([],{hour:'2-digit',minute:'2-digit'}));
  if(!saved.persisted&&draftStorageError) storageFailure(Error(draftStorageError));
  draftNotice();
  return saved.persisted;
}
async function draftFlush() {
  try { return await draftSaveCurrent(); }
  catch(error) { storageFailure(error); return false; }
}
function saveDraft() {
  if(!ready) return Promise.resolve(false);
  return draftDo(draftFlush);
}
let draftLeaving=null;
function draftSaveAndLeave() {
  if(draftLeaving)return draftLeaving;
  draftLeaving=draftDo(async()=>{
    if(!ready||openOwner||exportOwner)return false;
    activeBlur();
    const saved=await draftFlush();
    draftLeaveBlocked=hasVolatileEdits();
    if(draftLeaveBlocked) {
      if(draftStorageError)storageFailure(Error(draftStorageError));
      else say(draftLeaveWarning);
      return false;
    }
    if(!saved||timer||activeDialog()||openOwner||exportOwner)return false;
    window.ScenarioDocuments?.leaveReady();
    return true;
  }).finally(()=>{draftLeaving=null;});
  return draftLeaving;
}
async function draftDigest(blob) {
  if (!crypto.subtle) throw Error('当前浏览组件无法计算 ZIP 校验');
  const digest=await crypto.subtle.digest('SHA-256',await blob.arrayBuffer());
  return Array.from(new Uint8Array(digest),byte=>byte.toString(16).padStart(2,'0')).join('');
}
function originalMain(data) { return data.docs?.find(([key])=>key==='Scenario_GameData')?.[1]?.original; }
function draftSourceView(record,data,original) {
  const link=record.source;
  if (link?.mode==='synthetic') return {map:record.map,tag:record.tag,
    folder:'assets/map/'+record.map+'/scenarios/'+record.tag+'/',
    main:originalMain(data),entries:[],synthetic:true};
  if (!original) return null;
  if (!draftSameBytes(original.main,originalMain(data))) throw Error('原包主档与该草稿的底稿不符');
  if (link?.mode!=='copy') return original;
  const folder=original.folder.endsWith(original.tag+'/')
    ? original.folder.slice(0,-original.tag.length-1)+record.tag+'/' : record.tag+'/';
  const entries=original.entries.map(entry=>{
    const path=entry.name.slice(original.folder.length);
    const relative=path.replace(/^(events\/)?([^/]+)$/, (full, prefix='', leaf)=>
      leaf===original.tag||leaf.startsWith(original.tag+'_') ? prefix+record.tag+leaf.slice(original.tag.length) : full);
    return {name:folder+relative,_data:entry._data,async:type=>entry.async(type)};
  });
  return {map:record.map,tag:record.tag,folder,main:original.main,entries,partial:original.partial,attachmentWarning:original.attachmentWarning};
}
function draftArchiveKey(source) {
  return JSON.stringify([source.archiveId,source.folder,source.map,source.tag]);
}
async function draftResolvedSource(record,data) {
  const link=record.source;
  if (!link||link.mode==='synthetic') return draftSourceView(record,data,null);
  if (!link.archiveId) throw Error('草稿已恢复，原始 ZIP 未保存在此设备。请重新关联原包。');
  const key=draftArchiveKey(link);
  const cached=loadedArchives.get(key);
  if (cached) return draftSourceView(record,data,cached);
  const pending=volatileProjects.get(record.id);
  const blob=pending?.archive||(db&&await draftGet(projectStores.zip,link.archiveId));
  if (!blob) throw Error('草稿已恢复，原始 ZIP 未保存在此设备。请重新关联原包。');
  if (blob.size!==link.size||await draftDigest(blob)!==link.archiveId) throw Error('已保存的 ZIP 校验不符，请重新关联原包。');
  const parsed=await api('focus').restoreProjectArchive(blob,link);
  const resolved=draftSourceView(record,data,parsed);
  loadedArchives.set(key,parsed);
  return resolved;
}
async function draftApply(record,data,source,restoring) {
  api('events').resetProjectMap();
  activeProject=record;
  activeContent=null;
  window.workbench.scenarioRuleExportSource=null;
  applyProject(data,restoring);
  try {
    const resolved=source??sessionProjectSources.get(record.id)??await draftResolvedSource(record,data);
    if(resolved&&!record.source?.archiveId&&!resolved.synthetic)sessionProjectSources.set(record.id,resolved);
    window.workbench.scenarioRuleExportSource=resolved;
    invalidProjectSources.delete(record.id);
    const warnings=[data.scope?.handoffWarning,resolved?.attachmentWarning||data.scope?.attachmentWarning].filter(Boolean);
    if(warnings.length)say(warnings.join(' '));
  } catch(error) { invalidProjectSources.add(record.id);say(error.message); }
  draftNotice();
}
async function draftOpenDB() {
  return new Promise((resolve,reject)=>{
    const request=indexedDB.open('scenario-workbench-399o',2);
    let blocked=false;
    request.onupgradeneeded=()=>{
      for(const store of ['drafts',...Object.values(projectStores)]) {
        if(!request.result.objectStoreNames.contains(store))request.result.createObjectStore(store);
      }
    };
    request.onblocked=()=>{blocked=true;reject(Error('另一个旧版制作台窗口占用草稿，请关闭后重开。'));};
    request.onerror=()=>reject(request.error);
    request.onsuccess=()=>blocked?request.result.close():resolve(request.result);
  });
}
async function draftMigrate() {
  const {index,content,state}=projectStores;
  if (await draftGet(state,'legacyMigrated')) return null;
  const [old,location]=await Promise.all([draftGet('drafts','current'),draftGet('drafts','location')]);
  // Copy the old slot atomically and retain the original legacy store.
  const data=old?{...old,...location}:null;
  const record=data?{...draftRecord(data),token:draftId()}:null;
  try {
    await draftTxn([index,content,state],'readwrite',s=>{
      const migrated=s[state].get('legacyMigrated');
      migrated.onsuccess=()=>{
        if(migrated.result)return;
        if(record){s[index].put(record,record.id);s[content].put(draftData(data),record.id);s[state].put(record.id,'active');}
        s[state].put(true,'legacyMigrated');
      };
    });
    return null;
  } catch(error) {
    if(!record)throw error;
    storageFailure(error);
    const local={...record,token:undefined};
    volatileProjects.set(local.id,{record:local,data});
    projectIndex.set(local.id,local);
    return {record:local,data};
  }
}
async function initializeProjectDrafts() {
  try {
    db=await draftOpenDB();
    db.onversionchange=()=>{db.close();db=null;storageFailure(Error('另一窗口升级了草稿存储，请重新打开制作台。'));};
    const migrated=await draftMigrate();
    if(migrated) {
      await draftApply(migrated.record,migrated.data,null,true);
      storageFailure(Error(draftStorageError));
      return;
    }
    const {index,content,state}=projectStores;
    const [rows,id]=await Promise.all([draftAll(index),draftGet(state,'active')]);
    rows.forEach(row=>projectIndex.set(row.id,row));
    const record=projectIndex.get(id);
    if(record) {
      const data=await draftGet(content,id);
      if(!data)throw Error('当前草稿的编辑内容无法读取');
      await draftApply(record,{...data,...record.location},null,true);
    } else say('草稿就绪');
  } catch(error) { storageFailure(error); }
}
function draftImportGuard() { return ready&&!busy&&!openOwner&&!exportOwner; }
function draftPackageInfo(file, source, archiveId) {
  return {archiveId,map:source.map,tag:source.tag,folder:source.folder,name:file.name||source.tag+'.zip',size:file.size,mode:'original'};
}
async function open(file,reportError=false) {
  if(!draftImportGuard())return false;
  return draftDo(async()=>{
    if(!draftImportGuard())return false;
    activeBlur();busy=true;
    try {
      await draftSaveCurrent(false);
      const selected=await api('focus').openZIP(file,chooseProject);
      if(!selected)return false;
      const {draftSource,...data}=selected;
      let source=null, archive=null, sourceError='';
      if(draftSource) {
        try {
          source=draftPackageInfo(file,draftSource,await draftDigest(file));
          loadedArchives.set(draftArchiveKey(source),draftSource);
          archive=file;
        } catch(error) { sourceError=error.message; }
      }
      const record=draftRecord({...data,tab:'focus',views:{}},{source,intent:data.scope?.derivation??null});
      const saved=await draftCommit(data,record,{archive,select:true});
      await draftApply(saved.record,data,draftSource,false);
      if(!saved.persisted&&draftStorageError) storageFailure(Error(draftStorageError));
      else if(sourceError)say('草稿已保存，原包未关联 · '+sourceError);
      else if(saved.sourceWarning)say('草稿已保存，原包未保留 · '+saved.sourceWarning);
      return true;
    } catch(error) {
      say('未能打开剧本 · '+error.message);
      if(reportError)throw error;
      return false;
    } finally {busy=false;$('open').value='';}
  });
}
async function draftStoredProject(id) {
  const local=volatileProjects.get(id);
  if(local)return local;
  if(!db)throw Error('草稿存储当前不可用');
  const {index,content}=projectStores;
  return draftTxn([index,content],'readonly',s=>{
    const record=s[index].get(id), data=s[content].get(id);
    return ()=>({record:record.result,data:data.result&&{...data.result,...record.result?.location}});
  });
}
function draftRequireProject(entry) {
  if(!entry.record||!entry.data)throw Error('该草稿已不存在或无法读取');
  return entry;
}
async function draftActivate(id) {
  return draftDo(async()=>{
    if(!draftImportGuard())throw Error('请先完成当前文件操作。');
    if(activeProject?.id===id)return true;
    activeBlur();busy=true;
    try {
      await draftSaveCurrent(false);
      const {record,data}=draftRequireProject(await draftStoredProject(id));
      if(db&&record.token) {
        try { await draftTxn([projectStores.state],'readwrite',s=>s[projectStores.state].put(id,'active')); }
        catch(error) { storageFailure(error); }
      }
      projectIndex.set(id,record);
      await draftApply(record,data,null,true);
      if(draftStorageError) storageFailure(Error(draftStorageError));
      return true;
    } finally {busy=false;}
  });
}
function verifyRelink(data,candidate) {
  if (!candidate.draftSource||data.scope?.map!==candidate.scope?.map||data.scope?.tag!==candidate.scope?.tag)
    throw Error('原包与此草稿的地图或剧本目录不符');
  const recovered=new Map(candidate.docs.filter(([,doc])=>!doc.readOnly));
  const previous=new Map(data.docs.filter(([,doc])=>!doc.readOnly));
  for (const k of ['Scenario_GameData','Scenario_GameData_Province2']) {
    if(!previous.get(k)?.original)throw Error('旧草稿缺少可核对的主档或省份归属底稿');
  }
  if(!draftSameBytes(data.of||null,candidate.of||null)||!draftSameBytes(data.oe||null,candidate.oe||null))
    throw Error('原包的国策或事件底稿与此草稿不符');
  for (const [k,doc] of previous) {
    if(!draftSameBytes(doc.original||null,recovered.get(k)?.original||null))throw Error('原包底稿不同 · '+doc.name);
  }
}
async function draftRelink(id,file) {
  return draftDo(async()=>{
    if(!draftImportGuard())throw Error('请先完成当前文件操作。');
    if(!file||typeof file.arrayBuffer!=='function')throw Error('请选择原始剧本 ZIP');
    activeBlur();busy=true;
    try {
      const relinkCurrent=activeProject?.id===id;
      if(relinkCurrent||timer) {
        await draftSaveCurrent(false);
        if(relinkCurrent&&activeProject?.id!==id)throw Error('本窗口的编辑已另存为独立草稿，请为该草稿关联原包。');
      }
      const {record,data}=draftRequireProject(await draftStoredProject(id));
      const archiveId=await draftDigest(file);
      if(record.source?.archiveId&&record.source.archiveId!==archiveId)throw Error('此文件与已记录的原包 SHA-256 不符');
      const donor=record.source?.mode==='copy'?record.source:null;
      const target=record.source||data.scope;
      const candidate=await api('focus').openZIP(file,options=>{
        const matches=options.filter(option=>option.tag===target?.tag&&(!option.map||option.map===target.map)&&
          (target?.folder==null||option.folder===target.folder));
        if(matches.length!==1)throw Error('原包中找不到唯一匹配的地图和剧本目录');
        return matches[0];
      });
      if(donor) {
        if(!candidate?.draftSource||candidate.draftSource.map!==donor.map||candidate.draftSource.tag!==donor.tag||
           (donor.folder!=null&&candidate.draftSource.folder!==donor.folder))throw Error('原包缺少此副本的来源剧本');
        if(!donor.archiveId)verifyRelink({...data,scope:{map:donor.map,tag:donor.tag}},candidate);
      } else if(candidate) verifyRelink(data,candidate);
      else throw Error('未能读取原始剧本 ZIP');
      const packet=draftPackageInfo(file,candidate.draftSource,archiveId);
      const source={...packet,mode:donor?'copy':'original'};
      const next={...record,source,time:Date.now()};
      const resolved=draftSourceView(next,data,candidate.draftSource);
      const saved=await draftCommit(data,next,{archive:file,select:activeProject?.id===id});
      invalidProjectSources.delete(record.id);
      sessionProjectSources.delete(record.id);
      loadedArchives.set(draftArchiveKey(source),candidate.draftSource);
      if(activeProject?.id===id) {
        activeProject=saved.record;
        window.workbench.scenarioRuleExportSource=resolved;
      }
      if(saved.sourceWarning)say('已核对原包，浏览器未保留 ZIP · '+saved.sourceWarning);
      else if(saved.persisted)say('已核对并关联原始剧本 ZIP');
      draftNotice();
      return saved.persisted&&!saved.sourceWarning;
    } finally {busy=false;}
  });
}
async function draftOpenDerived(w,state,intent) {
  return draftDo(async()=>{
    if(w!==frames.events?.contentWindow||!checkOwner(w)||!draftImportGuard())throw Error('请从当前剧本编辑器创建独立项目');
    if(!state?.scope?.tag||!state.docs?.length||!['copy','new-edited'].includes(intent?.mode))throw Error('派生剧本数据不完整');
    activeBlur();busy=true;
    try {
      await draftSaveCurrent(false);
      const donor=activeProject?.source;
      const source=intent.mode==='copy'
        ? donor?.archiveId?{...donor,mode:'copy'}:{map:activeProject?.map||state.scope.map,
          tag:donor?.tag||activeProject?.tag,folder:donor?.folder??null,mode:'copy'}
        : {mode:'synthetic'};
      const workingSource=window.workbench.scenarioRuleExportSource;
      const data={...state,name:state.name||state.scope.tag,leaders:state.leaders||api('focus').leaderFiles(),art:state.art||library,
        calendarOrigin:'',manualCalendarOrigin:'',tab:'events',views:{},from:'',exported:''};
      const record=draftRecord(data,{source,intent:JSON.parse(JSON.stringify(intent))});
      const backup=activeProject&&volatileProjects.get(activeProject.id)?.archive;
      const saved=await draftCommit(data,record,{archive:source?.archiveId?backup:null,select:true});
      const derivedSource=source?.mode==='synthetic'?draftSourceView(record,data,null):
        !source.archiveId&&workingSource?draftSourceView(record,data,workingSource):null;
      await draftApply(saved.record,data,derivedSource,true);
      if(!saved.persisted&&draftStorageError)storageFailure(Error(draftStorageError));
      return saved.record.id;
    } finally {busy=false;}
  });
}
function projectSummary(row) {
  return {id:row.id,map:row.map,tag:row.tag,name:row.name,time:row.time,dirty:row.dirty,
    sourceName:row.source?.name||'',sourceLinked:!invalidProjectSources.has(row.id)&&
      ((!!row.source?.archiveId&&row.source.archiveSaved!==false)||row.source?.mode==='synthetic'),
    sourceHash:row.source?.archiveId||'',persisted:!!row.token&&!volatileProjects.has(row.id),intent:row.intent};
}
async function draftRemove(id) {
  return draftDo(async()=>{
    if(!draftImportGuard())throw Error('请先完成当前文件操作。');
    if(!id)return false;
    activeBlur();busy=true;
    try {
      const target=projectIndex.get(id)||volatileProjects.get(id)?.record||null;
      const isActive=activeProject?.id===id;
      if(!isActive&&timer)await draftSaveCurrent(false);
      if(db) {
        const {index,content,zip,state}=projectStores;
        await draftTxn([index,content,zip,state],'readwrite',s=>{
          const all=s[index].getAll(), active=s[state].get('active');
          const finish=()=>{
            if(all.readyState!=='done'||active.readyState!=='done')return;
            const rows=all.result||[];
            const removed=rows.find(row=>row.id===id)||target;
            s[index].delete(id);
            s[content].delete(id);
            if(active.result===id)s[state].delete('active');
            const archiveId=removed?.source?.archiveId;
            if(archiveId&&!rows.some(row=>row.id!==id&&row.source?.archiveId===archiveId)) {
              s[zip].delete(archiveId);
            }
          };
          all.onsuccess=active.onsuccess=finish;
        });
      }
      projectIndex.delete(id);
      volatileProjects.delete(id);
      invalidProjectSources.delete(id);
      sessionProjectSources.delete(id);
      try { await api('events').atlasForget?.(id); } catch {}
      if(isActive) {
        clearTimeout(timer);
        timer=null;
        api('events').resetProjectMap();
        activeProject=null;
        activeContent=null;
        window.workbench.scenarioRuleExportSource=null;
        gameCalendar.setOrigin('');
        libraryEpoch++;resetLibrary(null);
        for(const k of ['focus','events']){api(k).receive({},true);views[k]=null;}
        api('events').restoreDocs([]);
        api('focus').leaders([],true);
        name='';from='';exported='';
        delete $('creator-start').dataset.visited;
        renderHead();
        say('已删除草稿');
      }
      if(draftLeaveBlocked&&!hasVolatileEdits())draftLeaveBlocked=false;
      draftNotice();
      return true;
    } finally {busy=false;}
  });
}
const studioProjects={
  async list(){
    if(db)try {
      const rows=await draftAll(projectStores.index);
      for(const row of rows)if(!volatileProjects.has(row.id))projectIndex.set(row.id,row);
    // 此查询本身由 draftNotice 驱动，读失败只更新状态，不重复派发列表刷新。
    } catch(error) { storageFailure(error,false); }
    const projects=[...projectIndex.values()].sort((a,b)=>b.time-a.time).map(projectSummary);
    const storageError=draftStorageError||(hasVolatileEdits()?'有项目修改只保留在此窗口，请及时导出。':'');
    return {currentId:activeProject?.id||null,projects,storageError};
  },
  current:()=>activeProject?projectSummary(activeProject):null,
  activate:draftActivate,relink:draftRelink,openDerived:draftOpenDerived,remove:draftRemove,
  source:()=>window.workbench.scenarioRuleExportSource||null,
  async recordIntent(intent){
    return draftDo(async()=>{
      if(!draftImportGuard())throw Error('请先完成当前文件操作。');
      if(!activeProject)throw Error('请先打开剧本');
      activeProject={...activeProject,intent:JSON.parse(JSON.stringify(intent))};
      return draftSaveCurrent();
    });
  },
};
