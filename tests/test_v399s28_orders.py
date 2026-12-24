"""Check movement at 20% of fielded organization, vacancy orders, line coverage and 60 attack maps."""

import argparse
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

import test_v399s27_core as core

PROBE = Path(__file__).resolve().parent / "v399s28/OrderProbe.java"


def sources(root):
    files = core.sources(root)
    # The s27 core fixture enumerates only two home provinces. Include the rear
    # and extra sectors in this probe, leaving the original 60 maps unchanged.
    core.old.previous.fixture(root, files[0], [
        ("""int getCapitalProvinceID() { return -1; }
    int getNumOfProvinces() { return 2; }
    int getProvinceID(int index) { return 10 + index; }""", """List<Integer> owned() {
        List<Integer> ids = new ArrayList<>();
        for (Province p : CFG.game.cells.values())
            if (CFG.game.getCiv(p.owner) == this) ids.add(p.id);
        Collections.sort(ids);
        return ids;
    }
    int getCapitalProvinceID() {
        for (int id : owned()) if (CFG.game.getProvince(id).capital) return id;
        return -1;
    }
    int getNumOfProvinces() { return owned().size(); }
    int getProvinceID(int index) { return owned().get(index); }"""),
    ])
    return [*files, PROBE]


def run(version, jar, gdx):
    jdk = core.old.assault
    with TemporaryDirectory(prefix="orders28-") as tmp:
        root = Path(tmp)
        subprocess.run([jdk.JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp",
                        jdk.classpath(jar, gdx), "-d", root, *sources(root)], check=True)
        probe = jdk.PROBE.rpartition(".")[0] + ".OrderProbe"
        subprocess.run([jdk.JAVA, "-ea", "-Xverify:all", "-cp", jdk.classpath(root, jar, gdx),
                        probe, str(version)], check=True, timeout=120)
    return core.run(jar, gdx)


def compare(before, after):
    for mode in core.MODES:
        for version, decisions in ((27, before), (28, after)):
            rows = [(left + right, defense, attack, shift)
                    for (left, right, defense, entry), (attack, shift) in decisions.items() if entry == mode]
            for units, defense, attack, _ in rows:
                if units < defense and attack:
                    raise AssertionError(f"s{version} {mode} attacked with {units} vs {defense}")
                if units >= 2 * defense and not attack:
                    raise AssertionError(f"s{version} {mode} missed {units} vs {defense}")
            print(f"s{version} {mode} attacked {sum(a > 0 for _, _, a, _ in rows)}/60 "
                  f"sent {sum(a for _, _, a, _ in rows)} redeployed {sum(s for _, _, _, s in rows)}")
        print(mode, "maps with changed orders", sum(
            before[key] != after[key] for key in before if key[-1] == mode))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    args = parser.parse_args()
    compare(run(27, args.baseline_jar, args.gdx), run(28, args.jar, args.gdx))
