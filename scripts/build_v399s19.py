#!/usr/bin/env python3
"""Build the v399s19 gameplay overlay from the pinned v399s9 DEX."""
from importlib import import_module
import re

import build_v399s15 as base
from v399s10_startup import P, PKG

HOOKS = (
    ("modes", "MapModes399s19"),
    ("hud", "TopMetrics399s19"),
    ("front", "AiFront399s19"),
    ("ally", "AllyRelief399s19"),
    ("defense", "AllianceDefense399s19"),
    ("orders", "PlanReadout399s19"),
    ("line_input", "LineInput399s19"),
    ("advance", "Advance399s19"),
)
OWNERS = tuple(owner for _, owner in HOOKS)


def check_gameplay_calls(smali):
    """Trace static calls from existing game methods through the new overlay."""
    root = smali / PKG
    methods = {}
    for owner in OWNERS:
        source = (root / (owner + ".smali")).read_text(encoding="utf-8")
        if not re.search(r"(?m)^\.class .* " + P + owner + r";$", source):
            raise ValueError(f"Unexpected gameplay class declaration: {owner}")
        for header in re.findall(r"(?m)^\.method (.+)$", source):
            *flags, signature = header.split()
            if "static" in flags and not {"abstract", "native"}.intersection(flags):
                methods[owner, signature] = "private" not in flags

    call = re.compile(r"(?m)^[ \t]*invoke-static(?:/range)?[ \t]+\{[^}]*\},[ \t]*"
                      + P + r"(" + "|".join(OWNERS) + r");->(\S+)")
    edges = {}
    pending = []
    for path in root.glob("*.smali"):
        source = path.read_text(encoding="utf-8")
        if "399s19;" not in source:
            continue
        caller = path.stem
        for block in source.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            origin = (caller, header.split()[-1])
            for target in call.findall(body.partition(".end method")[0]):
                owner, signature = target
                if target not in methods or (owner != caller and not methods[target]):
                    raise ValueError(f"{caller}: missing accessible static {owner}.{signature}")
                if caller in OWNERS:
                    edges.setdefault(origin, []).append(target)
                elif "399s19" not in caller:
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
    for module, _ in HOOKS:
        import_module("v399s19_" + module).patch_all(smali)
    check_gameplay_calls(smali)


def main():
    sources = sorted((base.ROOT / "src/v399s19-gameplay").glob("*.java"))
    base.main(version="v399s19", extra_sources=sources, post_overlay=patch_all, description=__doc__)


if __name__ == "__main__":
    main()
