"""Compare s28 and s29 DEX exports and run the s29 regression suite (JDK 17 on PATH)."""

import argparse
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

from run_v399s20_sim import ROOT, SHA256, SRC, dependency
from run_v399s23_sim import COMPILER


def convert(work, jars, args, old=28, new=29):
    tools = os.pathsep.join(path for name, path in jars.items() if name != "gdx")
    subprocess.run([*COMPILER, "-cp", tools, "-d", work, SRC / "Convert.java"], check=True)
    for version, dex in ((old, args.baseline_dex), (new, args.dex)):
        print(f"Translating {dex}", flush=True)
        subprocess.run(["java", "-Xmx2G", "-cp", str(work) + os.pathsep + tools,
                        "Convert", dex, work / f"whole{version}.jar"], check=True)


def test_suite(work, gdx, args):
    trees = ["--baseline", args.baseline, "--smali", args.smali]
    current = ["--jar", work / "whole29.jar", "--gdx", gdx]
    exports = ["--baseline-jar", work / "whole28.jar", *current]

    def run(name, options):
        script = ROOT / f"tests/test_v399s{name}.py"
        print(f"Running {script.name}", flush=True)
        subprocess.run([sys.executable, "-B", script, *options], check=True)

    run("29_build", [*trees, "--dex", args.dex])
    run("28_scenario", [*current, "--scenario", ROOT / "release/v399s28/kaissreich.zip"])
    run("29_rest", exports)
    run("29_fill", [*exports, "--output", work / "fill.csv"])
    run("29_bubble", [*current, "--output", work / "battle.txt"])
    # The real touch router needs a different menu host from the paint tests.
    classes = work / "hold"
    classes.mkdir()
    cp = os.pathsep.join(map(str, (work / "whole29.jar", gdx)))
    subprocess.run([*COMPILER, "-cp", cp, "-d", classes, ROOT / "tests/v399s29/HoldProbe.java"], check=True)
    subprocess.run(["java", "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8", "-cp",
                    str(classes) + os.pathsep + cp, "age.of.civilizations2.jakowski.lukasz.HoldProbe"],
                   check=True, timeout=60)
    run("29_regression", [*exports, "--output", work])


def run_pair(old, new, suite, outputs, description):
    parser = argparse.ArgumentParser(description=description)
    for option in ("deps", "output", "baseline", "smali"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--baseline-dex", type=Path, default=ROOT / f"release/v399s{old}/classes.dex")
    parser.add_argument("--dex", type=Path, default=ROOT / f"release/v399s{new}/classes.dex")
    parser.add_argument("--download", action="store_true", help="Fetch missing pinned JARs")
    args = parser.parse_args()
    for path in (args.output, args.deps):
        if any(p.is_symlink() for p in (path, *path.parents)):
            parser.error(f"Symlinks are not allowed: {path}")
        directory = path.resolve()
        if directory == ROOT or ROOT in directory.parents or os.pathsep in str(directory):
            parser.error(f"Use an external directory without '{os.pathsep}': {directory}")
    output, deps = args.output.resolve(), args.deps.resolve()
    occupied = output.exists() and (not output.is_dir() or any(output.iterdir()))
    if output == deps or output in deps.parents or deps in output.parents or occupied:
        parser.error("Use an empty output directory separate from the dependency cache")
    for path in (args.baseline, args.smali):
        if not path.is_dir():
            parser.error(f"Missing smali directory: {path}")
    for path in (args.baseline_dex, args.dex):
        if not path.is_file():
            parser.error(f"Missing file: {path}")

    jars = {name: dependency(deps, name, args.download) for name in SHA256}
    output.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output) as temp:
        work = Path(temp)
        convert(work, jars, args, old, new)
        suite(work, jars["gdx"], args)
        for name in (f"whole{old}.jar", f"whole{new}.jar", *outputs):
            os.link(work / name, output / name)
    print(f"All checks passed. Exports and results in {output}")


def main():
    run_pair(28, 29, test_suite, ("campaigns.csv", "map.csv", "fill.csv", "frontline.csv",
                                  "trend.csv", "battle.txt"), __doc__)


if __name__ == "__main__":
    main()
