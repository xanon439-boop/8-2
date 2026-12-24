#!/usr/bin/env python3
"""v399s53: drive Rules397k.frame from the game solar clock."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s52 as old
from build_v399s52 import P, PKG, method_patch, prev, sources

version = "v399s53"


def patch_frame(body):
    before = """    invoke-static {}, Ljava/lang/System;->nanoTime()J

    move-result-wide v0

    const-wide/32 v2, 0x5f5e100

    div-long/2addr v0, v2

    const-wide/16 v2, 0x708

    rem-long/2addr v0, v2

    long-to-int v0, v0"""
    after = (f"    invoke-static {{}}, {P}Clock399s43;->solarTick1800()I\n\n"
             "    move-result v0")
    tick = f"\n\n    sget v1, {P}Rules397k;->tick:I\n"
    if body.count(before) + body.count(after) != 1:
        raise ValueError("Missing or ambiguous Rules397k.frame clock")
    body = body.replace(before, after, 1)
    if body.count("\n" + after + tick) != 1:
        raise ValueError("Expected Rules397k.tick immediately after solarTick1800")
    return body


def overlay(smali):
    old.overlay(smali)
    path = smali / PKG / "Rules397k.smali"
    text = path.read_text(encoding="utf-8")
    after = method_patch(text, "static frame()V", patch_frame)
    if method_patch(after, "static frame()V", patch_frame) != after:
        raise ValueError("Non-idempotent Rules397k.frame patch")
    if after != text:
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
