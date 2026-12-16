#!/usr/bin/env python3
"""Build the v399s25 gameplay overlay on the pinned v399s9 base."""
from importlib import import_module
from pathlib import Path
import re
import shutil
from tempfile import TemporaryDirectory

import build_v399s24 as s24
from v399s10_startup import P, PKG

base = s24.base
SRC = s24.SRC
GAMEPLAY = SRC / "v399s25-gameplay"
REPLACED = s24.REPLACED
FRONT = "FrontWave399s25"
BAR = "CommandBar399s25"
RECOVERY = "Recovery399s25"
TAP = "BlankTap399s25"
ADDED = (FRONT, BAR, RECOVERY, TAP)
MODULES = ("wave", "commandbar", "recovery", "tap")

BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
DIVISION = P + "DivisionModel$Division;"
RESOURCES = P + "DivisionModel$Resources;"
COORDINATE = (REPLACED, "coordinate", "(ILjava/util/List;Ljava/util/List;)I")
PIN = (REPLACED, "pinFront399s25",
       f"(ILjava/util/Map;Ljava/util/Map;{P}DivisionRuntime$World;Ljava/util/Set;Ljava/util/Set;D)I")
SEND = (REPLACED, "send", f"(I{P}{REPLACED}$Wave;Ljava/util/Map;Ljava/util/Set;Ljava/util/Set;)I")
# Both smali and DEX checks use these exact caller and target descriptors.
CALLS = {
    ("FieldTouch", "up", "(II)Z"): {
        (TAP, "eligible", "()Z"): 1,
        (TAP, "handled", "(II)Z"): 1,
        ("SlotStrip", "leave", "()V"): 1,
    },
    ("Army378", "draw", f"({BATCH})V"): {
        (BAR, "begin", f"({BATCH})V"): 1,
        (BAR, "button", f"({BATCH}IZLjava/lang/String;)V"): 1,
        (BAR, "end", f"({BATCH})V"): 2,
    },
    ("ArmyDesk", "draw", f"({BATCH})V"): {
        (BAR, "box", f"({BATCH}IIII{COLOR}Ljava/lang/String;)V"): 1,
    },
    ("BattlePlans", "executeCore", f"(I{P}BattlePlans$Plan;Z)V"): {
        (FRONT, "allocate", "(ILjava/util/Set;Ljava/util/Set;Ljava/util/Map;Ljava/util/Map;)Ljava/util/Set;"): 1,
        (FRONT, "odds", "(Ljava/util/Set;ID)D"): 1,
        (FRONT, "rank", "(Ljava/util/Set;ILjava/util/List;)V"): 1,
        (FRONT, "coordinated", "(IILjava/util/Set;Ljava/util/Set;Ljava/util/Map;D)I"): 1,
    },
    ("DivisionManeuver", "recover", f"({DIVISION}{RESOURCES})Z"): {
        (RECOVERY, "blocked", f"({DIVISION}I)Z"): 1,
    },
    ("DivisionModel", "replenish", f"({P}DivisionModel$State;{RESOURCES})V"): {
        (RECOVERY, "skipNormal", f"({DIVISION}{RESOURCES})Z"): 1,
        (RECOVERY, "normal", "(D)D"): 1,
    },
    (REPLACED, "attack", "(ILjava/util/List;)I"): {COORDINATE: 1},
    COORDINATE: {PIN: 1, SEND: 2},
    PIN: {SEND: 1},
    SEND: {
        ("BattlePlans", "issue", "(IIILjava/util/List;)Z"): 1,
        ("BattlePlans", "coordinated", "(IILjava/util/Set;Ljava/util/Set;Ljava/util/Map;D)I"): 1,
        ("AiSupplyPlanner399s13", "recordAssaultOrder", "(III)V"): 1,
    },
}


def source_overrides():
    overrides = s24.source_overrides()
    original = SRC / "v399s20-gameplay" / (REPLACED + ".java")
    if overrides[original] != s24.GAMEPLAY / original.name:
        raise ValueError(f"Unexpected s24 replacement for {original}")
    overrides[original] = GAMEPLAY / original.name
    return overrides


def modules():
    return [import_module("v399s25_" + name) for name in MODULES]


def check_calls(smali):
    methods = {}
    required = set(CALLS).union(*CALLS.values())
    for owner in {key[0] for key in required}:
        source = (smali / PKG / (owner + ".smali")).read_text(encoding="utf-8")
        if source.splitlines()[0].split()[-1] != P + owner + ";":
            raise ValueError(f"Unexpected class declaration for {owner}")
        for block in source.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            *flags, signature = header.split()
            name, _, proto = signature.partition("(")
            key = (owner, name, "(" + proto)
            if key in required:
                if key in methods or {"native", "abstract"}.intersection(flags):
                    raise ValueError(f"Expected one implementation for {key}")
                methods[key] = (flags, body.partition(".end method")[0])
    missing = required - methods.keys()
    if missing:
        raise ValueError(f"Missing s25 implementations: {sorted(missing)}")

    for caller, expected in CALLS.items():
        for target, count in expected.items():
            owner, name, proto = target
            flags, _ = methods[target]
            if "static" not in flags or ("private" in flags and caller[0] != owner):
                raise ValueError(f"Missing accessible static {target}")
            invoke = r"(?m)^[ \t]*invoke-static(?:/range)?[ \t]+\{[^}\n]*\},[ \t]*"
            actual = len(re.findall(invoke + re.escape(P + owner + ";->" + name + proto) + "$",
                                    methods[caller][1]))
            if actual != count:
                raise ValueError(f"{caller}: expected {count} calls to {target}, found {actual}")


def patch_all(smali):
    for module in modules():
        module.patch_all(smali)
    check_calls(smali)


def post_overlay(smali):
    # A second run must still validate the exact pre-s25 input to every historical
    # patch, including the s19 whole-class fingerprints. Undo only our known
    # edits in an isolated copy, replay everything and demand byte identity.
    root = smali / PKG
    targets = {}
    for module in modules():
        for name in module.TARGETS:
            if name in targets:
                raise ValueError(f"Conflicting s25 patches for {name}")
            targets[name] = module
    if not any(b"399s25" in (root / (name + ".smali")).read_bytes() for name in targets):
        s24.post_overlay(smali)
        patch_all(smali)
        return

    with TemporaryDirectory(prefix="v399s25-replay-") as temp:
        stage = Path(temp) / "smali"
        shutil.copytree(smali, stage)
        for name, module in targets.items():
            path = stage / PKG / (name + ".smali")
            raw = path.read_bytes()
            newline = "\r\n" if b"\r\n" in raw else "\n"
            restored = module.restore(name, raw.decode("utf-8").replace("\r\n", "\n"))
            path.write_bytes(restored.replace("\n", newline).encode("utf-8"))
        s24.post_overlay(stage)
        patch_all(stage)
        for path in stage.rglob("*.smali"):
            original = smali / path.relative_to(stage)
            if original.read_bytes() != path.read_bytes():
                raise ValueError(f"Non-idempotent patch in {original}")


def main():
    s23 = s24.s23
    s22 = s23.s22
    sources = sorted((SRC / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(SRC / "v399s20-gameplay" / (owner + ".java") for _, owner in s22.s21.COMBAT))
    sources.extend(sorted(SRC / "v399s22-visual" / (owner + ".java") for owner in s22.VISUAL))
    sources.append(SRC / "v399s23-gameplay" / (s23.REFIT + ".java"))
    sources.extend(s24.GAMEPLAY / (owner + ".java") for owner in s24.ADDED)
    sources.extend(GAMEPLAY / (owner + ".java") for owner in ADDED)
    base.main(version="v399s25", extra_sources=sources, source_overrides=source_overrides(),
              post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
