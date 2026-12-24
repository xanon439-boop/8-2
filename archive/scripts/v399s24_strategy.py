"""Store positive army snapshots only. Plan is fresh and number() defaults to zero."""
from hashlib import sha256
from pathlib import Path

TARGET = Path("age/of/civilizations2/jakowski/lukasz/ArmyStrategy.smali")
BEFORE = "b1e23465654e14965da34da69af0afb3cc20ae7fc219fda782e800e60e305839"
AFTER = "ec06d2ee102fa22118caf6212ab07dd170e14d5e2f117a39964b65f9cb0bf67c"


def patch_all(smali: Path):
    path = smali / TARGET
    source = path.read_text(encoding="utf-8")
    digest = sha256(source.encode()).hexdigest()
    if digest == AFTER:
        return
    if digest != BEFORE:
        raise ValueError(f"Unexpected ArmyStrategy fingerprint {digest}")

    start = source.index("    iget-object v2, p1,", source.index("    :cond_16d\n", source.index(".method static coverage(")))
    read = source.index("    sget-object v4,", start)
    clamp = source.index("    invoke-static {v0, v4}, Ljava/lang/Math;->max(II)I", read)
    box = source.index("    invoke-static {v4}, Ljava/lang/Integer;", clamp)
    holding = source.index("    invoke-static {p0, v1, p1},", box)
    result = (source[:start] + source[read:clamp] + "    if-lez v4, :s24_holding\n\n"
              + source[start:read] + source[box:holding] + "    :s24_holding\n" + source[holding:])
    if sha256(result.encode()).hexdigest() != AFTER:
        raise ValueError("Unexpected sparse coverage result")
    path.write_bytes(result.encode())
