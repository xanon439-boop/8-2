#!/usr/bin/env python3
"""v527: clock, combat snapshots, HUD and rail hint."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v521

version = "v527"
base = build_v521.base
sources = build_v521.sources
P = base.P


def unique(pattern, text, name):
    hits = list(re.finditer(pattern, text, re.MULTILINE))
    if len(hits) != 1:
        raise ValueError(f"{name}: expected one anchor, found {len(hits)}")
    return hits[0]


def patch_box(text):
    label = ":v522_box_allowed"
    hit = unique(
        r"^    const/4 p0, 0x3\s+if-ne v0, p0, (?P<other>:\w+)\s+"
        + re.escape("invoke-static {}, " + P + "FieldTouch;->canBox()Z")
        + r"\s+move-result p0\s+(?P<guard>if-eqz p0, (?P=other)|"
        r"if-nez p0, (?P<ok>:v522_box_allowed|:cond_68)\s+return v2\s+(?P=ok))\s+"
        + re.escape("invoke-static {}, " + P + "ArmyAllocation;->cancel()V"),
        text, "FieldTouch button 3")
    if text.count(label) != (2 if label in hit["guard"] else 0):
        raise ValueError("FieldTouch: conflicting box label")
    if hit["ok"]:
        return text
    return (text[:hit.start("guard")] + f"if-nez p0, {label}\n    return v2\n    {label}"
            + text[hit.end("guard"):])


def patch_hud(text):
    start = unique("^" + re.escape(build_v521.TAB) + "$", text, "tab").start()
    end = text.index("\n.end method", start)
    body = text[start:end]
    hit = unique(
        r"^    move-result v16\s+if-nez v11, (?P<skip>:\w+)\s+"
        r"if-lez v9, (?P=skip)\s+add-int v0, v16, v9\s+"
        r"mul-int/lit8 v1, v13, 0x(?P<factor>[13])\s+"
        r"add-int/2addr v0, v1\s+if-lt v7, v0, (?P=skip)\s+"
        r"sub-int v0, v7, v9\s+sub-int/2addr v0, v13\s+sub-int v0, v0, v16$",
        body, "tab width")
    if body.count(build_v521.HOOK) != 1 or body.index(build_v521.HOOK) < hit.end():
        raise ValueError("tab: missing or misplaced v521 hook")
    pos = hit.start("factor")
    body = body[:pos] + "1" + body[pos + 1:]
    if not body.startswith(build_v521.TAB + "\n    .registers 31\n"):
        raise ValueError("tab: unexpected scratch registers")
    # baksmali renames both the native null branch and the v521 success label.
    skip = hit["skip"]
    done = unique(r"^    if-nez v18, (:v521_icon_done|:cond_d1)$", body, "icon done")[1]
    lookup = f"""    invoke-static/range {{p6 .. p6}}, {P}CommandHud326;->icon(Ljava/lang/String;)I
    move-result v0
    invoke-static {{v0}}, {P}ImageManager;->getImage(I){P}Image;
    move-result-object v0
    if-eqz v0, {skip}"""
    old = lookup + "\n" + build_v521.block_for("\n").replace(build_v521.DONE, done)
    # v21 is unbiased screen Y. Only the native fallback needs Image.getHeight().
    new = f"""    sub-int v1, v8, v9
    .line 54
    div-int/2addr v1, v12
    add-int v1, p2, v1
    move-object/from16 v18, p0
    move-object/from16 v19, p6
    move/from16 v20, v17
    move/from16 v21, v1
    move/from16 v22, v9
    move/from16 v23, v9
    invoke-static/range {{v18 .. v23}}, {build_v521.HOOK}
    move-result v18
    if-nez v18, {done}
{lookup}
    invoke-virtual {{v0}}, {P}Image;->getHeight()I
    move-result v2
    sub-int v3, v1, v2
    move-object/from16 v1, p0
    move/from16 v2, v17
    move v4, v9
    move v5, v9
{build_v521.DRAW}
    {done}"""
    body = replace_block(body, old, new, "tab icon")
    if body.index(build_v521.HOOK) >= body.index("CommandHud326;->icon("):
        raise ValueError("tab: misplaced icon hook")
    return text[:start] + body + text[end:]


def replace_block(body, old, new, name):
    # The build overlay and disassembled DEX differ in blank lines.
    pattern = r"\n+".join(re.escape(line) for line in old.splitlines() if line)
    if new not in body:
        match = unique("^" + pattern + "$", body, name)
        body = body[:match.start()] + new + body[match.end():]
    if body.count(new) != 1:
        raise ValueError(f"{name}: ambiguous replacement")
    return body


def patch_end_turn(text):
    hide = f".method private static hideOriginal({P}MenuManager;Z)V"
    start = unique("^" + re.escape(hide) + "$", text, "hideOriginal").start()
    end = text.index("\n.end method", start)
    body = text[start:end]
    sync = f"{P}HudRoot399s43;->syncLegacyDate({P}MenuElement;IZ)V"
    check = f"""    invoke-static {{}}, {P}HudRoot399s43;->suppressLegacyTurnButton()Z
    move-result v1"""
    apply = f"    invoke-virtual {{v0, p1}}, {P}MenuElement;->setVisible(Z)V"
    native = unique(r"^    if-eqz v1, (:hud47_native|:cond_39)$", body, "native turn")[1]
    old = f"""    invoke-virtual {{v0}}, {P}MenuElement;->getVisible()Z
    move-result v1
    if-eq v1, p1, :cond_b
{check}
    if-eqz v1, {native}
    const/4 p1, 0x0
    invoke-static {{v0, p1, v1}}, {sync}
    goto :goto_b
    {native}
{apply}"""
    # v2 holds index zero throughout either path. Preserve p1 across iterations.
    new = f"""{check}
    const/4 v2, 0x0
    if-eqz v1, {native}
    invoke-static {{v0, v2, v1}}, {sync}
    goto :goto_b
    {native}
    invoke-static {{v0, v2, v1}}, {sync}
{apply}"""
    if new not in body:
        if not body.startswith(hide + "\n    .registers 4\n") or re.search(r"\bv[23]\b", body):
            raise ValueError("hideOriginal: unexpected parameter aliases")
        body = body.replace(".registers 4", ".registers 5", 1)
    body = replace_block(body, old, new, "ProvinceInfo slot 4")
    if not body.startswith(hide + "\n    .registers 5\n") or body.count(sync) != 2:
        raise ValueError("hideOriginal: invalid registers or sync count")
    text = text[:start] + body + text[end:]

    start = unique(r"^\.method static press\(\)V$", text, "press").start()
    end = text.index("\n.end method", start)
    body = text[start:end]
    click = f"    invoke-static {{}}, {P}Menu_InGame_ProvinceInfo;->clickEndTurn()V"
    labels = "    :catch_1a\n    :cond_1a"
    for anchor in (f"{P}CFG;->gameAction:{P}Game_Action;\n\n    if-eqz v0, :cond_1a",
                   f"->INPUT_ORDERS:{P}Game_Action$TurnStates;\n\n    if-ne v0, v1, :cond_1a",
                   ".catch Ljava/lang/RuntimeException; {:try_start_0 .. :try_end_1a} :catch_1a",
                   click):
        if body.count(anchor) != 1:
            raise ValueError("press: unexpected input guard or handler")
    body = replace_block(body, labels + "\n" + click + "\n    return-void",
                         click + "\n" + labels + "\n    return-void", "press return")
    return text[:start] + body + text[end:]


def patch_game(text):
    start = unique(r"^\.method public dispose\(\)V$", text, "AoCGame.dispose").start()
    end = text.index("\n.end method", start)
    hud = "    invoke-static {}, " + P + "HudSkin399s43;->dispose()V"
    sound = "    invoke-static {}, " + P + "Hoi4Sound515;->dispose()V"
    body = text[start:end]
    hit = unique("^" + re.escape(hud) + "$", body, "HUD dispose")
    if "Hoi4Sound515;->dispose(" in body:
        if body.count("Hoi4Sound515;->dispose(") != 1 or not body[hit.end():].startswith("\n" + sound + "\n"):
            raise ValueError("AoCGame: inconsistent sound cleanup")
        return text
    pos = start + hit.end()
    return text[:pos] + "\n" + sound + text[pos:]


def patch_hit(text):
    start = unique(r"^\.method apply\(Ljava/util/List;ID\)V$", text, "Daily398t$Hit.apply").end()
    end = text.index("\n.end method", start)
    body = text[start:end]
    call = ("    invoke-static/range {v3 .. v15}, " + P
            + "DivisionCombat;->casualties(Ljava/util/List;IIIDDDDZ)V")
    hook = ("    invoke-static/range {p0 .. p2}, " + P
            + "HourlyWarfare399s60;->markCombatHitApplied(" + P + "Daily398t$Hit;Ljava/util/List;I)V")
    hit = unique("^" + re.escape(call) + "$", body, "Hit.apply casualties")
    tail = "\n\n    .line 68\n    return-void"
    if "->markCombatHitApplied(" in text:
        if text.count("->markCombatHitApplied(") != 1 or body[hit.end():] != "\n" + hook + tail:
            raise ValueError("Hit.apply: inconsistent combat hit hook")
        return text
    if body[hit.end():] != tail:
        raise ValueError("Hit.apply: unexpected casualties tail")
    pos = start + hit.end()
    return text[:pos] + "\n" + hook + text[pos:]


def method(text, signature):
    head = unique("^" + re.escape(".method " + signature) + "$", text, signature)
    end = text.index("\n.end method", head.end())
    body = text[head.start():end]
    if "\n.method " in body:
        raise ValueError(f"{signature}: missing method end")
    return body


def edit(text, signature, old, new):
    body = method(text, signature)
    def pattern(block):
        return "^" + r"\n+".join(map(re.escape, block.splitlines())) + "$"
    # Match exactly one complete original or already patched sequence.
    hit = unique(pattern(new) + "|" + pattern(old), body, signature)
    for label in re.findall(r"^    (:v524_\w+)$", new, re.MULTILINE):
        if label in body[:hit.start()] + body[hit.end():]:
            raise ValueError(f"{signature}: conflicting label {label}")
    start = text.index(body)
    return text[:start + hit.start()] + new + text[start + hit.end():]


MOBILE = f"    invoke-static {{}}, {P}FieldTouch;->mobileBar524()Z"


def patch_field(text):
    text = patch_box(text)
    helper = f""".method static mobileBar524()Z
    .registers 1
    invoke-static {{}}, {P}FieldTouch;->canBox()Z
    move-result v0
    if-eqz v0, :v524_off
    invoke-static {{}}, {P}ResourceMap;->active()Z
    move-result v0
    if-nez v0, :v524_off
    sget-object v0, {P}ArmyDesk;->panel:{P}DivisionUi$Panel;
    if-nez v0, :v524_off
    invoke-static {{}}, {P}Hoi4MobileCmd517;->canShowTacticalHud()Z
    move-result v0
    return v0
    :v524_off
    const/4 v0, 0x0
    return v0
.end method"""
    if "mobileBar524" not in text:
        text = text.rstrip() + "\n\n" + helper + "\n"
    if method(text, "static mobileBar524()Z") + "\n.end method" != helper:
        raise ValueError("FieldTouch: conflicting mobile bar helper")

    down = f"static down({P}Map_TouchManager;II)Z"
    body = method(text, down)
    hook = f"invoke-static {{p0, p1, p2}}, {P}Hoi4MobileCmd517;->onFieldDown({P}Map_TouchManager;II)Z"
    unique(r"^    :cond_35\s+" + re.escape(hook) +
           r"\s+move-result v0\s+if-eqz v0, (:cond_3c|:v518_down_fall)\s+return v0\s+\1$", body, down)
    if body.count(hook) != 1 or body.count("->hitButton(II)I") != 1:
        raise ValueError("FieldTouch.down: ambiguous dispatch")
    resume = f"    invoke-static {{}}, {P}SeaAreas;->resumeDraft()V"
    hit = f"    invoke-static {{p1, p2}}, {P}FieldTouch;->hitButton(II)I"
    # Enter the existing mobile handler once with the same state as a missed button.
    text = edit(text, down, resume + "\n" + hit, f"""{resume}
{MOBILE}
    move-result v0
    if-eqz v0, :v524_legacy
    const/4 v1, 0x0
    sput v1, {P}FieldTouch;->button:I
    invoke-static {{v1}}, {P}MapOrder398a;->begin(I)V
    const/4 v2, 0x1
    goto :cond_35
    :v524_legacy
{hit}""")
    width = f"    sget v0, {P}FieldTouch;->barWidth:I"
    text = edit(text, "static hitButton(II)I", "    :cond_1d\n" + width, f"""    :cond_1d
{MOBILE}
    move-result v0
    if-eqz v0, :v524_hit
    const/4 v0, 0x0
    return v0
    :v524_hit
{width}""")
    batch = build_v521.BATCH
    bar = "\n".join(f"    invoke-static/range {{p0 .. p0}}, {P}{call}({batch})V"
                    for call in ("Tilt381;->off", "FormationDockUi;->requestSelectionBar", "Tilt381;->on"))
    bar += "\n    :cond_22a"
    return edit(text, f"static draw({batch})V", bar,
                MOBILE + "\n    move-result v0\n    if-nez v0, :cond_22a\n" + bar)


def patch_province(text):
    ctor = "protected constructor <init>()V"
    for init in (f"    invoke-direct/range {{v0 .. v6}}, {P}Menu_InGame_ProvinceAction$1;-><init>({P}Menu_InGame_ProvinceAction;Ljava/lang/String;IIIZ)V",
                 f"    invoke-direct {{v8}}, {P}ProvinceBox389;-><init>()V"):
        add = "    invoke-virtual {v7, v8}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z"
        text = edit(text, ctor, init + "\n" + add, f"""{init}
{MOBILE}
    move-result v0
    xor-int/lit8 v0, v0, 0x1
    invoke-virtual {{v8, v0}}, {P}MenuElement;->setVisible(Z)V
{add}""")
    head = f"""    :cond_a3
    const/4 v0, 0x0
    invoke-virtual {{p0, v0}}, {P}SliderMenu;->getMenuElement(I){P}MenuElement;
    move-result-object v1"""
    show = f"    invoke-virtual {{v1, v2}}, {P}MenuElement;->setVisible(Z)V"
    old = f"{head}\n    const/4 v2, 0x1\n{show}\n    const/4 v1, 0x4"
    return edit(text, "protected setVisible(Z)V", old, f"""{head}
{MOBILE}
    move-result v2
    xor-int/lit8 v2, v2, 0x1
{show}
    const/4 v1, 0x7
    invoke-virtual {{p0, v1}}, {P}SliderMenu;->getMenuElement(I){P}MenuElement;
    move-result-object v1
{show}
    const/4 v1, 0x4""")


def patch_rail(text):
    old_hint = "点目的地预览铁路调动".encode("unicode_escape").decode("ascii")
    new_hint = "点目的地下令（部分可达时需确认）".encode("unicode_escape").decode("ascii")
    old_line = f'    const-string p0, "{old_hint}"'
    new_line = f'    const-string p0, "{new_hint}"'
    mode = method(text, "static modeButton(I)V")
    if mode.count(old_line) + mode.count(new_line) != 1:
        raise ValueError("Rail398t.modeButton: missing or ambiguous rail hint")
    text = edit(text, "static modeButton(I)V", old_line, new_line)
    callback = (f"lambda$1({P}DivisionUi$Panel;{P}Game;II{P}DivisionModel$State;"
                f"Ljava/util/Set;I{P}Rail398t$Request;I)V")
    confirm = method(text, "static synthetic " + callback)
    unique(r"^    const/4 v0, 0x1\s+if-eq p8, v0, :cond_4\s+return-void$", confirm, callback)
    offer = f"static offer(I{P}DivisionUi$Panel;)Z"
    body = method(text, offer)
    for anchor in (".registers 15", "const/4 v10, 0x1",
                   f"invoke-direct {{v9, v5, p0, v6, v7}}, {P}Rail398t$Request;-><init>(II{P}DivisionModel$State;Ljava/util/Set;)V",
                   f"invoke-static {{v0, v11, v12, p0}}, {P}OrderMenu;->show(Ljava/lang/String;Ljava/util/List;{P}OrderMenu$Pick;Ljava/lang/Runnable;)V"):
        unique("^    " + re.escape(anchor) + "$", body, offer)
    # v3..v7 and v9 are the original captures. v10 is the confirm index (1).
    prompt = "    new-instance v0, Ljava/lang/StringBuilder;"
    text = edit(text, offer, "    :cond_46\n" + prompt, f"""    :cond_46
    iget-object v0, v9, {P}Rail398t$Request;->ways:Ljava/util/LinkedHashMap;
    invoke-virtual {{v0}}, Ljava/util/LinkedHashMap;->size()I
    move-result v0
    if-lez v0, :v524_prompt
    invoke-interface {{v7}}, Ljava/util/Set;->size()I
    move-result v1
    if-ne v0, v1, :v524_prompt
    move-object v2, p1
    move v8, p0
    invoke-static/range {{v2 .. v10}}, {P}Rail398t;->{callback}
    return v10
    :v524_prompt
{prompt}""")
    method(text, "static forget()V")
    map_exit = f"""    if-nez p0, :cond_6f
    sput-boolean p5, {P}FieldTouch;->armyTarget:Z"""
    if confirm.count("    const/4 p5, 0x0") != 1 or confirm.count("FieldTouch;->armyTarget:Z") != 1:
        raise ValueError("Rail398t.lambda$1: unexpected map exit or false register")
    text = edit(text, "static synthetic " + callback, map_exit,
                map_exit + f"\n    invoke-static {{}}, {P}Rail398t;->forget()V")
    target = f"    sput-boolean v0, {P}FieldTouch;->armyTarget:Z"
    return edit(text, "static modeButton(I)V", "    xor-int/lit8 v0, v1, 0x1\n" + target,
                f"""    xor-int/lit8 v0, v1, 0x1
{target}
    if-nez v0, :v524_keep
    invoke-static {{}}, {P}Rail398t;->forget()V
    :v524_keep""")


def patch_line(text):
    # nanoTime() uses nanoseconds.
    old = f"""    sget-wide v3, {P}LineDrag;->pressed:J
    sub-long/2addr p0, v3
    const-wide/32 v3, 0x14dc9380
    cmp-long v0, p0, v3
    if-gez v0, :cond_32"""
    return edit(text, "static move(II)Z", old, old.replace("0x14dc9380", "0xee6b280"))


def patch_smali_tree(smali):
    build_v521.patch_smali_tree(smali)
    # P0-10: v521 recordCapacity([Ljava/util/Map;IIJ)V filters nonpositive
    # p3:p4 and boxes the original long for Map.merge. This does not establish
    # the caller's multiplier. Do not risk applying a second x2 at the sink.
    root = Path(smali) / base.PKG
    changes = {}
    for name, patch in (("FieldTouch", patch_field),
                        ("Menu_InGame_ProvinceAction", patch_province),
                        ("Rail398t", patch_rail), ("LineDrag", patch_line), ("CommandHud326", patch_hud),
                        ("EndTurn325", patch_end_turn),
                        ("AoCGame", patch_game), ("Daily398t$Hit", patch_hit)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v527 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)
    build_v521.build_v520.build_v502.verify_smali_integrity(smali)


overlay = patch_smali_tree


def main():
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument("--output", type=Path,
                        default=Path(__file__).resolve().parents[1] / "release" / version / "classes.dex")
    args, _ = parser.parse_known_args()
    dex = args.output.resolve()
    sums = dex.with_name("SHA256SUMS.txt")
    if dex == sums:
        parser.error("DEX output conflicts with SHA256SUMS.txt")
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
    digest = hashlib.sha256(dex.read_bytes()).hexdigest()
    sums.write_bytes(f"{digest}  {dex.name}\n".encode("utf-8"))


if __name__ == "__main__":
    main()
