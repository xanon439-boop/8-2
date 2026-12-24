"""Replay the same AI campaigns on two independent whole DEX exports."""

import argparse
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE


def replace_once(source, marker, replacement):
    if source.count(marker) != 1:
        raise AssertionError(f"Changed fixture at {marker}")
    return source.replace(marker, replacement)


def fixtures(folder):
    # Remove BOTH s20 no-op classes so resolveAnimated and checkpoint handling
    # come from the DEX. The map has no war ledger (getWarID returns -1).
    host = folder / "player_host.java"
    source = (HERE / "v399s20" / host.name).read_text(encoding="utf-8")
    for name in ("TurnRecovery", "CombatCheckpoint"):
        start = source.index("class " + name + " {")
        source = source[:start] + source[source.index("\n}", start) + 2:]
    for marker, replacement in (
        ("class CFG {", """class CFG {
    static void exceptionStack(Throwable failure) { throw new AssertionError(failure); }"""),
        ("class Game {", """class Game {
    ReleaseState releaseState162;
    List<int[]> battleRecordsPending;
    String[] campaignTurnIssues;
    void updateWarStatistics_Casualties(int a, int b, int c, int d) {}"""),
        ("class Save_Civ_GameData {", "class Save_Civ_GameData { long frontlineCaptured, frontlinePrisoners;"),
        ("class Province {", "class Province { int getTrueOwnerOfProvince() { return owner; }"),
        ("class WarDiplomacyRules {", """class WarDiplomacyRules {
    static void reset() { dmz = 0; }
    static void recordOccupation(int a, int b, int c) {}"""),
        ("static void profileOut(int i) {}",
         "static void profileOut(int i) { if (i == 10) ThreeDayCampaign.hit(); }"),
        ("class ArmyTransit {",
         "class ArmyTransit { static boolean landfall(int c, int from, int to) { return true; }"),
    ):
        source = replace_once(source, marker, replacement)
    host.write_text(source, encoding="utf-8")
    campaign = folder / "ThreeDayCampaign.java"
    source = (HERE / "v399s26" / campaign.name).read_text(encoding="utf-8")
    source = replace_once(source, "DivisionCombat.resolve(jobs, 20);", "TurnProbe.resolve(jobs);")
    campaign.write_text(source, encoding="utf-8")
    return host, campaign


def run(version, jar, gdx):
    with TemporaryDirectory() as folder:
        host, campaign = fixtures(Path(folder))
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        host, HERE / "v399s20/PlayerOrderProbe.java", campaign,
                        HERE / "v399s27/TurnProbe.java"], check=True)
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
    old = run(26, args.baseline_jar, args.gdx)
    new = run(27, args.jar, args.gdx)
    pairs = []
    for a, b in zip(old, new):
        if a["scenario"] != b["scenario"]:
            raise AssertionError(f"Different campaigns: {a}, {b}")
        pairs.extend((a, b))
        print(f"{a['scenario']:12}", " ".join(
            f"{key}={a[key]} -> {b[key]}" for key in
            ("first", "attacks", "orders", "combatDays", "restart", "occupied", "kitLostA")))
    if args.output:
        with args.output.open("x", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=old[0].keys(), lineterminator="\n")
            writer.writeheader()
            writer.writerows(pairs)


if __name__ == "__main__":
    main()
