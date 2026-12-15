"""Batch 3B-1. Patch the pinned baksmali layout only, staging all edits first."""
import hashlib
import re
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
SB = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
BOX = SB + "IIII"
MAP = P + "MapVisual399s16;->"
VIS = P + "Visual399s16;->"
POLISH = P + "GameUiPolish399s9;->"
PLATE = POLISH + "drawArmyCardPlate(" + BOX + COLOR + ")Z"
RECT = P + "IndustryUi$StockCard;->rect(" + BOX + COLOR + ")V"


def once(body, old, new):
    if body.count(old) != 1:
        raise ValueError("Expected one anchor: " + old)
    return body.replace(old, new)


def call(first, last, target, args=BOX):
    return f"invoke-static/range {{v{first} .. v{last}}}, {target}({args})V"


def fuel(body):
    # v6 (Top) is dead here. v7 (Reading), v8 and v9..v16 remain live.
    start = body.index("sget-object v5, " + P + "Decide358;->BACK:")
    end = body.index(":cond_92", body.index(RECT, body.index(RECT, start)+1))
    return body[:start] + f"""move v1, v9
    move v2, v10
    move v3, v11
    move v4, v12
    double-to-float v5, v15
    iget v6, v7, {P}FuelHud$Reading;->status:I
    {call(0, 6, VIS+'drawFuelGauge', BOX+'FI')}

    """ + body[end:]


def overlay(body):
    anchor = "invoke-static {}, " + P + "FormationDockUi;->beginFrame()V"
    batch = "iget-object v6, v1, " + P + "AoCGame;->oSB:" + SB
    draw = "invoke-virtual {v2, v6}, " + P + "MenuManager;->draw(" + SB + ")V"
    army = "invoke-static {}, " + P + "Army378;->beginFrame()V"
    if (not re.match(r"public render\(\)V\n    \.(?:registers 19|locals 18)\n", body)
            or len(re.findall(r"(?m)^\s*\.(?:registers|locals)\b", body)) != 1
            or body.count(anchor) != 1 or body.count(draw) != 1):
        raise ValueError("Unexpected menu draw order")
    # Startup and ledger change render elsewhere. Only read the live batch in v6.
    gap = "\n\n    "
    prefix = "\n    " + batch + gap
    tail = gap.join((anchor, army, draw)) + "\n"
    patched = prefix + "invoke-static {v6}, " + MAP + "drawScreenOverlay(" + SB + ")V" + gap + tail
    if "Visual399s16;" in body:
        if body.count("Visual399s16;") != 1 or body.count(patched) != 1:
            raise ValueError("Unexpected render overlay")
        return body
    return once(body, prefix + tail, patched)


def patch_all(smali_dir: Path) -> None:
    root = smali_dir / PKG
    if not root.is_dir():
        root = smali_dir
    staged = {}
    reports = []

    def edit(owner, name, digest, transform, hook, clone=None, expected=1):
        path = root / (owner + ".smali")
        label = owner + "." + (clone or name)
        if path not in staged:
            staged[path] = path.read_bytes().decode("utf-8")
        raw = staged[path]
        nl = "\r\n" if "\r\n" in raw else "\n"
        source = raw.replace("\r\n", "\n")
        pattern = r"(?ms)^\.method ([^\n]* " + name + r"\(.*?)(?=^\.end method)"
        matches = list(re.finditer(pattern, source))
        if len(matches) != 1:
            raise ValueError(f"{label}: expected one method, found {len(matches)}")
        match = matches[0]
        body = match[1]
        if digest is not None and not clone and (hook in body or "Visual399s16;" in body):
            if body.count(hook) != expected:
                raise ValueError(label + ": unexpected or duplicate visual hook")
            reports.append(label + " already patched")
            return
        if digest is not None and hashlib.sha256(body.encode()).hexdigest()[:16] != digest:
            raise ValueError(label + ": unexpected registers or method layout")
        new = transform(body)
        if new.count(hook) != expected:
            raise ValueError(label + ": unexpected drawing hook count")
        if new == body and not clone:
            reports.append(label + " already patched")
            return
        if clone:
            new = once(new, " " + name + "(", " " + clone + "(")
            block = ".method " + new + ".end method"
            if " " + clone + "(" in source:
                if source.count(block) != 1:
                    raise ValueError("Conflicting clone " + label)
                reports.append(label + " already patched")
                return
            source += "\n\n" + block + "\n"
        else:
            source = source[:match.start(1)] + new + source[match.end(1):]
        staged[path] = source.replace("\n", nl)
        reports.append(label + " matched")

    edit("Decide358", "fuel", "859144a1caa979ea", fuel, VIS+"drawFuelGauge(")
    edit("FormationDockUi", "paint", "5d8b34aa78bbeaff",
         lambda b: once(b, "invoke-static/range {v1 .. v6}, "+PLATE,
                        call(1, 6, VIS+"drawArmyCard", BOX+"Z")), VIS+"drawArmyCard(")
    edit("FormationDockUi", "drawEmpty", "80339737f706f938",
         lambda b: once(b, "invoke-static/range {v0 .. v5}, "+PLATE,
                        call(0, 4, VIS+"drawEmptyArmyCard")), VIS+"drawEmptyArmyCard(")
    # FormationDockUi delegates to FieldTouch. Keep shared ArmyDesk.box intact.
    # v5 holds only the old button tint here. Pass opaque alpha instead.
    edit("ArmyDesk", "box", "af6a10de4651a3e5",
         lambda b: once(b, "move-object v5, p5\n\n    " +
                        call(0, 5, P+"CampaignSkin;->button", BOX+COLOR),
                        "const/high16 v5, 0x3f800000\n\n    " +
                        call(0, 5, VIS+"drawSteelBar", BOX+"F")),
         VIS+"drawSteelBar(", clone="selectionBox399s16")

    def selection(body):
        old = P+"ArmyDesk;->box("
        pos = body.index(old, body.index("ArmyDesk;->base:"))
        return body[:pos] + P+"ArmyDesk;->selectionBox399s16(" + body[pos+len(old):]

    edit("FieldTouch", "selectionBar", "9d542d08c1a660f9", selection,
         P+"ArmyDesk;->selectionBox399s16(")
    edit("AoCGame", "render", None, overlay, MAP+"drawScreenOverlay(")

    # Isolate shared renderers. Only the first rect spans the entire box.
    # v5 is the disposable tint, overwritten before the next draw.
    def plate(owner, method, digest, renderer, visual, count=1):
        clone = visual + "399s16"
        steel = renderer == "band"
        layout = "796348636e01b0cb" if steel else "9079e0812a8038a8"
        state = "const/high16 v5, 0x3f800000" if steel else "const/4 v5, 0x0"
        draw = call(0, 5, VIS + visual, BOX + ("F" if steel else "Z"))
        old = P + "CommandHud326;->" + renderer + "("
        new = P + "CommandHud326;->" + clone + "("
        saved = staged.copy()
        start = len(reports)
        try:
            edit("CommandHud326", renderer, layout,
                 lambda b: b.replace("invoke-static/range {v0 .. v5}, " + RECT,
                                     state + "\n\n    " + draw, 1),
                 VIS + visual + "(", clone=clone)
            edit(owner, method, digest, lambda b: b.replace(old, new),
                 new, expected=count)
        except (FileNotFoundError, ValueError) as exc:
            staged.clear()
            staged.update(saved)
            reports[start:] = [f"{visual} skipped: {exc}"]

    plate("IndustryUi", "topBackground", "23731fb0427f1bd3", "band", "drawSteelBar", 3)
    plate("EndTurn325", "draw", "4e35da6eb2cdfe63", "tab", "drawTurnButton")
    plate("Outline340", "draw", "48e54baec54bd81c", "tab", "drawOutlineTab")
    reports.append("drawNavButton skipped: Dock delegates to window rendering")
    reports.append("drawAlertPill skipped: Alert397x draws trim only")

    for path, source in staged.items():
        data = source.encode("utf-8")
        if data != path.read_bytes():
            path.write_bytes(data)
    for report in reports:
        print(report)
