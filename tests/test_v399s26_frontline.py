"""Compare 84 player front-line campaigns per DEX on JDK 17."""

import argparse
from collections import Counter, defaultdict
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from run_v399s20_sim import PACKAGE, ROOT, SRC
from run_v399s23_sim import COMPILER

SCENARIO = ("attack", "defender", "aa", "dd", "entrench", "plan")
METRICS = ("first", "fights", "took", "gearA", "gearD")


def run(jar, gdx):
    sources = [SRC / f"{name}.java" for name in ("player_host", "PlayerOrderProbe", "BattleCampaignProbe")]
    sources.append(ROOT / "tests/v399s26/LineBenchmark.java")
    libs = os.pathsep.join(map(str, (jar, gdx)))
    with TemporaryDirectory() as classes:
        subprocess.run([*COMPILER, "-cp", libs, "-d", classes, *sources], check=True)
        result = subprocess.run(["java", "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp",
                                 classes + os.pathsep + libs, PACKAGE + "LineBenchmark"],
                                check=True, stdout=subprocess.PIPE, encoding="utf-8", timeout=120)
    rows = list(csv.DictReader(io.StringIO(result.stdout)))
    if len(rows) != 84 or len({scenario(row) for row in rows}) != 84:
        raise AssertionError(f"Expected 84 distinct scenarios for {jar}")
    return rows


def scenario(row):
    return tuple(row[key] for key in SCENARIO)


def compare(old, new, output):
    counts = defaultdict(Counter)
    advances = set()
    pairs = []
    for a, b in zip(old, new):
        key = scenario(a)
        if key != scenario(b):
            raise AssertionError(f"Different scenarios: {key} and {scenario(b)}")
        group = counts[a["attack"]]
        values = list(key)
        for version, row in (("s25", a), ("s26", b)):
            first, fights, took = (int(row[k]) for k in METRICS[:3])
            if not (0 <= first <= 20 and 0 <= fights <= 20 and 0 <= took <= 20
                    and all(0 <= float(row[k]) <= 1 for k in ("gearA", "gearD"))):
                raise AssertionError(f"Invalid {version} metrics: {row}")
            group[version + "first"] += first > 0
            group[version + "took"] += took > 0
            group[version + "duration"] += took
            values.extend(row[k] for k in METRICS)
        pairs.append(values)
        group["failed"] += int(a["took"]) > 0 == int(b["took"])
        group["gained"] += int(b["took"]) > 0 == int(a["took"])
        if b["attack"] == "0000000002" and b["aa"] == "2" and b["dd"] == "1" and int(b["took"]):
            advances.add(int(b["entrench"]))
    if advances != {0, 20}:
        raise AssertionError("Two 9-infantry/1-artillery divisions failed to advance against one")
    if output:
        with output.open("x", encoding="utf-8", newline="") as stream:
            writer = csv.writer(stream, lineterminator="\n")
            writer.writerow([*SCENARIO, *(v + k for v in ("s25_", "s26_") for k in METRICS)])
            writer.writerows(pairs)
    for kind, t in counts.items():
        print(f"{kind:>16} opened {t['s25first']:2} -> {t['s26first']:2}, "
              f"captured {t['s25took']:2} -> {t['s26took']:2}, +{t['gained']}/-{t['failed']}, "
              f"mean captured turn {t['s25duration'] / max(1, t['s25took']):.2f} -> "
              f"{t['s26duration'] / max(1, t['s26took']):.2f}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--output", type=Path, help="New CSV file for paired results")
    args = parser.parse_args()
    compare(run(args.baseline_jar, args.gdx), run(args.jar, args.gdx), args.output)


if __name__ == "__main__":
    main()
