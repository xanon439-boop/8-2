"""Run the player advance check before refreshFront and respect paused relief."""
import hashlib
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
PLAN = P + "BattlePlans$Plan;"
STATE = P + "DivisionModel$State;"
HOOK = P + "Advance399s19;->"

# ArmySlots.step has already replaced p2 with State. v1 is dead, v0 remains true.
STEP = f"""    invoke-static {{p0, p1, p2}}, {HOOK}before(I{PLAN}{STATE})Z

    move-result v1

    if-eqz v1, :advance_original_399s19

    return-void

    :advance_original_399s19
"""

# :cond_b1 follows native stale-entry cleanup and busy checks. v7 holds the
# division, v8 is scratch, and p0/p1 still hold the country and plan.
MARCH = f"""    invoke-static {{p0, p1, v7}}, {HOOK}skipRelief(I{PLAN}{P}DivisionModel$Division;)Z

    move-result v8

    if-nez v8, :goto_4c

"""

# The port routing pass sees the same roster. Test v4 before it becomes a
# province index. v5 is dead after the native moving check.
REINFORCE = f"""    invoke-static {{p0, p1, v4}}, {HOOK}skipRelief(I{PLAN}{P}DivisionModel$Division;)Z

    move-result v5

    if-nez v5, :cond_51

"""

TARGETS = (
    ("ArmySlots", "step", "91f5ec102b3eb75f768854096e7cd45e4073ffc428af05f06c4c962803d00918",
     f"    invoke-static {{p0, p1, p2, v0}}, {P}ArmySlots;->refreshFront(", STEP),
    ("FrontRoster", "march", "1d8c382c3be6591bdad6dac97e32d6c88af2773f82f101fa2da5dd6b232b4742",
     "    invoke-static {v4}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;\n\n"
     "    move-result-object v5\n\n    invoke-interface {v2, v5}, Ljava/util/Map;->get(", MARCH),
    ("ArmyTransit", "reinforce", "f2c2a0158bb9b54040f012e6047540af91eac24fabbfc3dc8f81382a5a15e0d6",
     f"    iget v4, v4, {P}DivisionModel$Division;->province:I", REINFORCE),
)


def _method(source, name):
    matches = list(re.finditer(r"(?ms)^\.method [^\n]* " + name + r"\(.*?^\.end method$", source))
    if len(matches) != 1:
        raise ValueError(f"Expected one {name} method")
    return matches[0]


def patch_all(smali: Path) -> None:
    root = smali / PKG
    if not root.is_dir():
        root = smali
    staged = {}
    for owner, name, digest, anchor, hook in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        match = _method(source, name)
        body = match.group()
        original = body.replace(hook, "", 1)
        if hashlib.sha256(original.encode()).hexdigest() != digest or anchor not in original:
            raise ValueError(f"{owner}.{name} layout changed")
        updated = original.replace(anchor, hook + anchor, 1)
        if source.count(HOOK) != int(body == updated) or body not in (original, updated):
            raise ValueError(f"Unexpected hook at {owner}.{name}")
        if body == original:
            result = source[:match.start()] + updated + source[match.end():]
            staged[path] = result.replace("\n", "\r\n") if "\r\n" in raw else result
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete v399s19 advance hooks")
    for path, result in staged.items():
        path.write_bytes(result.encode("utf-8"))
