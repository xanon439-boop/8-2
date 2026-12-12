const projectScope={map:'Earth',tag:'test'},scenarioInfo={};
const globalPresetData={gameJSON:jsonDocument};
const projectHost={changed(){},scenarioRuleExportSource:{...projectScope,synthetic:true,partial:false,entries:[],folder:''}};
let M=null,F=null,editedE=false,editedF=false;
const currentBytes=()=>null,currentJSON=()=>null,snapshotDocs=()=>[...provinceProject.docs];
function load(docs) {
  provinceProject.docs=new Map(docs);
  projectHost.scenarioRuleExportSource.entries=[...provinceProject.docs.values()].map(d=>({name:d.name}));
}
function reset(data) {
  load(Object.entries(data).map(([key,bytes])=>[studioKey(key),{map:'Earth',scenario:'test',bytes,saved:bytes,original:bytes,name:studioName(key,'test')}]));
}
function tags(root=studioGraph('').root){return of(root,'lCivsTags').map(tag=>tag.s)}
function show(label){
 let root=studioGraph('').root;console.log(label,tags(root).slice(-5),[...studioCountryLists.keys()].map(k=>k+'='+studioCountryList(root,k)?.length).join(' '));
}
function add(tag,cap) {
 const g=studioGraph('');
 studioCountryAppend(g,of(g.root,'lCivsTags'),studioCountryRoot('_PD'),tag,cap);
}
function del(id) {studioCountryRemove(studioGraph(''),studioCountryRoot('_PD'),tags()[id-1],id);}
function chk(label,f){f();console.log(label,'OK')}
reset(kr);

const before=studioDoc('_Zetvl').bytes;
assert.equal(studioProvinceStatsFields.get('population')[0],'全省总人口');
save('stats.bin',studioProvinceStatsEdit([1],'population',2000,'set',6596).get('_PROVINCES.json'));
studioSaveMany(studioProvinceStatsEdit([1,930],'populationScale',0,'set',6596));
save('scale.bin',studioDoc('_PROVINCES.json').bytes);
assert.equal(before,studioDoc('_Zetvl').bytes);
const old=studioGraph('_Zetvl');
studioSettingsData.putCountryScale(old,1,2,186);
save('pop.bin',Wire.pack(old.root));
studioSettingsData.putCountryScale(old,930,1,950);
save('badpop.bin',Wire.pack(old.root));
for(const [op,key] of [['set','core'],['remove','removed']]){
 const writes=studioProvinceCores([3876],op,58,'Occupy',35);
 assert.equal(writes.size,2);
 const prior=of(studioGraph('_Zetvl').root,'provinceCores')[3876];
 const row=of(Wire.parse(writes.get('_Zetvl')).root,'provinceCores')[3876];
 assert.equal(val(row,'iCoreTypeSize'),op==='remove'?1:2);
 assert.equal(val(row,'iCoreTypeSize'),val(row,'iCivsSize'));
 assert.equal(val(row,'iCivsSize'),of(row,'lSinceTurnID').length);
 for(const field of ['lOwnership_Civs','lOwnership_NumberOfTurns'])assert(sameBytes(Wire.pack(get(row,field)),Wire.pack(get(prior,field))));
 save(key+'.bin',writes.get('_C'));save(key+'Z.bin',writes.get('_Zetvl'));
}
console.log('PASS KR edited population, core status and preserved history');
reset(kr);
show('KR');
chk('append KR',()=>add('ABC',-1));show('KR after append');
reset(kr);
const seed={name:'Probe',layout:'Earth:12:shape-deadbeef',civ:'GER',provinces:12,capital:5,year:1936,month:1,day:1,age:1,author:'QA'};
load(studioBlankDocuments(seed,'test','Earth'));
show('blank');
for(let [i,n] of ['FRA','RUS','USA'].entries())chk('append '+n,()=>add(n,i+6));
show('grown');
studioSaveMany(studioProvinceResourceEdit([7],0,30,'set'));
let graph=studioGraph('');
studioIndustryData.setClaim(graph,1,3,[60,20,-1]);
studioSaveMany(new Map([['',Wire.pack(graph.root)]]));
function claims(root=studioGraph('').root){
 const row=of(root,'initialCountrySetup')[0],d=studioIndustryData,ids=d.rows(d.optional(row,'initialClaimTargets')).map(d.intValue);
 const map=d.mapRows(d.optional(row,'initialClaimProgress')).map(([id])=>d.intValue(id));
 return {ids,tags:ids.map(id=>tags(root)[id-1]),progress:map};
}
console.log('BEFORE',claims());
let dip=studioGraph('_D');
studioDiplomacyData.pair(dip,'lDefensivePacts',-1,1,3,2,false,4);
studioDiplomacyData.pair(dip,'lRelations',-1,4,2,24,false,4);
studioDiplomacyData.saveAlliance(dip,-1,'AB','#557799',[1,3,4],4);
studioSaveMany(new Map([['_D',Wire.pack(dip.root)]]));
studioSaveMany(studioProvinceArmies([7],'set',3,999,{owners:[]}));
function audit(root=studioGraph('').root,diplomacy=studioGraph('_D').root,armies=studioGraph('_A').root) {
 console.log('claim',JSON.stringify(claims(root)),'pact',JSON.stringify(of(diplomacy,'lDefensivePacts').map(row=>studioDiplomacyData.endpoints('lDefensivePacts',row))),'relations',of(diplomacy,'lRelations').length,'allies',of(of(diplomacy,'lAlliances')[0],'lCivs').map(o=>val(o,'value')),'garrison',of(armies,'lArmies').map(row=>[val(row,'iProvinceID'),val(row,'iCivID'),val(row,'iArmy')]));
}
const init=studioGraph('_Zetvl');
studioSettingsData.putCountryScale(init,3,1.5,4);
studioSaveMany(new Map([['_Zetvl',Wire.pack(init.root)]]));
const source=[...provinceProject.docs].map(([k,x])=>[k,{...x,countrySlots:null,countryRequired:null,original:x.bytes,saved:x.bytes}]);load(source);
projectHost.scenarioRuleExportSource.synthetic=false;projectHost.scenarioRuleExportSource.main=studioDoc("").original;
for(const [,doc] of source)save('base-'+doc.name,doc.bytes);
audit();
const JSZip=window.JSZip;
async function bundle(label) {
 const zip=new JSZip(), files=[];
 for(let doc of studioExchangeDocuments(null,batchFiles())) {
  const p=studioHandoffRoot('Earth','test')+doc.name;
  zip.file(p,doc.bytes);files.push({path:p,doc});
 }
 await studioBaselines(zip,files,'Earth','test',null);
 const binary=await zip.generateAsync({type:'uint8array'});
 save(label+'.zip',binary);
 const combined=new Map(source.map(([,doc])=>[doc.name,doc.bytes]));
 const reopened=await JSZip.loadAsync(binary);
 const meta=JSON.parse(await reopened.file('studio-base.json').async('string'));
 console.log(label,'slots='+meta.countrySlots,'files='+Object.keys(meta.files).map(path=>path.split('/').pop()));
 for(let path of Object.keys(meta.files)){
  const b=await reopened.file(path).async('uint8array');
  combined.set(path.split('/').pop(),b);
 }
 const loadRoot=s=>Wire.parse(combined.get('test'+s)).root;
 console.log(label,'reloaded',tags(loadRoot('')), 'owners',of(loadRoot('_PD'),'lProvinceOwners').map(o=>val(o,'value')).join(','));
 audit(loadRoot(''),loadRoot('_D'),loadRoot('_A'));
 console.log(label,'province7 steel data',arrayValues(mapEntries(get(loadRoot(''),'resourceEdits148')).get(7)));
 const claim=claims(loadRoot('')), scale=studioSettingsData.countryScales({root:loadRoot('_Zetvl')}).rows;
 assert.deepEqual(claim.tags,label==='del3'?[]:['RUS']);assert.deepEqual(claim.ids,claim.progress);
 assert.deepEqual(scale.map(r=>r[0]),claim.ids);
 if(['del2','followup'].includes(label))for(const key of ['test','test_A','test_D','test_PD','test_INFO.json','test_Zetvl'])assert(combined.has(key)&&Object.keys(meta.files).some(path=>path.endsWith('/'+key)));
 if(label==='del2')for(const {doc} of files) doc.saved=doc.bytes;

}
async function flood(omit,landing){
 const files=new Map(source.map(([,d])=>[d.name,d.bytes]));if(omit)files.delete('test_Zetvl');
 const ctx={after:{source:{root:'map/Earth'},ids:Array.from({length:12},(_,i)=>i)},choices:{destinations:new Map([['test',new Map([[3,landing]])]])},report:[],land:id=>Number.isInteger(id)&&id>=0&&id<12&&id!==3,flooded:new Set([3]),reclaimed:new Set()};
 const updates=new Map();
   await globalMapMigrateScenario('test',files,ctx,{key:'Earth:12',next:'Earth:12:shape-1234',accepted:new Set(['Earth:12:shape-deadbeef'])},updates,async path=>files.get(path.split('/').pop()));
   const post=Wire.parse(updates.get('map/Earth/scenarios/test/test')).root;
   console.log('flooded 3 -> '+landing,'omitHistory='+omit,'claims after',claims(post),ctx.report);
   save('flood'+landing,Wire.pack(post));
   assert.deepEqual(claims(post).ids,[3]);
}
(async()=>{
 del(2);
 await bundle('del2');
 let after=studioGraph('');studioSettingsData.putPopulation(after,0,38000);studioSaveMany(new Map([['',Wire.pack(after.root)]]));await bundle('followup');
 load(source);del(3);
 await bundle('del3');
 load(source);del(4);
 await bundle('del4');
 load(source);add('UK',-1);
 await bundle('append');
 load(source);
 console.log('blank _Zetvl len',of(studioCountryRoot('_Zetvl'),'provinceCores').length);
 const rails={hubs:[{p:3,l:2,n:'hub'}],rails:[{l:5,path:[1,3,4]}]};
 globalMapMigrateRail(rails,{flooded:new Set([3]),report:[],choices:{},linked:(a,b)=>[1,2,4].includes(a)&&[1,2,4].includes(b)},()=>2);
 assert.equal(rails.hubs[0].p,2);assert.deepEqual(rails.rails[0].path,[1,2,4]);
 console.log('rail and hub control',JSON.stringify(rails));
 await flood(false,2);await flood(true,2);await flood(true,9);
})();
