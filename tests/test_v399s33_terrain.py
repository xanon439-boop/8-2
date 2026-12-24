"""Exercise the supplied terrain types, mixed columns, reserves and movement receipts."""
import argparse
import csv
import json
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from unittest.mock import patch
from zipfile import ZipFile

from test_v399s31_ai import fixture, HERE, JAVA, JAVAC, PACKAGE
import test_v399s26_terrain as reserves
import test_v399s31_regression as legacy
from test_v399s29_regression import dry_map

SOURCE = HERE / 'v399s33/terrain.csv'
WARFARE = HERE.parent / 'assets/UI/v399s14_warfare/warfare_naval_config.json'


def check_input(path):
    with ZipFile(path) as z:
        assert z.testzip() is None
        tags = z.read('terrain_types/Age_of_Civilizations').decode('utf-8-sig').strip(';').split(';')
        rows = list(csv.DictReader(SOURCE.read_text(encoding='utf-8').splitlines()))
        assert tags == [row['tag'] for row in rows]
        for row in rows:
            value = json.loads(z.read('terrain_types/' + row['tag'] + '.json'))
            assert value['sName'] == row['tag'] and value['fMovementCost'] == float(row['modifier'])
            assert not value.get('frontlineCombatWidth')
    print('Matched all 10 source terrain names and modifiers')


def probe(version, jar, gdx):
    with TemporaryDirectory() as tmp:
        host = fixture(Path(tmp), HERE / 'v399s20/player_host.java', [
            ('class Province {', 'class Province { int getTerrainTypeID() { return 7; }')])
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, '--release', '8', '-encoding', 'UTF-8', '-cp', cp, '-d', tmp, host,
                        HERE / 'v399s20/PlayerOrderProbe.java', HERE / 'v399s26/ThreeDayCampaign.java',
                        HERE / 'v399s33/TerrainCostProbe.java'], check=True)
        rows = subprocess.check_output([JAVA, '-ea', '-Xverify:all', '-cp', tmp + os.pathsep + cp,
                                        PACKAGE + 'TerrainCostProbe', str(version), SOURCE, WARFARE],
                                       timeout=60, encoding='utf-8').splitlines()
        assert len(rows) == 10
        return rows


def check(old, new, gdx, work):
    a, b = probe(32, old, gdx), probe(33, new, gdx)
    assert [r.split(',')[:3] for r in a] == [r.split(',')[:3] for r in b]
    header = '地形,地图修正,原战宽,新战宽,步兵,骑兵,炮兵,摩托化,装甲,山地兵,海军陆战队'
    (work / 'terrain.csv').write_bytes(('\n'.join([header, *b]) + '\n').encode('utf-8'))
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        for file in ('v399s20/player_host.java', 'v399s20/PlayerOrderProbe.java', 'v399s26/ThreeDayCampaign.java'):
            (root / file).parent.mkdir(exist_ok=True)
            shutil.copyfile(HERE / file, root / file)
        fixture(root / 'v399s26', HERE / 'v399s26/TerrainProbe.java', [
            ('terrainWidthMultiplier == 3f', 'terrainWidthMultiplier == 1.5f'),
            ('candidate ? 210 : 240', 'candidate ? 105 : 240'),
            ('== 3 * raw', '== Math.round(1.5f * raw)'),
            ('terrainWidthMultiplier = 3;', 'terrainWidthMultiplier = 1.5f;'),
            ('b.width = 210;\n        b.atk', 'b.width = 105;\n        b.atk'),
            ('assert CombatWidth.terrain(20) == (candidate ? 240 : 180);\n        Terrain_GameData3',
             'assert CombatWidth.terrain(20) == 120;\n        Terrain_GameData3'),
            ('CombatWidth.resetTerrain(manager);\n        assert CombatWidth.terrain(20) == (candidate ? 240 : 180);',
             'CombatWidth.resetTerrain(manager);\n        assert CombatWidth.terrain(20) == 120;')])
        with patch.object(reserves, 'HERE', root):
            reserves.run(26, new, gdx)
    print('Per release: 70 pure columns, 490 mixed columns, terrain override and width checks PASS')


def moves(jar, gdx):
    movement = legacy.movement
    edits = [(a, b.replace('defender.stability == 0 && defender.retreatTurn',
                           'Math.abs(defender.stability - defender.cap() * .08) < 1e-6 && defender.retreatTurn'))
             for a, b in legacy.MOVEMENT]
    edits += [
        ('checkOrg(lower, restricted ? 8 : 12);', 'checkOrg(lower, damaged ? 8 : 7.5);'),
        ('b.cap() / 5 + 5 + margin', 'b.cap() / 5 + 3.75 + margin'),
        ('int cost = restricted ? 5 + (stop ? 0 : lastLeg) : 0;',
         'double cost = 3.75 + (stop ? 0 : lastLeg * .75);'),
        ('(restricted ? 4 : 6) + 4 * d.template.share(3) + 6 * d.template.share(4)',
         'tanks > 0 ? 4.5 : 4.0'),
        ('double second = base * 1.25 * (restricted ? .75 : 1);', 'double second = base * 1.25 * .75 + 2;')]
    with TemporaryDirectory() as tmp:
        # The s28 host's manager is inserted by the old runner after fixtures().
        # Add the tag accessor as that host is being built.
        root = Path(tmp)
        for file in ('v399s20/PlayerOrderProbe.java', 'v399s27/TurnProbe.java'):
            (root / file).parent.mkdir()
            shutil.copyfile(HERE / file, root / file)
        (root / 'v399s28').mkdir()
        fixture(root / 'v399s28', HERE / 'v399s28/MovementProbe.java', edits)
        replace_once = movement.replace_once

        def updated(source, marker, replacement):
            return replace_once(source, marker, replacement.replace('class TerrainTypesManager {',
                                'class TerrainTypesManager { String getTag(int id) { return "平原"; }'))

        with patch.object(movement, 'fixtures', dry_map), patch.object(movement, 'HERE', root), \
                patch.object(movement, 'replace_once', updated):
            movement.run(28, jar, gdx)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('baseline-jar', 'jar', 'gdx', 'output', 'terrain'):
        parser.add_argument('--' + key, type=Path, required=True)
    args = parser.parse_args()
    check_input(args.terrain)
    check(args.baseline_jar, args.jar, args.gdx, args.output)
    moves(args.jar, args.gdx)
