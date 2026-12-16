"""Keep resistance penalties without transferring wartime control after three ticks."""
from hashlib import sha256
import json
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
TARGETS = {
    "Occ340": "bddca0e9c082c32954e7b537e181f13a173bddd67008c57c5982c1b07ec7b23e",
    "OccMap340": "8379b017b1a59ac70ef4778204352df37901972a70bea17b013d7416e5bd241d",
    "Alert352": "d17d27f2332ed087ba701a49a94658ebd9a0699e7dfee7cf95592c81b92d266e",
}
PATCHED = {
    "Occ340": "af644a0b8509e56bfa958894aa293503eb12b249ae35fb05e1c1d90ac6fcb6fe",
    "OccMap340": "779b781fe8d62ef60954d12b3a12969dc8a25f3b240aa758e64d6de915e46e0b",
    "Alert352": "b20621e09678b38d0805fec0ce055cc792a3441c0d6fc14123c1f8d3da9c0102",
}
CALLS = {}

# Exact deleted s29 fragments for offline replay. Only the removed branch called
# these private methods. The surrounding methods anchor their original positions.
BASE = ".method static base(Lage/of/civilizations2/jakowski/lukasz/Province;I)I\n"
SABOTAGE = ".method static sabotage(Lage/of/civilizations2/jakowski/lukasz/Province;)I\n"
ARMY_OF = """.method private static armyOf(Lage/of/civilizations2/jakowski/lukasz/Province;I)I
    .registers 2

    .line 510
    :try_start_0
    invoke-virtual {p0, p1}, Lage/of/civilizations2/jakowski/lukasz/Province;->getArmyCivID(I)I

    move-result p0
    :try_end_4
    .catch Ljava/lang/RuntimeException; {:try_start_0 .. :try_end_4} :catch_5

    return p0

    :catch_5
    const/4 p0, 0x1

    return p0
.end method

"""
REVOLT = """.method private static revolt(Lage/of/civilizations2/jakowski/lukasz/Province;I)V
    .registers 5

    .line 519
    :try_start_0
    invoke-virtual {p0}, Lage/of/civilizations2/jakowski/lukasz/Province;->getCivID()I

    move-result v0

    const/4 v1, 0x0

    .line 520
    invoke-virtual {p0, v1}, Lage/of/civilizations2/jakowski/lukasz/Province;->getArmy(I)I

    move-result v2

    .line 521
    invoke-virtual {p0, v1}, Lage/of/civilizations2/jakowski/lukasz/Province;->updateArmy(I)V

    .line 522
    invoke-virtual {p0, p1, v1}, Lage/of/civilizations2/jakowski/lukasz/Province;->setCivID(IZ)V

    .line 523
    invoke-virtual {p0, v0, v2}, Lage/of/civilizations2/jakowski/lukasz/Province;->updateArmy(II)V
    :try_end_12
    .catch Ljava/lang/RuntimeException; {:try_start_0 .. :try_end_12} :catch_12

    :catch_12
    return-void
.end method

"""

# All sabotage exits still reach :cond_21c. Keep the original Province in v0,
# zero the legacy counter on update and continue into the non-war compliance test.
HIGH = """    :cond_21c
    const/high16 v2, 0x42700000    # 60.0f

    cmpl-float v1, v1, v2

    if-ltz v1, :cond_25d

    if-eqz v15, :cond_25d

    if-eqz v14, :cond_25d

    if-eqz v20, :cond_25d

    const-wide/high16 v1, 0x3fd0000000000000L    # 0.25

    cmpg-double v7, v3, v1

    if-gez v7, :cond_25d

    move/from16 v0, p5

    if-nez v0, :cond_25d

    move-object/from16 v0, v23

    .line 432
    invoke-static {v0, v10}, Lage/of/civilizations2/jakowski/lukasz/Occ340;->armyOf(Lage/of/civilizations2/jakowski/lukasz/Province;I)I

    move-result v1

    if-nez v1, :cond_25f

    .line 433
    iget v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occHigh341:I

    const/4 v2, 0x1

    add-int/2addr v1, v2

    iput v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occHigh341:I

    .line 434
    iget v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occHigh341:I

    const/4 v2, 0x3

    if-lt v1, v2, :cond_262

    .line 435
    invoke-static {v0, v11}, Lage/of/civilizations2/jakowski/lukasz/Occ340;->revolt(Lage/of/civilizations2/jakowski/lukasz/Province;I)V

    invoke-virtual {v0}, Lage/of/civilizations2/jakowski/lukasz/Province;->getCivID()I

    move-result v1

    if-eq v1, v10, :cond_294

    const/4 v1, 0x0

    .line 436
    iput v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occOwner340:I

    const/4 v0, 0x0

    .line 437
    iput v0, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occResist340:F

    .line 438
    iput v0, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occComply340:F

    .line 439
    iput v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occGarrison341:I

    .line 440
    iput v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occSabotage341:I

    .line 441
    iput v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occHigh341:I

    goto :goto_294

    :cond_25d
    move-object/from16 v0, v23

    :cond_25f
    const/4 v1, 0x0

    .line 445
    iput v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occHigh341:I

    :cond_262
    if-nez v15, :cond_294
"""
RESET = """    :cond_21c
    move-object/from16 v0, v23

    const/4 v1, 0x0

    .line 445
    iput v1, v9, Lage/of/civilizations2/jakowski/lukasz/Save_Provinces_GameData;->occHigh341:I

    if-nez v15, :cond_294
"""

EDITS = {
    "Occ340": (
        (ARMY_OF + BASE, BASE),
        (REVOLT + SABOTAGE, SABOTAGE),
        (HIGH, RESET),
    ),
    "OccMap340": ((json.dumps("抵抗很高：驻军不足 1/4 且没有部队时会起义"),
                   json.dumps("抵抗很高，驻军可能受损，生产可能遭破坏")),),
    "Alert352": ((json.dumps(" 个省达到 60，驻军不足时会起义"),
                  json.dumps(" 个省达到 60，留意驻军损失")),),
}


def _normalize(source):
    newline = "\r\n" if "\r\n" in source else "\n"
    lf = source.replace("\r\n", "\n")
    if "\r" in lf or lf.replace("\n", newline) != source:
        raise ValueError("Mixed line endings in occupation overlay")
    return lf, newline


def _change(owner, source, reverse):
    for old, new in EDITS[owner]:
        if reverse:
            old, new = new, old
        if source.count(old) != 1:
            raise ValueError(f"Unexpected occupation anchor in {owner}")
        source = source.replace(old, new)
    expected = TARGETS if reverse else PATCHED
    if sha256(source.encode()).hexdigest() != expected[owner]:
        raise ValueError(f"Unexpected occupation result in {owner}")
    return source


def restore(owner: str, source: str) -> str:
    lf, newline = _normalize(source)
    if owner not in PATCHED or sha256(lf.encode()).hexdigest() != PATCHED[owner]:
        raise ValueError(f"Unexpected occupation patch in {owner}")
    return _change(owner, lf, True).replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for owner, digest in TARGETS.items():
        path = root / (owner + ".smali")
        source, newline = _normalize(path.read_bytes().decode())
        if sha256(source.encode()).hexdigest() != digest:
            restore(owner, source)
            continue
        updated = _change(owner, source, False)
        if restore(owner, updated) != source:
            raise ValueError(f"Non-reversible occupation patch in {owner}")
        staged[path] = updated.replace("\n", newline).encode()
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial occupation installation")
    for path, data in staged.items():
        path.write_bytes(data)
