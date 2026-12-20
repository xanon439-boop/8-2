#!/usr/bin/env python3
"""v399s45: suppress legacy turn, resource and tension controls under the HUD."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s44 as old
from build_v399s43 import BATCH, P, PKG, SRC

version = "v399s45"
prev = old.prev


def sources(tmp):
    yield from old.sources(tmp)
    for directory in sorted(SRC.glob(version + "-*")):
        yield from sorted(directory.rglob("*.java"))


def replace_once(text, anchor, replacement):
    if text.count(replacement) == 1:
        return text
    if text.count(anchor) != 1 or replacement in text:
        raise ValueError(f"Unexpected s45 anchor: {anchor}")
    return text.replace(anchor, replacement)


def check(flag, reg):
    return (f"    invoke-static {{}}, {P}HudRoot399s43;->suppressLegacy{flag}()Z\n"
            f"    move-result {reg}\n")


def guard(text, method, registers, flag, extra=0):
    # TensionTop.draw and actionElement use only p-registers in the original.
    header = f".method {method}\n    .registers "
    label = ":hud45_resume"
    result = "    const/4 v0, 0x0\n    return v0\n" if method == "static hit(II)I" else "    return-void\n"
    hook = (header + f"{registers + extra}\n" + check(flag, "v0")
            + f"    if-eqz v0, {label}\n" + result + f"    {label}\n")
    return replace_once(text, header + f"{registers}\n", hook)


def patch(host, text):
    draw = f"protected draw({BATCH}IIZ)V"
    if host == "EndTurn325":
        # s43.sync already hides both buttons. hide() normally restores element 0.
        anchor = (f"    const/4 v2, 0x1\n\n    invoke-static {{v1, v2}}, "
                  f"{P}EndTurn325;->hideOriginal({P}MenuManager;Z)V")
        text = replace_once(text, anchor, check("TurnButton", "v2")
                            + "    xor-int/lit8 v2, v2, 0x1\n" + anchor.split("\n", 1)[1])
        return guard(text, draw, 12, "TurnButton")
    if host == "Menu_InGame":
        # EndTurn325.dateBox uses elements 10..12. v2/v3/v4 are redefined below.
        anchor = "    :cond_6c\n    const/16 v2, 0xa\n"
        sync = "".join(
            f"    const/16 v2, {index:#x}\n"
            f"    invoke-virtual {{p0, v2}}, {P}SliderMenu;->getMenuElement(I){P}MenuElement;\n"
            "    move-result-object v3\n"
            f"    invoke-static {{v3, v2, v4}}, {P}HudRoot399s43;->syncLegacyDate({P}MenuElement;IZ)V\n"
            for index in range(10, 13))
        text = replace_once(text, anchor, "    :cond_6c\n" + check("TurnButton", "v4")
                            + sync + "    const/16 v2, 0xa\n")
        # Skip the separately drawn dock backing, clock and speed marks.
        indices = "    const/16 v7, 0xb\n\n    const/4 v8, 0x4\n"
        setup = (f"    sget v1, {P}Images;->top_left2_sha:I\n\n"
                 f"    invoke-static {{v1}}, {P}ImageManager;->getImage(I){P}Image;\n\n"
                 "    move-result-object v1\n\n"
                 f"    invoke-static {{}}, {P}RTS;->isEnabled()Z\n\n"
                 "    move-result v2\n\n")
        if text.count("\n    :cond_37e\n") != 1:
            raise ValueError("Unexpected turn dock exit")
        return replace_once(text, setup + indices, indices + check("TurnButton", "v1")
                            + "    if-nez v1, :cond_37e\n" + setup)
    if host == "ResourceMap":
        text = guard(text, f"static drawHud({BATCH})V", 26, "ResourceBox")
        return guard(text, "static hit(II)I", 11, "ResourceBox")
    if host == "Hoi4Hud$TensionPill":
        return guard(text, draw, 9, "TensionGlobe")
    if host == "Hoi4Hud$TensionTop":
        text = guard(text, f"protected draw({BATCH}IIZZ)V", 6, "TensionGlobe", 1)
        text = guard(text, "protected actionElement(I)V", 2, "TensionGlobe", 1)
        return guard(text, "protected buildElementHover()V", 4, "TensionGlobe")
    raise ValueError(host)


HOSTS = ("EndTurn325", "Menu_InGame", "ResourceMap", "Hoi4Hud$TensionPill", "Hoi4Hud$TensionTop")


def overlay(smali):
    old.overlay(smali)
    for host in HOSTS:
        path = smali / PKG / (host + ".smali")
        path.write_text(patch(host, path.read_text(encoding="utf-8")), encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
