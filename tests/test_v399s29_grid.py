"""Sweep four garrison types, two unit types and 80 initial deployments for four turns."""
import argparse
from collections import Counter
import csv
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import test_v399s29_fill as fill
from test_v399s27_campaign import replace_once


def sweep(version, jar, gdx):
    # Reuse the full settlement assertions and host. Only the starting forces vary.
    source = (fill.HERE / "v399s29/FillProbe.java").read_text(encoding="utf-8")
    source = source[:source.index('        for (String site : new String[]{"plain", "capital", "port", "fort"})')]
    source = replace_once(source, 'name.startsWith("fallback") ? 0 : .5;', '0;')
    source = replace_once(source, 'if (!name.equals("plan")) for (int i = 0; i < 8; i++) add(20);',
                          '''int enemy = name.startsWith("motor") ? 24 : 8;
        for (int i = 0; i < enemy; i++) ThreeDayCampaign.add(20, 10, 0, 0, 0);''')
    # The original motor test always starts at 41. This sweep also starts
    # on the line itself. Charge actual moves, including intermediate cells.
    source = replace_once(source, 'Map<Long, Integer> sent = new HashMap<>();',
                          '''Map<Long, Integer> sent = new HashMap<>();
            Map<Long, Integer> distance = new HashMap<>();''')
    source = replace_once(source, 'Integer duplicate = sent.put(id, o.to);',
                          '''distance.put(id, o.viaPlusOne > 0 ? 2 : 1);
                    Integer duplicate = sent.put(id, o.to);''')
    source = replace_once(source, 'int legs = d.province == 41 ? 0 : d.province == 40 ? 1 : 2;',
                          'int legs = distance.getOrDefault(d.id, 0);')
    source += '''        for (String kind : new String[]{"foot", "motor"}) {
            for (String site : new String[]{"plain", "capital", "port", "fort"}) {
                for (int i = 1; i < 81; i++) {
                    setup(kind + "-" + site + "-" + i, site);
                    int value = i;
                    for (int cell : new int[]{10, 11, 40, 41}) {
                        for (int n = 0; n < value % 3; n++) {
                            if (kind.equals("foot")) add(cell);
                            else ThreeDayCampaign.add(cell, 0, 0, 8, 0);
                        }
                        value /= 3;
                    }
                    play(4);
                }
            }
        }
    }
}
'''
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        (root / "v399s29").mkdir()
        (root / "v399s29/FillProbe.java").write_text(source, encoding="utf-8")
        with patch.object(fill, "HERE", root):
            return fill.run(version, jar, gdx)


def count(version, rows):
    result = {}
    seen = set()
    for row in rows:
        kind, site, deployment = row["scenario"].split("-")
        turn = int(row["turn"])
        key = kind, site, int(deployment), turn
        if row["version"] != f"s{version}" or key in seen or int(row["combatDays"]):
            raise AssertionError(row)
        seen.add(key)
        counts = result.setdefault((kind, site), Counter())
        counts["turns"] += 1
        units = Counter(int(unit.split("@")[1].split("/")[0]) for unit in row["start"].split("|"))
        before = [units[i] for i in (10, 11)]
        after = [int(row[k]) for k in ("left", "right")]
        emptied = any(a > 0 and b == 0 for a, b in zip(before, after))
        # Count only the adjacent rear on turn one. By turn three both rear
        # provinces are within reach. Do not require two divisions on any front.
        covered = sum(n > 0 for n in after)
        donors = units[40] + (units[41] if turn >= 3 else 0)
        expected = min(2, sum(n > 0 for n in before) + donors)
        missed = turn != 2 and covered < expected
        counts["emptied"] += emptied
        counts["missed"] += missed
        counts["either"] += emptied or missed
        if version == 29 and (emptied or missed):
            raise AssertionError(row)
    if len(seen) != 2560 or len(result) != 8 or any(c["turns"] != 320 for c in result.values()):
        raise AssertionError("Incomplete coverage sweep")
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    args = parser.parse_args()
    samples = {}
    for version, jar in ((28, args.baseline_jar), (29, args.jar)):
        rows = sweep(version, jar, args.gdx)
        samples[version] = count(version, rows)
        print(version, sum(samples[version].values(), Counter()))
        starts = {row["scenario"]: row["start"] for row in rows if row["turn"] == "1"}
        if version == 28:
            initial = starts
        elif initial != starts:
            raise AssertionError("Different deployments")
    with args.output.open("x", newline="", encoding="utf-8") as f:
        writer = csv.writer(f, lineterminator="\n")
        fields = ("turns", "emptied", "missed", "either")
        writer.writerow(("version", "type", "site", *fields))
        for key in sorted(samples[28]):
            for version in (28, 29):
                writer.writerow((version, *key, *(samples[version][key][k] for k in fields)))
