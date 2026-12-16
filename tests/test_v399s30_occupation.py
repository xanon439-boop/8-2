"""Replay occupation settlement, old province saves and the ten-turn war check in both DEX exports."""
import argparse
import csv
import os
from math import isclose
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE

FIELDS = ("version scenario turn global_turn war controller messages occ_owner resistance compliance "
          "high garrison_before garrison manpower_used equipment_issued equipment_held sabotage "
          "factory_factor").split()
# At 125/500 the first tick is exempt. Attrition takes the guard below 25% on the next tick.
RETURNS = {"standard": 10, "lenient": 6, "below25": 3, "at25": 4, "legacy": 1}
CASES = (*RETURNS, "strict", "stationed", "landless", "resupply", "peace", "rebels")


def run(version, jar, gdx, folder):
    cp = os.pathsep.join(map(str, (folder, jar, gdx)))
    result = subprocess.run([JAVA, "-Xverify:all", "-ea", "-cp", cp, PACKAGE + "OccupationProbe",
                             str(version), Path(folder) / "province.bin"],
                            check=True, text=True, stdout=subprocess.PIPE, timeout=90)
    cases = {name: [] for name in CASES}
    for row in csv.DictReader(result.stdout.splitlines(), fieldnames=FIELDS):
        cases[row["scenario"]].append(row)
    for name, rows in cases.items():
        flip = RETURNS.get(name) if version == 29 else None
        if name == "peace":
            flip = 7
        assert len(rows) == (flip or 120), (version, name, len(rows))
        for t, row in enumerate(rows, 1):
            assert int(row["turn"]) == t and row["version"] == f"s{version}", row
            assert int(row["controller"]) == (2 if t == flip else 1), row
            assert int(row["messages"]) == (name == "peace" and t == flip), row
            if t == flip:
                assert row["factory_factor"] == "", row
            else:
                assert row["occ_owner"] == "1" and 0 < float(row["factory_factor"]) < 1, row
    assert cases["peace"][-1]["global_turn"] == "50"
    costs = cases["resupply"]
    last = costs[-1]
    assert int(last["manpower_used"]) - int(last["garrison"]) == 32, last
    assert isclose(float(last["equipment_issued"]) - float(last["equipment_held"]), 3.2), last
    assert [int(r["sabotage"]) for r in costs[:6]] == [5, 4, 3, 2, 1, 0]
    # Standard occupation law has a unit output multiplier. Apply the 5% floor after sabotage.
    for t, row in enumerate(costs[:6], 1):
        normal = .25 + .65 * float(row["compliance"]) / 100 - .25 * float(row["resistance"]) / 100
        expected = max(.05, normal * .5 if t <= 5 else normal)
        assert (expected == .05) == (t <= 3), row
        assert isclose(float(row["factory_factor"]), expected, rel_tol=1e-6), row
    return cases


def compare(old, new):
    assert old["below25"][0]["high"] == "1" and old["at25"][0]["high"] == "0"
    # Match every shared tick until the old build clears occupation data on return.
    for name, rows in old.items():
        for a, b in zip(rows, new[name]):
            if a["controller"] == b["controller"]:
                assert all(a[k] == b[k] for k in FIELDS if k not in ("version", "high")), (a, b)
    for name in RETURNS:
        assert float(new[name][-1]["resistance"]) > 60, name
    assert new["legacy"][0]["resistance"] == new["standard"][9]["resistance"]
    # Stationed troops blocked the old transfer without changing resistance or output.
    for a, b in zip(old["stationed"], new["standard"]):
        for key in ("resistance", "compliance", "sabotage", "factory_factor"):
            assert a[key] == b[key], (a, b)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    with TemporaryDirectory() as folder:
        cp = os.pathsep.join(map(str, (args.baseline_jar, args.gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                        "-d", folder, HERE / "v399s30/OccupationProbe.java"], check=True)
        old = run(29, args.baseline_jar, args.gdx, folder)
        new = run(30, args.jar, args.gdx, folder)
        compare(old, new)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=FIELDS, lineterminator="\n")
        writer.writeheader()
        for cases in (old, new):
            for rows in cases.values():
                writer.writerows(rows)
    print("s29 returns", RETURNS, "s30 held all war cases for 120 turns, peace return on turn 50")
    print("Both builds lost 32 garrison personnel and 3.2 equipment in resupply")


if __name__ == "__main__":
    main()
