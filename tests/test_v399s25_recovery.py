"""Run organization recovery and a two-axis retreat on s24 and s25 DEX exports."""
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


def supply_host(folder):
    # Replace just the two map responses in an isolated copy of the s24 manpower fixture.
    source = HERE / "v399s24/manpower_host.java"
    code = source.read_text(encoding="utf-8")
    for old, new in (
        ("canReceiveReinforcements(Province p) { return true;",
         "canReceiveReinforcements(Province p) { return RecoveryProbe.connected;"),
        ("boolean flag) { return flag;", "boolean flag) { return RecoveryProbe.supplied && flag;"),
    ):
        if code.count(old) != 1:
            raise AssertionError(f"Changed fixture {source.name} at {old}")
        code = code.replace(old, new)
    host = folder / source.name
    host.write_text(code, encoding="utf-8")
    return [host]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    for probe in ("RecoveryProbe", "RecoveryCampaign"):
        with TemporaryDirectory() as temp:
            hosts = supply_host(Path(temp)) if probe == "RecoveryProbe" else [
                HERE / "v399s20/player_host.java", HERE / "v399s20/PlayerOrderProbe.java"]
            # Both JVMs load the same probe bytecode, with just one whole DEX export per VM.
            subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8",
                            "-cp", os.pathsep.join(map(str, (args.jar, args.gdx))),
                            "-d", temp, *hosts, HERE / f"v399s25/{probe}.java"], check=True)
            for version, jar in (("24", args.baseline_jar), ("25", args.jar)):
                cp = os.pathsep.join(map(str, (temp, jar, args.gdx)))
                subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                                "-cp", cp, PACKAGE + probe, version], check=True, timeout=90)
    print("Recovery checks passed on s24 and s25")


if __name__ == "__main__":
    main()
