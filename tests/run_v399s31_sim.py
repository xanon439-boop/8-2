"""Replay s30 and s31 battles, movement, plan execution, line coverage and control changes."""
import csv
import subprocess
import sys

from run_v399s29_sim import ROOT, run_pair
from test_v399s29_regression import check_frontline


def single_front(old, new, gdx, work):
    # Preserve the fixed 84-match s26 benchmark on both builds. In particular,
    # compare first contact and remaining gear, independently of occupation.
    check_frontline(old, new, gdx, work)
    path = work / "frontline.csv"
    header, data = path.read_text(encoding="utf-8").split("\n", 1)
    labels = header.replace("s28_", "s30_").replace("s29_", "s31_")
    path.write_bytes((labels + "\n" + data).encode())
    captured = extra = 0
    with path.open(encoding="utf-8", newline="") as stream:
        for row in csv.DictReader(stream):
            if any(row["s30_" + key] != row["s31_" + key] for key in ("first", "gearA", "gearD")):
                raise AssertionError(row)
            a, b = int(row["s30_took"]), int(row["s31_took"])
            if a:
                if b <= 0 or a - b != 2:
                    raise AssertionError(row)
                captured += 1
            elif b:
                if b != 20:
                    raise AssertionError(row)
                extra += 1
    if (captured, extra) != (72, 1):
        raise AssertionError((captured, extra))



def test_suite(work, gdx, args):
    def run(name, *options):
        script = ROOT / f"tests/test_v399s{name}.py"
        print(f"Running {script.name}", flush=True)
        subprocess.run([sys.executable, "-B", script, *options], check=True)

    old, new = work / "whole30.jar", work / "whole31.jar"
    run("31_build", "--baseline", args.baseline, "--smali", args.smali, "--dex", args.dex)
    for test in ("retreat", "player", "ai"):
        extra = ["--random-output", work / "routes.csv"] if test == "ai" else []
        run("31_" + test, "--baseline-jar", old, "--jar", new, "--gdx", gdx,
            "--output", work / (test + ".csv"), *extra)
    run("31_regression", "--baseline-jar", old, "--jar", new, "--gdx", gdx, "--output", work)
    single_front(old, new, gdx, work)
    for jar in (old, new):
        run("30_reclaim", "--jar", jar, "--gdx", gdx)
    run("28_scenario", "--jar", new, "--gdx", gdx, "--scenario", ROOT / "release/v399s28/kaissreich.zip")
    run("29_bubble", "--jar", new, "--gdx", gdx, "--output", work / "battle.txt")


if __name__ == "__main__":
    run_pair(30, 31, test_suite, ("retreat.csv", "player.csv", "ai.csv", "battle.txt",
                                 "frontline.csv", "campaigns.csv", "map.csv", "trend.csv", "routes.csv"), __doc__)
