"""Scope core-population reuse to three unit operations on the v399s23 overlay."""
import hashlib
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
HOOK = P + "ManpowerBatch399s24;->"
CIV = P + "Civilization;"
RESOURCES = f"{P}DivisionModel$State;{P}DivisionModel$Resources;"

# SHA-256 of each complete, LF-normalized caller. Keep the progress anchor
# because total0 has a second identical core invocation that must stay native.
TARGETS = {
    "ManpowerSupport": (
        "041b6655427cec310e6c68653649769ffced62a2b2763527a8329fad883eca8f",
        f"    invoke-static {{p0}}, {P}ManpowerSupport;->progress({CIV})V\n\n"
        f"    invoke-static {{p0}}, {P}ManpowerSupport;->core({CIV})J", 1),
    "MaintenanceSteps": (
        "6c2028a1448a96d294ff09b4b80e0d72bc8d0da6cbfab057beedc167b0112505",
        f"    invoke-static {{p0, p1}}, {P}DivisionModel;->replenish({RESOURCES})V", 1),
    "ArmyAutomation": (
        "a0ac09ab29c6fb87e93eb91c9ca5f38212798de7a67d7542e2c15478f7bb271b",
        f"    invoke-static {{p0}}, {P}AiRecruit380;->turn(I)V", 2),
    "Vol343": (
        "48f02281c1bfa1bb56c07570b6bef19cbb264b178b8f97fab3ee0fc50f3559d7",
        f"    invoke-static {{p1}}, {P}Ai318;->refit0(I)I", 1),
}


def patch(owner, source):
    digest, old, count = TARGETS[owner]
    call, _, signature = old.rpartition(";->")
    new = call.rpartition(P)[0] + HOOK + signature
    clean = source.replace(new, old)
    if clean.count(old) != count or hashlib.sha256(clean.encode()).hexdigest() != digest:
        raise ValueError(f"Unexpected v399s23 manpower caller: {owner}")
    updated = clean.replace(old, new)
    if source not in (clean, updated):
        raise ValueError(f"Incomplete manpower hooks in {owner}")
    return updated


def patch_all(smali):
    root = Path(smali) / PKG
    if not root.is_dir():
        root = Path(smali)
    staged = {}
    for owner in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        updated = patch(owner, source)
        if source != updated:
            newline = "\r\n" if "\r\n" in raw else "\n"
            staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Mixed v399s23 and v399s24 manpower hooks")
    for path, data in staged.items():
        path.write_bytes(data)
