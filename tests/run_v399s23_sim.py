"""Compare AI openings and replay unchanged player controls from s22 and s23 DEX (JDK 17)."""

import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from run_v399s20_sim import PACKAGE, ROOT, SHA256, SRC, dependency

HERE = ROOT / "tests/v399s23"
CONTROLS = ("PlayerOrderProbe", "BattleCampaignProbe")
COMPILER = ["javac", "--release", "8", "-encoding", "UTF-8"]


def run_probes(work, whole, gdx, version):
    libs = os.pathsep.join((str(whole), gdx))
    for host, probes in (("ai_host", ("OffensiveProbe",)),
                         ("player_host", (*CONTROLS, "OpeningCampaignProbe"))):
        classes = work / (host + version)
        classes.mkdir()
        sources = [SRC / (host + ".java")]
        sources.extend((SRC if probe in CONTROLS else HERE) / (probe + ".java") for probe in probes)
        subprocess.run([*COMPILER, "-cp", libs, "-d", classes, *sources], check=True)
        for probe in probes:
            # Both player controls use the original s20 assertions and report label.
            argument = "20" if probe in CONTROLS else version
            suffix = "csv" if probe.endswith("CampaignProbe") else "txt"
            result = work / f"{probe}{version}.{suffix}"
            print(f"Running {probe} v399s{version}", flush=True)
            with result.open("wb") as stream:
                subprocess.run(["java", "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp",
                                str(classes) + os.pathsep + libs, PACKAGE + probe, argument],
                               check=True, stdout=stream)
            if probe in CONTROLS and version == "23":
                baseline = work / f"{probe}22.{suffix}"
                if baseline.read_bytes() != result.read_bytes():
                    raise AssertionError(f"Player control changed: {probe}")


def simulate(work, jars, versions):
    tools = os.pathsep.join(path for name, path in jars.items() if name != "gdx")
    subprocess.run([*COMPILER, "-cp", tools, "-d", work, SRC / "Convert.java"], check=True)
    for version, dex in versions:
        print(f"Translating {dex}", flush=True)
        whole = work / f"whole{version}.jar"
        subprocess.run(["java", "-Xmx2G", "-cp", str(work) + os.pathsep + tools,
                        "Convert", dex, whole], check=True)
        run_probes(work, whole, jars["gdx"], version)


def publish(work, output):
    # Keep previous results until both full runs and the byte comparisons succeed.
    previous = work / "previous"
    previous.mkdir()
    installed = []
    saved = []
    try:
        for result in sorted(work.iterdir()):
            if result.suffix not in (".jar", ".txt", ".csv"):
                continue
            target = output / result.name
            if target.is_symlink() or (target.exists() and not target.is_file()):
                raise ValueError(f"Expected regular file at {target}")
            if target.exists():
                saved.append(target.replace(previous / result.name))
            installed.append(result.replace(target))
    except BaseException:
        for target in installed:
            target.unlink()
        for backup in saved:
            backup.replace(output / backup.name)
        raise


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--deps", type=Path, required=True, help="Pinned JAR cache outside repo")
    parser.add_argument("--output", type=Path, required=True, help="Results outside repo")
    parser.add_argument("--dex", type=Path, default=ROOT / "release/v399s23/classes.dex")
    parser.add_argument("--download", action="store_true", help="Fetch missing dependencies")
    args = parser.parse_args()
    output, deps = args.output.resolve(), args.deps.resolve()
    for path in (output, deps):
        if path == ROOT or ROOT in path.parents or os.pathsep in str(path):
            parser.error(f"Use an external directory without '{os.pathsep}' in its path: {path}")
    versions = (("22", ROOT / "release/v399s22/classes.dex"), ("23", args.dex.resolve()))
    for _, dex in versions:
        if not dex.is_file():
            parser.error(f"Missing DEX: {dex}")
    jars = {name: dependency(deps, name, args.download) for name in SHA256}
    output.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output) as temp:
        work = Path(temp)
        simulate(work, jars, versions)
        publish(work, output)


if __name__ == "__main__":
    main()
