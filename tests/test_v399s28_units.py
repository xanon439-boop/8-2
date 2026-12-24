"""Compare s27 and s28 unit tables from DEX exports and write a new UTF-8 CSV."""
import argparse
import csv
import difflib
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
JDK = Path(os.environ.get("JAVA_HOME", HERE.parents[1] / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
JAVAC = shutil.which("javac", path=str(JDK)) or "javac"
JAVA = shutil.which("java", path=str(JDK)) or "java"


def export(temp, jar, gdx):
    cp = os.pathsep.join(map(str, (temp, jar, gdx)))
    data = subprocess.check_output(
        [JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp", cp,
         "age.of.civilizations2.jakowski.lukasz.UnitTable"], encoding="utf-8", timeout=90)
    rows = list(csv.reader(data.splitlines()))
    if len(rows) != 14 or any(len(row) != 18 for row in rows) or len({r[0] for r in rows}) != 14:
        raise AssertionError(f"Invalid unit table from {jar}")
    return data


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    if args.output.exists():
        parser.error(f"Output already exists: {args.output}")
    with TemporaryDirectory() as temp:
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp",
                        os.pathsep.join(map(str, (args.jar, args.gdx))), "-d", temp,
                        HERE / "v399s28/UnitTable.java"], check=True)
        baseline = export(temp, args.baseline_jar, args.gdx)
        current = export(temp, args.jar, args.gdx)
    if baseline != current:
        raise AssertionError("".join(difflib.unified_diff(
            baseline.splitlines(True), current.splitlines(True), "s27", "s28")))
    with args.output.open("x", encoding="utf-8", newline="") as stream:
        stream.write(current)
    print(f"s27/s28 identical: 7 battalions and 6 companies exported to {args.output}")


if __name__ == "__main__":
    main()
