"""Replay the same 6 vs 3 chase on each terrain from the phone export."""
import argparse
import csv
import json
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from test_v399s31_ai import fixture, no_river, map_sources, HERE, JAVA, JAVAC, PACKAGE
from test_v399s33_terrain import check_input


def run(version, jar, gdx, inputs):
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        files = map_sources(root)
        no_river(files[0])
        fixture(root, files[0], [
            ('class Save_Civ_GameData {', 'class Save_Civ_GameData { List lBonuses = new ArrayList();'),
            ('class Province {', 'class Province { int getTerrainTypeID() { return 7; }'),
            ('class CFG {', """class TerrainTypesManager {
    String tag;
    float move, defense;
    String getName(int id) { return tag; }
    int getTerrainsSize() { return 10; }
    String getTag(int id) { return tag; }
    float getMovementCost(int id) { return move; }
    float getDefense(int id) { return defense; }
}
class CFG {""")])
        files[-1] = fixture(root, files[-1], [('private static ' + name, 'static ' + name) for name in (
            'boolean candidate;', 'void path(', 'void reset(', 'Division unit(',
            'final Map<Integer, Integer> hits', 'final Map<Integer, Daily398t.Battle> battles')])
        # Keep routes and orders identical to the neutral cases. The river tag
        # represents a terrain cell, no extra crossing along an edge is assumed.
        src = (HERE / 'v399s33/TempoProbe.java').read_text(encoding='utf-8')
        src = src[:src.index('        System.out.println("version,')] + """        for (int i = 1; i < args.length; i += 3) {
            TerrainTypesManager terrain = CFG.terrainTypesManager = new TerrainTypesManager();
            terrain.tag = args[i];
            terrain.move = Float.parseFloat(args[i + 1]);
            terrain.defense = Float.parseFloat(args[i + 2]);
            System.out.print(terrain.tag + ",");
            lane(Integer.parseInt(args[0]), 6, 3, 0);
        }
    }
}
"""
        src = src.replace('        int total = 0,', '''        assert CFG.terrainTypesManager != null;
        System.out.print(CombatWidth.terrain(20) + ",");
        int total = 0,''')
        source = root / 'TempoProbe.java'
        source.write_text(src, encoding='utf-8')
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, '--release', '8', '-encoding', 'UTF-8', '-cp', cp, '-d', root, *files,
                        source], check=True)
        output = subprocess.check_output([JAVA, '-Xverify:all', '-ea', '-cp', tmp + os.pathsep + cp,
                                          PACKAGE + 'TempoProbe', str(version), *inputs],
                                         encoding='utf-8', timeout=100)
        return list(csv.reader(output.splitlines()))


def compare(args):
    check_input(args.terrain)
    with ZipFile(args.terrain) as z:
        inputs = []
        for tag in z.read('terrain_types/Age_of_Civilizations').decode('utf-8-sig').strip(';').split(';'):
            data = json.loads(z.read('terrain_types/' + tag + '.json'))
            inputs.extend((tag, str(data['fMovementCost']), str(data['fDefensiveModifier'])))
    a = run(32, args.baseline_jar, args.gdx, inputs)
    b = run(33, args.jar, args.gdx, inputs)
    assert len(a) == len(b) == 10
    with args.output.open('w', encoding='utf-8', newline='') as f:
        writer = csv.writer(f, lineterminator='\n')
        writer.writerow(('地形', '战宽', '版本', '守方初始组织度', '进攻师', '防守师', '累计进占',
                         '最长连推', '撤退师次', '零组织度师次', '守军师次', '守军平均组织度'))
        for old, new in zip(a, b):
            assert old[0] == new[0] and int(old[1]) == 2 * int(new[1])
            assert old[3:6] == new[3:6] == ['0', '6', '3']
            assert int(new[9]) == 0
            writer.writerows([old, new])
    print('Ten terrain pairs, 240 turns PASS')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('baseline-jar', 'jar', 'gdx', 'output', 'terrain'):
        parser.add_argument('--' + key, required=True, type=Path)
    compare(parser.parse_args())
