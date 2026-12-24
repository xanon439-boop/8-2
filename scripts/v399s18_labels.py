"""Local country-name hooks for both visible copies of the map."""

import hashlib
import re
from pathlib import Path

PACKAGE = "age/of/civilizations2/jakowski/lukasz"
LABELS = f"L{PACKAGE}/MapLabels399s18;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
METHODS = {
    "drawCivilizationName": "020331c8294cf1174ba749fc4256ae8082bed88e67bd8a64b34655480faac2b7",
    "drawCivilizationName_SecondSideOfMap": "fb8dd8b686117e9d46104692b9b67e6ab7e12062bba4d4ad8b2a30492f18ff4c",
}

# Both methods have six local registers. v1 retains the original char result
# and v4 carries the same tint through the loop. p0..p7 and v2/v3/v5 stay put.
SCALE = ("    invoke-virtual {p3, p4}, Lcom/badlogic/gdx/graphics/g2d/"
         "BitmapFont$BitmapFontData;->setScale(F)V")
CHAR = f"    invoke-virtual {{p4, p3}}, L{PACKAGE}/Civilization;->getCivNameCharacter(I)C"
TEXT = CHAR + """

    move-result p4

    new-instance p5, Ljava/lang/StringBuilder;

    invoke-direct {p5}, Ljava/lang/StringBuilder;-><init>()V

    invoke-virtual {p5, p4}, Ljava/lang/StringBuilder;->append(C)Ljava/lang/StringBuilder;

    invoke-virtual {p5}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v1"""
ANGLE = f"    iget-object p4, p0, L{PACKAGE}/Civilization_Region;->lPointsAngle:Ljava/util/List;"
TINT = f"""    new-instance v4, {COLOR}

    sget p4, L{PACKAGE}/Game_Render;->CIVILIZATION_NAMES_ALPHA:F

    const/high16 p5, 0x3f800000    # 1.0f

    invoke-direct {{v4, p5, p5, p5, p4}}, {COLOR}-><init>(FFFF)V

    invoke-static {{v4}}, L{PACKAGE}/Map382;->tintName({COLOR})V

""" + ANGLE
CALL = "    invoke-static/range {v0 .. v5}, "
EDITS = (
    (SCALE, SCALE + f"\n\n    invoke-static {{}}, {LABELS}ink(){COLOR}\n\n    move-result-object v4"),
    (TEXT, CHAR + "\n\n    move-result v1"),
    (TINT, ANGLE),
    (CALL + f"L{PACKAGE}/CFG;->drawTextRotatedBorder({BATCH}Ljava/lang/String;II{COLOR}F)V",
     CALL + f"{LABELS}draw({BATCH}CII{COLOR}F)V"),
)


def _patch_method(match: re.Match) -> str:
    name = match.group(1)
    body = match.group()
    original = body
    if LABELS in body:
        for old, new in EDITS:
            original = original.replace(new, old, 1)
    if hashlib.sha256(original.encode("utf-8")).hexdigest() != METHODS[name]:
        raise ValueError(f"Civilization_Region.{name}: unexpected instructions or registers")
    patched = original
    for old, new in EDITS:
        if patched.count(old) != 1:
            raise ValueError(f"Civilization_Region.{name}: missing or ambiguous anchor")
        patched = patched.replace(old, new)
    if body not in (original, patched):
        raise ValueError(f"Civilization_Region.{name}: partial label patch")
    return patched


def patch_all(smali_dir: Path) -> None:
    path = smali_dir / PACKAGE / "Civilization_Region.smali"
    raw = path.read_bytes()
    nl = "\r\n" if b"\r\n" in raw else "\n"
    source = raw.decode("utf-8").replace("\r\n", "\n")
    result = source
    for name in METHODS:
        pattern = rf"(?ms)^\.method protected final ({name})\({BATCH}IIFFII\)V\n.*?^\.end method"
        result, count = re.subn(pattern, _patch_method, result)
        if count != 1:
            raise ValueError(f"Civilization_Region.{name}: expected exactly one method")
    if result != source:
        path.write_bytes(result.replace("\n", nl).encode("utf-8"))
