#!/usr/bin/env python3
"""Build the v399s27 AI offensive and native spectator battle overlay."""
from hashlib import sha256
from importlib import import_module
from pathlib import Path
import re
import shutil
from tempfile import TemporaryDirectory

import build_v399s26 as s26
import v399s26_combat as combat
from v399s10_startup import P, PKG

s25 = s26.s25
base, SRC = s26.base, s26.SRC
GAMEPLAY = SRC / "v399s27-gameplay"
ADDED = ("BattleViewer399s27", "OffensiveGuard399s27")
REPLACED = s25.REPLACED
NEW_CLASSES = ADDED + (REPLACED + "$Ranked",)
MODULES = ("bubble", "ai")
declarations = s26.declarations
BLOCKED = (ADDED[1], "blocked", "(II)Z")
ROUTE = (REPLACED, "openRoute",
         f"(I{P}{REPLACED}$Origin;{P}DivisionRuntime$World;Ljava/util/Set;DD){P}{REPLACED}$Wave;")
JAVA_CALLS = {
    s25.COORDINATE: {BLOCKED: 2},
    (REPLACED, "evaluateAssault399s23", "(IIIDDDDLjava/util/Map;)D"): {BLOCKED: 1},
    s25.SEND: {BLOCKED: 1},
    ROUTE: {BLOCKED: 1},
    combat.RANK: {("Ai318", "pocket", f"({P}Ai318$Plan;II)Z"): 1},
}
TAP = ("ObserverBattle399s26", "tap", "(II)Z")
MENU = ("OrderMenu", "show", f"(Ljava/lang/String;Ljava/util/List;{P}OrderMenu$Pick;Ljava/lang/Runnable;)V")
REMOVED = {"detail", "side", "nation"}
BUBBLE = P + "DivisionMap$CombatBubble;"
OPEN = (ADDED[0], "open", f"({BUBBLE})Z")
MARKER = "Markers397r$Target"
INSTANCE_CALLS = {
    (MARKER, "<init>", f"(II{BUBBLE})V"): "direct",
    (MARKER, "valid", "()Z"): "virtual",
    (MARKER, "open", "()V"): "virtual",
}


def modules():
    return [import_module("v399s27_" + name) for name in MODULES]


def source_overrides():
    overrides = s25.source_overrides()
    original = SRC / "v399s20-gameplay" / (REPLACED + ".java")
    if overrides[original] != s25.GAMEPLAY / original.name:
        raise ValueError(f"Unexpected s25 replacement for {original}")
    overrides[original] = GAMEPLAY / original.name
    return overrides


def previous_targets():
    targets, _ = declarations(s26.modules())
    # The replacement Java already calls mainScore. Retain the s26 call audit.
    if targets.pop(REPLACED) is not combat:
        raise ValueError("Unexpected s26 AI writer")
    return targets


def final_calls():
    """All s26 and s27 static hooks. s25 is checked separately in full."""
    _, previous = declarations(s26.modules())
    _, current = declarations(modules())
    if previous.pop(TAP) != {MENU: 1} or current.get(TAP, {}).get(OPEN) != 1:
        raise ValueError("Unexpected spectator hook replacement")
    if JAVA_CALLS.keys() & current.keys():
        raise ValueError("Duplicate Java hook declaration")
    for caller, expected in (current | JAVA_CALLS).items():
        retained = previous.get(caller, {})
        if retained.keys() & expected.keys():
            raise ValueError(f"Duplicate call declaration for {caller}")
        previous[caller] = retained | expected
    return previous


def check_calls(smali):
    s25.check_calls(smali)
    calls = final_calls()
    required = set(calls).union(*calls.values(), INSTANCE_CALLS)
    methods = {}
    for owner in set(NEW_CLASSES + s26.ADDED) | {key[0] for key in required}:
        source = (smali / PKG / (owner + ".smali")).read_text(encoding="utf-8")
        if not re.fullmatch(r"\.class (?:\S+ )*" + re.escape(P + owner + ";"), source.partition("\n")[0]):
            raise ValueError(f"Unexpected class declaration for {owner}")
        for block in source.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            *flags, signature = header.split()
            name, _, proto = signature.partition("(")
            key = (owner, name, "(" + proto)
            if owner == TAP[0] and name in REMOVED:
                raise ValueError(f"Obsolete spectator method {key}")
            if key in required:
                body, end, _ = body.partition("\n.end method")
                if key in methods or {"native", "abstract"}.intersection(flags) or not end:
                    raise ValueError(f"Expected one implementation for {key}")
                methods[key] = (flags, body)
    missing = required - methods.keys()
    if missing:
        raise ValueError(f"Missing implementations: {sorted(missing)}")

    for caller, expected in calls.items():
        for target, count in expected.items():
            check_invoke(methods, caller, target, "static", count)
    for target, kind in INSTANCE_CALLS.items():
        check_invoke(methods, OPEN, target, kind, 1)
    for caller in (TAP, OPEN):
        obsolete = rf"(?:OrderMenu;->show|{TAP[0]};->(?:detail|side|nation))\("
        if re.search(r"(?m)^[ \t]*invoke-.*" + re.escape(P) + obsolete, methods[caller][1]):
            raise ValueError(f"Obsolete spectator popup in {caller}")


def check_invoke(methods, caller, target, kind, count):
    owner, name, proto = target
    flags, _ = methods[target]
    if ("static" in flags) != (kind == "static") or ("private" in flags and caller[0] != owner):
        raise ValueError(f"Missing accessible {kind} {target}")
    invoke = rf"(?m)^[ \t]*invoke-{kind}(?:/range)?[ \t]+\{{[^}}\n]*\}},[ \t]*"
    actual = len(re.findall(invoke + re.escape(P + owner + ";->" + name + proto) + "$",
                            methods[caller][1]))
    if actual != count:
        raise ValueError(f"{caller}: expected {count} calls to {target}, found {actual}")


def restore_source(module, name, source):
    original = module.restore(name, source)
    if sha256(original.encode()).hexdigest() != module.TARGETS[name]:
        raise ValueError(f"Wrong baseline for {name}")
    return original


def transform(smali, module, name, *, restore):
    path = smali / PKG / (name + ".smali")
    raw = path.read_bytes()
    source = raw.decode("utf-8").replace("\r\n", "\n")
    if "\r" in source or (b"\r\n" in raw and b"\n" in raw.replace(b"\r\n", b"")):
        raise ValueError(f"Inconsistent line endings for {name}")
    if restore:
        result = restore_source(module, name, source)
    else:
        result = combat._transform(name, source, False)
        if restore_source(module, name, result) != source:
            raise ValueError(f"Non-reversible combat patch in {name}")
    if b"\r\n" in raw:
        result = result.replace("\n", "\r\n")
    path.write_bytes(result.encode("utf-8"))


def apply_layers(smali):
    s25.post_overlay(smali)
    targets = previous_targets()
    for module in s26.modules():
        if module is combat:
            for name, writer in targets.items():
                if writer is combat:
                    transform(smali, module, name, restore=False)
        else:
            module.patch_all(smali)
    for name, module in targets.items():
        restore_source(module, name, (smali / PKG / (name + ".smali")).read_text(encoding="utf-8"))
    s26.check_calls(smali)
    patch_all(smali)


def patch_all(smali):
    patches = modules()
    targets, _ = declarations(patches)
    for module in patches:
        module.patch_all(smali)
    for name, module in targets.items():
        restore_source(module, name, (smali / PKG / (name + ".smali")).read_text(encoding="utf-8"))
    check_calls(smali)


def post_overlay(smali):
    targets, _ = declarations(modules())
    if not any(b"399s27" in (smali / PKG / (name + ".smali")).read_bytes() for name in targets):
        apply_layers(smali)
        return

    # Restore layers in reverse order in case two generations edit one class.
    with TemporaryDirectory(prefix="v399s27-replay-") as temp:
        stage = Path(temp) / "smali"
        shutil.copytree(smali, stage)
        for layer in (targets, previous_targets()):
            for name, module in layer.items():
                transform(stage, module, name, restore=True)
        apply_layers(stage)
        files = {p.relative_to(smali) for p in smali.rglob("*.smali")}
        if files != {p.relative_to(stage) for p in stage.rglob("*.smali")}:
            raise ValueError("Changed smali file set on replay")
        for path in files:
            if (smali / path).read_bytes() != (stage / path).read_bytes():
                raise ValueError(f"Non-idempotent patch in {path}")


def main():
    s24 = s25.s24
    s23 = s24.s23
    s22 = s23.s22
    sources = sorted((SRC / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(SRC / "v399s20-gameplay" / (owner + ".java") for _, owner in s22.s21.COMBAT))
    sources.extend(sorted(SRC / "v399s22-visual" / (owner + ".java") for owner in s22.VISUAL))
    sources.append(SRC / "v399s23-gameplay" / (s23.REFIT + ".java"))
    for version in (s24, s25):
        sources.extend(version.GAMEPLAY / (owner + ".java") for owner in version.ADDED)
    for folder, expected in ((s26.GAMEPLAY, s26.ADDED), (GAMEPLAY, ADDED + (REPLACED,))):
        if sorted(path.stem for path in folder.glob("*.java")) != sorted(expected):
            raise ValueError(f"Expected exactly {expected} under {folder}")
    sources.extend(s26.GAMEPLAY / (owner + ".java") for owner in sorted(s26.ADDED))
    sources.extend(GAMEPLAY / (owner + ".java") for owner in ADDED)
    final_calls()
    base.main(version="v399s27", extra_sources=sources, source_overrides=source_overrides(),
              post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
