#!/usr/bin/env python3
"""v399s43: inherit s42 and compile the gameplay and HUD modules."""
from pathlib import Path
import re
from tempfile import TemporaryDirectory

import build_v399s42 as old
from build_v399s39 import P, PKG

version = "v399s43"
prev = old.old.old.prev
SRC = Path(__file__).resolve().parents[1] / "src"
HUD = SRC / "v399s43-hud"


def sources(tmp):
    yield from prev.sources(tmp)
    for directory in (SRC / "v399s43-gameplay", HUD):
        yield from sorted(directory.rglob("*.java"))


def patch_touch(text):
    for event, host, rail, native in (
        ("touchDown", "protected final actionDown", "begin", "Ui394;->down"),
        ("touchUp", "private actionUp399s6bBase", "up", "UiControls397p;->release"),
    ):
        header = f".method {host}(III)V\n    .registers 5\n"
        if text.count(header) != 1:
            raise ValueError(f"Unexpected Touch.{host} signature or registers")
        start = text.index(header) + len(header)
        body = text[start:text.index("\n.end method", start)]
        reset = f"    invoke-static {{}}, {P}Touch;->resetAllModes()V\n" if rail == "up" else ""
        anchor = (f"    invoke-static {{p1, p2, p3}}, {P}RailTouch399s39;->{rail}(III)Z\n"
                  "    move-result v0\n"
                  f"    if-eqz v0, :rail39_{rail}\n"
                  + reset + f"    return-void\n    :rail39_{rail}\n")
        resume = f"    invoke-static {{p1, p2, p3}}, {P}{native}(III)Z\n"
        # Only the primary pointer owns HUD state. Both Touch hosts return void.
        label = f":hud43_{event}"
        marker = f"HudRoot399s43;->{event}("
        gate = (f"    if-nez p3, {label}\n"
                f"    invoke-static {{p1, p2}}, {P}{marker}II)Z\n"
                "    move-result v0\n"
                f"    if-eqz v0, {label}\n"
                + reset + f"    return-void\n    {label}\n")
        if body.count(anchor) != 1 or body.count(resume) != 1:
            raise ValueError(f"Unexpected Touch.smali hook for {event}")
        if marker in text or label in text:
            if text.count(marker) != 1 or text.count(label) != 3 or anchor + gate + resume not in body:
                raise ValueError(f"Partial or duplicate HUD hook for {event}")
            continue
        pos = start + body.index(anchor + resume) + len(anchor)
        text = text[:pos] + gate + text[pos:]
    return text


BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def patch_host(text, host):
    signature = {
        "Hud390": f"begin({BATCH})V",
        "EndTurn325": f"sync({P}MenuManager;)V",
        "RTS": "updateTime()V",
    }[host]
    matches = list(re.finditer(
        rf"(?ms)^\.method (?:[\w-]+ )*static (?:[\w-]+ )*{re.escape(signature)}\n"
        r"([ \t]+\.(registers|locals) (\d+)\n)(.*?)^\.end method$", text))
    if len(matches) != 1:
        raise ValueError(f"Expected one static {host}.{signature}")
    match = matches[0]
    body = match[4]
    locals_count = int(match[3]) - int(match[2] == "registers" and host != "RTS")
    offset = 0
    if host == "Hud390":
        # Use the verified receiver of the last batch operation, even if D8
        # moved the argument or reused its original parameter slot.
        receivers = re.findall(
            rf"invoke-virtual(?:/range)? \{{([pv]\d+)[, ][^}}]*\}}, {BATCH}->setColor\(FFFF\)V",
            body)
        if body.count("    return-void\n") != 1 or len(receivers) != 1:
            raise ValueError("Unexpected Hud390.begin epilogue")
        reg = receivers[0]
        if reg != "p0" and (reg[0] != "v" or int(reg[1:]) > locals_count):
            raise ValueError("Invalid Hud390 batch register")
        offset = body.index("    return-void\n")
        hook = f"    invoke-static/range {{{reg} .. {reg}}}, {P}HudRoot399s43;->draw({BATCH})V\n"
        marker = "HudRoot399s43;->draw("
        tail = body.split("->setColor(FFFF)V\n", 1)[-1].replace(hook, "")
        if [line.strip() for line in tail.splitlines()
                if line.strip() and not line.strip().startswith((".", "#"))] != ["return-void"]:
            raise ValueError("Unexpected operations after Hud390 batch setup")
    elif host == "EndTurn325":
        # Reuse the actual virtual method owner emitted by D8.
        visible = re.findall(r"invoke-virtual \{[^}]+\}, (L[^;\n]+;->setVisible\(Z\)V)", body)
        hide = f"{P}EndTurn325;->hideOriginal({P}MenuManager;Z)V"
        if not 2 <= locals_count <= 15 or len(set(visible)) != 1 or hide not in body:
            raise ValueError("Unexpected EndTurn325.sync registers or visibility calls")
        marker = "HudRoot399s43;->suppressLegacyTurnButton()Z"
        hook = f"""    invoke-static {{}}, {P}{marker}
    move-result v0
    if-eqz v0, :hud43_legacy
    const/4 v1, 0x0
    sget-object v0, {P}EndTurn325;->panel:{P}EndTurn325;
    if-eqz v0, :hud43_original
    invoke-virtual {{v0, v1}}, {visible[0]}
    :hud43_original
    sput-boolean v1, {P}EndTurn325;->placed:Z
    invoke-static {{p0, v1}}, {hide}
    return-void
    :hud43_legacy
"""
    else:
        marker = "Clock399s43;->syncState()Z"
        advance = f"invoke-virtual {{v0}}, {P}Game_Action;->tryToTakeNexTurn()V"
        if locals_count != 6 or advance not in body or "->pauseClock()Z" not in body:
            raise ValueError("Unexpected RTS.updateTime dispatch")
        # Keep native timing for TURN_ACTIONS and loading. No float branch.
        hook = f"""    invoke-static {{}}, {P}{marker}
    move-result v0
    if-nez v0, :hud43_ready
    invoke-static {{}}, {P}Clock399s43;->allowNativeTiming()Z
    move-result v0
    if-nez v0, :hud43_native
    return-void
    :hud43_ready
    invoke-static {{}}, {P}RTS;->addTime()Z
    move-result v0
    if-eqz v0, :hud43_frozen
    sget-object v0, Lcom/badlogic/gdx/Gdx;->graphics:Lcom/badlogic/gdx/Graphics;
    invoke-interface {{v0}}, Lcom/badlogic/gdx/Graphics;->getDeltaTime()F
    move-result v0
    goto :hud43_tick
    :hud43_frozen
    const/4 v0, 0x0
    :hud43_tick
    invoke-static {{v0}}, {P}Clock399s43;->update(F)Z
    move-result v0
    if-eqz v0, :hud43_done
    invoke-static {{}}, {P}RTS;->resetTime()V
    invoke-static {{}}, {P}NavalAlerts386;->pauseClock()Z
    move-result v0
    if-eqz v0, :hud43_advance
    invoke-static {{}}, {P}Clock399s43;->onTurnRejected()V
    return-void
    :hud43_advance
    sget-object v0, {P}CFG;->gameAction:{P}Game_Action;
    sget v1, {P}Game_Calendar;->TURN_ID:I
    {advance}
    sget v2, {P}Game_Calendar;->TURN_ID:I
    if-gt v2, v1, :hud43_accepted
    invoke-static {{}}, {P}Clock399s43;->onTurnRejected()V
    return-void
    :hud43_accepted
    invoke-static {{}}, {P}Clock399s43;->afterDispatch()V
    :hud43_done
    return-void
    :hud43_native
"""
    if marker in body or ":hud43_" in body:
        expected = offset - len(hook) if host == "Hud390" else 0
        if body.count(marker) != 1 or not body.startswith(hook, expected):
            raise ValueError(f"Partial or duplicate {host} hook")
        return text
    pos = match.start(4) + offset
    return text[:pos] + hook + text[pos:]


def patch_lifecycle(text, host):
    # Game.update bypasses RTS.updateTime both outside a game and while paused.
    # Native new/load paths call RTS.reset even for a same-date reload.
    if host == "Game":
        header = ".method public final update()V\n    .registers 2\n"
        target = "syncState()Z"
    else:
        header = ".method protected static final reset()V\n    .registers 1\n"
        target = "reset()V"
    if text.count(header) != 1:
        raise ValueError(f"Unexpected {host} lifecycle method")
    start = text.index(header) + len(header)
    body = text[start:text.index("\n.end method", start)]
    hook = f"    invoke-static {{}}, {P}Clock399s43;->{target}\n"
    if hook.strip() in body:
        if not body.startswith(hook) or body.count(hook.strip()) != 1:
            raise ValueError(f"Partial or duplicate {host} lifecycle hook")
        return text
    return text[:start] + hook + text[start:]


def patch_rest(text):
    div = P + "DivisionModel$Division;"
    res = P + "DivisionModel$Resources;"
    header = f".method static replenish({P}DivisionModel$State;{res})V\n    .registers 12\n"
    if text.count(header) != 1:
        raise ValueError("Unexpected DivisionModel.replenish registers")
    start = text.index(header) + len(header)
    body = text[start:text.index("\n.end method", start)]
    # p1 = v11. Preserve v2:v3 (cap), v4:v5 (current), and v8 (supplied).
    anchor = (f"    invoke-static {{v6, v7}}, {P}Recovery399s25;->normal(D)D\n\n"
              "    move-result-wide v6\n\n"
              f"    invoke-static {{v0, v6, v7}}, {P}Logistics399s36;->recovery({div}D)D\n"
              "    move-result-wide v6\n")
    hook = (f"    invoke-static {{v0, p1, v6, v7}}, {P}RestBridge43;->gain({div}{res}D)D\n"
            "    move-result-wide v6\n")
    if body.count(anchor) != 1 or body.count("Recovery399s25;->skipNormal(") != 1:
        raise ValueError("Unexpected ordinary recovery path")
    tail = body.split(anchor)[1]
    installed = "RestBridge43;->" in body
    if installed and (body.count("RestBridge43;->") != 1 or not tail.startswith(hook)):
        raise ValueError("Partial or duplicate ordinary recovery hook")
    if not tail.removeprefix(hook).lstrip().startswith("add-double/2addr v4, v6\n"):
        raise ValueError("Unexpected stability accumulation")
    pos = start + body.index(anchor) + len(anchor)
    return text if installed else text[:pos] + hook + text[pos:]


def overlay(smali):
    old.old.overlay(smali)
    path = smali / PKG / "DivisionModel.smali"
    path.write_text(patch_rest(path.read_text(encoding="utf-8")), encoding="utf-8")
    for host in ("Game", "RTS"):
        path = smali / PKG / (host + ".smali")
        path.write_text(patch_lifecycle(path.read_text(encoding="utf-8"), host), encoding="utf-8")
    for host in ("Hud390", "EndTurn325", "RTS"):
        path = smali / PKG / (host + ".smali")
        path.write_text(patch_host(path.read_text(encoding="utf-8"), host), encoding="utf-8")
    hud = (smali / PKG / "HudRoot399s43.smali").read_text(encoding="utf-8").splitlines()
    for event in ("touchDown", "touchUp"):
        if hud.count(f".method public static {event}(II)Z") != 1:
            raise ValueError(f"Expected one public static HudRoot399s43.{event}(II)Z")
    path = smali / PKG / "Touch.smali"
    path.write_text(patch_touch(path.read_text(encoding="utf-8")), encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
