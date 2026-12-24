"""Charge each actual front after s14 cleanup, then settle the daily equipment loss."""
import hashlib
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
OWNER = P + "CombatWear399s20;"
ANCHOR = "    :s14_done\n"
NEXT = "\n    .line 110\n    invoke-interface {v10}, Ljava/util/List;->iterator()Ljava/util/Iterator;"
HOOK = (f"    invoke-static {{v0, v10, v11}}, {OWNER}->wear("
        f"{P}Daily398t$Battle;Ljava/util/List;Ljava/util/List;)V\n")
LEDGER = (f"    invoke-static {{v0, v9}}, {P}CommanderLedger399s15;->recordLandCasualties("
          f"I{P}DivisionCombat$Force;)V")
ROUTE = f"    invoke-static {{v0, v9}}, {OWNER}->casualties(I{P}DivisionCombat$Force;)V"

TARGETS = (
    ("Daily398t", "defense(Ljava/util/List;IIIDDDD)V",
     "9a21016bb1dc54460d18ed64bb67fd4b8ed4c716f740da2d5736fcf93f7469e4",
     ANCHOR + NEXT, ANCHOR + HOOK + NEXT),
    ("DivisionCombat", "turnlogBody_casualties(Ljava/util/List;IIIDDDDZ)V",
     "d1133338e8f915f30fa83fb2809e5744fbe5f006732222b7f42beb1daca06744",
     LEDGER, ROUTE),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, signature, digest, old, new in TARGETS:
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        pattern = r"(?ms)^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$"
        matches = list(re.finditer(pattern, source))
        if len(matches) != 1 or not source.startswith(f".class final {P}{name};\n"):
            raise ValueError(f"Expected one {name}.{signature}")
        match = matches[0]
        body = match.group()
        original = body.replace(new, old, 1)
        if hashlib.sha256(original.encode()).hexdigest() != digest or original.count(old) != 1:
            raise ValueError(f"Unexpected {name}.{signature} layout")
        if source.count(OWNER) != int(body != original):
            raise ValueError(f"Duplicate or misplaced wear hook in {name}")
        if body == original:
            updated = source[:match.start()] + original.replace(old, new, 1) + source[match.end():]
            newline = "\r\n" if "\r\n" in raw else "\n"
            staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete wear and ledger hooks")
    for path, data in staged.items():
        path.write_bytes(data)
