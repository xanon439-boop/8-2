#!/usr/bin/env python3
"""v399s52: stagger country AI and smooth RTS turn transitions."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s51 as old
from build_v399s51 import BATCH, ENGINE, P, PKG, method_patch, predicate, prev, sources

version = "v399s52"
HOSTS = ("AI", "Game", "Game_Action", "Menu_InGame", "MoveUnits_Line")
GAME = f"    sget-object v0, {P}CFG;->game:{P}Game;"


def replace_once(body, before, after):
    if body.count(before) + body.count(after) != 1:
        raise ValueError("Ambiguous or missing s52 anchor: " + before.splitlines()[0])
    return body.replace(before, after, 1)


def patch_ai(body):
    check = (f"    invoke-virtual {{v3}}, {P}Civilization;->getNumOfProvinces()I\n\n"
             "    move-result v3\n\n    if-lez v3, :cond_ce\n\n")
    store = f"    iput v2, p0, {P}AI;->iLoadingTurnActionsOfCivID:I"
    call = f"    invoke-static {{v2}}, {ENGINE}->shouldRunAiCountryTurn(I)Z"
    gate = call + "\n\n    move-result v3\n\n    if-eqz v3, :goto_169\n\n"
    body = replace_once(body, check + store, check + gate + store)
    if body.count(call) != 1 or body.splitlines().count("    :goto_169") != 1:
        raise ValueError("AI country loop")
    return body


def patch_arrows(body):
    before = f"""    :cond_dc
    iget-object v0, p0, {P}Game;->currentMoveUnitsLine:{P}MoveUnits_Line;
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
    after = ("    :cond_dc\n" + predicate("allowRadialMoveArrows") +
             "\n    move-result v0\n    if-eqz v0, :cond_15b\n    :move52\n")
    body = replace_once(body, before, after)
    if ":move48" in body or body.count(":move52") != 1:
        raise ValueError("radial arrow gate")
    return body


def guard(body, block, label):
    guarded = (predicate("isSeamlessRtsTurn") + "\n\n    move-result v0\n\n"
               f"    if-nez v0, :{label}\n\n{block}\n\n    :{label}")
    if body.count(block) != 1:
        raise ValueError(label)
    return old.ensure(body, block, guarded, ":" + label)


def patch_selection(body):
    block = GAME + f"\n\n    invoke-virtual {{v0}}, {P}Game;->resetLastActiveProvince()V"
    prefix, anchor, tail = body.partition("    :cond_5a\n")
    if not anchor or anchor in tail:
        raise ValueError("nextTurn :cond_5a")
    return prefix + anchor + guard(tail, block, "keep_sel52")


def patch_end(body):
    animation = f"    sput-boolean v1, {P}Menu_InGame_Messages;->START_ANIMATION:Z"
    menu = GAME + f"\n\n    invoke-virtual {{v0}}, {P}Game;->checkProvinceActionMenu()V"
    body = guard(body, animation, "skip_animation52")
    return guard(body, menu, "skip_menu52")


def patch_line(body):
    before = "    const/high16 v2, 0x41f00000    # 30.0f\n\n    div-float/2addr v1, v2"
    after = before.replace("0x41f00000    # 30.0f", "0x3f800000    # 1.0f")
    return replace_once(body, before, after)


def patch(host, text):
    if host == "AI":
        return method_patch(text, "protected final turnOrders()V", patch_ai)
    if host == "Game":
        return method_patch(text, f"public final drawMoveUnits_CurrentMove({BATCH}F)V", patch_arrows)
    if host == "Game_Action":
        text = method_patch(text, "public nextTurn()V", patch_selection)
        return method_patch(text, "public startNewTurn_End()V", patch_end)
    if host == "Menu_InGame":
        before = ("    const-wide/16 v6, 0x6\n\n    sub-long/2addr v4, v6\n\n"
                  "    cmp-long v2, v2, v4\n\n    if-gez v2, :cond_6c\n")
        # Only a future TIME_CONTINUE skips clickEndTurn.
        after = before.replace("0x6", "0x0").replace("if-gez", "if-gtz")
        return replace_once(text, before, after)
    if host == "MoveUnits_Line":
        return method_patch(text, "protected updateMovingLine()V", patch_line)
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
