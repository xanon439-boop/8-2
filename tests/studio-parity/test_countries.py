import base64
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "assets/map/Earth/scenarios/kaissreich"
STUDIO = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"


def studio_source():
    with ZipFile(STUDIO) as archive:
        html = archive.read("assets/studio.html").decode("utf-8")
    iframe = re.search(r'<script id="page-events" type="application/octet-stream">([^<]+)</script>', html)
    return base64.b64decode(iframe[1], validate=True).decode("utf-8")


class CountryFilesTest(unittest.TestCase):
    def test_middle_slot_preserves_remaining_native_references(self):
        html = studio_source()
        wire = html[html.index("const Wire=(()=>{"):html.index("function fileModel(")]
        wire += html[html.index("function mapEntries("):html.index("function applyBatch(")]
        wire += html[html.index("function primitive("):html.index("\n",html.index("function primitive("))] + "\n"
        sample = re.search(r"schemaBytes=Uint8Array.from\(atob\('([^']+)'\)", html)[1]
        helpers = r"""
const assert = require('node:assert/strict'), fs = require('node:fs');
const source = process.argv[2], folder = process.argv[3], project = 'kaissreich';
const schema=Wire.parse(Buffer.from(STUDIO_SCHEMA,'base64'));
const classId=o=>o.d.name.split('.').pop();
const hasField=(o,k)=>!!o?.parts?.some(p=>Object.hasOwn(p.vals,k));
const optionalField=(o,k)=>hasField(o,k)?val(o,k):'';
const jsonObject=o=>o && typeof o==='object' && !Array.isArray(o);
function jsonDocument(bytes) {return JSON.parse(new TextDecoder().decode(bytes).replace(/^[ \t]*\/\/[^\r\n]*/gm,''))}
function intValue(g, n) {
  const node=Wire.instantiate(g.descs.get('java.lang.Integer')||schema.descs.get('java.lang.Integer'));
  int(node,'value',n);
  return node;
}
const boxed=n=>intValue(schema,n);
function encodeNum(kind,value) {
  assert.equal(kind,'F');
  const bytes=new Uint8Array(4);new DataView(bytes.buffer).setFloat32(0,value);return bytes;
}
function nativeNode(className, fields) {
  const node=Wire.instantiate(schema.descs.get(P+className));
  for (const [field,value] of Object.entries(fields)) {
    if (typeof value==='number') int(node,field,value);
    else set(node,field,typeof value==='string'?str(value):value);
  }
  return node;
}
function nativeList(rows) {
  const node=Wire.instantiate(schema.descs.get('java.util.ArrayList'));
  node.parts.at(-1).ann=[{t:119,b:number('I',0)}]; items(node,rows);
  return node;
}
const docs=new Map();
for (const rel of fs.readdirSync(source)) {
  if (!rel.startsWith(project)) continue;
  const bytes=fs.readFileSync(source+'/'+rel);
  docs.set(rel.slice(project.length),{bytes,original:bytes});
}
for (const rel of fs.readdirSync(source+'/events')) {
  const bytes=fs.readFileSync(source+'/events/'+rel);
  docs.set('events/'+rel.slice(project.length),{bytes,original:bytes});
}
const studioDoc=key=>docs.get(key);
const studioGraph=key=>Wire.parse(studioDoc(key).bytes);
const studioReference=()=>null;
const studioName=(suffix,tag)=>suffix.startsWith('events/')?'events/'+tag+suffix.slice(7):tag+suffix;
const studioScenarioArchivePath=name=>name;
const projectScope={tag:project};
const archive={folder:project+'/',tag:project,entries:[
  ...fs.readdirSync(source), ...fs.readdirSync(source+'/events').map(name=>'events/'+name),
].map(name=>({name:project+'/'+name}))};
const studioRuleExportFor=()=>archive;
let commits=0;
function studioSaveMany(changes, options={}) {
  for (const [key,bytes] of changes) docs.set(key,{...docs.get(key),bytes});
  if(options.countrySlots) {
    studioDoc('').countrySlots=options.countrySlots;
    studioDoc('').countryRequired=options.required;
  }
  commits++;
}
function fixture(key) {
  const root=studioGraph(key).root;
  const flush=()=>{const bytes=Wire.pack(root); docs.set(key,{bytes,original:docs.get(key).original})};
  return {root,flush};
}
const ints=(root,key)=>of(root,key).map(node=>val(node,'value'));
"""
        case = r"""
const count=of(studioGraph('').root,'lCivsTags').length;
const removed=97;
const before=of(studioGraph('').root,'lCivsTags').map(node=>node.s);
assert.equal(before[removed-1],'PAL_威');
const diplomacy=fixture('_D');
const alliances=of(diplomacy.root,'lAlliances');
assert(alliances.length);
const alliance=alliances.at(-1);
const memberField='lCivs';
replace(alliance,memberField,[boxed(2),boxed(removed),boxed(removed+3)]);
diplomacy.flush();

const hre=fixture('_HRE');
replace(hre.root,'lPrinces',[boxed(removed-1),boxed(removed),boxed(removed+1)]);
replace(hre.root,'lElectors',[boxed(0),boxed(1),boxed(2)]);
replace(hre.root,'lVotesFor',[boxed(removed+1),boxed(removed-1),boxed(removed)]);
int(hre.root,'iElectorsSize',3);int(hre.root,'iPrincesSize',3);int(hre.root,'iEmperorID',2);
hre.flush();

const newEvent=(tag,id,other)=>{
  const condition=nativeNode('Event_Conditions_CivExist',{iCivID:other});
  const trigger=nativeNode('Event_Trigger',{lConditions:nativeList([condition])});
  const outcome=nativeNode('Event_Outcome_IncreaseRelation',{iCivID:other,iCivID2:id,iValue:10});
  const decision=nativeNode('Event_Decision',{lOutcomes:nativeList([outcome])});
  return nativeNode('Event_GameData',{sEventTag:tag,iCivID_Recipient:id,lTriggers:nativeList([trigger]),lDecisions:nativeList([decision])});
};
const eventDoc=fixture('events/_E');
replace(eventDoc.root,'lEvents',[newEvent('gone',removed,removed+1),newEvent('keep',removed+1,removed)]);
int(eventDoc.root,'iEventsSize',2);eventDoc.flush();

const owners=studioGraph('_PD').root;
const ownerBefore=ints(owners,'lProvinceOwners');
const conditional=studioGraph('');
archive.partial=true;
assert.throws(()=>studioCountryRemove(conditional,owners,before[0],1),/完整剧本/);
archive.partial=false;
const population=studioDoc('_Zetvl');
assert(population);
docs.delete('_Zetvl');
assert.throws(()=>studioCountryRemove(conditional,owners,before[0],1),/恢复原稿 _Zetvl/);
docs.set('_Zetvl',population);
assert.throws(()=>studioCountryRemove(conditional,owners,before[0],1),/脚本或事件引用/);
assert.equal(commits,0);
studioCountryRemove(studioGraph(''),owners,before[removed-1],removed);
assert.equal(commits,1);
assert.equal(studioCountrySlots().length,count);
assert.deepEqual(studioCountrySlots().slice(removed-2,removed+1),[96,0,97]);
const after=of(studioGraph('').root,'lCivsTags').map(node=>node.s);
assert.deepEqual(after,before.filter((_,i)=>i!==removed-1));
const ownerAfter=ints(studioGraph('_PD').root,'lProvinceOwners');
assert.deepEqual(ownerAfter,ownerBefore.map(id=>id===removed?0:id>removed?id-1:id));
const nextHre=studioGraph('_HRE').root;
assert.deepEqual(ints(nextHre,'lPrinces'),[96,97]);
assert.deepEqual(ints(nextHre,'lElectors'),[0,1]);
assert.deepEqual(ints(nextHre,'lVotesFor'),[97,97]);
assert.equal(val(nextHre,'iEmperorID'),1);
assert.deepEqual(ints(of(studioGraph('_D').root,'lAlliances').at(-1),'lCivs'),[2,99]);
const nextEvents=studioGraph('events/_E').root;
assert.equal(val(nextEvents,'iEventsSize'),1);
const [remaining]=of(nextEvents,'lEvents');
assert.equal(val(remaining,'iCivID_Recipient'),97);
assert.equal(val(of(of(remaining,'lTriggers')[0],'lConditions')[0],'iCivID'),-1);
const [applied]=of(of(remaining,'lDecisions')[0],'lOutcomes');
assert.deepEqual([val(applied,'iCivID'),val(applied,'iCivID2')],[-1,97]);
for (const key of ['_PD','_D','_HRE','events/_E','_C','_Zetvl']) assert(studioDoc('').countryRequired.includes(key),key);
assert.deepEqual(ints(studioGraph('').root,'lCivsCapitals').length,count-1);
const neutral=ownerAfter.findIndex((id,i)=>id===0&&ownerBefore[i]===removed);
const g=studioGraph('');
studioCountryAppend(g,of(g.root,'lCivsTags'),studioGraph('_PD').root,'NEW_威',neutral);
assert.deepEqual(studioCountrySlots().slice(removed-2,removed+1),[96,0,97]);
const main=studioGraph('').root;
assert.equal(of(main,'lCivsTags').at(-1).s,'NEW_威');
assert.equal(ints(main,'lCivsCapitals').at(-1),neutral);
assert.equal(of(main,'initialCountrySetup').at(-1),null);
assert.equal(ints(studioGraph('_PD').root,'lProvinceOwners')[neutral],count);
assert.equal(studioCountryTag('GER_保',of(main,'lCivsTags'),new Map([['_保','']]),0),'GER_保');
assert.throws(()=>studioCountryTag('GER_保',of(main,'lCivsTags'),new Map([['_保','']])),/已经存在/);
assert.throws(()=>studioCountryProvince(String(neutral),of(studioGraph('_PD').root,'lProvinceOwners'),
  ints(main,'lCivsCapitals'),1,false),/另一国首都/);
fs.writeFileSync(folder+'/main',studioDoc('').bytes);
fs.writeFileSync(folder+'/_HRE',studioDoc('_HRE').bytes);
fs.writeFileSync(folder+'/mapping.json',JSON.stringify(studioCountrySlots()));
"""
        with tempfile.TemporaryDirectory(prefix="studio-country-") as directory:
            source = ROOT / "tools/studio-parity/countries.js"
            script = Path(directory) / "case.cjs"
            script.write_text(
                wire + "\nconst STUDIO_SCHEMA=" + repr(sample) + ";\n" + helpers
                + source.read_text(encoding="utf-8") + case, encoding="utf-8",
            )
            result = subprocess.run(
                ["node", str(script), str(ASSETS), directory], capture_output=True, text=True,
            )
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
