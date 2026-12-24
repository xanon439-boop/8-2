"""Render only the command keys. Keep s24 positions, text, hit tests and gestures."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
SB = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
HOOK = P + "CommandBar399s25;->"
ARMY = P + "Army378;->"
DESK = P + "ArmyDesk;->"
TARGETS = {
    "Army378": "a024f3f9d078601f60229c41bf52879fd4cc1e8fa83ed367423dd8135a492fc7",
    "ArmyDesk": "8d65e8724cfd02526a2b76c5d7ec480c97f2d81aa9a53b16ff75edbfe6cafd3b",
}

# The complete removed block is also the inverse patch for the historical
# s19 class fingerprint. There are no jumps into it from outside the loop.
OLD = f"""\
    .line 195
    sget-object v7, {ARMY}bx:[I

    aget v2, v7, v0

    sget-object v8, {ARMY}by:[I

    aget v3, v8, v0

    sget-object v13, {ARMY}bw:[I

    aget v4, v13, v0

    sget v5, {ARMY}bh:I

    sget-object v6, {ARMY}EDGE:{COLOR}

    move-object v1, p0

    invoke-static/range {{v1 .. v6}}, {P}IndustryUi$StockCard;->rect({SB}IIII{COLOR})V

    .line 196
    aget v1, v7, v0

    add-int/lit8 v2, v1, 0x1

    aget v1, v8, v0

    add-int/lit8 v3, v1, 0x1

    aget v1, v13, v0

    add-int/lit8 v4, v1, -0x2

    sget v1, {ARMY}bh:I

    add-int/lit8 v5, v1, -0x2

    sget v1, {ARMY}pressed:I

    if-eq v0, v1, :cond_4d

    invoke-static {{v0}}, {ARMY}lit(I)Z

    move-result v1

    if-eqz v1, :cond_4a

    goto :goto_4d

    :cond_4a
    sget-object v1, {ARMY}BTN:{COLOR}

    goto :goto_4f

    :cond_4d
    :goto_4d
    sget-object v1, {ARMY}BTN_ON:{COLOR}

    :goto_4f
    move-object v6, v1

    move-object v1, p0

    invoke-static/range {{v1 .. v6}}, {P}IndustryUi$StockCard;->rect({SB}IIII{COLOR})V

    .line 197
    sget-object v1, {ARMY}labels:[Ljava/lang/String;

    aget-object v2, v1, v0

    aget v3, v7, v0

    aget v1, v8, v0

    sget v4, {ARMY}bh:I

    sget v5, {P}CFG;->TEXT_HEIGHT:I

    sub-int/2addr v4, v5

    div-int/lit8 v4, v4, 0x2

    add-int/2addr v4, v1

    aget v5, v13, v0

    sget v6, {P}CFG;->TEXT_HEIGHT:I

    sget-object v7, {ARMY}TEXT:{COLOR}

    const/4 v8, 0x1

    move-object v1, p0

    invoke-static/range {{v1 .. v8}}, {P}UiLayout;->text({SB}Ljava/lang/String;IIII{COLOR}Z)V"""

# .registers 15 aliases p0 to v14. v0 is the counter, v1/v2 are dead.
NEW = f"""\
    .line 195
    invoke-static {{v0}}, {ARMY}lit(I)Z

    move-result v1

    sget-object v2, {ARMY}labels:[Ljava/lang/String;

    aget-object v2, v2, v0

    invoke-static {{p0, v0, v1, v2}}, {HOOK}button({SB}IZLjava/lang/String;)V"""

START = "    :cond_15\n    const/4 v0, 0x0"
ACTION = f"""\
    invoke-static {{v6}}, {DESK}action(I)Ljava/lang/String;

    move-result-object v19

    move-object/from16 v1, p0

    move-object v6, v7

    move-object/from16 v7, v19

    invoke-static/range {{v1 .. v7}}, {DESK}box({SB}IIII{COLOR}Ljava/lang/String;)V"""


def _exit(label, reg):
    # Both paths out of the original try/finally, including rethrow.
    prefix = f"    :goto_{label}\n"
    return (prefix + f"    sget-object {reg}, {COLOR}->WHITE:{COLOR}\n\n"
            f"    invoke-virtual {{p0, {reg}}}, {SB}->setColor({COLOR})V",
            prefix + f"    invoke-static {{p0}}, {HOOK}end({SB})V")


EDITS = {
    "Army378": (
        (START, START + f"\n\n    invoke-static {{p0}}, {HOOK}begin({SB})V"),
        (OLD, NEW), _exit("ca", "v0"), _exit("d0", "v1"),
    ),
    "ArmyDesk": ((ACTION, ACTION.replace(DESK + "box", HOOK + "box")),),
}


def _transform(name, source, reverse):
    header = f".method static draw({SB})V\n"
    if name not in TARGETS or source.count(header) != 1:
        raise ValueError(f"Unexpected command bar target {name}")
    start = source.index(header)
    stop = source.index(".end method", start)
    draw = source[start:stop]
    for old, new in EDITS[name]:
        if reverse:
            old, new = new, old
        if draw.count(old) != 1:
            raise ValueError(f"Missing or ambiguous command bar anchor in {name}")
        draw = draw.replace(old, new)
    return source[:start] + draw + source[stop:]


def restore(name: str, source: str) -> str:
    original = _transform(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Command bar baseline mismatch in {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        updated = _transform(name, source, False)
        restore(name, updated)
        newline = "\r\n" if "\r\n" in raw else "\n"
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial command bar installation")
    for path, data in staged.items():
        path.write_bytes(data)
