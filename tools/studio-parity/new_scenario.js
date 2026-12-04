function studioSuggestedScenarioTag(title) {
  const ascii=title.normalize('NFKD').toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,'').slice(0,48).replace(/-$/,'');
  if(ascii&&/^[\x20-\x7e]*$/.test(title))return ascii;
  let hash=2166136261;
  for(const char of title)hash=Math.imul(hash^char.codePointAt(0),16777619);
  return (ascii||'scenario')+'-'+(hash>>>0).toString(16).padStart(8,'0');
}

function studioScenarioTemplate() {
  if(!projectScope?.tag||!studioDoc('')||!studioDoc('_PD'))throw Error('请先打开同一地图的完整剧本 ZIP');
  return projectScope;
}

async function studioScenarioSeed(template, values) {
  const source=template.derivation?.scenario;
  const provinces=of(studioGraph('_PD').root,'lProvinceOwners').length;
  const root=studioGraph('').root;
  const signature=source?.layout||(hasField(root,'depositsMapKey')?get(root,'depositsMapKey')?.s?.split('|')[0]:null);
  const layout=!source?.template&&/^[^:|]+:[1-9][0-9]{0,7}:shape-[0-9a-f]{1,16}$/.test(signature||'')?signature:null;
  if(layout&&!layout.startsWith(values.map+':'+provinces+':'))throw Error('所选地图目录与剧本地图签名不一致。');
  const info=studioDoc('_INFO.json');
  if(!info)throw Error('地图模板缺少剧本信息文件和开局日期。');
  const {row}=studioSettingsData.metadata(info.bytes), date=studioSettingsData.date(row);
  const age=studioSettingsData.numeric(row.Age,'时代',0,2147483647);
  const capital=Number(values.capital), civ=String(values.civ||'').trim();
  if(!/^[A-Za-z0-9][A-Za-z0-9-]{0,63}(?:_[\p{L}\p{N}]{1,16})?$/u.test(civ))
    throw Error('请填写游戏中已有的国家标签，保留大小写。');
  if(String(values.capital??'').trim()===''||!Number.isInteger(capital)||capital<0||capital>=provinces)
    throw Error('请选择地图中的首都省份。');
  let identity=layout?{layout}:{template:source?.template};
  const donor=template.derivation?.base;
  if(!layout&&!identity.template&&studioHandoffDigest(donor?.[''])&&studioHandoffDigest(donor._PD))
    identity={template:{main:donor[''],owners:donor._PD}};
  if(!layout&&!identity.template) {
    const main=studioDoc('')?.original, owners=studioDoc('_PD')?.original;
    if(!main||!owners)throw Error('旧模板需要完整的原始主档和省份归属，才能核对。');
    const [mainHash,ownersHash]=await Promise.all([studioExchangeDigest(main),studioExchangeDigest(owners)]);
    identity={template:{main:mainHash,owners:ownersHash}};
  }
  return {name:values.name,author:String(values.author||'').trim(),civ,capital,provinces,...identity,
    year:date.Year,month:date.Month,day:date.Day,age};
}

function studioBlankDocuments(seed, tag, map) {
  const docs=snapshotDocs().filter(([,doc])=>doc.readOnly);
  const json=(value)=>studioEncoder.encode(JSON.stringify(value,null,2)+'\n');
  function add(suffix,bytes) {
    docs.push([studioKey(suffix),{name:studioName(suffix,tag),bytes,original:bytes,saved:bytes,map,scenario:tag}]);
  }
  const roots=Object.fromEntries(Object.entries(studioBlankWire).map(([suffix,encoded])=>
    [suffix,Wire.parse(Uint8Array.from(atob(encoded),char=>char.charCodeAt(0))).root]));
  const main=roots[''];
  replace(main,'lCivsTags',[str(seed.civ)]);
  int(of(main,'lCivsCapitals')[0],'value',seed.capital);
  if(seed.layout)txt(main,'depositsMapKey',seed.layout);
  const paletteField='ACTIVE_PALLET_OF_COLORS_TAG', template=studioGraph('').root;
  const palette=hasField(template,paletteField)&&get(template,paletteField);
  if(palette?.s&&hasField(main,paletteField))txt(main,paletteField,palette.s);
  const owners=roots._PD, neutral=of(owners,'lProvinceOwners')[0];
  const occupied=Wire.instantiate(neutral.d);
  int(occupied,'value',1);
  const rows=new Array(seed.provinces).fill(neutral);
  rows[seed.capital]=occupied;
  replace(owners,'lProvinceOwners',rows);
  for(const [suffix,root] of Object.entries(roots))add(suffix,Wire.pack(root));
  add('_CONTENT.json',json({focuses:true}));
  add('_INFO.json',json({Age_of_Civilizations:'Data',Data_Scenario_Info:[{
    Name:seed.name,Author:seed.author,Wiki:'',Year:seed.year,Month:seed.month,Day:seed.day,Age:seed.age,Civs:1,iEventSize:0
  }]}));
  return docs;
}

async function studioDerivedProject(mode, values) {
  if(!['copy','new'].includes(mode))throw Error('无效的项目建立方式');
  const template=studioScenarioTemplate(), prior=template.derivation;
  const tag=String(values.tag||'').trim(), name=String(values.name||'').trim();
  const activeSource=prior?.sourceTag||template.tag;
  if(!safePart(tag)||tag===template.tag||tag===activeSource)throw Error('请输入与当前项目及来源不同的有效剧本目录名。');
  if(!name||name.length>256||String(values.author||'').length>256)throw Error('名称不能为空，名称和作者最多 256 字。');
  const map=template.map||String(values.map||'').trim(), build=mode==='copy'&&prior?.mode!=='new-edited'?'copy':'new-edited';
  if(!safePart(map))throw Error('请填写游戏中此剧本所属的地图目录。');
  const sourceTag=mode==='new'&&prior?.mode!=='new-edited'&&prior?.mode!=='copy'?template.tag:activeSource;
  const inherited=mode==='copy'&&prior?.mode===build?prior:{};
  const intent={...inherited,mode:build,map,tag,sourceTag};
  const scope={map,tag,derivation:intent};
  const eventPath='assets/map/'+map+'/scenarios/'+tag+'/events/'+tag+'_E';
  const identity={scope,name,country:tag,eName:tag+'_E',fName:tag+'_FOCUSES.json',path:eventPath};
  if(mode==='copy') {
    if(build==='new-edited')intent.scenario={...prior.scenario,name};
    const docs=snapshotDocs().map(([key,doc])=>{
      if(doc.readOnly)return [key,doc];
      const next={...doc,name:studioMappedName(doc,tag),scenario:tag,map};
      if(key===studioKey('_INFO.json')) {
        next.bytes=studioSettingsData.patchMetadata(doc.bytes,new Map([['Name',name]]));
      }
      return [key,next];
    });
    return {intent,state:{...projectState(),...identity,docs}};
  }
  const seed=await studioScenarioSeed(template,{...values,map,name});
  if(projectScope!==template)throw Error('来源已切换，请重新打开表单。');
  intent.scenario=seed;
  const e=newEventBytes(), f='{"trees":{}}';
  return {intent,state:{...identity,tags:[seed.civ],docs:studioBlankDocuments(seed,tag,map),
    e,f,oe:e,of:studioEncoder.encode(f),df:false,de:false,baselines:{E:'original',F:'original'},
    leaders:[],art:{files:[],loaded:true}}};
}

async function studioOpenDerivedProject(mode, values) {
  if(!projectHost.projects?.openDerived)throw Error('请在制作台主页建立独立项目。');
  const source=projectHost.projects.current()?.id;
  const {intent,state}=await studioDerivedProject(mode,values);
  const target=await projectHost.projects.openDerived(window,state,intent);
  if(source&&target&&projectAPI.atlasInherit)await projectAPI.atlasInherit(source,target);
  return target;
}

function studioAdoptDerivedAtlasLayout(record) {
  if(!projectScope?.derivation?.scenario?.template||record.map!==projectScope.map||
     !/^[a-f\d]{1,16}$/.test(record.shape||''))return false;
  const root=studioGraph('').root;
  if(!hasField(root,'depositsMapKey')||get(root,'depositsMapKey')?.s||
     record.count!==of(studioGraph('_PD').root,'lProvinceOwners').length)return false;
  txt(root,'depositsMapKey',record.map+':'+record.count+':shape-'+record.shape);
  return studioSave('',Wire.pack(root));
}

function studioNewScenario(mode='new') {
  if(!['copy','new'].includes(mode))throw Error('无效的项目建立方式');
  const current=document.querySelector('dialog[data-derived-scenario][open]');
  if(current)return current;
  const template=studioScenarioTemplate(), copy=mode==='copy';
  const dialog=popupStudio(copy?'从模板复制剧本':'新建空白剧本');
  dialog.dataset.derivedScenario='';
  const title=input(dialog,'剧本名称','',null);
  const tag=input(dialog,'新剧本目录名','',null);
  let manualTag=false, civ, capital, author, map;
  tag.addEventListener('input',()=>{manualTag=tag.value.trim()!=='';});
  title.addEventListener('input',()=>{
    if(manualTag)return;
    const titleText=title.value.trim(), suggestion=titleText&&studioSuggestedScenarioTag(titleText);
    tag.value=suggestion&&(suggestion===template.tag||suggestion===template.derivation?.sourceTag?suggestion+'-copy':suggestion);
  });
  el('p',dialog,'来源 · '+(template.map?template.map+' / ':'')+template.tag);
  if(!template.map) {
    map=input(dialog,'地图目录','',null);
    const help=el('p',dialog,'原 ZIP 未注明地图目录，请选择地图资源或填写游戏中的实际目录名。');
    const source=projectHost.projects?.current?.()?.id;
    projectAPI.atlasStatus?.(source).then(binding=>{
      if(dialog.open&&!map.value&&binding?.map&&!binding.map.missing)map.value=binding.map.map;
    }).catch(error=>{help.textContent='未能读取已绑定的版图 · '+error.message+'。可手工填写游戏中的实际目录名。';});
  }
  if(copy){
    el('p',dialog,'副本继承当前国家、省份、国策、事件和其他剧本分片。已关联原包时，完整导出也会包含其中的作者附件。');
    el('p',dialog,'导入副本 ZIP 时，在游戏中先选原来源剧本，再使用「导入制作台修改包」。');
  } else {
    const owners=of(studioGraph('_PD').root,'lProvinceOwners');
    civ=input(dialog,'第一个国家的标签','',null);
    const suggestions=new Set(of(studioGraph('').root,'lCivsTags').map(value=>value.s)), list=el('datalist',dialog);
    list.id='studio-new-country-tags';civ.setAttribute('list',list.id);
    for(const path of ['game/civilizations/Age_of_Civilizations','game/civilizations_editor/Age_of_Civilizations']){
      const content=studioReference(path);
      if(!content)continue;
      for(const country of studioDecoder.decode(content).split(';').map(value=>value.trim())){
        if(country&&safePart(country)&&!suggestions.has(country)){
          suggestions.add(country);
        }
      }
    }
    for(const country of suggestions)if(safePart(country))el('option',list).value=country;
    capital=input(dialog,'首都省份编号','',null);
    capital.type='number';capital.min='0';capital.max=String(owners.length-1);capital.step='1';
    btn(dialog,'在图上选择首都',()=>showMap(capital,false));
    author=input(dialog,'作者（可选）','',null);
    el('p',dialog,'使用模板的地图和开局日期。初始只有你选择的国家和首都，其余省份为中立。可在制作台继续建国、划省和创建事件。');
    el('p',dialog,'完成后导出 ZIP。在支持制作台 1.14 空白项目导入的游戏中，先选来源地图模板，再使用「导入制作台修改包」。');
  }
  const notice=el('output',dialog);
  const send=btn(dialog,copy?'复制并打开项目':'创建并打开项目',async()=>{
    if(send.disabled)return;
    send.disabled=true;
    try{
      if(projectScope!==template)throw Error('来源已切换，请重新打开表单。');
      const values={tag:tag.value,name:title.value,map:map?.value,civ:civ?.value,capital:capital?.value,author:author?.value};
      await studioOpenDerivedProject(mode,values);
      if(dialog.open)dialog.close();
    }catch(error){notice.textContent=error.message;}
    finally{send.disabled=false;}
  });
  return dialog;
}
window.studioNewScenario=studioNewScenario;
projectAPI.newScenario=studioNewScenario;
projectAPI.openDerivedScenario=studioOpenDerivedProject;
projectAPI.adoptDerivedAtlasLayout=studioAdoptDerivedAtlasLayout;
