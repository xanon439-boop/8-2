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


def nav_button(body):
    digest = hashlib.sha256(body.encode()).hexdigest()
    if digest == "1cc391eede51409e795242eac51f8ce2e0576dc61e542b6d8abdb4fc98da7bf9":
        return body
    if digest != "b7f7a0aeac3a071aa300569f111ff8c11a6c4b5cd48c9cbffa9af2067ec47f42":
        raise ValueError("CommandDrawer$Button.drawButtonBG: unexpected layout or hook")
    # Add v6 below p0. Keep p4 intact until the native accent code reuses it.
    geometry = body.index("    move-object v0, p1")
    tint = body.index("    sget-object v5,", geometry)
    accent = body.index("    iget-object p4,", tint)
    return (body[:body.index("    if-nez p4,")].replace(".registers 11", ".registers 12")
            + body[geometry:tint]
            + f"    iget-boolean v5, p0, {P}CommandDrawer$Button;->val$activeHighlight:Z\n\n"
            + "    move v6, p4\n\n    "
            + call(0, 6, VIS+"drawNavButton", BOX+"ZZ") + "\n\n"
            + body[accent:])


def patch_all(smali_dir: Path) -> None:
    root = smali_dir / PKG
    if not root.is_dir():
        root = smali_dir
    staged = {}
    reports = []

    def edit(owner, name, digest, transform, hook, clone=None, expected=1, clone_swap=None):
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
            legacy = ".method " + new + ".end method"
            block = once(legacy, *clone_swap) if clone_swap else legacy
            if " " + clone + "(" in source:
                # Upgrade only an exact old clone generated from this pinned method.
                if source.count(" " + clone + "(") != 1:
                    raise ValueError("Conflicting clone " + label)
                if block in source:
                    reports.append(label + " already patched")
                    return
                if legacy not in source:
                    raise ValueError("Conflicting clone " + label)
                source = once(source, legacy, block)
            else:
                source += "\n\n" + block + "\n"
        else:
            source = source[:match.start(1)] + new + source[match.end(1):]
        staged[path] = source.replace("\n", nl)
        reports.append(label + " matched")

    def redirect(owner, method, digest, old, new, count):
        def route(body):
            # Also verify the signature and range of an already redirected call.
            original = body.replace(new, old)
            if ((new in body and old in body)
                    or hashlib.sha256(original.encode()).hexdigest()[:16] != digest):
                raise ValueError(owner + "." + method + ": unexpected plate caller")
            return original.replace(old, new)

        edit(owner, method, None, route, new, expected=count)

    edit("Decide358", "fuel", "859144a1caa979ea", fuel, VIS+"drawFuelGauge(")
    edit("FormationDockUi", "paint", "5d8b34aa78bbeaff",
         lambda b: once(b, "invoke-static/range {v1 .. v6}, "+PLATE,
                        call(1, 6, VIS+"drawArmyCard", BOX+"Z")), VIS+"drawArmyCard(")
    # Also validate cached hooks. No branch may bypass the Color -> false reset.
    paint = staged[root / "FormationDockUi.smali"].replace("\r\n", "\n")
    card = call(1, 6, VIS+"drawArmyCard", BOX+"Z")
    if paint.count("const/4 v6, 0x0\n\n    " + card) != 1:
        raise ValueError("FormationDockUi.paint: expected false in v6 before drawArmyCard")
    edit("FormationDockUi", "drawEmpty", "80339737f706f938",
         lambda b: once(b, "invoke-static/range {v0 .. v5}, "+PLATE,
                        call(0, 4, VIS+"drawEmptyArmyCard")), VIS+"drawEmptyArmyCard(")

    # Command376 owns the two group tabs (null accent in v6) and the individual
    # army card (live group color in v19). Preserve its full boolean signature.
    tabs = "invoke-static/range {v1 .. v6}, " + PLATE
    army = "invoke-static/range {v14 .. v19}, " + PLATE
    redirect("Command376", "draw", "fe9c0c0cbef4f9df", tabs, tabs.replace(POLISH,VIS), 2)
    redirect("Command376", "drawCard", "2cde3b2b181c3c72", army, army.replace(POLISH,VIS), 1)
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
    def plate(owner, method, digest, renderer, visual, count=1, surface=None):
        clone = visual + "399s16"
        steel = renderer == "band"
        layout = "796348636e01b0cb" if steel else "9079e0812a8038a8"
        state = "const/high16 v5, 0x3f800000" if steel else "const/4 v5, 0x0"
        draw = call(0, 5, VIS + visual, BOX + ("F" if steel else "Z"))
        old = P + "CommandHud326;->" + renderer + "("
        new = P + "CommandHud326;->" + clone + "("
        # tab redraws the inset with a tile after the full plate. Keep v5 as the
        # original Theme color here, and never change the shared tab or band.
        swap = None if steel else (call(0, 5, P+"CampaignSkin;->surface", BOX+COLOR),
                                   call(0, 5, VIS+surface, BOX+COLOR))
        edit("CommandHud326", renderer, layout,
             lambda b: b.replace("invoke-static/range {v0 .. v5}, " + RECT,
                                 state + "\n\n    " + draw, 1),
             VIS + visual + "(", clone=clone, clone_swap=swap)

        redirect(owner, method, digest, old, new, count)

    plate("IndustryUi", "topBackground", "23731fb0427f1bd3", "band", "drawSteelBar", 3)
    plate("EndTurn325", "draw", "4e35da6eb2cdfe63", "tab", "drawTurnButton", surface="turnSurface")
    plate("Outline340", "draw", "48e54baec54bd81c", "tab", "drawOutlineTab", surface="outlineSurface")
    edit("CommandDrawer$Button", "drawButtonBG", None, nav_button, VIS+"drawNavButton(")

    # v6 is overwritten by div-int/lit8 after restoring v1 from v7.
    alert = call(1, 6, VIS+"drawAlertPill", BOX+"I")
    edit("Alert397x", "draw", "ace111e04568f5c3",
         lambda b: once(b, "iget-boolean v6, v0, "+P+"Alert352;->inputReady:Z\n\n    " +
                        call(1, 6, POLISH+"drawAlertHookChrome", BOX+"Z"),
                        "const/4 v6, 0x1\n\n    " + alert),
         VIS+"drawAlertPill(")
    if staged[root / "Alert397x.smali"].replace("\r\n", "\n").count(
            "const/4 v6, 0x1\n\n    " + alert + "\n\n    move-object v1, v7") != 1:
        raise ValueError("Alert397x.draw: unexpected severity or register restore")

    for path, source in staged.items():
        data = source.encode("utf-8")
        if data != path.read_bytes():
            path.write_bytes(data)
    for report in reports:
        print(report)
