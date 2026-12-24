"""Route read-only battle cards through the existing PartyHold timer and overlay."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
TARGETS = {
    "PartyHold": "35b62b37839703fe37b2673c7fb214dea468b25da5f711a33ed8c55d2c18ce2f",
    "PartyHold$Press": "0e5aed37c8e133815c9fc12376855db0ef0709fd081b672dc7c3264620e62be3",
}
SUPPLIER = f"({P}SliderMenu;{P}MenuElement;)Ljava/util/function/Supplier;"
CALLS = {
    ("PartyHold", "begin", "(II)V"): {("BattleCard399s29", "supplier", SUPPLIER): 1},
}

# Keep v3..v5 (manager, menu, element). The new supplier needs neither a
# country nor a chart flag. Allocate v9 at the shared constructor call so
# every branch reaches invoke-direct/range with the same uninitialized Press.
ALLOC = f"    new-instance v9, {P}PartyHold$Press;\n"
MENU = f"    :cond_4b\n    iget-object v0, p0, {P}PartyHold$Press;->menu:{P}SliderMenu;\n"
EDITS = {
    "PartyHold": (
        ("    :cond_51\n", f"""    :cond_51
    invoke-static {{v4, v5}}, {P}BattleCard399s29;->supplier{SUPPLIER}
    move-result-object v8
    if-eqz v8, :hold_original
    const/4 v6, 0x0
    const/4 v7, 0x0
    goto :goto_8c

    :hold_original
"""),
        ("    :cond_7b\n" + ALLOC, "    :cond_7b\n"),
        ("    :goto_8c\n", "    :goto_8c\n" + ALLOC),
    ),
    # Only replace the OrderMenu-specific owner and country guard for combat.
    # Both paths still validate the current menu and element by identity.
    "PartyHold$Press": (
        (MENU, MENU + f"""    instance-of v2, v0, {P}CombatPanel397q;
    if-eqz v2, :hold_order
    sget-object v2, {P}CombatPanel397q;->active:{P}CombatPanel397q;
    if-ne v0, v2, :cond_95
    goto :cond_5a

    :hold_order
"""),
    ),
}


def _change(name, source, reverse):
    edits = EDITS[name]
    for old, new in reversed(edits) if reverse else edits:
        if reverse:
            old, new = new, old
        if source.count(old) != 1:
            raise ValueError(f"Unexpected hold anchor in {name}")
        source = source.replace(old, new)
    return source


def _normalize(raw):
    newline = "\r\n" if "\r\n" in raw else "\n"
    source = raw.replace("\r\n", "\n")
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Mixed line endings in hold overlay")
    return source, newline


def restore(name: str, source: str) -> str:
    source, newline = _normalize(source)
    original = _change(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected hold baseline in {name}")
    return original.replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, digest in TARGETS.items():
        path = root / (name + ".smali")
        source, newline = _normalize(path.read_bytes().decode())
        if sha256(source.encode()).hexdigest() != digest:
            restore(name, source)
            continue
        updated = _change(name, source, False)
        if restore(name, updated) != source:
            raise ValueError(f"Non-reversible hold patch in {name}")
        staged[path] = updated.replace("\n", newline).encode()
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial hold installation")
    for path, data in staged.items():
        path.write_bytes(data)
