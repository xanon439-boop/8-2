#!/usr/bin/env python3
"""v399s61: wire hourly march, provincial combat and construction into settlement."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s60
from build_v399s57 import SCHED, normalize
from build_v399s60 import (ENGINE, P, PKG, WAR, method_patch, operations, prev,
                          replace_block, require_hook)

version = "v399s61"
DISPLAY = ("CampaignTrade$Desk", "EventManpower$Panel", "FrontStatus$View",
           "IndustryUi$Panel", "ManpowerSupport$Choice", "WorldTensionDisplay$Meter")
MARCH = ".method static settleMarch(II)V"
PRIVATE = ".method private static settleMarch(II)V"


def sources(tmp):
    yield from build_v399s60.sources(tmp)
    yield Path(__file__).resolve().parents[1] / "src/v399s61-perf/LightCache399s61.java"


def bridge(registers, call, boolean=False):
    def transform(body):
        code = [op for _, op in operations(normalize(body))
                if op not in (".prologue", ".end param") and not op.startswith(".param ")]
        header = f".registers {registers}"
        stub = ["const/4 v0, 0x0", "return v0"] if boolean else ["return-void"]
        tail = ["const/4 v0, 0x1", "return v0"] if boolean else stub
        target = [call] + tail
        # With exactly two registers and two static int parameters, p0/p1 alias v0/v1.
        if registers == 2:
            code = [op.replace("{v0, v1}", "{p0, p1}") for op in code]
        if code[:1] != [header] or code[1:] not in (stub, target):
            raise ValueError("Unexpected register count or bridge body for " + call)
        return "\n".join("    " + op for op in [header] + target)
    return transform


def patch_combat(body):
    require_hook(body, ".registers 12")
    require_hook(body, ":goto_33")
    # The native loop delegates resolve(List, int) through TurnRecovery.
    call = f"invoke-static {{v6, v4}}, {P}TurnRecovery;->resolveAnimated(Ljava/util/List;I)V"
    require_hook(body, call)
    head = ["invoke-interface {v7}, Ljava/util/Iterator;->hasNext()Z",
            "move-result v8", "if-nez v8, :cond_75"]
    tail = [call, "goto :goto_33", ":cond_75"]
    # v8 is dead on iterator exhaustion. v6 stays the list and v4 the province.
    hook = f"invoke-static {{v8, v4}}, {WAR}->shouldResolveCombatProvince(II)Z"
    guard = [f"sget v8, {P}Game_Calendar;->TURN_ID:I", hook,
             "move-result v8", "if-eqz v8, :goto_33"]
    mark = f"invoke-static {{v8, v4}}, {WAR}->markCombatProvinceResolved(II)V"
    after = head + guard + [call, guard[0], mark] + tail[1:]
    body = replace_block(body, head + tail, after)
    return require_hook(require_hook(body, hook), mark)


GAME = f"sget-object v2, {P}CFG;->game:{P}Game;"
CONSTRUCT = [GAME, f"invoke-virtual {{v2, v1}}, {P}Game;->getCiv(I){P}Civilization;",
             "move-result-object v2", f"invoke-virtual {{v2}}, {P}Civilization;->runConstruction()V"]


TURN = f"sget v2, {P}Game_Calendar;->TURN_ID:I"
CHECK_CIV = f"invoke-static {{v2, v1}}, {SCHED}->shouldRunConstructionForCiv(II)Z"
MARK_CIV = f"invoke-static {{v2, v1}}, {SCHED}->markConstructionDoneForCiv(II)V"
GUARDED_CONSTRUCT = ([TURN, CHECK_CIV, "move-result v2", "if-eqz v2, :s61_skip_construction"]
                     + CONSTRUCT + [TURN, MARK_CIV, ":s61_skip_construction"])


def construction_bridge(body):
    code = [op for _, op in operations(normalize(body)) if op != ".prologue"]
    target = [".registers 3", "const/4 v1, 0x1", ":s61_next", GAME,
              f"invoke-virtual {{v2}}, {P}Game;->getCivsSize()I", "move-result v2",
              "if-ge v1, v2, :s61_done"] + GUARDED_CONSTRUCT + [
              "add-int/lit8 v1, v1, 0x1", "goto :s61_next", ":s61_done",
              "const/4 v0, 0x1", "return v0"]
    if code not in ([".registers 1", "const/4 v0, 0x0", "return v0"], target):
        raise ValueError("Unexpected construction bridge")
    return "\n".join("    " + op for op in target)


def patch_construction(body):
    # v2 is reloaded on both paths before the next per-country operation.
    after = GUARDED_CONSTRUCT + [GAME]
    patched = replace_block(body, CONSTRUCT + [GAME], after)
    return require_hook(require_hook(patched, CHECK_CIV), MARK_CIV)


def patch_selection(body):
    require_hook(body, ".registers 3")
    field = P + "FieldTouch;"
    states = P + "Game_Action$TurnStates;"
    head = [f"sget-boolean v0, {field}->restored:Z", "if-nez v0, :cond_b",
            f"invoke-static {{}}, {field}->context()Z", "move-result v0"]
    tail = ["return-void", ":cond_b", "const/4 v0, 0x0",
            f"sput-boolean v0, {field}->armyTarget:Z", f"invoke-static {{}}, {field}->cancel()V"]
    hook = f"invoke-static {{}}, {ENGINE}->isHudDisplayReady()Z"
    # Restores always take the original cleanup path. All exits to :cond_b
    # overwrite v0 before use and reload both comparison registers.
    guard = ["if-nez v0, :s61_keep", f"sget-object v0, {P}CFG;->gameAction:{P}Game_Action;",
             "if-eqz v0, :cond_b", f"invoke-virtual {{v0}}, {P}Game_Action;->getActiveTurnState(){states}",
             "move-result-object v0", f"sget-object v1, {states}->INPUT_ORDERS:{states}",
             "if-eq v0, v1, :cond_b", hook, "move-result v0", "if-eqz v0, :cond_b",
             f"sget-object v0, {field}->game:{P}Game;", f"sget-object v1, {P}CFG;->game:{P}Game;",
             "if-ne v0, v1, :cond_b", f"sget v0, {field}->civ:I", "if-lez v0, :cond_b",
             f"invoke-static {{}}, {ENGINE}->hudRosterCountry()I", "move-result v1",
             "if-ne v0, v1, :cond_b", ":s61_keep"]
    body = replace_block(body, head + ["if-eqz v0, :cond_b"] + tail, head + guard + tail)
    return require_hook(require_hook(body, hook), ":s61_keep")


PATCHES = {
    "HourlyWarfare399s60": [
        ("private static invokeSettleMarch(II)V",
         bridge(2, f"invoke-static {{p0, p1}}, {P}PhaseSettlement;->settleMarch(II)V")),
        ("private static invokeDivisionCombatAdvance()V",
         bridge(0, f"invoke-static {{}}, {P}DivisionCombat;->advance()V")),
    ],
    "HourlyScheduler399s57": [("private static invokeNativeConstruction()Z", construction_bridge)],
    "DivisionCombat": [("static advance()V", patch_combat)],
    "Turn_NewTurn": [("protected static doAction()V", patch_construction)],
    "FieldTouch": [("static reconcile()V", patch_selection)],
}


def patch(host, text):
    if host == "PhaseSettlement":
        headers = [op for _, op in operations(text)
                   if op.startswith(".method ") and op.endswith(" settleMarch(II)V")]
        if headers not in ([PRIVATE], [MARCH]):
            raise ValueError("Unexpected settleMarch declaration")
        text = text.replace(PRIVATE + "\n", MARCH + "\n")
        require_hook(text, MARCH)
        return method_patch(text, MARCH[8:], build_v399s60.patch_march)
    if host in DISPLAY:
        return build_v399s60.STRING.sub(build_v399s60.daily_text, text)
    for signature, transform in PATCHES[host]:
        text = method_patch(text, signature, transform)
    return text


def overlay(smali):
    root = smali / PKG
    # s60 only accepts the original private declaration on first installation.
    phase = (root / "PhaseSettlement.smali").read_text(encoding="utf-8")
    if MARCH + "\n" not in phase:
        build_v399s60.overlay(smali)
    changes = {}
    for host in (*PATCHES, "PhaseSettlement", *DISPLAY):
        path = root / (host + ".smali")
        text = path.read_text(encoding="utf-8")
        after = patch(host, text)
        if patch(host, after) != after:
            raise ValueError("Non-idempotent s61 patch: " + host)
        if after != text:
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
