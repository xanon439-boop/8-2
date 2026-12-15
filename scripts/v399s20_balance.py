"""Align land forecasts with the opening front and adjust its shared estimate."""
import hashlib
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
LIST = "Ljava/util/List;"
ESTIMATE = P + "DivisionCombat$CombatEstimate;"
HOOK = P + "LandBalance399s20;->"
WIDTH = f"{P}DivisionCombat;->widthEstimate({LIST}{LIST}IDDI){ESTIMATE}"

# v0 is the freshly returned CombatEstimate. The parameters start at v27.
END = "    move-result-object v0\n\n    return-object v0"
ADJUST = f"""    move-result-object v0

    move-object/from16 v1, p0
    move-object/from16 v2, p1
    move/from16 v3, p2
    invoke-static {{v0, v1, v2, v3}}, {HOOK}adjust({ESTIMATE}{LIST}{LIST}I)V

    return-object v0"""

# organizationRatio reserves v14 for the original battle width and v15 for
# the enabled flag until shock() overwrites that pair. v7 holds all defenders.
DEFENSE = f"""    invoke-static {{v7, v2, v1}}, {P}CombatWidth;->defendingFront({LIST}II){LIST}

    move-result-object v1"""
FRONTS = f"""    move v14, v1
    invoke-static {{v0, v2}}, {HOOK}aiEnabled({LIST}I)Z
    move-result v15
    if-eqz v15, :s20_legacy_front

    invoke-static {{v0, v1}}, {P}BattleLineRepair;->fit({LIST}I){LIST}
    move-result-object v0
    invoke-static {{v7, v2, v1}}, {P}BattleLineRepair;->defending({LIST}II){LIST}
    move-result-object v1
    goto :s20_front_ready

    :s20_legacy_front
{DEFENSE}

    :s20_front_ready"""

# Use the full roster for native modifiers, like CombatPreview399q.planned.
NATIVE = f"{P}BattleAssessment;->nativeModifiers399c({LIST}I)[D"
OLD_NATIVE = f"    invoke-static {{v0, v2}}, {NATIVE}"
NEW_NATIVE = f"    invoke-static/range {{p1 .. p2}}, {NATIVE}"

# v10 is dead after the last aget-wide. Restore v7 for the reserve divisor.
OLD_ESTIMATE = f"""    invoke-static/range {{v0 .. v6}}, {P}DivisionCombat;->widthEstimate({LIST}{LIST}IDD){ESTIMATE}

    move-result-object v3"""
NEW_ESTIMATE = f"""    move-object v10, v7
    move v7, v14
    invoke-static/range {{v0 .. v7}}, {WIDTH}
    move-result-object v3
    move-object v7, v10"""

AI_READ = f"    iget-wide v12, v3, {ESTIMATE}->dPressure:D"
AI_PREDICT = AI_READ + f"""
    invoke-static {{v12, v13, v15}}, {HOOK}predicted(DZ)D
    move-result-wide v12"""

# evaluate has 15 registers, with p1 at v11 and p3 at v13. The previous
# breakthrough result in v8/v9 has already been consumed.
PREVIEW_READ = f"    iget-wide v0, v0, {ESTIMATE}->dPressure:D"
PREVIEW_PREDICT = PREVIEW_READ + f"""
    invoke-static {{p1, p3}}, {HOOK}ordinary({LIST}I)Z
    move-result v8
    invoke-static {{v0, v1, v8}}, {HOOK}predicted(DZ)D
    move-result-wide v0"""

TARGETS = {
    "DivisionCombat": (
        f"widthEstimate({LIST}{LIST}IDDI){ESTIMATE}",
        "5cafe831a1bb4dfd72b1c3a6702b2ee0e272c6562aada8de343f0c3a88cd02a9",
        ((END, ADJUST),)),
    "DivisionAi": (
        f"organizationRatio(I{LIST}I)D",
        "7781397e29aa2a578e8b2fe0cab33d2457fe316c95c14810f3986ab27018c55a",
        ((DEFENSE, FRONTS), (OLD_NATIVE, NEW_NATIVE), (OLD_ESTIMATE, NEW_ESTIMATE),
         (AI_READ, AI_PREDICT))),
    "CombatPreview399q": (
        f"evaluate({LIST}{LIST}{LIST}II){P}CombatPreview399q;",
        "996a9a1cb3081d5c84fa26e0c36f55ea505aa5dd9f4a1ba1481494e083b58233",
        ((PREVIEW_READ, PREVIEW_PREDICT),)),
}


def patch(owner: str, source: str) -> str:
    signature, digest, edits = TARGETS[owner]
    pattern = r"(?ms)^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$"
    found = list(re.finditer(pattern, source))
    if len(found) != 1 or not source.startswith(f".class final {P}{owner};\n"):
        raise ValueError(f"Expected one {owner}.{signature}")
    match = found[0]
    body = match.group()
    original = body
    for old, new in edits:
        original = original.replace(new, old, 1)
    if hashlib.sha256(original.encode()).hexdigest() != digest:
        raise ValueError(f"Unexpected {owner}.{signature} instructions or registers")
    updated = original
    for old, new in edits:
        if updated.count(old) != 1:
            raise ValueError(f"Ambiguous {owner}.{signature} injection site")
        updated = updated.replace(old, new, 1)
    if body not in (original, updated) or source.count(HOOK) != body.count(HOOK):
        raise ValueError(f"Partial or misplaced {owner} balance hook")
    return source[:match.start()] + updated + source[match.end():]


def patch_all(smali: Path) -> None:
    root = smali / PKG
    if not root.is_dir():
        root = smali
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
        raise ValueError("Incomplete v399s20 balance hooks")
    for path, data in staged.items():
        path.write_bytes(data)
