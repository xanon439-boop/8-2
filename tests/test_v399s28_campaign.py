"""Replay the same AI campaigns on two independent whole DEX exports."""

import argparse
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE
from test_v399s27_campaign import fixtures


def run(version, jar, gdx):
    with TemporaryDirectory() as folder:
        host, campaign = fixtures(Path(folder))
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        host, HERE / "v399s20/PlayerOrderProbe.java", campaign,
                        HERE / "v399s28/TurnProbe.java"], check=True)
        result = subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                                 "-cp", folder + os.pathsep + cp, PACKAGE + "TurnProbe", str(version)],
                                check=True, timeout=90, stdout=subprocess.PIPE, encoding="utf-8")
    rows = list(csv.DictReader(io.StringIO(result.stdout)))
    if len(rows) != 9 or len({row["scenario"] for row in rows}) != 9:
        raise AssertionError(f"Expected 9 distinct campaigns for {jar}")
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, required=True, type=Path)
    parser.add_argument("--output", type=Path, help="New CSV file for paired results")
    args = parser.parse_args()
    old = run(27, args.baseline_jar, args.gdx)
    new = run(28, args.jar, args.gdx)
    pairs = []
    for a, b in zip(old, new):
        if a["scenario"] != b["scenario"]:
            raise AssertionError(f"Different campaigns: {a}, {b}")
        if a["scenario"] == "depot":
            for key in ("first", "delivery"):
                if a[key] != b[key]:
                    raise AssertionError(f"Different depot conditions for {key}: {a}, {b}")
        pairs.extend((a, b))
        print(f"{a['scenario']:12}", " ".join(
            f"{key}={a[key]} -> {b[key]}" for key in
            ("first", "attacks", "orders", "combatDays", "stop", "restart", "occupied", "held50", "kitLostA")))
    if args.output:
        with args.output.open("x", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=old[0].keys(), lineterminator="\n")
            writer.writeheader()
            writer.writerows(pairs)


if __name__ == "__main__":
    main()
