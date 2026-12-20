#!/usr/bin/env python3
"""v399s56: stabilize HUD country selection, report gates and top backgrounds."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s55
from build_v399s55 import ENGINE, P, PKG, method_patch, prev, sources

version = "v399s56"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
MENU = P + "SliderMenu;"


def operations(body):
    return [(i, " ".join(line.split())) for i, line in enumerate(body.split("\n"))
            if line.strip() and not line.lstrip().startswith(".line ")]


def require_hook(body, hook, expected=1):
    count = sum(op == hook for _, op in operations(body))
    if count != expected:
        raise ValueError(f"Expected {expected} occurrences of {hook}, found {count}")
    return body


def replace_block(body, before, after):
    # Ignore debug line numbers and spacing, but never cross an unexpected label.
    lines = body.split("\n")
    ops = operations(body)
    code = [op for _, op in ops]

    def matches(block):
        return [i for i, op in enumerate(code)
                if op == block[0] and code[i:i + len(block)] == block]

    original, patched = matches(before), matches(after)
    if not original and len(patched) == 1:
        return body
    if len(original) != 1 or patched:
        raise ValueError("Unexpected smali block: " + before[0])
    start = original[0]
    end = start + len(before) - 1
    lines[ops[start][0]:ops[end][0] + 1] = ["    " + op for op in after]
    return "\n".join(lines)


def patch_sync(body):
    lookup = [f"sget-object v1, {P}CFG;->game:{P}Game;",
              f"invoke-virtual {{v1}}, {P}Game;->getCurrentCiv(){P}Civilization;",
              "move-result-object v1"]
    guard = ["if-nez v1, :cond_21", "goto :goto_4e", ":cond_21"]
    before = lookup + guard + lookup + [
        f"invoke-virtual {{v1}}, {P}Civilization;->getCivID()I", "move-result v1"]
    hook = f"invoke-static {{}}, {ENGINE}->hudPlayerCiv()I"
    return require_hook(replace_block(body, before, [hook, "move-result v1"]), hook)


def patch_roster(body):
    hook = f"invoke-static {{}}, {ENGINE}->hudRosterCountry()I"
    before = [f"invoke-static {{}}, {P}FrontRoster;->country()I"]
    return require_hook(replace_block(body, before, [hook]), hook)


def patch_reports(body):
    show = f"invoke-static {{}}, {P}RTS;->showReport()Z"
    pause = f"sget-boolean v2, {P}RTS;->PAUSE:Z"
    for check, paused, skip in (("7ec", "7e8", "8a1"), ("1188", "1184", "123d")):
        head = [f"invoke-static {{}}, {P}RTS;->isEnabled()Z", "move-result v2",
                f"if-eqz v2, :cond_{check}"]
        report = [show, "move-result v2"]
        tail = [f"if-eqz v2, :cond_{skip}", f":cond_{check}"]
        before = head + [pause, f"if-nez v2, :cond_{paused}"] + report + [
            f"if-nez v2, :cond_{check}", f":cond_{paused}", pause] + tail
        body = replace_block(body, before, head + report + tail)
    return require_hook(body, show, 2)


def patch_top(body):
    draw = f"{P}IndustryUi;->topBackground({BATCH}IIII)V"
    hud = f"{P}HudRoot399s43;->"
    for call, hook in (
        (f"invoke-static {{v1, v7, v2, v10, v11}}, {draw}",
         [f"invoke-static {{v0, v7, v10}}, {hud}trimTopBarWidth({MENU}II)I",
          "move-result v10"]),
        (f"invoke-static {{v1, v7, v10, v2, v11}}, {draw}",
         [f"invoke-static {{v0, v7, v10, v2}}, {hud}trimOverflowBarWidth({MENU}III)I",
          "move-result v2", "if-lez v2, :cond_f3"]),
    ):
        require_hook(body, call)
        ops = operations(body)
        code = [op for _, op in ops]
        index = code.index(call)
        if hook[0] not in code:
            lines = body.split("\n")
            pos = ops[index][0]
            lines[pos:pos] = ["    " + op for op in hook]
            body = "\n".join(lines)
        elif index < len(hook) or code[index - len(hook):index] != hook:
            raise ValueError("Conflicting top background hook")
        require_hook(body, hook[0])
    return body


PATCHES = {
    "Hoi4Hud": ("static sync()V", patch_sync),
    "Desk348": ("static observer()I", patch_roster),
    "FormationDockUi": ("static prepareEmpty(I)Z", patch_roster),
    "Game_Action": ("private timedBody_turnMoves()V", patch_reports),
    "AdaptiveUi": (f"private static drawTop({MENU}{BATCH}II)V", patch_top),
}


def overlay(smali):
    build_v399s55.overlay(smali)
    changes = {}
    for name, (signature, patch) in PATCHES.items():
        path = smali / PKG / (name + ".smali")
        text = path.read_text(encoding="utf-8")
        after = method_patch(text, signature, patch)
        if method_patch(after, signature, patch) != after:
            raise ValueError("Non-idempotent s56 patch: " + name)
        if after != text:
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
