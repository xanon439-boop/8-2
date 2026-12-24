"""Compare ordinary AI paths and settlement on two whole DEX exports."""
import argparse
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s28_map import HERE, JAVA, JAVAC, PACKAGE, map_sources
from test_v399s29_regression import fixture, no_river


def run(version, jar, gdx, random_graphs=False):
    with TemporaryDirectory() as folder:
        root = Path(folder)
        files = map_sources(root)
        no_river(files[0])
        fixture(root, files[0], [
            ("class Save_Civ_GameData {", "class Save_Civ_GameData { List lBonuses = new ArrayList();"),
            ("static double fieldCapacity(int civ) { return 100000; }",
             "static double limit = 100000; static double fieldCapacity(int civ) { return limit; }")])
        # Expose just the shared setup and turn harness in a temporary copy.
        edits = [("private static " + method, "static " + method) for method in (
            "boolean candidate;", "void path(", "void setup(", "void reset(",
            "Division unit(", "void play(")]
        edits.append(("candidate ? 28 : 27, name,", f"{version}, name,"))
        # Match production upkeep before settlement, including army tick and allocation.
        edits.extend([
            ("List<Integer> before = CFG.game.getCiv(1).territory();",
             """if (name.equals("weaken")) ExploitationProbe.weaken(t);
            List<Integer> before = CFG.game.getCiv(1).territory();"""),
            ("hits.clear();", """if (name.startsWith("fuel")) {
                double pending = DivisionAi.pendingFuel(1);
                assert pending >= 0 && pending <= FuelLogistics.limit + 1e-7 : name + " " + pending;
                assert Math.abs(DivisionAi.budget(1)) < 1e-7 : name;
            }
            hits.clear();"""),
            ("            ++Game_Calendar.TURN_ID;", """            ++Game_Calendar.TURN_ID;
            for (int c = 1; c <= 2; c++) DivisionRuntime.maintainCountry(c);
            assert a.orders.equals(orders) : name;"""),
            ("DivisionCombat.advance();\n            assert Daily398t.current.get() == null;",
             """DivisionCombat.advance();
            assert a.orders.isEmpty() : name;
            assert Daily398t.current.get() == null;"""),
            ("""            for (int c = 1; c <= 2; c++) {
                State s = DivisionRuntime.state(c);
                Land397l.maintain(c, s);
                DivisionModel.replenish(s, new DivisionRuntime.World(c));
            }""", "")])
        files[-1] = fixture(root, files[-1], edits)
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                        "-d", folder, *files, HERE / "v399s31/ExploitationProbe.java"], check=True)
        output = subprocess.check_output([JAVA, "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8",
                                          "-cp", folder + os.pathsep + cp, PACKAGE + "ExploitationProbe",
                                          *(["random"] if random_graphs else [])],
                                         timeout=120, encoding="utf-8")
    return list(csv.DictReader(io.StringIO(output)))


def verify(version, rows):
    current = version == 31
    corridor = [21, 31, 32, 33, 34, 35]
    detour = [20, 0, 21, 31, 32, 33]
    fork = corridor if current else detour
    reserve = [21, "20|31", 32, 33, 34, 35]
    tired = [20, 21, 22, 23] if current else [20, 0, 21, 22]
    # New captures per settled turn. Zero denotes no capture.
    expected = {
        "fork": fork, "forkRev": corridor,
        "reserve": reserve if current else [20, 21, 31, 32, 33, 34],
        "reserveRev": reserve, "tired": tired, "tiredRev": tired,
        "triangle": corridor[:3] if current else [20, 22, 23],
        "screen": corridor[:3] if current else [20, 0, 0],
        "shared": ["20|21", 31], "dmz": [20, 0], "flank": [0, 0],
        "inflight": ["20|21"], "gate": [0, fork[0]], "relief": [20, 0],
        "oneExit": [20, 0, 0, 0, 0, 0], "twoGaps": [0], "rearFort": [0],
        "tired4": [20] + [0] * 11,
        "outmatched": [20] + [0] * 11, "weaken": [20] + [0] * 11,
        "parallel": ["20|21", "22|30", "23|31", "24|32"],
        "fuel0": [0], "fuel1": fork[:1], "fuel2": ["20|21"],
    }
    for count in range(1, 4):
        expected[f"tri{count}"] = ["20|21|27", "22|28|30", "23|29|31", "24|32|36", "25|33|37"]
    turns = {}
    for name, captures in expected.items():
        gained = 0
        for t, target in enumerate(captures, 1):
            targets = str(target or "")
            gained += len(targets.split("|")) if targets else 0
            turns[name, t] = (f"s{version}", 45 + t, targets, gained, 0)

    for row in rows:
        name, t = row["scenario"], int(row["turn"])
        target = turns.pop((name, t), None)
        observed = (row["version"], int(row["settled"]), row["openTargets"],
                    int(row["gained"]), int(row["assault"]))
        if observed != target:
            raise AssertionError((target, row))

        # Check the individual divisions after settlement, including friendly moves.
        end = {int(item.split("@")[0]): int(item.split("@")[1].split("/")[0])
               for item in row["end"].split("|")}
        org = {int(item.split("@")[0]): float(item.split("/")[1])
               for item in row["end"].split("|")}
        positions = {}
        if name.startswith("fork"):
            positions[1] = (corridor if current or name.endswith("Rev")
                            else [20, 10, 21, 31, 32, 33])[t - 1]
        elif name.startswith("reserve"):
            if current or name.endswith("Rev"):
                positions = {1: corridor[t - 1], 2: [10, 20, 10, 21, 31, 32][t - 1]}
            else:
                positions = {1: [20, 10, 21, 31, 32, 33][t - 1], 2: [10, 21, 31, 32, 33, 34][t - 1]}
        elif name == "tired4":
            # After withdrawing, moving immediately costs 4 of the remaining
            # 21 organization. Wait for recovery, then send both and hold.
            if current:
                positions = {1: 10 if t in (2, 3) else 20, 2: 10 if t < 4 else 20}
                expected_org = [25, 21, 26, 22][t - 1] if t <= 4 else min(60, 22 + 5 * (t - 4))
                transfers = {1: 1, 2: 1, 4: 2}.get(t, 0)
            else:
                positions = {1: 20 if t in (1, 3, 5, 6, 9, 10) else 10,
                             2: 20 if t in (6, 7, 10, 11) else 10}
                expected_org = [25, 21, 17, 13, 9, 14, 10, 15, 11, 16, 12, 17][t - 1]
                transfers = 1
            if org[1] != expected_org or int(row["transfer"]) != transfers or row["marches"]:
                raise AssertionError(row)
        elif name in ("tired", "tiredRev"):
            fresh = 1 if name.endswith("Rev") else 2
            positions[fresh] = 19 + t if current else [10, 20, 21, 22][t - 1]
            positions[3 - fresh] = ([10, 20, 21, 21] if current else [20, 20, 20, 21])[t - 1]
            # Upkeep precedes movement. At 10/60 the recovering follower must stop.
            if org[3 - fresh] != ([18, 14, 10, 15] if current else [9, 9, 14, 10])[t - 1]:
                raise AssertionError(row)
        elif name == "relief":
            positions = {2: 11, 3: 12}
        elif name == "shared":
            positions = {1: 20 if t == 1 else 10, 2: 21 if t == 1 else 31}
        elif name == "inflight":
            positions = {1: 20, 2: 21, 3: 10}
        elif name == "gate":
            positions = {1: 10 if t == 1 else fork[0]}
            if org[1] != (17 if t == 1 else 13):
                raise AssertionError(row)
        elif name in ("tri1", "tri2", "tri3"):
            positions[4] = ([10, 20, 30, 31, 32] if current else [10, 20, 10, 21, 22])[t - 1]
            if name != "tri1":
                positions[5] = [40, 10, 21, 22, 23][t - 1]
            if name == "tri3":
                positions[6] = [40, 10, 27, 28, 29][t - 1]
            if t == 3 and row["marches"] != ("" if current else "4>22"):
                raise AssertionError(row)
            if org[4] != 60 - 4 * t:
                raise AssertionError(row)
        if name == "oneExit":
            cells = [10, 20] if t % 2 else [10, 10]
            if current and t >= 3:
                cells = [20, 20]
        elif name in ("outmatched", "weaken"):
            # s30 keeps sending a lone division. s31 rests until both can hold.
            cells = [10, 20] if t % 2 else [10, 10]
            transfers = 1
            expected_org = 60 - 4 * t
            if current and t >= 3:
                holding = name == "weaken" and t >= 6
                cells = [20, 20] if holding else [10, 10]
                transfers = 2 if holding and t == 6 else 0
                expected_org = 56 if transfers else (57 if t == 3 else 60)
            if org[1] != expected_org or int(row["transfer"]) != transfers or row["marches"]:
                raise AssertionError(row)
        elif name == "parallel":
            # Preserve the two independent advances. A distant assignment to 22
            # used to pull the rear guard away from 30, back through province 10.
            cells = [[10, 20, 21, 40], [10, 20, 22, 30],
                     [21, 23, 30, 31] if current else [10, 21, 23, 31],
                     [22, 24, 31, 32] if current else [21, 22, 24, 32]][t - 1]
            if not current and t == 3 and row["marches"] != "3>22":
                raise AssertionError(row)
        elif name == "twoGaps":
            cells = [10, 11]
        elif name == "rearFort":
            cells = [10, 40]
        else:
            cells = None
        if cells is not None and sorted(end.values()) != cells:
            raise AssertionError((cells, row))
        if any(end.get(unit) != cell for unit, cell in positions.items()):
            raise AssertionError((positions, row))
    if turns:
        raise AssertionError(f"Missing turns {turns.keys()}")


def graph_results(version, jar, gdx):
    rows = run(version, jar, gdx, random_graphs=True)
    if len(rows) != 800:
        raise AssertionError(f"s{version} returned {len(rows)} random map turns")
    results = {}
    for i, row in enumerate(rows):
        graph, offset = divmod(i, 8)
        name = f"graph{graph}"
        if (row["version"] != f"s{version}" or row["scenario"] != name
                or int(row["turn"]) != offset + 1 or int(row["settled"]) != offset + 46):
            raise AssertionError(row)
        if offset == 0:
            start = row["start"]
        if offset == 7:
            owned = len(row["owned"].split("|"))
            if owned != 2 + int(row["gained"]) or not 2 <= owned <= 22:
                raise AssertionError(row)
            results[name] = (start, owned)
    return results


def compare_graphs(args):
    before = graph_results(30, args.baseline_jar, args.gdx)
    after = graph_results(31, args.jar, args.gdx)
    pairs = []
    for name, (start, old) in before.items():
        other_start, new = after[name]
        if start != other_start:
            raise AssertionError((name, start, other_start))
        pairs.append((name, len(start.split("|")), old, new, new - old, old - 2, new - 2))
    args.random_output.parent.mkdir(parents=True, exist_ok=True)
    with args.random_output.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(("scenario", "divisions", "s30_owned", "s31_owned", "delta",
                         "s30_gained", "s31_gained"))
        writer.writerows(pairs)
    print(f"Verified 100 random maps x 8 turns per version, seed 311239, "
          f"total capture delta {sum(pair[4] for pair in pairs):+d}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--random-output", type=Path,
                        help="Also compare 100 seeded maps after eight turns and write a CSV")
    args = parser.parse_args()
    if args.random_output and args.random_output.resolve() == args.output.resolve():
        parser.error("--random-output and --output must differ")
    data = []
    for version, jar in ((30, args.baseline_jar), (31, args.jar)):
        rows = run(version, jar, args.gdx)
        verify(version, rows)
        data.extend(rows)
        print(f"s{version} verified {len(rows)} settled turns across {len(set(r['scenario'] for r in rows))} maps")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=list(data[0]), lineterminator="\n")
        writer.writeheader()
        writer.writerows(data)
    if args.random_output:
        compare_graphs(args)


if __name__ == "__main__":
    main()
