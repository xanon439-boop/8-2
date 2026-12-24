"""Compare actual battle days and movement on the same map in two whole DEX exports."""

import argparse
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s25_ai import fixture
from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE
from test_v399s29_regression import dry_map


def run(version, jar, gdx):
    with TemporaryDirectory(prefix="retreat31-") as folder:
        root = Path(folder)
        host, campaign = dry_map(root)
        # Count casualty callbacks across both targets of DivisionCombat.advance.
        fixture(root, campaign, [("private static int hits;", "static int hits;")])
        # Expose the defending player for the manual withdrawal command.
        # The map has no sea transit to check at the start of a turn.
        fixture(root, host, [
            ("class Save_Civ_GameData {", "class Save_Civ_GameData { public int iManPower;"),
            ("class ArmyTransit {", "class ArmyTransit { static void checkAll() {}"),
            ("Civilization getCurrentCiv() { return null; }",
             "Civilization viewer; Civilization getCurrentCiv() { return viewer; }"),
            ("class FrontRoster {", """class SeaMap { static void note(String text) {} }
class FrontRoster { static String name(int cell) { return Integer.toString(cell); }"""),
        ])
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", root,
                        host, campaign, HERE / "v399s20/PlayerOrderProbe.java",
                        HERE / "v399s28/TurnProbe.java", HERE / "v399s31/RetreatProbe.java"],
                       check=True)
        result = subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp",
                                 folder + os.pathsep + cp, PACKAGE + "RetreatProbe", str(version)],
                                timeout=90, check=True, stdout=subprocess.PIPE, encoding="utf-8")
    return list(csv.DictReader(io.StringIO(result.stdout)))


def compare(old, new, output):
    # One to three active days per turn. The two turns spent waiting in s30
    # cost no additional battle days. Each advance must charge exactly once.
    days = {"infantry": 15, "artillery": 8, "armor": 4, "lowOrg": 4}
    keys = [(mode, case) for mode in ("AI", "player") for case in days]
    for version, rows, delay in (("s30", old, 2), ("s31", new, 0)):
        if [(r["mode"], r["scenario"]) for r in rows] != keys:
            raise AssertionError(rows)
        for row in rows:
            length = days[row["scenario"]]
            broke = 45 + (length + 2) // 3
            if (row["version"] != version or int(row["combatDays"]) != length
                    or int(row["broke"]) != broke or int(row["rear"]) != broke + delay
                    or int(row["occupied"]) != broke + delay):
                raise AssertionError(row)
    for a, b in zip(old, new):
        if any(a[k] != b[k] for k in ("menA", "menD", "orgAfterAdvance", "cost")):
            raise AssertionError((a, b))
        cost = float(a["cost"])
        if abs(float(a["orgAtBreak"]) - float(b["orgAtBreak"]) - cost) > 1e-7:
            raise AssertionError((a, b))
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("x", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=old[0].keys(), lineterminator="\n")
        writer.writeheader()
        for pair in zip(old, new):
            writer.writerows(pair)
    print(f"{len(keys)} battles per version, unchanged combat days and one advance charge")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    compare(run(30, args.baseline_jar, args.gdx), run(31, args.jar, args.gdx), args.output)
