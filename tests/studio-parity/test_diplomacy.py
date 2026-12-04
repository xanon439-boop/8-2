import base64
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from jser import Reader, val


def workbench_wire():
    override = os.environ.get("STUDIO_EVENTS_HTML")
    if override:
        html = Path(override).read_text(encoding="utf-8")
    else:
        path = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"
        with ZipFile(path) as archive:
            embedded = archive.read("assets/studio.html").decode("utf-8")
        match = re.search(r'<script id="page-events" type="application/octet-stream">([^<]+)</script>', embedded)
        if match is None:
            raise AssertionError("缺少工作台事件 iframe")
        html = base64.b64decode(match[1], validate=True).decode("utf-8")
    return html[html.index("const Wire=(()=>{"):html.index("function fileModel(")]


def unpack(path):
    raw = path.read_bytes()
    reader = Reader(raw)
    result = reader.read()
    if reader.o != len(raw):
        raise AssertionError("序列化流存在多余数据")
    return result.fields


def rows(root, field):
    return root[field].fields["_list"]


class DiplomacyWireTest(unittest.TestCase):
    def test_game_fragments_and_empty_lists_round_trip(self):
        scenario = ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
        source = ROOT / "tools/studio-parity/diplomacy.js"
        script = r"""
const assert = require('node:assert/strict');
const fs = require('node:fs');
const [dir] = process.argv.slice(2);
const data = studioDiplomacyData;
const getGraph = name => Wire.parse(fs.readFileSync(dir + '/' + name));
const flush = (name, graph) => fs.writeFileSync(dir + '/' + name, Wire.pack(graph.root));
const count = of(getGraph('main').root, 'lCivsTags').length;
const provinces = of(getGraph('_PD').root, 'lProvinceOwners').length;
let g = getGraph('_D');
const originals = data.rows(g.root, 'lGuarantee').map(row => data.endpoints('lGuarantee',row));
data.pair(g, 'lPacts', -1, count-1, count, 4, false, count);
assert.throws(() => data.pair(g, 'lPacts', -1, count, count-1, 8, false, count), /已有/);
assert.throws(() => data.pair(g, 'lPacts', -1, 1, 1, 4, false, count), /不同/);
assert.throws(() => data.pair(g, 'lTruces', -1, 1, count, 41, false, count), /整数/);
flush('real-D', g);
g = getGraph('real-D');
assert.deepEqual(data.rows(g.root,'lGuarantee').map(row => data.endpoints('lGuarantee',row)), originals);
let last = data.rows(g.root, 'lPacts').length - 1;
data.pair(g, 'lPacts', last, count, count-1, 5, false, count);
assert.equal(val(data.rows(g.root, 'lPacts').at(-1), 'iValue'),5);
data.remove(g, 'lPacts', last);
assert.equal(data.rows(g.root, 'lPacts').length, last);
flush('round-trip-D', g);

g = getGraph('_D');
Object.keys(data.entries).forEach(field => items(get(g.root,field), []));
flush('empty-D', g);
g = getGraph('empty-D');
for (const fields of ['Scenario_GameData_Diplomacy_Data','Scenario_GameData_Diplomacy_VassalsData','Color_GameData']) {
  assert(!g.descs.has(P + fields));
}
assert(!g.descs.has('java.lang.Integer'));
data.pair(g, 'lRelations', -1, 1, 2, -100, false, count);
assert.equal(data.rows(g.root,'lRelations').length, 2);
data.pair(g, 'lRelations', 1, 1, 2, 0, false, count);
assert.equal(data.rows(g.root,'lRelations').length, 0);
data.pair(g, 'lRelations', -1, 4, 3, 35, false, count);
data.pair(g, 'lPacts', -1, 3, 2, 19, false, count);
data.pair(g, 'lDefensivePacts', -1, 2, 3, 20, false, count);
data.pair(g, 'lTruces', -1, 2, 4, 21, false, count);
data.pair(g, 'lGuarantee', -1, 5, 1, 90, false, count);
data.pair(g, 'lMilitaryAccess', -1, 1, 5, 38, false, count);
data.pair(g, 'lVassals', -1, 8, 7, null, false, count);
data.pair(g, 'lVassals', -1, 7, 1, null, false, count);
assert.throws(() => data.pair(g, 'lVassals', -1, 1, 8, null, false, count), /循环/);
assert.throws(() => data.pair(g, 'lVassals', -1, 8, 2, null, false, count), /已有/);
data.saveAlliance(g, -1, '新联盟', '#123abc', [1, 5], count);
assert.throws(() => data.saveAlliance(g, -1, '另一个联盟', '#ffffff', [5, 8], count), /一个联盟/);
data.saveAlliance(g, 0, '更名联盟', '#123abc', [1, 5, 9], count);
flush('new-D', g);
g = getGraph('new-D');
assert.equal(data.colorHex(data.rows(g.root, 'lAlliances')[0]), '#123abc');

let hre = getGraph('_HRE');
assert(!hre.descs.has('java.lang.Integer'));
const state = data.readEmpire(hre);
state.princes.push(6, 9, 12, 15);
state.electors.push(6, 12);
state.emperor = 9;
state.provinces.push(0, 4, 27);
state.votes.set(6, 15);
data.saveEmpire(hre, state, count, provinces);
flush('initial-HRE', hre);
hre = getGraph('initial-HRE');
const again = data.readEmpire(hre);
assert.equal(again.emperor,9);
assert.deepEqual(again.electors, [6, 12]);
assert.deepEqual([...again.votes], [[6, 15],[12, 12]]);
again.princes = [12, 9, 6];
again.electors = [12, 6];
data.saveEmpire(hre, again, count, provinces);
flush('new-HRE', hre);
assert.throws(() => data.saveEmpire(hre, {...again,electors:[1]}, count, provinces), /诸侯/);
assert.throws(() => data.saveEmpire(hre, {...again,provinces:[provinces]}, count, provinces), /省号/);
assert.throws(() => data.saveEmpire(hre, {...again,princes:[1,2,3,4,5,6,7,8],emperor:1,electors:[1,2,3,4,5,6,7,8]},
  count, provinces), /七名/);
"""
        with tempfile.TemporaryDirectory(prefix="studio-diplomacy-") as temporary:
            directory = Path(temporary)
            with ZipFile(scenario) as archive:
                for suffix in ("", "_D", "_HRE", "_PD"):
                    (directory / (suffix or "main")).write_bytes(archive.read(f"kaissreich/kaissreich{suffix}"))
            case = directory / "diplomacy.cjs"
            case.write_text(workbench_wire() + source.read_text(encoding="utf-8") + script, encoding="utf-8")
            result = subprocess.run(["node", str(case), str(directory)], text=True, capture_output=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

            d = unpack(directory / "new-D")
            expected = {
                "lRelations": (4, 3, 35), "lPacts": (3, 2, 19), "lDefensivePacts": (2, 3, 20),
                "lTruces": (2, 4, 21), "lGuarantee": (5, 1, 90), "lMilitaryAccess": (1, 5, 38),
            }
            for field, triplet in expected.items():
                row, = rows(d, field)
                self.assertEqual(row.cls.rsplit(".", 1)[-1], "Scenario_GameData_Diplomacy_Data")
                self.assertEqual(tuple(row.fields[k] for k in ("iCivA", "iCivB", "iValue")), triplet)
            self.assertEqual([row.fields for row in rows(d, "lVassals")],
                             [{"iCivID": 8, "iCivLordID": 7}, {"iCivID": 7, "iCivLordID": 1}])
            alliance, = rows(d, "lAlliances")
            self.assertEqual(alliance.fields["sName"], "更名联盟")
            self.assertEqual(list(map(val, rows(alliance.fields, "lCivs"))), [1, 5, 9])
            self.assertAlmostEqual(alliance.fields["oColor"].fields["fB"], 188 / 255)
            initial = unpack(directory / "initial-HRE")
            self.assertEqual(initial["iEmperorID"], 1)
            self.assertEqual(list(map(val, rows(initial, "lElectors"))), [0, 2])
            updated = unpack(directory / "new-HRE")
            self.assertEqual(updated["iEmperorID"], 1)
            self.assertEqual(list(map(val, rows(updated, "lPrinces"))), [12, 9, 6])
            self.assertEqual(list(map(val, rows(updated, "lElectors"))), [0, 2])
            self.assertEqual(list(map(val, rows(updated, "lVotesFor"))), [12, 6])
            self.assertEqual(updated["iProvincesSize"], 3)
            self.assertEqual(updated["iNextElectionsIn"], 30)


if __name__ == "__main__":
    unittest.main()
