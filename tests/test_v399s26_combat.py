"""Exercise both whole DEX exports with the same neutral map and turn sequence."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
JDK = Path(os.environ.get("JAVA_HOME", HERE.parents[1] / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
JAVAC = shutil.which("javac", path=str(JDK)) or "javac"
JAVA = shutil.which("java", path=str(JDK)) or "java"
PACKAGE = "age.of.civilizations2.jakowski.lukasz."


def run(version, jar, gdx):
    with TemporaryDirectory() as folder:
        # Read each side after casualties, before daily wear and the next hit.
        # Never substitute the battle, order, AI, retreat or replenishment classes.
        host = Path(folder) / "player_host.java"
        source = (HERE / "v399s20" / host.name).read_text(encoding="utf-8")
        for marker, replacement in (
            ("static void profileOut(int i) {}",
             "static void profileOut(int i) { if (i == 10) ThreeDayCampaign.hit(); }"),
            ("class ArmyTransit {",
             "class ArmyTransit { static boolean landfall(int c, int from, int to) { return true; }"),
        ):
            if source.count(marker) != 1:
                raise AssertionError(f"Changed map fixture at {marker}")
            source = source.replace(marker, replacement)
        host.write_text(source, encoding="utf-8")
        probes = ["ThreeDayCampaign"]
        if version == 26:
            probes.append("ExchangeProbe")
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        host, HERE / "v399s20/PlayerOrderProbe.java",
                        *(HERE / f"v399s26/{name}.java" for name in probes)], check=True)
        for name in probes:
            subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                            "-cp", folder + os.pathsep + cp, PACKAGE + name, str(version)],
                           check=True, timeout=90)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    run(25, args.baseline_jar, args.gdx)
    run(26, args.jar, args.gdx)
    print("Land exchange and three-day campaigns passed on s25/s26")


if __name__ == "__main__":
    main()
