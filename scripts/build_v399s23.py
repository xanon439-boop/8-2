#!/usr/bin/env python3
"""Build v399s23 gameplay changes on the v399s22 spectator chart overlay."""
from importlib import import_module
import re

import build_v399s22 as s22
from v399s10_startup import P, PKG

base = s22.base
REPLACEMENTS = (
    ("v399s10-startup", "StartupScenario399s10"),
    ("v399s13-supply-ai", "AiSupplyBudget399s13"),
    ("v399s15-complete", "AiForceProd399s15"),
    ("v399s15-complete", "TurnPerf399s15"),
    ("v399s20-gameplay", "AiBreakthrough399s20"),
    ("v399s20-gameplay", "ArmyStock399s20"),
)
REFIT = "AiRefit399s23"
ENTRY_POINTS = {
    ("ArmyStock399s20", "openingThreshold399s23", "()D"): ("ArmyStock399s20", "CountryData399s22"),
    (REFIT, "run", "(I)I"): ("Ai318",),
    (REFIT, "recruit", f"(I{P}DivisionModel$Template;D)D"): ("DivisionAi",),
    ("StartupScenario399s10", "prepareNewGame", "(Z)Z"): ("Menu_Games", "CFG"),
    ("Menu_Games", "showNewGame399s23", "()V"): ("Menu_Games", "CFG"),
    ("AiBreakthrough399s20", "evaluateAssault399s23", "(IIIDDDDLjava/util/Map;)D"): ("AiAssault288",),
}


def source_overrides():
    src = base.ROOT / "src"
    return {src / folder / (owner + ".java"): src / "v399s23-gameplay" / (owner + ".java")
            for folder, owner in REPLACEMENTS}


def check_entry(smali, owner, name, proto, callers):
    """Require each accessible implementation and a real call from each expected class."""
    root = smali / PKG
    text = (root / (owner + ".smali")).read_text(encoding="utf-8")
    descriptor = P + owner + ";"
    if not re.search(r"(?m)^\.class (?:\S+ )*" + re.escape(descriptor) + "$", text):
        raise ValueError(f"Unexpected class declaration: {owner}")
    signature = name + proto
    target = descriptor + "->" + signature
    definitions = [header.split()[:-1] for header in re.findall(r"(?m)^\.method (.+)$", text)
                   if header.split()[-1] == signature]
    if (len(definitions) != 1 or "static" not in definitions[0]
            or {"private", "abstract", "native"}.intersection(definitions[0])):
        raise ValueError(f"Missing accessible static {owner}.{signature}")
    registers = r"\{\}" if proto.startswith("()") else r"\{[^}\n]+\}"
    call = re.compile(r"(?m)^[ \t]*invoke-static(?:/range)?[ \t]+" + registers
                      + r",[ \t]*" + re.escape(target) + "$")
    for caller in callers:
        source = text if owner == caller else (root / (caller + ".smali")).read_text(encoding="utf-8")
        for block in source.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            if owner == caller and header.split()[-1] == signature:
                continue
            if call.search(body.partition(".end method")[0]):
                break
        else:
            raise ValueError(f"{caller}: missing call to {target}")


def patch_all(smali):
    for module in ("economy", "research", "readiness", "refit", "scenario", "assault", "icons"):
        import_module("v399s23_" + module).patch_all(smali)
    for entry, callers in ENTRY_POINTS.items():
        check_entry(smali, *entry, callers)


def post_overlay(smali):
    s22.post_overlay(smali)
    patch_all(smali)


def main():
    src = base.ROOT / "src"
    sources = sorted((src / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(src / "v399s20-gameplay" / (owner + ".java") for _, owner in s22.s21.COMBAT))
    sources.extend(sorted(src / "v399s22-visual" / (owner + ".java") for owner in s22.VISUAL))
    sources.append(src / "v399s23-gameplay" / (REFIT + ".java"))
    base.main(version="v399s23", extra_sources=sources, source_overrides=source_overrides(),
              post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
