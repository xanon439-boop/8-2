"""Cache the active scenario's industrial ceilings and display each project's effects."""
from hashlib import sha256

from v399s28_org import P, PKG, _call, _normalize

HOOK = "IndustryResearch399s28"
TARGETS = {
    "Research": "75ae04b6961146058752971eaaf718a5bd760d152c016643ee5f889185f41b6f",
    "ScenarioResearch399s": "8bb3da9aa7ea9acd5e769e23b70143b0265616cbedc0026416b14baf850bdff7",
    "ResearchUi": "594ca5bcf25e2eba720d42951ab388b01cfadae525c8aeb92d0ce34aa72d26a9",
}
SOURCE, PROJECT, TEXT = P + "ScenarioResearch399s$Source;", P + "Research$Project;", "Ljava/lang/String;"
LOAD = ("ScenarioResearch399s", "load", "()V")
CLEAR = ("ScenarioResearch399s", "clearProjects", "()V")
BONUS = ("Research", "bonus", f"({P}Research$State;I)D")
DISPLAY = ("ResearchUi", "effectsSummary", f"({P}FocusTrees$Node;){TEXT}")
AHEAD = ("ResearchSettlement", "configureAhead", "(Ljava/util/List;)V")
NAVAL = ("NavalWidth", "summary", f"({PROJECT}{TEXT}){TEXT}")
CONFIGURE = (HOOK, "configure", f"(Ljava/util/List;{TEXT}I)V")
RESET = (HOOK, "clear", "()V")
ADD = (HOOK, "add", f"([D{PROJECT})V")
SUMMARY = (HOOK, "summary", NAVAL[2])
CAP = (HOOK, "cap", "(I)D")
CALLS = {
    LOAD: {CONFIGURE: 1, AHEAD: 1},
    CLEAR: {RESET: 1},
    BONUS: {ADD: 1},
    DISPLAY: {SUMMARY: 1, NAVAL: 1},
    CAP: {BONUS: 1},
}

# v1 (source) and v3 (list) remain live. v2 and v5 are dead after the legacy
# prerequisites loop and are overwritten before the independent compatibility pass.
CONFIG = _call(AHEAD, "v3")
START = ".method private static clearProjects()V\n    .registers 2\n"
ARRAY = f"    sget-object v0, {P}Research;->effects:[Ljava/lang/String;\n\n    array-length v0, v0\n"
PUT = "    aput-wide v4, v2, v3\n\n    goto :goto_14\n"
UI = _call(NAVAL, "v3, p0") + "\n    move-result-object p0\n"
EDITS = {
    "ScenarioResearch399s": (
        (START, START + "\n" + _call(RESET, "")),
        (CONFIG, CONFIG + f"    iget-object v2, v1, {SOURCE}->base:Ljava/lang/String;\n"
         + f"    iget v5, v1, {SOURCE}->origin:I\n" + _call(CONFIGURE, "v3, v2, v5")),
    ),
    "Research": (
        (ARRAY, ARRAY + "    add-int/lit8 v0, v0, 0x1\n"),
        (PUT, PUT.replace("    goto", _call(ADD, "v2, v1") + "    goto")),
    ),
    "ResearchUi": ((UI, UI + _call(SUMMARY, "v3, p0") + "    move-result-object p0\n"),),
}


def _change(name, source, reverse):
    for before, after in EDITS[name]:
        old, new = (after, before) if reverse else (before, after)
        if source.count(old) != 1:
            raise ValueError(f"Expected one research hook in {name} at {old[:55]!r}")
        source = source.replace(old, new)
    return source


def restore(name, source):
    source, newline = _normalize(source)
    result = _change(name, source, True)
    if sha256(result.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected research baseline in {name}")
    return result.replace("\n", newline)


def patch_all(smali):
    changes = {}
    for name, digest in TARGETS.items():
        path = smali / PKG / (name + ".smali")
        base, newline = _normalize(path.read_bytes().decode())
        if sha256(base.encode()).hexdigest() != digest:
            restore(name, base)
            continue
        new = _change(name, base, False)
        if restore(name, new) != base:
            raise ValueError(f"Nonreversible research overlay in {name}")
        changes[path] = new.replace("\n", newline).encode()
    if changes and len(changes) != len(TARGETS):
        raise ValueError("Partial research installation")
    for path, raw in changes.items():
        path.write_bytes(raw)
