"""Rail visibility and supply refresh hooks for the v399s9 smali tree."""
import re
from pathlib import Path

from v399s13_supply_ai import PKG, P, method

OPT = P + "MapSupplyOpt399s14;->"
RULES = P + "SupplyRules;->"


def patch_block(body, original, patched):
    """Require exactly one original block or one complete installed block."""
    installed = OPT in body
    expected = patched if installed else original
    pattern = r"(?m)^    " + r"\n(?:[ \t]*\n)*    ".join(map(re.escape, expected)) + "$"
    hits = list(re.finditer(pattern, body))
    if len(hits) != 1 or body.count(OPT) != sum(OPT in op for op in expected):
        raise ValueError("Unexpected map/supply hook context: " + original[0])
    if installed:
        return body
    return body[:hits[0].start()] + "    " + "\n    ".join(patched) + body[hits[0].end():]


def draw(body):
    # Both mode() paths converge here. Keep v11 for the original zoom and flow tests.
    if f"invoke-static {{}}, {P}HubSupply;->mode()Z" not in body:
        raise ValueError("Missing HubSupply.mode in Rail361.draw")
    start = ["move v11, v0", "goto :goto_1d", ":catch_1b", "nop",
             "const/4 v11, 0x0", ":goto_1d"]
    return patch_block(body, start, [
        *start,
        f"invoke-static {{v11}}, {OPT}shouldDrawRailroads(Z)Z",
        "move-result v0",
        "if-nez v0, :s14_draw_rails",
        "return-void",
        ":s14_draw_rails",
    ])


def ensure(body):
    # v0 holds the monitor. All early exits must go through :cond_33.
    march = [":cond_2a", f"invoke-static {{}}, {P}MarchSupply386;->apply()Z",
             "move-result v1"]
    supplied = f"sget-object v2, {RULES}supplied:[Z"
    refresh = f"invoke-static {{}}, {RULES}refresh()V"
    turn = f"sget v1, {P}Game_Calendar;->TURN_ID:I"
    original = ["if-eq v1, v2, :cond_33", *march, "if-nez v1, :cond_33",
                refresh, ":try_end_33"]
    return patch_block(body, original, [
        "if-ne v1, v2, :cond_2a",
        supplied,
        f"invoke-static {{v2}}, {OPT}canReuseSupply([Z)Z",
        "move-result v2",
        "if-nez v2, :cond_33",
        *march,
        "if-eqz v1, :s14_schedule",
        turn,
        # MarchSupply386.apply() requires dirty and update() clears it on success.
        f"sget-boolean v2, {RULES}dirty:Z",
        "if-nez v2, :s14_refresh",
        supplied,
        f"invoke-static {{v1, v2}}, {OPT}acceptMarchSupply(I[Z)Z",
        "move-result v2",
        "if-nez v2, :cond_33",
        "goto :s14_refresh",
        ":s14_schedule",
        turn,
        # v399s9 invalidate() sets dirty without requesting an immediate refresh.
        f"sget-boolean v2, {RULES}dirty:Z",
        "if-nez v2, :s14_refresh",
        supplied,
        "if-eqz v2, :s14_missing",
        "array-length v2, v2",
        "goto :s14_check",
        ":s14_missing",
        "const/4 v2, 0x0",
        ":s14_check",
        f"invoke-static {{v1, v2}}, {OPT}shouldSkipSupplyRebuild(II)Z",
        "move-result v2",
        "if-eqz v2, :s14_refresh",
        "const/4 v2, 0x0",
        f"sput-boolean v2, {RULES}dirty:Z",
        f"sput v1, {RULES}cachedTurn:I",
        "goto :cond_33",
        ":s14_refresh",
        f"invoke-static {{v1}}, {OPT}runSupplyRefresh(I)V",
        ":try_end_33",
    ])


def reset(body):
    start = re.search(r"(?m)^    (:try_start_\w+)$", body)
    if not start:
        raise ValueError("Missing protected block in SupplyRules.reset")
    return patch_block(body, [start[1]], [
        start[1],
        f"invoke-static {{}}, {OPT}resetSupplySchedule()V",
    ])


def enter(body):
    start = ".registers 1"
    check = f"invoke-static {{}}, {RULES}ensure()V"
    # A clean same-turn cache would otherwise bypass the refresh decision.
    return patch_block(body, [start, check], [
        start,
        f"invoke-static {{}}, {OPT}requestImmediateRefresh()V",
        f"invoke-static {{}}, {RULES}invalidate()V",
        check,
    ])


def expose_refresh(text):
    # The same-package Java wrapper is compiled against stubs generated after this patch.
    pattern = r"(?m)^\.method (?:private )?static refresh\(\)V$"
    updated, count = re.subn(pattern, ".method static refresh()V", text)
    if count != 1:
        raise ValueError("Unexpected SupplyRules.refresh declaration")
    return updated


def apply(smali_dir: str):
    root = Path(smali_dir) / PKG
    changes = {}
    for name, signature, edit in (
        ("Rail361", "draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V", draw),
        ("SupplyRules", "ensure()V", ensure),
        ("SupplyRules", "reset()V", reset),
        ("SupplyView", "enter()V", enter),
    ):
        path = root / (name + ".smali")
        original = changes[path] if path in changes else path.read_text(encoding="utf-8")
        updated = method(original, re.escape(signature), edit)
        if method(updated, re.escape(signature), edit) != updated:
            raise ValueError("Non-idempotent patch: " + name)
        if edit is ensure:
            updated = expose_refresh(updated)
        if updated != original:
            changes[path] = updated
    for path, updated in changes.items():
        path.write_text(updated, encoding="utf-8", newline="\n")
