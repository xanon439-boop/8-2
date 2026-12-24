#!/usr/bin/env python3
"""v523: prefer HUD icons and guard native turn controls."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v521

version = "v523"
base = build_v521.base
sources = build_v521.sources
P = base.P


def unique(pattern, text, name):
    hits = list(re.finditer(pattern, text, re.MULTILINE))
    if len(hits) != 1:
        raise ValueError(f"{name}: expected one anchor, found {len(hits)}")
    return hits[0]


def patch_field(text):
    label = ":v522_box_allowed"
    hit = unique(
        r"^    const/4 p0, 0x3\s+if-ne v0, p0, (?P<other>:\w+)\s+"
        + re.escape("invoke-static {}, " + P + "FieldTouch;->canBox()Z")
        + r"\s+move-result p0\s+(?P<guard>if-eqz p0, (?P=other)|"
        r"if-nez p0, :v522_box_allowed\s+return v2\s+:v522_box_allowed)\s+"
        + re.escape("invoke-static {}, " + P + "ArmyAllocation;->cancel()V"),
        text, "FieldTouch button 3")
    if text.count(label) != (2 if label in hit["guard"] else 0):
        raise ValueError("FieldTouch: conflicting box label")
    if label in hit["guard"]:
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
    assert body.index(build_v521.HOOK) < body.index("CommandHud326;->icon(")
    return text[:start] + body + text[end:]


def replace_block(body, old, new, name):
    # The build overlay and disassembled DEX differ in blank lines.
    pattern = r"\n+".join(re.escape(line) for line in old.splitlines() if line)
    if new not in body:
        match = unique("^" + pattern + "$", body, name)
        body = body[:match.start()] + new + body[match.end():]
    assert body.count(new) == 1, name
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
    assert body.startswith(hide + "\n    .registers 5\n") and body.count(sync) == 2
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


def patch_smali_tree(smali):
    build_v521.patch_smali_tree(smali)
    # P0-10: v521 recordCapacity([Ljava/util/Map;IIJ)V filters nonpositive
    # p3:p4 and boxes the original long for Map.merge. This does not establish
    # the caller's multiplier. Do not risk applying a second x2 at the sink.
    root = Path(smali) / base.PKG
    changes = {}
    for name, patch in (("FieldTouch", patch_field), ("CommandHud326", patch_hud),
                        ("EndTurn325", patch_end_turn),
                        ("AoCGame", patch_game), ("Daily398t$Hit", patch_hit)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v523 patch")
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
