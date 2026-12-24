"""Dismiss the visible army command bar only after all map hit tests miss."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
TARGETS = {"FieldTouch": "838be3692d7f0eff4a1cc0ff4bd27a394d8a4fadbf23c0622dedbdf48b39a926"}

# up(II)Z references the arguments by p0/p1 and uses v0..v9. Save eligibility
# across clear(), which resets armyTarget and other state used by the guard.
HEADER = ".method static up(II)Z\n    .registers "
ORDER = f"    invoke-static {{}}, {P}Touch304;->tapOrder()Z"
GUARD = f"""    invoke-static {{}}, {P}BlankTap399s25;->eligible()Z

    move-result v10

    if-nez v10, :cond_165

"""
# Preserve both coordinates for the downstream hit handlers. The original
# null check reuses p0 for the desk reference.
DESK = f"""    :cond_214
    sget-object p0, {P}FieldTouch;->desk:{P}DivisionUi$Panel;

    if-eqz p0, :cond_21b

"""
DESELECT = f"    invoke-static {{}}, {P}FieldTouch;->deselect()V"
LEAVE = f"""    if-eqz v10, :ordinary_25

    invoke-static {{p0, p1}}, {P}BlankTap399s25;->handled(II)Z

    move-result v0

    if-nez v0, :consumed_25

    invoke-static {{}}, {P}SlotStrip;->leave()V

    :consumed_25
    return v2

    :ordinary_25
"""


def _insert(anchor, call, addition):
    return anchor + call, anchor + addition + call


EDITS = (
    (HEADER + "12", HEADER + "13"),
    _insert("    :cond_15e\n", ORDER, GUARD),
    (DESK + DESELECT, DESK.replace("p0", "v3") + LEAVE + DESELECT),
)


def _transform(name: str, source: str, reverse: bool) -> str:
    if name not in TARGETS or source.count(HEADER) != 1:
        raise ValueError(f"Unexpected map touch target {name}")
    start = source.index(HEADER)
    stop = source.index(".end method", start)
    up = source[start:stop]
    for old, new in EDITS:
        if reverse:
            old, new = new, old
        if up.count(old) != 1:
            raise ValueError("Missing or ambiguous FieldTouch.up anchor")
        up = up.replace(old, new)
    return source[:start] + up + source[stop:]


def restore(name: str, source: str) -> str:
    original = _transform(name, source.replace("\r\n", "\n"), True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError("Unexpected FieldTouch baseline")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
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
        path.write_bytes(updated.replace("\n", newline).encode("utf-8"))
