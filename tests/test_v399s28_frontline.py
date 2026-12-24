"""Keep the s26 set of 84 three-day campaigns and compare s27 with s28."""
import argparse
from pathlib import Path
from tempfile import TemporaryDirectory

from test_v399s26_frontline import compare, run

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    args = parser.parse_args()
    with TemporaryDirectory() as work:
        path = Path(work) / "results.csv"
        compare(run(args.baseline_jar, args.gdx), run(args.jar, args.gdx), path)
        header, rows = path.read_text(encoding="utf-8").split("\n", 1)
        with args.output.open("x", encoding="utf-8", newline="") as stream:
            stream.write(header.replace("s25_", "s27_").replace("s26_", "s28_") + "\n" + rows)
