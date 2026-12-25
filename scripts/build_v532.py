#!/usr/bin/env python3
"""v532: compact construction and province UI, retire plague spread and turn noise."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v531 as prev

version = "v532"
P = prev.P
HUD = P + "HudRoot399s43;->"
MENU = P + "SliderMenu;"
ACTION = "protected final actionElement(I)V"
base = prev.prev.base
unique = prev.prev.unique
method = prev.prev.method
edit = prev.prev.edit


def sources(root):
    repo = Path(__file__).resolve().parents[1]
    extra = list(prev.sources(root))
    for relative in ("v399s9-panel/GameUiPolish399s9.java", "v399s9-panel/CountryPanelAssets399s9.java", "v399s43-hud/HudRoot399s43.java"):
        expected = repo / "src" / relative
        matches = [path for path in extra if path.name == expected.name]
        if not expected.is_file() or (matches and matches != [expected]):
            raise ValueError(f"Expected exactly {expected}, got {matches}")
        if not matches:
            extra.append(expected)
    return extra


def patch_build(text):
    ctor = "protected constructor <init>()V"
    order = f"    invoke-static {{v7}}, {P}GameUiPolish399s9;->reorderBuildMenuElements(Ljava/util/List;)V"
    rail = f"    invoke-static {{v7, v5}}, {P}RailConstruction399s38;->append(Ljava/util/List;I)V"
    init = (f"    invoke-virtual/range {{v1 .. v9}}, {MENU}->initMenu("
            f"{P}SliderMenuTitle;IIIILjava/util/List;ZZ)V")
    for call in (order, rail):
        unique("^" + re.escape(call) + "$", method(text, ctor), call)
    text = edit(text, ctor, "\n".join((order, rail, init)), "\n".join((rail, order, init)))

    sig = "protected actionElement(I)V"
    # p0/p1 move to v2/v3, leaving v1 free for the boolean.
    get = f"""    invoke-virtual {{p0, p1}}, {prev.GET}
    move-result-object v0"""
    invoke = f"\n    invoke-virtual {{v0, p1}}, {prev.ELEMENT}->actionElement(I)V"
    guard = f"""
    invoke-static {{v0}}, {HUD}shouldBlockBuildClick({prev.ELEMENT})Z
    move-result v1
    if-eqz v1, :v532_build_ok
    return-void
    :v532_build_ok"""
    body = method(text, sig)
    regs = 4 if ":v532_build_ok" in body else 3
    if not body.startswith(f".method {sig}\n    .registers {regs}\n"):
        raise ValueError("Unexpected Build.actionElement registers")
    text = edit(text, sig, "    .registers 3", "    .registers 4")
    text = edit(text, sig, get + invoke, get + guard + invoke)
    if method(text, sig).count(":v532_build_ok") != 2:
        raise ValueError("Conflicting Build guard label")
    return text


def patch_info(text):
    draw = "protected draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V"
    # s48 generates .locals 9, baksmali reports 14 registers including p0..p4.
    head = unique(r"^\.method " + re.escape(draw) + r"\n    \.(?:locals 9|registers 14)$",
                  method(text, draw), draw)[0]
    gate = f"\n    invoke-static {{}}, {HUD}suppressLegacyResourceBox()Z"
    hide = f"\n    invoke-static/range {{p0 .. p0}}, {HUD}hideLegacyProvinceStats({MENU})V"
    text = edit(text, draw, head + gate, head + hide + gate)

    body = method(text, ACTION)
    unique(r"^    \.registers 9$", body, ACTION)
    click = f"    invoke-static/range {{p1 .. p1}}, {P}PBBridge;->provinceBuffClick(I)Z"
    branch = unique("^" + re.escape(click) + r"\n+    move-result v0\n+"
                    r"    if-eqz v0, (:cond_15|:cond_31)\n+    return-void\n+    \1$",
                    body, "province buff click")[0]
    reset = "\n    const/4 v0, 0x0"
    guard = f"""
    invoke-static/range {{p1 .. p1}}, {HUD}isLegacyProvinceStatIndex(I)Z
    move-result v0
    if-eqz v0, :v532_pinfo_ok
    return-void
    :v532_pinfo_ok"""
    text = edit(text, ACTION, branch + reset, branch + guard + reset)
    if method(text, ACTION).count(":v532_pinfo_ok") != 2:
        raise ValueError("Conflicting ProvinceInfo guard label")

    icons = "protected static final updateBuildingsList(I)V"
    if P + "Menu_InGame_ProvinceInfo;->lBuildingsImages:" not in method(text, icons):
        raise ValueError("Missing province building list")
    for name in ("WatchTower", "Library", "Farm", "Workshop", "Armoury"):
        call = f"    invoke-virtual {{v0}}, {P}Province;->getLevelOf{name}()I"
        text = edit(text, icons, call + "\n    move-result v0", f"    # v532: hide {name}" + reset)
        if f"->getLevelOf{name}()I" in method(text, icons):
            raise ValueError(f"Unexpected extra {name} check")
    return text


def patch_province(text):
    body = method(text, prev.VISIBLE)
    unique(r"^    \.registers 6$", body, prev.VISIBLE)
    layout = f"    invoke-static {{p0, v0, v1}}, {P}ProvinceBox389;->layout({MENU}II)V"
    compact = f"\n    invoke-static {{p0}}, {HUD}recompactProvinceActionBar({MENU})V"
    end = "\n    return-void"
    text = edit(text, prev.VISIBLE, layout + end, layout + compact + end)
    if not method(text, prev.VISIBLE).rstrip().endswith(compact + end):
        raise ValueError("Unexpected ProvinceAction.setVisible exit")

    head = f".method {ACTION}\n    .registers 5"
    def checks(indices):
        return "".join(f"\n    const/4 v0, 0x{i}\n    if-eq p1, v0, :v531_block" for i in indices)
    tail = """
    const/4 v0, 0x6
    if-ne p1, v0, :v531_continue
    :v531_block
    return-void
    :v531_continue"""
    text = edit(text, ACTION, head + checks((4, 5)) + tail,
                head + checks((1, 3, 4, 5)) + tail)
    body = method(text, ACTION)
    if body.count(":v531_block") != 5 or body.count(":v531_continue") != 2:
        raise ValueError("Conflicting ProvinceAction guard labels")
    return text


def patch_plague(text):
    for args, regs in (("", 9), ("I", 29)):
        sig = f"protected final startDisease({args})V"
        head = f".method {sig}\n    .registers {regs}"
        text = edit(text, sig, head, head + "\n    return-void")
    call = f"    invoke-virtual {{v1}}, {P}Plague_GameData;->spreadDisease()V"
    return edit(text, "protected final runPlagues()V", call, "    nop    # v532: skip spread")


def patch_turn(text):
    # Keep try ranges nonempty and tag each nop for repeatable count checks.
    events = (r"invoke-virtual/range \{v\d+ \.\. v\d+\}, " + re.escape(
        P + "EventsManager;->CreateNewExecutionEvent(I" + "Ljava/lang/String;" * 4 + ")V"))
    log_descriptor = "Lcom/badlogic/gdx/Application;->log(Ljava/lang/String;Ljava/lang/String;)V"
    logs = (r"invoke-interface(?: \{[vp]\d+, [vp]\d+, [vp]\d+\}|/range \{[vp]\d+ \.\. [vp]\d+\}), "
            + re.escape(log_descriptor))
    for name, pattern, minimum in (("execution", events, 4), ("log", logs, 20)):
        marker = "    nop    # v532: skip " + name
        patched, count = re.subn(r"^[ \t]*" + pattern + "$", marker, text, flags=re.M)
        prior = text.count(marker)
        if (prior and count) or count + prior < minimum or (name == "execution" and count + prior != 4):
            raise ValueError(f"Turn_Actions {name}: {count} calls, {prior} prior markers")
        text = patched
    if log_descriptor in text:
        raise ValueError("Turn_Actions still contains Application.log(String, String)")
    return text


def overlay(work_dir):
    prev.overlay(work_dir)
    root = Path(work_dir) / base.PKG
    changes = {}
    for name, patch in (("Menu_InGame_Build", patch_build),
                        ("Menu_InGame_ProvinceInfo", patch_info),
                        ("Menu_InGame_ProvinceAction", patch_province),
                        ("PlagueManager", patch_plague),
                        ("Turn_Actions", patch_turn)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v532 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)


patch_smali_tree = overlay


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
