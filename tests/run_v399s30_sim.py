"""Replay wartime occupation, saved resistance, recapture and peace on s29 and s30 DEX exports."""
import subprocess
import sys

from run_v399s29_sim import ROOT, run_pair


def test_suite(work, gdx, args):
    def run(name, *options):
        script = ROOT / f"tests/test_v399s{name}.py"
        print(f"Running {script.name}", flush=True)
        subprocess.run([sys.executable, "-B", script, *options], check=True)

    old, new = work / "whole29.jar", work / "whole30.jar"
    run("30_build", "--baseline", args.baseline, "--smali", args.smali, "--dex", args.dex)
    run("30_occupation", "--baseline-jar", old, "--jar", new, "--gdx", gdx,
        "--output", work / "occupation.csv")
    for jar in (old, new):
        run("30_reclaim", "--jar", jar, "--gdx", gdx)
    run("28_scenario", "--jar", new, "--gdx", gdx, "--scenario", ROOT / "release/v399s28/kaissreich.zip")
    run("29_bubble", "--jar", new, "--gdx", gdx, "--output", work / "battle.txt")


if __name__ == "__main__":
    run_pair(29, 30, test_suite, ("occupation.csv", "battle.txt"), __doc__)
