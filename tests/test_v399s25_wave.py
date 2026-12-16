"""Exercise drawn player fronts on independent s24 and s25 dex2jar exports."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
JDK = Path(os.environ.get("JAVA_HOME", HERE.parents[1] / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
PACKAGE = "age.of.civilizations2.jakowski.lukasz."
CONTROLS = ("PlayerOrderProbe", "BattleCampaignProbe")


def replay(work, version, jar, gdx):
    classes = work / version
    classes.mkdir()
    sources = [HERE / f"v399s20/{name}.java" for name in ("player_host", *CONTROLS)]
    sources += [HERE / f"v399s25/{name}.java" for name in ("FrontWaveProbe", "WaveCampaign")]
    libs = os.pathsep.join(map(str, (jar, gdx)))
    subprocess.run([shutil.which("javac", path=str(JDK)) or "javac", "--release", "8",
                    "-encoding", "UTF-8", "-cp", libs, "-d", classes, *sources], check=True)
    java = [shutil.which("java", path=str(JDK)) or "java", "-Xverify:all", "-ea",
            "-Dfile.encoding=UTF-8", "-cp", str(classes) + os.pathsep + libs]
    # Keep the original s20 version argument so the complete reports are comparable.
    reports = {name: subprocess.check_output([*java, PACKAGE + name, "20"], timeout=120)
               for name in CONTROLS}
    subprocess.run([*java, PACKAGE + "FrontWaveProbe", version], check=True, timeout=120)
    return reports


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix="wave25-") as tmp:
        baseline = replay(Path(tmp), "24", args.baseline_jar, args.gdx)
        current = replay(Path(tmp), "25", args.jar, args.gdx)
        for name in CONTROLS:
            if not baseline[name] or baseline[name] != current[name]:
                raise AssertionError(f"{name} single-target report changed or empty")
            print(name, len(current[name].splitlines()), "lines identical")


if __name__ == "__main__":
    main()
