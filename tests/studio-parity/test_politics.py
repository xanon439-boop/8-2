import base64
import json
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
from zipfile import ZipFile

from test_diplomacy import ROOT, unpack, val, workbench_wire


class PoliticsWireTest(unittest.TestCase):
    def test_authored_scenario_politics_and_music_round_trip(self):
        scenario = ROOT / "release/v399s3-file-authority/kaissreich_6596_文件化完整剧本.zip"
        source = ROOT / "tools/studio-parity/politics.js"
        script = r"""
const fs = require('node:fs'), assert = require('node:assert/strict');
const [fixture, catalogFile, leaderFile, output, removed] = process.argv.slice(2);
let g = Wire.parse(fs.readFileSync(fixture));
const data = studioPoliticsData;
const tags = data.countries(g);
assert.equal(tags.length, 184);
const germany = 1;
const reference = JSON.parse(fs.readFileSync(catalogFile,'utf8').replace(/^\s*\/\/[^\n]*(?:\n|$)/gm, ''));
const directory = data.catalog(reference, tags[germany - 1]);
assert.equal(directory.parties.get('kr_ger_social_democrat'), '德国社会民主党');
assert(directory.preset, 'country preset in parties.json');
assert.equal(data.catalog(reference, 'ger_demo').preset.incumbent, directory.preset.incumbent);
assert.equal(data.catalog(reference, 'can').parties.has('kr_ger_social_democrat'), false);
assert.equal(data.catalog(null, 'ger').available, false);
assert.throws(() => data.catalog({}, 'ger'), /parties/);
const inline = {parties: [{id:'test_party', name:'内联党', color:'#2255aa'}]};
const inlineDirectory = data.catalog(data.catalogSource({catalogs:{parties:inline}},'parties',() => {
  throw Error('loaded unselected shared catalog');
}).data, 'ger');
assert.equal(inlineDirectory.parties.get('test_party'),'内联党');
assert.equal(inlineDirectory.colors.get('test_party'),'#2255aa');
assert.equal(data.catalogSource({catalogs:{parties:false}},'parties',() => {
  throw Error('loaded disabled shared catalog');
}).data,null);
const empty = tags.findIndex((tag, i) => !data.opening(g, i + 1).rows.length &&
  !data.spiritRows(g, i + 1).length) + 1;
assert(empty > 1);
const emptyDirectory = data.catalog(reference, tags[empty - 1]);

const germanOpening = data.opening(g, germany);
assert.equal(germanOpening.incumbent, 'kr_ger_social_conservative');
assert.deepEqual(germanOpening.rows.map(row => row.share), [10, 20, 20, 270, 120, 10, 210, 140, 30, 170]);
germanOpening.rows[0].share += 10;
assert.throws(() => data.writeOpening(g, germany, germanOpening, directory), /100.0%/);
germanOpening.rows[1].share -= 10;
germanOpening.rows[0].family = 'communist';
germanOpening.local.set('electionYears', 3);
germanOpening.local.set('referendum', false);
function partyPerson(year) {
  const original = Wire.parse(fs.readFileSync(leaderFile)).root;
  const leader = get(original, 'leaderOfCiv');
  int(leader, 'Year', year);
  return leader;
}
const incumbentPerson = partyPerson(1930), successor = partyPerson(1942), successorDate = data.leaderDate(successor);
germanOpening.nominees.set(germanOpening.incumbent, incumbentPerson);
germanOpening.successors.set(germanOpening.incumbent, new Map([[successorDate, successor]]));
data.applyPreset(germanOpening, {...directory.preset, shares:{...directory.preset.shares,
  [germanOpening.rows[0].id]:20, [germanOpening.rows[1].id]:10}});
assert.equal(germanOpening.rows[0].family, 'communist');
data.writeOpening(g, germany, germanOpening, directory);
const emptyOpening = data.opening(g, empty);
emptyOpening.rows = [{id: 'civic_alliance', share: 3}, {id: 'labor_front', share: 2}];
emptyOpening.incumbent = 'civic_alliance';
data.normalize(emptyOpening.rows);
assert.deepEqual(emptyOpening.rows.map(row => row.share), [600, 400]);
data.writeOpening(g, empty, emptyOpening, emptyDirectory);
const oldSpirit = data.readSpirit(data.spiritRows(g, germany)[0]);
assert.equal(oldSpirit.sTag, 'kr_GER_march_to_april');
data.editSpirit(g, germany, 0, {...oldSpirit, iTurnsLeft: 19, systemStability: -0.25});
data.editSpirit(g, empty, -1, {
  sTag: 'studio_test_spirit', sName: '新增开局精神', sDescription: '工作台改动',
  iConditionType: 2, iEndYear: 1970, iTurnsLeft: 45, fModifier_Research: 0.15,
  systemSpiritGroup: 'studio_test', systemWarSupport: -0.05
});
assert.throws(() => data.editSpirit(g, empty, -1, {sTag: 'studio_test_spirit', sName: '重复'}), /相同标签/);
assert.deepEqual(data.readMusic(g), []);
const provinceCount = 6596;
assert.throws(() => data.editMusic(g, null, {province: 6596, tag: tags[0], rings: 2, path: 'x.ogg'}, provinceCount), /目标省份/);
assert.throws(() => data.editMusic(g, null, {province: 21, tag: tags[0], rings: 2, path: '../x.ogg'}, provinceCount), /music\//);
assert.throws(() => data.editMusic(g, null, {province: 21, tag: tags[0], rings: 4, path: 'x.ogg'}, provinceCount), /圈数/);
assert.throws(() => data.editMusic(g, null, {province: 21, tag: 'none_actual', rings: 2, path: 'x.ogg'}, provinceCount), /占领国家/);
data.editMusic(g, null, {province: 21, tag: tags[0], rings: 2, path: 'music/德国.ogg'}, provinceCount);
data.editMusic(g, null, {province: 21, tag: tags[empty - 1], rings: 1, path: 'victory.ogg'}, provinceCount);

fs.writeFileSync(output, Wire.pack(g.root));
g = Wire.parse(fs.readFileSync(output));
const opened = data.opening(g, germany);
assert.equal(opened.rows[0].share, 20);
assert.equal(opened.rows[0].family, 'communist');
assert.equal(opened.local.get('referendum'), false);
assert.equal(opened.local.get('electionYears'), 3);
assert.equal(val(opened.nominees.get(opened.incumbent), 'Year'), 1930);
assert.equal(val(opened.successors.get(opened.incumbent).get(successorDate), 'Year'), 1942);
assert.equal(data.readSpirit(data.spiritRows(g, empty)[0]).iConditionType, 2);
const rows = data.readMusic(g);
assert.equal(rows.length, 2);
assert.equal(rows[0].raw, tags[0] + '|2|music/德国.ogg|0');
assert.equal(rows[1].path, 'victory.ogg');
data.editMusic(g, rows[1], {province: 22, tag: rows[1].tag, rings: 3, path: 'new.ogg'}, provinceCount);
data.editMusic(g, rows[0], null, provinceCount);
data.removeSpirit(g, empty, 0);
data.clearOpening(g, empty);
let final = Wire.parse(Wire.pack(g.root));
assert.equal(data.opening(final, empty).rows.length, 0);
assert.equal(data.spiritRows(final, empty).length, 0);
assert.equal(data.readMusic(final).length, 1);
assert.equal(data.readMusic(final)[0].province, 22);
fs.writeFileSync(removed, Wire.pack(final.root));
console.log(JSON.stringify({empty, tags: [tags[0], tags[empty - 1]]}));
"""
        with tempfile.TemporaryDirectory() as directory:
            work = Path(directory)
            javascript = work / "politics.cjs"
            javascript.write_text(
                workbench_wire() + "\n" + source.read_text(encoding="utf-8") + "\n" + script,
                encoding="utf-8",
            )
            fixture = work / "original"
            edited = work / "edited"
            removed = work / "removed"
            with ZipFile(scenario) as archive:
                fixture.write_bytes(archive.read("kaissreich/kaissreich"))
            base = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"
            with ZipFile(base) as apk:
                html = apk.read("assets/studio.html").decode("utf-8")
            source_data = re.search(r'<script id="page-focus" type="application/octet-stream">([^<]+)</script>', html)
            self.assertIsNotNone(source_data)
            focus = base64.b64decode(source_data[1], validate=True).decode("utf-8")
            record = re.search(r'"kr399h_APG_huey_long":\s*"([A-Za-z0-9+/=]+)"', focus)
            self.assertIsNotNone(record)
            leader = work / "native-leader"
            leader.write_bytes(base64.b64decode(record[1], validate=True))
            result = subprocess.run(
                [
                    "node", str(javascript), str(fixture),
                    str(ROOT / "assets/frontline/parties.json"), str(leader), str(edited), str(removed),
                ],
                check=True, capture_output=True, text=True,
            )
            info = json.loads(result.stdout)
            original, changed, final = (unpack(path) for path in (fixture, edited, removed))
            before = original["initialCountrySetup"].fields["_list"]
            after = changed["initialCountrySetup"].fields["_list"]
            cleared = final["initialCountrySetup"].fields["_list"]
            empty = info["empty"] - 1

            self.assertEqual(original["lCivsTags"].fields["_list"], changed["lCivsTags"].fields["_list"])
            self.assertEqual(
                before[0].fields["partyOpening185"].fields["nextElection"],
                after[0].fields["partyOpening185"].fields["nextElection"],
            )
            self.assertEqual(
                before[0].fields["spirits"].fields["_list"][0].fields["fModifier_MovementPoints"],
                after[0].fields["spirits"].fields["_list"][0].fields["fModifier_MovementPoints"],
            )
            self.assertEqual(after[0].fields["spirits"].fields["_list"][0].fields["systemStability"], -0.25)
            new_spirit = after[empty].fields["spirits"].fields["_list"][0]
            self.assertTrue(new_spirit.cls.endswith(".Event_Outcome_AddNationalSpirit"))
            self.assertEqual(new_spirit.fields["iCivID"], info["empty"])
            self.assertEqual(new_spirit.fields["sName"], "新增开局精神")
            self.assertEqual(new_spirit.fields["systemSpiritGroup"], "studio_test")
            self.assertAlmostEqual(new_spirit.fields["fModifier_Research"], 0.15)
            opening = after[0].fields["partyOpening185"].fields
            self.assertEqual(sum(opening["shares"]), 1000)
            local = dict(opening["localRules"].fields["_map"])
            self.assertEqual(val(local["electionYears"]), 3)
            self.assertIs(val(local["referendum"]), False)
            nominee = dict(opening["nominees"].fields["_map"])[opening["incumbent"]]
            self.assertEqual(nominee.fields["Year"], 1930)
            successor = local["_scenarioLeaderDates242." + opening["incumbent"]].fields["_map"][0]
            self.assertEqual(successor[1].fields["Year"], 1942)
            self.assertEqual(val(successor[0]) // 10000, 1942)
            party_rules = dict(local["parties"].fields["_map"])
            self.assertEqual(dict(party_rules["kr_ger_totalist"].fields["_map"])["family"], "communist")
            self.assertEqual(after[empty].fields["partyOpening185"].fields["shares"], [600, 400])
            self.assertIsNone(cleared[empty].fields["partyOpening185"])
            self.assertEqual(cleared[empty].fields["spirits"].fields["_list"], [])

            edited_music = [(val(key), bucket.fields["_list"]) for key, bucket in changed["music358"].fields["_map"]]
            self.assertEqual(edited_music, [(21, [f"{info['tags'][0]}|2|music/德国.ogg|0", f"{info['tags'][1]}|1|victory.ogg|0"])])
            final_music = [(val(key), bucket.fields["_list"]) for key, bucket in final["music358"].fields["_map"]]
            self.assertEqual(final_music, [(22, [f"{info['tags'][1]}|3|new.ogg|0"])])


if __name__ == "__main__":
    unittest.main()
