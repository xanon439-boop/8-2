"""Run terrain and daily reserve checks against both whole DEX exports."""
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


def run(version, jar, gdx):
    with TemporaryDirectory() as folder:
        # Extend the map fixture only. Width, supply cap, readiness and rolls run in the JAR.
        host = Path(folder) / "player_host.java"
        source = (HERE / "v399s20" / host.name).read_text(encoding="utf-8")
        for old, new in [
            ("class Province {", "class Province { int getTerrainTypeID() { return 7; }"),
            ("boolean isSupplied(Province p) { return p != null;",
             "boolean isSupplied(Province p) { return p != null && TerrainProbe.supplied;"),
        ]:
            if source.count(old) != 1:
                raise AssertionError(old)
            source = source.replace(old, new)
        host.write_text(source, encoding="utf-8")
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        host, HERE / "v399s20/PlayerOrderProbe.java",
                        HERE / "v399s26/ThreeDayCampaign.java", HERE / "v399s26/TerrainProbe.java"],
                       check=True)
        subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                        "-cp", folder + os.pathsep + cp,
                        "age.of.civilizations2.jakowski.lukasz.TerrainProbe", str(version)],
                       check=True, timeout=90)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    run(25, args.baseline_jar, args.gdx)
    run(26, args.jar, args.gdx)
