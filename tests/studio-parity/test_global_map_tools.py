#!/usr/bin/env python3
"""Round-trip native global map packages, routes, borders and map-print controls."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from playwright.sync_api import sync_playwright

from test_settings import ROOT, SCENARIO, helpers


MODULE = ROOT / 'tools/studio-parity'
CODEC_AND_TOOLS = helpers() + r"""
const classId = object => object.d.name.split('.').pop();
const optionalField = (object,name) => object.parts.some(part => Object.hasOwn(part.vals,name)) ? val(object,name) : undefined;
function primitive(bytes,type) {
  const view = new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
  return {I:()=>view.getInt32(0),S:()=>view.getInt16(0),F:()=>view.getFloat32(0),Z:()=>!!bytes[0]}[type]();
}
const sameBytes = (a,b) => a === b || !!(a && b && a.length===b.length && a.every((n,i)=>n===b[i]));
function assert(value, message) { if (!value) throw Error(message || 'assertion'); }
const encode = text => new TextEncoder().encode(text);
const decode = bytes => new TextDecoder().decode(bytes);
const base = 'map/Fixture', geom = base + '/data/provinces/', scale = base + '/data/scales/provinces/';
let commits = 0, delivery;
const fixtures = new Map();
const studioGlobal = {token:'view-0',prefix:'assets/',archive:{entries:new Map()}};
const globalArchiveName = path => studioGlobal.prefix + path;
const globalFiles = (prefix='') => [...fixtures.keys()].filter(path=>path.startsWith(prefix));
const globalRead = async path => fixtures.get(path) || null;
const globalWriteMany = async changes => {
  for (const [path,value] of changes) fixtures.set(path,value);
  studioGlobal.token = 'view-'+ ++commits;
  return true;
};
const studioExportKinds = {rebuiltResources:3,mapImage:4};
const studioExportLimitText = () => '';
const globalDeliver = async (blob,name,notice,dialog,kind) => {
  assert(dialog?.open && dialog.contains(notice),'delivery is bound to the open map editor');
  delivery = {blob,name,kind};
};
const studioDoc = () => null;
""" + '\n'.join((MODULE / name).read_text() for name in
                 ('settings.js','global_presets.js','global_zip.js','global_map.js','global_map_tools.js'))


FIXTURE = r"""
function fixture() {
  const province = globalMapDescriptor(P+'Province_GameData2',[
    ['I','iLevelOfPort'],['I','iPort_ShiftX'],['I','iPort_ShiftY'],
    ...['lNeighboringProvinces','lNeighboringSeaProvinces','lPointsX','lPointsY','lProvinceBorder']
      .map(name=>['L',name,'Ljava/util/List;']),
    ['L','provinceInfo','Lage/of/civilizations2/jakowski/lukasz/Province_Info_GameData3;']
  ]);
  const info = globalMapDescriptor(P+'Province_Info_GameData3',[
    ['F','fGrowthRate'],['I','iContinentID'],['I','iRegionID'],['I','iShiftX'],['I','iShiftY'],
    ['L','sTerrainTAG','Ljava/lang/String;']
  ]);
  const sea = [0,1,2];
  const neighbors = [[1,3,5],[0,2],[1,4,5],[0],[2],[]];
  const water = [[],[],[],[0],[2],[]];
  for (let id=0; id<neighbors.length; id++) {
    const row = Wire.instantiate(province), basic = Wire.instantiate(info);
    int(row,'iLevelOfPort',sea.includes(id)?-2:-1);
    set(row,'provinceInfo',basic);
    txt(basic,'sTerrainTAG','plains');
    globalMapWritePoints(row,[[id*4,0],[id*4+4,0],[id*4+4,8],[id*4,8]]);
    for (const [name,ids] of [['lNeighboringProvinces',neighbors[id]],['lNeighboringSeaProvinces',water[id]]]) {
      set(row,name,globalMapList(ids.map(value=>globalMapBox(value,true))));
    }
    set(row,'lProvinceBorder',globalMapList([]));
    fixtures.set(geom+id,Wire.pack(row));
  }
  fixtures.set(scale+'Age_of_Civilizations',encode('1;2;'));
  fixtures.set('game/terrain_types/Age_of_Civilizations',encode('plains;desert;'));
}
async function probeCore() {
  fixture();
  const d = globalMapToolData, source = globalMapSources()[0], map = await globalMapOpen(source);
  const route = d.seaRoutes(map,id=>map.attributes(id).sea);
  assert(route.size===1 && decode(route.get(base+'/data/sea_routes/0_2'))==='1,2','native route path and name');
  await globalWriteMany(route);
  const archive = globalMapReadPack(await d.dataPackage(map));
  assert(archive.gzip && archive.parts.size===6,'native data framing flag and count');
  for (const [id,compressed] of archive.parts) {
    const row = Wire.parse(await globalMapTransform(compressed,'gzip')).root;
    assert(classId(row)==='Province_GameData2' && globalMapCoordinates(row)[0][0]===id*4,'native geometry round trip');
  }
  fixtures.set(scale+'1/0',Uint8Array.of(11,12));
  fixtures.set(scale+'2/4',Uint8Array.of(21,22));
  const pack = await d.scalePack(map,2,id=>map.attributes(id).sea);
  const textures = globalMapReadPack(pack,true).parts;
  assert(textures.size===6 && textures.get(0)[1]===12 && textures.get(4)[1]===22 && textures.get(3).length===0,'native scale framing with ocean fallback');
  fixtures.set(scale+'provinces_2.pack',pack);
  fixtures.delete(scale+'2/4');
  assert(globalMapReadPack(await d.scalePack(map,2,()=>false),true).parts.get(4)[1]===22,'existing packed texture preserved');
  const patches = d.aoH3Rows(map,[{pid:4,tr:2,gr:50},{pid:3,tr:1,gr:100},{pid:5,tr:0,gr:0}],['','plains','desert']);
  assert(await map.commit(patches),'AoH3 conversion committed');
  const updated = await globalMapOpen(source);
  assert(updated.attributes(4).terrain==='desert' && updated.attributes(4).growth===.5,'converted terrain and growth');
  assert(updated.attributes(5).growth===Math.fround(.01),'AoH3 minimum growth');
  assert(updated.attributes(5).terrain==='' && updated.attributes(2).terrain==='plains','conversion preserves other provinces');
  try { d.aoH3Rows(map,[{pid:4,tr:2,gr:50},{pid:4,tr:1,gr:100}],['','plains','desert']); throw Error('accepted duplicate'); }
  catch(error) { assert(error.message.includes('重复')); }
  const ownerList = [0,0,0,1,1,2];
  const changes = await d.scenarioDerived(updated,['AAA','BBB'],[3,5],ownerList,true,true);
  await globalWriteMany(changes);
  assert(decode(fixtures.get(base+'/suggested_owners/3'))==='AAA;','native suggestion text');
  const border = Wire.parse(fixtures.get(base+'/data/predefined_borders/AAA')).root;
  const row = of(border,'lData')[0];
  assert(classId(border)==='PreDefined_Borders_GameData' && classId(row)==='PreDefined_Borders_Data_GameData');
  assert(val(row,'iCapitalProvinceID')===3 && of(row,'lProvinces').map(box=>val(box,'value')).join(',')==='3,4','native border stream');
  const duplicate = await d.scenarioDerived(updated,['AAA','BBB'],[3,5],ownerList,true,true);
  assert(!duplicate.size,'repeat generation preserves existing entries');
  const exported = await studioZip.open(await d.zipMap(base));
  assert(exported.entries.has('assets/'+base+'/data/predefined_borders/AAA'),'map changed paths inside ZIP');
  return updated;
}
"""


BROWSER = r"""
function el(type,parent,text='') {
  const result = document.createElement(type);
  result.textContent = text;
  parent.append(result);
  return result;
}
function btn(parent,label,action) {
  const result = el('button',parent,label);
  result.onclick = action;
  return result;
}
function select(parent,label,choices) {
  const result = el('select',el('label',parent,label));
  result.setAttribute('aria-label',label);
  for (const [value,title] of choices) result.add(new Option(title,value));
  return result;
}
function input(parent,label,value,_changed,type) {
  const result = el(type==='area' ? 'textarea' : 'input',el('label',parent,label));
  result.setAttribute('aria-label',label);
  if (type!=='area') result.type = type;
  if (type!=='file') result.value = value;
  return result;
}
async function browser() {
  const map = await probeCore(), d = globalMapToolData;
  const dialog = el('dialog',document.body);
  const panel = el('section',dialog);
  dialog.showModal();
  await globalMapTools(panel,'地图工具');
  const control = label=>panel.querySelector('[aria-label="'+label+'"]');
  const action = label=>[...panel.querySelectorAll('button')].find(button=>button.textContent===label).onclick();
  const message = () => panel.querySelector('[role=status]').textContent;
  const address = control('原版地图制作地址');
  const legacy = 'http://www.ageofcivilizationsgame.com/map_editor.html';
  assert(address.readOnly && address.value===legacy,'original official URL');
  assert(panel.querySelector('a').href===legacy && panel.querySelector('a').target==='_blank','browser target');
  let launched = 0;
  window.ScenarioDocuments = {openMapEditorHelp:()=>{launched++;}};
  panel.querySelector('a').click();
  assert(launched===1,'native browser dispatch');
  delete window.ScenarioDocuments;
  await action('复制地图制作地址');
  assert(address.selectionStart===0 && address.selectionEnd===legacy.length,'selectable URL');
  control('游戏比例').value = '2';
  control('重建省份编号（留空应用全部）').value = '0,4';
  await action('重建省份背景遮罩');
  assert(message().includes('已应用'),message());
  const pixels = await globalMapTransform(fixtures.get(scale+'2/4'),'deflate');
  const hdr = new DataView(pixels.buffer);
  assert(hdr.getInt32(0)===8 && hdr.getInt32(4)===16 && hdr.getInt32(8)===2,'LibGDX CIM header');
  assert(pixels[12]===255 && pixels[13]===255 && pixels.length===12+8*16*2,'real polygon luminance-alpha texture');
  await action('生成地图预览');
  assert(panel.querySelector('canvas')?.width===1600,message());
  await action('保存地图 PNG');
  assert(delivery.name==='Fixture-map.png' && delivery.kind===studioExportKinds.mapImage,'print export type');
  const bytes = new Uint8Array(await delivery.blob.arrayBuffer());
  assert(bytes.slice(0,8).join(',')==='137,80,78,71,13,10,26,10','actual browser PNG');
  await action('导出地图全局资源 ZIP');
  assert(delivery.name==='Fixture-global-resources.zip' && delivery.kind===studioExportKinds.rebuiltResources,'map archive type');
  assert((await studioZip.open(delivery.blob)).entries.has('assets/'+base+'/data/predefined_borders/AAA'),'real map ZIP');
  await action('生成省份数据包');
  assert(fixtures.has(base+'/data/Fixture.dat'),message());
  control('重建省份编号（留空应用全部）').value = '99';
  const count = commits;
  await action('重建省份背景遮罩');
  assert(commits===count && message().includes('不存在'),message());
  document.body.dataset.result = 'PASS';
}
browser().catch(error=>{document.body.dataset.result='FAIL';el('pre',document.body,error.stack);});
"""


class GlobalMapToolsTest(unittest.TestCase):
    def test_global_core_uses_released_scenario_owner_stream(self):
        with tempfile.TemporaryDirectory() as directory:
            test = Path(directory) / 'map-tools.cjs'
            test.write_text(CODEC_AND_TOOLS + FIXTURE + r"""
probeCore().then(() => {
  const fs = require('node:fs');
  const path = process.argv[2];
  const main = Wire.parse(fs.readFileSync(path));
  const tags = studioSettingsData.countries(main);
  const owners = globalMapToolData.parseOwners(fs.readFileSync(path+'_PD'),6596,tags.length);
  assert(owners.filter(Boolean).length === 6315,'released full owner count');
  console.log('PASS global maps, native streams and real opening owners');
}).catch(error=>{console.error(error);process.exitCode=1;});
""", encoding='utf-8')
            subprocess.run(['node',str(test),str(SCENARIO / 'kaissreich')],check=True)

    @unittest.skipUnless(shutil.which('chromium'), 'Chromium is needed for native canvas and PNG')
    def test_real_canvas_rebuild_and_print(self):
        with tempfile.TemporaryDirectory() as directory:
            test = Path(directory) / 'map-tools.html'
            test.write_text('<!doctype html><meta charset="utf-8"><body><script>' +
                            CODEC_AND_TOOLS + FIXTURE + BROWSER + '</script>', encoding='utf-8')
            with sync_playwright() as driver:
                browser = driver.chromium.launch(executable_path=shutil.which('chromium'),args=['--no-sandbox'])
                page = browser.new_page()
                page.set_content(test.read_text(encoding='utf-8'))
                page.wait_for_function('document.body.dataset.result',timeout=15000)
                self.assertEqual(page.locator('body').get_attribute('data-result'),'PASS',page.locator('body').inner_text())
                browser.close()


if __name__ == '__main__':
    unittest.main()
