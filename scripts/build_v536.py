#!/usr/bin/env python3
"""v536: suppress duplicate march arrows and refine HUD, plan, army and province rendering."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v535 as prev

version = "v536"
P = prev.P
HUD = prev.HUD
base = prev.base
method = prev.method
unique = prev.unique
edit = prev.edit
strip_logs = prev.strip_logs


def sources(root):
    return prev.sources(root)


SB = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
STR = "Ljava/lang/String;"
PLAN = P + "BattlePlans$Plan;"
LABEL = f"{P}UiLayout;->label({SB}{STR}II{COLOR}F)V"
PILL = f"{HUD}drawPlanPillLabel({SB}{STR}IIF{COLOR})V"


def _sub(body, pattern, replacement):
    result, count = re.subn(pattern, replacement, body, flags=re.M)
    if count != 1:
        raise ValueError(f"v536 expected one match for {pattern}, found {count}")
    return result


def patch_division_map(text):
    sig = f"static arrowsFor({SB}{P}DivisionModel$Order;IF)V"
    body = method(text, sig)
    call = f"    invoke-static {{p2}}, {P}Hoi4HourlyMarch506;->suppressesLegacyMoveArrow(I)Z"
    if call in body:
        return text
    # The reserve route has returned or fallen through. p2 is still the civ ID.
    anchor = f"    sget-object p2, {P}DivisionUi;->ARROWS:Ljava/util/Map;"
    return edit(text, sig, anchor, call + """
    move-result v0
    if-eqz v0, :v536_legacy_arrow
    return-void
    :v536_legacy_arrow
""" + anchor)


def patch_map_rail(text):
    sig = f"static positionMessages({P}SliderMenu;)V"
    body = method(text, sig)
    report = f"{HUD}reportTopHudBottom({P}SliderMenu;I)V"
    if report in body:
        return text
    # Use the same height as HeaderRows (v1 in the disassembled v535 DEX).
    messages = f"{P}HeaderRows;->messages({P}SliderMenu;I)V"
    new = _sub(body, r"^(    invoke-static \{p0, v[01]\}, )" + re.escape(messages) + "$",
               lambda m: m[0] + "\n" + m[1] + report)
    return text.replace(body, new, 1)


def patch_battle_plans(text):
    sig = f"static drawPlan({SB}{PLAN}FZ)V"
    body = method(text, sig)
    prefix = f"    invoke-static/range {{p1 .. p1}}, {HUD}battlePlanPrefix({PLAN}){STR}"
    new = body
    if prefix not in body:
        builder = "Ljava/lang/StringBuilder;"
        start = f"    new-instance v5, {builder}"
        end = f"    invoke-virtual {{v5}}, {builder}->toString(){STR}"
        instructions = (start, 'const-string v6, "#"',
                        f"invoke-direct {{v5, v6}}, {builder}-><init>({STR})V",
                        f"iget-wide v6, v0, {PLAN}->id:J",
                        f"invoke-virtual {{v5, v6, v7}}, {builder}->append(J){builder}",
                        "move-result-object v5", end.strip())
        new = _sub(new, "^" + r"\s+".join(map(re.escape, instructions)) + "$", prefix)
    if PILL not in body:
        # v2 is dead after planLabel. Swap the last two arguments before return.
        call = "    invoke-static/range {v12 .. v17}, "
        new = _sub(new, "^" + re.escape(call + LABEL) + "$",
                   "    move-object/from16 v2, v16\n"
                   "    move/from16 v16, v17\n"
                   "    move-object/from16 v17, v2\n" + call + PILL)
    return text.replace(body, new, 1)


def patch_army_desk(text):
    sig = f"static drawFront({PLAN}{SB}Ljava/util/List;F{COLOR}{STR}Z)V"
    body = method(text, sig)
    if PILL in body:
        return text
    call = "    invoke-static/range {v0 .. v5}, "
    new = _sub(body, r"^    move-object v4, p4\s+" + re.escape(call + LABEL) + "$",
               "    move v4, v5\n    move-object v5, p4\n" + call + PILL)
    return text.replace(body, new, 1)


def patch_army379(text):
    sig = f"private static strip({SB})V"
    body = method(text, sig)
    new = body
    army = P + "Army379;->"
    hilite = army + "HILITE:" + COLOR
    full = army + "FULL:" + COLOR
    if HUD + "armyTransferColor(" not in body:
        # v6/v7 are reloaded with width/height before the next text draw.
        new = _sub(new, r"^    if-nez v4, (:\w+)\s+if-lez v2, \1\s+sget-object v2, "
                   + re.escape(hilite) + r"\s+goto (:\w+)\s+\1\s+sget-object v2, "
                   + re.escape(full) + r"\s+\2$",
                   f"    sget-object v6, {hilite}\n    sget-object v7, {full}\n"
                   f"    invoke-static {{v4, v2, v6, v7}}, {HUD}armyTransferColor(ZI{COLOR}{COLOR}){COLOR}\n"
                   "    move-result-object v2")
    if HUD + "drawVacantGeneralSilhouette(" not in body:
        rect = f"    invoke-static/range {{v17 .. v22}}, {P}IndustryUi$StockCard;->rect({SB}IIII{COLOR})V"
        new = _sub(new, "^" + re.escape(rect) + r"\s+if-eqz v7, (:\w+)$",
                   lambda m: rect + "\n    if-nez v7, :v536_has_general\n"
                   f"    invoke-static/range {{v17 .. v21}}, {HUD}drawVacantGeneralSilhouette({SB}IIII)V\n"
                   f"    goto {m[1]}\n    :v536_has_general")
    if HUD + "createArmyTitle(" not in body:
        draw = f"    invoke-static/range {{v2 .. v9}}, {P}UiLayout;->text({SB}{STR}IIII{COLOR}Z)V"
        # Defer title geometry and drawing to the subtitle join. No subtitle
        # branch consumes v17. Recompute double padding for both rows.
        new = _sub(new, r"^    aget v4, v14, v12\s+aget v2, v14, v16\s+"
                   r"mul-int/lit8 v17, v1, 0x2\s+add-int v5, v2, v17\s+"
                   r"aget v6, v14, v23\s+sget-object v8, " + re.escape(hilite)
                   + r'\s+const/4 v9, 0x1\s+const-string v3, "\+ [^"\n]+"\s+'
                   r"move-object/from16 v2, p0\s+move v7, v10\s+" + re.escape(draw) + "$", "")
        # Keep the original subtitle in v17 across the title draw, then
        # restore the integer padding before the original subtitle layout.
        new = _sub(new, r"^    move-object v3, v2(?=\s+aget v4, v14, v12\s+"
                   r"aget v2, v14, v16\s+aget v5, v14, v15\s+add-int/2addr v2, v5)",
                   f"""    invoke-static {{v2}}, {HUD}createArmyTitle({STR}){STR}
    move-result-object v3
    sget-object v8, {hilite}
    invoke-static {{v2, v8}}, {HUD}createArmyTitleColor({STR}{COLOR}){COLOR}
    move-result-object v8
    move-object/from16 v17, v2
    aget v4, v14, v12
    aget v2, v14, v16
    mul-int/lit8 v5, v1, 0x2
    add-int/2addr v5, v2
    aget v6, v14, v23
    move v7, v10
    const/4 v9, 0x1
    move-object/from16 v2, p0
{draw}
    invoke-static/range {{v17 .. v17}}, {HUD}createArmySubtitle({STR}){STR}
    move-result-object v3
    mul-int/lit8 v17, v1, 0x2""")
    return text.replace(body, new, 1)


def patch_province_info(text):
    sig = f"protected draw({SB}IIZ)V"
    body = method(text, sig)
    if HUD + "drawProvinceTelemetry(" in body:
        return text
    if not re.search(r"^\s*\.(?:locals 9|registers 14)\s*$", body, re.M):
        raise ValueError("v536 unexpected ProvinceInfo.draw register layout")
    owner = P + "Menu_InGame_ProvinceInfo;->"
    call = f"    invoke-direct/range {{p0 .. p4}}, {owner}drawLegacy48({SB}IIZ)V"
    # Only the first call is protected. v1..v8 hold the restore pairs and
    # the exception handler overwrites v0 before reading it.
    if body.count(call) != 2 or ".catchall" not in body.partition(call)[2].partition(call)[0]:
        raise ValueError("v536 missing protected drawLegacy48 call")
    new = body.replace(call, call + f"\n    sget v0, {owner}iMaxWidth:I\n"
                       f"    invoke-static {{p0, p1, p2, p3, v0}}, {HUD}drawProvinceTelemetry({P}SliderMenu;{SB}III)V", 1)
    return text.replace(body, new, 1)


def patch_alert397x(text):
    sig = f"static draw({P}Alert352;{SB}II)V"
    body = method(text, sig)
    measured = re.escape(f"{P}Alert352$Item;->measured:I")
    anchors = list(re.finditer(
        r"^    iget v10, v1, " + measured + r"\s+int-to-float v10, v10\s+"
        r"(?P<load>const(?:/high16)? v11, (?P<bits>0x3f028f5c|0x3f2e147b)(?:[ \t]+#.*)?)"
        r"\s+mul-float v10, v10, v11\s+cmp[gl]-float v9, v9, v10\s+if-ltz v9, :\w+$",
        body, re.M))
    if len(anchors) != 1:
        raise ValueError(f"v536 expected one Alert397x icon threshold, found {len(anchors)}")
    anchor = anchors[0]
    if anchor["bits"] == "0x3f2e147b":
        return text
    start, end = anchor.span("load")
    new = body[:start] + "const v11, 0x3f2e147b    # 0.68f" + body[end:]
    return text.replace(body, new, 1)


def overlay(work_dir):
    prev.overlay(work_dir)
    root = Path(work_dir) / base.PKG
    targets = (
        ("DivisionMap", patch_division_map),
        ("MapRail", patch_map_rail),
        ("BattlePlans", patch_battle_plans),
        ("ArmyDesk", patch_army_desk),
        ("Army379", patch_army379),
        ("Menu_InGame_ProvinceInfo", patch_province_info),
        ("Alert397x", patch_alert397x),
    )
    changes = {}
    for name, patch in targets:
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v536 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)


patch_smali_tree = overlay


def main():
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).resolve().parents[1] / "release" / version / "classes.dex",
    )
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
