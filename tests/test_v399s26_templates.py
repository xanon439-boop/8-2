"""Run the native preset and refit probes against separate s25 and s26 DEX exports."""
from argparse import ArgumentParser
import os
from pathlib import Path
import shutil
import subprocess
import tempfile


ROOT = Path(__file__).resolve().parents[1]
JDK = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
PKG = "age.of.civilizations2.jakowski.lukasz"


def main():
    parser = ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    args = parser.parse_args()
    java = shutil.which("java", path=str(JDK)) or "java"
    javac = shutil.which("javac", path=str(JDK)) or "javac"
    economy = ROOT / "assets/map/Earth/scenarios/kaissreich/kaissreich_ECONOMY.json"
    src = ROOT / "tests/v399s23"
    with tempfile.TemporaryDirectory() as temp:
        work = Path(temp)
        # Reuse the map and campaign fixture. The scenario already has light armor,
        # leaving at most two more templates. Preserve all score and budget assertions.
        host = (src / "refit_host.java").read_text(encoding="utf-8")
        probe = (src / "RefitProbe.java").read_text(encoding="utf-8")
        if host.count("return 40;") != 1 or probe.count("templates.size() <= 6") != 1:
            raise ValueError("Refit fixture changed")
        host = host.replace("return 40;", "return PresetsProbe.factories;")
        probe = probe.replace("private static ", "static ").replace(
            "templates.size() <= 6", "templates.size() <= (PresetsProbe.current ? 8 : 6)")
        (work / "refit_host.java").write_text(host, encoding="utf-8")
        (work / "RefitProbe.java").write_text(probe, encoding="utf-8")
        subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-cp",
                        os.pathsep.join(map(str, (args.jar, args.gdx))), "-d", work,
                        work / "refit_host.java", work / "RefitProbe.java",
                        ROOT / "tests/v399s26/PresetsProbe.java"], check=True)
        for mode, jar in (("25", args.baseline_jar), ("26", args.jar), ("readback", args.baseline_jar)):
            cp = os.pathsep.join(map(str, (work, jar, args.gdx)))
            subprocess.run([java, "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8", "-cp", cp,
                            PKG + ".PresetsProbe", mode, economy, work / "state.bin"],
                           check=True, timeout=90)


if __name__ == "__main__":
    main()
