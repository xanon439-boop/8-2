"""Compare settled land turns on whole s27 and s28 DEX exports."""

import argparse
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s27_campaign import HERE, JAVA, JAVAC, PACKAGE, fixtures, replace_once
from test_v399s27_core import sources


def map_sources(root):
    # Keep the s27 combat host. Add aiCore dependencies and index territory
    # by current owner so that new front lines participate in the next turn.
    host, campaign = fixtures(root)
    src = host.read_text(encoding="utf-8")
    for marker, replacement in (
        ("int getNumOfProvinces() { return 2; }", """List<Integer> territory() {
        List<Integer> ids = new ArrayList<>();
        for (Map.Entry<Integer, Province> cell : CFG.game.cells.entrySet())
            if (cell.getValue().owner == getCivID()) ids.add(cell.getKey());
        Collections.sort(ids);
        return ids;
    }
    int getNumOfProvinces() { return territory().size(); }"""),
        ("int getCapitalProvinceID() { return -1; }", """int getCapitalProvinceID() {
        for (int id : territory()) if (CFG.game.getProvince(id).getIsCapital()) return id;
        return -1;
    }"""),
        ("return 10 + index;", "return territory().get(index);"),
        ("class Civilization {", "class Civilization { int getMovePoints() { return 999; }"),
        ("class Save_Civ_GameData {", "class Save_Civ_GameData { Research.State researchProjects;"),
        ("class WarDiplomacyRules {", """class WarDiplomacyRules {
    static Set<Integer> claimThreatsOn(int c) { return Collections.emptySet(); }"""),
        ("class ArmyTransit {", """class ArmyTransit {
    static void checkAll() {}
    static boolean war(int a, int b) { return CFG.game.getCivsAtWar(a, b); }"""),
        ("class CatalogFilesAuthority {", "class CatalogFilesAuthority { static void generals() {}"),
        ("ThreeDayCampaign.hit();", "MapProbe.hit();"),
    ):
        src = replace_once(src, marker, replacement)
    host.write_text(src, encoding="utf-8")
    # LandMarch.resume verifies Android references on the second leg of a route.
    android = root / "android"
    android.mkdir()
    stubs = [p for p in sources(android) if p.stem in
             {"Activity", "AlertDialog", "Context", "DialogInterface", "View"}]
    return [host, campaign, *stubs, HERE / "v399s20/PlayerOrderProbe.java",
            HERE / "v399s27/TurnProbe.java", HERE / "v399s28/MapProbe.java"]


def run(version, jar, gdx):
    with TemporaryDirectory() as folder:
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                        "-d", folder, *map_sources(Path(folder))], check=True)
        output = subprocess.check_output([JAVA, "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8",
                                          "-cp", folder + os.pathsep + cp, PACKAGE + "MapProbe",
                                          str(version)], timeout=120, encoding="utf-8")
    return list(csv.DictReader(io.StringIO(output)))


# Cumulative captures after each three-day turn. Order totals alone miss jobs
# that are canceled during settlement and duplicate moves to the same target.
CAPTURES = {
    "column": ((1, 1, 2, 2, 3), (1, 2, 3, 4, 5)),
    "fan": ((1, 2), (3, 6)),
    "mixed": ((1, 1, 2, 2, 3, 4), (1, 2, 2, 2, 3, 4)),
    "rear": ((1, 1), (1, 2)),
    "follow": ((1, 2), (1, 2)),
    "split": ((1, 2), (1, 2)),
    "inflight": ((2,), (2,)),
    "flank": ((1, 1), (0, 0)),
    "capital": ((1, 1), (0, 0)),
    "drain": ((0, 0, 0, 0, 0), (1, 1, 1, 2, 2)),
    "threshold": ((0, 0), (0, 1)),
    "rest": ((0, 0, 0, 0), (0, 0, 0, 1)),
    "reinforce": ((0, 0), (0, 0)),
    "continue": ((0, 0, 0, 0, 0, 0, 0, 0), (0, 0, 0, 0, 0, 1, 1, 1)),
    "shortKit": ((0, 0), (1, 2)),
    "reducedCap": ((0,), (1,)),
    "invalid": ((1, 1), (1, 1)),
    "crossPlain": ((0, 0), (0, 0)),
    "crossCapital": ((0, 0), (0, 0)),
    "crossFort": ((0, 0), (0, 0)),
    "crossPort": ((0, 0), (0, 0)),
}


def verify(version, rows):
    results = {}
    for row in rows:
        name, turn = row["scenario"], int(row["turn"])
        key = name, turn
        if row["version"] != f"s{version}" or key in results or int(row["settled"]) != 45 + turn:
            raise AssertionError(f"Invalid map result {row}")
        results[key] = row

    for name, variants in CAPTURES.items():
        for t, expected in enumerate(variants[version - 27], 1):
            row = results.pop((name, t), None)
            if row is None or int(row["gained"]) != expected:
                raise AssertionError(f"s{version} {name} turn {t} expected {expected} captures, got {row}")
    if results:
        raise AssertionError(f"Unexpected turns {results.keys()}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    parser.add_argument("--output", type=Path, help="New CSV for paired turns")
    args = parser.parse_args()
    baseline = run(27, args.baseline_jar, args.gdx)
    verify(27, baseline)
    candidate = run(28, args.jar, args.gdx)
    verify(28, candidate)
    pairs = []
    for older, newer in zip(baseline, candidate):
        if (older["scenario"], older["turn"]) != (newer["scenario"], newer["turn"]):
            raise AssertionError(f"Mismatched scenarios {older} vs {newer}")
        if older["turn"] == "1":
            # Full-strength organization changed from 88 to 60. Compare positions
            # for those units and absolute organization in threshold scenarios.
            fixed = older["scenario"] in {"threshold", "drain", "rest", "reinforce", "continue", "reducedCap"}
            formations = [[d if fixed else d.partition("/")[0] for d in row["start"].split("|")]
                          for row in (older, newer)]
            if formations[0] != formations[1]:
                raise AssertionError(f"Different starting forces {older} vs {newer}")
        pairs.extend((older, newer))
        print(f"{older['scenario']:9} turn {older['turn']}", " ".join(
            f"{k}={older[k]} -> {newer[k]}" for k in ("gained", "empty", "assault", "transfer", "combatDays")))
    if args.output:
        with args.output.open("x", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=pairs[0].keys(), lineterminator="\n")
            writer.writeheader()
            writer.writerows(pairs)


if __name__ == "__main__":
    main()
