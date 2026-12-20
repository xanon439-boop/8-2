#!/usr/bin/env python3
"""v399s47: three-day industry settlement and HUD lifecycle/input fixes."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s46 as old
from build_v399s45 import check, replace_once
from build_v399s46 import P, PKG, DRAW, ELEMENT, prev, sources

version = "v399s47"
HOSTS = ("IndustryRules", "IndustrySettlement", "AoCGame", "Touch",
         "Menu_InGame", "Menu_InGame_ProvinceInfo", "EndTurn325", "Hoi4Hud$TensionPill")
MACRO = f"    invoke-static {{}}, {P}Clock399s43;->isMacroTick()Z\n"
SYNC = f"{P}HudRoot399s43;->syncLegacyDate({ELEMENT}IZ)V"


def patch(host, text):
    if host == "IndustryRules":
        gate = (MACRO + "    move-result v0\n    if-nez v0, :industry47_run\n"
                "    return-void\n    :industry47_run\n")
        text = old.entry(text, "static advance()V", 0, gate, 1)
        return old.entry(text, "static ai(ILjava/util/List;)V", 2, gate, 1)
    if host == "IndustrySettlement":
        # v8 is the due day, v3 is 1. Skip non-macro days via the native cursor update.
        settled = "    if-ge v10, v8, :cond_9a\n"
        text = replace_once(text, settled, settled +
                            "    rem-int/lit8 v10, v8, 0x3\n"
                            "    if-ne v10, v3, :cond_9a\n")
        # PhaseSettlement and scheduled() bypass IndustryRules. On skipped days
        # retain the native ready(game, turn) contract using the live v0/v1.
        start = "    :cond_12\n"
        ensure = f"    invoke-static {{}}, {P}IndustryRules;->ensure()V"
        done = f"    sput-object v0, {P}IndustrySettlement;->finishedGame:{P}Game;"
        end = "\n\n    .line 96\n"
        text = replace_once(text, done + end, "    :industry47_done\n" + done + end)
        return replace_once(text, start + ensure, start + MACRO +
                            "    move-result v2\n    if-eqz v2, :industry47_done\n" + ensure)
    if host == "AoCGame":
        board = f"    invoke-static {{}}, {P}Board400;->dispose()V\n\n"
        zero = "    const/4 v1, 0x0"
        return replace_once(text, board + zero, board +
                            f"    invoke-static {{}}, {P}HudSkin399s43;->dispose()V\n\n" + zero)
    if host == "Touch":
        return old.entry(text, "protected final actionDown(III)V", 5,
                         "    if-eqz p3, :hud47_down\n"
                         f"    invoke-static {{}}, {P}HudRoot399s43;->cancelGesture()V\n"
                         "    :hud47_down\n")
    if host in ("Menu_InGame", "Menu_InGame_ProvinceInfo"):
        index = 8 if host == "Menu_InGame" else 0
        move = "    move-object/from16 v0, p0\n"
        original = (check("TurnButton", "v3") + "    xor-int/lit8 v3, v3, 0x1\n" + move
                    + old.visibility(8) if index else
                    check("TurnButton", "v0") + "    if-eqz v0, :hud46_native\n" + move
                    + "    const/4 v3, 0x0\n" + old.visibility(0) + "    :hud46_native\n")
        lookup = old.visibility(index).split("    invoke-virtual {v2, v3}", 1)[0]
        return replace_once(text, original, check("TurnButton", "v3") + move + lookup
                            + f"    invoke-static {{v2, v1, v3}}, {SYNC}\n")
    if host == "EndTurn325":
        # hideOriginal can run before ProvinceInfo.draw.
        anchor = f"    invoke-virtual {{v0, p1}}, {ELEMENT}->setVisible(Z)V"
        return replace_once(text, anchor, check("TurnButton", "v1") +
                            "    if-eqz v1, :hud47_native\n    const/4 p1, 0x0\n"
                            f"    invoke-static {{v0, p1, v1}}, {SYNC}\n"
                            "    goto :goto_b\n    :hud47_native\n" + anchor)
    if host == "Hoi4Hud$TensionPill":
        # Both entry points are inherited from Frame / SliderMenu.
        for method, args, result, fallback in (
                ("actionElement(I)V", "p0, p1", "    return-void\n", ""),
                ("getVisible()Z", "p0", "    const/4 v0, 0x0\n    return v0\n",
                 "    move-result v0\n    return v0\n")):
            header = f".method protected {method}\n"
            block = (header + f"    .registers {3 if fallback == '' else 2}\n"
                     + check("TensionGlobe", "v0") + "    if-eqz v0, :hud47_super\n"
                     + result + "    :hud47_super\n"
                     + f"    invoke-super {{{args}}}, {P}AdaptiveUi$Frame;->{method}\n"
                     + (fallback or result) + ".end method\n")
            if header not in text:
                text += "\n" + block
            elif text.count(block) != 1:
                raise ValueError(method)
        return text
    raise ValueError(host)


def overlay(smali):
    old.overlay(smali)
    for host in HOSTS:
        path = smali / PKG / (host + ".smali")
        after = patch(host, path.read_text(encoding="utf-8"))
        if patch(host, after) != after:
            raise ValueError(host)
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
