"""Migrate excessive saved organization and scale readiness to a division's cap."""
from hashlib import sha256

from v399s28_cost import DIV, STATE, LIST, P, PKG, _call, _normalize

# DivisionManeuver already contains the s28 advance expense.
TARGETS = {
    "DivisionModel$State": "c1f7c019525177b7c5e9fdeb73a12aca98219bba236e162c939f3df5247212bb",
    "AttackReadiness": "0eeb25b9e3e8e1340246f121296e837f28a78fd1b7052379d8fdaf67b15ed796",
    "CombatWidth": "c6531809e145729ff87053a18507f12eac9ac4b3fb5c0e77aa9d2a4491ff7bdf",
    "AiEncirclement": "18bdd36f8fddfd4b53fa3bbe44043e71030715e05f1a9c951b974d3af0e60d1f",
    "DivisionManeuver": "f634660abcc9ed8da4cb97693f93bc61d23bd12893a8560fdca83eb8cf3ac197",
}
ORG = "Organization399s28"
LOAD = ("DivisionModel$State", "readObject", "(Ljava/io/ObjectInputStream;)V")
STABLE = ("AttackReadiness", "stable", f"({DIV}D)Z")
DIRECTIONS = ("CombatWidth", "directions", f"({LIST}I)I")
WORN = ("AiEncirclement", "wornDown", f"({DIV})Z")
COVER = ("DivisionManeuver", "turnlogBody_destination", f"(I{DIV}{LIST})I")
LOADED = (ORG, "loaded", f"({STATE})V")
ATTACK = (ORG, "attack", f"({DIV}D)Z")
NORMAL = (ORG, "normal", f"({DIV})D")
GUARD = (ORG, "cover", f"({DIV})Z")
CALLS = {
    LOAD: {LOADED: 1}, STABLE: {ATTACK: 1}, DIRECTIONS: {NORMAL: 1},
    WORN: {ATTACK: 1}, COVER: {GUARD: 1},
}

EDITS = {
    LOAD: ("    return-void\n", _call(LOADED, "p0") + "    return-void\n"),
    STABLE: (f"""    invoke-virtual {{p0}}, {DIV}->cap()D

    move-result-wide v0

    const-wide v2, 0x3feb333333333333L    # 0.85

    mul-double/2addr v0, v2

    invoke-static {{p1, p2, v0, v1}}, Ljava/lang/Math;->min(DD)D

    move-result-wide v0

    iget-wide v2, p0, {DIV}->stability:D

    cmpl-double v4, v2, v0

    if-ltz v4, :cond_16
""", _call(ATTACK, "p0, p1, p2") + "    move-result v4\n    if-eqz v4, :cond_16\n"),
    DIRECTIONS: ("    const-wide/high16 v13, 0x4044000000000000L    # 40.0\n",
                 _call(NORMAL, "v5") + "    move-result-wide v13\n"),
    WORN: (f"""    iget-wide v0, p0, {DIV}->stability:D

    const-wide/high16 v2, 0x403e000000000000L    # 30.0

    cmpg-double v4, v0, v2

    if-ltz v4, :cond_f
""", "    const-wide/high16 v2, 0x403e000000000000L    # 30.0\n"
      + _call(ATTACK, "p0, v2, v3") + "    move-result v4\n    if-eqz v4, :cond_f\n"),
    COVER: (f"""    iget-wide v3, v5, {DIV}->stability:D

    const-wide/high16 v21, 0x4044000000000000L    # 40.0

    cmpl-double v9, v3, v21

    if-ltz v9, :cond_ed
""", _call(GUARD, "v5") + "    move-result v9\n    if-eqz v9, :cond_ed\n"),
}


def _change(name, source, reverse):
    for (owner, method, proto), (old, new) in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        if reverse:
            old, new = new, old
        if not end or source.count(header) != 1 or body.count(old) != 1:
            raise ValueError(f"Unexpected readiness anchor in {name}.{method}")
        source = head + header + body.replace(old, new) + end + tail
    return source


def restore(name, source):
    source, newline = _normalize(source)
    original = _change(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected readiness baseline in {name}")
    return original.replace("\n", newline)


def patch_all(smali):
    staged = {}
    for name, digest in TARGETS.items():
        path = smali / PKG / (name + ".smali")
        source, newline = _normalize(path.read_bytes().decode())
        if sha256(source.encode()).hexdigest() != digest:
            restore(name, source)
            continue
        updated = _change(name, source, False)
        if restore(name, updated) != source:
            raise ValueError(f"Non-reversible readiness patch in {name}")
        staged[path] = updated.replace("\n", newline).encode()
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial readiness installation")
    for path, data in staged.items():
        path.write_bytes(data)
