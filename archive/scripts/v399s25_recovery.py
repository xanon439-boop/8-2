"""Slow organization recovery without changing reinforcement or entrenchment."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
DIV = P + "DivisionModel$Division;"
RES = P + "DivisionModel$Resources;"
HOOK = P + "Recovery399s25;->"

TARGETS = {
    "DivisionModel": "1758196474d13d9669d8a251957765838126b0162f2d3c886a4255db4b9b2569",
    "DivisionManeuver": "a4704f6d09dfa9d36672bc134822055935c1b48638e34f20765c1eb860633674",
}

# In replenish, v2 is the rally result. Branch only over the stability
# increment. Both paths still reach entrenchment and equipment delivery.
NORMAL = "    if-nez v2, :cond_90\n\n"
# In recover, v2 is already false. v1 is dead after checking men, and the
# next native instruction reloads it from moving. v0 holds the turn.
RALLY = "    const/4 v2, 0x0\n\n    if-lez v1, :cond_a2\n\n"
EDITS = {
    "DivisionModel": (
        (NORMAL, NORMAL +
         f"    invoke-static {{v0, p1}}, {HOOK}skipNormal({DIV}{RES})Z\n\n"
         "    move-result v2\n\n" + NORMAL),
        ("    const-wide/high16 v8, 0x3fe0000000000000L    # 0.5\n\n"
         "    mul-double/2addr v6, v8",
         f"    invoke-static {{v6, v7}}, {HOOK}normal(D)D\n\n"
         "    move-result-wide v6"),
    ),
    "DivisionManeuver": (
        (RALLY, RALLY +
         f"    invoke-static {{p0, v0}}, {HOOK}blocked({DIV}I)Z\n\n"
         "    move-result v1\n\n"
         "    if-nez v1, :cond_a2\n\n"),
        ("    const-wide/high16 v7, 0x4039000000000000L    # 25.0",
         "    const-wide/high16 v7, 0x4012000000000000L    # 4.5"),
    ),
}


def _transform(name: str, source: str, reverse: bool) -> str:
    if name not in TARGETS:
        raise ValueError(f"Unexpected recovery target {name}")
    for before, after in EDITS[name]:
        old, new = (after, before) if reverse else (before, after)
        if source.count(old) != 1:
            raise ValueError(f"Missing or ambiguous recovery anchor in {name}")
        source = source.replace(old, new)
    return source


def restore(name: str, source: str) -> str:
    original = _transform(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Recovery baseline mismatch in {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        updated = _transform(name, source, False)
        restore(name, updated)
        newline = "\r\n" if "\r\n" in raw else "\n"
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial recovery installation")
    for path, data in staged.items():
        path.write_bytes(data)
