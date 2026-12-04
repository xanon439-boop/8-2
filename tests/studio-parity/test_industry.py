#!/usr/bin/env python3
"""Round-trip the shipped industrial, factory, research and diplomacy Java objects."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_settings import PROBE, ROOT, SCENARIO, helpers


HARNESS = PROBE[:PROBE.index("async function probe")].replace(
    "['', '_INFO.json', '_Zetvl']",
    "['', '_INFO.json', '_Zetvl', '_PD', '_W']",
).replace(
    "  'game/Ages.json':",
    "  'frontline/research.json': fs.readFileSync(process.argv[3]),\n  'game/Ages.json':",
)

INDUSTRY = r"""
async function probeIndustry() {
  const m = studioSettingsData, d = studioIndustryData;
  const baseline = studioGraph('');
  const tags = m.countries(baseline);
  const country = 1;
  const provinces = d.readProvinces();
  const existingSites = new Set(d.sites(d.industry(baseline,country)).map(([id]) => id));
  const owned = provinces.owners.findIndex((owner,id) => owner === country && !provinces.waste.has(id) && !existingSites.has(id));
  const foreign = provinces.owners.findIndex((owner,id) => owner > 0 && owner !== country && !provinces.waste.has(id));
  assert(owned >= 0 && foreign >= 0);
  m.addField(baseline, m.packageName + 'ScenarioSetup$Data',
    m.entry('L','initialDiplomacyPoints','java.lang.Integer'), null);
  const oldSecondNation = Wire.pack(d.data(baseline, 2));
  const oldDiplomacy = docs.get('_PD').bytes;
  const view = editorPanel();
  studioSetEditorCountry(view, tags, 2);
  studioIndustry(view,'工业与法律');
  const countrySelector = field(view,'编辑国家');
  assert.equal(countrySelector.value,'2');
  countrySelector.value = '1';
  countrySelector.onchange();
  assert.equal(studioEditorCountry(view,tags),1);
  assert.equal(view.parentElement.studioCountry.tag,tags[0]);

  field(view,'基础战争支持度（%）').value = 64.5;
  field(view,'可用人力（留空沿用默认）').value = 7654321;
  field(view,'指定开局法案').checked = true;
  field(view,'开局经济法案').value = 2;
  field(view,'开局征兵法案').value = 3;
  field(view,'初始燃油').value = 245;
  field(view,'消费品修正（百分点）').value = -12.5;
  field(view,'自动修复使用产能（%）').value = 65;
  field(view,'初始国库（留空继承全局）').value = 99234;
  field(view,'初始外交点（留空沿用时代）').value = 55;
  field(view,'开局政治点数（PP）').value = 101;
  field(view,'开局政治稳定度（%）').value = 45;
  await button(view,'应用国家工业与法案').onclick();
  assert.equal(commits.length,1,statusOf(view).textContent);
  assert.equal(studioDoc('').original,view.parentElement.studioCountry.original);
  let graph = studioGraph(''), row = d.data(graph,country), state = d.industry(graph,country);
  assert.equal(m.numberAt(of(graph.root,'initialWarBases')[0],'value','F'),64.5);
  assert.equal(m.numberAt(get(row,'initialManpower'),'value','J'),7654321n);
  assert.equal(d.intValue(get(row,'initialDiplomacyPoints')),55);
  assert.equal(d.scalar(state,'initialEconomy','I'),2);
  assert.equal(d.scalar(state,'initialConscription','I'),3);
  assert.equal(d.scalar(state,'scenarioLaws','Z'),true);
  assert.equal(d.scalar(state,'stock','D'),245);
  assert.equal(d.scalar(state,'consumerOffset','D'),-.125);
  assert.equal(d.scalar(state,'repairShare','D'),.65);
  assert.equal(d.scalar(state,'politicalPointsEncoded','I'),1011);
  assert.equal(m.countryValue(graph,'lStartingMoney',0,'I'),99234);
  assert.equal(m.countrySetupValue(graph,0,'initialStability370','F'),Math.fround(.45));

  field(view,'工业省份 ID').value = foreign;
  field(view,'工业槽位').value = 8;
  field(view,'此省民工').value = 2;
  field(view,'此省军工').value = 3;
  field(view,'工厂完整度统一为（%）').value = 74;
  field(view,'工厂生产效率统一为（%）').value = 80;
  await button(view,'应用省份工厂').onclick();
  assert.equal(commits.length,1);
  assert.match(statusOf(view).textContent,/该国/);
  field(view,'工业省份 ID').value = owned;
  field(view,'工业槽位').value = 4;
  await button(view,'应用省份工厂').onclick();
  assert.equal(commits.length,1);
  assert.match(statusOf(view).textContent,/工业槽位/);
  field(view,'工业槽位').value = 8;
  await button(view,'应用省份工厂').onclick();
  assert.equal(commits.length,2,statusOf(view).textContent);
  let site = d.sites(d.industry(studioGraph(''),country)).find(([key]) => key===owned)[1];
  assert.equal(val(site,'controller'),country);
  assert.equal(val(site,'slotBase292'),0);
  assert.equal(d.factories(site).filter(d.isMilitary).length,3);
  assert.equal(d.factories(site).filter(factory => !d.isMilitary(factory)).length,2);
  assert(d.factories(site).every(factory => val(factory,'health')===.74 && val(factory,'efficiency')===.8));
  field(view,'本国民工总数').value = Number(field(view,'本国民工总数').value) + 1;
  field(view,'本国工厂生产效率统一为（%）').value = 81;
  await button(view,'应用国家工厂总数').onclick();
  assert.equal(commits.length,3,statusOf(view).textContent);

  field(view,'步兵装备').value = 2026;
  field(view,'燃油').value = 345;
  await button(view,'应用分类库存').onclick();
  graph = studioGraph(''); row = d.data(graph,country); state = d.industry(graph,country);
  assert.equal(d.arrayValues(get(row,'initialEquipment'),'D')[0],2026);
  assert.equal(d.arrayValues(get(row,'initialEquipment'),'D')[5],345);
  assert.equal(val(state,'stock'),345);

  const currentResearch = d.research(graph,country);
  const projectSelect = field(view,'选择科研项目');
  const rawCatalog = fs.readFileSync(process.argv[3], 'utf8');
  const projects = JSON.parse(rawCatalog.replace(/^\s*\/\/[^\n]*$/gm,'')).projects;
  const begin = projects.find(item=>!currentResearch.done.includes(item.id) && !item.prereq?.length);
  assert(begin);
  projectSelect.value = begin.id;
  await button(view,'标记完成').onclick();
  const next = projects.find(item=>item.id!==begin.id && !currentResearch.done.includes(item.id)
    && !currentResearch.running.includes(item.id) && !item.prereq?.length);
  assert(next);
  projectSelect.value = next.id;
  field(view,'初始科研槽位').value = 6;
  const beforeInvalidResearch = commits.length;
  await button(view,'应用开局科研').onclick();
  assert.equal(commits.length, beforeInvalidResearch);
  field(view,'初始科研槽位').value = 5;
  await button(view,'加入启动队列').onclick();
  await button(view,'应用开局科研').onclick();
  const re = d.research(studioGraph(''),country);
  assert.equal(re.slots,5,statusOf(view).textContent);
  assert(re.done.includes(begin.id));
  assert(re.running.includes(next.id));

  const wars = el('section', view.parentElement);
  studioIndustry(wars,'战争与和会');
  assert.equal(field(wars,'编辑国家').value,'1');
  field(wars,'投降所需领土损失（%）').value = 67;
  field(wars,'和谈最多跳过次数').value = 6;
  await button(wars,'应用战争与和会规则').onclick();
  let rules = m.globalRules(studioGraph(''));
  assert.equal(val(rules,'capitulationThreshold'),.67);
  assert.equal(val(rules,'peaceMaxPasses'),6);
  field(wars,'宣称目标').value = 2;
  field(wars,'宣称所需回合').value = 20;
  field(wars,'宣称已推进回合').value = 21;
  field(wars,'宣称剩余有效回合（-1 为未到期）').value = 43;
  const beforeClaim = commits.length;
  await button(wars,'保存进行中宣称').onclick();
  assert.equal(commits.length,beforeClaim);
  field(wars,'宣称已推进回合').value = 7;
  await button(wars,'保存进行中宣称').onclick();
  row = d.data(studioGraph(''),country);
  assert(of(row,'initialClaimTargets').map(d.intValue).includes(2));
  assert.deepEqual(d.arrayValues(d.mapRows(get(row,'initialClaimProgress')).find(([key])=>d.intValue(key)===2)[1],'I'),[20,7,43]);
  await button(wars,'授予已就绪宣称').onclick();
  assert(!d.mapRows(get(d.data(studioGraph(''),country),'initialClaimProgress')).some(([key])=>d.intValue(key)===2));
  await button(wars,'移除宣称').onclick();
  assert(!of(d.data(studioGraph(''),country),'initialClaimTargets').map(d.intValue).includes(2));

  field(wars,'DMZ 省份 ID').value = foreign;
  field(wars,'DMZ 持续回合（999999 为永久）').value = 24;
  const beforeDmz = commits.length;
  await button(wars,'应用非军事区').onclick();
  assert.equal(commits.length,beforeDmz);
  field(wars,'DMZ 省份 ID').value = owned;
  await button(wars,'应用非军事区').onclick();
  row = d.data(studioGraph(''),country);
  assert(of(row,'initialDmzProvinces').map(d.intValue).includes(owned));
  assert.equal(d.intValue(d.mapRows(get(row,'initialDmzDuration')).find(([key])=>d.intValue(key)===owned)[1]),24);
  await button(wars,'移除非军事区').onclick();
  assert(!of(d.data(studioGraph(''),country),'initialDmzProvinces').map(d.intValue).includes(owned));

  graph = studioGraph('');
  assert.deepEqual(m.countries(graph),tags);
  assert.deepEqual(docs.get('_PD').bytes,oldDiplomacy);
  assert.equal(Buffer.compare(Buffer.from(Wire.pack(d.data(graph,2))),Buffer.from(oldSecondNation)),0);

  const points = field(view,'开局政治点数（PP）');
  for (const [display, encoded] of [['0',1], ['0.1',2], ['150',1501], ['2000',20001], ['',0]]) {
    points.value = display;
    await button(view,'应用国家工业与法案').onclick();
    assert.equal(d.scalar(d.industry(studioGraph(''),country),'politicalPointsEncoded','I'),encoded);
    const reopened = el('section', view.parentElement);
    studioIndustry(reopened,'工业与法律');
    assert.equal(String(field(reopened,'开局政治点数（PP）').value),display);
  }
  points.value = '0.11';
  const beforeFraction = commits.length;
  await button(view,'应用国家工业与法案').onclick();
  assert.equal(commits.length,beforeFraction);
  assert.match(statusOf(view).textContent,/一位小数/);

  const empty = studioGraph('');
  set(empty.root,'initialCountrySetup',null);
  const noRows = Wire.parse(Wire.pack(empty.root));
  d.mutableIndustry(noRows,country,state => d.configureSite(noRows,state,country,owned,{slots:3,civil:1,military:1}));
  d.setResearch(noRows,country,3,[begin.id],[next.id]);
  const reload = Wire.parse(Wire.pack(noRows.root));
  assert.equal(d.factories(d.sites(d.industry(reload,country))[0][1]).length,2);
  assert.deepEqual(d.research(reload,country).done,[begin.id]);
  assert.equal(d.research(reload,country).running[0],next.id);
  console.log('PASS real opening laws, factory limits, equipment, research, claims, DMZ, rules and empty-row creation');
}
probeIndustry().catch(error => { console.error(error); process.exitCode = 1; });
"""


class StudioIndustryTest(unittest.TestCase):
    def test_native_fields_and_controls(self):
        with tempfile.TemporaryDirectory() as work:
            script = Path(work) / "studio-industry.cjs"
            sources = [ROOT / "tools/studio-parity" / name for name in ("settings.js", "industry.js")]
            script.write_text(helpers() + "\n".join(path.read_text(encoding="utf-8") for path in sources)
                              + HARNESS + INDUSTRY, encoding="utf-8")
            subprocess.run(["node", str(script), str(SCENARIO), str(ROOT / "assets/frontline/research.json")], check=True)


if __name__ == "__main__":
    unittest.main()
