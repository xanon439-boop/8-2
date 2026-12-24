#!/usr/bin/env python3
"""v399s55: keep HUD and formation dock visible during seamless RTS turns."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s54 as old
from build_v399s54 import ENGINE, P, PKG, method_patch, prev, sources

version = "v399s55"
DRAW = "protected draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V"
HEADER = re.compile(r"^\.method " + re.escape(DRAW) + r"\n    \.registers (\d+)\n", re.M)
GATE = f"""
    invoke-static {{}}, {ENGINE}->isSeamlessRtsTurn()Z

    move-result v0

    if-eqz v0, :draw_rto55

    return-void

    :draw_rto55
"""


def patch_ready(body):
    before = f"    invoke-static {{}}, {P}DivisionTouch;->inputReady()Z"
    after = f"    invoke-static {{}}, {ENGINE}->isHudDisplayReady()Z"
    lines = body.splitlines()
    if lines.count(before) + lines.count(after) != 1:
        raise ValueError("Expected one HUD readiness call")
    return re.sub("^" + re.escape(before) + "$", after, body, flags=re.M)


def patch_draw(text):
    matches = list(HEADER.finditer(text))
    # Five parameter words including this leave v0 local at six registers.
    if len(matches) != 1 or int(matches[0][1]) < 6:
        raise ValueError("Unexpected RTO draw header or register count")
    start = matches[0].end()
    body = text[start:text.index("\n.end method", start)]
    patched = body.startswith(GATE)
    if body.count(":draw_rto55") != (2 if patched else 0):
        raise ValueError("Conflicting RTO draw label")
    original = body[len(GATE):] if patched else body
    first = re.search(r"^    ([a-z][^\n]*)", original, re.M)
    if not first:
        raise ValueError("Missing RTO draw instructions")
    instruction = first[1].split("#", 1)[0]
    if re.search(r"\bv0\b", instruction):
        write = re.match(r"(?:const|move|sget|iget|aget|new-)[\w/-]* v0\b", instruction)
        if not write or re.search(r"\bv0\b", instruction[write.end():]):
            raise ValueError("RTO draw reads v0 on entry")
    return text if patched else text[:start] + GATE + text[start:]


def overlay(smali):
    old.overlay(smali)
    patches = {
        "Hoi4Hud": lambda t: method_patch(t, "static sync()V", patch_ready),
        "FormationDockUi": lambda t: method_patch(t, "static mapAvailable()Z", patch_ready),
        "Menu_InGame_RTO2": patch_draw,
        "Menu_InGame_RTO_Bot2": patch_draw,
    }
    changes = {}
    for name, patch in patches.items():
        path = smali / PKG / (name + ".smali")
        text = path.read_text(encoding="utf-8")
        after = patch(text)
        if patch(after) != after:
            raise ValueError("Non-idempotent s55 patch: " + name)
        if after != text:
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
