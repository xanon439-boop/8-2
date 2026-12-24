"""Route native potential-width queries through the per-origin fuel scan."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
HEADER = ".method static potentialWidth(III)I\n"
ORIGINAL = "c9e6d44ee690dbc5ecc3672a91a8244e335cb0649727716195437c7b142c8e84"
REPLACEMENT = (HEADER + "    .registers 4\n\n"
               f"    invoke-static {{p0, p1, p2}}, L{PKG}/WidthBatch399s24;->potentialWidth(III)I\n"
               "    move-result v0\n"
               "    return v0\n"
               ".end method\n")


def patch(source: str) -> str:
    if source.count(HEADER) != 1:
        raise ValueError("Expected one CombatWidth.potentialWidth")
    start = source.index(HEADER)
    end = source.index(".end method\n", start) + len(".end method\n")
    method = source[start:end]
    if method == REPLACEMENT:
        return source
    if sha256(method.encode()).hexdigest() != ORIGINAL:
        raise ValueError("Unexpected CombatWidth.potentialWidth layout")
    return source[:start] + REPLACEMENT + source[end:]


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    path = root / "CombatWidth.smali"
    raw = path.read_bytes().decode("utf-8")
    source = raw.replace("\r\n", "\n")
    result = patch(source)
    if result != source:
        path.write_bytes((result.replace("\n", "\r\n") if "\r\n" in raw else result).encode())
