"""Align specialist readiness and field support costs with equipment recipes."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "FieldSupport399s28"
TARGETS = {
    "FormationTraits": "92c0f173bdef3c9e2c74d45ce8bac8e483ba77522e3fd5f9f1aca534d06bb922",
    "FuelLogistics": "48afa32529a77f9f9273af4407c0fdfbe2b9f0832d4541a705387bf107228c73",
}
DIV, TEMPLATE = P + "DivisionModel$Division;", P + "DivisionModel$Template;"
CATEGORY = ("Equipment", "categoryReady", f"({DIV}I)D")
SPECIALISTS = {
    ("FormationTraits", "battlePressure", f"({DIV}DI)V"): "v0",
    ("FormationTraits", "landingExtra", f"({DIV})D"): "v0",
    ("FormationTraits", "mountainPower", f"({DIV}ID)D"): "p1",
}
ESTIMATE = ("FuelLogistics", "estimatedLandNeed", f"({DIV})D")
LAND = ("FuelLogistics", "landNeed", f"({DIV})D")
NOMINAL = ("FuelLogistics", "nominal", f"({TEMPLATE})D")
FUEL = ("FuelLogistics", "fuelForVehicles", "([D)D")
RECIPE = ("Equipment", "recipe", f"({TEMPLATE}D)[D")
SYNC = ("Equipment", "sync", f"({DIV})V")
DEPLOYED = (HOOK, "deployed", f"({DIV}[D)[D")
PREVIEW = (HOOK, "nominal", f"({TEMPLATE}[D)[D")
CALLS = {
    ESTIMATE: {DEPLOYED: 2, FUEL: 2, RECIPE: 1},
    LAND: {DEPLOYED: 1, FUEL: 1, SYNC: 1},
    NOMINAL: {PREVIEW: 1, FUEL: 1, RECIPE: 1},
}
CALLS.update({method: {CATEGORY: 1} for method in SPECIALISTS})


def _call(target, registers):
    owner, name, proto = target
    return f"    invoke-static {{{registers}}}, {P}{owner};->{name}{proto}\n"


def _vehicles(load, hook):
    # Preserve p0 as the division or template. v0 is free until the original
    # move-result-wide v0 overwrites both v0 and v1 after fuelForVehicles.
    old = load + "\n" + _call(FUEL, "p0")
    new = (load.replace(" p0", " v0", 1) + "\n" + _call(hook, "p0, v0")
           + "    move-result-object v0\n\n" + _call(FUEL, "v0"))
    return old, new


INVENTORY = _vehicles(f"    iget-object p0, p0, {DIV}->equipment:[D\n", DEPLOYED)
MEN = (f"    iget p0, p0, {DIV}->men:I\n\n    int-to-double v1, p0\n",
       f"    iget v1, p0, {DIV}->men:I\n\n    int-to-double v1, v1\n")
EDITS = {
    # In the fallback branch v1/v2 are the recipe's double argument.
    ESTIMATE: [INVENTORY, MEN, _vehicles("    move-result-object p0\n", DEPLOYED)],
    LAND: [INVENTORY],
    NOMINAL: [_vehicles("    move-result-object p0\n", PREVIEW)],
}
for method, reg in SPECIALISTS.items():
    old = f"    const/4 {reg}, 0x4\n\n" + _call(CATEGORY, f"p0, {reg}")
    EDITS[method] = [(old, old.replace("0x4", "0x0"))]


def _change(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown field support target {name}")
    for (owner, method, proto), edits in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        if not end or source.count(header) != 1:
            raise ValueError(f"Unexpected field support method {name}.{method}")
        for old, new in edits:
            if reverse:
                old, new = new, old
            if body.count(old) != 1:
                raise ValueError(f"Unexpected field support anchor in {name}.{method}")
            body = body.replace(old, new)
        source = head + header + body + end + tail
    return source


def _normalize(raw):
    newline = "\r\n" if "\r\n" in raw else "\n"
    source = raw.replace("\r\n", "\n")
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Mixed line endings in field support overlay")
    return source, newline


def restore(name: str, source: str) -> str:
    source, newline = _normalize(source)
    original = _change(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected field support baseline in {name}")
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
            raise ValueError(f"Nonreversible field support patch in {name}")
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial field support installation")
    for path, data in staged.items():
        path.write_bytes(data)
