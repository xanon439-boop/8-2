// Frame checks consume a read-only snapshot so tracing the original requires no editor switch.
function creatorCurrentEvents(){return M;}
function creatorCurrentFocus(){return F;}
function creatorFrameRow(severity, code, where, fields, keyParts){
  return {severity,code,where,...fields,key:JSON.stringify([where,code,...keyParts])};
}
function creatorFrameModels(state, original) {
  if (!state) return {focus:F,events:M,errors:[]};
  const errors=[];
  let focus=null,events=null;
  try {
    const raw=original?state.of:state.f;
    focus=raw==null?{trees:{}}:original?jsonDocument(raw):typeof raw==='string'?JSON.parse(raw):raw;
    baseChecks(focus);
  } catch(error) {
    errors.push(creatorFrameRow('error','focus-load','focus',{message:error.message},[]));
    focus=null;
  }
  try {
    const raw=original?state.oe:state.e;
    if(raw) events=fileModel(new Uint8Array(raw),schema);
  } catch(error) {
    errors.push(creatorFrameRow('error','event-load','events',{message:error.message},[]));
  }
  return {focus,events,errors};
}
function creatorScenarioStructureIssues(original) {
  const mainDoc=studioDoc(''), pdDoc=studioDoc('_PD');
  const mainBytes=original?mainDoc?.original:mainDoc?.bytes;
  const pdBytes=original?pdDoc?.original:pdDoc?.bytes;
  if(!mainBytes||!pdBytes)return [];
  const rows=[];
  const infoDoc=studioDoc('_INFO.json');
  const infoBytes=original?infoDoc?.original:infoDoc?.bytes;
  if(infoBytes){
    try {
      const parsed=typeof studioSettingsData==='object'&&studioSettingsData?.metadata
        ?studioSettingsData.metadata(infoBytes).row
        :globalPresetData?.gameJSON?.(infoBytes)?.Data_Scenario_Info?.[0];
      const title=typeof parsed?.Name==='string'?parsed.Name.trim():'';
      if(!title){
        rows.push(creatorFrameRow('error','scenario-empty-name','events',
          {section:'剧本设置',fixLabel:'去修改',message:'剧本名称为空'},[]));
      }
    } catch {}
  }
  const mainRoot=Wire.parse(mainBytes).root;
  const pdRoot=Wire.parse(pdBytes).root;
  const tags=of(mainRoot,'lCivsTags').map(node=>node.s);
  const capitals=of(mainRoot,'lCivsCapitals').map(node=>val(node,'value'));
  const owners=of(pdRoot,'lProvinceOwners').map(node=>val(node,'value'));
  const counts=new Int32Array(tags.length+1);
  for(let i=0;i<owners.length;i++){
    const owner=owners[i];
    if(owner>=1&&owner<=tags.length)counts[owner]++;
  }
  for(let i=0;i<tags.length;i++){
    const civ=i+1, pCount=counts[civ];
    if(pCount<=0)continue;
    const tag=tags[i], cap=i<capitals.length?capitals[i]:-1;
    const zh=(typeof countryNames==='object'&&countryNames&&typeof countryAlias==='function')
      ?(countryNames[countryAlias(tag)]||''):'';
    const hasZh=!!(zh&&zh!==tag);
    const label=hasZh?zh+'（'+tag+'）':tag;
    if(cap<0){
      rows.push(creatorFrameRow('error','scenario-missing-capital','events',
        {section:'国家与首都',country:civ,fixLabel:'去修改',
         message:label+'没有首都'},[tag,civ]));
    } else if(cap>=owners.length||owners[cap]!==civ){
      rows.push(creatorFrameRow('error','scenario-capital-mismatch','events',
        {section:'国家与首都',country:civ,fixLabel:'去修改',
         message:label+'的首都 #'+cap+' 不在本国领土内'},[tag,civ,cap]));
    }
  }
  return rows;
}
projectAPI.creatorDiagnostics=(state,original=false)=>{
  const {focus,events,errors}=creatorFrameModels(state,original);
  const side=projectFocus?'focus':'events';
  const rows=errors.filter(row=>row.where===side);
  if (errors.length) return rows;
  if (projectFocus) {
    for (const [tree,id,message,data] of issues(focus,events)) {
      if(data?.where==='events') {
        rows.push(creatorFrameRow('warning',data.code,'events',{id:data.id,message},[data.id,data.ref]));
      } else {
        const code=data?.code||'focus-reference';
        rows.push(creatorFrameRow('warning',code,'focus',{tree,id,message,path:data?.path},
          [tree,id,data?.ref??data?.path??message]));
      }
    }
  } else if(events) {
    for (const [type,id,message] of examine(events,focus)) {
      rows.push(creatorFrameRow('warning','event-reference','events',{type,id,message},[type,id,message]));
    }
  }
  if (!projectFocus && typeof studioProvinceResourceIssues === 'function') {
    rows.push(...studioProvinceResourceIssues(original));
    rows.push(...creatorScenarioStructureIssues(original));
    const rules=studioDoc('_RULES.json');
    rows.push(...studioMissionEventIssues(original?rules?.original:rules?.bytes,events));
  }
  for (const row of resourceIssues(null,focus,events)) {
    if(row.kind==='invalid-focus-art'&&rows.some(item=>item.tree===row.tree&&item.id===row.id&&item.message===row.msg))continue;
    rows.push(creatorFrameRow('warning','missing-art',row.where,
      {tree:row.tree,id:row.id,option:row.option,message:row.msg},[row.tree,row.id,row.option,row.kind,row.ref]));
  }
  return rows;
};
projectAPI.creatorOriginalFocus=state=>state.of?jsonDocument(state.of):{trees:{}};
if(projectFocus) {
  projectAPI.creatorTarget=row=>{
    if(!row.id) return;
    const pair=(row.tree ? allNodes().find(([tree,node])=>tree===row.tree&&node.id===row.id) : null) ||
      allNodes().find(([,node])=>node.id===row.id);
    if(!pair)return;
    treeId=pair[0];selected=row.id;$('search').value='';render();center();
    editor.scrollIntoView({block:'start'});
    projectAPI.focusHookTarget?.(row);
  };
} else {
  const openCheckedBundle=window.openBundle;
  projectAPI.creatorBundle=(copy=null,backupOnly=false)=>openCheckedBundle(copy,backupOnly);
  window.openBundle=(copy=null)=>projectHost.creatorChecks.open(window,{export:true,copy});
}
queueMicrotask(()=>{
  if (typeof projectHost?.creatorChecks?.open !== 'function') return;
  if (projectFocus) {
    const auditBtn=document.getElementById('audit');
    if (auditBtn) auditBtn.onclick=()=>projectHost.creatorChecks.open(window);
  } else {
    for (const candidate of document.querySelectorAll('aside button')) {
      if (candidate.textContent.trim()==='检查剧本') {
        candidate.onclick=()=>projectHost.creatorChecks.open(window);
      }
    }
  }
});

// Workbench host
const studioCreatorChecks=(()=>{
  let cache=null;
  function diagnostic(side,fn) {
    try { return fn(); }
    catch(error) {
      return [{severity:'error',code:side+'-load',where:side,message:error.message,key:side+'-load'}];
    }
  }
  function hooks(state) {
    return diagnostic('focus',()=>api('focus').focusHookDiagnostics?.(state).map(row=>({...row,where:'focus',key:'hook:'+row.key}))||[]);
  }
  function legacy(side,state,original=false) {
    return diagnostic(side,()=>api(side).creatorDiagnostics(state,original));
  }
  function current(state) {
    return [...legacy('focus',state),...legacy('events',state),...hooks(state)];
  }
  function baseline(state) {
    const identity=window.workbench?.projects?.current()?.id??null;
    const selected=JSON.stringify([state.scope?.map,state.scope?.tag]);
    const inputs=[identity,selected,state.of,state.oe,JSON.stringify(state.tags||[]),gameCalendar.origin,library];
    if(cache&&inputs.every((value,i)=>value===cache.inputs[i]))return cache.rows;
    const rows=[...legacy('focus',state,true),...legacy('events',state,true)];
    const original=diagnostic('focus',()=>{
      const f=api('focus').creatorOriginalFocus(state);
      return hooks({...state,f,e:state.oe||null});
    });
    rows.push(...original);
    cache={inputs,rows};
    return rows;
  }
  function latestState() {
    let state=api(tab).snapshot();
    if(tab==='events'){
      const focusSnap=api('focus').snapshot();
      if(focusSnap?.df&&focusSnap.f!==state.f){
        state={...state,f:focusSnap.f,df:true};
        api('events').receive(state);
      }
    }
    return state;
  }
  function collect(state) {
    try { state=state||latestState(); }
    catch(error) {
      return {errors:[{severity:'error',code:'snapshot',where:tab,message:error.message}],added:[],inherited:[]};
    }
    const counts=new Map();
    for (const row of baseline(state)) {
      if(row.severity!=='error')counts.set(row.key,(counts.get(row.key)||0)+1);
    }
    const errors=[],added=[],inherited=[];
    for (const row of current(state)) {
      if(row.severity==='error')errors.push(row);
      else if(counts.get(row.key)>0){counts.set(row.key,counts.get(row.key)-1);inherited.push(row)}
      else added.push(row);
    }
    return {errors,added,inherited};
  }
  function assertExport(w) {
    if(!checkOwner(w))throw Error('请从当前编辑器导出');
    const errors=collect().errors;
    if(errors.length)throw Error('存在阻止导出的错误 · '+errors[0].message+'。请先打开检查报告定位。');
  }
  function openTarget(row) {
    if(api('events')?.isMapWorkspaceOpen?.())api('events').closeMapWorkspace(false);
    if(row.where==='focus'){
      go('focus');
      api('focus').creatorTarget(row);
    } else {
      go('events',row.type==='kr'?{legacy:row.id}:row.id?{event:row.id}:{});
      if(row.option!=null)api('events').showOption(row.option);
      if(row.section)api('events').scenarioEditor(row.section,
        row.country?{country:row.country,reuse:true}:{reuse:true});
    }
  }
  function startExport(target,copy,backupOnly=false) {
    go('events');
    if(target==='full')return api('events').fullScenarioExport(true);
    return api('events').creatorBundle(copy,backupOnly);
  }
  function open(w,options={}) {
    if(!ready||busy||openOwner||exportOwner||!checkOwner(w)||
        frames[tab].contentDocument.querySelector('dialog[open]'))return;
    for(const existing of document.querySelectorAll('dialog[open]'))existing.close();
    const pre=!!options.export,target=options.target||'game',copy=options.copy||null;
    activeBlur();
    let fixes=[],results;
    try{
      const state=latestState();
      results=collect(state);
      if(!results.errors.some(row=>row.code==='focus-load'||row.code==='event-load')){
        api(opposite(tab)).receive(state);
        fixes=api('focus').repairs();
      }
    }catch(error){
      results??={errors:[],added:[],inherited:[]};
      results.errors.push({severity:'error',code:'snapshot',where:tab,message:error.message});
    }
    const {errors,added,inherited}=results;
    if(pre&&!errors.length&&!added.length&&!fixes.length){
      startExport(target,copy);return results;
    }
    const d=uiDialog(pre?'导出前检查':'剧本检查');
    d.classList.add('creator-dialog');
    d.dataset.creatorChecks=target;
    const summary=document.createElement('p');
    summary.dataset.creatorCheckSummary='';
    summary.textContent='本次新增 '+added.length+' / 模板已有 '+inherited.length;
    d.append(summary);
    if(!errors.length&&!added.length&&!inherited.length&&!fixes.length){
      const clear=document.createElement('p');clear.textContent='剧本结构、国策与事件引用检查通过。';d.append(clear);
    }
    button(d,gameCalendar.origin?'校准回合日 · '+gameCalendar.origin:'设置剧本开局日期',()=>{
      d.close();
      let reopened=false;
      const reopen=()=>{if(reopened)return;reopened=true;queueMicrotask(()=>open(w,options));};
      calendarSettings(reopen);
      const cal=document.querySelector('dialog[open]');
      if(cal)cal.addEventListener('close',reopen,{once:true});
    });
    function group(label,rows,show,add) {
      if(!rows.length)return;
      const details=document.createElement('details'),head=document.createElement('summary');
      head.textContent=label+'（'+rows.length+'）';details.open=show;
      details.append(head);d.append(details);
      let at=0;
      function page(){
        const end=Math.min(at+50,rows.length);
        for(;at<end;at++)add(details,rows[at]);
        if(at<rows.length){const more=button(details,'继续显示（剩 '+(rows.length-at)+'）',()=>{more.remove();page()})}
      }
      if(show)page();
      else details.addEventListener('toggle',()=>{if(details.open&&at===0)page()});
    }
    function rowButton(section,row) {
      if(row.fixLabel){
        const item=document.createElement('div');
        item.dataset.creatorCheckRow=row.code||'';
        item.style.cssText='display:flex;align-items:center;gap:8px;padding:4px 0;border-bottom:1px solid #d6ddd8';
        const text=document.createElement('span');
        text.style.cssText='flex:1;min-width:0;overflow-wrap:anywhere';
        text.textContent=[row.section,row.message].filter(Boolean).join(' · ');
        item.append(text);
        const goFix=button(item,row.fixLabel,()=>{
          d.close();openTarget(row);
        });
        goFix.style.cssText='flex:none;min-height:44px;white-space:nowrap';
        section.append(item);
        return;
      }
      const prefix=row.section||(row.where==='focus'?'国策':'事件');
      const object=[row.tree,row.id].filter(Boolean).join(' / ');
      button(section,[prefix,object,row.path,row.message].filter(Boolean).join(' · '),()=>{
        d.close();openTarget(row);
      });
    }
    group('阻止导出的错误',errors,true,rowButton);
    group('本次新增警告',added,true,rowButton);
    group('模板已有提示',inherited,false,rowButton);
    group('可修复的引用',fixes,true,(section,row)=>{
      button(section,row.name+' · '+row.where+' · 修正 '+row.id,()=>{d.close();go('focus');api('focus').fix(row)});
    });
    const actions=document.createElement('div');
    actions.className='creator-dialog-actions';
    d.append(actions);
    if(pre){
      if(!errors.length)button(actions,target==='full'?'继续导出完整剧本':'选择导出文件',()=>{
        d.close();startExport(target,copy);
      });
      else if(target==='game'&&!copy)button(actions,'备份原稿',()=>{d.close();startExport(target,null,true)});
    }
    button(actions,'关闭',()=>d.close());
    return results;
  }
  return {collect,assertExport,open,openTarget};
})();
function inspect(pre=false,target='game'){
  return studioCreatorChecks.open(frames[tab]?.contentWindow,{export:pre,target});
}
