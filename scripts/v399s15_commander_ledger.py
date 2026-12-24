"""Commander and casualty hooks on the s10-s14 smali tree."""
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
SB = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
LEDGER = P + "CommanderLedger399s15;->"
DIV = P + "DivisionModel$Division;"
FORCE = P + "DivisionCombat$Force;"
REPORT = P + "NavalEngagement$Report;"
XP = P + "GeneralXp292;->"
WAR = P + "Menu_InGame_WarDetails;"
FLOW = P + "StartupFlow399s10;->"


def unique(pattern, text):
    hits = list(re.finditer(pattern, text, re.MULTILINE))
    if len(hits) != 1:
        raise ValueError(f"Expected one match, found {len(hits)}: {pattern}")
    return hits[0]


def method(text, signature, count, edit):
    header = unique(r"^\.method [^\n]* " + re.escape(signature)
                    + r"\n    \.registers (\d+)\n", text)
    if count is not None and int(header[1]) != count:
        raise ValueError("Unexpected registers: " + signature)
    end = text.index(".end method", header.end())
    return text[:header.end()] + edit(text[header.end():end]) + text[end:]


def insert(body, anchor, code, before=False):
    match = unique("^" + re.escape("    " + anchor + "\n"), body)
    pos = match.start() if before else match.end()
    if code in body:
        start = pos - len(code) if before else pos
        if body.count(code) != 1 or not body.startswith(code, start):
            raise ValueError("Unexpected hook placement: " + anchor)
        return body
    return body[:pos] + code + body[pos:]


def naval(text):
    store = f"invoke-static {{v0, p0}}, {P}SeaReports;->store({P}ReleaseState;{REPORT})V"
    def edit(body):
        return insert(body, store, f"    invoke-static {{p0}}, {LEDGER}recordNavalReport({REPORT})V\n")

    return method(text, f"finish({P}NavalEngagement$Round;)V", 9, edit)


def dispatch_guard(body, startup, ledger):
    # Preserve the existing branch/return for both consumers.
    result = unique(r"^    invoke-static \{\}, " + re.escape(FLOW + startup + "()Z")
                    + r"\n(?:\n)*    move-result (v\d+)\n", body)
    reg = result[1]
    code = f"""    if-nez {reg}, :s15_dispatch_done
    invoke-static {{}}, {LEDGER}{ledger}()Z
    move-result {reg}
    :s15_dispatch_done
"""
    return insert(body, result[0][4:-1], code)


def game(text):
    board = f"invoke-static {{v6}}, {P}Board400;->draw({SB})V"
    dispatch = f"invoke-static {{v6}}, {FLOW}drawInGameOverlay({SB})V"
    draw = f"    invoke-static {{v6}}, {LEDGER}drawLedgerOverlay({SB})V\n"

    def render(body):
        body = body.replace(draw + "    " + board, "    " + board)
        body = insert(body, board, draw)
        unique("^" + re.escape("    " + board + "\n" + draw + "\n    " + dispatch), body)
        return body

    def back(body):
        return dispatch_guard(body, "handleBackKey", "handleBackKey")

    def scroll(body):
        return dispatch_guard(body, "isDispatchBlocking", "isLedgerOpen")

    text = method(text, "render()V", 19, render)
    # Some builds dispatch Back on keyUp. Only hook the actual StartupFlow check.
    check = unique("^    invoke-static " + re.escape("{}, " + FLOW + "handleBackKey()Z"), text)
    header = text[text.rindex(".method ", 0, check.start()):check.start()].splitlines()[0]
    key = header.split()[-1]
    if key not in ("keyDown(I)Z", "keyUp(I)Z"):
        raise ValueError("Unexpected Back handler: " + key)
    text = method(text, key, None, back)
    text = method(text, "scrolled(FF)Z", None, scroll)

    for name, action, count in (("touchDown", "Down", 7), ("touchDragged", "Move", 10),
                                ("touchUp", "Up", 10), ("touchCancelled", "Cancel", 6)):
        args = "III" if action == "Move" else "IIII"
        regs, sig = ("{p3}", "I") if action == "Cancel" else ("{p1, p2, p3}", "III")
        call = f"{regs}, {LEDGER}intercept{action}({sig})Z"
        old = ("{p1, p2}, " + LEDGER + "handleLedgerTouch(II)Z" if action == "Up"
               else "{}, " + LEDGER + "isLedgerOpen()Z")
        code = f"""    invoke-static {call}
    move-result v0
    if-eqz v0, :s15_ledger_pass
    return v0
    :s15_ledger_pass
"""
        anchor = f":v399s10_interceptDispatch{action}_pass"

        def touch(body):
            body = body.replace(code.replace(call, old), code)
            return insert(body, anchor, code)

        text = method(text, f"{name}({args})Z", count, touch)
    return text


def general(text):
    args = f"ILjava/lang/String;{DIV}Z"
    factor = XP + "factor(DDDZ)D"
    record = XP + "record(ILjava/lang/String;Z)[D"
    for name in ("combat", "estimate"):
        signature = f"{name}(I{DIV}Z)D"
        header = unique(r"^\.method (?:\w+ )*static " + re.escape(signature)
                        + r"\n    \.registers (\d+)\n", text)
        end = text.index(".end method", header.end())
        body = text[header.end():end]
        count = int(header[1])
        patched = LEDGER + "commanderTraitBonus(" in body
        if name == "estimate":
            if count != (17 if patched else 14):
                raise ValueError("Unexpected registers: " + signature)
            entry = "    move v11, p0\n    move-object v12, p1\n"
            # p2 becomes v16, beyond the short invoke and move encodings.
            resolve = f", {P}CommandStrength376a;->resolve(I{DIV}Z){P}CommandStrength376a$Result;"
            if not patched:
                if re.search(r"\bv1[1-3]\b", body):
                    raise ValueError("Numeric parameter alias: " + signature)
                body = entry + body.replace("    invoke-static {p0, p1, p2}" + resolve,
                                            "    invoke-static/range {p0 .. p2}" + resolve)
                body = body.replace("    move v9, p2\n", "    move/from16 v9, p2\n")
            if not body.startswith(entry):
                raise ValueError("Unexpected trait prologue: " + name)
            unique("^    " + re.escape("invoke-static/range {p0 .. p2}" + resolve) + "$", body)
            key_load = f"iget-object p1, v2, {P}CommandStrength376a$Result;->general:Ljava/lang/String;"
            body = insert(body, key_load, "    move-object v13, p1\n")
            lookup = unique("^    " + re.escape("invoke-static {p0, p1}, " + P
                            + "ArmyLimit389;->estimateRecord(ILjava/lang/String;)[D") + "$", body)
            result = unique(r"^    invoke-static/range \{v3 \.\. v9\}, " + re.escape(factor)
                            + r"\n+    move-result-wide p0\n", body)
            attack = unique(r"^    move/from16 v9, p2$", body)
            if not body.index(key_load) < lookup.start() < attack.start() < result.start():
                raise ValueError("Unexpected estimate instruction order")
            bonus = f"""    invoke-static {{v11, v13, v12, v9}}, {LEDGER}commanderTraitBonus({args})D
    move-result-wide v3
    add-double p0, p0, v3
"""
            body = insert(body, result[0][4:-1], bonus)
            text = text[:header.start(1)] + "17\n" + body + text[end:]
            continue
        n = count - 4 if patched else count
        if n < 3 or n > 252 or (name == "combat" and n != 21):
            raise ValueError("Unexpected registers: " + signature)

        # Keep original register numbers (including raw aliases of p0..p2).
        # The final four registers now hold civ, key, original division and attack.
        entry = f"""    move/16 v{n-3}, p0
    move-object/16 v{n-2}, p1
    move/16 v{n-1}, p2
    move/16 v{n}, p0
"""
        if not patched:
            for i in range(3):
                body = re.sub(r"\bp" + str(i) + r"\b", f"v{n-3+i}", body)
            body = entry + body
        if not body.startswith(entry):
            raise ValueError("Unexpected trait prologue: " + name)

        lookup = unique(r"^    invoke-static(?:/range)? \{v(\d+)(?:, v(\d+), v\d+| \.\. v\d+)\}, "
                        + re.escape(record) + r"\n", body)
        key = int(lookup[2]) if lookup[2] else int(lookup[1]) + 1
        body = insert(body, lookup[0][4:-1], f"    move-object/16 p0, v{key}\n", before=True)
        call = f"    invoke-static/range {{v{n} .. v{n+3}}}, {LEDGER}"
        if name == "combat":
            body = insert(body, "aput-wide v4, v2, v10", call + f"recordCommanderCombat({args})V\n")
        result = unique(r"^    invoke-static(?:/range)? \{[^}\n]+\}, " + re.escape(factor)
                        + r"\n(?:\n)*    move-result-wide (v\d+)\n", body)
        if result.start() < lookup.end():
            raise ValueError("Factor before general lookup: " + name)
        bonus = call + f"""commanderTraitBonus({args})D
    move-result-wide v{n}
    add-double {result[1]}, {result[1]}, v{n}
"""
        body = insert(body, result[0][4:-1], bonus)
        text = text[:header.start(1)] + str(n + 4) + "\n" + body + text[end:]
    return text


def casualties(text):
    anchor = (f"invoke-static/range {{v0 .. v7}}, {P}DivisionModel;->battleLoss({DIV}IDDD)I"
              f"\n\n    move-result v0\n\n    iput v0, v9, {FORCE}->lost:I")
    # v0 is reloaded immediately after the store. Keep v1 and pressure inputs intact.
    code = f"""    iget v0, v9, {FORCE}->c:I
    invoke-static {{v0, v9}}, {LEDGER}recordLandCasualties(I{FORCE})V
"""
    def edit(body):
        return insert(body, anchor, code)

    return method(text, "turnlogBody_casualties(Ljava/util/List;IIIDDDDZ)V", 33, edit)


def war_details(text):
    field = ".field private s15LedgerIndex:I\n"
    anchor = unique(r"^\.field protected iWarDateWidth:I\n", text)
    if field not in text:
        text = text[:anchor.start()] + field + text[anchor.start():]
    button = f"""    invoke-virtual {{v14}}, Ljava/util/ArrayList;->size()I
    move-result v0
    move-object/from16 v1, p0
    iput v0, v1, {WAR}->s15LedgerIndex:I
    new-instance v0, {P}Button_Menu_LR_Line;
    const-string v1, "战损总账"
    const/4 v2, -0x1
    const/4 v3, 0x0
    move v4, v5
    move/from16 v5, v16
    sget v6, {P}CFG;->BUTTON_HEIGHT:I
    const/4 v7, 0x1
    invoke-direct/range {{v0 .. v7}}, {P}Button_Menu_LR_Line;-><init>(Ljava/lang/String;IIIIIZ)V
    invoke-virtual {{v14, v0}}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
    add-int v5, v4, v6
"""
    # p0 is v22 in the full constructor. Keep both iput operands below v16.
    init = f"""    move-object/from16 v1, p0
    const/4 v0, -0x1
    iput v0, v1, {WAR}->s15LedgerIndex:I
"""
    guarded = f"""    invoke-static {{}}, {LEDGER}isLedgerEnabled()Z
    move-result v0
    if-eqz v0, :s15_skip_ledger
{button}    :s15_skip_ledger
"""

    def full(body):
        body = insert(body, f"invoke-direct/range {{p0 .. p0}}, {P}SliderMenu;-><init>()V", init)
        anchor = f"new-instance v7, {P}Menu_InGame_WarDetails$16;"
        block = (r"(?ms)^[ \t]*invoke-static\s+\{\s*\}\s*,\s*"
                 + re.escape(LEDGER + "isLedgerEnabled()Z")
                 + r"[ \t]*\n.*?^[ \t]*:s15_skip_ledger[ \t]*\n(?:[ \t]*\n)*")
        body = re.sub(block, guarded, body)
        for cls in ("Button", "Button_Menu_LR_Line"):
            legacy = button.replace(f"{P}Button_Menu_LR_Line;", f"{P}{cls};")
            pattern = r"\s+".join(map(re.escape, legacy.split())).replace(r",\s+", r"\s*,\s*")
            body = re.sub(r"(?m)^[ \t]*" + pattern + r"\s*?(?=^    "
                          + re.escape(anchor) + r"$)", guarded, body)
        return insert(body, anchor, guarded, before=True)

    def compact(body):
        return insert(body, f"invoke-direct {{p0}}, {P}SliderMenu;-><init>()V", init)

    text = method(text, "<init>()V", 23, full)
    text = method(text, "<init>(I)V", 11, compact)
    dispatch = f"""    iget v0, p0, {WAR}->s15LedgerIndex:I
    if-ltz v0, :s15_not_ledger
    if-ne p1, v0, :s15_not_ledger
    invoke-static {{}}, {LEDGER}openWarLedgerForActiveWar()V
    return-void
    :s15_not_ledger
"""
    size = f"invoke-virtual {{p0}}, {P}SliderMenu;->getMenuElementsSize()I"
    def edit(body):
        old = dispatch.replace("    if-ltz v0, :s15_not_ledger\n", "").replace(
            ":s15_not_ledger", ":s15_war_pass")
        body = body.replace(old, dispatch)
        return insert(body, size, dispatch, before=True)

    text = method(text, "actionElement(I)V", 3, edit)
    ctor = "-><init>(Ljava/lang/String;IIIIIZ)V"
    text = text.replace(f"{P}Button;{ctor}", f"{P}Button_Menu_LR_Line;{ctor}")
    text = re.sub(r"(?m)^([ \t]*new-instance\s+v0\s*,\s*)" + re.escape(P + "Button;"),
                  rf"\g<1>{P}Button_Menu_LR_Line;", text)
    if "Button;" + ctor in text:
        raise ValueError("Unexpected legacy Button constructor")
    unique(r"^[ \t]*:s15_skip_ledger[ \t]*$", text)
    unique(r"^[ \t]*iput\s+v0\s*,\s*v1\s*,\s*" + re.escape(WAR + "->s15LedgerIndex:I")
           + r"\s+new-instance\s+v0\s*,\s*" + re.escape(P + "Button_Menu_LR_Line;"), text)
    return text


def apply(smali_dir: str):
    root = Path(smali_dir) / PKG
    marker = b":v399s10_interceptDispatchDown_pass"
    targets = [path for path in root.glob("*.smali") if marker in path.read_bytes()]
    if len(targets) != 1:
        raise ValueError(f"Expected one render/input class, found {len(targets)}")
    pending = {}
    for name, edit in (("GeneralXp292", general), ("DivisionCombat", casualties),
                       ("NavalEngagement", naval), ("Menu_InGame_WarDetails", war_details),
                       (targets[0].stem, game)):
        path = root / (name + ".smali")
        original = path.read_text(encoding="utf-8")
        patched = edit(original)
        if edit(patched) != patched:
            raise ValueError("Non-idempotent patch: " + name)
        if patched != original:
            pending[path] = patched
    for path, patched in pending.items():
        path.write_text(patched, encoding="utf-8", newline="\n")
