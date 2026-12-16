"""Skip empty branch budgets while leaving the outer research settlement intact."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
TARGET = "ResearchSettlement.smali"
BASE = "544616641558363793225566aefb7f00d1cd361a2186a8dadcf4301716596127"
ANCHOR = """    .line 413
    new-instance v1, Ljava/util/HashSet;"""

# shareBranches uses p0..p3 = v12..v15. The fallthrough overwrites v1
# before use. Keep p2.length first and preserve the old null-input paths.
GUARD = """    if-eqz p0, :s23_branches

    if-eqz p1, :s23_branches

    invoke-interface {p0}, Ljava/util/Map;->isEmpty()Z

    move-result v1

    if-eqz v1, :s23_branches

    return-object v0

    :s23_branches
"""


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    path = root / TARGET
    raw = path.read_bytes().decode("utf-8")
    source = raw.replace("\r\n", "\n")
    replay = GUARD + ANCHOR in source
    original = source.replace(GUARD + ANCHOR, ANCHOR, 1) if replay else source
    if sha256(original.encode()).hexdigest() != BASE or original.count(ANCHOR) != 1:
        raise ValueError("Unexpected ResearchSettlement or partial s23 branch guard")
    if not replay:
        updated = original.replace(ANCHOR, GUARD + ANCHOR)
        if "\r\n" in raw:
            updated = updated.replace("\n", "\r\n")
        path.write_bytes(updated.encode("utf-8"))
