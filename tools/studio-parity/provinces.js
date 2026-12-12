const studioProvinceCoreTypes=[['CoreArea','核心地区'],['Colony','殖民地'],['Occupy','占领区']];
const studioProvinceResources=['钢铁','石油','橡胶','铝','钨','铬'];
const studioProvinceResourceMax=100000;
const studioProvinceBuffEffects=[['iPopulation','人口'],['iEconomy','经济'],['iProduction','生产'],['iHappiness','幸福'],['iGrowthRate','增长']];
const studioProvinceBuffRules=[['0','沿用原规则'],['1','跟随地块'],['2','仅指定国家']];
const studioProvinceBuffModes=[['0','沿用原规则'],['1','跟随地块'],['2','易主永久移除'],['3','仅原拥有者生效']];
const studioProvinceMainHubMax=1;
const studioProvinceStatsFields=new Map([
    ['economy',['经济',100000,true]],['population',['全省总人口',100000000,true]],
    ['populationScale',['省份出生人口倍率（%）',100000,false]],
    ['development',['发展度',100,false]],['happiness',['快乐度（%）',100,true]],
    ['fort',['要塞等级',20,true]],['port',['港口等级',20,true]],
    ['farm',['农场等级',20,true]],['workshop',['工坊等级',20,true]]
]);

function studioProvinceWorld(){
    const main=studioGraph('').root;
    return {main,tags:of(main,'lCivsTags').map(tag=>tag.s),capitals:of(main,'lCivsCapitals').map(cap=>val(cap,'value')),
        owners:of(studioGraph('_PD').root,'lProvinceOwners').map(owner=>val(owner,'value'))};
}

function studioProvinceIds(text,size,empty=false){
    const ids=[...new Set(decodeSeq(text))];
    if(!empty&&!ids.length)fail('请选择省份');
    for(const id of ids)if(id<0||id>=size)fail('省份编号超出当前地图范围 · '+id);
    return ids;
}

function studioProvinceLand(ids){
    const sea=ids.find(id=>geometry.get(id)?.sea===true);
    if(sea!==undefined)fail('海区不能用于此项编辑 · #'+sea);
    return ids;
}

function studioProvinceList(root,key){
    return hasField(root,key)&&get(root,key)?of(root,key):[];
}

function studioProvinceSetList(graph,root,key,rows){
    if(get(root,key))replace(root,key,rows);
    else set(root,key,arr({g:graph,reference:templates},rows));
}

function studioProvinceType(graph,type){
    const descriptor=graph.descs.get(P+type)||batchSchema.descs.get(P+type)||templates.descs.get(P+type);
    if(!descriptor)fail('缺少原版类型 · '+type);
    return Wire.instantiate(descriptor);
}

function studioProvinceMap(graph){
    const descriptor=graph.descs.get('java.util.HashMap')||batchSchema.descs.get('java.util.HashMap')||
        templates.descs.get('java.util.HashMap');
    if(!descriptor)fail('缺少原版映射类型');
    const map=Wire.instantiate(descriptor),part=map.parts.at(-1),block=new Uint8Array(8);
    new DataView(block.buffer).setInt32(0,16);
    set(map,'loadFactor',encodeNum('F',.75));
    int(map,'threshold',12);
    part.ann=[{t:119,b:block}];
    return map;
}

function studioProvinceMapEdit(graph,key){
    const root=graph.root;
    if(!hasField(root,key))fail('该旧版主档缺少 '+key+'；请先用当前游戏保存一次剧本');
    const prior=get(root,key);
    const map=prior||studioProvinceMap(graph);
    return {rows:mapEntries(map),finish(rows){
        setEntries(map,rows);
        if(!prior)set(root,key,map);
    }};
}

function studioProvinceWasteland(ids,mode){
    const graph=studioGraph('_W'),field='lWastelandProvincesIDs';
    const current=of(graph.root,field),rows=new Map(current.map(item=>[val(item,'value'),item]));
    let changed=false;
    for(const id of ids){
        const next=mode==='toggle'?!rows.has(id):mode==='set';
        if(next===rows.has(id))continue;
        changed=true;
        if(next)rows.set(id,boxed(id));
        else rows.delete(id);
    }
    if(!changed)return new Map();
    replace(graph.root,field,[...rows.values()]);
    return new Map([['_W',Wire.pack(graph.root)]]);
}

function studioProvinceOwnership(ids,mode,country){
    const world=studioProvinceWorld();
    if(studioDoc('_W')){
        const wasteland=new Set(of(studioGraph('_W').root,'lWastelandProvincesIDs').map(item=>val(item,'value')));
        const blocked=ids.find(id=>wasteland.has(id)&&mode!=='clear'&&country!==0&&world.owners[id]!==country);
        if(blocked!==undefined)fail('请先开放荒地省份 #'+blocked);
    }
    if(mode==='toggle')return studioProvinceToggleOwner(ids,country,world);
    return studioProvinceOwnerPlan(ids,mode==='clear'?0:country);
}

function studioProvinceOwnerPlan(ids,country){
    const plan=previewBatch(ids,'owner',country,0,1);
    return new Map(plan.edits.map(row=>[row.doc.name===row.doc.scenario?'':'_PD',row.after]));
}

function studioProvinceToggleOwner(ids,country,world){
    if(!country)return studioProvinceOwnerPlan(ids,0);
    const chosen=ids.filter(id=>world.owners[id]===country);
    const other=ids.filter(id=>world.owners[id]!==country);
    if(!chosen.length||!other.length)return studioProvinceOwnerPlan(ids,chosen.length?0:country);
    const assign=studioProvinceOwnerPlan(other,country);
    const remove=studioProvinceOwnerPlan(chosen,0);
    const graph=Wire.parse(assign.get('_PD')),owners=of(graph.root,'lProvinceOwners');
    const neutral=of(Wire.parse(remove.get('_PD')).root,'lProvinceOwners');
    for(const id of chosen)owners[id]=neutral[id];
    replace(graph.root,'lProvinceOwners',owners);
    assign.set('_PD',Wire.pack(graph.root));
    return assign;
}

function studioProvinceArmies(ids,mode,country,amount,world){
    const graph=studioGraph('_A'),root=graph.root,rows=of(root,'lArmies');
    const eligible=new Map(ids.map(id=>[id,country===-1?world.owners[id]:country]));
    const existing=new Map();
    for(const row of rows){
        const id=val(row,'iProvinceID'),civ=val(row,'iCivID');
        if(eligible.get(id)!==civ)continue;
        if(!existing.has(id))existing.set(id,[]);
        existing.get(id).push(row);
    }
    const changed=new Map();
    for(const [id,civ] of eligible){
        const matches=existing.get(id)||[];
        const prior=matches.reduce((sum,row)=>sum+val(row,'iArmy'),0);
        const next=mode==='clear'?0:mode==='add'?prior+amount:mode==='subtract'?Math.max(0,prior-amount):amount;
        if(next>2147483647)fail('驻军数量超过整数范围 · #'+id);
        if(next===prior&&(next||matches.length===0))continue;
        let row=null;
        if(next){
            row=matches[0]||studioProvinceType(graph,'Scenario_GameData_Army');
            int(row,'iArmy',next);int(row,'iProvinceID',id);int(row,'iCivID',civ);
        }
        changed.set(id,row);
    }
    if(!changed.size)return new Map();
    const output=[];
    for(const row of rows){
        const id=val(row,'iProvinceID'),civ=val(row,'iCivID');
        if(changed.has(id)&&eligible.get(id)===civ){
            if(changed.get(id)===row){output.push(row);changed.set(id,null);}
        }else output.push(row);
    }
    for(const row of changed.values())if(row)output.push(row);
    replace(root,'lArmies',output);
    return new Map([['_A',Wire.pack(root)]]);
}

// 开局时旧版历史表按省覆盖核心集合。人口权重仍从 _C 读取，不能用其中一张表重建另一张。
function studioProvinceHistory(){
    if(!studioDoc('_Zetvl'))return {rows:[]};
    const graph=studioGraph('_Zetvl');
    return {graph,rows:of(graph.root,'provinceCores')};
}

function studioProvinceHistoryEdit(history,id,country,type){
    if(id>=history.rows.length)return false;
    const row=history.rows[id],civs=of(row,'lCivs'),types=of(row,'lCoreType'),since=of(row,'lSinceTurnID');
    const index=civs.findIndex(node=>val(node,'value')===country);
    if(index<0&&!type)return false;
    if(civs.length!==types.length||civs.length!==since.length)
        fail('核心历史并列记录数量不一致 · #'+id);
    if(type){
        if(index>=0&&types[index]?.name?.s===type)return false;
        const kind=history.graph.enums.get(P+'Province_CoreType#'+type)||studioProvinceCoreEnum(history.graph,type);
        if(index<0){
            civs.push(boxed(country));types.push(kind);since.push(boxed(1));
        }else types[index]=kind;
    }else{
        civs.splice(index,1);types.splice(index,1);since.splice(index,1);
    }
    replace(row,'lCivs',civs);
    replace(row,'lCoreType',types);
    replace(row,'lSinceTurnID',since);
    int(row,'iCivsSize',civs.length);
    int(row,'iCoreTypeSize',types.length);
    return true;
}

function studioProvinceCores(ids,mode,country,type,percent){
    const graph=studioGraph('_C'),root=graph.root,rows=of(root,'lProvinces');
    const byId=new Map(rows.map(row=>[val(row,'iProvinceID'),row]));
    const ratio=Math.fround(percent/100);
    const kind=type&&((graph.enums.get(P+'Province_CoreType#'+type)||batchSchema.enums.get(P+'Province_CoreType#'+type))||
        studioProvinceCoreEnum(graph,type));
    const history=studioProvinceHistory();
    let changed=false,historyChanged=false;
    for(const id of ids){
        historyChanged=studioProvinceHistoryEdit(history,id,country,mode==='remove'?null:type)||historyChanged;
        let province=byId.get(id);
        const records=province?of(province,'lCores'):[];
        const matches=records.filter(row=>val(row,'iCivID')===country);
        if(mode==='remove'){
            if(!matches.length)continue;
            replace(province,'lCores',records.filter(row=>!matches.includes(row)));
            changed=true;
            continue;
        }
        if(!province){
            province=studioProvinceType(graph,'Province_Cores_Provinces_GameData');
            int(province,'iProvinceID',id);
            set(province,'lCores',arr({g:graph,reference:batchSchema}));
            rows.push(province);
        }
        if(!matches.length){
            const core=studioProvinceType(graph,'Province_Cores_Civs_GameData');
            int(core,'iCivID',country);
            records.push(core);
            matches.push(core);
            replace(province,'lCores',records);
        }
        for(const core of matches){
            if(get(core,'Type')?.name?.s===type&&primitive(get(core,'fPercPop'),'F')===ratio)continue;
            set(core,'Type',kind);
            set(core,'fPercPop',encodeNum('F',ratio));
            changed=true;
        }
    }
    const writes=new Map();
    if(changed){
        replace(root,'lProvinces',rows);
        writes.set('_C',Wire.pack(root));
    }
    if(historyChanged)writes.set('_Zetvl',Wire.pack(history.graph.root));
    return writes;
}

function studioProvinceCoreEnum(graph,type){
    if(!studioProvinceCoreTypes.some(([name])=>name===type))fail('无效的核心类型');
    const name=P+'Province_CoreType',base=batchSchema.enums.get(name+'#CoreArea');
    return {t:126,d:graph.descs.get(name)||base.d,name:str(type)};
}

function studioProvinceBatchCores(mode,country,type,percent){
    const world=studioProvinceWorld();
    const rows=of(studioGraph('_C').root,'lProvinces');
    const history=studioProvinceHistory(),hasCore=new Set();
    for(const row of rows){
        const id=val(row,'iProvinceID');
        if(mode==='add-all'&&id<history.rows.length)continue;
        if(of(row,'lCores').some(core=>val(core,'iCivID')===country))hasCore.add(id);
    }
    history.rows.forEach((row,id)=>{
        if(of(row,'lCivs').some(node=>val(node,'value')===country))hasCore.add(id);
    });
    if(mode==='add-all'){
        const ids=[];
        for(let id=0;id<world.owners.length;id++){
            if(world.owners[id]===country&&geometry.get(id)?.sea!==true&&!hasCore.has(id))ids.push(id);
        }
        return {count:ids.length,writes:ids.length?studioProvinceCores(ids,'set',country,type,percent):new Map()};
    }
    if(mode==='clear-lost'){
        const ids=[...hasCore].filter(id=>world.owners[id]!==country);
        return {count:ids.length,writes:ids.length?studioProvinceCores(ids,'remove',country,null,0):new Map()};
    }
    fail('未知的批量核心操作');
}

function studioProvinceOpening(neutral,capital,colonization){
    const graph=studioGraph(''),root=graph.root;
    let changed=false;
    for(const [key,value] of [['iNeutralArmy',neutral],['iStartingArmyInCapitals',capital],
        ['COLONIZATION',colonization]]){
        if(value===undefined||val(root,key)===Number(value))continue;
        set(root,key,encodeNum(typeof value==='boolean'?'Z':'I',value));
        changed=true;
    }
    return changed?new Map([['',Wire.pack(root)]]):new Map();
}

function studioProvinceResourceEdit(ids,resource,amount,mode){
    if(mode!=='clear'&&(!Number.isInteger(amount)||amount<0||amount>studioProvinceResourceMax)){
        fail('省份资源数量须为 0 至 '+studioProvinceResourceMax+' 的整数');
    }
    const graph=studioGraph(''),root=graph.root;
    if(!get(root,'depositsMapKey')?.s)fail(projectScope?.derivation?.scenario?.template
      ?'请先关联此项目的版图资源，以核对地图和省份编号。':'主档没有地图资源签名，请先用当前游戏保存');
    const change=studioProvinceMapEdit(graph,'resourceEdits148');
    const override=mode==='clear'?0:-amount-1;
    let changed=false;
    for(const id of ids){
        const old=change.rows.get(id),row=old?arrayValues(old):[];
        if((row[resource]||0)===override)continue;
        while(row.length<studioProvinceResources.length)row.push(0);
        row[resource]=override;
        if(row.some(value=>value!==0))change.rows.set(id,makeArray('[I',row));
        else change.rows.delete(id);
        changed=true;
    }
    if(!changed)return new Map();
    change.finish(change.rows);
    return new Map([['',Wire.pack(root)]]);
}

function studioProvinceStatsDocument(size){
    const document=studioDoc('_PROVINCES.json');
    if(!document)return {version:1,provinces:{}};
    const value=JSON.parse(studioDecoder.decode(document.bytes));
    const object=item=>item!==null&&typeof item==='object'&&!Array.isArray(item);
    if(!object(value)||value.version!==1||Object.keys(value).length!==2||!object(value.provinces)){
        fail('省份开局值版本或格式无效');
    }
    for(const [id,row] of Object.entries(value.provinces)){
        if(!/^(0|[1-9][0-9]*)$/.test(id)||Number(id)>=size||!object(row))fail('无效的省份开局记录 · #'+id);
        for(const [field,amount] of Object.entries(row)){
            const property=studioProvinceStatsFields.get(field);
            if(!property||typeof amount!=='number')fail('无效的省份开局属性 · '+field);
            num(amount,0,property[1],property[2]);
        }
    }
    return value;
}

function studioProvinceStatsEdit(ids,field,amount,mode,size){
    const model=studioProvinceStatsDocument(size);
    const property=studioProvinceStatsFields.get(field);
    if(!property)fail('未知的省份开局属性');
    if(mode!=='clear')num(amount,0,property[1],property[2]);
    let changed=false;
    for(const id of ids){
        if(!Number.isInteger(id)||id<0||id>=size)fail('无效的省份编号 · #'+id);
        const row=model.provinces[id];
        if(mode==='clear'){
            if(!row||!Object.hasOwn(row,field))continue;
            delete row[field];
            if(!Object.keys(row).length)delete model.provinces[id];
        }else {
            if(row&&row[field]===amount)continue;
            (row||(model.provinces[id]={}))[field]=amount;
        }
        changed=true;
    }
    return changed?new Map([['_PROVINCES.json',studioEncoder.encode(JSON.stringify(model,null,2)+'\n')]]):new Map();
}

function studioProvinceRail(bytes){
    const rail=globalPresetData.gameJSON(bytes);
    if(!rail||!Array.isArray(rail.rails)||(rail.hubs!==undefined&&!Array.isArray(rail.hubs))||
        (rail.hubs||[]).some(row=>!row||!Number.isInteger(row.p)||!Number.isInteger(row.l)||row.l<1||row.l>5))
        fail('铁路或补给中心数据格式不符');
    return rail;
}

function studioProvinceHubLevels(world,rows,rail){
    const capitals=new Set(world.capitals.filter((id,i)=>id>=0&&world.owners[id]===i+1));
    const built=new Map([...rows].flatMap(([id,value])=>{
        const coords=arrayValues(value);
        if(coords.length!==4||coords[0]>studioProvinceMainHubMax||geometry.get(id)?.sea===true||world.owners[id]<=0)return [];
        if(geometry.has(id)&&studioProvinceShape(id).some((value,i)=>value!==coords[i+2]))return [];
        return [[id,coords]];
    }));
    const railLevels=new Map((rail?.hubs||[]).map(row=>[row.p,row.l]));
    const level=id=>Math.max(capitals.has(id)?1:0,railLevels.size?railLevels.get(id)||0:built.get(id)?.[0]||0);
    return {capitals,level,range:id=>{
        const main=built.get(id);
        return level(id)?main&&(main[0]>0||capitals.has(id))?Math.max(1,Math.min(3,main[1])):1:0;
    }};
}

function studioProvinceHubEdit(ids,level,range){
    const graph=studioGraph(''),root=graph.root;
    if(!get(root,'depositsMapKey')?.s)fail(projectScope?.derivation?.scenario?.template
      ?'请先关联此项目的版图资源，以核对地图和省份编号。':'主档没有地图签名，请先用当前游戏保存');
    const change=studioProvinceMapEdit(graph,'supplyHubs');
    const world=studioProvinceWorld(),doc=studioDoc('_RAIL.json');
    const rail=doc?studioProvinceRail(doc.bytes):level>studioProvinceMainHubMax?{version:1,hubs:[],rails:[]}:null;
    const {capitals}=studioProvinceHubLevels(world,change.rows,rail);
    const selected=new Set(ids),hadRailHubs=!!rail?.hubs?.length;
    const wastes=new Set(studioDoc('_W')?of(studioGraph('_W').root,'lWastelandProvincesIDs').map(row=>val(row,'value')):[]);
    const hubs=(rail?.hubs||[]).filter(row=>!selected.has(row.p));
    let changed=false,railChanged=false;
    if(rail&&!hadRailHubs&&ids.some(id=>level>0||capitals.has(id))){
        for(const [id,value] of change.rows){
            const [prior]=arrayValues(value);
            if(!selected.has(id)&&prior>0&&prior<=studioProvinceMainHubMax&&world.owners[id]>0&&
                !wastes.has(id)&&geometry.get(id)?.sea!==true)
                hubs.push({p:id,l:prior});
        }
    }
    for(const id of ids){
        const current=change.rows.get(id),old=current?arrayValues(current):[];
        const minimum=capitals.has(id)?1:0,next=Math.max(minimum,level);
        const radius=!level&&minimum?Math.max(1,Math.min(3,old[1]||1)):range;
        if(!next){
            changed=change.rows.delete(id)||changed;
            continue;
        }
        if(wastes.has(id)||world.owners[id]<=0||geometry.get(id)?.sea===true)
            fail('补给中心必须位于有主的可用陆省 · #'+id);
        const shape=geometry.has(id)?studioProvinceShape(id):old.length===4?old.slice(2,4):studioProvinceShape(id);
        // ScenarioChanges validates the main-file level against the building limit before restoring its range.
        const mainLevel=Math.min(next,studioProvinceMainHubMax);
        if(old.length!==4||old[0]!==mainLevel||old[1]!==radius||old[2]!==shape[0]||old[3]!==shape[1]){
            change.rows.set(id,makeArray('[I',[mainLevel,radius,...shape]));
            changed=true;
        }
        if(rail)hubs.push({...rail.hubs?.findLast(row=>row.p===id),p:id,l:next});
    }
    if(rail&&hadRailHubs&&!hubs.length&&[...change.rows].some(([id,arr])=>
        !capitals.has(id)&&arrayValues(arr)[0]===studioProvinceMainHubMax)){
        const anchor=capitals.values().next().value;
        if(anchor===undefined)fail('拆除最后一个铁路枢纽会使主档旧枢纽重新启用，请先检查主档的补给配置');
        hubs.push({p:anchor,l:1});
    }
    if(rail){
        const before=rail.hubs||[],order=new Map(before.map((row,index)=>[row.p,index]));
        hubs.sort((a,b)=>(order.get(a.p)??Infinity)-(order.get(b.p)??Infinity));
        railChanged=JSON.stringify(before)!==JSON.stringify(hubs);
    }
    const updates=new Map();
    if(changed){change.finish(change.rows);updates.set('',Wire.pack(root));}
    if(railChanged)updates.set('_RAIL.json',studioEncoder.encode(JSON.stringify({...rail,hubs},null,2)+'\n'));
    return updates;
}

function studioProvinceShape(id){
    const outline=geometry.get(id);
    if(!outline)fail('新增补给中心需要当前地图的省份轮廓 · #'+id);
    const hash=BigInt('0x'+edgeHash([...outline.points,outline.points.at(-1)]));
    return [Number(BigInt.asIntN(32,hash>>32n)),Number(BigInt.asIntN(32,hash))];
}

function studioProvinceBuffGraph(){
    if(studioDoc('_PB'))return studioGraph('_PB');
    const listType={k:'L',sig:str('Ljava/util/List;')};
    const descriptor={t:114,name:P+'ProvinceBuffs_GameData',uid:new Uint8Array(8),flags:2,
        fields:['lBuffs','lRuntime'].map(name=>({...listType,name})),ann:[],sup:null};
    const root=Wire.instantiate(descriptor),graph={root,descs:new Map(),enums:new Map()};
    for(const key of ['lBuffs','lRuntime'])set(root,key,arr({g:graph,reference:templates}));
    return graph;
}

function studioProvinceBuffRow(graph,index,data,world){
    const rows=studioProvinceList(graph.root,'lBuffs');
    if(index!==-1&&(index<0||index>=rows.length))fail('省份效果列表已变化，请重新选择');
    if(!data)rows.splice(index,1);
    else {
        const original=index===-1?null:rows[index];
        const row=original||fresh('ProvinceBuff_GameData');
        const previous=studioProvinceList(row,'lProvinces').map(item=>val(item,'value'));
        const authored=studioProvinceList(row,'lAuthoredOwner').map(item=>val(item,'value'));
        const history=new Map(previous.map((id,position)=>[id,authored[position]??world.owners[id]]));
        const ids=data.ids||previous;
        if(data.ids){
            const counts=new Map();
            for(const other of rows){
                if(other===original)continue;
                for(const id of new Set(studioProvinceList(other,'lProvinces').map(item=>val(item,'value')))){
                    counts.set(id,(counts.get(id)||0)+1);
                }
            }
            const full=ids.find(id=>!history.has(id)&&counts.get(id)>=2);
            if(full!==undefined)fail('一个省份最多设置 2 项效果 · #'+full);
            studioProvinceSetList(graph,row,'lProvinces',ids.map(boxed));
            studioProvinceSetList(graph,row,'lAuthoredOwner',ids.map(id=>boxed(history.get(id)??world.owners[id])));
        }
        for(const [key,value] of Object.entries(data.values)){
            if(!hasField(row,key))fail('该旧版效果缺少字段 · '+key);
            if(typeof value==='string')txt(row,key,value);
            else set(row,key,encodeNum(typeof value==='boolean'?'Z':'I',value));
        }
        if(data.countries){
            const tags=data.countries.map(id=>world.tags[id-1]);
            studioProvinceSetList(graph,row,'lOwnerCivIDs',data.countries.map(boxed));
            studioProvinceSetList(graph,row,'lStrictOwnerTags',tags.map(tag=>str(studioProvinceMainTag(tag))));
            int(row,'iCivID',data.countries[0]??-1);
            txt(row,'sCivTag',tags[0]??'');
        }
        if((data.ids||'systemOwnershipMode' in data.values)&&hasField(row,'systemOwnerTags')){
            const mode=optionalField(row,'systemOwnershipMode');
            const anchor=get(row,'systemOwnerTags')||studioProvinceMap(graph);
            const old=mapEntries(anchor),bound=new Map();
            for(const id of ids){
                const tag=studioProvinceMainTag(world.tags[(history.get(id)??world.owners[id])-1]||'');
                if(mode>=2)bound.set(id,old.get(id)||str(tag));
            }
            setEntries(anchor,bound);
            set(row,'systemOwnerTags',anchor);
        }
        if(!original)rows.push(row);
    }
    studioProvinceSetList(graph,graph.root,'lBuffs',rows);
    return new Map([['_PB',Wire.pack(graph.root)]]);
}

function studioProvinceMainTag(tag){
    const trimmed=tag.trim(),split=trimmed.indexOf('_');
    return split>0?trimmed.slice(0,split):trimmed;
}

function studioProvinceCountryChoices(world,first=[]){
    return [...first,...world.tags.map((tag,i)=>[String(i+1),typeof studioCountryDisplay==='function'
        ?studioCountryDisplay(tag,i+1):(countryNames[countryAlias(tag)]||tag)+' · '+tag+' #'+(i+1)])];
}

function studioProvinceSelection(panel,world,capitalMarkers=false,atlas=false){
    const field=input(panel,'省份编号（逗号分隔）','',null,'text');
    const bar=el('div',panel);bar.className='row';
    const visible=()=>{
        if(geometry.size)return [...geometry.values()].filter(shape=>
            shape.sea!==true&&shape.id>=0&&shape.id<world.owners.length).map(shape=>shape.id);
        const land=new Set(world.owners.flatMap((owner,id)=>owner>0?[id]:[]));
        if(studioDoc('_W')){
            for(const row of of(studioGraph('_W').root,'lWastelandProvincesIDs'))land.add(val(row,'value'));
        }
        return [...land];
    };
    function fill(ids){
        field.value=[...ids].sort((a,b)=>a-b).join(', ');
        field.dispatchEvent(new Event('change'));
    }
    const read=(empty=false)=>studioProvinceIds(field.value,world.owners.length,empty);
    const pick=btn(bar,'地图点选 / 涂选',async()=>{
        if(pick.disabled)return;
        pick.disabled=true;
        try {
            const notices=[];
            if(atlas)await atlasRestoreGeometry((done,total)=>{note.textContent='正在读取版图 · '+done+' / '+total;},
                message=>notices.push(message)).catch(error=>notices.push(error.message));
            if(!field.isConnected)return;
            const current=atlas?studioProvinceWorld():world;
            const capitals=capitalMarkers?new Set(current.capitals.filter(id=>id>=0)):null;
            const palette=atlas?await atlasCurrentColors(current.tags).catch(error=>({notice:'游戏配色未能读取 · '+error.message})):null;
            if(!field.isConnected)return;
            showMap(field,true,atlas?{capitals,owners:current.owners,
                atlas:{tags:current.tags,wasteland:studioProvinceClosed(),colors:palette.colors,notices:[...notices,palette.notice]}}:{capitals});
            show();
        } catch(error){note.textContent=error.message;}
        finally{pick.disabled=false;}
    });
    async function useVisible(select){
        try{
            if(atlas)await atlasRestoreGeometry((done,total)=>{note.textContent='正在读取版图 · '+done+' / '+total;});
            if(field.isConnected)fill(select(visible()));
        }catch(error){note.textContent=error.message;}
    }
    btn(bar,'全选已知陆地',()=>useVisible(ids=>ids));
    btn(bar,'反选',()=>useVisible(ids=>{const old=new Set(read(true));return ids.filter(id=>!old.has(id));}));
    btn(bar,'清除选择',()=>fill([]));
    const note=el('small',panel);
    function show(){
        const ids=read(true);
        const captions=ids.slice(0,10).map(id=>{
            const name=projectHost.provinceName(id);
            return (name?name+' ':'')+'#'+id+(capitalMarkers&&world.capitals.includes(id)?' ★':'');
        });
        note.textContent=ids.length?'已选 '+ids.length+' 省 · '+captions.join('、')+(ids.length>10?'…':''):
            '可用实际省号直接选择；全选中立陆地需要对应版图的轮廓。';
    }
    field.addEventListener('change',()=>{try{show();}catch(error){note.textContent=error.message;}});
    show();
    return {field,read,fill,refresh:show};
}

function studioProvinceClosed(){
    return new Set(studioDoc('_W')?of(studioGraph('_W').root,'lWastelandProvincesIDs').map(row=>val(row,'value')):[]);
}

function studioProvinceResourceAmounts(root,slot){
    const field=key=>hasField(root,key)&&get(root,key)?mapEntries(get(root,key)):new Map();
    const deposits=field('resourceDeposits'),overrides=field('resourceEdits148');
    return id=>{
        const base=deposits.has(id)?arrayValues(deposits.get(id))[slot]||0:0;
        const override=overrides.has(id)?arrayValues(overrides.get(id))[slot]||0:0;
        return {base,override,value:override<0?-override-1:override||base};
    };
}

function studioProvinceResourceIssues(original){
    const doc=studioDoc('');
    const bytes=original?doc?.original:doc?.bytes;
    if(!bytes)return [];
    const rows=(source,key)=>{
        const map=source&&hasField(source,key)?get(source,key):null;
        return map?mapEntries(map):new Map();
    };
    const root=Wire.parse(bytes).root;
    const baseline=!original&&doc.original&&doc.original!==bytes?Wire.parse(doc.original).root:null;
    const issues=[];
    for(const key of ['resourceDeposits','resourceEdits148']){
        const prior=rows(baseline,key);
        for(const [id,record] of rows(root,key)){
            const old=prior.has(id)?arrayValues(prior.get(id)):[];
            for(const [slot,stored] of arrayValues(record).entries()){
                const amount=key==='resourceEdits148'&&stored<0?-stored-1:stored;
                if(amount>=0&&amount<=studioProvinceResourceMax)continue;
                issues.push({severity:original||bytes===doc.original||old[slot]===stored?'warning':'error',
                    code:'province-resource-amount',where:'events',section:'省份与地图',
                    message:'#'+id+' · '+(studioProvinceResources[slot]||'资源 '+(slot+1))+' '+amount+
                        ' 超出游戏范围 0 至 '+studioProvinceResourceMax,
                    key:JSON.stringify(['province-resource-amount',key,id,slot,amount])});
            }
        }
    }
    return issues;
}

function studioProvinceBatchRows(world,ids,change){
    const capitals=new Set(world.capitals),wastes=studioProvinceClosed();
    const country=id=>world.tags[id-1]||'中立';
    const resource=change.mode==='resources'?studioProvinceResourceAmounts(world.main,change.slot):null;
    return ids.map(id=>{
        const owner=world.owners[id],outline=geometry.get(id);
        const problems=[],notes=[];
        if(outline?.sea===true)problems.push('海区');
        if(!outline)notes.push('缺少轮廓');
        if(capitals.has(id))notes.push('首都');
        if(wastes.has(id))notes.push('荒地');
        if(resource){
            const {base,value,override}=resource(id),after=change.action==='clear'?base:change.quantity;
            if(change.action==='set'&&wastes.has(id))problems.push('请先开放荒地');
            if(change.action==='set'&&owner===0)problems.push('请先分配归属');
            return {id,before:value,after,problems,notes,changed:change.action==='clear'?override!==0:override!==-after-1};
        }
        const next=change.action==='clear'||change.action==='toggle'&&change.country===owner?0:change.country;
        if(next!==owner&&capitals.has(id))problems.push('请先迁都');
        if(next!==owner&&next>0&&wastes.has(id))problems.push('请先开放荒地');
        return {id,before:country(owner),after:country(next),problems,notes,changed:next!==owner};
    });
}

function studioProvinceShowBatch(panel,rows){
    const title=el('p',panel);
    title.textContent='已选 '+rows.length+' 省 · 实际变更 '+rows.filter(row=>row.changed&&!row.problems.length).length+
        ' 省 · '+rows.filter(row=>row.problems.length).length+' 省有冲突';
    const unknown=rows.filter(row=>row.notes.includes('缺少轮廓')).length;
    if(unknown)el('small',panel,unknown+' 省缺少地图轮廓。关联同版地图可核对这些省份的陆海属性。');
    const region=el('div',panel);region.className='studio-atlas-results';
    const table=el('table',region),head=el('tr',el('thead',table)),body=el('tbody',table);
    for(const title of ['省份','修改前','修改后','核对提示'])el('th',head,title);
    const pageSize=30;
    let page=0;
    const paging=rows.length>pageSize?el('div',panel):null;
    const previous=paging&&btn(paging,'上一页',()=>{page--;show();});
    const index=paging&&el('small',paging);
    const next=paging&&btn(paging,'下一页',()=>{page++;show();});
    function show(){
        body.replaceChildren();region.scrollTop=0;
        for(const row of rows.slice(page*pageSize,(page+1)*pageSize)){
            const tr=el('tr',body);
            if(row.problems.length)tr.dataset.conflict='';
            const name=projectHost.provinceName(row.id);
            for(const value of [(name?name+' ':'')+'#'+row.id,row.before,row.after,
                [...row.notes,...row.problems].join(' · ')||'—'])el('td',tr,String(value));
        }
        if(paging){
            const pages=Math.ceil(rows.length/pageSize);
            previous.disabled=page===0;next.disabled=page+1===pages;
            index.textContent=' 第 '+(page+1)+' / '+pages+' 页 ';
        }
    }
    show();
}

function studioProvinceRegions(panel,selection){
    const details=el('details',panel);
    el('summary',details,'按地理区域选择');
    el('small',details,'从当前地图的轮廓包读取区域或洲编号；尚未载入时，可用实际省号。');
    const category=select(details,'分组方式',[['region','区域'],['continent','洲']]);
    const region=select(details,'区域或洲编号',[]);
    function refresh(){
        const chosen=region.value;
        const labels=new Map();
        for(const item of geometry.values()){
            const key=category.value,id=item[key];
            if(!Number.isInteger(id)||id<0||item.sea===true)continue;
            const count=labels.get(id)||0;
            labels.set(id,count+1);
        }
        region.replaceChildren();
        for(const id of [...labels.keys()].sort((a,b)=>a-b)){
            const option=el('option',region,(category.value==='region'?'区域 #':'洲 #')+id+' · '+labels.get(id)+' 省');
            option.value=String(id);
        }
        if(labels.has(Number(chosen)))region.value=chosen;
    }
    details.addEventListener('toggle',refresh);
    category.addEventListener('change',refresh);
    region.addEventListener('focus',refresh);
    btn(details,'选择该区域',()=>{
        refresh();
        if(region.value==='')fail('请载入包含区域编号的省份轮廓');
        selection.fill([...geometry.values()].filter(item=>
            item.sea!==true&&item[category.value]===Number(region.value)).map(item=>item.id));
    });
}

function studioProvinceCommit(writes,message){
    if(!writes.size){status('所选省份已经是目标值');return false;}
    if(!studioSaveMany(writes)){status('当前数据已经是目标值');return false;}
    status(message);
    return true;
}

function studioProvinceOpeningFields(panel,mode,world){
    const bar=el('div',panel);
    if(mode==='waste'){
        const enabled=input(bar,'允许殖民荒地','',null,'checkbox');
        enabled.checked=!!val(world.main,'COLONIZATION');
        btn(bar,'保存殖民设置',()=>studioProvinceCommit(studioProvinceOpening(undefined,undefined,enabled.checked),'已保存殖民设置'));
    }else {
        const neutral=input(bar,'所有中立省的默认驻军',val(world.main,'iNeutralArmy'),null,'number');
        const capital=input(bar,'首都默认驻军',val(world.main,'iStartingArmyInCapitals'),null,'number');
        btn(bar,'保存默认驻军',()=>studioProvinceCommit(
            studioProvinceOpening(num(neutral.value,0,2147483647),num(capital.value,0,2147483647),undefined),'已保存默认驻军'));
    }
}

function studioProvinceMapEditor(panel,world){
    const modes=[['waste','荒地与可用省份'],['owner','分配归属'],['army','开局驻军'],['core','核心与人口比例'],
        ['resources','资源产地'],['hubs','补给中心'],['stats','省份开局数值']];
    const atlas=typeof atlasProjectPanel==='function';
    let chosen,invalidate=()=>{};
    if(atlas)atlasProjectPanel(panel,()=>{chosen?.refresh();invalidate();});
    const operation=select(panel,'编辑类型',modes);
    operation.dataset.studioNav='1';
    if(atlas)operation.value='owner';
    chosen=studioProvinceSelection(panel,world,true,atlas);
    const hostDialog=panel.closest?.('dialog.studio-parity');
    if(hostDialog&&Number.isInteger(hostDialog.studioProvince)&&hostDialog.studioProvince>=0&&hostDialog.studioProvince<world.owners.length){
        const targetProvince=hostDialog.studioProvince;
        delete hostDialog.studioProvince;
        chosen.fill([targetProvince]);
    }
    studioProvinceRegions(panel,chosen);
    const detail=el('div',panel),tip=el('p',panel);
    const result=el('div',panel);result.setAttribute('aria-live','polite');
    chosen.field.addEventListener('input',()=>invalidate());
    chosen.field.addEventListener('change',()=>invalidate());
    detail.addEventListener('input',()=>invalidate());
    detail.addEventListener('change',()=>invalidate());
    const remember=()=>operation.value;
    function render(){
        const mode=remember();
        invalidate();invalidate=()=>{};
        detail.replaceChildren();tip.textContent='';result.replaceChildren();
        const current=studioProvinceWorld();
        if(mode==='waste')studioProvinceOpeningFields(detail,'waste',current);
        if(mode==='army')studioProvinceOpeningFields(detail,'army',current);
        const fileInfo={waste:['_W','荒地数据'],army:['_A','驻军数据'],core:['_C','核心数据']}[mode];
        if(fileInfo&&!studioDoc(fileInfo[0])){el('p',detail,'剧本缺少'+fileInfo[1]+'（'+fileInfo[0]+'），请打开包含该数据的完整剧本 ZIP。');return;}
        let apply,inspect,proposed;
        if(mode==='waste'){
            const action=select(detail,'荒地处理',[['set','设为荒地'],['clear','设为可用'],['toggle','切换当前状态']]);
            apply=ids=>studioProvinceWasteland(ids,action.value);
            inspect=ids=>{
                const closed=new Set(of(studioGraph('_W').root,'lWastelandProvincesIDs').map(row=>val(row,'value')));
                return ids.map(id=>'#'+id+' · '+(closed.has(id)?'荒地':'可用'));
            };
        }else if(mode==='owner'){
            const action=select(detail,'归属处理',[['set','设为该国'],['clear','改为中立'],['toggle','切换该国与中立']]);
            const country=select(detail,'归属国家',studioProvinceCountryChoices(current,[['0','中立 #0']]));
            if(typeof studioCountryFilter==='function')studioCountryFilter(country);
            el('small',detail,'★ 为首都；请先在国家页面迁都，再改其归属。地图可用拖动刷选和擦选。');
            apply=ids=>studioProvinceOwnership(ids,action.value,+country.value);
            proposed=()=>({mode,action:action.value,country:+country.value});
            inspect=ids=>ids.map(id=>'#'+id+' · '+(current.tags[current.owners[id]-1]||'中立')+
                (current.capitals.includes(id)?' ★ 首都':''));
        }else if(mode==='army'){
            const action=select(detail,'驻军模式',[['set','设置数量'],['add','增加'],['subtract','减少'],['clear','清除']]);
            const country=select(detail,'驻军国家',studioProvinceCountryChoices(current,[['-1','按省份所属国家'],['0','中立 #0']]));
            if(typeof studioCountryFilter==='function')studioCountryFilter(country);
            const amount=input(detail,'每省兵数',1000,null,'number');
            apply=ids=>studioProvinceArmies(ids,action.value,+country.value,
                action.value==='clear'?0:num(amount.value,0,2147483647),studioProvinceWorld());
            inspect=ids=>{
                const selected=new Set(ids);
                return of(studioGraph('_A').root,'lArmies').filter(row=>selected.has(val(row,'iProvinceID'))).map(row=>{
                    const civ=val(row,'iCivID');
                    return '#'+val(row,'iProvinceID')+' · '+(current.tags[civ-1]||'中立')+' · '+val(row,'iArmy');
                });
            };
        }else if(mode==='core'){
            const action=select(detail,'核心处理',[['set','设置或更新'],['remove','移除该国记录']]);
            const batchRow=el('div',detail);batchRow.className='row';
            batchRow.style.cssText='display:flex;flex-wrap:wrap;align-items:center;gap:6px;margin:4px 0';
            const country=select(batchRow,'核心国家',studioProvinceCountryChoices(current));
            if(typeof studioCountryFilter==='function')studioCountryFilter(country);
            const coreStatus=el('p',detail);
            coreStatus.dataset.studioCoreBatchStatus='';
            coreStatus.setAttribute('role','status');
            coreStatus.setAttribute('aria-live','polite');
            btn(batchRow,'全部领土设为核心',()=>{
                try{
                    if(!country.value)fail('请先选择核心国家');
                    const civ=+country.value;
                    const {count,writes}=studioProvinceBatchCores('add-all',civ,type.value,num(amount.value,0,100,false));
                    if(!count||!writes.size){coreStatus.textContent='没有需要改动的省份';return;}
                    const msg='已为 '+count+' 个省添加核心';
                    if(studioProvinceCommit(writes,msg))coreStatus.textContent=msg;
                    else coreStatus.textContent='没有需要改动的省份';
                }catch(error){coreStatus.textContent=error.message;}
            });
            btn(batchRow,'清除失地核心',()=>{
                try{
                    if(!country.value)fail('请先选择核心国家');
                    const civ=+country.value;
                    const {count,writes}=studioProvinceBatchCores('clear-lost',civ,null,0);
                    if(!count||!writes.size){coreStatus.textContent='没有需要改动的省份';return;}
                    const msg='已移除 '+count+' 个失地核心';
                    if(studioProvinceCommit(writes,msg))coreStatus.textContent=msg;
                    else coreStatus.textContent='没有需要改动的省份';
                }catch(error){coreStatus.textContent=error.message;}
            });
            const type=select(detail,'核心类型',studioProvinceCoreTypes);
            const amount=input(detail,'核心人口比例（%）',100,null,'number');
            amount.step='any';
            apply=ids=>{
                if(!country.value)fail('请先选择核心国家');
                return studioProvinceCores(ids,action.value,+country.value,type.value,
                    action.value==='remove'?0:num(amount.value,0,100,false));
            };
            inspect=ids=>{
                const records=new Map(of(studioGraph('_C').root,'lProvinces').map(row=>[val(row,'iProvinceID'),row]));
                const history=studioProvinceHistory();
                return ids.flatMap(id=>{
                    const weights=new Map(),types=new Map(),prior=history.rows[id];
                    for(const row of records.has(id)?of(records.get(id),'lCores'):[]){
                        const civ=val(row,'iCivID');
                        weights.set(civ,Number((primitive(get(row,'fPercPop'),'F')*100).toFixed(5))+'%');
                        if(!prior)types.set(civ,get(row,'Type')?.name?.s);
                    }
                    if(prior){
                        const values=of(prior,'lCoreType');
                        of(prior,'lCivs').forEach((node,i)=>types.set(val(node,'value'),values[i]?.name?.s||'CoreArea'));
                    }
                    return [...new Set([...types.keys(),...weights.keys()])].map(civ=>
                        '#'+id+' · '+(current.tags[civ-1]||'中立')+' · '+(types.has(civ)?
                        studioProvinceCoreTypes.find(([type])=>type===types.get(civ))?.[1]||'历史记录':'仅人口记录')+
                        ' '+(weights.get(civ)??'未设权重'));
                });
            };
        }else if(mode==='resources'){
            const kind=select(detail,'资源',studioProvinceResources.map((label,id)=>[String(id),label]));
            const action=select(detail,'资源处理',[['set','设置本剧本资源量'],['clear','恢复主档原始资源量']]);
            const amount=input(detail,'每省数量',0,null,'number');
            amount.min='0';amount.max=String(studioProvinceResourceMax);amount.step='1';
            el('small',detail,'游戏允许的每省资源量为 0 至 '+studioProvinceResourceMax+'。');
            const quantity=()=>action.value==='clear'?0:num(amount.value,0,studioProvinceResourceMax);
            apply=ids=>studioProvinceResourceEdit(ids,+kind.value,quantity(),action.value);
            proposed=()=>({mode,action:action.value,slot:+kind.value,quantity:quantity()});
            inspect=ids=>{
                const slot=+kind.value,getAmounts=studioProvinceResourceAmounts(studioGraph('').root,slot);
                return ids.map(id=>{
                    const {value,override}=getAmounts(id);
                    return '#'+id+' · '+studioProvinceResources[slot]+' '+value+(override?'（剧本覆盖）':'');
                });
            };
        }else if(mode==='hubs'){
            const level=input(detail,'补给中心等级（0 为拆除）',1,null,'number');
            const radius=select(detail,'补给范围',[['1','1'],['2','2'],['3','3']]);
            el('small',detail,'首都的补给等级至少为 1。拆除首都的扩建等级时保留当前范围。');
            if(!studioDoc('_RAIL.json'))el('small',detail,'设置 2 或 3 级会创建铁路旁档，用于在开局时加载扩建等级。');
            apply=ids=>studioProvinceHubEdit(ids,num(level.value,0,3),+radius.value);
            inspect=ids=>{
                const g=studioGraph(''),map=get(g.root,'supplyHubs'),rows=map?mapEntries(map):new Map();
                const doc=studioDoc('_RAIL.json');
                const result=studioProvinceHubLevels(studioProvinceWorld(),rows,doc?studioProvinceRail(doc.bytes):null);
                return ids.map(id=>'#'+id+' · 等级 '+result.level(id)+' · 范围 '+result.range(id));
            };
        }else {
            const kinds=[...studioProvinceStatsFields].map(([field,property])=>[field,property[0]]);
            el('small',detail,'先应用国家倍率，再应用省份倍率。全省总人口优先，按原有族群比例分配。');
            const field=select(detail,'开局属性',kinds);
            const mode=select(detail,'属性处理',[['set','设置数值'],['clear','恢复系统默认']]);
            const amount=input(detail,'每省设定值',0,null,'number');
            function configureAmount(){
                const property=studioProvinceStatsFields.get(field.value);
                amount.step=property[2]?'1':'any';
                amount.min='0';amount.max=String(property[1]);amount.disabled=mode.value==='clear';
            }
            field.addEventListener('change',configureAmount);
            mode.addEventListener('change',configureAmount);
            configureAmount();
            apply=ids=>{
                const property=studioProvinceStatsFields.get(field.value);
                const value=mode.value==='clear'?0:num(amount.value,0,property[1],property[2]);
                return studioProvinceStatsEdit(ids,field.value,value,mode.value,current.owners.length);
            };
            inspect=ids=>{
                const model=studioProvinceStatsDocument(current.owners.length);
                return ids.map(id=>{
                    const value=model.provinces[id]?.[field.value];
                    return '#'+id+' · '+studioProvinceStatsFields.get(field.value)[0]+' '+(value??'沿用开局默认');
                });
            };
        }
        btn(detail,'查看所选省份',()=>{
            const rows=inspect(chosen.read());
            tip.textContent=rows.length?rows.slice(0,36).join('；')+(rows.length>36?'；其余 '+(rows.length-36)+' 条':''):'所选省份没有配置记录。';
        });
        if(atlas&&proposed){
            let draft=null,revision=0,busy=false;
            async function evaluateBatch(autoApply){
                if(busy)return;
                invalidate();
                const key=revision,scope=projectScope,epoch=provinceProject.epoch;
                const waiting=el('p',result,autoApply?'正在核对并应用…':'正在核对版图和剧本…');
                busy=true;preview.disabled=commit.disabled=true;
                try{
                    const ids=chosen.read(),change=proposed();
                    let cacheNotice='';
                    await atlasRestoreGeometry((done,total)=>{waiting.textContent='正在读取版图 · '+done+' / '+total;},
                        message=>{cacheNotice=message;});
                    if(key!==revision||!preview.isConnected||scope!==projectScope)return;
                    if(epoch!==provinceProject.epoch){waiting.textContent='剧本布局已更新，请重试。';return;}
                    const rows=studioProvinceBatchRows(studioProvinceWorld(),ids,change);
                    const hasConflicts=rows.some(row=>row.problems.length);
                    if(hasConflicts||!autoApply){
                        result.replaceChildren();studioProvinceShowBatch(result,rows);
                        if(cacheNotice)el('small',result,cacheNotice);
                    }
                    if(hasConflicts){
                        commit.disabled=true;
                        if(autoApply)status('检测到冲突，未应用修改，请查看下方冲突表',true);
                        return;
                    }
                    const writes=apply(ids);
                    const count=rows.filter(row=>row.changed).length;
                    if(!writes.size){
                        if(autoApply)result.replaceChildren();
                        el('p',result,'所选省份已经是目标值。');
                        status('所选省份已经是目标值');
                        return;
                    }
                    if(autoApply){
                        if(studioProvinceCommit(writes,'已应用修改 · '+count+' 省'))render();
                        return;
                    }
                    draft={scope,epoch,writes,count};commit.disabled=false;
                }catch(error){
                    if(key===revision&&preview.isConnected){waiting.remove();el('p',result,error.message);}
                }finally{
                    busy=false;
                    preview.disabled=false;
                    if(!result.querySelector('tr[data-conflict]'))commit.disabled=false;
                }
            }
            const commit=btn(detail,'应用到所选省份',()=>{
                if(draft&&draft.scope===projectScope&&draft.epoch===provinceProject.epoch){
                    if(studioProvinceCommit(draft.writes,'已应用修改 · '+draft.count+' 省'))render();
                    return;
                }
                evaluateBatch(true);
            });
            invalidate=()=>{revision++;draft=null;commit.disabled=false;result.replaceChildren();};
            const preview=btn(detail,'预览本批修改',()=>evaluateBatch(false));
            detail.insertBefore(preview,commit);
            return;
        }
        btn(detail,'应用到所选省份',()=>{
            const ids=studioProvinceLand(chosen.read());
            if(studioProvinceCommit(apply(ids),'已应用修改 · '+ids.length+' 个选中省份'))render();
        });
    }
    operation.addEventListener('change',render);
    const bar=el('div',panel);
    btn(bar,'撤销上一项剧本修改',()=>{if(studioUndo()){render();status('已撤销上一项剧本修改');}});
    const advanced=el('details',panel);
    el('summary',advanced,'高级工具');
    el('small',advanced,'旧版批量修改与地图工厂工具，常规改图请优先使用上方表单或地图工作台。');
    btn(advanced,'地图工厂与传统批改',batchDialog);
    render();
}

function studioProvinceBuffEditor(panel,world){
    const main=el('div',panel);
    let index=-1;
    function render(){
        main.replaceChildren();
        const graph=studioProvinceBuffGraph(),rows=studioProvinceList(graph.root,'lBuffs');
        const snapshot=studioDoc('_PB')?.bytes;
        const checkCurrent=()=>{
            if(snapshot!==studioDoc('_PB')?.bytes)fail('省份效果列表已变化，请重新选择');
        };
        if(index>=rows.length)index=rows.length-1;
        const row=index<0?null:rows[index];
        const records=select(main,'省份效果',[['-1','新建效果'],...rows.map((buff,id)=>
            [String(id),(optionalField(buff,'sName')||'未命名')+' · '+studioProvinceList(buff,'lProvinces').length+' 省'])]);
        records.dataset.studioNav='1';
        records.value=String(index);
        records.addEventListener('change',()=>{index=+records.value;render();});
        const getValue=(key,fallback)=>row&&hasField(row,key)?val(row,key):fallback;
        const properties={
            sName:input(main,'名称',getValue('sName',''),null,'text'),
            sDescription:input(main,'说明',getValue('sDescription',''),null,'text'),
            sIcon:input(main,'图标素材名',getValue('sIcon',''),null,'text'),
            sImage:input(main,'说明图片素材名',getValue('sImage',''),null,'text')
        };
        const color=input(main,'地图标记色','#'+['iR','iG','iB'].map(key=>
            Math.max(0,Math.min(255,getValue(key,150))).toString(16).padStart(2,'0')).join(''),null,'color');
        const icon=input(main,'显示省份图标','',null,'checkbox');
        icon.checked=!!getValue('bShowIcon',true);
        const rule=select(main,'原版归属条件',studioProvinceBuffRules);
        rule.value=String(getValue('iOwnershipRule',0));
        const systemMode=select(main,'领土易主后的规则',studioProvinceBuffModes);
        systemMode.value=String(getValue('systemOwnershipMode',0));
        const owners=studioProvinceList(row||graph.root,'lOwnerCivIDs').map(value=>val(value,'value'));
        const countries=input(main,'限定国家编号（最多 10 个）',owners.join(', '),null,'text');
        const addCountry=select(main,'查找国家',studioProvinceCountryChoices(world));
        if(typeof studioCountryFilter==='function')studioCountryFilter(addCountry);
        btn(main,'加入该国',()=>{
            const ids=[...new Set([...decodeSeq(countries.value),+addCountry.value])];
            if(!addCountry.value||ids.length>10)fail('请选择有效国家，最多指定 10 国');
            countries.value=ids.join(', ');
        });
        const chosen=studioProvinceSelection(main,world);
        const original=studioProvinceList(row||graph.root,'lProvinces').map(value=>val(value,'value'));
        chosen.fill(original);
        const effects={};
        for(const [field,label] of studioProvinceBuffEffects){
            effects[field]=input(main,label+'效果',getValue(field,0),null,'number');
        }
        btn(main,'保存省份效果',()=>{
            checkCurrent();
            const data={values:{},ids:studioProvinceLand(chosen.read(true)),countries:[...new Set(decodeSeq(countries.value))]};
            if(data.countries.length>10||data.countries.some(id=>id<1||id>world.tags.length))fail('限定国家编号有误');
            if(!properties.sName.value.trim())fail('请填写效果名称');
            if(+rule.value===2&&!data.countries.length)fail('请选择允许生效的国家');
            for(const [key,element] of Object.entries(properties))data.values[key]=element.value;
            for(const [key,element] of Object.entries(effects)){
                const amount=i32(element.value);
                if(!row||amount!==getValue(key,0))data.values[key]=amount;
            }
            Object.assign(data.values,{bShowIcon:icon.checked,iOwnershipRule:+rule.value,systemOwnershipMode:+systemMode.value});
            const rgb=color.value.slice(1).match(/../g);
            ['iR','iG','iB'].forEach((key,i)=>data.values[key]=parseInt(rgb[i],16));
            if(row&&data.ids.join(',')===original.join(','))delete data.ids;
            if(row&&data.countries.join(',')===owners.join(','))delete data.countries;
            if(studioProvinceCommit(studioProvinceBuffRow(studioProvinceBuffGraph(),index,data,studioProvinceWorld()),'已保存省份效果')){
                if(index<0)index=rows.length;
                render();
            }
        });
        const remove=btn(main,'删除此效果',()=>{
            checkCurrent();
            const doRemove=()=>{
                checkCurrent();
                studioProvinceCommit(studioProvinceBuffRow(studioProvinceBuffGraph(),index,null,world),'已删除省份效果');
                index=-1;
                render();
            };
            if(typeof studioConfirmDialog==='function'){
                studioConfirmDialog({
                    title:'删除省份效果',
                    message:'确定要删除省份效果「'+(properties.sName.value||'未命名')+'」吗？',
                    confirmLabel:'确认删除',
                    cancelLabel:'取消',
                    danger:true,
                    onConfirm:doRemove
                });
            }else{
                doRemove();
            }
        });
        remove.disabled=index<0;
        btn(main,'撤销上一项剧本修改',()=>{if(studioUndo()){render();status('已撤销上一项剧本修改');}});
    }
    render();
}

function studioProvinces(panel,section){
    if(!studioDoc('')||!studioDoc('_PD')){
        el('p',panel,'打开包含剧本主档和省份归属数据（_PD）的剧本 ZIP 后，即可编辑省份。');
        return;
    }
    const world=studioProvinceWorld();
    if(section==='省份效果')studioProvinceBuffEditor(panel,world);
    else studioProvinceMapEditor(panel,world);
}
