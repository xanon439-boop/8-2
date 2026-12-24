"""Check the AI reserve before creating a land order and before extending combat."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HELPER = P + "ArmyStock399s20;"
STATE = P + "DivisionModel$State;"
WORLD = P + "DivisionModel$Resources;"
JOB = P + "DivisionCombat$Job;"

# p0..p3 are v11..v14. p1 is now a List of resolved divisions, v2 the origin.
HOSTILE = f"""    invoke-static {{v5, v6}}, {P}ArmyStrategy;->hostile(I{P}Province;)Z

    move-result v5

    if-eqz v5, :cond_75

"""
GUARD = (f"    invoke-static {{p0, p1, v2, p2, p3}}, {HELPER}->guard("
         f"{STATE}Ljava/util/List;II{WORLD})V\n\n")

# p0 is v10. v4 still contains the state and v0 is dead at :cond_ad.
CLEAN = "    :cond_ad\n"
CONTINUE = f"""    invoke-static {{p0, v4}}, {HELPER}->continueAttack({JOB}{STATE})Z
    move-result v0
    if-nez v0, :s20_stock_ok
    return v0

    :s20_stock_ok
"""

TARGETS = (
    ("DivisionModel", f"order({STATE}Ljava/util/Collection;I{WORLD}){P}DivisionModel$Order;",
     "eece3d353332f2bc6b190946ad3f6b136ee6f351044579f7af3b035a5adfa016", HOSTILE, GUARD),
    ("Rules397k", f"hold({JOB}Ljava/util/List;Ljava/util/List;I)Z",
     "c608db6404ce5be51ca7aa37dc152fbdba20bf4ba500b570a6a9fc9adfd51910", CLEAN, CONTINUE),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for owner, signature, digest, anchor, hook in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        matches = list(re.finditer(r"(?ms)^\.method [^\n]* " + re.escape(signature)
                                   + r"\n.*?^\.end method$", source))
        if len(matches) != 1 or not source.startswith(f".class final {P}{owner};\n"):
            raise ValueError(f"Expected a single {owner}.{signature}")
        match = matches[0]
        body = match.group()
        original = body.replace(anchor + hook, anchor, 1)
        if original.count(anchor) != 1 or sha256(original.encode()).hexdigest() != digest:
            raise ValueError(f"Unexpected method layout in {owner}")
        if source.count(HELPER) != int(body != original):
            raise ValueError(f"Misplaced or duplicate stock check in {owner}")
        if body == original:
            updated = source[:match.start()] + body.replace(anchor, anchor + hook) + source[match.end():]
            staged[path] = updated.replace("\n", "\r\n") if "\r\n" in raw else updated
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete v399s20 stock hooks")
    for path, result in staged.items():
        path.write_bytes(result.encode("utf-8"))
