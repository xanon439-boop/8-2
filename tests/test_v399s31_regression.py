"""Compare s30 and s31 land settlements using the s29 regression fixtures."""
import argparse
import csv
import io
import os
import subprocess
from pathlib import Path
import shutil
from tempfile import TemporaryDirectory
from unittest.mock import patch

import test_v399s29_regression as old
from test_v399s29_regression import HERE, JAVA, JAVAC, PACKAGE, fixture, maps, movement


# A completed order no longer increments the ongoing battle clock. The two
# final daily hits and advance cost are still checked against s30.
MOVEMENT = [
    ('assert hits == 2 && battle.battleDays397k == 6;',
     'assert hits == 2 && battle.battleDays397k == 3 : hits + "/" + battle.battleDays397k;'),
    ('''assert attacker.moving && attacker.stability > 0 && attacker.stability < attacker.cap() / 5;
        assert defender.stability == 0 && Land397l.pending(defender);
        double beforeAdvance = attacker.stability;
        // Forced retreat takes effect after a delay. The winner is still
        // completing its original order, even on days without casualties.
        for (int i = 0; i < 3 && attacker.moving; ++i) {
            Land397l.maintain(2, DivisionRuntime.state(2));
            step();
            assert hits == 0;
        }''', '''assert defender.stability == 0 && defender.retreatTurn == Game_Calendar.TURN_ID;
        double beforeAdvance = 9.285166676236008;'''),
    ('''assert Land397l.pending(d);
        checkOrg(d, 10);
        Game_Calendar.TURN_ID = d.withdrawDue397l;''',
     '''assert d.retreatTurn == Game_Calendar.TURN_ID && d.province == 40 && !Land397l.pending(d);
        checkOrg(d, 5);'''),
]

MAP = [
    ('cell(20).owner == (t >= 5 ? 1 : 2)', 'cell(20).owner == (t >= 3 ? 1 : 2)'),
    ('assert Land397l.pending(defender) == (t < 6);', 'assert !Land397l.pending(defender);'),
    ('assert defender.province == (t < 6 ? 20 : 30);', 'assert defender.province == 30;'),
    ('if (t <= 6) assert defender.stability == 0;', 'assert defender.stability == Math.max(0, (t - 5) * 5);'),
    ('d.moving == (t < 6) && d.province == (t >= 6 ? 20 : 10)',
     'd.moving == (t < 4) && d.province == (t >= 4 ? 20 : 10)'),
]

# An empty order queue at victory is not a premature stop.
CAMPAIGN = [
    ('if (a.orders.isEmpty() && !Land397l.pending(d) && stop == 0)',
     'if (a.orders.isEmpty() && d.stability > 0 && !Land397l.pending(d) && stop == 0)'),
    ('assert Land397l.pending(d) && d.withdrawDue397l == now + 2;',
     'assert !Land397l.pending(d) && d.province == 21 && d.retreatTurn == now;'),
    ('now == broke + 2', 'now == broke'),
    ('rear > broke', 'rear == broke && occupied == broke'),
    ('else assert Land397l.pending(d);',
     'else assert !Land397l.pending(d) && d.province == 21 && d.retreatTurn == now;'),
]


def check_movement(baseline, jar, gdx, output):
    with TemporaryDirectory(dir=output) as tmp, patch.object(movement, 'fixtures', old.dry_map):
        root = Path(tmp)
        for name in ('v399s20/PlayerOrderProbe.java', 'v399s27/TurnProbe.java'):
            (root / name).parent.mkdir()
            shutil.copyfile(HERE / name, root / name)
        folder = root / 'v399s28'
        folder.mkdir()
        source = HERE / 'v399s28/MovementProbe.java'
        with patch.object(movement, 'HERE', root):
            fixture(folder, source, [('double beforeAdvance = attacker.stability;',
                                     'double beforeAdvance = attacker.stability; checkOrg(attacker, 9.285166676236008);')])
            movement.run(28, baseline, gdx)
            fixture(folder, source, MOVEMENT)
            movement.run(28, jar, gdx)


def check_map(baseline, jar, gdx, output):
    original = maps.map_sources

    def revised(root):
        files = original(root)
        old.no_river(files[0])
        files[-1] = fixture(root, files[-1], [
            ('int keep = candidate && t == 2 && !name.equals("crossPlain") ? 1 : 0;',
             'int keep = 0;'),
            ('int keep = mode.equals("Plain") ? 0 : 1;', '''int keep = reserved ? 1
                : mode.equals("Capital") || mode.equals("Fort") ? Math.max(0, count - 2)
                : mode.equals("Port") && count > 2 ? 1 : 0;'''),
            ('if (count == 4) assert reached.size() == 2 - keep : label;',
             'assert reached.size() == Math.min(2, count - (reserved ? 1 : 0)) : label;')])
        if immediate:
            fixture(root, files[-1], MAP)
        return files

    with patch.object(maps, 'map_sources', revised):
        immediate = False
        before = maps.run(28, baseline, gdx)
        maps.verify(28, before)
        immediate = True
        after = maps.run(28, jar, gdx)
        captures = {'mixed': ((), (1, 2, 3, 4, 4, 4)), 'continue': ((), (0, 0, 0, 1, 1, 1, 1, 1))}
        with patch.dict(maps.CAPTURES, captures):
            maps.verify(28, after)
    pairs(before, after, output / 'map.csv', ('scenario', 'turn'))


def pairs(before, after, path, keys):
    for version, rows in [('s30', before), ('s31', after)]:
        for row in rows:
            row['version'] = version
    old.pairs(before, after, path, keys)


def run_campaign(version, jar, gdx, output):
    with TemporaryDirectory(dir=output) as tmp:
        root = Path(tmp)
        host, game = old.dry_map(root)
        edits = [('sustain = args[0].equals("28");', 'sustain = true;')]
        # The s29 observer logs each ongoing battle before replenishment.
        edits.append(('int now = Game_Calendar.TURN_ID;\n            if (battle != null) {', '''
            int now = Game_Calendar.TURN_ID;
            if (battle != null) {
                DivisionMap.CombatBubble record = DivisionMap.COMBATS.get(battle.cell);
                if (record != null && record.days397k > 0 && record.ongoing397k != null
                        && !record.ongoing397k.isEmpty()) {
                    double live = BubbleBalance399s29.attacker(record);
                    boolean withdraw = BubbleBalance399s29.withdrawing(record);
                    assert withdraw == !Daily398t.hasReady(battle.allD) : scenario + " " + now;
                    assert withdraw || live == Math.round(live) && live >= 2 && live <= 98 : live;
                    System.err.println("BATTLE," + scenario + "," + now + "," + record.days397k
                        + "," + battle.allA.size() + "," + battle.allD.size()
                        + "," + Math.round(record.attackerPct) + "," + (withdraw ? "守退" : Integer.toString((int)live))
                        + "," + Daily398t.hasReady(battle.allA) + "," + Daily398t.hasReady(battle.allD));
                }'''))
        if version == 31:
            edits.extend(CAMPAIGN)
        probe = fixture(root, HERE / "v399s28/TurnProbe.java", edits)
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", root,
                        host, HERE / "v399s20/PlayerOrderProbe.java", game, probe], check=True)
        result = subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                                 "-cp", tmp + os.pathsep + cp, PACKAGE + "TurnProbe", str(version)],
                                timeout=120, capture_output=True, encoding="utf-8")
        data = []
        for line in result.stderr.splitlines():
            if line.startswith("BATTLE,"):
                data.append(line.partition(",")[2])
            else:
                print(line, flush=True)
        result.check_returncode()
    rows = list(csv.DictReader(io.StringIO(result.stdout)))
    if len(rows) != 9 or len({row["scenario"] for row in rows}) != 9:
        raise AssertionError("Incomplete campaigns")
    return rows, data


def check_campaign(baseline, jar, gdx, output):
    before, trend = run_campaign(30, baseline, gdx, output)
    after, active = run_campaign(31, jar, gdx, output)
    # Final settlements no longer leave seven ongoing withdrawal bubbles.
    expected = [line for line in trend if ',守退,' not in line]
    if len(trend) != 36 or len(expected) != 29 or active != expected:
        raise AssertionError(f'Unexpected battle samples: s30={trend}, s31={active}')
    with (output / 'trend.csv').open('x', encoding='utf-8', newline='') as stream:
        stream.write('scenario,turn,days,allA,allD,original,live,readyA,readyD\n')
        stream.write('\n'.join(active) + '\n')
    for row in after:
        if row['broke'] != row['rear'] or row['rear'] != row['occupied']:
            raise AssertionError(row)
    pairs(before, after, output / 'campaigns.csv',
          ('scenario', 'initialCap', 'delivery', 'combatDays', 'broke', 'kitLostA', 'kitLostD'))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('baseline-jar', 'jar', 'gdx', 'output'):
        parser.add_argument('--' + key, type=Path, required=True)
    parser.add_argument('--only', choices=('movement', 'map', 'campaign'))
    args = parser.parse_args()
    args.output.mkdir(exist_ok=True, parents=True)
    for check in (check_movement, check_map, check_campaign):
        if not args.only or args.only == check.__name__[6:]:
            print(check.__name__, flush=True)
            check(args.baseline_jar, args.jar, args.gdx, args.output)
            print('s30 and s31 passed', check.__name__)
