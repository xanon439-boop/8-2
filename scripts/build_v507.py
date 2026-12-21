#!/usr/bin/env python3
"""v507: keep the formation dock and army selection on the HUD country at midnight."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v506

version = "v507"
base = build_v506.base
sources = build_v506.sources


def patch_roster_country(path):
    prefix = "invoke-static {}, " + base.P
    old = (prefix + "FrontRoster;->country()I").encode("utf-8")
    new = (prefix + "ClausewitzEngine399s50;->hudRosterCountry()I").encode("utf-8")
    data = path.read_bytes()
    patched = data.replace(old, new)
    if new not in patched or b"FrontRoster;->country()I" in patched:
        raise ValueError(f"{path}: missing or unhandled roster country call")
    if patched != data:
        path.write_bytes(patched)


def overlay(work_dir):
    build_v506.overlay(work_dir)
    folder = Path(work_dir) / base.PKG
    for name in ("FormationDockUi.smali", "Army379.smali"):
        patch_roster_country(folder / name)
    build_v502.verify_smali_integrity(work_dir)


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
