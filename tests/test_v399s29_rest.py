"""Compare s28 and s29 recovery via the original supply fixture and whole DEX exports."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s25_recovery import HERE, JAVA, JAVAC, PACKAGE, supply_host


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    with TemporaryDirectory() as temp:
        # RecoveryProbe owns the two booleans read by the fixture's map endpoints.
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8",
                        "-cp", os.pathsep.join(map(str, (args.jar, args.gdx))),
                        "-d", temp, *supply_host(Path(temp)), HERE / "v399s25/RecoveryProbe.java",
                        HERE / "v399s29/RestProbe.java"], check=True)
        for version, jar in (("28", args.baseline_jar), ("29", args.jar)):
            cp = os.pathsep.join(map(str, (temp, jar, args.gdx)))
            subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                            "-cp", cp, PACKAGE + "RestProbe", version], check=True, timeout=90)


if __name__ == "__main__":
    main()
