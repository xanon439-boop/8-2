"""Compare aiCore and prepareAttack in 60 single-target land scenarios per DEX."""

import argparse
from collections import Counter
import csv
import io
from itertools import product
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

import test_v399s26_ai as old

PROBE = Path(__file__).resolve().parent / "v399s27/CoreProbe.java"
MODES = ("front", "core")


def sources(root):
    host = old.assault.map_host(root)
    # Keep the DEX river helper. The map itself has no rivers or sea routes.
    old.previous.fixture(root, host, [
        ("class Save_Civ_GameData {", "class Save_Civ_GameData {\n    Research$State researchProjects;"),
        ("class WarDiplomacyRules {", """class WarDiplomacyRules {
    static Set<Integer> claimThreatsOn(int c) { return Collections.emptySet(); }"""),
        ("class ArmyTransit {", """class ArmyTransit {
    static boolean war(int a, int b) { return CFG.game.getCivsAtWar(a, b); }
    static void reinforce(int c, BattlePlans.Plan p, DivisionModel.State s) {}"""),
        ("""class RiverCombat397j {
    static double forceMultiplier(DivisionModel.Division d, int p, boolean attack) { return 1; }
    static double defenseMultiplierForAttackers(List<?> forces, int p) { return 1; }
}
""", ""),
        ("class CatalogFilesAuthority {", "class CatalogFilesAuthority {\n    static void generals() {}"),
    ])
    # Type references needed for JVM verification only. No Android UI is run.
    files = [host, *old.sources(root, 26), PROBE]
    for name, source in {
        "Activity": "package android.app; public class Activity extends android.content.Context {}",
        "AlertDialog": """package android.app; public class AlertDialog implements android.content.DialogInterface {
    public static class Builder {}
}""",
        "Context": "package android.content; public class Context {}",
        "DialogInterface": "package android.content; public interface DialogInterface { interface OnClickListener {} }",
        "View": "package android.view; public class View {}",
    }.items():
        path = root / (name + ".java")
        path.write_text(source, encoding="utf-8")
        files.append(path)
    return files


def run(jar, gdx):
    jdk = old.assault
    with TemporaryDirectory() as folder:
        root = Path(folder)
        subprocess.run([jdk.JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", jdk.classpath(jar, gdx),
                        "-d", root, *sources(root)], check=True)
        probe = jdk.PROBE.rpartition(".")[0] + ".CoreProbe"
        output = subprocess.check_output([jdk.JAVA, "-ea", "-Xverify:all", "-cp", jdk.classpath(root, jar, gdx),
                                          probe], encoding="utf-8", timeout=120)
    decisions = {}
    for row in csv.DictReader(io.StringIO(output)):
        left, right, defense, offense, moved = (int(row[k]) for k in
                                                ("left", "right", "defense", "offense", "redeploy"))
        key = left, right, defense, row["mode"]
        if key in decisions or min(offense, moved) < 0 or offense + moved > left + right:
            raise AssertionError(f"Invalid orders for {jar}: {row}")
        decisions[key] = offense, moved
    expected = set(product((1, 2, 3, 6, 9), (0, 1, 3), (1, 2, 4, 8), MODES))
    if decisions.keys() != expected:
        raise AssertionError(f"Unexpected scenarios for {jar}: {expected ^ decisions.keys()}")
    return decisions


def verify(version, decisions):
    for mode in MODES:
        opened, total = Counter(), Counter()
        for (left, right, defense, entry), (offense, _) in decisions.items():
            if entry != mode:
                continue
            units = left + right
            group = ("outnumbered" if units < defense else "equal" if units == defense
                     else "doubleOrMore" if units >= 2 * defense else "advantage")
            total[group] += 1
            opened[group] += offense > 0
            if (version == 26 or group == "doubleOrMore") and offense == 0:
                raise AssertionError(f"s{version} {mode} failed to attack: {left}+{right} vs {defense}")
            if version == 27 and group == "outnumbered" and offense:
                raise AssertionError(f"s27 {mode} sent {offense} divisions: {left}+{right} vs {defense}")
        print(f"s{version} {mode} attacked " + ", ".join(f"{k} {opened[k]}/{total[k]}" for k in total))
    if version == 27:
        # A standalone assault pass must not stand in for the full AI turn.
        front = decisions[9, 3, 8, "front"]
        offense, moved = decisions[9, 3, 8, "core"]
        if front != (0, 0) or offense <= 0 or moved <= 0:
            raise AssertionError(f"Expected aiCore to redeploy and open a new attack in 9+3 vs 8, "
                                 f"got front={front}, core={(offense, moved)}")
    for (left, right, defense, mode), (offense, moved) in decisions.items():
        if mode == "core":
            front, shift = decisions[left, right, defense, "front"]
            if bool(front) != bool(offense):
                print(f"s{version} {left}+{right} vs {defense} attacked/redeployed "
                      f"front {front}/{shift}, core {offense}/{moved}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    args = parser.parse_args()
    verify(26, run(args.baseline_jar, args.gdx))
    verify(27, run(args.jar, args.gdx))
