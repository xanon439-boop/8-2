#!/usr/bin/env python3
"""v501: ergonomic HUD and updated board, diplomacy, army and law panels."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s59 as s59
import build_v500 as prev

version = "v501"
EXTRA = (
    prev.SRC / "v399s6d-board/BoardData400.java",
    prev.SRC / "v399s6b-dip/Dip400.java",
    prev.SRC / "v399s6b-dip/DipData400.java",
    prev.SRC / "v399s6j-perf/Perf400s6j.java",
    prev.SRC / "v399s6j-perf/ArmyData400.java",
    prev.SRC / "v399s6j-perf/Army400.java",
    prev.SRC / "v399s6j-perf/LawDesk400.java",
    prev.SRC / "v399s6b-law/LawData400.java",
    prev.SRC / "v399s6b-law/LawLayout400.java",
    prev.SRC / "v399s6d-board/BoardLayout400.java",
    prev.SRC / "v399s6j-perf/Board400.java",
    prev.SRC / "v399s6b-dip/DipDesk400.java",
    prev.SRC / "v399s6j-perf/DipView400.java",
    prev.SRC / "v399s6j-perf/ArmyDesk400.java",
    prev.SRC / "v399s6c-army/ArmyView400.java",
    prev.SRC / "v399s6j-perf/LawView400.java",
    prev.SRC / "v399s43-hud/HudLayout399s43.java",
)


def sources(root):
    seen = {path.name for path in EXTRA}
    for path in prev.sources(root):
        name = Path(path).name
        if name not in seen:
            seen.add(name)
            yield path
    yield from EXTRA


def overlay(work_dir):
    original = s59.patch_colors

    def patch_colors(host, code, insert):
        store = re.compile(r"sput-object v\d+," + re.escape(s59.P + host + ";->")
                           + r"[^:]+:" + re.escape(s59.COLOR))
        # Mask only themed stores, preserving instruction indices for s59.
        legacy = list(code)
        skipped = False
        for i, op in enumerate(code):
            if i and store.fullmatch(op) and "Hoi4Theme500;->" in code[i - 1]:
                legacy[i] = ""
                skipped = True
        if skipped and not any(store.fullmatch(op) for op in legacy):
            return
        # v500 redirects the resulting legacy hooks to Hoi4Theme500.
        original(host, legacy, insert)

    s59.patch_colors = patch_colors
    try:
        prev.overlay(work_dir)
    finally:
        s59.patch_colors = original


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.prev.old.prev.api,
        )
