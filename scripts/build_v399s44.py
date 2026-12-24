#!/usr/bin/env python3
"""v399s44: compile HUD and gameplay updates with the verified s43 hooks."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s43 as old

version = "v399s44"
prev = old.prev
overlay = old.overlay


def sources(tmp):
    yield from old.sources(tmp)
    for directory in sorted(old.SRC.glob(version + "-*")):
        yield from sorted(directory.rglob("*.java"))


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
