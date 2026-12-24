#!/usr/bin/env python3
"""Build v399s29 gap coverage, rest and native battle UI on the full s28 release."""
from hashlib import sha256
from pathlib import Path
import re
import shutil
from tempfile import TemporaryDirectory

import build_v399s28 as s28
import v399s29_balance as balance
import v399s29_fill as fill
import v399s29_hold as hold
import v399s29_panel as panel
import v399s29_rest as rest
from v399s10_startup import P, PKG

s27, base, SRC = s28.s27, s28.base, s28.SRC
GAMEPLAY = SRC / "v399s29-gameplay"
ADDED = (panel.HOOK, "BattleFigures399s29", balance.HOOK)
REPLACED = {s28.fill.HOOK: s28.GAMEPLAY, s28.ai.COMMIT: s28.GAMEPLAY,
            "BattleViewer399s27": s27.GAMEPLAY}
MODULES = (fill, rest, balance, panel, hold)


def declarations(modules):
    targets, calls = {}, {}
    for module in modules:
        for owner, digest in module.TARGETS.items():
            if owner in targets or not re.fullmatch("[0-9a-f]{64}", digest):
                raise ValueError(f"Conflicting or invalid s29 target {owner}")
            targets[owner] = module
        if calls.keys() & module.CALLS.keys() or not module.TARGETS:
            raise ValueError(f"Conflicting or empty s29 module {module.__name__}")
        calls.update(module.CALLS)
    return targets, calls


TARGETS, CALLS = declarations(MODULES)


def source_overrides():
    overrides = s28.source_overrides()
    for name, folder in REPLACED.items():
        original = folder / (name + ".java")
        if original in overrides or original in overrides.values():
            raise ValueError(f"Unexpected prior override of {name}")
        overrides[original] = GAMEPLAY / original.name
    return overrides


def check_calls(smali):
    s28.check_calls(smali)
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
    return s27.restore_source(TARGETS[owner], owner, source)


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
        raise ValueError("Partial s29 overlay")
    return status.pop()


def patch_all(smali):
    if not installed(smali):
        for module in MODULES:
            module.patch_all(smali)
    if not installed(smali):
        raise ValueError("Missing s29 overlay")
    check_calls(smali)


def post_overlay(smali):
    if not any(b"399s29" in (smali / PKG / (owner + ".smali")).read_bytes() for owner in TARGETS):
        s28.post_overlay(smali)
        patch_all(smali)
        return
    if not installed(smali):
        raise ValueError("Mixed s29 overlay")
    # Replay the previous generation on a restored copy, never on the caller's tree.
    with TemporaryDirectory(prefix="v399s29-replay-") as temp:
        tree = Path(temp) / "tree"
        shutil.copytree(smali, tree)
        for owner, module in TARGETS.items():
            s27.transform(tree, module, owner, restore=True)
        s28.post_overlay(tree)
        patch_all(tree)
        for owner in TARGETS:
            path = PKG + "/" + owner + ".smali"
            if (tree / path).read_bytes() != (smali / path).read_bytes():
                raise ValueError(f"Non-idempotent replay of {owner}")
        check_calls(smali)


def gameplay_sources():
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
                                    (s28.GAMEPLAY, s28.ADDED, (s28.STOCK, s28.STATS, s28.WIDTH)),
                                    (GAMEPLAY, ADDED, REPLACED)):
        if sorted(p.stem for p in folder.glob("*.java")) != sorted([*expected, *extra]):
            raise ValueError(f"Unexpected Java files under {folder}")
        sources.extend(folder / (owner + ".java") for owner in expected)
    source = s28.GAMEPLAY / (s28.lights.ATLAS + ".java")
    if source.read_text(encoding="utf-8") != s28.atlas.java_source():
        raise ValueError("Regenerate UrbanAtlas399s28.java using scripts/v399s28_atlas.py")
    return sources


def main():
    base.main(version="v399s29", extra_sources=gameplay_sources(), source_overrides=source_overrides(),
              post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
