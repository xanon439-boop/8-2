#!/usr/bin/env python3
"""v399s49: suppress the province tray and its controls under the HUD."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s48 as old
from build_v399s48 import BATCH, P, PKG, check, prev, replace_once, sources

version = "v399s49"
HOST = "Menu_InGame_ProvinceInfo"
# $2 name, $6 two-list chart, $7 terrain, $25 numeric label.
CONTROLS = (1, 5, 6, 24)
SIG = f"({BATCH}IIZ)V"


def patch(host, text):
    if host != HOST:
        raise ValueError(host)
    gate = check("ResourceBox", "v1") + "    if-nez v1, :goto_635\n"
    active = "    if-ltz v1, :cond_5f5\n\n"
    empty = "    :cond_5f5\n"
    exit_draw = f"    :goto_635\n    invoke-super/range {{p0 .. p4}}, {P}SliderMenu;->draw{SIG}\n"
    action = ".method protected final actionElement(I)V\n    .registers 9\n"
    # $15 already skips draw in s48. Never call its destructive setVisible.
    clicks = check("ResourceBox", "v0") + "    if-eqz v0, :native49\n"
    for index in CONTROLS + (14,):
        clicks += f"    const/16 v0, {index:#x}\n    if-eq p1, v0, :ignore49\n"
    clicks += "    goto :native49\n    :ignore49\n    return-void\n    :native49\n"
    # v8 now holds the fourth visibility bit. v0 is dead in the handler.
    wrapper = old.wrapper(host, CONTROLS, SIG).replace(
        "move-exception v8", "move-exception v0").replace("throw v8", "throw v0")
    if text.count(exit_draw) != 1:
        raise ValueError("province draw exit")
    if ":ignore49" not in text:
        if ".method private drawLegacy48" not in text:
            text = old.patch(host, text)
        text = replace_once(text, old.wrapper(host, (1, 6), SIG), wrapper)
        legacy = "    :goto_2ed\n" + gate
        if text.count(legacy) != 1:
            raise ValueError("missing s48 province gate")
        text = text.replace(legacy, "    :goto_2ed\n")
        # Both original paths overwrite v1 with an image ID immediately.
        for label in (active, empty):
            text = replace_once(text, label, label + gate)
        text = replace_once(text, action, action + clicks)
    for anchor in (wrapper, action + clicks,
                   active + gate + f"    sget v1, {P}Images;->bot_icons_bg:I",
                   empty + gate + f"    sget v1, {P}Images;->bot_end_left:I"):
        if text.count(anchor) != 1:
            raise ValueError("province HUD patch mismatch")
    return text


def overlay(smali):
    path = smali / PKG / (HOST + ".smali")
    if ":ignore49" not in path.read_text(encoding="utf-8"):
        old.overlay(smali)
    after = patch(HOST, path.read_text(encoding="utf-8"))
    if patch(HOST, after) != after:
        raise ValueError(HOST)
    path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
