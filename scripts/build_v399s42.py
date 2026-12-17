#!/usr/bin/env python3
"""v399s42: 10596-province GC/re-entrancy perf & supply/rail UI reliability fixes."""
from pathlib import Path
from tempfile import TemporaryDirectory
import build_v399s41 as old

if __name__ == "__main__":
    with TemporaryDirectory(prefix="v399s42-") as d:
        prev = old.old.prev
        prev.old.prev.prev.old.s34.build(
            "v399s42",
            list(prev.sources(Path(d))),
            old.overlay,
            __doc__,
            prev.old.prev.api,
        )
