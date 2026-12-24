"""Apply the relative organization floor after the s28 AI and coverage layers."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "Organization399s28"
TARGETS = {
    "BattlePlans": "3cdb19c4f65dc5ba292a7297ece81008c7c4f35f846cbd3b2bf3978942e265c5",
    "DivisionCombat": "db6bef85608a87706dc1e37b684ea206e2fc25debc5449c3fb63787887ff2cf7",
    "DivisionModel": "b367694f9829d1032d7fd5430325132af0363bc57d1bc736dfb7fca376e6bdd1",
    "DivisionRuntime": "aabc3f135996cdd91a3eea9631c3f8f35f2727db4e7901e9ba3f93328dca4046",
    "Rail398t": "106c4066fc3db0650fe69fb73bc67065f6570f6199cc2f70d57cc640c9e198b4",
    "LandMarch$PanelMove": "a881fefa2508d92602b999ef4601e49738ab52975709e2a7213b9a71c087c5b4",
    "LandMarch": "0a1a6c910780573ee2061e5fa8696cb2f8a253ed1bedd4b9ee269280d366f375",
    "AiAssault288": "2bb024a53f803802f2e7557ebbd30fb45367d1e72f150e9b6c198571c450f7c0",
    "ArmyTransit": "edaeef8dab6b988c9777f1b72a0654a45bcbe609393826a9b79460ad5163f462",
    "Land397l": "c9971357dba4266b1d53152af7706e7dfb85803d7a4b4b1f58d83d908088d192",
}
LIST, COLLECTION = "Ljava/util/List;", "Ljava/util/Collection;"
STATE, DIV = P + "DivisionModel$State;", P + "DivisionModel$Division;"
RES, PLAN = P + "DivisionModel$Resources;", P + "BattlePlans$Plan;"
BUBBLE = P + "DivisionMap$CombatBubble;"
ORDER = ("DivisionModel", "order", f"({STATE}{COLLECTION}I{RES}){P}DivisionModel$Order;")
RESOLVE = ("DivisionCombat", "turnlogBody_resolve", f"({LIST}I)V")
READY = (HOOK, "ready", f"({DIV})Z")
GUARD = (HOOK, "guard", f"({LIST})V")
COMMIT = ("AiCommit399s28", "guard", f"({STATE}{LIST}II{RES})V")
FILTER = (HOOK, "filter", f"({LIST})V")
MARCH = ("LandMarch", "resume", f"(I{STATE})V")
RESUME = ("AiCommit399s28", "resume", f"(I{STATE}{DIV})Z")
UNDERWAY = ("ArmyTransit", "underway", "(I)V")
FERRY = (HOOK, "ferry", f"(I{DIV}[I)Z")

# Each check uses a scratch integer overwritten by the original code. Branch
# to the existing rejection path without changing the parameter registers.
CHECKS = {
    ("BattlePlans", "ready", f"(I{DIV}Z)Z"):
        (f"    iget-object v4, p1, {DIV}->rail398t:[I\n", "p1", "v4", "cond_37"),
    ("BattlePlans", "coordReady", f"(I{DIV})Z"):
        (f"    iget v1, p1, {DIV}->men:I\n", "p1", "v1", "cond_69"),
    ("AiAssault288", "ready", f"(I{DIV})Z"):
        (f"    iget-object v0, p1, {DIV}->template:{P}DivisionModel$Template;\n", "p1", "v0", "cond_20"),
    ("DivisionRuntime", "eligible", f"(III){LIST}"):
        ("    if-eqz v5, :cond_7b\n", "v2", "v3", "cond_9a"),
    ("ArmyTransit", "reinforce", f"(I{PLAN}{STATE})V"):
        (f"    iget v5, v4, {DIV}->men:I\n", "v4", "v5", "cond_51"),
    # Filter the temporary route candidates for both preview and confirmation.
    # Leave the original selection and exact order rollback intact.
    ("LandMarch$PanelMove", "<init>", f"({STATE}IIILjava/util/Set;)V"):
        ("    invoke-interface {v1, v2}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n",
         "v2", "v3", "cond_1c"),
    # Only a new voluntary withdrawal, before cancellation. Forced retreats
    # and the shared start and step routines remain unchanged.
    ("Land397l", "withdraw", f"(III{STATE}{BUBBLE}{COLLECTION})V"):
        (f"    invoke-static {{p0, v4, v5}}, {P}DivisionCombat;->cancelOrdersFor(IJ)V\n",
         "v0", "v3", "cond_25"),
    ("Rail398t", "available", f"(I{DIV})Z"):
        (f"    iget v0, p1, {DIV}->men:I\n", "p1", "v0", "cond_2c"),
    # Check at each iteration, including after the final step of this turn.
    # cond_fb releases the route, allowing normal recovery at the last stop.
    ("Rail398t", "advance", f"(I{STATE})V"):
        ("    const/4 v9, 0x4\n", "v4", "v9", "cond_fb"),
}

CALLS = {
    ORDER: {GUARD: 1, COMMIT: 1}, RESOLVE: {FILTER: 1},
    MARCH: {RESUME: 1}, RESUME: {READY: 1},
    UNDERWAY: {FERRY: 1}, FERRY: {READY: 1},
}
CALLS.update({method: {READY: 1} for method in CHECKS})


def _call(target, registers, ranged=False):
    owner, name, proto = target
    op = "invoke-static/range" if ranged else "invoke-static"
    return f"    {op} {{{registers}}}, {P}{owner};->{name}{proto}\n"


# order has 15 registers. p1 is now a freshly built List<Division> and
# v2 holds the common origin. resolve has 92 registers and requires /range.
EDITS = {
    ORDER: (f"    invoke-static {{p3, v2, p2, p1}}, {P}MobileReserve;->allowed({RES}II{COLLECTION})Z\n",
            _call(GUARD, "p1") + _call(COMMIT, "p0, p1, v2, p2, p3")),
    RESOLVE: (f"    invoke-static/range {{p0 .. p0}}, {P}MobileReserve;->checkRoutes({LIST})V\n",
              _call(FILTER, "p0 .. p0", True)),
    # v6/v7 are the country/state saved before the march candidate loop.
    MARCH: ("    long-to-int v10, v4\n",
            _call(RESUME, "v6, v7, v3") + "    move-result v10\n    if-eqz v10, :goto_17\n"),
    # Only after sea() passed. v2 is the validated beach record, v7 the unit.
    UNDERWAY: (f"    .line 144\n    iget v8, v7, {DIV}->province:I\n",
               _call(FERRY, "p0, v7, v2") + "    move-result v8\n    if-eqz v8, :cond_9c\n"),
}
for method, (anchor, unit, tmp, label) in CHECKS.items():
    EDITS[method] = (anchor, _call(READY, unit) + f"    move-result {tmp}\n    if-eqz {tmp}, :{label}\n")


def _change(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown organization target {name}")
    for (owner, method, proto), (anchor, prefix) in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        old, new = (prefix + anchor, anchor) if reverse else (anchor, prefix + anchor)
        if not end or source.count(header) != 1 or body.count(old) != 1:
            raise ValueError(f"Unexpected organization anchor in {name}.{method}")
        source = head + header + body.replace(old, new) + end + tail
    return source


def _normalize(raw):
    newline = "\r\n" if "\r\n" in raw else "\n"
    source = raw.replace("\r\n", "\n")
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Mixed line endings in organization overlay")
    return source, newline


def restore(name: str, source: str) -> str:
    source, newline = _normalize(source)
    original = _change(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected organization baseline in {name}")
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
            raise ValueError(f"Nonreversible organization patch in {name}")
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial organization installation")
    for path, data in staged.items():
        path.write_bytes(data)
