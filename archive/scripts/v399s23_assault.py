"""Pass the origin's uncommitted batches to the ordinary AI assault scorer."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
ORIGINAL = "ed8a5bd6a0de90a5c610a5c3e0340c6e6a67cb444ffe95246698fa195385a732"
REGISTERS = ".method static attack(ILjava/util/List;)I\n    .registers 46\n"
EXPANDED = REGISTERS.replace("46", "47")
OLD = (f"    invoke-static/range {{v33 .. v43}}, {P}AiSupplyPlanner399s13;"
       "->evaluateAssaultTarget(IIIDDDD)D")
# v27 saves the current origin's target-to-batch map before the scoring loop.
# All parameter uses are symbolic. Move p0/p1 to v45/v46, freeing v44 for the map.
NEW = ("    move-object/from16 v44, v27\n"
       f"    invoke-static/range {{v33 .. v44}}, {P}AiBreakthrough399s20;"
       "->evaluateAssault399s23(IIIDDDDLjava/util/Map;)D")


def patch(source: str) -> str:
    original = source.replace(EXPANDED, REGISTERS, 1).replace(NEW, OLD, 1)
    if (sha256(original.encode()).hexdigest() != ORIGINAL
            or original.count(REGISTERS) != 1 or original.count(OLD) != 1):
        raise ValueError("Unexpected AiAssault288 layout")
    result = original.replace(REGISTERS, EXPANDED).replace(OLD, NEW)
    if source not in (original, result):
        raise ValueError("Incomplete AiAssault288 hook")
    return result


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    path = root / "AiAssault288.smali"
    raw = path.read_bytes().decode("utf-8")
    source = raw.replace("\r\n", "\n")
    result = patch(source)
    if result != source:
        path.write_bytes((result.replace("\n", "\r\n") if "\r\n" in raw else result).encode())
