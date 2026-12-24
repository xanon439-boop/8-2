#!/usr/bin/env python3
"""Exercise native province edits against the official scenario and workbench Wire codec."""
import base64
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[2]
SCENARIO = Path(os.environ.get("STUDIO_PROVINCE_SCENARIO", ROOT / "assets/map/Earth/scenarios/kaissreich"))
WORKBENCH = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"
MODULE = ROOT / "tools/studio-parity/provinces.js"
PROJECT = ROOT / "tools/studio-parity/project.js"
PRESETS = ROOT / "tools/studio-parity/global_presets.js"
MAP = ROOT / "tools/studio-parity/global_map.js"


def events_html():
    with zipfile.ZipFile(WORKBENCH) as archive:
        studio = archive.read("assets/studio.html").decode("utf-8")
    match = re.search(r'<script id="page-events" type="application/octet-stream">([^<]+)</script>', studio)
    if not match:
        raise RuntimeError("Workstation event page not present")
    return base64.b64decode(match.group(1)).decode("utf-8")


def helpers(html):
    before = html[html.index("const Wire="):html.index("function fileModel")]
    before += html[html.index("function desc("):html.index("function andEnum(")]
    before += html[html.index("const batchSchema="):html.index("async function batchRead")]
    before += html[html.index("function mapEntries("):html.index("function applyBatch(")]
    before += html[html.index("const templates="):html.index("const movementPoints=")]
    start = html.index("function primitive(")
    end = html.index("\n", html.index("function makeArray(", start))
    before += html[start:end] + "\n"
    before += html[html.index("function edgeHash("):html.index("function setCells(")]
    return before


class StudioProvinceTests(unittest.TestCase):
    def test_native_wire_edits(self):
        fixture = r"""
const fs=require('node:fs'),assert=require('node:assert/strict');
const real=process.argv[2];
const num=(v,min=-Infinity,max=Infinity,whole=true)=>{
    const n=Number(v);
    if(!String(v).trim()||!Number.isFinite(n)||n<min||n>max||whole&&!Number.isSafeInteger(n))throw Error('number');
    return n;
};
const i32=v=>num(v,-2147483648,2147483647);
const hasField=(row,key)=>row.parts.some(part=>Object.hasOwn(part.vals,key));
const optionalField=(row,key)=>hasField(row,key)?val(row,key):'';
const uuid=()=>require('node:crypto').randomUUID();
let geometry=new Map();
const projectScope={tag:'kaissreich',map:'Earth'};
const scenarioInfo={tags:[]},projectHost={changed(){}},window={};
const currentBytes=()=>null,currentJSON=()=>null;
const editedE=false,editedF=false;
const sameBytes=(a,b)=>a===b||!!a&&!!b&&Buffer.from(a).equals(Buffer.from(b));
for(const suffix of ['','_PD','_W','_C','_A']){
    const bytes=new Uint8Array(fs.readFileSync(real+'/kaissreich'+suffix));
    const doc={name:'kaissreich'+suffix,scenario:'kaissreich',map:'Earth',
        bytes,original:bytes,saved:bytes};
    provinceProject.docs.set(studioKey(suffix),doc);
}
const install=studioSaveMany;
const read=(s,key)=>of(studioGraph(s).root,key);
const values=rows=>rows.map(row=>val(row,'value'));
const lookup=(s,key,id)=>read(s,key).find(row=>val(row,'iProvinceID')===id);
const world=studioProvinceWorld();
assert.equal(world.owners.length,6596);
assert.equal(world.tags.length,world.capitals.length);
assert.ok(world.tags.length>=95);
assert.deepEqual(studioProvinceIds('1822, 1537、1822',6596),[1822,1537]);
assert.throws(()=>studioProvinceIds('6596',6596),/超出/);
const wastes=values(read('_W','lWastelandProvincesIDs'));
const usable=world.owners.findIndex((value,id)=>value>0&&!world.capitals.includes(id)&&!wastes.includes(id));
assert.ok(usable>=0);
const wasW=studioDoc('_W').bytes;
install(studioProvinceWasteland([usable],'set'));
assert.deepEqual(values(read('_W','lWastelandProvincesIDs')),[...wastes,usable]);
assert.ok(studioUndo());
assert.equal(studioDoc('_W').bytes,wasW);
install(studioProvinceWasteland([usable],'set'));
assert.equal(studioProvinceWasteland([usable],'set').size,0);
assert.throws(()=>studioProvinceOwnership([usable],'set',world.owners[usable]===1?2:1),/先开放/);
install(studioProvinceWasteland([usable],'clear'));
assert.deepEqual(values(read('_W','lWastelandProvincesIDs')),wastes);
assert.deepEqual([...studioProvinceWasteland([usable],'toggle').keys()],['_W']);
const capital=world.capitals.find(cap=>cap>0&&world.owners[cap]>0&&!wastes.includes(cap));
assert.throws(()=>studioProvinceOwnership([capital],'clear',0),/首都/);

const owned=1822;
assert.notEqual(world.owners[owned],0);
install(studioProvinceOwnership([owned],'clear',0));
assert.equal(studioProvinceWorld().owners[owned],0);
assert.deepEqual(studioProvinceWorld().owners.filter((_,i)=>i!==owned),world.owners.filter((_,i)=>i!==owned));

const armyAt=()=>read('_A','lArmies').filter(row=>val(row,'iProvinceID')===owned&&val(row,'iCivID')===0);
install(studioProvinceArmies([owned],'set',-1,21,studioProvinceWorld()));
assert.equal(val(armyAt()[0],'iArmy'),21);
install(studioProvinceArmies([owned],'add',0,9,studioProvinceWorld()));
assert.equal(val(armyAt()[0],'iArmy'),30);
install(studioProvinceArmies([owned],'subtract',0,3,studioProvinceWorld()));
assert.equal(val(armyAt()[0],'iArmy'),27);
install(studioProvinceArmies([owned],'clear',0,0,studioProvinceWorld()));
assert.equal(armyAt().length,0);
install(studioProvinceOpening(321,999,true));
assert.equal(val(studioGraph('').root,'iNeutralArmy'),321);
assert.equal(val(studioGraph('').root,'iStartingArmyInCapitals'),999);
assert.equal(val(studioGraph('').root,'COLONIZATION'),1);
assert.equal(val(studioGraph('').root,'ENABLE_COLONIZATION_NEUTRAL_PROVINCES'),1);

let original=lookup('_C','lProvinces',3642);
assert.ok(of(original,'lCores').some(row=>val(row,'iCivID')===95&&!get(row,'Type')));
for(const [name] of studioProvinceCoreTypes){
    install(studioProvinceCores([3642],'set',58,name,81.5));
    const rows=of(lookup('_C','lProvinces',3642),'lCores');
    const core=rows.find(row=>val(row,'iCivID')===58);
    assert.equal(get(core,'Type').name.s,name);
    assert.equal(primitive(get(core,'fPercPop'),'F'),Math.fround(.815));
    assert.ok(rows.some(row=>val(row,'iCivID')===95&&!get(row,'Type')));
}
install(studioProvinceCores([3642],'remove',58,'CoreArea',0));
assert.ok(!of(lookup('_C','lProvinces',3642),'lCores').some(row=>val(row,'iCivID')===58));

const site=1537;
const mapField=key=>mapEntries(get(studioGraph('').root,key));
const originalDeposits=Wire.pack(get(studioGraph('').root,'resourceDeposits'));
install(studioProvinceResourceEdit([site],0,0,'set'));
assert.equal(arrayValues(mapField('resourceEdits148').get(site))[0],-1);
install(studioProvinceResourceEdit([site],1,15,'set'));
assert.deepEqual(arrayValues(mapField('resourceEdits148').get(site)).slice(0,2),[-1,-16]);
install(studioProvinceResourceEdit([site],0,0,'clear'));
assert.equal(arrayValues(mapField('resourceEdits148').get(site))[0],0);
assert.deepEqual(Wire.pack(get(studioGraph('').root,'resourceDeposits')),originalDeposits);
install(studioProvinceResourceEdit([site],0,100000,'set'));
assert.equal(arrayValues(mapField('resourceEdits148').get(site))[0],-100001);
assert.throws(()=>studioProvinceResourceEdit([site],0,100001,'set'),/100000/);
assert.deepEqual(studioProvinceResourceIssues(false),[]);
const external=studioGraph('');
const broken=studioProvinceMapEdit(external,'resourceEdits148');
broken.rows.set(site,makeArray('[I',[-100002,0,0,0,0,0]));
broken.finish(broken.rows);
const brokenBytes=Wire.pack(external.root), beforeBroken=studioDoc('');
install(new Map([['',brokenBytes]]));
assert.deepEqual(studioProvinceResourceIssues(false).map(row=>row.severity),['error']);
assert.match(studioProvinceResourceIssues(false)[0].message,/#1537 · 钢铁 100001/);
provinceProject.docs.set(studioKey(''),{...studioDoc(''),original:brokenBytes});
assert.deepEqual(studioProvinceResourceIssues(false).map(row=>row.severity),['warning']);
provinceProject.docs.set(studioKey(''),beforeBroken);

const hub=world.owners.findIndex((id,province)=>id!==0&&!mapField('supplyHubs').has(province));
assert.throws(()=>studioProvinceHubEdit([hub],1,2),/需要当前地图/);
geometry.set(hub,{points:[[0,0],[4,0],[4,4],[0,4]]});
install(studioProvinceHubEdit([hub],2,3));
assert.deepEqual(arrayValues(mapField('supplyHubs').get(hub)),[1,3,...studioProvinceShape(hub)]);
assert.equal(studioProvinceRail(studioDoc('_RAIL.json').bytes).hubs.find(row=>row.p===hub).l,2);
install(studioProvinceHubEdit([hub],0,1));
assert.ok(!mapField('supplyHubs').has(hub));

const railBytes=new Uint8Array(fs.readFileSync(real+'/kaissreich_RAIL.json'));
provinceProject.docs.set(studioKey('_RAIL.json'),{name:'kaissreich_RAIL.json',scenario:'kaissreich',map:'Earth',
    bytes:railBytes,original:railBytes,saved:railBytes});
const rail=()=>studioProvinceRail(studioDoc('_RAIL.json').bytes);
const authored=rail(), levelAt=id=>rail().hubs.find(row=>row.p===id)?.l;
const added=20, earlier=22, capitalHub=18;
assert.ok(!world.capitals.includes(added)&&!world.capitals.includes(earlier)&&world.capitals.includes(capitalHub));
assert.equal(levelAt(added),undefined);
assert.equal(levelAt(earlier),1);
geometry.set(added,{points:[[1,1],[5,1],[5,5],[1,5]]});
if(process.env.STUDIO_HUB_ARTIFACTS){
    const map=process.env.STUDIO_HUB_MAP;
    for(const id of [added,earlier,capitalHub]){
        const row=globalMapRecord(new Uint8Array(fs.readFileSync(map+'/'+id)),'Province_GameData2').root;
        geometry.set(id,{points:globalMapCoordinates(row)});
    }
}
const exportHubs=name=>{
    if(!process.env.STUDIO_HUB_ARTIFACTS)return;
    const folder=process.env.STUDIO_HUB_ARTIFACTS+'/'+name;
    fs.mkdirSync(folder,{recursive:true});
    for(const suffix of ['','_RAIL.json'])fs.writeFileSync(folder+'/kaissreich'+suffix,studioDoc(suffix).bytes);
};
install(studioProvinceHubEdit([earlier,added],3,3));
assert.deepEqual([levelAt(earlier),levelAt(added)],[3,3]);
assert.deepEqual(rail().rails,authored.rails);
assert.deepEqual(arrayValues(mapField('supplyHubs').get(added)).slice(0,2),[1,3]);
exportHubs('added');
install(studioProvinceHubEdit([earlier,added],0,3));
assert.deepEqual([levelAt(earlier),levelAt(added)],[undefined,undefined]);
assert.ok(!mapField('supplyHubs').has(earlier)&&!mapField('supplyHubs').has(added));
install(studioProvinceHubEdit([capitalHub],3,3));
install(studioProvinceHubEdit([capitalHub],0,1));
assert.equal(levelAt(capitalHub),1);
assert.deepEqual(arrayValues(mapField('supplyHubs').get(capitalHub)).slice(0,2),[1,3]);
const shown=studioProvinceHubLevels(world,mapField('supplyHubs'),rail());
assert.deepEqual([shown.level(capitalHub),shown.range(capitalHub),shown.level(added),shown.range(added)],[1,3,0,0]);
exportHubs('removed');

const root=studioProvinceBuffGraph();
assert.equal(classId(root.root),'ProvinceBuffs_GameData');
assert.deepEqual(studioProvinceList(root.root,'lBuffs'),[]);
assert.deepEqual(studioProvinceList(root.root,'lRuntime'),[]);
const buff={ids:[site,owned],countries:[1],values:{sName:'自定义补给测试',iPopulation:10,sDescription:'测试',
    bShowIcon:true,iOwnershipRule:2,systemOwnershipMode:3}};
install(studioProvinceBuffRow(root,-1,buff,studioProvinceWorld()));
let buffRow=read('_PB','lBuffs')[0];
assert.equal(val(buffRow,'sName'),'自定义补给测试');
assert.deepEqual(values(of(buffRow,'lProvinces')),[site,owned]);
assert.deepEqual(values(of(buffRow,'lAuthoredOwner')),[world.owners[site],0]);
assert.equal(mapEntries(get(buffRow,'systemOwnerTags')).get(site).s,studioProvinceMainTag(world.tags[world.owners[site]-1]));
assert.equal(val(buffRow,'iPopulation'),10);
const oldId=val(buffRow,'sStableId');
const customTags=[...world.tags];
customTags[world.owners[site]-1]=' xyz_新政_试验 ';
install(studioProvinceBuffRow(studioGraph('_PB'),-1,{...buff,countries:[world.owners[site]],values:{sName:'自定政府锚点',systemOwnershipMode:3}},
    {...studioProvinceWorld(),tags:customTags}));
const customBuff=read('_PB','lBuffs')[1];
assert.equal(mapEntries(get(customBuff,'systemOwnerTags')).get(site).s,'xyz');
assert.deepEqual(of(customBuff,'lStrictOwnerTags').map(item=>item.s),['xyz']);
assert.equal(studioProvinceMainTag(' _local '),'_local');
install(studioProvinceBuffRow(studioGraph('_PB'),1,null,studioProvinceWorld()));
install(studioProvinceBuffRow(studioGraph('_PB'),-1,{...buff,values:{sName:'第二效果'}},studioProvinceWorld()));
assert.throws(()=>studioProvinceBuffRow(studioGraph('_PB'),-1,buff,studioProvinceWorld()),/最多设置 2/);
install(studioProvinceBuffRow(studioGraph('_PB'),1,null,studioProvinceWorld()));
buffRow=read('_PB','lBuffs')[0];
assert.equal(val(buffRow,'sStableId'),oldId);
assert.equal(read('_PB','lRuntime').length,0);
assert.deepEqual(values(read('_W','lWastelandProvincesIDs')),wastes);

const statsKeys=[...studioProvinceStatsFields.keys()];
assert.equal(studioProvinceStatsEdit([site],'fort',0,'clear',6596).size,0);
for(const field of statsKeys)install(studioProvinceStatsEdit([site],field,0,'set',6596));
const stats=studioProvinceStatsDocument(6596);
assert.deepEqual(Object.keys(stats.provinces),['1537']);
assert.deepEqual(stats.provinces[site],Object.fromEntries(statsKeys.map(key=>[key,0])));
assert.equal(studioProvinceStatsEdit([site],'happiness',0,'set',6596).size,0);
assert.throws(()=>studioProvinceStatsEdit([site],'port',21,'set',6596),/number/);
assert.throws(()=>studioProvinceStatsEdit([site],'population',0.5,'set',6596),/number/);
install(studioProvinceStatsEdit([site,owned],'development',1.25,'set',6596));
install(studioProvinceStatsEdit([site],'economy',0,'clear',6596));
assert.equal(studioProvinceStatsDocument(6596).provinces[site].population,0);
assert.equal(studioProvinceStatsDocument(6596).provinces[site].economy,undefined);
assert.ok(studioUndo());
assert.equal(studioProvinceStatsDocument(6596).provinces[site].economy,0);
assert.equal(studioProvinceStatsDocument(6596).provinces[owned].development,1.25);
if(process.env.AOC2_NATIVE_STATS_OUTPUT){
    fs.writeFileSync(process.env.AOC2_NATIVE_STATS_OUTPUT,studioDoc('_PROVINCES.json').bytes);
}
if(process.env.AOC2_NATIVE_STATS_INPUT){
    const bytes=new Uint8Array(fs.readFileSync(process.env.AOC2_NATIVE_STATS_INPUT));
    install(new Map([['_PROVINCES.json',bytes]]));
    const reopened=studioProvinceStatsDocument(6596).provinces;
    assert.deepEqual(reopened[1537],Object.fromEntries(statsKeys.map(key=>[key,key==='development'?1.25:0])));
    assert.deepEqual(reopened[1822],Object.fromEntries(statsKeys.map(key=>[key,key==='development'?.75:0])));
    assert.equal(reopened[2],undefined);
    console.log('PASS workbench opens the native saved sidecar and preserves explicit zero');
}
console.log('PASS native W, PD, A, C, resources, supply geometry, PB, sparse province stats and undo');
"""
        with tempfile.TemporaryDirectory() as directory:
            script = Path(directory) / "probe.cjs"
            modules = "\n".join(path.read_text(encoding="utf-8") for path in (PROJECT, MODULE, PRESETS, MAP))
            bridge = "\nconst projectAPI={};\n"
            script.write_text(helpers(events_html()) + bridge + modules + fixture, encoding="utf-8")
            subprocess.run(["node", str(script), str(SCENARIO)], check=True)


if __name__ == "__main__":
    unittest.main()
