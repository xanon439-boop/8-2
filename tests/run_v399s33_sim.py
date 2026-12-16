"""Compare whole s32 and s33 DEXs on the same map, orders and retreat fixtures."""
import csv
import io
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from unittest.mock import patch

from run_v399s29_sim import run_pair
from run_v399s32_sim import ai, base, legacy, player, retreat
from test_v399s31_ai import fixture, no_river, map_sources, HERE, JAVA, JAVAC, PACKAGE
import test_v399s33_map as markers
import test_v399s33_terrain as terrain


def tempo(version, jar, gdx):
    with TemporaryDirectory() as folder:
        root = Path(folder)
        files = map_sources(root)
        no_river(files[0])
        fixture(root, files[0], [('class Save_Civ_GameData {',
                                'class Save_Civ_GameData { List lBonuses = new ArrayList();')])
        files[-1] = fixture(root, files[-1], [('private static ' + name, 'static ' + name) for name in (
            'boolean candidate;', 'void path(', 'void reset(', 'Division unit(',
            'final Map<Integer, Integer> hits', 'final Map<Integer, Daily398t.Battle> battles')])
        if version == 33:
            fixture(root, files[0], [
                ('class Province {', 'class Province { int getTerrainTypeID() { return 0; }'),
                ('class CFG {', """class TerrainTypesManager {
    float modifier;
    String getName(int id) { return "Plains"; }
    int getTerrainsSize() { return 1; }
    String getTag(int id) { return "平原"; }
    float getMovementCost(int id) { return modifier; }
}
class CFG {""")])
            files += [HERE / 'v399s33/CostProbe.java',
                      fixture(root, HERE / 'v399s32/TimingProbe.java', [
                          ('close(d.stability, expected);',
                           'expected = Math.max(expected, d.cap() * .08);\n        close(d.stability, expected);'),
                          ('battles.get(20).days == 1 ? 3 : 0', 'column.cap() * .08')]),
                      fixture(root, HERE / 'v399s32/PursuitProbe.java', [
                          ('version == 32', 'version >= 32'),
                          ('d.stability - 14.0 / 3', 'd.stability - d.cap() * .08')])]
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, '--release', '8', '-encoding', 'UTF-8', '-cp', cp, '-d', root, *files,
                        HERE / 'v399s33/TempoProbe.java'], check=True)
        command = [JAVA, '-Xverify:all', '-ea', '-cp', folder + os.pathsep + cp]
        output = subprocess.check_output([*command, PACKAGE + 'TempoProbe', str(version)],
                                         encoding='utf-8', timeout=120)
        if version == 33:
            for name in ('TimingProbe', 'CostProbe'):
                subprocess.run([*command, PACKAGE + name], check=True, timeout=80)
            turns = subprocess.check_output([*command, PACKAGE + 'PursuitProbe', '33'],
                                            encoding='utf-8', timeout=100)
            assert len(turns.splitlines()) == 65
    return list(csv.DictReader(io.StringIO(output)))


def chases(old, new, gdx, work):
    a, b = [tempo(v, jar, gdx) for v, jar in ((32, old), (33, new))]
    assert len(a) == len(b) == 60
    for rows, version, metrics in ((a, 's32', (8, 8, 15)), (b, 's33', (6, 5, 0))):
        assert {r['version'] for r in rows} == {version}
        case, = [r for r in rows if (r['initialOrg'], r['attack'], r['defense']) == ('0', '6', '3')]
        assert tuple(int(case[k]) for k in ('captured', 'longest', 'zero')) == metrics
        assert int(case['samples']) == 36
    base.pairs(a, b, work / 'tempo.csv', ('initialOrg', 'attack', 'defense'))
    print('60 pairs, 1440 settled turns PASS', flush=True)


def exits(old, new, gdx):
    # Reuse the actual s32 interception, split and arrival cases. The new
    # minimum applies only at end of settlement, after the final legal exit.
    with TemporaryDirectory() as folder:
        root = Path(folder)
        for v in (20, 28, 31):
            (root / f'v399s{v}').mkdir()
        for file in ('v399s20/PlayerOrderProbe.java', 'v399s28/TurnProbe.java'):
            shutil.copyfile(HERE / file, root / file)
        fixture(root / 'v399s31', HERE / 'v399s31/RetreatProbe.java', [
            ('4 + 4 * lead.template.share(3) + 6 * lead.template.share(4)', 'MoveCost399s28.plain(lead)'),
            ('            assert d.stability == 0;\n            nextTurnOrder(d);', '''            Rally399s32.finish();
            assert Math.abs(d.stability - d.cap() * .08) < 1e-6 : d.stability;
            nextTurnOrder(d);''')])
        original = retreat.run(31, old, gdx)
        with patch.object(retreat, 'HERE', root):
            changed = retreat.run(31, new, gdx)
        assert len(changed) == len(original) == 8
        for a, b in zip(original, changed):
            for k in ('mode', 'scenario', 'combatDays', 'broke', 'rear', 'occupied', 'menA', 'menD'):
                assert a[k] == b[k], (a, b)
            cost = {'armor': 4.5, 'artillery': 5.0}.get(b['scenario'], 4.0)
            assert float(b['cost']) == cost
            prior = float(a['orgAfterAdvance']) + float(a['cost'])
            assert abs(float(b['orgAfterAdvance']) + cost - prior) < 1e-6, (a, b)
    print('Retreat, second defeat, interception and escaped guards PASS', flush=True)


def plans(old, new, gdx, work):
    before = player.run(32, old, gdx)
    after = player.run(33, new, gdx)
    assert len(before) == len(after) == 121
    for a, b in zip(before, after):
        for field in ('scenario', 'turn', 'settled', 'front', 'orders', 'owned', 'held', 'readyProvince'):
            assert a[field] == b[field], (a, b)
    steps = [r for r in after if r['scenario'] == 'column' and r['orders']]
    cost = [float(r['maintained'].split('/')[1]) - float(r['arrival'].split('/')[1]) for r in steps]
    assert cost == [4, 7, 10]
    base.pairs(before, after, work / 'player.csv', ('scenario', 'turn'))
    a, b = ai.run(32, old, gdx), ai.run(33, new, gdx)
    assert len(a) == len(b) == 115
    assert len({r['scenario'] for r in b}) == 27
    for previous, current in zip(a, b):
        if current['scenario'] in ('fork', 'forkRev', 'reserve', 'reserveRev') and current['turn'] == '6':
            assert not current['openTargets'] and '1@34/10.000' in current['start']
            assert int(current['gained']) + 1 == int(previous['gained'])
        else:
            for key in ('routes', 'openTargets', 'owned', 'combatDays'):
                assert previous[key] == current[key], (previous, current)
    base.pairs(a, b, work / 'ai.csv', ('scenario', 'turn'))
    first = ai.graph_results(32, old, gdx)
    second = ai.graph_results(33, new, gdx)
    assert first.keys() == second.keys() and len(first) == 100
    with (work / 'graphs.csv').open('x', encoding='utf-8', newline='') as f:
        writer = csv.writer(f, lineterminator='\n')
        writer.writerow(('map', 's32_gained', 's33_gained'))
        for name in first:
            assert first[name][0] == second[name][0]
            writer.writerow((name, first[name][1] - 2, second[name][1] - 2))
    print('Player orders, 27 AI cases and 100 maps with seed 311239 PASS', flush=True)


def assault(old, new, gdx, work):
    a, trend = legacy.run_campaign(31, old, gdx, work)
    b, active = legacy.run_campaign(31, new, gdx, work)
    assert trend == active and len(active) == 29
    for version, rows in (('s32', a), ('s33', b)):
        for row in rows:
            assert row['broke'] == row['rear'] == row['occupied']
            row['version'] = version
    base.pairs(a, b, work / 'campaigns.csv',
               ('scenario', 'initialCap', 'delivery', 'combatDays', 'broke', 'kitLostA', 'kitLostD'))
    base.check_frontline(old, new, gdx, work)
    path = work / 'frontline.csv'
    text = path.read_text(encoding='utf-8').replace('s28_', 's32_').replace('s29_', 's33_')
    rows = list(csv.DictReader(text.splitlines()))
    assert len(rows) == 84
    # The smaller frontage changes deployment, casualties and capture times.
    assert [sum(int(r[v + '_took']) > 0 for r in rows) for v in ('s32', 's33')] == [73, 71]
    for r in rows:
        if int(r['aa']) == int(r['dd']) == 1:
            assert all(r['s32_' + k] == r['s33_' + k] for k in ('first', 'took', 'gearA', 'gearD')), r
    path.write_bytes(text.encode())
    print('Nine campaigns, 29 live records and 84 first assaults PASS', flush=True)


def suite(work, gdx, args):
    old, new = work / 'whole32.jar', work / 'whole33.jar'
    markers.check(args.baseline, args.smali, args.dex)
    markers.replay(new, gdx)
    terrain.check(old, new, gdx, work)
    terrain.moves(new, gdx)
    chases(old, new, gdx, work)
    exits(old, new, gdx)
    plans(old, new, gdx, work)
    assault(old, new, gdx, work)


if __name__ == '__main__':
    outputs = ('terrain.csv', 'tempo.csv', 'player.csv', 'ai.csv', 'graphs.csv', 'campaigns.csv', 'frontline.csv')
    run_pair(32, 33, suite, outputs, __doc__)
