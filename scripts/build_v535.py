#!/usr/bin/env python3
"""v535: fix FlagAction/ProvinceAction/Build/MapModes layout gaps, prune updateGameData dead loops & 287 more hot logs."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v534 as prev

version = "v535"
P = prev.P
HUD = prev.prev.HUD
base = prev.base
method = prev.method
unique = prev.unique
edit = prev.edit
strip_logs = prev.strip_logs


def sources(root):
    return prev.sources(root)


def patch_flag_action(text):
    sig = "protected setVisible(Z)V"
    body = method(text, sig)
    call = f"    invoke-static/range {{p0 .. p0}}, {HUD}cleanFlagActionBar({P}SliderMenu;)V"
    if call in body:
        return text
    anchor = f"    invoke-static {{p0, p1}}, {P}Fix358k;->refreshChat({P}SliderMenu;Z)V"
    return edit(text, sig, anchor, anchor + "\n" + call)


def patch_province_action(text):
    sig = "protected updateLanguage()V"
    body = method(text, sig)
    call = f"    invoke-static/range {{p0 .. p0}}, {HUD}recompactProvinceActionBar({P}SliderMenu;)V"
    if call in body:
        return text
    anchor = f"    invoke-static {{p0, v0, v1}}, {P}ProvinceBox389;->layout({P}SliderMenu;II)V"
    return edit(text, sig, anchor, anchor + "\n" + call)


def patch_turn_new_turn_update(text):
    sig = "protected static updateGameData()V"
    for name, expected in (("runSupportRebels", 2), ("updateNewColony", 2)):
        marker = f"    nop  # v535 retired {name}"
        body = method(text, sig)
        if re.search(r"^" + re.escape(marker) + r"$", body, re.M):
            if f"->{name}()V" in body:
                raise ValueError(f"Turn_NewTurn.updateGameData still calls {name}")
            continue
        pat = re.compile(rf"^    invoke-virtual \{{v\d+\}}, {re.escape(P)}Province;->{name}\(\)V$", re.M)
        new_body, count = pat.subn(marker, body)
        if count != expected:
            raise ValueError(f"Turn_NewTurn.updateGameData.{name}: expected {expected}, found {count}")
        text = text.replace(body, new_body, 1)

    body = method(text, sig)
    for req in (
        f"{P}Civilization;->setNuclearWeapons(",
        f"{P}Province_Population;->setPopulationOfCivID(",
        f"{P}Province;->updateArmy(",
        f"{P}Province_Core;->increaseOwnership(",
    ):
        if req not in body:
            raise ValueError(f"Turn_NewTurn.updateGameData missing required {req}")
    return text


def overlay(work_dir):
    prev.overlay(work_dir)
    root = Path(work_dir) / base.PKG
    targets = (
        ("Menu_InGame_FlagAction", patch_flag_action),
        ("Menu_InGame_ProvinceAction", patch_province_action),
        ("Turn_NewTurn", patch_turn_new_turn_update),
        ("AI_Style", lambda t: strip_logs(t, "AI_Style", 200)),
        ("Civilization", lambda t: strip_logs(t, "Civilization", 15)),
        ("Game", lambda t: strip_logs(t, "Game", 14)),
        ("TextSliderColorful_Line", lambda t: strip_logs(t, "TextSliderColorful_Line", 20)),
    )
    changes = {}
    for name, patch in targets:
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v535 patch")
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
