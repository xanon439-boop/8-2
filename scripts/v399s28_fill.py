"""Install the s28 ordinary AI coverage hooks on a complete s27 baseline."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "AiGap399s28"
TARGETS = {
    "BattlePlans": "5c73cb05b8625e540449818a776a07a16981f5d29a56bf592e48363b4c43ba4f",
    "FrontlineAi": "772cfc63ee34e17585faa3e3869fa0478f760e0bf25b0e2ce9ffbb5c61bc21b5",
    "AiLineCoverage290$Fill": "dc5cb6efcc9f662623b32dcdef221b1d972e099176e51e35757cc5ac3d126db8",
    "AiSupplyPlanner399s13": "1212be919d8c1e20741a82da3e5e49655554171a8e976c8c66774d3a6e2a7084",
}
LIST, SET = "Ljava/util/List;", "Ljava/util/Set;"
STATE, DIV = P + "DivisionModel$State;", P + "DivisionModel$Division;"
FRONT = P + "FrontlineAi$Front;"
FILL, SECTOR = P + "AiLineCoverage290$Fill;", P + "AiLineCoverage290$Sector;"
CORE = ("BattlePlans", "aiCore", "(I)V")
PREPARE = ("FrontlineAi", "prepare", f"(I{LIST}{SET})V")
RUN = ("AiLineCoverage290$Fill", "run", "()Z")
EVAC = ("AiSupplyPlanner399s13", "evacuateOverloadedFront", "(ILjava/util/Map;)V")
BEFORE = f"(I{LIST})Z"
AFTER = f"(I{LIST}{SET}{SET})Z"
DONOR = f"({FILL}{DIV})Z"
SURPLUS = f"({FILL}I{SECTOR}I)I"
ROUTE = f"({FILL}{LIST})V"
GROUND = f"(I{STATE}){LIST}"
READY = f"(I{DIV}Z)Z"
CALLS = {
    CORE: {(HOOK, "before", BEFORE): 1},
    PREPARE: {(HOOK, "after", AFTER): 1},
    RUN: {(HOOK, "donor", DONOR): 1, (HOOK, "surplus", SURPLUS): 1, (HOOK, "route", ROUTE): 1},
    EVAC: {(HOOK, "ground", GROUND): 1, (HOOK, "evacuable", READY): 1},
}

H = f"{P}{HOOK};->"
EDITS = {
    CORE: (
        (f"    invoke-static {{p0, v2}}, {P}AiLineCoverage290;->fill{BEFORE}\n",
         f"    invoke-static {{p0, v2}}, {H}before{BEFORE}\n"),
    ),
    # Six registers. v2 is free until Hold construction. p1 was reloaded
    # from Front.army for evacuation and p2 still holds the assigned set.
    PREPARE: (
        (f"    invoke-static {{v1}}, {P}AiFrontCoverage276;->fill({FRONT})Z\n",
         f"    iget-object v2, v1, {FRONT}->guard:{SET}\n"
         f"    invoke-static {{p0, p1, p2, v2}}, {H}after{AFTER}\n"),
    ),
    RUN: (
        # Only filter the donor loop. The separate fit check for in-flight
        # and local coverage remains unchanged.
        (f"    .line 51\n    invoke-static {{v10}}, {P}Land397l;->fit({DIV})Z\n",
         f"    .line 51\n    invoke-static {{v0, v10}}, {H}donor{DONOR}\n"),
        # v5 still contains the integer stationary headcount for cell v4.
        (f"    iget v5, v0, {FILL}->country:I\n"
         f"    invoke-static {{v5, v4, v12}}, {P}AiSupplyPlanner399s13;->minKeepDivs(II{SECTOR})I\n",
         f"    invoke-static {{v0, v4, v12, v5}}, {H}surplus{SURPLUS}\n"),
        (f"    invoke-virtual {{v0, v3, v2}}, {FILL}->route({LIST}Z)V\n\n"
         f"    invoke-virtual {{v0, v3, v9}}, {FILL}->route({LIST}Z)V\n",
         f"    invoke-static {{v0, v3}}, {H}route{ROUTE}\n"),
    ),
    EVAC: (
        # Keep the null check and all existing overload, floor and issue logic.
        (f"    iget-object v0, v0, {STATE}->divisions:{LIST}\n",
         f"    invoke-static {{v6, v0}}, {H}ground{GROUND}\n"
         "    move-result-object v0\n"),
        (f"    invoke-static {{v6, v2, v8}}, {P}BattlePlans;->ready{READY}\n",
         f"    invoke-static {{v6, v2, v8}}, {H}evacuable{READY}\n"),
    ),
}


def _transform(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown coverage class {name}")
    for (owner, method, proto), edits in EDITS.items():
        if name != owner:
            continue
        header = f" {method}{proto}\n"
        if source.count(header) != 1:
            raise ValueError(f"Missing or ambiguous coverage method {name}.{method}")
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        for old, new in edits:
            if reverse:
                old, new = new, old
            if body.count(old) != 1:
                raise ValueError(f"Missing or ambiguous coverage anchor in {name}.{method}")
            body = body.replace(old, new)
        source = head + header + body + end + tail
    return source


def _normalize(raw):
    source = raw.replace("\r\n", "\n")
    newline = "\r\n" if "\r\n" in raw else "\n"
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Inconsistent coverage smali line endings")
    return source, newline


def restore(name: str, source: str) -> str:
    source, newline = _normalize(source)
    original = _transform(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected s27 coverage baseline in {name}")
    return original.replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        source, newline = _normalize(path.read_bytes().decode("utf-8"))
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        updated = _transform(name, source, False)
        restore(name, updated)
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial coverage installation")
    for path, data in staged.items():
        path.write_bytes(data)
