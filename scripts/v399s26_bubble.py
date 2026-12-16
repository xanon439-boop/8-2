"""Reuse native land battle art and unscaled tap coordinates for spectators."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
OBSERVER = "ObserverBattle399s26"
TARGETS = {
    "Game_Render": "4017ab4610125348141404e1bf719adf8eceb2634ad8cb4866936068e455fee7",
    "DivisionMap": "dc8a7a8c6ad48e45dc2b2a9a4b4640c20945b2363268f96beebb3488bca38f94",
    "CampaignOps": "bdb079fdd1d5cc0fbb53d85e6c2d3c1def617d0d424d0dae313b659c3bffb799",
    "Map_TouchManager": "d8a290c5eee6d9f5fbfb09b1b5c2a0ae245e72d4a5d7ad681e9bdf2ccc52ff8e",
}
CALLS = {
    ("Game_Render", "drawWithoutScale", f"({BATCH})V"): {
        (OBSERVER, "draw", f"({BATCH})V"): 1,
    },
    ("CampaignOps", "bubble", "(IIII)V"): {
        (OBSERVER, "capture", "(IIII)Z"): 1,
    },
    ("Map_TouchManager", "actionUp_setActiveProvinceID", "(II)V"): {
        (OBSERVER, "tap", "(II)Z"): 1,
    },
    (OBSERVER, "draw", f"({BATCH})V"): {
        ("BattleArt397q", "bubble", f"({BATCH}F{P}DivisionMap$CombatBubble;I)V"): 1,
    },
    (OBSERVER, "tap", "(II)Z"): {
        ("OrderMenu", "show", f"(Ljava/lang/String;Ljava/util/List;{P}OrderMenu$Pick;Ljava/lang/Runnable;)V"): 1,
    },
}

# Each anchor ends just before the injection. Reuse v0 before its first
# assignment in both static bubble methods. v3 is the boolean result also
# used by the two original handlers, with v0..v2 and p1/p2 preserved.
EDITS = {
    "Game_Render": (
        f"    invoke-interface {{v0, p0}}, {P}Game_Render$Renderer;->drawWithoutScale({BATCH})V",
        f"\n\n    invoke-static {{p0}}, {P}{OBSERVER};->draw({BATCH})V",
    ),
    "DivisionMap": (
        f".method static drawCombatBubbles({BATCH}F)V\n    .registers 20",
        f"""

    sget-boolean v0, {P}CFG;->SPECTATOR_MODE:Z

    if-eqz v0, :player_bubbles_26

    return-void

    :player_bubbles_26""",
    ),
    "CampaignOps": (
        ".method static bubble(IIII)V\n    .registers 6",
        f"""

    invoke-static {{p0, p1, p2, p3}}, {P}{OBSERVER};->capture(IIII)Z

    move-result v0

    if-eqz v0, :player_box_26

    return-void

    :player_box_26""",
    ),
    "Map_TouchManager": (
        f"    :cond_6f\n    invoke-static {{}}, {P}DivisionTouch;->mapTapStart()V",
        f"""

    invoke-static {{p1, p2}}, {P}{OBSERVER};->tap(II)Z

    move-result v3

    if-nez v3, :cond_7c""",
    ),
}


def restore(name: str, source: str) -> str:
    source = source.replace("\r\n", "\n")
    anchor, addition = EDITS[name]
    if source.count(anchor + addition) != 1:
        raise ValueError(f"Missing or ambiguous spectator hook in {name}")
    original = source.replace(anchor + addition, anchor)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected spectator baseline for {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    pending = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        anchor, addition = EDITS[name]
        updated = source.replace(anchor, anchor + addition)
        restore(name, updated)
        newline = "\r\n" if "\r\n" in raw else "\n"
        pending[path] = updated.replace("\n", newline).encode("utf-8")
    for path, data in pending.items():
        path.write_bytes(data)
