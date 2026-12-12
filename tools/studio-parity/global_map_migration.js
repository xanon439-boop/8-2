function globalMapScenarioGroups(root) {
  const prefix=root+'/scenarios/', groups=new Map();
  for (const [name,entry] of studioGlobal.archive.entries) {
    const path=globalWorkspacePath(name,studioGlobal.prefix,studioGlobal.bareMap);
    if (!path?.startsWith(prefix)||path.endsWith('/')) continue;
    const [tag,...parts]=path.slice(prefix.length).split('/');
    if (!safePart(tag)||!parts.length||tag.startsWith('.')) continue;
    const relative=parts.join('/');
    if (!groups.has(tag)) groups.set(tag,new Map());
    groups.get(tag).set(relative,entry);
  }
  return [...groups].filter(([tag,files])=>files.has(tag)||files.has(tag+'_PD'))
    .sort(([a],[b])=>a.localeCompare(b));
}

function globalMapPortChanges(before,after) {
  return new Set(before.ids.filter(id=>{
    const old=before.attributes(id),current=after.attributes(id);
    return !old.sea&&(old.port>0||old.waterNeighbors.some(n=>before.attributes(n)?.sea))&&
      (current.sea||!current.waterNeighbors.some(n=>after.attributes(n)?.sea));
  }));
}

function globalMapMigrationContext(before,after,ids,choices,report) {
  const flooded=new Set([...ids].filter(id=>after.attributes(id).sea));
  const reclaimed=new Set([...ids].filter(id=>!after.attributes(id).sea));
  const closedPorts=globalMapPortChanges(before,after);
  const land=id=>after.attributes(id)?.sea===false;
  const port=id=>land(id)&&after.attributes(id).port>0&&after.attributes(id).waterNeighbors.some(n=>after.attributes(n)?.sea);
  const linked=(a,b)=>land(a)&&land(b)&&a!==b&&
    (after.attributes(a).ordinaryNeighbors.includes(b)||after.attributes(b).ordinaryNeighbors.includes(a));
  if (closedPorts.size) {
    const missing=[...closedPorts].filter(id=>before.attributes(id).port>0&&!port(choices.ports?.get(id))&&!choices.closePorts);
    if (missing.length) fail('请指定替代港口或确认关闭港口 · #'+missing.join('、#'));
    for(const id of closedPorts){
      if(port(choices.ports?.get(id)))report.push('港口 · #'+id+' → #'+choices.ports.get(id));
      else if(before.attributes(id).port>0)report.push('关闭地图港口 · #'+id);
    }
  }
  return {before,after,choices,report,flooded,reclaimed,closedPorts,land,port,linked};
}

function globalMapMigrateScenarioNaval(navy,ctx,portTarget) {
  let changed=false;
  const lostPort=id=>ctx.closedPorts.has(id)||ctx.flooded.has(id);
  for(const key of ['dockSites','dockWork','dockCrew','dockProjects','dockAssigned','lostDockPorts']){
    const rows=studioForcesData.mapRows(navy,key);
    let moved=false;
    for(const [id,value] of [...rows]){
      if(!lostPort(id))continue;
      const destination=portTarget(id);
      if(rows.has(destination))fail('替代港口已有同类船坞记录 · #'+destination);
      rows.set(destination,value);rows.delete(id);moved=true;
    }
    if(moved){studioForcesData.putMap(navy,key,rows);changed=true;}
  }
  const anchors=ctx.seaAnchors||=(()=>{
    const collect=map=>{
      const memberships=new Map(),zones=[];
      for(const id of map.ids){
        if(!map.attributes(id).sea||memberships.has(id))continue;
        const next=zones.length,members=[id];
        memberships.set(id,next);zones.push(members);
        for(const member of members){
          for(const neighbor of map.attributes(member).ordinaryNeighbors){
            if(map.attributes(neighbor)?.sea&&!memberships.has(neighbor)){
              memberships.set(neighbor,next);members.push(neighbor);
            }
          }
        }
      }
      return {memberships,zones};
    };
    const before=collect(ctx.before),after=collect(ctx.after);
    return {before,after};
  })();
  const resolve=id=>{
    if(ctx.reclaimed.has(id)||ctx.choices.waters?.has(id)){
      const next=ctx.choices.waters?.get(id);
      if(!ctx.after.attributes(next)?.sea)fail('舰队或海军任务需要替代海域 · #'+id);
      return next;
    }
    return id;
  };
  const remap=(key,locate)=>{
    const rows=studioForcesData.mapRows(navy,key),next=new Map();
    let moved=false;
    for(const [id,row] of rows){
      const destination=locate(id,row);
      if(next.has(destination))fail('迁移后同一海区包含多项 '+key+'，请选择另一处海域');
      next.set(destination,row);moved||=id!==destination;
    }
    if(moved){studioForcesData.putMap(navy,key,next);changed=true;}
  };
  remap('fleets',(zone,fleet)=>{
    const anchor=studioForcesData.value(fleet,'mapPositionPlusOne',0)-1;
    const old=anchor>=0?anchor:anchors.before.zones[zone]?.[0];
    const next=resolve(old),mapped=anchors.after.memberships.get(next);
    if(mapped===undefined)return zone;
    if(next!==old&&globalMapHas(fleet,'mapPositionPlusOne')){
      int(fleet,'mapPositionPlusOne',next+1);changed=true;
    }
    return mapped;
  });
  remap('initialMissions',id=>id<0?-resolve(-id-1)-1:
    anchors.after.memberships.get(resolve(anchors.before.zones[id]?.[0]))??id);
  return changed;
}

function globalMapMigrateRail(rail,ctx,target) {
  let changed=false,cut=0;
  const hubs=new Map();
  const movedTo=new Set();
  for (const row of rail.hubs||[]) {
    const needsMove=ctx.flooded.has(row.p), id=needsMove?target(row.p,'铁路补给中心'):row.p;
    const old=hubs.get(id);
    if (needsMove) {changed=true;movedTo.add(id);}
    if (old) {
      if (movedTo.has(id)) {
        const names=[...new Set([row.n,old.n].filter(Boolean))];
        hubs.set(id,{...row,...old,p:id,l:Math.max(old.l,row.l),...(names.length?{n:names.join(' / ')}:{})});
        ctx.report.push('合并铁路枢纽 · #'+id+' · 保留较高等级');
      } else hubs.set(id,row);
    } else hubs.set(id,needsMove?{...row,p:id}:row);
  }
  const rails=[];
  for (const row of rail.rails) {
    if (!Array.isArray(row.path)||row.path.length<2) fail('铁路线路缺少可核对的省份序列');
    if (!row.path.some(id=>ctx.flooded.has(id))) {rails.push(row);continue;}
    const replaced=row.path.map(id=>ctx.flooded.has(id)?target(id,'铁路线路',ctx.choices.cutRails):id)
      .filter((id,index,path)=>!index||id!==path[index-1]);
    if (replaced.length>=2&&replaced.every((id,i)=>!i||ctx.linked(replaced[i-1],id))) {
      rails.push({...row,path:replaced});
    } else {
      if (!ctx.choices.cutRails) fail('铁路经过新水域 · '+row.path.join(' → ')+'。请指定能接通铁路的陆省，或确认拆分线路。');
      let segment=[];
      for (const id of [...row.path,null]) {
        if (id===null||ctx.flooded.has(id)) {
          if (segment.length>1) rails.push({...row,path:segment});
          segment=[];
        } else segment.push(id);
      }
      cut++;
    }
    changed=true;
  }
  if (cut) ctx.report.push('已拆分 '+cut+' 条铁路线路，保留原有的合法陆地段');
  if (!changed) return false;
  if (rail.hubs) rail.hubs=[...hubs.values()];
  rail.rails=rails;
  return true;
}

function globalMapMigrationMap(root,key,ctx,target,description,combine=(old)=>old) {
  const node=globalMapHas(root,key)&&get(root,key);
  if (!node) return false;
  const rows=mapEntries(node);
  let changed=false;
  for (const id of ctx.flooded) {
    if (!rows.has(id)) continue;
    const destination=target(id,description),value=rows.get(id);
    const next=rows.has(destination)?combine(rows.get(destination),value,destination):value;
    rows.set(destination,next);
    rows.delete(id);
    changed=true;
  }
  if (changed) setEntries(node,rows);
  return changed;
}

function globalMapMoveScenarioMain(main,ctx,target,owner,wasteland) {
  const {after,flooded}=ctx;
  const resources=globalMapHas(main,'resourceDeposits')&&get(main,'resourceDeposits');
  const overrides=globalMapHas(main,'resourceEdits148')&&get(main,'resourceEdits148');
  const deposits=resources?mapEntries(resources):new Map(), edits=overrides?mapEntries(overrides):new Map();
  let movedResources=false;
  for (const id of flooded) {
    if (!deposits.has(id)&&!edits.has(id)) continue;
    const destination=target(id,'资源产地');
    if(owner(destination)<=0||wasteland.has(destination))fail('资源产地需要有主的可用陆省 · #'+destination);
    const getValues=(map,id)=>map.has(id)?arrayValues(map.get(id)):[];
    const from=getValues(deposits,id),prior=getValues(deposits,destination);
    const fromEdits=getValues(edits,id),priorEdits=getValues(edits,destination);
    const length=Math.max(6,from.length,prior.length,fromEdits.length,priorEdits.length);
    const base=Array.from({length},(_,i)=>(from[i]||0)+(prior[i]||0));
    const display=(amount,override)=>override<0?-override-1:override||amount||0;
    const adjustments=Array.from({length},(_,i)=>{
      if (!fromEdits[i]&&!priorEdits[i]) return 0;
      return -(display(from[i],fromEdits[i])+display(prior[i],priorEdits[i]))-1;
    });
    if (base.some(n=>n<0||n>2147483647)||adjustments.some(n=>n< -2147483648))
      fail('迁移后资源数量超出整数范围 · #'+destination);
    if (base.some(n=>n!==0)) deposits.set(destination,makeArray('[I',base));
    if (adjustments.some(n=>n!==0)) edits.set(destination,makeArray('[I',adjustments));
    deposits.delete(id);edits.delete(id);
    movedResources=true;
  }
  if (movedResources) {
    if(resources)setEntries(resources,deposits);
    if(overrides)setEntries(overrides,edits);
  }
  if (globalMapHas(main,'resourceSurvey162')&&get(main,'resourceSurvey162'))
    fail('此剧本包含进行中的资源勘探，请先在游戏中保存已确认的资源配置');
  const hubNode=globalMapHas(main,'supplyHubs')&&get(main,'supplyHubs');
  if (hubNode) {
    const hubs=mapEntries(hubNode);
    const moved=new Set();
    for (const id of flooded) {
      if (!hubs.has(id)) continue;
      const destination=target(id,'主档补给中心'),from=arrayValues(hubs.get(id)),old=hubs.has(destination)?arrayValues(hubs.get(destination)):[0,1];
      if(owner(destination)<=0||wasteland.has(destination))fail('补给中心需要有主的可用陆省 · #'+destination);
      const shape=BigInt('0x'+studioMapProvinceShape(after.points(destination)));
      hubs.set(destination,makeArray('[I',[Math.min(studioProvinceMainHubMax,Math.max(old[0],from[0])),Math.max(old[1],from[1]),
        Number(BigInt.asIntN(32,shape>>32n)),Number(BigInt.asIntN(32,shape))]));
      hubs.delete(id);moved.add(destination);
    }
    if (moved.size) setEntries(hubNode,hubs);
  }
  const tanks=globalMapHas(main,'fuelTanks234')&&get(main,'fuelTanks234');
  const tankShapes=globalMapHas(main,'fuelGeometry235')&&get(main,'fuelGeometry235');
  if (tanks) {
    const rows=mapEntries(tanks),shapes=tankShapes?mapEntries(tankShapes):new Map();
    let changed=false;
    for (const id of flooded) {
      if (!rows.has(id)) continue;
      const destination=target(id,'燃料罐');
      if(rows.has(destination)||!tankShapes)fail('燃料罐需要未配置燃料罐的陆地 · #'+destination);
      rows.set(destination,rows.get(id));rows.delete(id);
      const shape=studioMapProvinceShape(after.points(destination));
      const oldShape=shapes.get(id)?.s;
      const divider=oldShape?.lastIndexOf('#')??-1;
      shapes.set(destination,str(divider>=0?oldShape.slice(0,divider+1)+shape:shape));shapes.delete(id);
      changed=true;
    }
    if(changed){setEntries(tanks,rows);setEntries(tankShapes,shapes);}
  }
  const setup=globalMapHas(main,'initialCountrySetup')&&get(main,'initialCountrySetup')?of(main,'initialCountrySetup'):[];
  const replacementPort=(id,civ)=>{
    const next=ctx.choices.ports?.get(id);
    if(!ctx.port(next)||owner(next)!==civ)fail('船坞或港口开局记录需要同国的替代港口 · #'+id);
    return next;
  };
  for (const [i,row] of setup.entries()) {
    if (!row) continue;
    const civ=i+1,divisions=studioForcesData.field(row,'divisions'),industry=studioForcesData.field(row,'industry');
    const ownedTarget=(id,kind)=>{
      const destination=target(id,kind);
      if(owner(destination)!==civ)fail(kind+'迁入省份需要归国家槽 '+civ+' 所有 · #'+destination);
      return destination;
    };
    if (divisions&&get(divisions,'divisions')) {
      for (const division of studioForcesData.seq(get(divisions,'divisions'))) {
        const id=val(division,'province');
        if (flooded.has(id)) int(division,'province',ownedTarget(id,'师编制'));
      }
    }
    if (industry&&get(industry,'sites')) {
      const sites=get(industry,'sites'),rows=mapEntries(sites);
      let changed=false;
      for (const id of flooded) {
        if(!rows.has(id))continue;
        const destination=ownedTarget(id,'工业厂区'),site=rows.get(id),old=rows.get(destination);
        if(old) {
          if(get(site,'job')||get(old,'job'))fail('工业厂区有在建工程，请指定无厂区的目的地 · #'+destination);
          const factories=[...of(old,'factories'),...of(site,'factories')];
          const slots=val(old,'slots')+val(site,'slots');
          if(slots<factories.length||slots>2147483647)fail('合并后工业槽位超出范围 · #'+destination);
          int(old,'slots',slots);
          if(globalMapHas(old,'slotBase292')&&globalMapHas(site,'slotBase292'))
            int(old,'slotBase292',val(old,'slotBase292')+val(site,'slotBase292'));
          if(globalMapHas(old,'flips')&&globalMapHas(site,'flips'))
            int(old,'flips',Math.max(val(old,'flips'),val(site,'flips')));
          replace(old,'factories',factories);
          ctx.report.push('合并工业厂区 · #'+id+' → #'+destination+' · '+factories.length+' 座工厂');
        } else {
          int(site,'province',destination);
          rows.set(destination,site);
        }
        rows.delete(id);changed=true;
      }
      if(changed)setEntries(sites,rows);
    }
    const navy=industry&&globalMapHas(industry,'persistedNaval')&&get(industry,'persistedNaval');
    if(navy)globalMapMigrateScenarioNaval(navy,ctx,id=>replacementPort(id,civ));
    // 宣称目标和进度以国家槽为键，只有非军事区使用省号。
    if(globalMapHas(row,'initialDmzProvinces')&&get(row,'initialDmzProvinces')){
      const values=of(row,'initialDmzProvinces').map(node=>val(node,'value'));
      if(values.some(id=>flooded.has(id)))
        replace(row,'initialDmzProvinces',[...new Set(values.map(id=>flooded.has(id)?target(id,'非军事区'):id))].map(boxed));
    }
    globalMapMigrationMap(row,'initialDmzDuration',ctx,target,'非军事区',(old,next,destination)=>{
      if(!sameBytes(Wire.pack(old),Wire.pack(next)))fail('目的地已有不同的非军事区记录 · #'+destination);
      return old;
    });
  }
  return deposits;
}

function globalMapMoveScenarioCores(root,ctx,target) {
  const rows=of(root,'lProvinces'),kept=rows.filter(row=>!ctx.flooded.has(val(row,'iProvinceID')));
  const byProvince=new Map(kept.map(row=>[val(row,'iProvinceID'),row]));
  let changed=false;
  for(const row of rows){
    const id=val(row,'iProvinceID');
    if(!ctx.flooded.has(id))continue;
    const data=of(row,'lCores');
    if(data.length){
      const destination=target(id,'省份核心'),prior=byProvince.get(destination);
      if(prior){
        const existing=of(prior,'lCores'),byCiv=new Map(existing.map(core=>[val(core,'iCivID'),core]));
        for(const core of data){
          const civ=val(core,'iCivID'),old=byCiv.get(civ);
          if(!old){existing.push(core);byCiv.set(civ,core);}
          else if(val(old,'fPercPop')!==val(core,'fPercPop')||get(old,'Type')?.name?.s!==get(core,'Type')?.name?.s)
            fail('目的地已有该国的不同核心资料 · #'+destination+' · 国家槽 '+civ);
        }
        replace(prior,'lCores',existing);
      } else {
        int(row,'iProvinceID',destination);
        kept.push(row);byProvince.set(destination,row);
      }
    }
    changed=true;
  }
  if(changed)replace(root,'lProvinces',kept);
  return changed;
}

function globalMapMoveScenarioHistory(root,ctx,target) {
  const rows=of(root,'provinceCores');
  if(rows.length>ctx.after.ids.length)fail('旧版核心历史表超过地图省份数量');
  const count=['iCivsSize','iCoreTypeSize','iOwnership_CivsSize'];
  const empty=row=>!row||count.every(key=>!globalMapHas(row,key)||globalMapNumber(row,key)===0);
  const blank=rows.find(row=>row&&empty(row));
  let changed=false;
  for(const id of ctx.flooded) {
    if(empty(rows[id]))continue;
    const destination=target(id,'旧版核心历史'),prior=rows[destination];
    if(destination>=rows.length)fail('目的地超出旧版历史表覆盖范围，请选择已有记录的省份或在游戏内编辑器保存完整历史表');
    if(!empty(prior)&&!sameBytes(Wire.pack(prior),Wire.pack(rows[id])))
      fail('目的地已有不同的旧版核心历史 · #'+destination);
    if(empty(prior))rows[destination]=rows[id];
    if(!blank)fail('找不到可以写入水域的空白核心历史模板');
    rows[id]=blank;changed=true;
  }
  if(changed)replace(root,'provinceCores',rows);
  return changed;
}

function globalMapMoveScenarioStats(document,ctx,target,portTarget) {
  let changed=false;
  for(const [id,row] of Object.entries(document.provinces||{})){
    const number=Number(id);
    if(ctx.flooded.has(number)){
      const keys=Object.keys(row).filter(key=>key!=='port');
      if(keys.length){
        const destination=target(number,'开局省份数值'),old=document.provinces[destination]||{};
        for(const key of keys){
          if(Object.hasOwn(old,key)&&old[key]!==row[key])fail('目的地已有不同的开局数值 · #'+destination+' · '+key);
          old[key]=row[key];delete row[key];
        }
        document.provinces[destination]=old;
      }
      changed=true;
    }
    if(Object.hasOwn(row,'port')&&(ctx.flooded.has(number)||ctx.closedPorts.has(number))){
      if(row.port>0){
        const destination=portTarget(number),old=document.provinces[destination]||{};
        if(Object.hasOwn(old,'port')&&old.port!==row.port)fail('替代港口已有不同的剧本港口等级 · #'+destination);
        old.port=row.port;document.provinces[destination]=old;
      }
      delete row.port;changed=true;
    }
    if(!Object.keys(row).length)delete document.provinces[id];
  }
  return changed;
}

async function globalMapMigrateScenario(tag,files,ctx,layouts,updates,read) {
  const base=ctx.after.source.root+'/scenarios/'+tag+'/'+tag;
  const native=async(suffix,type)=>files.has(tag+suffix)?globalMapRecord(await read(base+suffix),type).root:null;
  const write=(suffix,root)=>updates.set(base+suffix,Wire.pack(root));
  const writeJson=(suffix,object)=>updates.set(base+suffix,globalMapEncoder.encode(JSON.stringify(object,null,2)+'\n'));
  const main=await native('','Scenario_GameData'),ownersRoot=await native('_PD','Scenario_GameData_Province2');
  if(!main||!ownersRoot)fail('剧本主档或归属表不完整');
  const owners=of(ownersRoot,'lProvinceOwners'),tags=of(main,'lCivsTags');
  if(owners.length!==ctx.after.ids.length)fail('归属表的省份数量与地图不同');
  const owner=id=>owners[id]===undefined?-1:val(owners[id],'value');
  const landChoices=ctx.choices.destinations?.get(tag)||new Map();
  const target=(id,kind,optional=false)=>{
    const next=landChoices.get(id);
    if(!ctx.land(next)){
      if(optional&&next===undefined)return null;
      fail(kind+'需要指定陆地目的地 · #'+id);
    }
    const summary=kind+' · #'+id+' → #'+next;
    if(!ctx.report.includes(summary))ctx.report.push(summary);
    return next;
  };
  const portTarget=id=>{
    const next=ctx.choices.ports?.get(id);
    if(!ctx.port(next))fail('剧本港口需要指定可通航的替代港口 · #'+id);
    if(owner(id)>0&&owner(id)!==owner(next))fail('剧本港口需要指定同国的替代港口 · #'+id);
    return next;
  };
  const waste=await native('_W','Scenario_WastelandProvinces_GameData');
  const wasteland=new Set(waste?of(waste,'lWastelandProvincesIDs').map(row=>val(row,'value')):[]);
  const capitals=of(main,'lCivsCapitals');
  let ownersChanged=false,mainChanged=false;
  const oldOwners=new Map([...ctx.flooded].map(id=>[id,owner(id)]));
  for(const id of ctx.reclaimed){
    const donor=landChoices.get(id);
    const civilization=typeof donor==='string'?tags.findIndex(tag=>tag.s===donor)+1:0;
    if(typeof donor==='string'&&!civilization)fail('新增陆地的文明标签不在当前剧本中 · '+donor);
    if(!civilization&&donor!==-1&&!ctx.land(donor))
      fail('新增陆地需要指定归属来源省份、@文明标签，或填写 -1 设为中立 · #'+id);
    if(ctx.reclaimed.has(donor))fail('新增陆地的归属须来自既有陆省 · #'+id);
    const next=civilization||(donor===-1?0:owner(donor));
    if(next<0||next>tags.length)fail('归属来源的国家槽无效 · #'+donor);
    ctx.report.push('#'+id+' · 新陆地归属 '+(tags[next-1]?.s||'中立'));
    if(next!==owner(id)){owners[id]=boxed(next);ownersChanged=true;}
  }
  for(const id of ctx.flooded){
    const civ=oldOwners.get(id);
    if(civ<0||civ>tags.length)fail('受影响省份的归属国家槽无效 · #'+id);
    if(civ>0){
      if(!owners.some((row,next)=>!ctx.flooded.has(next)&&val(row,'value')===civ)){
        const next=target(id,'该国最后一块领土');
        if(owner(next)!==0||wasteland.has(next))fail('该国最后一块领土需要未分配归属的可用陆省 · #'+next);
        owners[next]=boxed(civ);
      }
      owners[id]=boxed(0);ownersChanged=true;
      ctx.report.push('#'+id+' · '+tags[civ-1].s+' 归属退出新水域');
    }
  }
  for(const [i,cap] of capitals.entries()){
    const id=val(cap,'value');
    if(!ctx.flooded.has(id))continue;
    const next=target(id,'首都');
    if(owner(next)!==i+1||wasteland.has(next))fail('首都必须迁至同国的可用陆省 · #'+next);
    capitals[i]=boxed(next);mainChanged=true;
  }
  if(mainChanged)replace(main,'lCivsCapitals',capitals);
  if(ownersChanged){replace(ownersRoot,'lProvinceOwners',owners);write('_PD',ownersRoot);}
  const armies=await native('_A','Scenario_GameData_Armies');
  if(armies){
    const list=of(armies,'lArmies'),keep=[];
    let changed=false;
    for(const row of list){
      const id=val(row,'iProvinceID'),civ=val(row,'iCivID'),count=val(row,'iArmy');
      if(!ctx.flooded.has(id)){keep.push(row);continue;}
      if(count){
        const destination=target(id,'原版驻军');
        if(owner(destination)!==civ||wasteland.has(destination))fail('驻军必须迁至同国的可用陆省 · #'+destination);
        int(row,'iProvinceID',destination);keep.push(row);
        ctx.report.push('#'+id+' → #'+destination+' · 驻军 '+count);
      }
      changed=true;
    }
    if(changed){
      const keyed=new Map(),merged=[];
      for(const row of keep){
        const id=val(row,'iProvinceID'),civ=val(row,'iCivID'),key=id+':'+civ;
        const old=keyed.get(key);
        if(old&&[...landChoices.values()].includes(id)){
          const total=val(old,'iArmy')+val(row,'iArmy');
          if(total>2147483647)fail('合并驻军超出整数范围 · #'+id);
          int(old,'iArmy',total);
        } else {merged.push(row);keyed.set(key,row);}
      }
      replace(armies,'lArmies',merged);write('_A',armies);
    }
  }
  const cores=await native('_C','Province_Cores_GameData');
  if(cores&&globalMapMoveScenarioCores(cores,ctx,target))write('_C',cores);
  const history=await native('_Zetvl','Save_Scenarios_Zetvl');
  if(history&&globalMapMoveScenarioHistory(history,ctx,target))write('_Zetvl',history);
  if(waste&&[...ctx.flooded].some(id=>wasteland.has(id))){
    replace(waste,'lWastelandProvincesIDs',of(waste,'lWastelandProvincesIDs').filter(row=>!ctx.flooded.has(val(row,'value'))));
    write('_W',waste);
  }
  const buffs=await native('_PB','ProvinceBuffs_GameData');
  if(buffs&&globalMapHas(buffs,'lBuffs')&&get(buffs,'lBuffs')){
    let changed=false;
    for(const row of of(buffs,'lBuffs')){
      const nodes=of(row,'lProvinces'),ids=nodes.map(node=>val(node,'value'));
      if(!ids.some(id=>ctx.flooded.has(id)))continue;
      const mapped=ids.map(id=>ctx.flooded.has(id)?target(id,'省份效果'):id);
      if(new Set(mapped).size!==mapped.length)fail('迁移的省份效果已包含目标省份');
      replace(row,'lProvinces',mapped.map(boxed));changed=true;
    }
    if(changed)write('_PB',buffs);
  }
  if(files.has(tag+'_PROVINCES.json')){
    const stats=globalPresetData.gameJSON(await read(base+'_PROVINCES.json'));
    if(globalMapMoveScenarioStats(stats,ctx,target,id=>{
      const next=ctx.choices.ports?.get(id);
      if(owner(next)!==oldOwners.get(id)&&owner(next)!==owner(id))fail('剧本港口需要指定同国的替代港口 · #'+id);
      return portTarget(id);
    }))writeJson('_PROVINCES.json',stats);
  }
  if(files.has(tag+'_RAIL.json')){
    const rail=studioProvinceRail(await read(base+'_RAIL.json'));
    if(globalMapMigrateRail(rail,ctx,target))writeJson('_RAIL.json',rail);
  }
  const hasSignature=globalMapHas(main,'depositsMapKey'),current=hasSignature?get(main,'depositsMapKey')?.s:'';
  const [priorLayout,signature]=current?.split('|')||[];
  const legacy=priorLayout===layouts.key||priorLayout?.startsWith(layouts.key+':')&&!priorLayout.includes(':shape-');
  if(priorLayout&&!layouts.accepted.has(priorLayout)&&!legacy)
    fail('剧本原布局与工作区地图不符 · '+priorLayout);
  const deposits=globalMapMoveScenarioMain(main,ctx,target,owner,wasteland);
  if(hasSignature){
    let key=layouts.next;
    if(signature!==undefined||deposits.size){
      const shapes=[...deposits.keys()].map(id=>{
        if(!ctx.land(id))fail('资源表仍含海区 · #'+id);
        return id+':'+studioMapProvinceShape(ctx.after.points(id));
      });
      key+='|'+shapes.join(',');
    }
    txt(main,'depositsMapKey',key);
    mainChanged=true;
  }
  if(mainChanged)write('',main);
  if(files.has(tag+'_OWNER_RECOVERY.json')){
    const manifest=globalPresetData.gameJSON(await read(base+'_OWNER_RECOVERY.json'));
    if(manifest.tag!==tag||!layouts.accepted.has(manifest.targetLayout)||!manifest.donorSha256||!hasSignature)
      fail('归属恢复清单与本次地图迁移的来源不符');
    manifest.targetLayout=layouts.next;
    const folder=base.slice(0,-tag.length);
    for(const [name,expected] of Object.entries(manifest.donorSha256)){
      const path=folder+name,entry=files.get(name);
      if(!entry)fail('归属恢复清单缺少供体 '+name);
      const prior=studioGlobal.edits.get(path)?.bytes||await studioZip.read(studioGlobal.archive,entry);
      if(await globalDigest(prior)!==expected)fail('归属恢复清单与供体校验值不符 · '+name);
      const bytes=updates.get(path);
      if(bytes)manifest.donorSha256[name]=await globalDigest(bytes);
    }
    writeJson('_OWNER_RECOVERY.json',manifest);
  }
}

async function globalMapMigrateWater(before,after,ids,choices,updates) {
  if(!choices)fail('改为陆地或水域前，请先预检并确认受影响的剧本迁移');
  if(after.ids.some((id,index)=>id!==index||after.points(id).length<3))fail('地图省份编号或轮廓不完整');
  const report=[];
  const ctx=globalMapMigrationContext(before,after,ids,choices,report);
  const groups=globalMapScenarioGroups(after.source.root),root=after.source.root;
  const key=root.split('/').at(-1)+':'+after.ids.length, prior=studioMapStableGeometry(before);
  const history=await globalRead(root+'/data/studio-map-layout.json');
  const lineage=history?globalPresetData.gameJSON(history):null;
  const previous=lineage?.version===1&&lineage.map===root.split('/').at(-1)&&lineage.shape===prior&&
      lineage.provinces===after.ids.length&&Array.isArray(lineage.previous)?lineage.previous:[];
  const layouts={key,next:key+':shape-'+studioMapStableGeometry(after),
    accepted:new Set([prior,...previous].map(shape=>key+':shape-'+shape))};
  const index=studioGlobal.archive.entries.get(globalArchiveName(root+'/scenarios/Age_of_Civilizations'));
  if(index){
    const listed=globalMapText.decode(await studioZip.read(studioGlobal.archive,index)).split(';').map(tag=>tag.trim()).filter(Boolean);
    const available=new Set(groups.map(([tag])=>tag));
    if(listed.some(tag=>!available.has(tag)))fail('地图包缺少已登记的剧本 · '+listed.filter(tag=>!available.has(tag)).join('、'));
  }
  if(!groups.length)report.push('此资源包没有随包剧本');
  for(const [tag,files] of groups){
    report.push('剧本 '+tag);
    try {await globalMapMigrateScenario(tag,files,ctx,layouts,updates,globalRead);}
    catch(error) {throw Error('剧本 '+tag+' · '+error.message,{cause:error});}
  }
  choices.report=report;
}

async function globalMapGetPackedRows(bytes) {
  if(bytes[0]===0xac&&bytes[1]===0xed)
    return {rows:new Map(of(globalMapRecord(bytes,'Provinces_PackageData').root,'lProvincesData')
      .map((row,id)=>[id,row&&Wire.pack(row)])),gzip:false};
  const {gzip,parts}=globalMapReadPack(bytes);
  return {gzip,rows:parts};
}

async function globalMapWaterDifferences(path) {
  const old=await globalOriginal(path),after=await globalRead(path);
  if(!old||!after)fail('无法核对修改前后的省份文件 · '+path);
  if(/\/provinces\/\d+$/.test(path)){
    const type=bytes=>globalMapAttrs(globalMapRecord(bytes,'Province_GameData2').root).sea;
    return type(old)!==type(after)?[Number(path.split('/').at(-1))]:[];
  }
  const beforePack=await globalMapGetPackedRows(old),afterPack=await globalMapGetPackedRows(after),changed=[];
  if(beforePack.rows.size!==afterPack.rows.size)fail('省份数量有变化，请用完整地图及其剧本重新开启工作区 · '+path);
  const type=async(bytes,gzip)=>globalMapAttrs(globalMapRecord(gzip?await globalMapTransform(bytes,'gzip'):bytes,'Province_GameData2').root).sea;
  for(const [id,before] of beforePack.rows){
    const updated=afterPack.rows.get(id);
    if(!before||!updated)fail('缺少地图省份 · #'+id);
    if(!sameBytes(before,updated)&&await type(before,beforePack.gzip)!==await type(updated,afterPack.gzip))changed.push(id);
  }
  return changed;
}

async function globalMapValidateWaterExport(paths) {
  const affected=new Map();
  for(const path of paths){
    const ids=await globalMapWaterDifferences(path);
    if(!ids.length)continue;
    const root=path.split('/').slice(0,2).join('/');
    if(!affected.has(root))affected.set(root,new Set());
    for(const id of ids)affected.get(root).add(id);
  }
  for(const [root,ids] of affected){
    const maps=globalMapSources().filter(source=>source.root===root);
    const edited=maps.filter(source=>source.path&&paths.includes(source.path));
    const source=edited.length===1?edited[0]:maps.length===1?maps[0]:null;
    if(!source)fail('无法确定待导出陆海修改使用的地图 · '+root);
    const map=await globalMapOpen(source),shape=studioMapStableGeometry(map),tag=root.split('/').at(-1);
    const key=tag+':'+map.ids.length+':shape-',current=key+shape;
    const bytes=await globalRead(root+'/data/studio-map-layout.json');
    const lineage=bytes&&globalPresetData.gameJSON(bytes);
    if(lineage?.version!==1||lineage.map!==tag||lineage.provinces!==map.ids.length||lineage.shape!==shape||!Array.isArray(lineage.previous))
      fail('陆海修改尚未完成剧本迁移，请撤回早期草稿中的陆海修改，再用「预检剧本迁移」重新应用 · '+root);
    const invalid=id=>ids.has(id)&&map.attributes(id)?.sea;
    for(const [scenario,files] of globalMapScenarioGroups(root)){
      const base=root+'/scenarios/'+scenario+'/'+scenario;
      const main=globalMapRecord(await globalRead(base),'Scenario_GameData').root;
      const signature=globalMapHas(main,'depositsMapKey')?get(main,'depositsMapKey')?.s?.split('|')[0]:null;
      if(globalMapHas(main,'depositsMapKey')&&(!signature||
          signature!==current&&(!signature.startsWith(key)||!lineage.previous.includes(signature.slice(key.length)))))
        fail('剧本 '+scenario+' 的地图签名未迁移到当前地图');
      const rows=of(globalMapRecord(await globalRead(base+'_PD'),'Scenario_GameData_Province2').root,'lProvinceOwners');
      if(rows.length!==map.ids.length||[...ids].some(id=>invalid(id)&&val(rows[id],'value')!==0)||
          of(main,'lCivsCapitals').some(row=>invalid(val(row,'value'))))
        fail('剧本 '+scenario+' 的归属或首都仍指向新水域');
      for(const field of ['resourceDeposits','resourceEdits148','supplyHubs','fuelTanks234']){
        if(globalMapHas(main,field)&&get(main,field)&&[...mapEntries(get(main,field)).keys()].some(invalid))
          fail('剧本 '+scenario+' 的资源或补给设施仍指向新水域');
      }
      if(files.has(scenario+'_A')){
        const root=globalMapRecord(await globalRead(base+'_A'),'Scenario_GameData_Armies').root;
        if(of(root,'lArmies').some(row=>invalid(val(row,'iProvinceID'))))
          fail('剧本 '+scenario+' 的驻军仍指向新水域');
      }
      if(files.has(scenario+'_RAIL.json')){
        const rail=studioProvinceRail(await globalRead(base+'_RAIL.json'));
        if(rail.hubs?.some(row=>invalid(row.p))||rail.rails.some(row=>row.path.some(invalid)))
          fail('剧本 '+scenario+' 的铁路仍指向新水域');
      }
    }
  }
}

function globalMapWaterChoices(raw,kind,allowCivilization=false) {
  const rows=new Map();
  for(const entry of raw.trim().split(/[\s,，;；]+/).filter(Boolean)){
    const result=/^#?(\d+)[:：](#?-?\d+|@[^#@]+)$/.exec(entry);
    if(!result)fail(kind+'请按 原编号:目标编号 填写 · '+entry);
    const [,source,destination]=result,from=Number(source),civilization=destination.startsWith('@');
    const to=civilization?destination.slice(1):Number(destination.replace(/^#/,''));
    if(!Number.isSafeInteger(from)||rows.has(from)||
      (civilization?(!allowCivilization||!safePart(to)):!Number.isSafeInteger(to)))
      fail(kind+'包含重复省份或无效编号 · '+entry);
    rows.set(from,to);
  }
  return rows;
}

function globalMapWaterEditor(panel,model,ids,toSea,work) {
  panel.replaceChildren();
  const selected=ids.filter(id=>model.attributes(id).sea!==toSea);
  if(!selected.length){el('p',panel,'所选省份已经是该类型。');return;}
  const root=model.source.root,fields=new Map(),group=el('fieldset',panel);
  el('legend',group,'核对陆海迁移 · #'+selected.join('、#'));
  el('p',group,toSea?'为各剧本填写陆地目的地，用于迁移已有归属关联、驻军、资源或设施。例 11:2028。':
    '为各剧本填写归属来源省份、@文明标签，或填 -1 设为中立。例 3809:1、3809:@GER 或 3809:-1。');
  for(const [tag] of globalMapScenarioGroups(root))fields.set(tag,globalCivField(group,tag+' · 省份迁移'));
  const ports=globalCivField(group,'替代港口 · 原省:新港');
  const waters=globalCivField(group,'替代海域 · 原海区:新海区');
  const close=el('input',el('label',group,'确认关闭失去通航条件且无需迁移的地图港口'));
  close.type='checkbox';
  const cut=el('input',el('label',group,'确认拆分无法接通的铁路线并保留陆地段'));
  cut.type='checkbox';
  const result=el('pre',group);
  result.style.whiteSpace='pre-wrap';
  const prepare=preview=>({
    destinations:new Map([...fields].map(([tag,input])=>[tag,globalMapWaterChoices(input.value,tag+' ',!toSea)])),
    ports:globalMapWaterChoices(ports.value,'替代港口'),
    waters:globalMapWaterChoices(waters.value,'替代海域'),
    closePorts:close.checked,cutRails:cut.checked,preview,
  });
  const save=btn(group,'确认并保存陆海迁移',work(async()=>{
    await model.commit(globalMapPlanWater(model,selected,toSea),{water:prepare(false)});
    panel.replaceChildren();
  }));
  save.disabled=true;
  group.addEventListener('input',()=>{save.disabled=true;result.textContent='请重新预检修改后的方案。';});
  btn(group,'预检剧本迁移',async()=>{
    save.disabled=true;
    const snapshot=[...group.querySelectorAll('input')].map(input=>[input.value,input.checked]);
    try{
      const report=await model.commit(globalMapPlanWater(model,selected,toSea),{water:prepare(true)});
      if(!Array.isArray(report))fail('地图已经变更，请重新选择省份');
      if([...group.querySelectorAll('input')].some((input,i)=>input.value!==snapshot[i][0]||input.checked!==snapshot[i][1]))return;
      result.textContent=report.join('\n')+'\n预检通过，可以保存。';
      save.disabled=false;
    }catch(error){result.textContent=error.message;}
  });
  btn(group,'取消本次陆海迁移',()=>panel.replaceChildren());
}
