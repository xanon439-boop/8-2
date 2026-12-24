"""Charge organization once per completed leg, after the s28 readiness layer."""
from hashlib import sha256
import json
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "MoveCost399s28"
TARGETS = {
    "DivisionCombat": "c58964210e154e327a74ed2e79c00ed44381c0e112ffe79cadf634ee3b57bb7f",
    "DivisionManeuver": "5557c27b990fb0691547522b3259cae4d1202863e1b4b77f074511057b662150",
    "Rail398t": "6cd7d7e319eba46243a0606092b2a426355e6b142315d2712baec5c49b892c6b",
    "Rail398t$Request": "d039a429b5e1bbe998d8060be3e1bf0da818350684a0fa773894907d294319e6",
    "MobileReserve": "0d5925229133214d44a65ae870ae33ba7682f645d28fa5fd4aa2c15fe8c7893f",
    "LandingCombat": "9aaef69154903838e0ea181c1dc2d736ea1b2acc165f4a1b9cd549cdaba81882",
}
STATE, DIV = P + "DivisionModel$State;", P + "DivisionModel$Division;"
FORCE, JOB = P + "DivisionCombat$Force;", P + "DivisionCombat$Job;"
PANEL, LIST = P + "DivisionUi$Panel;", "Ljava/util/List;"
RESOLVE = ("DivisionCombat", "turnlogBody_resolve", f"({LIST}I)V")
RAIL = ("Rail398t", "advance", f"(I{STATE})V")
REQUEST = ("Rail398t$Request", "<init>", f"(II{STATE}Ljava/util/Set;)V")
ROUTES = ("MobileReserve", "turnlogBody_checkRoutes", f"({LIST})V")
BASE = ("DivisionManeuver", "advanceCost", f"({DIV}I)D")
ADVANCED = ("DivisionManeuver", "advanced", f"({DIV}I)D")
RETREAT = ("DivisionManeuver", "retreated", f"({DIV}II)V")
SEA = ("LandingCombat", "retreatCountry", "(I)V")
ARRIVED = (HOOK, "arrived", f"({FORCE}I)V")
STEP = (HOOK, "step", f"({DIV}I)V")
ADVANCE = (HOOK, "advance", f"({DIV}D)D")
PREVIEW = (HOOK, "preview", f"({DIV}[I)D")
SECOND = (HOOK, "secondLeg", f"({JOB}I)Z")
READY_AT = ("Organization399s28", "readyAt", f"({DIV}D)Z")
CALLS = {
    RESOLVE: {ARRIVED: 1, ADVANCED: 1}, ADVANCED: {BASE: 1, ADVANCE: 1},
    RETREAT: {STEP: 1}, SEA: {STEP: 1, RETREAT: 2}, RAIL: {STEP: 1},
    REQUEST: {PREVIEW: 1}, ROUTES: {SECOND: 1},
    PREVIEW: {READY_AT: 1}, SECOND: {READY_AT: 1},
}


def _call(target, registers):
    owner, name, proto = target
    return f"    invoke-static {{{registers}}}, {P}{owner};->{name}{proto}\n"


def _before(anchor, insertion):
    return anchor, insertion + anchor


def _label(register, before, after):
    return tuple(f'    const-string {register}, {json.dumps(s)}\n'
                 for s in (before, after))


# In advanceCost v2:v3 holds 4 for motorized share, then 6 for armor.
# Move only the base addition ahead of the 6, preserving both multipliers.
SIX = "    const-wide/high16 v2, 0x4018000000000000L    # 6.0\n"
ADD = "    add-double/2addr v0, v2\n"
MIN = "    invoke-static {v2, v3, v4, v5}, Ljava/lang/Math;->min(DD)D\n"
RAIL_CAP = f"""    iget-wide v8, v4, {DIV}->stability:D

    invoke-virtual {{v4}}, {DIV}->cap()D

    move-result-wide v10

    const-wide v12, 0x3fd6666666666666L    # 0.35

    mul-double v10, v10, v12

    invoke-static {{v8, v9, v10, v11}}, Ljava/lang/Math;->min(DD)D

    move-result-wide v8

    iput-wide v8, v4, {DIV}->stability:D

    const-wide/16 v8, 0x0
"""
PREVIEW_CAP = f"""    iget-wide v2, v1, {DIV}->stability:D

    invoke-virtual {{v1}}, {DIV}->cap()D

    move-result-wide v4

    const-wide v11, 0x3fd6666666666666L    # 0.35

    mul-double v4, v4, v11

{MIN}
    move-result-wide v1
"""
EDITS = {
    RESOLVE: [
        # In the friendly branch v8 still holds the force, v3 the destination.
        ("    :cond_7cb\n", "    :cond_7cb\n" + _call(ARRIVED, "v8, v3")),
        _label("v8", " · 推进整备消耗 -", " · 进占消耗 -"),
        _label("v8", " 稳固", " 组织度"),
    ],
    BASE: [(SIX + "\n" + ADD, ADD + "\n" + SIX)],
    ADVANCED: [_before(MIN, _call(ADVANCE, "p0, v4, v5") + "    move-result-wide v4\n")],
    ("DivisionManeuver", "status", f"({DIV})Ljava/lang/String;"): [
        _label("v2", "；需补给支持；最高整队至50稳固，不补充人员装备",
               "；需补给支持；最高整队至50组织度，不补充人员装备"),
        _label("v1", "；再次推进预计消耗 ", "；再次进占基准消耗 "),
        _label("v0", " 稳固", " 组织度"),
    ],
    # The landing branch calls retreated just like Land397l.step. Only the
    # separate intermediate sea-cell branch assigns a province directly.
    RETREAT: [_before(f"    iput p1, p0, {DIV}->province:I\n", _call(STEP, "p0, p1"))],
    SEA: [_before(f"    iput v5, v0, {DIV}->province:I\n", _call(STEP, "v0, v5"))],
    RAIL: [
        _before(f"    iput v11, v4, {DIV}->province:I\n", _call(STEP, "v4, v11")),
        (RAIL_CAP, "    const-wide/16 v8, 0x0\n"),
    ],
    REQUEST: [
        # The walk-time loop can reuse v4 for an Integer. Save the path
        # just after the final wide use of v15:v16. p0 starts at v17.
        ("    and-long/2addr v2, v15\n",
         "    and-long/2addr v2, v15\n    move-object/16 v16, v4\n"),
        (PREVIEW_CAP, "    move-object/from16 v2, v16\n" + _call(PREVIEW, "v1, v2")
         + "    move-result-wide v1\n"),
    ],
    ("Rail398t", "offer", f"(I{PANEL})Z"): [
        _label("v2", "\n到站组织度约 ", "\n停站时组织度约 "),
        _label("v2", " · 普通行军约 ", "（20%及以下停运）\n普通行军约 "),
    ],
    ("Rail398t", "panelControls", f"({LIST}{PANEL}III)V"): [
        _label("v4", "按普通行军规则下令", "普通行军每省基础耗4点组织度"),
        _label("v1", "预览可搭乘的师、行程和到站组织度", "铁路每省基础耗4点组织度，20%及以下停运"),
    ],
    ROUTES: [
        # Keep queuedGearAllows failure on the original cancellation path.
        # For a legal route which cannot finish, cond_44 revalidates the
        # nearest stop and clears viaPlusOne before recursively settling it.
        ("    if-nez v4, :cond_4\n",
         "    if-eqz v4, :cost_gear_failed\n" + _call(SECOND, "v0, v2")
         + "    move-result v4\n    if-nez v4, :cond_4\n"
           "    goto :cond_44\n    :cost_gear_failed\n"),
    ],
}


def _change(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown movement target {name}")
    for (owner, method, proto), edits in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        for old, new in (reversed(edits) if reverse else edits):
            if reverse:
                old, new = new, old
            if not end or source.count(header) != 1 or body.count(old) != 1:
                raise ValueError(f"Unexpected movement anchor in {name}.{method}: {old[:70]!r}")
            body = body.replace(old, new)
        source = head + header + body + end + tail
    return source


def _normalize(raw):
    newline = "\r\n" if "\r\n" in raw else "\n"
    source = raw.replace("\r\n", "\n")
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Mixed line endings in movement overlay")
    return source, newline


def restore(name: str, source: str) -> str:
    source, newline = _normalize(source)
    original = _change(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected movement baseline in {name}")
    return original.replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, digest in TARGETS.items():
        path = root / (name + ".smali")
        source, newline = _normalize(path.read_bytes().decode("utf-8"))
        if sha256(source.encode()).hexdigest() != digest:
            restore(name, source)
            continue
        updated = _change(name, source, False)
        if restore(name, updated) != source:
            raise ValueError(f"Nonreversible movement patch in {name}")
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial movement installation")
    for path, data in staged.items():
        path.write_bytes(data)
