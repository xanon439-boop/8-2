import base64
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import unittest
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[2]
SCENARIO = ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
FORCES = ROOT / "tools/studio-parity/forces.js"
BASE = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"


def workbench_wire():
    events = os.environ.get("STUDIO_EVENTS_HTML")
    if events:
        html = Path(events).read_text(encoding="utf-8")
    else:
        with ZipFile(BASE) as archive:
            embedded = archive.read("assets/studio.html").decode("utf-8")
        match = re.search(r'<script id="page-events" type="application/octet-stream">([^<]+)</script>', embedded)
        if match is None:
            raise AssertionError("缺少事件 iframe")
        html = base64.b64decode(match[1], validate=True).decode("utf-8")
    return html[html.index("const Wire=(()=>{"):html.index("function fileModel(")]


def prepare(folder):
    with ZipFile(SCENARIO) as archive:
        for name in ("kaissreich", "kaissreich_PD", "kaissreich_W"):
            (folder / name).write_bytes(archive.read("kaissreich/" + name))
    return workbench_wire() + "\n" + FORCES.read_text(encoding="utf-8") + "\n"


WIRE_PROBE = r"""
const assert = require('node:assert/strict');
const fs = require('node:fs');
const folder = process.argv[2];
const file = name => folder + '/' + name;
const read = name => Wire.parse(fs.readFileSync(file(name)));
const force = studioForcesData;
const graph = read('kaissreich');
const army = force.army(graph, 1, true);
const world = read('kaissreich_PD');
const owners = of(world.root, 'lProvinceOwners').map(row => val(row, 'value'));
assert.equal(owners[45], 1);
const existingDivisions = force.seq(get(army, 'divisions'));
const existing = existingDivisions[0];
const oldXP = val(existing, 'serviceXP');
assert(oldXP > 0);
const oldCount = existingDivisions.length;
const templates = force.seq(get(army, 'templates'));
const standard = templates.find(row => val(row, 'name') === '标准步兵师');
assert(standard);
const standardRevision = val(standard, 'revision');
const templateID = force.idOf(standard);
const draft = force.templateDraft(standard);
draft.name = '山地装甲测试师';
draft.line = [5, 4, 6, ...Array(22).fill(-1)];
draft.support = [4, 2, -1, -1, -1, 5];
const newTemplate = force.saveTemplate(army, null, draft);
assert.notEqual(force.idOf(newTemplate), templateID);
assert.deepEqual(force.templateStats(newTemplate).recipe, [290, 36, 10, 50, 20, 0]);
assert.equal(force.templateStats(newTemplate).men, 3600);
assert.throws(() => force.saveTemplate(army, null, {...draft, support: [2, 2, -1, -1, -1, -1]}), /一次/);
const ids = force.addDivisions(army, newTemplate, [45, 46], 2);
assert.deepEqual(ids, ids.map((_, index) => ids[0] + BigInt(index)));
const newer = force.saveTemplate(army, standard, {...force.templateDraft(standard), name: '新标准步兵师'});
assert.equal(force.idOf(newer), templateID);
assert.equal(val(newer, 'revision'), standardRevision + 1);
const added = force.seq(get(army, 'divisions')).slice(oldCount);
assert.equal(val(added[0], 'province'), 45);
assert.equal(val(added[2], 'province'), 46);
assert.equal(val(added[0], 'men'), 3600);
assert.equal(val(added[0], 'gear'), 406);
assert(Math.abs(val(added[0], 'stability') - 80.4) < 1e-12);
force.setStrength(added[1], {men: 1800, gear: 101.5, stability: 100});
assert(Math.abs(val(added[1], 'stability') - 44.22) < 1e-12);
force.refit(added[2], standard);
assert.equal(force.idOf(get(added[2], 'template')), templateID);
assert.equal(val(get(added[2], 'template'), 'revision'), standardRevision);
set(added[0], 'moving', number('Z', true));
force.initialArmy(army);
assert.equal(val(added[0], 'moving'), 0);
assert.equal(force.seq(get(army, 'orders')).length, 0);
assert.equal(force.seq(get(army, 'recruits')).length, 0);
assert.equal(val(existing, 'serviceXP'), oldXP);
const naval = force.navy(graph, 1, 8, true);
assert.equal(val(naval, 'dockyards'), 12);
assert.deepEqual(force.primitiveArray(get(naval, 'reserve')), [75, 22, 8, 31]);
force.shipCounts(naval, 'lines', [7, 2, 0, 3]);
force.setDockyards(naval, 8);
assert.deepEqual(force.primitiveArray(get(naval, 'lines')), [7, 1, 0, 0]);
force.shipCounts(naval, 'reserve', [71, 22, 8, 31]);
force.setFleet(naval, 0, 4333, [3, 2, 0, 0], 3);
force.setFleet(naval, 1, 4334, [0, 0, 0, 0], 2);
force.setDockSite(naval, 45, 2);
assert.throws(() => force.setDockyards(naval, 1), /港口/);
assert.throws(() => force.shipCounts(naval, 'lines', [7, 2, 0, 0]), /超过/);
const fileNames = ['kaissreich', 'kaissreich_PD'];
const before = read(fileNames[0]);
const tagsBefore = of(before.root, 'lCivsTags').map(row => row.s);
const originalNeighbor = force.seq(get(force.army(before, 2), 'divisions'));
fs.writeFileSync(file('edited'), Wire.pack(graph.root));
const result = read('edited');
assert.deepEqual(of(result.root, 'lCivsTags').map(row => row.s), tagsBefore);
assert.deepEqual(force.seq(get(force.army(result, 2), 'divisions')).map(force.idOf), originalNeighbor.map(force.idOf));
const readArmy = force.army(result, 1);
assert.equal(force.seq(get(readArmy, 'divisions')).length, oldCount + 4);
assert.deepEqual(force.seq(get(readArmy, 'divisions')).slice(oldCount).map(force.idOf), ids);
const readNavy = force.navy(result, 1);
assert.deepEqual([...force.mapRows(readNavy, 'initialMissions')].map(([id, value]) =>
  [id, val(value, 'value')]), [[-4334, 3], [-4335, 2]]);
assert.equal(val(force.mapRows(readNavy, 'fleets').get(0), 'mapPositionPlusOne'), 4334);
assert(!force.mapRows(readNavy, 'fleets').has(1));

const thirdZone = {id: 2, anchor: 4337, provinces: [4337]};
const selectedZones = [{id: 0, anchor: 4333, provinces: [4333, 4336]},
  {id: 1, anchor: 4334, provinces: [4334]}];
force.setFleet(readNavy, thirdZone.id, thirdZone.anchor, [1, 4, 0, 3], 1, thirdZone.provinces);
const untouchedFleet = Wire.pack(force.mapRows(readNavy, 'fleets').get(2));
assert.equal(force.batchFleets(readNavy, [selectedZones[0], ...selectedZones], [-1, 5, -1, -1], null), 2);
assert.deepEqual(force.primitiveArray(get(force.mapRows(readNavy, 'fleets').get(0), 'ships')), [3, 5, 0, 0]);
assert.deepEqual(force.primitiveArray(get(force.mapRows(readNavy, 'fleets').get(1), 'ships')), [0, 5, 0, 0]);
assert.equal(val(force.mapRows(readNavy, 'fleets').get(1), 'mission'), 2);
assert.equal(force.batchFleets(readNavy, selectedZones, [-1, -1, -1, -1], 0), 2);
assert.equal(force.fleetMission(readNavy, 1, 4334), 0);
assert.deepEqual(Wire.pack(force.mapRows(readNavy, 'fleets').get(2)), untouchedFleet);
assert.equal(force.fleetMission(readNavy, 2, 4337), 1);

const priorRevision = force.seq(get(readArmy, 'divisions')).find(row => val(row, 'province') === 46 &&
  force.idOf(get(row, 'template')) === templateID);
assert(priorRevision);
const approved = force.saveTemplate(readArmy, force.seq(get(readArmy, 'templates')).find(row => force.idOf(row) === templateID),
  {...force.templateDraft(get(priorRevision, 'template')), name: '批量改编测试版'});
const currentSnapshot = get(priorRevision, 'template');
const currentGear = get(priorRevision, 'equipment').items.slice();
const unrelated = force.seq(get(readArmy, 'divisions')).at(-1), untouchedDivision = Wire.pack(unrelated);
force.addDivisions(readArmy, currentSnapshot, [46], 2);
const [withheld, excluded] = force.seq(get(readArmy, 'divisions')).slice(-2);
const originalWithheldRevision = val(get(withheld, 'template'), 'revision');
const untouchedExcluded = Wire.pack(excluded);
set(withheld, 'moving', number('Z', true));
const resultOfRefit = force.refitTemplateUsers(readArmy, approved, row => row === priorRevision || row === withheld);
assert.equal(resultOfRefit.updated, 1);
assert(resultOfRefit.skipped >= 1);
assert.equal(val(get(priorRevision, 'template'), 'revision'), standardRevision + 2);
assert.equal(val(currentSnapshot, 'revision'), standardRevision);
assert.equal(val(get(withheld, 'template'), 'revision'), originalWithheldRevision);
assert.deepEqual(get(priorRevision, 'equipment').items, currentGear);
assert.deepEqual(Wire.pack(unrelated), untouchedDivision);
assert.deepEqual(Wire.pack(excluded), untouchedExcluded);
force.initialArmy(readArmy);
fs.writeFileSync(file('batch-edited'), Wire.pack(result.root));

const blank = read('kaissreich');
set(blank.root, 'initialCountrySetup', null);
const blankTags = of(blank.root, 'lCivsTags');
blankTags[0] = str('GER_工');
replace(blank.root, 'lCivsTags', blankTags);
const initial = force.army(blank, 1, true);
const defaultTemplates = force.seq(get(initial, 'templates'));
assert.deepEqual(defaultTemplates.map(row => val(row, 'name')), ['守备步兵师', '标准步兵师', '进攻步兵师']);
assert.deepEqual(defaultTemplates.map(force.idOf), [1n, 2n, 3n]);
force.addDivisions(initial, defaultTemplates[0], [45], 1);
force.initialArmy(initial);
const initialNavy = force.navy(blank, 1, 7, true);
assert.equal(val(initialNavy, 'dockyards'), 12);
assert.deepEqual(force.primitiveArray(get(initialNavy,'lines')), [6, 0, 0, 6]);
assert.deepEqual(force.primitiveArray(get(initialNavy,'reserve')), [75, 22, 8, 31]);
assert.equal(val(force.navy(blank, 2, 2), 'dockyards'), 2);
fs.writeFileSync(file('blank-edited'), Wire.pack(blank.root));

const geography = force.geography(new Map([
  [0, {port: 1, edges: [1, 4]}],
  [1, {port: -2, edges: [0, 2]}],
  [2, {port: -2, edges: [1, 4]}],
  [3, {port: -2, edges: []}],
  [4, {port: 1, edges: [0, 2]}],
  [5, {port: 1, edges: [0]}],
]), [1,0,0,0,2,1], new Set([4]));
assert.deepEqual(geography.zones.map(zone => [zone.id,zone.anchor,zone.provinces]),[[0,1,[1,2]],[1,3,[3]]]);
assert.deepEqual([...geography.ports], [[1, [0]]]);
"""


JAVA_PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;

import java.io.FileInputStream;
import java.io.ObjectInputStream;
import java.util.Arrays;

public final class StudioForcesReadBack {
    private static Scenario_GameData read(String path) throws Exception {
        try (ObjectInputStream stream = new ObjectInputStream(new FileInputStream(path))) {
            return (Scenario_GameData) stream.readObject();
        }
    }

    private static void equals(double actual, double expected) {
        if (!(Math.abs(actual - expected) < .00001)) throw new AssertionError(actual + " != " + expected);
    }

    public static void main(String[] args) throws Exception {
        Scenario_GameData main = read(args[0]);
        ScenarioSetup.Data setup = (ScenarioSetup.Data) main.initialCountrySetup.get(0);
        DivisionModel.State army = setup.divisions;
        DivisionModel.Template authored = null;
        DivisionModel.Division first = army.divisions.get(army.divisions.size() - 4);
        DivisionModel.Division half = army.divisions.get(army.divisions.size() - 3);
        for (Object item : army.templates) {
            DivisionModel.Template template = (DivisionModel.Template) item;
            if (template.name.equals("山地装甲测试师")) authored = template;
        }
        if (authored == null || first.template == authored) throw new AssertionError("缺少独立编制快照");
        authored.validate();
        if (TemplateSpecialties.lineType(authored, 0) != 5 || TemplateSpecialties.lineType(authored, 2) != 6)
            throw new AssertionError("缺少专业兵种");
        if (!Arrays.equals(authored.supportSlots(), new int[]{4, 2, -1, -1, -1, 5}))
            throw new AssertionError("支援连槽位不符");
        equals(first.maximum(), 3600);
        equals(first.need(), 406);
        equals(first.cap(), first.stability);
        equals(half.need(), 203);
        equals(half.cap(), half.stability);
        if (!army.orders.isEmpty() || !army.recruits.isEmpty() || first.moving)
            throw new AssertionError("携带运行命令");
        NavalRules.SavedState navy = setup.industry.persistedNaval;
        NavalRules.Fleet fleet = (NavalRules.Fleet) navy.fleets.get(0);
        if (fleet == null || fleet.mission != 3 || fleet.mapPositionPlusOne != 4334 || fleet.ships[0] != 3)
            throw new AssertionError("派驻舰队字段不符");
        if (!Integer.valueOf(2).equals(navy.initialMissions.get(-4335))
                || !Integer.valueOf(2).equals(navy.dockSites.get(45)))
            throw new AssertionError("空海区任务或港口船坞遗失");
        equals(navy.dockyards, 8);
        equals(navy.reserve[0], 71);

        Scenario_GameData blank = read(args[1]);
        ScenarioSetup.Data firstSetup = (ScenarioSetup.Data) blank.initialCountrySetup.get(0);
        if (firstSetup.divisions.templates.size() != 3 || firstSetup.divisions.divisions.size() != 1)
            throw new AssertionError("缺失标准初值");
        equals(firstSetup.divisions.divisions.get(0).stability, 88);
        if (blank.initialCountrySetup.get(1) != null || firstSetup.industry.persistedNaval.lines[0] != 6)
            throw new AssertionError("空白档新增了其他国家或破坏海军初值");

        ScenarioSetup.Data batch = (ScenarioSetup.Data) read(args[2]).initialCountrySetup.get(0);
        NavalRules.SavedState batchNavy = batch.industry.persistedNaval;
        NavalRules.Fleet targeted = (NavalRules.Fleet) batchNavy.fleets.get(1);
        NavalRules.Fleet preserved = (NavalRules.Fleet) batchNavy.fleets.get(2);
        if (targeted.mission != 0 || !Arrays.equals(targeted.ships, new int[]{0, 5, 0, 0})
                || preserved.mission != 1 || !Arrays.equals(preserved.ships, new int[]{1, 4, 0, 3}))
            throw new AssertionError("批量派驻未按选区保存");
        int last = batch.divisions.divisions.size() - 1;
        DivisionModel.Division excluded = batch.divisions.divisions.get(last);
        DivisionModel.Division revised = batch.divisions.divisions.get(last - 3);
        if (!revised.template.name.equals("批量改编测试版") || revised.template.revision != excluded.template.revision + 2)
            throw new AssertionError("改编历史编制快照有误");
    }
}
"""


class ForcesTest(unittest.TestCase):
    def run_wire(self, folder):
        script = folder / "force-probe.cjs"
        script.write_text(prepare(folder) + WIRE_PROBE, encoding="utf-8")
        subprocess.run(["node", str(script), str(folder)], check=True)

    def test_real_scenario_wire_and_missing_country_setup(self):
        with tempfile.TemporaryDirectory() as temp:
            self.run_wire(Path(temp))

    def test_game_classes_read_back(self):
        base = Path(os.environ.get("STUDIO_GAME_JAR", "/tmp/aoc2-studio-port/base.jar"))
        android = Path(os.environ.get("STUDIO_ANDROID_JAR", "/tmp/aoc2-studio-port/toolchain/android.jar"))
        jdk = Path(os.environ.get("JAVA_HOME", "/workspace/aoc2-toolchain/temurin-21.0.11+10"))
        javac = shutil.which("javac") or (jdk / "bin/javac")
        java = shutil.which("java") or (jdk / "bin/java")
        if not base.is_file() or not android.is_file() or not Path(javac).is_file():
            self.skipTest("设置 STUDIO_GAME_JAR、STUDIO_ANDROID_JAR 和 JAVA_HOME 以启用真实游戏读回")
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            self.run_wire(folder)
            source = folder / "StudioForcesReadBack.java"
            source.write_text(JAVA_PROBE, encoding="utf-8")
            cp = os.pathsep.join(map(str, (base, android)))
            subprocess.run([javac, "-encoding", "UTF-8", "-cp", cp, "-d", str(folder), str(source)], check=True)
            subprocess.run([java, "-cp", str(folder) + os.pathsep + cp,
                            "age.of.civilizations2.jakowski.lukasz.StudioForcesReadBack",
                            str(folder / "edited"), str(folder / "blank-edited"), str(folder / "batch-edited")], check=True)


if __name__ == "__main__":
    unittest.main()
