"""Defer Army333's allied assignment to the wartime AI after local defense."""

import hashlib
import re
from pathlib import Path

PACKAGE = "age/of/civilizations2/jakowski/lukasz"
PREFIX = f"L{PACKAGE}/"
CTX = f"{PREFIX}Army333$Ctx;"
METHOD = f".method private static allies({CTX})V"
ORIGINAL = "e06055478a9a9649d10edc101e63c63de912ba43fb3ae4b1528488309aee4beb"
CIV = f"    iget v1, p0, {CTX}->civ:I\n"
HELPER = f"{PREFIX}AllyRelief399s19;"
LABEL = ":s19_original_allies"
# v1 still holds the country ID. v2 is overwritten by const/4 in the fallback.
HOOK = f"""
    invoke-static {{v1}}, {HELPER}->handles(I)Z
    move-result v2
    if-eqz v2, {LABEL}
    return-void

    {LABEL}
"""


def patch(source: str) -> str:
    matches = list(re.finditer(r"(?ms)^" + re.escape(METHOD) + r"\n.*?^\.end method\n", source))
    if len(matches) != 1:
        raise ValueError("Expected one Army333.allies method")
    match = matches[0]
    body = match.group()
    original = body.replace(HOOK, "", 1)
    if hashlib.sha256(original.encode("utf-8")).hexdigest() != ORIGINAL:
        raise ValueError("Unexpected Army333.allies instructions or registers")
    updated = original.replace(CIV, CIV + HOOK, 1)
    if body not in (original, updated):
        raise ValueError("Misplaced Army333.allies hook")
    result = source[:match.start()] + updated + source[match.end():]
    if result.count(HELPER) != 1 or result.count(LABEL) != 2:
        raise ValueError("Unexpected allied relief call or label")
    return result


def patch_all(smali_dir: Path) -> None:
    path = Path(smali_dir) / PACKAGE / "Army333.smali"
    raw = path.read_bytes()
    newline = "\r\n" if b"\r\n" in raw else "\n"
    original = raw.decode("utf-8").replace("\r\n", "\n")
    updated = patch(original)
    if original != updated:
        path.write_bytes(updated.replace("\n", newline).encode("utf-8"))
