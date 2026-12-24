"""Compare s23 and s24 DEX exports and run the s24 regression suite (JDK 17 on PATH)."""

import argparse
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

from run_v399s20_sim import PACKAGE, ROOT, SHA256, SRC, dependency
from run_v399s23_sim import COMPILER, CONTROLS, run_probes

REPORTS = ("OffensiveProbe23.txt", "PlayerOrderProbe23.txt",
           "BattleCampaignProbe23.csv", "OpeningCampaignProbe23.csv")


def convert(work, jars, args):
    tools = os.pathsep.join(path for name, path in jars.items() if name != "gdx")
    subprocess.run([*COMPILER, "-cp", tools, "-d", work, SRC / "Convert.java"], check=True)
    for version, dex in (("23", args.baseline_dex), ("24", args.dex)):
        print(f"Translating {dex}", flush=True)
        subprocess.run(["java", "-Xmx2G", "-cp", str(work) + os.pathsep + tools,
                        "Convert", dex, work / f"whole{version}.jar"], check=True)


def replay(work, gdx):
    # run_probes("23") expects *22 files in its working directory. Fill those
    # private reference slots from s23, using the original s20 player controls.
    libs = os.pathsep.join((str(work / "whole23.jar"), gdx))
    hosts = [SRC / (name + ".java") for name in ("player_host", *CONTROLS)]
    subprocess.run([*COMPILER, "-cp", libs, "-d", work, *hosts], check=True)
    for probe in CONTROLS:
        suffix = "csv" if probe.endswith("CampaignProbe") else "txt"
        with (work / f"{probe}22.{suffix}").open("xb") as stream:
            subprocess.run(["java", "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp",
                            str(work) + os.pathsep + libs, PACKAGE + probe, "20"],
                           stdout=stream, check=True)

    for version in ("23", "24"):
        print(f"Replaying s{version} with s23 assertions", flush=True)
        folder = work / version
        folder.mkdir()
        for reference in work.glob("*Probe22.*"):
            os.link(reference, folder / reference.name)
        run_probes(folder, work / f"whole{version}.jar", gdx, version="23")
        for report in REPORTS:
            result = folder / report
            if version == "24" and result.read_bytes() != (work / report).read_bytes():
                raise AssertionError(f"Replay changed: {report}")
            result.rename(work / report.replace("23.", version + "."))


def test_suite(work, gdx, args):
    trees = ["--baseline", args.baseline, "--smali", args.smali]
    exports = ["--baseline-jar", work / "whole23.jar", "--jar", work / "whole24.jar", "--gdx", gdx]

    def run(name, options):
        script = ROOT / f"tests/test_v399s24_{name}.py"
        print(f"Running {script.name}", flush=True)
        subprocess.run([sys.executable, "-B", script, *options], check=True)

    run("build", [*trees, "--dex", args.dex])
    for name in ("manpower", "cities", "strategy", "save", "cycles"):
        api = ["--api", args.api] if name == "manpower" and args.api else []
        run(name, [*exports, *trees, *api])
    run("assault", exports)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("deps", "output", "baseline", "smali"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--api", type=Path, help="Optional extra compile classpath for manpower")
    parser.add_argument("--baseline-dex", type=Path, default=ROOT / "release/v399s23/classes.dex")
    parser.add_argument("--dex", type=Path, default=ROOT / "release/v399s24/classes.dex")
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
    if output == deps or output in deps.parents or occupied:
        parser.error("Use an empty output directory separate from the dependency cache")
    for path in (args.baseline, args.smali):
        if not path.is_dir():
            parser.error(f"Missing smali directory: {path}")
    for path in (args.baseline_dex, args.dex, args.api):
        if path and not path.is_file():
            parser.error(f"Missing file: {path}")

    jars = {name: dependency(deps, name, args.download) for name in SHA256}
    output.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output) as temp:
        work = Path(temp)
        convert(work, jars, args)
        replay(work, jars["gdx"])
        test_suite(work, jars["gdx"], args)
        for version in ("23", "24"):
            for name in (f"whole{version}.jar", *REPORTS):
                result = work / name.replace("23.", version + ".")
                os.link(result, output / result.name)
    print(f"All checks passed. Results in {output}")


if __name__ == "__main__":
    main()
