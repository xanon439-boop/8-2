"""Replay the s31 and s32 DEX pair. Update only expectations affected by rallying."""
import csv
import shutil
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from run_v399s29_sim import run_pair
import test_v399s29_regression as base
import test_v399s31_regression as legacy
import test_v399s31_retreat as retreat
import test_v399s31_ai as ai
import test_v399s31_player as player
import test_v399s32_build as build
import test_v399s32_pursuit as pursuit


def movement(jar, gdx, work):
    # This fixture wins on day one. The new defender has 21.6 hours to rest.
    probe = legacy.movement
    edits = [(a, b.replace('defender.stability == 0 && defender.retreatTurn',
                           'Math.abs(defender.stability - 3) < 1e-6 && defender.retreatTurn'))
             for a, b in legacy.MOVEMENT]
    with TemporaryDirectory(dir=work) as tmp, patch.object(probe, 'fixtures', base.dry_map):
        root = Path(tmp)
        for name in ('v399s20/PlayerOrderProbe.java', 'v399s27/TurnProbe.java'):
            (root / name).parent.mkdir()
            shutil.copyfile(legacy.HERE / name, root / name)
        folder = root / 'v399s28'
        folder.mkdir()
        legacy.fixture(folder, legacy.HERE / 'v399s28/MovementProbe.java', edits)
        with patch.object(probe, 'HERE', root):
            probe.run(28, jar, gdx)


def map_check(jar, gdx):
    maps = legacy.maps
    original = maps.map_sources
    # Days spent on the current province and the next are counted separately.
    # On "continue" the division breaks on day two and has no partial credit.
    edits = [(a, b.replace('assert defender.stability == Math.max(0, (t - 5) * 5);',
                           '''double expected = t < 6 ? 0 : t == 6 ? 10 : 17.0977 + 5 * (t - 7);
                    assert Math.abs(defender.stability - expected) < 1e-5;''')) for a, b in legacy.MAP]
    edits.extend([
        ('new int[]{3, 3, 1, 0, 0, 0}', 'new int[]{3, 3, 1, 1, 0, 0}'),
        ('int keep = candidate && t == 2 && !name.equals("crossPlain") ? 1 : 0;', 'int keep = 0;'),
        ('int keep = mode.equals("Plain") ? 0 : 1;', '''int keep = reserved ? 1
                : mode.equals("Capital") || mode.equals("Fort") ? Math.max(0, count - 2)
                : mode.equals("Port") && count > 2 ? 1 : 0;'''),
        ('if (count == 4) assert reached.size() == 2 - keep : label;',
         'assert reached.size() == Math.min(2, count - (reserved ? 1 : 0)) : label;')])

    def generate(root):
        files = original(root)
        base.no_river(files[0])
        files[-1] = legacy.fixture(root, files[-1], edits)
        return files

    expected = {'mixed': ((), (1, 2, 3, 4, 4, 4)), 'continue': ((), (0, 0, 0, 1, 1, 1, 1, 1))}
    with patch.object(maps, 'map_sources', generate), patch.dict(maps.CAPTURES, expected):
        maps.verify(28, maps.run(28, jar, gdx))


def plans(old, new, gdx, work):
    before, after = player.run(31, old, gdx), player.run(32, new, gdx)
    player.verify(31, before)
    assert len(before) == len(after)
    for a, b in zip(before, after):
        assert a['scenario'] == b['scenario'] and a['turn'] == b['turn']
        assert a['owned'] == b['owned'] and a['held'] == b['held'] and b['version'] == 's32'
        if b['scenario'] != 'wideBattle':
            assert dict(a, version='s32') == b, (a, b)
    active = [r for r in after if r['scenario'] == 'wideBattle']
    assert [int(r['combatDays']) for r in active] == [3, 3, 3, 0, 1] + [0] * 7
    assert [player.positions(r)[1] for r in active[2:5]] == [21, 31, 41]
    base.pairs(before, after, work / 'player.csv', ('scenario', 'turn'))


def compare(old, new, gdx, work):
    pursuit.compare(old, new, gdx, work / 'pursuit.csv')
    assert retreat.run(31, old, gdx) == retreat.run(31, new, gdx)
    movement(new, gdx, work)
    map_check(new, gdx)
    plans(old, new, gdx, work)
    print('Player plans, movement and map checks PASS', flush=True)
    a = ai.run(31, old, gdx)
    ai.verify(31, a)
    assert a == ai.run(31, new, gdx)
    assert ai.graph_results(31, old, gdx) == ai.graph_results(32, new, gdx)
    print('27 AI maps and 100 seeded AI maps PASS', flush=True)
    previous, trend = legacy.run_campaign(31, old, gdx, work)
    current, active = legacy.run_campaign(31, new, gdx, work)
    assert trend == active and len(active) == 29
    for row in current:
        assert row['broke'] == row['rear'] == row['occupied']
        row['version'] = 's32'
    base.pairs(previous, current, work / 'campaigns.csv',
               ('scenario', 'initialCap', 'delivery', 'combatDays', 'broke', 'kitLostA', 'kitLostD'))
    base.check_frontline(old, new, gdx, work)
    path = work / 'frontline.csv'
    text = path.read_text(encoding='utf-8').replace('s28_', 's31_').replace('s29_', 's32_')
    rows = list(csv.DictReader(text.splitlines()))
    assert len(rows) == 84
    for row in rows:
        assert all(row['s31_' + k] == row['s32_' + k] for k in ('first', 'took', 'gearA', 'gearD')), row
    path.write_bytes(text.encode())
    print('Nine campaigns, 29 active battle records and 84 first assaults PASS', flush=True)


def suite(work, gdx, args):
    build.check(args.baseline, args.smali, args.dex)
    compare(work / 'whole31.jar', work / 'whole32.jar', gdx, work)


if __name__ == '__main__':
    run_pair(31, 32, suite, ('pursuit.csv', 'player.csv', 'campaigns.csv', 'frontline.csv'), __doc__)
