"""Replay the same player plans on the whole s30 and s31 DEX exports."""
import argparse
import csv
import io
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE
from test_v399s27_campaign import replace_once
from test_v399s28_map import map_sources
from test_v399s29_regression import no_river, pairs


def sources(root):
    files = map_sources(root)
    host = files[0]
    no_river(host)
    src = host.read_text(encoding="utf-8")
    # Use production roster and relief handling. Add a third country at war
    # with the player to check the drawn target country is respected.
    start = src.index("class FrontRoster {")
    src = src[:start] + src[src.index("\n}", start) + 2:]
    for old, new in (
        ("MapProbe.hit();", "PlayerMomentumProbe.hit();"),
        ("class Save_Civ_GameData {", "class Save_Civ_GameData { List lBonuses = new ArrayList();"),
        ("new Civilization(), new Civilization()};",
         "new Civilization(), new Civilization(), new Civilization()};"),
        ("return CFG.game.getCiv(1) == this ? 1 : 2;",
         "return Arrays.asList(CFG.game.civs).indexOf(this);"),
    ):
        src = replace_once(src, old, new)
    host.write_text(src, encoding="utf-8")
    return [*files, HERE / "v399s20/BattleCampaignProbe.java", HERE / "v399s25/FrontWaveProbe.java",
            HERE / "v399s25/WaveCampaign.java", HERE / "v399s31/PlayerMomentumProbe.java"]


def run(version, jar, gdx):
    with TemporaryDirectory() as folder:
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        *sources(Path(folder))], check=True)
        out = subprocess.check_output([JAVA, "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8", "-cp",
                                       folder + os.pathsep + cp, PACKAGE + "PlayerMomentumProbe",
                                       str(version)], encoding="utf-8", timeout=120)
    return list(csv.DictReader(io.StringIO(out)))


def positions(row):
    return [int(unit.split("@")[1].split("/")[0]) for unit in row["arrival"].split("|")]


def verify(version, rows):
    current = version == 31
    cases = {}
    for row in rows:
        turns = cases.setdefault(row["scenario"], [])
        turn = len(turns) + 1
        if row["version"] != f"s{version}" or int(row["turn"]) != turn or int(row["settled"]) != 45 + turn:
            raise AssertionError(row)
        turns.append(row)

    def expect(name, actual, wanted):
        if actual != wanted:
            raise AssertionError(f"s{version} {name} expected {wanted}, got {actual}")

    column = [20, 30, 40, 40, 40, 40] if current else [20, 20, 30, 30, 40, 40]
    paths = {
        "column": column, "otherWar": column,
        "threshold": [10, 20] if current else [10, 10],
        "above": [20, 20, 20, 30] if current else [10] * 4,
        "manual": [20, 10],
    }
    for name in ("dry", "stop", "paused", "flank"):
        paths[name] = [20] * 3
    for name in ("guarded", "dmz", "pausedReserve", "lowGuarded", "lowNeighbor", "hidden", "shortKit"):
        paths[name] = [10] * 3
    for name, expected in paths.items():
        expect(name, [positions(r)[0] for r in cases[name]], expected)

    # Movement cost after upkeep. Successive hostile entries also incur the existing streak surcharge.
    cost = [float(r["maintained"].split("/")[1]) - float(r["arrival"].split("/")[1])
            for r in cases["column"] if r["orders"]]
    expect("column cost", cost, [4, 5, 6] if current else [4, 4, 4])
    if current:
        expect("above", cases["above"][0]["arrival"].split("/")[1], "8.001")
    expect("manual", cases["manual"][1]["orders"].split("@")[1], "20>10")
    expect("paired", [positions(r) for r in cases["paired"]], [[p, 10] for p in column[:3]])
    expect("pausedReserve", [positions(r) for r in cases["pausedReserve"]], [[10, 7]] * 3)
    expect("preview", [positions(r) for r in cases["preview"]],
           [[20, 10], [30, 10], [40, 10]] if current else [[10, 10], [20, 10], [20, 10]])
    expect("relief preparation", [int(r["readyProvince"]) for r in cases["relief"][:3]], [10, 10, 20])
    expect("relief", [positions(r) for r in cases["relief"][:3]], [[20, 10], [20, 20], [30, 20]])
    expect("relief T4", positions(cases["relief"][3]), [40 if current else 30, 20])
    expect("relief on completion", [positions(r) for r in cases["relief"][4:]],
           [[40, 20], [40, 20]] if current else [[40, 20], [40, 30]])
    # Enemy withdrawal settles in T5. Only the next pass should release the guard.
    expect("released", [positions(r) for r in cases["released"][4:]],
           [[40, 20], [40, 30], [40, 40], [40, 40]])
    expect("rearPause", [positions(r) for r in cases["rearPause"][4:]], [[40, 20]] * 4)
    expect("rearManual", positions(cases["rearManual"][4]), [40, 10])
    expect("spares", [sorted(positions(r)) for r in cases["spares"][4:]],
           [[20, 30, 40]] + [[20, 40, 40]] * 3 if current
           else [[20, 30, 40], [30, 40, 40], [40, 40, 40], [40, 40, 40]])
    timing = {
        "wide": (3, 3) if current else (4, 4),
        "wideGap": (4, 4) if current else (6, 6),
        "wideBattle": (5, 5) if current else (7, 9),
    }
    for name, expected in timing.items():
        turns = cases[name]
        expect(name + " rear", positions(turns[0])[-3:], [10, 11, 12])
        expect(name + " settled", turns[-1]["held"], "3")
        expect(name + " stopped", turns[-1]["orders"], "")
        goals = {"40", "41", "42"}
        expect(name + " front", set(turns[-1]["front"].split("|")), goals)
        captured = next(int(r["turn"]) for r in turns if goals <= set(r["owned"].split("|")))
        held = next(int(r["turn"]) for r in turns if r["held"] == "3")
        expect(name, (captured, held), expected)
        if any(r["held"] != "3" for r in turns[held - 1:]):
            raise AssertionError(f"{name} left a gap after taking the whole front")
        print(f"s{version} {name} all objectives captured T{captured}, staffed T{held}")
    if current:
        expect("wide reserves", [positions(r)[-3:] for r in cases["wide"][:4]],
               [[10, 11, 12], [20, 21, 22], [30, 31, 32], [40, 41, 42]])
        expect("wideGap T2", positions(cases["wideGap"][1]), [30, 20, 21, 22])
    battle = cases["wideBattle"]
    expect("wideBattle", [int(r["combatDays"]) for r in battle], [3, 3, 3] + [0] * 9)
    expect("center taken", next(int(r["turn"]) for r in battle if "21" in r["owned"].split("|")),
           3 if current else 5)
    if current:
        expect("center after battle", [positions(r)[1] for r in battle[2:5]], [21, 31, 41])
    print(f"s{version} {len(cases)} scenarios, {len(rows)} turns, column {column}, costs {cost}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    baseline = run(30, args.baseline_jar, args.gdx)
    candidate = run(31, args.jar, args.gdx)
    verify(30, baseline)
    verify(31, candidate)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    pairs(baseline, candidate, args.output, ("scenario", "turn"))


if __name__ == "__main__":
    main()
