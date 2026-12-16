"""Resolve each forced land retreat immediately, before control is checked."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
TARGETS = {
    "Land397l": "35a3c13f678ad0c5185104f734a0610d91d92b849d9ceec24f5edcf1bbe27027",
}
PATCHED = {
    "Land397l": "7910febdf2f3c299d266d328f20777fc8e02eac32d9d4d367b0f2c049041b916",
}

DIVISION = f"L{PKG}/DivisionModel$Division;"
FORCE = f"L{PKG}/DivisionCombat$Force;"
STATE = f"L{PKG}/DivisionModel$State;"
LAND = f"L{PKG}/Land397l;"
HEADER = f".method static forced({FORCE}II)V"
BEFORE = f"""{HEADER}
    .registers 5

    .prologue
    .line 6
    iget v0, p0, {FORCE}->c:I

    invoke-static {{v0}}, L{PKG}/DivisionRuntime;->state(I){STATE}

    move-result-object v0

    iget-object v1, p0, {FORCE}->d:{DIVISION}

    invoke-static {{v0, v1, p1, p2}}, {LAND}->start({STATE}{DIVISION}II)V

    return-void
.end method
"""

# DivisionCombat commits existing withdrawals before this call and cancels the
# routed division's orders afterwards. Keep its route choice and recheck it.
# v0 = division, v1 = country, v2 = origin, v3 = scratch, p0..p2 = v4..v6.
# The combat loop visits each routed defender once per battle. Take one
# legal step even if another battle forced it back earlier this turn. With
# no route the caller skips forced and handles capture via captureTrapped399c.
# Sea and port retreats keep their original timing.
AFTER = f"""{HEADER}
    .registers 7

    .prologue
    .line 6
    iget-object v0, p0, {FORCE}->d:{DIVISION}

    iget v3, v0, {DIVISION}->men:I
    if-lez v3, :done

    invoke-static {{v0}}, {LAND}->pending({DIVISION})Z
    move-result v3
    if-nez v3, :done

    iget v1, p0, {FORCE}->c:I
    iget v2, v0, {DIVISION}->province:I
    if-eq v2, p1, :done

    invoke-static {{v1, v2, p1}}, {LAND}->legal(III)Z
    move-result v3
    if-eqz v3, :done

    iget v3, v0, {DIVISION}->retreatPort:I
    if-nez v3, :schedule

    invoke-static {{v2}}, L{PKG}/FrontlineRules;->province(I)L{PKG}/Province;
    move-result-object v3
    if-eqz v3, :done

    invoke-virtual {{v3}}, L{PKG}/Province;->getSeaProvince()Z
    move-result v3
    if-eqz v3, :immediate

    :schedule
    invoke-static {{v1}}, L{PKG}/DivisionRuntime;->state(I){STATE}
    move-result-object v3

    invoke-static {{v3, v0, p1, p2}}, {LAND}->start({STATE}{DIVISION}II)V
    return-void

    :immediate
    iput v2, v0, {DIVISION}->withdrawFrom397l:I

    const-wide/16 v1, 0x0
    invoke-static {{v0, v1, v2}}, L{PKG}/LandMarch;->target({DIVISION}J)V

    const/4 v3, 0x0
    iput-boolean v3, v0, {DIVISION}->marchAttack:Z
    iput-boolean v3, v0, {DIVISION}->exercising:Z

    invoke-static {{v0, p1, p2}}, L{PKG}/DivisionManeuver;->retreated({DIVISION}II)V

    invoke-static {{v0}}, {LAND}->clear({DIVISION})V

    :done
    return-void
.end method
"""


def _normalize(source):
    newline = "\r\n" if "\r\n" in source else "\n"
    lf = source.replace("\r\n", "\n")
    if "\r" in lf or lf.replace("\n", newline) != source:
        raise ValueError("Mixed line endings in retreat overlay")
    return lf, newline


def _change(owner, source, reverse):
    old, new = (AFTER, BEFORE) if reverse else (BEFORE, AFTER)
    expected = TARGETS if reverse else PATCHED
    if source.count(old) != 1:
        raise ValueError(f"Unexpected retreat anchor in {owner}")
    result = source.replace(old, new)
    if sha256(result.encode()).hexdigest() != expected[owner]:
        raise ValueError(f"Unexpected retreat result in {owner}")
    return result


def restore(owner: str, source: str) -> str:
    lf, newline = _normalize(source)
    if owner not in PATCHED or sha256(lf.encode()).hexdigest() != PATCHED[owner]:
        raise ValueError(f"Unexpected retreat patch in {owner}")
    return _change(owner, lf, True).replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    for owner, digest in TARGETS.items():
        path = root / (owner + ".smali")
        source, newline = _normalize(path.read_bytes().decode())
        if sha256(source.encode()).hexdigest() != digest:
            restore(owner, source)
            continue
        updated = _change(owner, source, False)
        if restore(owner, updated) != source:
            raise ValueError(f"Non-reversible retreat patch in {owner}")
        path.write_bytes(updated.replace("\n", newline).encode())
