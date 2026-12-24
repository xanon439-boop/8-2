#!/usr/bin/env python3
"""v530: one-day combat, real-time clock ownership and RTO2 guards."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v527
from build_v527 import P, base, edit, method, sources, unique

version = "v530"


def guarded_edit(text, signature, old, new):
    body = method(text, signature)
    for label in re.findall(r"^    (:v529_\w+)$", new, re.MULTILINE):
        if label in body and body.count(label) != new.count(label):
            raise ValueError(f"{signature}: conflicting label {label}")
    result = edit(text, signature, old, new)
    patched = method(result, signature)
    for label in re.findall(r"^    (:v529_\w+)$", new, re.MULTILINE):
        if patched.count(label) != new.count(label):
            raise ValueError(f"{signature}: duplicate label {label}")
    return result


def bridge(text, owner, anchor, target, instructions):
    # The v527 Java classes expose only the underlying methods.
    unique(r"^\.class [^\n]* " + re.escape(P + owner + ";") + "$", text, owner)
    method(text, "public static " + anchor)
    header = ".method public static " + target
    block = f"""{header}
    .registers 1
{instructions}
    move-result v0
    return v0
.end method"""
    if re.search(r"^\.method .* " + re.escape(target.split("(")[0] + "()"), text, re.M):
        unique(r"^\.method .* " + re.escape(target.split("(")[0] + "()") + r"\S+$", text, target)
        if method(text, "public static " + target) + "\n.end method" != block:
            raise ValueError(f"{owner}: conflicting {target}")
        return text
    return text.rstrip() + "\n\n" + block + "\n"


def patch_hourly(text):
    return bridge(text, "HourlyWarfare399s60", "remainingCombatDays(I)I", "remainingCombatDays()I",
                  f"""    invoke-static {{}}, {P}Rules397k;->turn()I
    move-result v0
    invoke-static {{v0}}, {P}HourlyWarfare399s60;->remainingCombatDays(I)I""")


def patch_root(text):
    return bridge(text, "HudRoot399s43", "suppressLegacyTurnButton()Z", "hudVisible()Z",
                  f"    invoke-static {{}}, {P}Clock399s43;->hudVisible()Z")


def patch_daily(text):
    defense = "static defense(Ljava/util/List;IIIDDDD)V"
    old = """    const/4 v9, 0x1
    :goto_43
    const/4 v10, 0x3
    if-le v9, v10, :cond_4a"""
    call = f"invoke-static {{}}, {P}HourlyWarfare399s60;->remainingCombatDays()I"
    text = edit(text, defense, old, old.replace("const/4 v10, 0x3", call + "\n    move-result v10"))
    body = method(text, defense)
    if not body.startswith(".method " + defense + "\n    .registers 30\n") or body.count(call) != 1:
        raise ValueError("Daily398t.defense: unexpected registers or day limit")
    old = f"""    iget v4, v3, {P}DivisionModel$Order;->battleDays397k:I
    iget v3, v3, {P}DivisionModel$Order;->heldTurn397k:I
    invoke-static {{}}, {P}Rules397k;->turn()I
    move-result v5
    if-ne v3, v5, :cond_6a
    add-int/lit8 v4, v4, -0x3
    invoke-static {{v1, v4}}, Ljava/lang/Math;->max(II)I"""
    return edit(text, "static duration(Ljava/util/List;Ljava/lang/String;)Ljava/lang/String;",
                old, old.replace("-0x3", "-0x1"))


def patch_end_turn(text):
    old = f"""    .registers 2
    .line 22
    :try_start_0
    sget-object v0, {P}CFG;->gameAction:{P}Game_Action;"""
    guard = f"""    invoke-static {{}}, {P}HudRoot399s43;->hudVisible()Z
    move-result v0
    if-eqz v0, :v529_manual
    return-void
    :v529_manual"""
    return guarded_edit(text, "static press()V", old, old.replace("    .line 22", guard + "\n    .line 22"))


def patch_menus(text):
    signature = "private static final addTime()Z"
    body = method(text, signature)
    if not body.startswith(".method " + signature + "\n    .registers 3\n"):
        raise ValueError("RTS.addTime: unexpected registers")
    # v1 remains false. v2 is dead after the view-mode comparison.
    head = f"""    :cond_3c
    sget-boolean v0, {P}CFG;->chooseProvinceMode:Z
    if-nez v0, :cond_88"""
    guard = f"""    invoke-static {{}}, {P}Clock399s43;->hudVisible()Z
    move-result v2
    if-eqz v2, :v529_move
    sget-boolean v0, {P}RTS;->PAUSE:Z
    if-nez v0, :cond_88
    goto :v529_disband
    :v529_move"""
    old, new = [head], [head, guard]
    for name, skip in (
        ("getInGame_ProvinceMoveUnits_Visible", ""),
        ("getInGame_ProvinceRecruit_Visible", ""),
        ("getInGame_ProvinceRegroupArmy_Visible", ""),
        ("getInGame_ProvinceDisband_Visible", ":v529_disband"),
        ("getInGame_ProvinceBuild_Visible", "if-nez v2, :v529_choose"),
        ("getInGame_ProvinceChooseProvince_Visible", ":v529_choose"),
        ("getVisible_InGame_FlagAction", ""),
        ("getVisible_InGame_Budget", "if-nez v2, :v529_event"),
        ("getVisibleInGame_Event", ":v529_event"),
    ):
        branch = "if-eqz v0, :cond_8d" if name == "getVisibleInGame_Event" else "if-nez v0, :cond_88"
        check = f"""    sget-object v0, {P}CFG;->menuManager:{P}MenuManager;
    invoke-virtual {{v0}}, {P}MenuManager;->{name}()Z
    move-result v0
    {branch}"""
        old.append(check)
        if skip:
            new.append("    " + skip)
        new.append(check)
    return guarded_edit(text, signature, "\n".join(old), "\n".join(new))


def patch_rts(text):
    signature = "protected static final updateTime()V"
    body = method(text, signature)
    ready = unique(r"^    if-nez v0, (:hud43_ready|:cond_d)$", body, signature)[1]
    old = f"""    .registers 6
    invoke-static {{}}, {P}Clock399s43;->syncState()Z
    move-result v0
    if-nez v0, {ready}
    invoke-static {{}}, {P}Clock399s43;->allowNativeTiming()Z"""
    hook = f"""    invoke-static {{}}, {P}Clock399s43;->tickBackgroundFromRts()Z
    move-result v0
    if-eqz v0, :v529_old_rts
    return-void
    :v529_old_rts"""
    text = guarded_edit(text, signature, old, old.replace(ready, ready + "\n" + hook))
    field = unique(r"^\.field protected static final MAX_SPEED:I = 0x[56]$", text, "RTS.MAX_SPEED")
    text = text[:field.end()-1] + "5" + text[field.end():]
    old = f"""    :cond_f
    const/4 p0, 0x6
    if-le v1, p0, :cond_14
    sput p0, {P}RTS;->SPEED:I"""
    text = edit(text, "protected static updateSpeed(I)V", old, old.replace("0x6", "0x5"))
    return patch_menus(text)


def patch_rto2(text):
    call = f"    invoke-static {{}}, {P}ClausewitzEngine399s50;->isSeamlessRtsTurn()Z"
    for signature, registers, label, first in (
        ("protected actionElement(I)V", 5, ":v530_action", f"    sget v0, {P}CFG;->FOG_OF_WAR:I"),
        ("protected drawScrollPos(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V",
         6, ":v530_scroll", "    if-nez p4, :cond_8"),
    ):
        head = f".method {signature}\n    .registers {registers}\n"
        guard = f"""{call}
    move-result v0
    if-eqz v0, {label}
    return-void
    {label}
"""
        text = edit(text, signature, head + first, head + guard + first)
        body = method(text, signature)
        if body.count(call) != 1 or body.count(label) != 2:
            raise ValueError(f"{signature}: conflicting RTO2 guard")
    return text


def patch_smali_tree(smali):
    root = Path(smali) / base.PKG
    # The inherited s43 installer expects its original contiguous syncState hook.
    installed = ":v529_old_rts" in (root / "RTS.smali").read_text(encoding="utf-8")
    if not installed:
        build_v527.patch_smali_tree(smali)
    clock = (root / "Clock399s43.smali").read_text(encoding="utf-8")
    for signature in ("public static hudVisible()Z", "public static tickBackgroundFromRts()Z"):
        method(clock, signature)
    changes = {}
    for name, patch in (("HourlyWarfare399s60", patch_hourly), ("HudRoot399s43", patch_root),
                        ("Daily398t", patch_daily), ("RTS", patch_rts), ("EndTurn325", patch_end_turn),
                        ("Menu_InGame_RTO2", patch_rto2)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v530 patch")
        if patched != original:
            if installed and name != "Menu_InGame_RTO2":
                raise ValueError(f"{name}: incomplete v529 overlay")
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)
    build_v527.build_v521.build_v520.build_v502.verify_smali_integrity(smali)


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
