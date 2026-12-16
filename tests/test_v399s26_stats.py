"""Check division stats, recovery and designer output on both DEX exports."""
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


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    with TemporaryDirectory() as temp:
        host = Path(temp) / "manpower_host.java"
        source = (HERE / "v399s24" / host.name).read_text(encoding="utf-8")
        # Extend the existing supply fixture with the headless designer's font metrics.
        cfg = """class CFG {
    static int TEXT_HEIGHT = 16, PADDING = 4;
    static int frontTextWidth(String s) { return s.length() * TEXT_HEIGHT; }"""
        if source.count("class CFG {") != 1:
            raise AssertionError("manpower host has changed")
        host.write_text(source.replace("class CFG {", cfg), encoding="utf-8")
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8",
                        "-cp", os.pathsep.join(map(str, (args.jar, args.gdx))),
                        "-d", temp, host, HERE / "v399s26/StatsProbe.java"], check=True)
        for version, jar in (("25", args.baseline_jar), ("26", args.jar)):
            cp = os.pathsep.join(map(str, (temp, jar, args.gdx)))
            subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                            "-cp", cp, PACKAGE + "StatsProbe", version], check=True, timeout=90)


if __name__ == "__main__":
    main()
