"""Raise normal and rally recovery from 4.5 to 5 per three-day turn for infantry."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
TARGETS = {
    "Recovery399s25": "7922bbef0132a8c98c91e79e275349a93338600744ddac9f2b0e076f59ba3a9f",
    "DivisionManeuver": "c8d05b6323899024bb8e2258aaefc6375d8bc1f60d3ebc6bf9b081acf248216e",
}
CALLS = {}
# normal(D)D is shared by replenish and the template snapshot. 5/18 needs
# all 64 bits. recover keeps its existing supply and budget multipliers.
EDITS = {
    "Recovery399s25": (
        "    const-wide/high16 v0, 0x3fd0000000000000L    # 0.25",
        "    const-wide v0, 0x3fd1c71c71c71c72L    # 0.2777777777777778"),
    "DivisionManeuver": (
        "    const-wide/high16 v7, 0x4012000000000000L    # 4.5",
        "    const-wide/high16 v7, 0x4014000000000000L    # 5.0"),
}


def _digest(source):
    lf = source.replace("\r\n", "\n")
    if "\r" in lf or ("\r\n" in source and lf.replace("\n", "\r\n") != source):
        raise ValueError("Mixed line endings in recovery overlay")
    return sha256(lf.encode()).hexdigest()


def restore(name: str, source: str) -> str:
    if name not in TARGETS:
        raise ValueError(f"Unknown recovery target {name}")
    old, new = EDITS[name]
    original = source.replace(new, old, 1)
    if source.count(new) != 1 or _digest(original) != TARGETS[name]:
        raise ValueError(f"Unexpected recovery patch in {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, digest in TARGETS.items():
        path = root / (name + ".smali")
        source = path.read_bytes().decode()
        if _digest(source) != digest:
            restore(name, source)
            continue
        old, new = EDITS[name]
        updated = source.replace(old, new)
        if source.count(old) != 1 or restore(name, updated) != source:
            raise ValueError(f"Unexpected recovery anchor in {name}")
        staged[path] = updated.encode()
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial recovery installation")
    for path, data in staged.items():
        path.write_bytes(data)
