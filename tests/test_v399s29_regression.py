"""Replay prior order, settlement and campaign probes with s29 fixture expectations."""
import argparse
import csv
import io
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from unittest.mock import patch

import test_v399s26_frontline as frontline
from test_v399s27_campaign import fixtures
from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE
from test_v399s25_ai import fixture
import test_v399s28_map as maps
import test_v399s28_movement as movement
import test_v399s28_orders as orders
import test_v399s28_stats as stats


def no_river(host):
    # These old fixtures contain no rivers. The new observer reads the same crossing.
    fixture(host.parent, host, [("class RiverCombat397j {", """class RiverCombat397j {
    static double attackMultiplier(DivisionModel.Division d, int target) { return 1; }""")])


def dry_map(root):
    host, campaign = fixtures(root)
    no_river(host)
    return host, campaign


def check_stats(old, new, gdx, output):
    previous = stats.candidate

    def current(root, source):
        probe = previous(root, source)
        # t.recovery() is the unscaled base. Normal recovery now uses 5/18.
        return fixture(root, probe, [
            ('recover(mix(), 3.9);', 'recover(mix(), 13. / 3);'),
            ('recover(template(0, 2), 3);', 'recover(template(0, 2), 10. / 3);'),
            ('recover(support(2), 3);', 'recover(support(2), 10. / 3);'),
            ('recover(template(0,0,0,0,0,0,0,0), 4.5);', 'recover(template(0,0,0,0,0,0,0,0), 5);'),
            ('"每回合恢复", "4.5", "3.9", "−0.6"', '"每回合恢复", "5", "4.3", "−0.7"'),
            ('s28 7 battalions', 's29 7 battalions')])

    stats.run("28", old, gdx)
    with patch.object(stats, "candidate", current):
        stats.run("29", new, gdx)


def check_orders(old, new, gdx, output):
    before = orders.run(28, old, gdx)
    with TemporaryDirectory() as tmp:
        probe = fixture(Path(tmp), orders.PROBE, [
            ('"28".equals(args[0])', '"29".equals(args[0])'),
            ('mode.equals("ready") || mode.equals("above20%")',
             'mode.equals("ready") || mode.equals("above20%") || mode.equals("capital")'),
            ('assert Arrays.asList(20, 22, 23).containsAll(sent);',
             'assert sent.equals(Arrays.asList(11, 20)) : sent;')])
        with patch.object(orders, "PROBE", probe):
            after = orders.run(29, new, gdx)
    for mode in orders.core.MODES:
        for version, decisions in ((28, before), (29, after)):
            rows = [(l + r, d, a) for (l, r, d, entry), (a, _) in decisions.items() if entry == mode]
            if len(rows) != 60 or any((n < d and a) or (n >= 2*d and not a) for n, d, a in rows):
                raise AssertionError((version, mode, rows))
            print(f"s{version} {mode} attacked {sum(a > 0 for _, _, a in rows)}/60")


def check_map(old, new, gdx, output):
    baseline = maps.run(28, old, gdx)
    maps.verify(28, baseline)
    original = maps.map_sources

    def revised(root):
        files = original(root)
        no_river(files[0])
        files[-1] = fixture(root, files[-1], [
            ('int keep = candidate && t == 2 && !name.equals("crossPlain") ? 1 : 0;',
             'int keep = 0;'),
            ('int keep = mode.equals("Plain") ? 0 : 1;', '''int keep = reserved ? 1
                : mode.equals("Capital") || mode.equals("Fort") ? Math.max(0, count - 2)
                : mode.equals("Port") && count > 2 ? 1 : 0;'''),
            ('if (count == 4) assert reached.size() == 2 - keep : label;',
             'assert reached.size() == Math.min(2, count - (reserved ? 1 : 0)) : label;')])
        return files

    # Version 28 selects the existing post-migration roster and exact capture timings.
    with patch.object(maps, "map_sources", revised):
        current = maps.run(28, new, gdx)
    maps.verify(28, current)
    for row in current:
        row["version"] = "s29"
    pairs(baseline, current, output / "map.csv", ("scenario", "turn"))
    print("Verified", len(current), "map turns and 40 motorized cases per version")


def check_movement(old, new, gdx, output):
    with patch.object(movement, "fixtures", dry_map):
        for jar in (old, new):
            print("Using s28 movement requirements for", jar.name, flush=True)
            movement.run(28, jar, gdx)


def check_frontline(old, new, gdx, output):
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        for name in ("player_host", "PlayerOrderProbe", "BattleCampaignProbe"):
            shutil.copyfile(frontline.SRC / (name + ".java"), root / (name + ".java"))
        no_river(root / "player_host.java")
        csv_path = root / "results.csv"
        with patch.object(frontline, "SRC", root):
            frontline.compare(frontline.run(old, gdx), frontline.run(new, gdx), csv_path)
        header, rows = csv_path.read_text(encoding="utf-8").split("\n", 1)
        with (output / "frontline.csv").open("x", encoding="utf-8", newline="") as stream:
            stream.write(header.replace("s25_", "s28_").replace("s26_", "s29_") + "\n" + rows)


def pairs(old, new, path, keys):
    if len(old) != len(new) or not old:
        raise AssertionError("Missing scenarios")
    with path.open("x", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=old[0].keys(), lineterminator="\n")
        writer.writeheader()
        for a, b in zip(old, new):
            if any(a[k] != b[k] for k in keys):
                raise AssertionError((a, b))
            writer.writerows([a, b])


def campaign(version, jar, gdx, output):
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        host, game = dry_map(root)
        edits = [('sustain = args[0].equals("28");', 'sustain = true;')]
        if version == 29:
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
    if version == 29:
        if len(data) != 36 or sum(",守退," in row for row in data) != 7:
            raise AssertionError(f"Unexpected live and withdrawal samples {data}")
        with (output / "trend.csv").open("x", encoding="utf-8", newline="") as stream:
            stream.write("scenario,turn,days,allA,allD,original,live,readyA,readyD\n" + "\n".join(data) + "\n")
        print(len(data), "live battle samples during campaign settlement")
    return rows


def check_campaign(old, new, gdx, output):
    baseline = campaign(28, old, gdx, output)
    current = campaign(29, new, gdx, output)
    pairs(baseline, current, output / "campaigns.csv", ("scenario", "initialCap", "delivery"))


CHECKS = (check_stats, check_orders, check_map, check_movement, check_campaign, check_frontline)
if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + option, required=True, type=Path)
    parser.add_argument("--only", choices=[f.__name__[6:] for f in CHECKS])
    args = parser.parse_args()
    for check in CHECKS:
        if not args.only or args.only == check.__name__[6:]:
            print(check.__name__, flush=True)
            check(args.baseline_jar, args.jar, args.gdx, args.output)
