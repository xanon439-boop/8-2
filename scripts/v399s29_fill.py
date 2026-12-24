"""Give ordinary wartime AI the first chance to cover unoccupied sectors."""
from hashlib import sha256
from pathlib import Path

from v399s10_startup import P, PKG

TARGETS = {
    "AiFront399s19": "6b6eed43c9ddec5fbca815cf4893e4bf6bb4d51e72b2dd8e12247f0cf13c8ccd",
    "BattlePlans": "6368280c5ece782cb7597a9c75ce26407df05f70cc5d5993dc8daf9915c9e32e",
    "AiLineCoverage290$Fill": "61236b551324b17f2d6ff3099c641a171c2d4663186a213206ea996918167b73",
}
HOOK = "AiGap399s28"
FILL = P + "AiLineCoverage290$Fill;"
CORE = ("BattlePlans", "aiCore", "(I)V")
RUN = ("AiLineCoverage290$Fill", "run", "()Z")
TURN = (HOOK, "turn", "(ILjava/util/List;)V")
ORIGINAL = ("Army333", "turn", TURN[2])
COVERED = (HOOK, "covered", f"({FILL})Z")
ASSIGN = "(ILjava/util/List;)Ljava/util/Set;"
FRONT = ("AiFront399s19", "prepareAttack", ASSIGN)
GARRISON = (HOOK, "garrison", ASSIGN)
ROUTE = ("AiLineCoverage290$Fill", "route", "(Ljava/util/List;Z)V")
DIRECT = (HOOK, "direct", f"({FILL}{P}AiLineCoverage290$Sector;{P}DivisionModel$Division;I)Z")
INCOMING = (HOOK, "incoming", f"({FILL}I{P}DivisionModel$Order;)Z")
CALLS = {
    FRONT: {GARRISON: 1, ("AiGarrisons", "assign", ASSIGN): 1},
    GARRISON: {("AiGarrisons", "assign", ASSIGN): 1},
    ROUTE: {DIRECT: 1},
    CORE: {TURN: 1, ORIGINAL: 0},
    TURN: {ORIGINAL: 1},
    RUN: {COVERED: 1, INCOMING: 1},
}
# At line 47 the native census is complete. v0 is Fill, v9 holds true and
# v4 is about to be overwritten. A covered early pass must neither gather
# depth donors nor evacuate overloaded cells ahead of the ordinary pass.
CENSUS = f"    .line 47\n    iget-object v4, v0, {FILL}->line:Ljava/util/Map;\n"
COST = (f"    invoke-static {{v9, v4}}, {P}Command375;->marchCost({P}DivisionModel$Division;I)D\n\n"
        "    move-result-wide v17\n")
EDITS = (
    (CORE, f"    invoke-static {{p0, v2}}, {P}Army333;->turn{TURN[2]}\n",
           f"    invoke-static {{p0, v2}}, {P}{HOOK};->turn{TURN[2]}\n"),
    (FRONT, f"    :cond_21\n    invoke-static {{p0, p1}}, {P}AiGarrisons;->assign{ASSIGN}\n",
            f"    :cond_21\n    invoke-static {{p0, p1}}, {P}{HOOK};->garrison{ASSIGN}\n"),
    (RUN, CENSUS,
          f"    invoke-static {{v0}}, {P}{HOOK};->covered{COVERED[2]}\n"
          "    move-result v4\n"
          "    if-eqz v4, :coverage_depth_s29\n"
          "    return v9\n"
          "    :coverage_depth_s29\n" + CENSUS),
    (RUN, f"    invoke-static {{v8, v11, v15}}, {P}LandMarch;->landStep({P}DivisionRuntime$World;II)Z\n",
          f"    invoke-static {{v0, v11, v7}}, {P}{HOOK};->incoming{INCOMING[2]}\n"),
    # The native grouping key and Transfer.hop both consume v12. A gap only
    # takes a single fit donor. v8 is scratch, v17:v18 hold gross fuel and
    # v10:v11 still hold carried fuel, to be subtracted once for either route.
    (ROUTE, COST,
            COST + f"    invoke-static {{v0, v7, v9, v12}}, {P}{HOOK};->direct{DIRECT[2]}\n"
            "    move-result v8\n"
            "    if-eqz v8, :coverage_single_s29\n"
            f"    iget v12, v7, {P}AiLineCoverage290$Sector;->cell:I\n"
            "    add-double v17, v17, v17\n"
            "    :coverage_single_s29\n"),
)


def _change(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown coverage class {name}")
    for (owner, method, proto), old, new in EDITS:
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        if reverse:
            old, new = new, old
        if not end or source.count(header) != 1 or body.count(old) != 1:
            raise ValueError(f"Unexpected coverage anchor in {name}.{method}")
        source = head + header + body.replace(old, new) + end + tail
    return source


def _lines(raw):
    newline = "\r\n" if "\r\n" in raw else "\n"
    source = raw.replace("\r\n", "\n")
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Mixed line endings in coverage overlay")
    return source, newline


def restore(name, source):
    source, newline = _lines(source)
    old = _change(name, source, True)
    if sha256(old.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected s28 coverage baseline in {name}")
    return old.replace("\n", newline)


def patch_all(smali: Path):
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, digest in TARGETS.items():
        path = root / (name + ".smali")
        source, newline = _lines(path.read_bytes().decode("utf-8"))
        if sha256(source.encode()).hexdigest() != digest:
            restore(name, source)
            continue
        result = _change(name, source, False)
        if restore(name, result) != source:
            raise ValueError(f"Nonreversible patch in {name}")
        staged[path] = result.replace("\n", newline).encode()
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete coverage installation")
    for path, data in staged.items():
        path.write_bytes(data)
