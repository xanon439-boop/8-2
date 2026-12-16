"""Compare s24 and s25 DEX exports and run the s25 regression suite (JDK 17 on PATH)."""

import argparse
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

from run_v399s20_sim import ROOT, SHA256, SRC, dependency
from run_v399s23_sim import COMPILER


def convert(work, jars, args):
    tools = os.pathsep.join(path for name, path in jars.items() if name != "gdx")
    subprocess.run([*COMPILER, "-cp", tools, "-d", work, SRC / "Convert.java"], check=True)
    for version, dex in (("24", args.baseline_dex), ("25", args.dex)):
        print(f"Translating {dex}", flush=True)
        subprocess.run(["java", "-Xmx2G", "-cp", str(work) + os.pathsep + tools,
                        "Convert", dex, work / f"whole{version}.jar"], check=True)


def test_suite(work, gdx, args):
    trees = ["--baseline", args.baseline, "--smali", args.smali]
    exports = ["--baseline-jar", work / "whole24.jar", "--jar", work / "whole25.jar", "--gdx", gdx]

    def run(name, options):
        script = ROOT / f"tests/test_v399s25_{name}.py"
        print(f"Running {script.name}", flush=True)
        subprocess.run([sys.executable, "-B", script, *options], check=True)

    run("build", [*trees, "--dex", args.dex])
    for name in ("ai", "wave", "recovery"):
        run(name, exports)
    run("tap", [*exports, *trees])
    run("commandbar", [*exports, *trees, "--output", work / "preview"])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("deps", "output", "baseline", "smali"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--baseline-dex", type=Path, default=ROOT / "release/v399s24/classes.dex")
    parser.add_argument("--dex", type=Path, default=ROOT / "release/v399s25/classes.dex")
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
        convert(work, jars, args)
        test_suite(work, jars["gdx"], args)
        for name in ("whole24.jar", "whole25.jar"):
            os.link(work / name, output / name)
        (work / "preview").rename(output / "preview")
    print(f"All checks passed. JARs in {output}, previews in {output / 'preview'}")


if __name__ == "__main__":
    main()
