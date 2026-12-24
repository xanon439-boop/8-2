"""Add AI defense to the existing once-per-turn diplomacy guard."""

import hashlib
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
TARGET = "WarDiplomacyRules.smali"
METHOD = re.compile(r"(?ms)^\.method [^\n]* advanceTurn\(\)V\n.*?^\.end method\n")
# Covers the existing turn guard, all five registers and phase receipts.
ORIGINAL = "ffaf2a833d8b555e119a89b949a66de1c13e803988c32441e22445d85e08e589"
CLAIM = f"    invoke-static {{}}, L{PKG}/Claim359;->tick()V\n"
HELPER = f"L{PKG}/AllianceDefense399s19;"
HOOK = f"\n    invoke-static {{}}, {HELPER}->tick()V\n"


def patch(source: str) -> str:
    matches = list(METHOD.finditer(source))
    if len(matches) != 1:
        raise ValueError("Expected one WarDiplomacyRules.advanceTurn()V")
    match = matches[0]
    body = match.group()
    clean = body.replace(CLAIM + HOOK, CLAIM, 1)
    if hashlib.sha256(clean.encode("utf-8")).hexdigest() != ORIGINAL:
        raise ValueError("WarDiplomacyRules.advanceTurn instructions or registers changed")
    patched = clean.replace(CLAIM, CLAIM + HOOK, 1)
    result = source[:match.start()] + patched + source[match.end():]
    if result.count(HELPER) != 1:
        raise ValueError("Missing or duplicate AI defense call")
    return result


def patch_all(smali: Path) -> None:
    path = Path(smali) / PKG / TARGET
    raw = path.read_bytes()
    source = raw.decode("utf-8").replace("\r\n", "\n")
    updated = patch(source)
    if source != updated:
        newline = "\r\n" if b"\r\n" in raw else "\n"
        path.write_bytes(updated.replace("\n", newline).encode("utf-8"))
