#!/usr/bin/env python3
"""Build the v399s20 land combat and spectator overlay from the pinned v399s9 DEX."""
from importlib import import_module
import re

import build_v399s19 as previous
from v399s10_startup import P, PKG

HOOKS = (
    ("balance", "LandBalance399s20"),
    ("ai", "AiBreakthrough399s20"),
    ("pace", "Pace399s20"),
    ("advance", "PlayerAdvance399s20"),
    ("wear", "CombatWear399s20"),
    ("stock", "ArmyStock399s20"),
    ("spectator", "Spectator399s20"),
)
OBSERVERS = ("ObserverCountry399s20", "ObserverEconomy399s20", "ObserverForces399s20")
OWNERS = tuple(owner for _, owner in HOOKS) + OBSERVERS


def check_gameplay_calls(smali):
    """Follow static and direct calls, including the private spectator loader."""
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
    for path in root.glob("*.smali"):
        source = path.read_text(encoding="utf-8")
        if "399s20;" not in source:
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
                elif "399s20" not in caller:
                    pending.append(target)

    reached = set()
    while pending:
        method = pending.pop()
        if method not in reached:
            reached.add(method)
            pending.extend(edges.get(method, ()))
    missing = set(OWNERS) - {owner for owner, _ in reached}
    missing.update(owner for owner in OBSERVERS if (owner, "rows(IILjava/util/List;)V") not in reached)
    if missing:
        raise ValueError(f"No reachable gameplay hook: {sorted(missing)}")


def patch_all(smali):
    """Apply only s20 so that replay does not rerun s19 against patched methods."""
    for module, _ in HOOKS:
        import_module("v399s20_" + module).patch_all(smali)
    check_gameplay_calls(smali)


def post_overlay(smali):
    previous.patch_all(smali)
    patch_all(smali)


def main():
    sources = [path for version in ("v399s19", "v399s20")
               for path in sorted((previous.base.ROOT / f"src/{version}-gameplay").glob("*.java"))]
    previous.base.main(version="v399s20", extra_sources=sources,
                       post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
