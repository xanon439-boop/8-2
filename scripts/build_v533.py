#!/usr/bin/env python3
"""v533: retire legacy AI builders, actions, messages and menu gateways."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v532 as prev

version = "v533"
P = prev.P
HUD = prev.HUD
base = prev.base
method = prev.method
unique = prev.unique
edit = prev.edit


def sources(root):
    return prev.sources(root)


def registration(cls):
    return f"""    new-instance v2, {P}{cls};
    invoke-direct {{v2}}, {P}{cls};-><init>()V
    invoke-interface {{v1, v2}}, Ljava/util/List;->add(Ljava/lang/Object;)Z"""


def patch_ai(text):
    sig = "protected buildBuildings(I)V"
    for suffix in ("", "_Workshop", "_Library", "_Armoury", "_Tower", "_Invest", "_Invest_Development"):
        cls = "AI_Build_Option" + suffix
        text = edit(text, sig, registration(cls), f"    nop  # v533 retired {cls}")
    body = method(text, sig)
    for suffix in ("Port", "Supplies", "Fort", "NuclearReactor", "Bunker"):
        cls = "AI_Build_Option_" + suffix
        unique("^" + r"\n+".join(map(re.escape, registration(cls).splitlines())) + "$", body, cls)

    for name in ("assimilateProvinces(I)V", "hostFestivals(II)V", "happinessCrisis(I)V",
                 "useTechnologyPoints(I)V", "plunderProvince(II)Z"):
        sig = "protected final " + name
        head = unique(r"^\.method " + re.escape(sig) + r"\n    \.registers (\d+)$",
                      method(text, sig), sig)
        if name.endswith("Z"):
            if int(head[1]) < 4:
                raise ValueError(f"{sig}: v0 overlaps parameters")
            entry = "\n    const/4 v0, 0x0\n    return v0"
        else:
            entry = "\n    return-void"
        text = edit(text, sig, head[0], head[0] + entry)
    return text


def guard(text, sig, before, instructions, after=""):
    label = instructions.splitlines()[-1].strip()
    text = edit(text, sig, before + after, before + instructions + after)
    if method(text, sig).count(label) != instructions.count(label):
        raise ValueError(f"{sig}: conflicting label {label}")
    return text


def patch_messages(text):
    sig = f"protected final addMessage({P}Message;)V"
    call = f"    invoke-static {{v0}}, {P}DiplomacyTransition;->obsolete({P}Message_Type;)Z"
    branch = unique("^" + re.escape(call) + r"\n+    move-result v1\n+"
                    r"    if-eqz v1, (:cond_\w+)\n+    return-void\n+    \1$",
                    method(text, sig), "obsolete message guard")
    before = "\n".join(line for line in branch[0].splitlines() if line)
    return guard(text, sig, before, f"""
    invoke-static {{v0}}, {HUD}isLegacyMessageType({P}Message_Type;)Z
    move-result v1
    if-eqz v1, :v533_msg_ok
    return-void
    :v533_msg_ok""")


def patch_map_modes(text):
    before = f"""    invoke-virtual {{p1}}, {P}MenuElement;->getCurrent()I
    move-result p1"""
    after = f"""
    const/4 v1, 0x0
    invoke-virtual {{v0, p1, v1}}, {P}ViewsManager;->setActiveViewID(IZ)V"""
    return guard(text, prev.ACTION, before, f"""
    invoke-static {{p1}}, {HUD}isLegacyMapModeView(I)Z
    move-result v1
    if-eqz v1, :v533_mm_ok
    return-void
    :v533_mm_ok""", after)


def patch_civ_info(text):
    sig = "protected actionElement(I)V"
    body = method(text, sig)
    head = unique(r"^\.method " + re.escape(sig) + r"\n    \.registers (\d+)$", body, sig)
    registers = int(head[1])
    if not 3 <= registers <= 16:
        raise ValueError(f"{sig}: expected 3 to 16 registers, got {registers}")
    before = f"    invoke-virtual {{v0}}, {P}MenuManager;->setOrderOfMenu_InGame_CivInfo()V"
    after = unique(r"^    const/4 v0, 0x0\n+    if-eqz p1, (:\w+)$", body, sig)
    return guard(text, sig, before, """
    if-ltz p1, :v533_civ_ok
    const/4 v0, 0x3
    if-gt p1, v0, :v533_civ_ok
    return-void
    :v533_civ_ok""", f"\n    const/4 v0, 0x0\n    if-eqz p1, {after[1]}")


def overlay(work_dir):
    prev.overlay(work_dir)
    root = Path(work_dir) / base.PKG
    changes = {}
    for name, patch in (("AI_Style", patch_ai),
                        ("MessageBox_GameData", patch_messages),
                        ("Menu_InGame_MapModes", patch_map_modes),
                        ("Menu_InGame_CivInfo", patch_civ_info)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v533 patch")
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
