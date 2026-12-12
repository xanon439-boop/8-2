#!/usr/bin/env python3
"""Check the browser controls against the workbench codec and released game streams."""
import base64
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[2]
APK = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"
SOURCE = ROOT / "tools/studio-parity/settings.js"
SCENARIO_RULES = ROOT / "tools/studio-parity/scenario_rules.js"
PRESETS = ROOT / "tools/studio-parity/global_presets.js"
NAVIGATION = ROOT / "tools/studio-parity/navigation.js"
SCENARIO = ROOT / "assets/map/Earth/scenarios/kaissreich"


def helpers():
    with zipfile.ZipFile(APK) as archive:
        text = archive.read("assets/studio.html").decode("utf-8")
    embedded = re.search(
        r'<script id="page-events" type="application/octet-stream">([^<]+)</script>', text
    )
    if not embedded:
        raise AssertionError("Original workbench Wire codec is missing")
    events = base64.b64decode(embedded.group(1)).decode("utf-8")
    navigation = NAVIGATION.read_text(encoding="utf-8")
    return (
        events[events.index("const Wire="):events.index("function fileModel")]
        + navigation[navigation.index("function studioEditorCountry"):navigation.index("function studioCountryLinks")]
    )


PROBE = r"""
const fs = require('node:fs');
const assert = require('node:assert/strict');
const file = process.argv[2] + '/kaissreich';
const docs = new Map(['', '_INFO.json', '_Zetvl', '_PD'].map(key => {
  const bytes = fs.readFileSync(file + key);
  return [key, {bytes, original: bytes, saved: bytes}];
}));
const commits = [];
const geometry = new Map();
const studioEncoder = new TextEncoder(), studioDecoder = new TextDecoder();
const num = (x,low,high,integer) => studioSettingsData.numeric(x,'开局值',low,high,integer);
const studioDoc = suffix => docs.get(suffix);
const studioGraph = suffix => Wire.parse(studioDoc(suffix).bytes);
const ageNames = ['AgeofCivilizations','AgeofExpansion','AgeofDarkness','AgeofFeudalism','AgeofDiscovery',
  'AgeofRevolution','AgeofIndustrialisation','AgeofImperialism','AgeofConflict','AgeofBrinkmanship',
  'AgeofInformation','AgeofTomorrow'];
const studioReference = path => ({
  'game/Ages.json': process.env.STUDIO_AGES_REFERENCE ? fs.readFileSync(process.env.STUDIO_AGES_REFERENCE)
    : new TextEncoder().encode('{Age:[\n'+ageNames.map(Name=>'{Name:"'+Name+'",},').join('\n')+'\n],}'),
  'game/pallets_of_civs_colors/Age_of_Civilizations': new TextEncoder().encode('test-standard;test-new;')
})[path];
function studioSaveMany(writes) {
  commits.push([...writes.keys()]);
  for (const [suffix, bytes] of writes) docs.set(suffix, {...studioDoc(suffix), bytes});
}
const studioSave = (suffix, bytes) => studioSaveMany(new Map([[suffix, bytes]]));
class Element {
  constructor(tag, text = '') {
    this.tag = tag;
    this.textContent = text;
    this.children = [];
    this.attributes = {};
    this.dataset = {};
  }
  setAttribute(key, value) { this.attributes[key] = value; }
  closest(selector) {
    assert.equal(selector, 'dialog.studio-parity');
    for (let node = this; node; node = node.parentElement) {
      if (node.tag === 'dialog' && node.className === 'studio-parity') return node;
    }
    return null;
  }
  get value() { return this.wireValue ?? this.options[0]?.value ?? ''; }
  set value(value) { this.wireValue = String(value ?? ''); }
  get options() { return this.tag === 'select' ? this.children : []; }
  replaceChildren(...children) { this.children = children; }
}
function el(tag, parent, text) {
  const node = new Element(tag, text);
  node.parentElement = parent;
  parent.children.push(node);
  return node;
}
function editorPanel() {
  const dialog = new Element('dialog');
  dialog.className = 'studio-parity';
  return el('section', dialog);
}
function btn(parent, text, operation) {
  const node = el('button', parent, text);
  node.onclick = operation;
  return node;
}
const walk = function* (node) {
  yield node;
  for (const child of node.children) if (!child.hidden) yield* walk(child);
};
const find = (panel, predicate) => {
  const node = [...walk(panel)].find(predicate);
  assert(node, 'missing rendered control');
  return node;
};
const field = (panel, label) => find(panel, node => node.attributes['aria-label'] === label);
const button = (panel, title) => find(panel, node => node.tag === 'button' && node.textContent === title);
const statusOf = panel => find(panel, node => node.attributes.role === 'status');

async function probe() {
  const data = studioSettingsData;
  const original = studioGraph('');
  const tags = data.countries(original);
  const caps = of(original.root, 'lCivsCapitals').map(row => val(row, 'value'));
  const startingMoney = data.countryValue(original, 'lStartingMoney', 1, 'I');
  const infoBefore = data.metadata(docs.get('_INFO.json').bytes);
  const settings = editorPanel();
  studioSettings(settings, '剧本设置');
  const availableAges = field(settings, '从游戏纪元表选择');
  assert.deepEqual(availableAges.options.map(option=>option.textContent),ageNames);
  assert.equal(globalPresetData.gameJSON(new TextEncoder().encode('{Name:"https://example.org/,]",}')).Name,
    'https://example.org/,]');
  const minimal = '{Data_Scenario_Info:[{Year:1440, // 旧版作者资料\n' +
    'extension:{id:900719925474099312345, label:Legacy text,},},],}';
  assert.equal(new TextDecoder().decode(data.patchMetadata(new TextEncoder().encode(minimal),
    new Map([['iEventSize', 0]]))), minimal.replace('Legacy text,},', 'Legacy text,}, "iEventSize": 0,'));
  field(settings, '剧本名称').value = '  开局验证  ';
  field(settings, '作者').value = '制作者';
  field(settings, 'Wiki').value = 'https://example.org/wiki';
  field(settings, '年份').value = 1940;
  field(settings, '月份').value = 2;
  field(settings, '日期').value = 29;
  field(settings, '纪元 ID').value = 9;
  field(settings, '起始资金').value = 43321;
  field(settings, '起始经济').value = 123123;
  field(settings, '起始人口').value = 445678;
  field(settings, '首都起始兵力').value = 119;
  field(settings, '中立省份兵力').value = 77;
  field(settings, '人口增长修正（%）').value = -42.5;
  field(settings, '经济增长修正（%）').value = 20;
  field(settings, '疾病死亡率修正（%）').value = -20;
  field(settings, '殖民所需科技（%）').value = 25;
  field(settings, '允许殖民荒地').checked = true;
  field(settings, '允许殖民中立省份').checked = false;
  field(settings, '颜色调色板').value = 'test-new';
  field(settings, '制造宣称所需回合').value = 73;
  await button(settings, '应用剧本设置').onclick();
  assert.equal(commits.length, 0);
  assert.match(statusOf(settings).textContent, /日期/);
  field(settings, '日期').value = 28;
  field(settings, '纪元 ID').value = 12;
  await button(settings, '应用剧本设置').onclick();
  assert.equal(commits.length, 0);
  assert.match(statusOf(settings).textContent, /纪元/);
  availableAges.value = 9;
  availableAges.onchange();
  assert.equal(field(settings, '纪元 ID').value,'9');
  await button(settings, '应用剧本设置').onclick();
  assert.deepEqual(commits, [['_INFO.json', '']]);

  const revisedInfo = data.metadata(docs.get('_INFO.json').bytes);
  assert.deepEqual(revisedInfo.row, {
    ...infoBefore.row, Name:'开局验证', Author:'制作者', Wiki:'https://example.org/wiki',
    Year:1940, Month:2, Day:28, Age:9,
  });
  const edited = studioGraph('');
  assert.equal(data.numberAt(edited.root, 'iStartingMoney', 'I'), 43321);
  assert.equal(data.numberAt(edited.root, 'iStartingEconomy', 'I'), 123123);
  assert.equal(data.numberAt(edited.root, 'iStartingPopulation', 'I'), 445678);
  assert.equal(data.numberAt(edited.root, 'iStartingArmyInCapitals', 'I'), 119);
  assert.equal(data.numberAt(edited.root, 'iNeutralArmy', 'I'), 77);
  assert.equal(data.numberAt(edited.root, 'iPopulationGrowthRate_Modifier', 'F'), Math.fround(-.425));
  assert.equal(data.numberAt(edited.root, 'iEconomyGrowthRate_Modifier', 'F'), Math.fround(.20));
  assert.equal(data.numberAt(edited.root, 'iDiseasesDeathRate_Modifier', 'F'), Math.fround(-.20));
  assert.equal(data.numberAt(edited.root, 'COLONIZATION_TECH_LEVEL', 'F'), .25);
  assert.equal(data.numberAt(edited.root, 'COLONIZATION', 'Z'), true);
  assert.equal(data.numberAt(edited.root, 'ENABLE_COLONIZATION_NEUTRAL_PROVINCES', 'Z'), false);
  assert.equal(val(edited.root, 'ACTIVE_PALLET_OF_COLORS_TAG'), 'test-new');
  assert.equal(data.numberAt(data.globalRules(edited), 'claimBaseTurns', 'I'), 73);
  assert.equal(data.numberAt(data.globalRules(edited), 'clock390', 'Z'), true);

  const country = el('section', settings.parentElement);
  studioSettings(country, '国家开局');
  field(country, '省份开局幸福度（%）').value = 52;
  field(country, '国家起始资金（留空继承全局）').value = '';
  field(country, '政治稳定度（% ，留空沿用默认）').value = 37.5;
  field(country, '国家开局人口总量（留空沿用省份分布）').value = 900000;
  await button(country, '应用此国开局修改').onclick();
  assert.equal(commits.length, 2, statusOf(country).textContent);
  let after = studioGraph('');
  assert.equal(data.countryValue(after, 'lHappiness', 0, 'I'), 52);
  assert.equal(data.countryValue(after, 'lStartingMoney', 0, 'I'), -999999);
  assert.equal(data.countryValue(after, 'lStartingMoney', 1, 'I'), startingMoney);
  assert.equal(data.countrySetupValue(after, 0, 'initialStability370', 'F', null), .375);
  assert.equal(data.countrySetupValue(after, 0, 'population398e', 'I', null), 900000);
  assert.deepEqual(data.countries(after), tags);
  assert.deepEqual(of(after.root, 'lCivsCapitals').map(row => val(row, 'value')), caps);
  assert.deepEqual(of(after.root, 'lTechnologyLevels').map(row => data.numberAt(row, 'value', 'F')),
    of(original.root, 'lTechnologyLevels').map(row => data.numberAt(row, 'value', 'F')));

  const countryList = field(country, '国家');
  countryList.value = 3;
  countryList.onchange();
  field(country, '大洲或分区 ID').value = 8;
  field(country, '该分区科技（%）').value = 601;
  await button(country, '应用分区科技').onclick();
  assert.equal(commits.length, 2);
  field(country, '该分区科技（%）').value = 155;
  await button(country, '应用分区科技').onclick();
  assert.deepEqual(data.continents(studioGraph(''), 3), [[8, 155]]);
  await button(country, '移除此分区覆盖').onclick();
  assert.deepEqual(data.continents(studioGraph(''), 3), []);
  const provinceId = field(country, '出生人口省份 ID');
  const currentZ = studioGraph('_Zetvl');
  const countryScales = Wire.pack(get(currentZ.root,'initPopulations'));
  const beforeCores = Wire.pack(get(currentZ.root, 'provinceCores'));
  const count = of(studioGraph('_PD').root, 'lProvinceOwners').length;
  provinceId.value = count;
  await button(country, '应用该省倍率').onclick();
  assert.equal(commits.length, 4);
  for (const id of [1, 930]) {
    provinceId.value = id;
    field(country, '该省出生人口倍率（%）').value = 350;
    await button(country, '应用该省倍率').onclick();
    assert.equal(studioProvinceStatsDocument(count).provinces[id].populationScale,350);
    assert.deepEqual(commits.at(-1), ['_PROVINCES.json']);
    field(country, '该省出生人口倍率（%）').value = '';
    await button(country, '读取该省倍率').onclick();
    assert.equal(field(country, '该省出生人口倍率（%）').value,'350');
    await button(country, '恢复该省默认倍率').onclick();
    assert.equal(studioProvinceStatsDocument(count).provinces[id],undefined);
    assert.deepEqual(Wire.pack(get(studioGraph('_Zetvl').root,'initPopulations')),countryScales);
  }
  field(country, '国家倍率记录').value = '1';
  field(country, '该国出生人口倍率（%）').value = '350';
  await button(country, '应用国家倍率').onclick();
  const updated = studioGraph('_Zetvl');
  assert.equal(data.numberAt(data.countryScales(updated).rows.find(row=>row[0]===1)[2],'value','F'),3.5);
  assert.deepEqual(Wire.pack(get(updated.root,'provinceCores')),beforeCores);
  await button(country, '移除该条倍率').onclick();
  assert(!data.countryScales(studioGraph('_Zetvl')).rows.some(row=>row[0]===1));

  // A legacy scenario with an absent country setup list obtains only the requested row.
  const legacy = studioGraph('');
  set(legacy.root, 'initialCountrySetup', null);
  const legacyGraph = Wire.parse(Wire.pack(legacy.root));
  data.putStability(legacyGraph, 3, .55);
  data.putPopulation(legacyGraph, 3, 230000);
  const reread = Wire.parse(Wire.pack(legacyGraph.root));
  assert.equal(data.countrySetupValue(reread, 3, 'initialStability370', 'F', null), Math.fround(.55));
  assert.equal(data.countrySetupValue(reread, 3, 'population398e', 'I', 0), 230000);
  assert.equal(data.countrySetupValue(reread, 0, 'population398e', 'I', 0), 0);
  console.log('PASS rendered settings, invalid input, real Wire save/reopen and parallel data preservation');
}
probe().catch(error => { console.error(error); process.exitCode = 1; });
"""


class StudioSettingsTest(unittest.TestCase):
    def test_rendered_editors(self):
        with tempfile.TemporaryDirectory() as work:
            probe = Path(work) / "settings.cjs"
            modules = (PRESETS, SOURCE, SCENARIO_RULES, SOURCE.with_name("provinces.js"))
            probe.write_text(helpers() + "\n".join(path.read_text(encoding="utf-8") for path in modules) + PROBE, encoding="utf-8")
            env = dict(os.environ)
            game_archive = env.get("STUDIO_GAME_ARCHIVE")
            if game_archive:
                with zipfile.ZipFile(game_archive) as game:
                    fixture = Path(work) / "Ages.json"
                    fixture.write_bytes(game.read("game/Ages.json"))
                    env["STUDIO_AGES_REFERENCE"] = str(fixture)
            subprocess.run(["node", str(probe), str(SCENARIO)], check=True, env=env)


if __name__ == "__main__":
    unittest.main()
