"""Compare line coverage before and after settlement on the whole s28 and s29 exports."""

import argparse
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s28_map import HERE, JAVA, JAVAC, PACKAGE, map_sources, replace_once


def run(version, jar, gdx):
    with TemporaryDirectory(prefix="fill29-") as folder:
        sources = map_sources(Path(folder))
        host = sources[0]
        # Army333.turn catches linkage failures. Supply the missing map services
        # and assert the capital/port values in the probe so the garrison pass runs.
        fixture = host.read_text(encoding="utf-8")
        for marker, replacement in (
            ("MapProbe.hit();", "FillProbe.hit();"),
            ("class Save_Civ_GameData {", "class Save_Civ_GameData { long mpCommitted;"),
            ("class TurnTiming {", "class TurnTiming { static void peaceStats(long[] stats) {}"),
            ("class Province {", """class Province {
    int getEconomy() { return 100; }
    Province_Population getPopulationData() { return null; }
    Province_Core getCore() { return null; }"""),
            ("static double lostVPFraction(int civ) { return 0.5; }", """static double lostVP;
    static double lostVPFraction(int civ) { return lostVP; }"""),
            ("class RiverCombat397j {", """class RiverCombat397j {
    static double attackMultiplier(DivisionModel.Division d, int target) { return 1; }"""),
            ("class CFG {", """class ResourceYield {
    static Map<Integer, int[]> perTurn(Game game) { return Collections.emptyMap(); }
}
class CFG {"""),
        ):
            fixture = replace_once(fixture, marker, replacement)
        host.write_text(fixture, encoding="utf-8")
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        *sources, HERE / "v399s29/FillProbe.java"], check=True)
        output = subprocess.check_output([JAVA, "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8",
                                          "-cp", folder + os.pathsep + cp, PACKAGE + "FillProbe",
                                          str(version)], timeout=120, encoding="utf-8")
    return list(csv.DictReader(io.StringIO(output)))


def verify(version, rows):
    # Compare settled headcounts on the two sectors, hub and rear respectively.
    # The same initial maps and roster are used in each JVM.
    old = version == 28
    remaining = {(row["scenario"], int(row["turn"])): row for row in rows}
    if len(remaining) != len(rows):
        raise AssertionError("Duplicate scenario and turn")

    def check(name, counts, turn=1, marches="", days=0, routes=None):
        row = remaining.pop((name, turn))
        got = tuple(int(row[key]) for key in ("left", "right", "hub", "rear"))
        if (row["version"] != f"s{version}" or got != counts or row["marches"] != marches
                or int(row["combatDays"]) != days or (routes is not None and row["routes"] != routes)):
            raise AssertionError(f"s{version} {name} turn {turn} expected {counts}, "
                                 f"marches={marches} days={days} routes={routes}, got {row}")

    left = (1, 0, 0, 0)
    hold = (0, 0, 1, 0)
    both = (1, 1, 0, 0)
    left_hub = (1, 0, 1, 0)
    for site in ("plain", "capital", "port", "fort"):
        garrison = old and site in ("capital", "port")
        protected = old and site != "plain"
        check(site, hold if protected else left)
        check("last-" + site, hold if garrison else left)
        check("depth-" + site, left_hub if protected else both)
        check("extra-" + site, (2, 1, 0, 0) if site == "plain" else (1, 1, 1, 0))
        cross = "cross-" + site
        check(cross, (0, 0, 1, 1) if garrison else (0, 0, 2, 0),
              marches="" if garrison else "1>10|2>11")
        if garrison:
            check(cross, (0, 0, 2, 0), 2)
            check(cross, left_hub, 3)
        else:
            result = (0, 1, 1, 0) if protected else both
            check(cross, result, 2)
            check(cross, result, 3, routes="")

    check("fallback-last", (0, 3, 1, 0) if old else (1, 3, 0, 0),
          routes="1@10>40" if old else "")
    check("fallback-fill", (1, 0, 1, 2) if old else (1, 1, 0, 2),
          routes="" if old else "2@40>11")
    check("split-threat", left_hub if old else both, routes="" if old else "2@40>11")
    for name in ("org-11.999", "org-12.0", "volunteer", "retreat", "exercise"):
        check(name, hold, routes="")
    check("org-12.001", hold if old else left)
    check("inbound", (0, 0, 2, 0) if old else left_hub)
    check("booked", left_hub if old else both)
    # s28 sends a single motorized unit directly over 40, then holds the
    # other at the capital. Both must arrive in the same turn in s29.
    for name, prior in (("motorized", (1, 0, 0, 1)), ("motor-hub", left_hub)):
        check(name, prior if old else both)
        check(name, prior if old else both, 2, routes="")
    check("peace", left, routes="1@40>10")
    check("manual", left_hub, routes="1@40>10")
    check("plan", hold, routes="2@10>20")
    for t in (1, 2):
        check("combat", (6, 0, 1, 0) if old else (6, 1, 0, 0), t, days=3)
    if remaining:
        raise AssertionError(f"Unexpected turns {remaining.keys()}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--output", type=Path, help="New CSV for paired turns")
    args = parser.parse_args()
    baseline = run(28, args.baseline_jar, args.gdx)
    verify(28, baseline)
    candidate = run(29, args.jar, args.gdx)
    verify(29, candidate)
    pairs = []
    for old, new in zip(baseline, candidate):
        for k in ("scenario", "turn"):
            if old[k] != new[k]:
                raise AssertionError(f"Mismatched maps {old} and {new}")
        if old["turn"] == "1" and old["start"] != new["start"]:
            raise AssertionError(f"Different forces {old} and {new}")
        if old["scenario"] in {"peace", "manual", "plan"}:
            if any(old[k] != new[k] for k in old if k != "version"):
                raise AssertionError(f"Changed player or peace behavior {old} and {new}")
        pairs.extend((old, new))
        print(f"{old['scenario']:15} turn {old['turn']}  "
              f"({old['left']}, {old['right']}) -> ({new['left']}, {new['right']})")
    if args.output:
        with args.output.open("x", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=baseline[0].keys(), lineterminator="\n")
            writer.writeheader()
            writer.writerows(pairs)


if __name__ == "__main__":
    main()
