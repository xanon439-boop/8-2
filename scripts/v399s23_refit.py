"""Replace the scenario-only refit and weight affordable AI recruit choices."""
import hashlib
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
HOOK = P + "AiRefit399s23;->"
TEMPLATE = P + "DivisionModel$Template;"

# v8 already holds the old winner. v6:v7 has been consumed by Math.pow
# and is overwritten on each later use. Apply this multiplier before the
# wartime and armor multipliers, preserving the contiguous s14/s15 hooks.
BASE = "    div-double v1, v27, v1"
RECRUIT = BASE + f"""

    move/from16 v6, p0
    invoke-static {{v6, v0, v1, v2}}, {HOOK}recruit(I{TEMPLATE}D)D
    move-result-wide v1"""

TARGETS = {
    "Ai318": (
        "refit0(I)I",
        "e1ec9dddad2f7c15d383ca7e50d77f966f52c46e4282328a3ee38d4ec6950910",
        f"    invoke-static {{p0}}, {P}Ai318;->refitBody(I)I",
        f"    invoke-static {{p0}}, {HOOK}run(I)I"),
    "DivisionAi": (
        f"template(II){TEMPLATE}",
        "0e3e34cfe47b237575df342c7c29f384842a860cc88f46f0f71fcaa66a2d79f4",
        BASE, RECRUIT),
}


def patch(owner, source):
    signature, digest, old, new = TARGETS[owner]
    pattern = r"(?ms)^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$"
    matches = list(re.finditer(pattern, source))
    if len(matches) != 1 or not source.startswith(f".class final {P}{owner};\n"):
        raise ValueError(f"Expected one {owner}.{signature}")
    match = matches[0]
    body = match.group()
    clean = body.replace(new, old, 1)
    if clean.count(old) != 1 or hashlib.sha256(clean.encode()).hexdigest() != digest:
        raise ValueError(f"Unexpected {owner}.{signature} instructions or registers")
    updated = clean.replace(old, new, 1)
    if body not in (clean, updated) or source.count(HOOK) != int(body == updated):
        raise ValueError(f"Partial or misplaced {owner} refit hook")
    return source[:match.start()] + updated + source[match.end():]


def patch_all(smali):
    root = Path(smali) / PKG
    if not root.is_dir():
        root = Path(smali)
    staged = {}
    for owner in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        updated = patch(owner, source)
        if updated != source:
            newline = "\r\n" if "\r\n" in raw else "\n"
            staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete v399s23 refit hooks")
    for path, data in staged.items():
        path.write_bytes(data)
