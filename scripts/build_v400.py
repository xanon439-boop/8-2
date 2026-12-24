#!/usr/bin/env python3
"""v400: include HOI4 core sources and cache static light calculations."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s61
from build_v399s61 import P, PKG, method_patch, prev, replace_block

version = "v400"
SRC = Path(__file__).resolve().parents[1] / "src"
EXTRA = (
    SRC / "v400-hoi4core/Hoi4Defines400.java",
    SRC / "v400-hoi4core/Hoi4CombatMath400.java",
    SRC / "v400-hoi4core/Hoi4TickEngine400.java",
    SRC / "v399s3-file-authority/focus/ScenarioFocusAuthority.java",
)
LIGHTS = "private static lights(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;FIFFFF)V"


def sources(root):
    names = {path.name for path in EXTRA}
    for path in build_v399s61.sources(root):
        if Path(path).name not in names:
            yield path
    yield from EXTRA


def patch_lights(body):
    # The dynamic sine returns into v5, unlike the static sine below.
    for fn, key, pair, result in (
        ("sqrt", "v4", "v8, v9", "v8"),
        ("sin", "v5", "v0, v1", "v15"),
        ("cos", "v5", "v0, v1", "v0"),
        ("cos", "v15", "v10, v11", "v3"),
        ("sin", "v15", "v10, v11", "v10"),
    ):
        original = f"invoke-static {{{pair}}}, Ljava/lang/Math;->{fn}(D)D"
        cached = (f"invoke-static {{{key}, {pair}}}, "
                  f"{P}LightCache399s61;->cached{fn.title()}(ID)D")
        move = f"move-result-wide {result}"
        # v15's comparison is consumed by if-lez. v16 holds the loop index.
        prefix = ["move/from16 v15, v16"] if key == "v15" else []
        body = replace_block(body, [original, move], prefix + [cached, move])
    return body


def overlay(smali):
    build_v399s61.overlay(smali)
    path = smali / PKG / "Light397.smali"
    text = path.read_text(encoding="utf-8")
    after = method_patch(text, LIGHTS, patch_lights)
    if method_patch(after, LIGHTS, patch_lights) != after:
        raise ValueError("Non-idempotent Light397 patch")
    if after != text:
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
