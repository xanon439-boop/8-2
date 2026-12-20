#!/usr/bin/env python3
"""v399s54: seamless RTS transitions, bounded move draining and larger alerts."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s53 as old
from build_v399s53 import P, PKG, method_patch, prev, sources

version = "v399s54"
ENGINE = f"{P}ClausewitzEngine399s50;"
ACTION = f"{P}Game_Action;"
STATE = f"{P}Game_Action$TurnStates;"
TIMING = f"{P}TurnTiming;"
MENU = f"{P}CFG;->menuManager:{P}MenuManager;"
MAP = f"{P}CFG;->map:{P}AoCMap;"
GAME = f"{P}CFG;->game:{P}Game;"
APP = "Lcom/badlogic/gdx/Gdx;->app:Lcom/badlogic/gdx/Application;"


def guard(text, reg, label, block, following, count=1, existing=False):
    """Require exact instructions, including the overwrite at the join."""
    sep = r"\n+    "
    pattern = r"^    " + sep.join(map(re.escape, block))
    tail = sep.join(map(re.escape, following))
    matches = list(re.finditer(pattern + "$", text, re.M))
    if len(matches) != count:
        raise ValueError(f"{label}: expected {count} blocks, found {len(matches)}")
    for i, match in reversed(list(enumerate(matches))):
        target = ":" + (label if count == 1 else f"{label}_{i}")
        gate = (f"    invoke-static {{}}, {ENGINE}->isSeamlessRtsTurn()Z\n\n"
                f"    move-result {reg}\n\n    if-nez {reg}, {target}\n\n")
        end = "" if existing else "\n\n    " + target
        left, right = text[:match.start()], text[match.end():]
        patched = left.endswith(gate)
        if patched and not right.startswith(end):
            raise ValueError(target)
        suffix = right[len(end):] if patched else right
        if not re.match(sep + tail + "$", suffix, re.M):
            raise ValueError("Unexpected fallthrough " + target)
        if not existing and text.count(target) != (2 if patched else 0):
            raise ValueError("Conflicting label " + target)
        if not patched:
            text = left + gate + match.group() + end + right
    return text


def patch_reports(body):
    start = "    :array_74\n    .array-data 1\n"
    end = "    .end array-data"
    before = start + "        0x1t\n" * 6 + "        0x0t\n" + end
    after = start + "        0x0t\n" * 7 + end
    if body.count(before) + body.count(after) != 1 or "->SHOW_REPORT:[Z" not in body:
        raise ValueError("RTS.SHOW_REPORT")
    return body.replace(before, after)


def patch_dim(body):
    return guard(body, "v0", "skip_rto_dim54", [
        f"sget-object v0, {P}CFG;->gameAction:{ACTION}",
        f"invoke-virtual {{v0}}, {ACTION}->getActiveTurnState(){STATE}",
        "move-result-object v0",
        f"sget-object v1, {STATE}->LOAD_AI_RTO:{STATE}",
        "if-eq v0, v1, :cond_7a",
    ], [f"sget-object v0, {MENU}"])


def shaders(reg):
    return [
        f"sget-object {reg}, {MAP}",
        f"invoke-virtual {{{reg}}}, {P}AoCMap;->getMapBG(){P}Map_BG;",
        f"move-result-object {reg}",
        f"invoke-virtual {{{reg}}}, {P}Map_BG;->updateWorldMap_Shaders()V",
        f"invoke-static {{}}, {P}Game_Render;->updateRenderer()V",
    ]


def patch_actions(text):
    app = f"sget-object v6, {APP}"
    text = guard(text, "v6", "skip_ta_msg54", [
        f"sget-object v6, {MENU}",
        f"invoke-virtual {{v6, v3}}, {P}MenuManager;->setVisibleInGame_Messages(Z)V",
    ], [app])
    text = guard(text, "v6", "goto_240", shaders("v6") + [
        f"sget v6, {P}CFG;->FOG_OF_WAR:I",
        "const/4 v7, 0x2",
        "if-ne v6, v7, :cond_23b",
        f"sget-object v6, {GAME}",
        f"sget v7, {P}CFG;->PLAYER_TURNID:I",
        f"invoke-virtual {{v6, v7}}, {P}Game;->enableDrawCivlizationsRegions_Player(I)V",
        "goto :goto_240",
        ":cond_23b",
        f"sget-object v6, {GAME}",
        f"invoke-virtual {{v6}}, {P}Game;->enableDrawCivlizationsRegions_Players()V",
    ], [":cond_240", ":goto_240", app], existing=True)
    text = guard(text, "v1", "skip_ta_reg54", [
        f"sget-object v1, {GAME}",
        f"invoke-virtual {{v1}}, {P}Game;->disableDrawCivlizationsRegions_Players()V",
    ], [f"sget-object v1, {MAP}"])
    return guard(text, "v1", "skip_ta_shd54", shaders("v1"), [
        f"invoke-static {{}}, {P}Game_Render;->updateDrawMoveUnits()V",
        f"sget-object v1, {GAME}",
    ])


def patch_orders(body):
    return guard(body, "v0", "skip_orders54", [
        f"sget-object v0, {MENU}",
        f"invoke-virtual {{v0, v2}}, {P}MenuManager;->updateInGameRTO(Z)V",
    ], [f"invoke-static {{}}, {P}CFG;->isDesktop()Z", "move-result v0"])


def patch_camera(body):
    return guard(body, "v0", "skip_cam54", [
        f"sget-object v0, {MAP}",
        f"invoke-virtual {{v0}}, {P}AoCMap;->getMapCoordinates(){P}Map_Coordinates;",
        "move-result-object v0",
        f"sget-object v2, {P}CFG;->gameAction:{ACTION}",
        f"iget-object v2, v2, {ACTION}->currentMoveUnits:{P}MoveUnits_TurnData;",
        f"invoke-virtual {{v2, v1}}, {P}MoveUnits_TurnData;->getMoveUnits(I){P}Move_Units;",
        "move-result-object v1",
        f"invoke-virtual {{v1}}, {P}Move_Units;->getToProvinceID()I",
        "move-result v1",
        f"invoke-virtual {{v0, v1}}, {P}Map_Coordinates;->centerToProvinceID(I)V",
    ], [f"sget-object v0, {P}CFG;->viewsManager:{P}ViewsManager;"], count=4)


def patch_moves(body):
    before = f"""    .registers 2

    invoke-static {{}}, {TIMING}->move()V

    :try_start_3
    invoke-direct {{p0}}, {ACTION}->timedBody_turnMoves()V
    :try_end_6
    .catchall {{:try_start_3 .. :try_end_6}} :catchall_a

    invoke-static {{}}, {TIMING}->moveExit()V

    return-void

    :catchall_a
    move-exception v0

    invoke-static {{}}, {TIMING}->moveExit()V

    throw v0"""
    after = f"""    .registers 9

    invoke-static {{}}, {TIMING}->move()V
    :try_single54
    invoke-static {{}}, {ENGINE}->beginDrainMoves()Z
    move-result v7
    if-nez v7, :try_drain54
    invoke-direct {{p0}}, {ACTION}->timedBody_turnMoves()V
    :end_single54
    .catchall {{:try_single54 .. :end_single54}} :catch_timing54
    goto :exit54

    :try_drain54
    move-object v0, p0
    invoke-static {{}}, {ENGINE}->drainStartNanos()J
    move-result-wide v1
    const/4 v3, 0x0
    :drain_loop54
    invoke-virtual {{p0}}, {ACTION}->getActiveTurnState(){STATE}
    move-result-object v4
    invoke-virtual {{p0}}, {ACTION}->getCurrentMoveunits(){P}MoveUnits_TurnData;
    move-result-object v5
    invoke-static {{}}, {ENGINE}->snapshotFeedbackActive()Ljava/lang/Object;
    move-result-object v6
    invoke-direct {{p0}}, {ACTION}->timedBody_turnMoves()V
    add-int/lit8 v3, v3, 0x1
    invoke-static/range {{v0 .. v6}}, {ENGINE}->canContinueDrain({ACTION}JILjava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z
    move-result v7
    if-eqz v7, :drain_done54
    goto :drain_loop54
    :try_end_drain54
    .catchall {{:try_drain54 .. :try_end_drain54}} :catch_drain54

    :drain_done54
    invoke-static {{}}, {ENGINE}->endDrainMoves()V
    :exit54
    .catchall {{:drain_done54 .. :exit54}} :catch_timing54
    invoke-static {{}}, {TIMING}->moveExit()V
    return-void

    :catch_drain54
    move-exception v7
    :cleanup54
    invoke-static {{}}, {ENGINE}->endDrainMoves()V
    :cleanup_end54
    .catchall {{:cleanup54 .. :cleanup_end54}} :catch_timing54
    goto :rethrow54

    :catch_timing54
    move-exception v7
    :rethrow54
    invoke-static {{}}, {TIMING}->moveExit()V
    throw v7"""
    if body not in (before, after):
        raise ValueError("Unexpected Game_Action.turnMoves")
    return after


def patch_game(text):
    text = method_patch(text, "public endOfInputOrders()V", patch_orders)
    text = method_patch(text, "private timedBody_turnMoves()V", patch_camera)
    return method_patch(text, "public turnMoves()V", patch_moves)


def patch_alerts(body):
    for reg, small, large in (("v6", "48", "60"), ("v7", "36", "4c")):
        prefix = f"    const/16 {reg}, 0x"
        lines = body.splitlines()
        if lines.count(prefix + small) + lines.count(prefix + large) != 1:
            raise ValueError("syncAlertBar " + reg)
        body = re.sub("^" + prefix + small + "$", prefix + large, body, flags=re.M)
    return body


def patch_hud(text):
    signatures = re.findall(r"^\.method ([^\n]* syncAlertBar\([^\n]+)$", text, re.M)
    if len(signatures) != 1:
        raise ValueError("Hoi4Hud.syncAlertBar")
    return method_patch(text, signatures[0], patch_alerts)


def overlay(smali):
    old.overlay(smali)
    patches = {
        "RTS": lambda t: method_patch(t, "static constructor <clinit>()V", patch_reports),
        "Map_BG": lambda t: method_patch(t, "protected final updateWorldMap_Shaders()V", patch_dim),
        "Turn_Actions": patch_actions,
        "Game_Action": patch_game,
        "Hoi4Hud": patch_hud,
    }
    changes = {}
    for name, patch in patches.items():
        path = smali / PKG / (name + ".smali")
        text = path.read_text(encoding="utf-8")
        after = patch(text)
        if patch(after) != after:
            raise ValueError("Non-idempotent s54 patch: " + name)
        if after != text:
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
