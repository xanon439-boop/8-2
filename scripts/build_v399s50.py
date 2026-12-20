#!/usr/bin/env python3
"""v399s50: inherit s49 and gate turn execution and periodic Clausewitz work."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s49 as old
from build_v399s49 import P, PKG, prev, replace_once

version = "v399s50"
ENGINE = f"{P}ClausewitzEngine399s50;"


def sources(tmp):
    yield from old.sources(tmp)
    yield Path(__file__).resolve().parents[1] / "src/v399s50-engine/ClausewitzEngine399s50.java"


def method_patch(text, signature, transform):
    header = f".method {signature}\n"
    if text.count(header) != 1:
        raise ValueError(signature)
    start = text.index(header) + len(header)
    end = text.index("\n.end method", start)
    return text[:start] + transform(text[start:end]) + text[end:]


def predicate(name):
    return f"    invoke-static {{}}, {ENGINE}->{name}()Z"


def gate(body, name, label, block, resume, before=""):
    # Both branches reach a fresh v1 definition without reading the prior type.
    call = predicate(name)
    target = f":skip_{label}50"
    guarded = (f"{call}\n    move-result v1\n    if-eqz v1, {target}\n"
               f"{block}\n    {target}")
    anchor = before + block + resume
    replacement = before + guarded + resume
    if body.count(block) != 1:
        raise ValueError(name)
    if call not in body and target not in body:
        body = replace_once(body, anchor, replacement)
    if body.count(replacement) != 1 or body.count(call) != 1 or body.count(target) != 2:
        raise ValueError(name)
    return body


def patch_start(body):
    android = f"    invoke-static {{}}, {P}CFG;->isAndroid()Z"
    sync = predicate("shouldRunTurnNewTurnSync")
    skip = predicate("shouldSkipDuplicateTurnStart")
    registers = "    .registers 6\n\n"
    first = "    const-wide/16 v0, -0x1\n"
    guarded = (f"{registers}{skip}\n\n    move-result v0\n\n    if-eqz v0, :proceed50\n\n"
               f"    return-void\n\n    :proceed50\n{first}")
    if android in body:
        body = replace_once(body, android, sync)
    if skip not in body and ":proceed50" not in body:
        body = replace_once(body, registers + first, guarded)
    if (android in body or body.count(skip) != 1 or body.count(sync) != 1
            or body.count(":proceed50") != 2
            or not body.startswith(guarded)
            or body.count(sync + "\n\n    move-result v0\n") != 1):
        raise ValueError("startNewTurn")
    return body


def patch_end(body):
    block = (f"    sget-object v1, {P}CFG;->map:{P}AoCMap;\n\n"
             f"    invoke-virtual {{v1}}, {P}AoCMap;->getMapBG(){P}Map_BG;\n\n"
             "    move-result-object v1\n\n"
             f"    invoke-virtual {{v1}}, {P}Map_BG;->disposeMinimapOfCivilizations()V")
    resume = f"\n\n    sget-object v1, {P}CFG;->menuManager:{P}MenuManager;\n"
    return gate(body, "shouldDisposeMinimap", "minimap", block, resume)


def patch_action(body):
    timing = f"    invoke-static {{}}, {P}TurnTiming;->"
    # Keep timing and the zero-argument bridge calls unconditional.
    body = gate(body, "shouldRunMacroEconomyTick", "eco",
                f"    invoke-static {{}}, {P}Turn_NewTurn;->updateGameData()V",
                f"\n\n{timing}provinceEnd()V\n\n{timing}bridgeStart()V\n\n"
                f"    invoke-static {{}}, {P}PBBridge;->onTurn()V\n\n"
                f"{timing}bridgeEnd()V\n\n    const/4 v1, 0x1\n",
                before=f"{timing}provinceStart()V\n\n")

    update = f"    sget-object v1, {P}CFG;->game_NextTurnUpdate:{P}Game_NextTurnUpdate;"
    invoke = f"    invoke-virtual {{v1}}, {P}Game_NextTurnUpdate;->"
    body = gate(body, "shouldRunStabilityTick", "stab",
                f"{update}\n\n{timing}stabilityStart()V\n\n"
                f"{invoke}updateProvinceStability()V\n\n{timing}stabilityEnd()V",
                f"\n\n{update}\n\n{invoke}updateInflationPeakValue()V\n")

    return gate(body, "shouldRunHistoryTick", "hist",
                f"    sget-object v1, {P}CFG;->historyManager:{P}HistoryManager;\n\n"
                f"    invoke-virtual {{v1}}, {P}HistoryManager;->addNewTurn()V\n\n"
                f"    sget-object v1, {P}CFG;->timelapseManager:{P}TimelapseManager;\n\n"
                f"    invoke-virtual {{v1}}, {P}TimelapseManager;->newTurn()V",
                f"\n\n    sget v1, {P}Game_Calendar;->TURN_ID:I\n")


def patch(host, text):
    if host == "Game_Action":
        text = method_patch(text, "public startNewTurn()V", patch_start)
        return method_patch(text, "public startNewTurn_End()V", patch_end)
    if host == "Turn_NewTurn":
        return method_patch(text, "protected static doAction()V", patch_action)
    raise ValueError(host)


def overlay(smali):
    old.overlay(smali)
    for host in ("Game_Action", "Turn_NewTurn"):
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
