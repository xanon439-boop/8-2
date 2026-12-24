"""Allocate eligible player origins inside the existing land-plan execution pass."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
TARGETS = ("BattlePlans",)
BASE = "c9806c1f47a1f0637a97a2c411d2a53d607dfbf7973ed7091328ee8ae3a3ae4c"
WAVE = f"L{PKG}/FrontWave399s25;->"
ALLOC = "    :cond_29b\n"
RANK = "    invoke-static {v6, v5}, Ljava/util/Collections;->sort(Ljava/util/List;Ljava/util/Comparator;)V\n"
ODDS = (f"    invoke-static {{v3}}, L{PKG}/Advance397t;->odds(I)D\n\n"
        "    move-result-wide v2\n")
JOINT = ("    invoke-static/range {v0 .. v6}, "
         f"L{PKG}/BattlePlans;->coordinated(IILjava/util/Set;Ljava/util/Set;Ljava/util/Map;D)I\n")

# v32 is Advance397t.priority. At the odds hook v19 holds the original Set
# and v8/v9 are dead until isEmpty. Keep v2/v3 wide and all 35c operands low.
EDITS = (
    (ALLOC, ALLOC + f"""
    if-eqz v32, :native_front_399s25

    invoke-static {{v0, v2, v3, v4, v10}}, {WAVE}allocate(ILjava/util/Set;Ljava/util/Set;Ljava/util/Map;Ljava/util/Map;)Ljava/util/Set;

    move-result-object v2

    :native_front_399s25
"""),
    (RANK, RANK + f"""
    invoke-static {{v2, v1, v6}}, {WAVE}rank(Ljava/util/Set;ILjava/util/List;)V
"""),
    (ODDS, ODDS + f"""
    move-object/from16 v8, v19

    invoke-static {{v8, v5, v2, v3}}, {WAVE}odds(Ljava/util/Set;ID)D

    move-result-wide v2
"""),
    (JOINT, JOINT.replace(f"L{PKG}/BattlePlans;->", WAVE)),
)


def _install(source: str) -> str:
    if sha256(source.encode()).hexdigest() != BASE:
        raise ValueError("Unexpected s24 BattlePlans layout")
    for old, new in EDITS:
        if source.count(old) != 1:
            raise ValueError("Ambiguous BattlePlans.executeCore anchor")
        source = source.replace(old, new)
    return source


def restore(name: str, source: str) -> str:
    if name not in TARGETS:
        raise ValueError(f"Unknown wave target {name}")
    original = source
    for old, new in EDITS:
        if original.count(new) != 1:
            raise ValueError("Incomplete BattlePlans.executeCore wave patch")
        original = original.replace(new, old)
    if _install(original) != source:
        raise ValueError("Displaced BattlePlans.executeCore wave patch")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    path = root / "BattlePlans.smali"
    raw = path.read_bytes().decode("utf-8")
    source = raw.replace("\r\n", "\n")
    if WAVE in source:
        restore("BattlePlans", source)
        return
    result = _install(source)
    path.write_bytes((result.replace("\n", "\r\n") if "\r\n" in raw else result).encode())
