"""Replace unscaled width defaults and gate qualified daily land reserves."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
HOOK = "Terrain399s26"
WIDTH = "CombatWidth"
RESERVE = "BreakthroughCombat399s12"
TARGETS = {
    WIDTH: "4dbfe17e97da6b76fa8a61d41389be0834e7f721f3d6875a1c13df731455942f",
    RESERVE: "5445fa182ecd690bbb261abeac4443661dbb26d765e527f7320274de6cb0e519",
}
STRING = "(Ljava/lang/String;)I"
LIST = "Ljava/util/List;"
FILL = f"({LIST}{LIST}I){LIST}"
CHECK = f"({LIST}{LIST}L{PKG}/DivisionCombat$Force;)Z"
CALLS = {
    (WIDTH, "defaultTerrain", STRING): {(HOOK, "defaultTerrain", STRING): 1},
    (RESERVE, "fillFront", FILL): {(HOOK, "reinforce", CHECK): 1},
}

HEADER = f".method static defaultTerrain{STRING}\n"
WRAPPER = f"""\
    .registers 1

    invoke-static {{p0}}, L{PKG}/{HOOK};->defaultTerrain{STRING}
    move-result p0
    return p0
"""
EMPTY_MAP = "    :goto_47\n    const/16 p0, 0x50\n"
NEW_EMPTY_MAP = EMPTY_MAP.replace("0x50", "0x46")

# v3 is the day cap and dies at the comparison. On rejection, :goto_ca
# restores used width from v17:v18. On success v10:v11 is the new width.
OLD_CHECK = """\
    :goto_ba
    if-lt v8, v3, :cond_be

    goto :goto_ca
"""
NEW_CHECK = f"""\
    :goto_ba
    if-ge v8, v3, :goto_ca

    move-object/from16 v3, p0
    invoke-static {{v3, v1, v9}}, L{PKG}/{HOOK};->reinforce{CHECK}
    move-result v3
    if-eqz v3, :goto_ca
"""


def _sub(source: str, old: str, new: str) -> str:
    if source.count(old) != 1:
        raise ValueError(f"Missing or ambiguous terrain anchor {old!r}")
    return source.replace(old, new)


def _width(source: str, reverse: bool) -> str:
    # Preserve the exact displaced instructions only as comments in the
    # intermediate smali. They do not add dead code or methods to the DEX.
    before, sep, rest = source.partition(HEADER)
    body, end, after = rest.partition(".end method\n")
    if not sep or not end:
        raise ValueError("Missing CombatWidth.defaultTerrain")
    if reverse:
        body = _sub(body, WRAPPER, "")
        if not all(line.startswith("#") for line in body.splitlines()):
            raise ValueError("Invalid CombatWidth.defaultTerrain backup")
        body = "".join(line[1:] for line in body.splitlines(True))
        after = _sub(after, NEW_EMPTY_MAP, EMPTY_MAP)
    else:
        body = WRAPPER + "".join("#" + line for line in body.splitlines(True))
        after = _sub(after, EMPTY_MAP, NEW_EMPTY_MAP)
    return before + sep + body + end + after


def _install(name: str, source: str) -> str:
    if name not in TARGETS or sha256(source.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected terrain baseline for {name}")
    if name == WIDTH:
        return _width(source, False)
    return _sub(source, OLD_CHECK, NEW_CHECK)


def restore(name: str, source: str) -> str:
    original = _width(source, True) if name == WIDTH else _sub(source, NEW_CHECK, OLD_CHECK)
    if _install(name, original) != source:
        raise ValueError(f"Displaced terrain patch in {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name in TARGETS:
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        if HOOK in source:
            restore(name, source)
            continue
        updated = _install(name, source)
        restore(name, updated)
        newline = "\r\n" if "\r\n" in raw else "\n"
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial terrain installation")
    for path, data in staged.items():
        path.write_bytes(data)
