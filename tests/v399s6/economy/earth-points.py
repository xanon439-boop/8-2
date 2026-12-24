"""Copy the native Earth coordinates and sea markers into a compact ART fixture."""

import struct
import sys
from pathlib import Path
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "tools"))
from jser import Reader, val


def extract(source, target):
    with ZipFile(source) as earth, open(target, "wb") as output:
        for id in range(6596):
            raw = Reader(earth.read(f"Earth/data/provinces/{id}")).read().fields
            xs = raw["lPointsX"].fields["_list"]
            ys = raw["lPointsY"].fields["_list"]
            if len(xs) != len(ys):
                raise ValueError(f"Province {id} has mismatched coordinate counts")
            output.write(struct.pack(">?i", raw["iLevelOfPort"] < -1, len(xs)))
            for x, y in zip(xs, ys):
                output.write(struct.pack(">hh", val(x), val(y)))


if __name__ == "__main__":
    extract(*sys.argv[1:])
