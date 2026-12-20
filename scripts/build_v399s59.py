#!/usr/bin/env python3
"""v399s59: stabilize midnight controls, trim the legacy HUD and retheme panels."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s58
from build_v399s56 import BATCH, ENGINE, MENU, P, PKG
from build_v399s58 import prev, sources

version = "v399s59"
PANELS = ("Board400", "DipView400", "LawView400", "ArmyView400",
          "TradeDeskView400", "CountryPanelChrome399s9", "CountryPanelRenderer399s9")
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
LABEL = ":s59_skip_legacy_top_tail"
TRIM = ["move-object/from16 v2, p0",
        f"invoke-static {{v2, v5}}, {P}HudRoot399s43;->trimLegacyTopLeftWidth({MENU}I)I",
        "move-result v5"]
SKIP = [f"invoke-static {{}}, {ENGINE}->hideLegacyTurnClock()Z",
        "move-result v1", f"if-nez v1, {LABEL}"]


def normalize(line):
    line = " ".join(line.partition("#")[0].split())
    return re.sub(r"\s*([{},]|\.\.)\s*", r"\1", line)


def patch_draw(code, insert):
    def unique(*block):
        block = list(map(normalize, block))
        hits = [i for i in range(len(code)) if code[i:i + len(block)] == block]
        if len(hits) != 1:
            raise ValueError(f"Expected one {block}, got {len(hits)}")
        return hits[0]

    # The following top_left load overwrites v2, so reuse it for high p0.
    layout = re.fullmatch(r"\.registers (\d+)", code[0]) if code else None
    if not layout or int(layout[1]) < 20:
        raise ValueError("Unexpected Menu_InGame.drawLegacy48 register layout")
    image = f"invoke-virtual/range {{v1 .. v6}}, {P}Image;->"
    add = "add-int v5, v2, v3"
    top = f"sget v2, {P}Images;->top_left:I"
    draw2 = image + f"draw2({BATCH}IIII)V"
    shadow = f"sget v1, {P}Images;->top_left2_sha:I"
    end = image + f"draw({BATCH}IIZZ)V"
    overwrite = f"sget v1, {P}Images;->top_left_extra:I"
    patched = normalize(TRIM[1]) in code
    trim, skip, label = (TRIM, SKIP, [LABEL]) if patched else ([], [], [])
    a = unique(add, *trim, top)
    b = unique(draw2, *skip, shadow)
    c = unique(end, *label, overwrite)
    if not a < b < c:
        raise ValueError("Unexpected legacy top bar order")
    if patched:
        unique(TRIM[1])
        unique(SKIP[0])
        unique(SKIP[2])
        unique(LABEL)
    else:
        if any(LABEL in op for op in code):
            raise ValueError("Partial legacy tail patch")
        insert(a + 1, TRIM)
        insert(b + 1, SKIP)
        insert(c + 1, [LABEL])


def patch_colors(host, code, insert):
    store = re.compile(r"sput-object (v\d+)," + re.escape(P + host + ";->")
                       + r"[^:]+:" + re.escape(COLOR))
    count = 0
    for i, op in enumerate(code):
        match = store.fullmatch(op)
        if not match:
            continue
        reg = match[1]
        hook = f"invoke-static {{{reg}}}, {P}HudSkin399s43;->rethemeColor({COLOR})V"
        if int(reg[1:]) > 15:
            hook = hook.replace("invoke-static", "invoke-static/range").replace(
                "{" + reg + "}", f"{{{reg} .. {reg}}}")
        done = code[i - 1] == normalize(hook)
        producer = code[i - 1 - int(done)]
        if not re.fullmatch(r"invoke-direct(?:/range)?\{" + reg + r"(?:,|\.\.)[^}]*\},"
                            + re.escape(COLOR) + r"-><init>\([^)]*\)V", producer):
            raise ValueError("Unexpected Color producer: " + producer)
        if not done:
            insert(i, [hook])
        count += 1
    if not count:
        raise ValueError("No panel colors in " + host)


def patch(host, text):
    signature = {"ArmyDesk": "static dock()Z", "MapRail": "static sync()V",
                 "Menu_InGame": f"private drawLegacy48({BATCH}IIZ)V"}.get(
                     host, "static constructor <clinit>()V")
    header = r"[ \t]+".join(map(re.escape, signature.split()))
    pattern = rf"(?ms)^[ \t]*\.method[ \t]+{header}[ \t]*\r?\n(.*?)^[ \t]*\.end[ \t]+method\b"
    matches = list(re.finditer(pattern, text))
    if len(matches) != 1:
        raise ValueError(host + " unexpected method count: " + signature)
    start, stop = matches[0].span(1)
    lines = text[start:stop].splitlines(keepends=True)
    ops = [(i, normalize(line)) for i, line in enumerate(lines)]
    rows, code = zip(*[(i, op) for i, op in ops if op and not op.startswith(".line ")])
    code = list(code)
    edits = {}
    newline = "\r\n" if "\r\n" in text else "\n"

    def insert(index, block):
        edits[rows[index]] = ["    " + op + newline for op in block]

    def redirect(old, new):
        before = normalize(f"invoke-static {{}}, {P}{old}")
        after = f"invoke-static {{}}, {ENGINE}->{new}"
        if code.count(before) + code.count(normalize(after)) != 1:
            raise ValueError(host + " unexpected call count: " + old)
        if before in code:
            row = rows[code.index(before)]
            lines[row] = lines[row].replace(P + old, ENGINE + "->" + new)

    if host in ("ArmyDesk", "MapRail"):
        redirect("FrontRoster;->country()I", "hudRosterCountry()I")
        if host == "MapRail":
            redirect("DivisionTouch;->inputReady()Z", "isHudDisplayReady()Z")
    elif host == "Menu_InGame":
        patch_draw(code, insert)
    elif host in PANELS:
        patch_colors(host, code, insert)
    else:
        raise ValueError(host)
    for row in sorted(edits, reverse=True):
        lines[row:row] = edits[row]
    return text[:start] + "".join(lines) + text[stop:]


def overlay(smali):
    build_v399s58.overlay(smali)
    changes = {}
    for host in ("ArmyDesk", "MapRail", "Menu_InGame") + PANELS:
        path = smali / PKG / (host + ".smali")
        text = path.read_text(encoding="utf-8")
        after = patch(host, text)
        if patch(host, after) != after:
            raise ValueError("Non-idempotent s59 patch: " + host)
        if after != text:
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
