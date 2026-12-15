#!/usr/bin/env python3
"""Build the v399s21 native spectator overview with the v399s20 combat changes."""
from importlib import import_module
import re

import build_v399s19 as previous
import build_v399s20 as s20
from v399s10_startup import P, PKG

COMBAT = tuple((module, owner) for module, owner in s20.HOOKS
               if module in {"balance", "ai", "pace", "advance", "wear", "stock"})
HOOKS = COMBAT + (("spectator", "Spectator399s21"),)
OWNERS = tuple(owner for _, owner in HOOKS)
VERSIONS = ("399s20", "399s21")
RETIRED = ("Spectator399s20", *s20.OBSERVERS)
RETIRED_REFERENCE = re.compile(P + r"(" + "|".join(RETIRED) + r")(?=[;$])")


def check_gameplay_calls(smali):
    """Follow static and direct calls, from existing game methods into both overlays."""
    root = smali / PKG
    methods = {}
    for owner in OWNERS:
        source = (root / (owner + ".smali")).read_text(encoding="utf-8")
        if not re.search(r"(?m)^\.class .* " + P + owner + r";$", source):
            raise ValueError(f"Unexpected gameplay class declaration: {owner}")
        for header in re.findall(r"(?m)^\.method (.+)$", source):
            *flags, signature = header.split()
            if {"abstract", "native"}.intersection(flags):
                continue
            if "static" in flags:
                kind = "static"
            elif "private" in flags or "constructor" in flags:
                kind = "direct"
            else:
                continue
            methods[kind, owner, signature] = "private" not in flags

    call = re.compile(r"(?m)^[ \t]*invoke-(static|direct)(?:/range)?[ \t]+\{[^}]*\},[ \t]*"
                      + P + r"(" + "|".join(OWNERS) + r");->(\S+)")
    edges = {}
    pending = []
    for path in smali.rglob("*.smali"):
        source = path.read_text(encoding="utf-8")
        if not any(version in source for version in VERSIONS):
            continue
        retired = RETIRED_REFERENCE.search(source)
        if retired:
            raise ValueError(f"{path}: retired spectator type {retired.group(1)}")
        if path.parent != root:
            continue
        caller = path.stem
        for block in source.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            origin = (caller, header.split()[-1])
            for kind, owner, signature in call.findall(body.partition(".end method")[0]):
                public = methods.get((kind, owner, signature))
                if public is None or (owner != caller and not public):
                    raise ValueError(f"{caller}: missing accessible {kind} {owner}.{signature}")
                target = (owner, signature)
                if caller in OWNERS:
                    edges.setdefault(origin, []).append(target)
                elif not any(version in caller for version in VERSIONS):
                    pending.append(target)

    reached = set()
    while pending:
        method = pending.pop()
        if method not in reached:
            reached.add(method)
            pending.extend(edges.get(method, ()))
    missing = set(OWNERS) - {owner for owner, _ in reached}
    if missing:
        raise ValueError(f"No reachable gameplay hook: {sorted(missing)}")


def patch_all(smali):
    """Replay the six combat patches and the replacement spectator patch only."""
    for module, _ in COMBAT:
        import_module("v399s20_" + module).patch_all(smali)
    import_module("v399s21_spectator").patch_all(smali)
    check_gameplay_calls(smali)


def post_overlay(smali):
    previous.patch_all(smali)
    patch_all(smali)


def main():
    src = previous.base.ROOT / "src"
    sources = sorted((src / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(src / "v399s20-gameplay" / (owner + ".java") for _, owner in COMBAT))
    sources.extend(sorted((src / "v399s21-gameplay").glob("*.java")))
    previous.base.main(version="v399s21", extra_sources=sources,
                       post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
