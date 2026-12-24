#!/usr/bin/env python3
"""Build v399s28 AI continuation, fronts, organization, technology and night lighting."""
from hashlib import sha256
from pathlib import Path
import shutil
from tempfile import TemporaryDirectory

import build_v399s27 as s27
import v399s28_ai as ai
import v399s28_fill as fill
import v399s28_org as org
import v399s28_cost as cost
import v399s28_ui as ui
import v399s28_traits as traits
import v399s28_scale as scale
import v399s28_industry as industry
import v399s28_research as research
import v399s28_cap_ui as cap_ui
import v399s28_lights as lights
import v399s28_atlas as atlas
from v399s10_startup import P, PKG

base, SRC = s27.base, s27.SRC
GAMEPLAY = SRC / "v399s28-gameplay"
STOCK = "ArmyStock399s20"
ADDED = (ai.COMMIT, ai.VACANCY, fill.HOOK, org.HOOK, cost.HOOK, traits.HOOK, industry.HOOK,
         research.HOOK, lights.HOOK, lights.ATLAS)
STATS, WIDTH = "ArmyStats399s26", "WidthBatch399s24"
MODULES = (ai, fill, traits, lights, research, cap_ui)
FIRST, CALLS = s27.declarations(MODULES)
if FIRST.keys() & industry.TARGETS.keys() or CALLS.keys() & industry.CALLS.keys():
    raise ValueError("Unexpected s28 factory hook overlap")
FIRST.update({name: industry for name in industry.TARGETS})
CALLS.update(industry.CALLS)
SECOND, EXTRA = s27.declarations((org,))
THIRD, EXPENSES = s27.declarations((cost,))
FOURTH, READINESS = s27.declarations((scale,))
if FIRST.keys() & SECOND.keys() != {"BattlePlans"} or CALLS.keys() & EXTRA.keys():
    raise ValueError("Unexpected s28 layer overlap")
CALLS.update(EXTRA)
for caller, hooks in (EXPENSES | READINESS).items():
    inherited = CALLS.get(caller, {})
    if inherited.keys() & hooks.keys():
        raise ValueError(f"Repeated s28 call: {caller}")
    CALLS[caller] = inherited | hooks
# Undo layers in reverse order. The earliest writer owns the s27 fingerprint.
LAYERS = (FOURTH, {name: ui for name in ui.TARGETS}, THIRD, SECOND, FIRST)
TARGETS = {}
for writers in LAYERS:
    TARGETS.update(writers)
STATE = P + "DivisionModel$State;"
JOB = P + "DivisionCombat$Job;"
DIV = P + "DivisionModel$Division;"
RESOURCES = P + "DivisionModel$Resources;"
LIST = ai.LIST
CONTINUE = (STOCK, "continueAttack", f"({JOB}{STATE})Z")
EQUIPPED = (STOCK, "equipped", f"({DIV}D)Z")
OPPOSITION = P + ai.COMMIT + "$Opposition;"
DISPATCH = (ai.COMMIT, "issue", f"({OPPOSITION}II{DIV})Z")
OCCUPATION = (ai.COMMIT, "occupation", f"(III{LIST})Z")
CALLS.update({
    ("Rules397k", "hold", f"({JOB}{LIST}{LIST}I)Z"): {CONTINUE: 1},
    CONTINUE: {("Equipment", "movable", f"({DIV})Z"): 1, EQUIPPED: 0},
    (STOCK, "ready", f"({DIV})Z"): {EQUIPPED: 1},
    (STOCK, "guard", f"({STATE}{LIST}II{RESOURCES})V"): {OCCUPATION: 1},
    DISPATCH: {("BattlePlans", "issue", ai.ARGS + "Z"): 1},
    ai.FILTER: {("AiAssault288", "filter", ai.ARGS + LIST): 1},
    ai.ALLOW: {("Pace399s20", "allow", ai.ARGS + "Z"): 1},
    (ai.VACANCY + "$Target", "send", f"({OPPOSITION}{ai.SET}D)D"): {
        DISPATCH: 1, ("AiSupplyPlanner399s13", "recordAssaultOrder", "(III)V"): 1},
})


def source_overrides():
    original = SRC / "v399s20-gameplay" / (STOCK + ".java")
    overrides = s27.source_overrides()
    if overrides.get(original) != SRC / "v399s23-gameplay" / original.name:
        raise ValueError("Unexpected stock baseline")
    overrides[original] = GAMEPLAY / original.name
    for version, name in ((26, STATS), (24, WIDTH)):
        source = SRC / f"v399s{version}-gameplay" / (name + ".java")
        if source in overrides:
            raise ValueError(f"Unexpected prior override of {name}")
        overrides[source] = GAMEPLAY / source.name
    return overrides


def check_calls(smali):
    s27.check_calls(smali)
    methods = {}
    required = set(CALLS).union(*CALLS.values())
    for owner in set(ADDED) | {key[0] for key in required}:
        source = (smali / PKG / (owner + ".smali")).read_text(encoding="utf-8")
        if source.partition("\n")[0].split()[-1] != P + owner + ";":
            raise ValueError(f"Unexpected declaration for {owner}")
        for block in source.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            *flags, signature = header.split()
            name, _, proto = signature.partition("(")
            key = (owner, name, "(" + proto)
            if key in required:
                body, end, _ = body.partition("\n.end method")
                if key in methods or not end or {"abstract", "native"}.intersection(flags):
                    raise ValueError(f"Expected one implementation for {key}")
                methods[key] = (flags, body)
    if required - methods.keys():
        raise ValueError(f"Missing hooks: {sorted(required - methods.keys())}")
    for caller, expected in CALLS.items():
        for target, count in expected.items():
            s27.check_invoke(methods, caller, target, "static", count)


def restore(owner, source):
    for layer in LAYERS:
        if owner in layer:
            source = s27.restore_source(layer[owner], owner, source)
    return source


def installed(smali):
    status = set()
    for owner, module in TARGETS.items():
        source = (smali / PKG / (owner + ".smali")).read_bytes().decode()
        normal = source.replace("\r\n", "\n")
        if "\r" in normal or ("\r\n" in source and "\n" in source.replace("\r\n", "")):
            raise ValueError(f"Mixed line endings for {owner}")
        patched = sha256(normal.encode()).hexdigest() != module.TARGETS[owner]
        if patched:
            restore(owner, normal)
        status.add(patched)
    if len(status) != 1:
        raise ValueError("Partial s28 overlay")
    return status.pop()


def patch_all(smali):
    if not installed(smali):
        for module in (*MODULES, industry, org, cost, ui, scale):
            module.patch_all(smali)
    if not installed(smali):
        raise ValueError("Missing s28 overlay")
    check_calls(smali)


def post_overlay(smali):
    if not any(b"399s28" in (smali / PKG / (owner + ".smali")).read_bytes() for owner in TARGETS):
        s27.post_overlay(smali)
        patch_all(smali)
        return
    if not installed(smali):
        raise ValueError("Mixed s28 overlay")
    # Replay the previous generation on a restored copy, never on the caller's tree.
    with TemporaryDirectory(prefix="v399s28-replay-") as temp:
        tree = Path(temp) / "tree"
        shutil.copytree(smali, tree)
        for layer in LAYERS:
            for owner, module in layer.items():
                s27.transform(tree, module, owner, restore=True)
        s27.post_overlay(tree)
        patch_all(tree)
        for owner in TARGETS:
            path = PKG + "/" + owner + ".smali"
            if (tree / path).read_bytes() != (smali / path).read_bytes():
                raise ValueError(f"Non-idempotent replay of {owner}")
        check_calls(smali)


def main():
    s26, s25 = s27.s26, s27.s25
    s24 = s25.s24
    s23 = s24.s23
    s22 = s23.s22
    sources = sorted((SRC / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(SRC / "v399s20-gameplay" / (owner + ".java") for _, owner in s22.s21.COMBAT))
    sources.extend(sorted(SRC / "v399s22-visual" / (owner + ".java") for owner in s22.VISUAL))
    sources.append(SRC / "v399s23-gameplay" / (s23.REFIT + ".java"))
    for version in (s24, s25):
        sources.extend(version.GAMEPLAY / (owner + ".java") for owner in version.ADDED)
    for folder, expected, extra in ((s26.GAMEPLAY, sorted(s26.ADDED), ()),
                                    (s27.GAMEPLAY, s27.ADDED, (s27.REPLACED,)),
                                    (GAMEPLAY, ADDED, (STOCK, STATS, WIDTH))):
        if sorted(p.stem for p in folder.glob("*.java")) != sorted([*expected, *extra]):
            raise ValueError(f"Unexpected Java files under {folder}")
        sources.extend(folder / (owner + ".java") for owner in expected)
    source = GAMEPLAY / (lights.ATLAS + ".java")
    if source.read_text(encoding="utf-8") != atlas.java_source():
        raise ValueError("Regenerate UrbanAtlas399s28.java using scripts/v399s28_atlas.py")
    base.main(version="v399s28", extra_sources=sources, source_overrides=source_overrides(),
              post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
