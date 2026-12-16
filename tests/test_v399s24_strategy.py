"""Check the s24 sparse army snapshots against s23 smali and DEX-derived JARs."""
import argparse
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "scripts"))
from v399s24_strategy import TARGET, patch_all


def check_patch(work, baseline, candidate):
    path = work / TARGET
    path.parent.mkdir(parents=True)
    source = (baseline / TARGET).read_bytes()
    path.write_bytes(source)
    patch_all(work)
    first = path.read_bytes()
    assert first != source
    assert path.read_text(encoding="utf-8") == (candidate / TARGET).read_text(encoding="utf-8")
    patch_all(work)
    assert first == path.read_bytes()
    for data in (source, first):
        changed = data.replace(b".registers 15", b".registers 16", 1)
        path.write_bytes(changed)
        try:
            patch_all(work)
        except ValueError:
            assert path.read_bytes() == changed
        else:
            raise AssertionError("Accepted unexpected ArmyStrategy variant")


def probe(work, jar, gdx, mode):
    output = work / mode
    output.mkdir()
    libs = os.pathsep.join(map(str, (jar, gdx)))
    subprocess.run(["javac", "--release", "8", "-encoding", "UTF-8", "-cp", libs,
                    "-d", output, HERE / "v399s24/StrategyProbe.java"], check=True)
    result = subprocess.check_output(["java", "-Xverify:all", "-ea", "-cp",
                                      str(output) + os.pathsep + libs,
                                      "age.of.civilizations2.jakowski.lukasz.StrategyProbe", mode],
                                     text=True).strip()
    print(mode, result)
    entries, totals = result.split(" ", 1)
    return int(entries), totals


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline", "smali", "baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    args = parser.parse_args()
    with TemporaryDirectory() as tmp:
        work = Path(tmp)
        check_patch(work, args.baseline, args.smali)
        old, expected = probe(work, args.baseline_jar, args.gdx, "baseline")
        new, actual = probe(work, args.jar, args.gdx, "candidate")
        assert (old, new) == (659600, 5948)
        assert expected == actual


if __name__ == "__main__":
    main()
