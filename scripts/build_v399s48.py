#!/usr/bin/env python3
"""v399s48: gate movement previews, shorten playback and hide legacy HUD strips."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s47 as old
from build_v399s47 import P, PKG, DRAW, ELEMENT, check, replace_once, prev, sources

version = "v399s48"
BUILDINGS = "Menu_InGame_ProvinceInfo$15"
HOSTS = ("Game", "MoveUnits_Line", "Menu_InGame", "Menu_InGame_ProvinceInfo", BUILDINGS)
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def menu(host, text):
    top = host == "Menu_InGame"
    indices = (9,) if top else (1, 6)
    header = ".method " + DRAW + "\n"
    sig = DRAW.split("draw", 1)[1]
    inner = ".method private drawLegacy48" + sig + "\n"
    if inner in text:
        if text.count(inner) != 1 or text.count(wrapper(host, indices, sig)) != 1:
            raise ValueError(host)
        return text
    if text.count(header) != 1:
        raise ValueError(host)
    start = text.index(header) + len(header)
    end = text.index(".end method", start)
    body = text[start:end]
    if not top:
        # Left panel paths converge here, before the right backdrop and fog flag.
        anchor = "    :goto_2ed\n"
        if body.count("    :goto_635\n") != 1:
            raise ValueError("terrain exit")
        body = replace_once(body, anchor, anchor + check("ResourceBox", "v1")
                            + "    if-nez v1, :goto_635\n")
    return (text[:start-len(header)] + inner + body + text[end:]
            + "\n" + wrapper(host, indices, sig))


def wrapper(host, indices, sig):
    # Frame-local snapshots survive nested draws and exceptions without allocation.
    top = host == "Menu_InGame"
    call = f"    invoke-direct/range {{p0 .. p4}}, {P}{host};->drawLegacy48{sig}\n"
    code = (f".method protected draw{sig}\n    .locals 9\n"
            + check("TurnButton" if top else "ResourceBox", "v0")
            + "    if-eqz v0, :native48\n")
    hide = restore = ""
    for i, index in enumerate(indices):
        obj, bit = f"v{2*i+1}", f"v{2*i+2}"
        code += (f"    const/16 v0, {index:#x}\n"
                 f"    invoke-virtual {{p0, v0}}, {P}SliderMenu;->getMenuElement(I){ELEMENT}\n"
                 f"    move-result-object {obj}\n"
                 f"    invoke-virtual {{{obj}}}, {ELEMENT}->getVisible()Z\n"
                 f"    move-result {bit}\n")
        hide += f"    invoke-virtual {{{obj}, v0}}, {ELEMENT}->setVisible(Z)V\n"
        restore += f"    invoke-virtual {{{obj}, {bit}}}, {ELEMENT}->setVisible(Z)V\n"
    if top:
        code += f"    invoke-virtual {{v1}}, {ELEMENT}->getWidth()I\n    move-result v7\n"
        hide += f"    invoke-virtual {{v1, v0}}, {ELEMENT}->setWidth(I)V\n"
        restore = f"    invoke-virtual {{v1, v7}}, {ELEMENT}->setWidth(I)V\n" + restore
    return (code + "    const/4 v0, 0x0\n    :try_start48\n" + hide + call
            + "    :try_end48\n    .catchall {:try_start48 .. :try_end48} :fail48\n"
            + restore + "    return-void\n    :fail48\n    move-exception v8\n"
            + restore + "    throw v8\n    :native48\n" + call + "    return-void\n.end method\n")


def patch(host, text):
    if host == BUILDINGS:
        # Element 14 clears its building list and width in setVisible(false).
        header = f".method protected draw({BATCH}IIZZ)V\n    .registers 13\n"
        return replace_once(text, header, header + check("ResourceBox", "v0")
                            + "    if-eqz v0, :buildings48\n"
                            + "    return-void\n    :buildings48\n")
    if host == "Game":
        orders = "    :cond_dc\n"
        # Keep division orders visible. Selection descriptors match v399s9_panel.
        gate = f"""    iget-object v0, p0, {P}Game;->currentMoveUnitsLine:{P}MoveUnits_Line;
    if-nez v0, :move48
    sget-wide v0, {P}ArmyDesk;->slot:J
    invoke-static {{v0, v1}}, Ljava/lang/Long;->signum(J)I
    move-result v2
    if-gtz v2, :move48
    sget-object v0, {P}FieldTouch;->units:Ljava/util/Set;
    if-eqz v0, :cond_15b
    invoke-interface {{v0}}, Ljava/util/Set;->isEmpty()Z
    move-result v0
    if-nez v0, :cond_15b
    :move48
"""
        header = f".method public final drawMoveUnits_CurrentMove({BATCH}F)V\n    .registers 6\n"
        if text.count(header) != 1:
            raise ValueError(host)
        start = text.index(header)
        end = text.index(".end method", start)
        return text[:start] + replace_once(text[start:end], orders, orders + gate) + text[end:]
    if host == "MoveUnits_Line":
        start = text.index(".method protected updateMovingLine()V\n")
        end = text.index(".end method", start)
        anchor = "    const/high16 v2, 0x44160000    # 600.0f\n\n    div-float/2addr v1, v2"
        return text[:start] + replace_once(text[start:end], anchor, anchor.replace(
            "0x44160000    # 600.0f", "0x41f00000    # 30.0f")) + text[end:]
    if host in HOSTS[2:]:
        return menu(host, text)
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


