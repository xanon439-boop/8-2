"""Extend the pinned Top397w gesture path and reserve the actual Top353 footprint."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = P + "TopMetrics399s19;->"
# Original classes, patched sources, and baksmali output after DEX label renumbering.
HASHES = (
    ("afac1a85c6a46edd1ebc993bfcf2f09d01eae7b023ee26814437f8bdeaf622d8",
     "fdb3e5ac9f03025deb78fe881d2fcab93493fb8659118ddcd6f3a7a866d1f9c5"),
    ("f42dee3e30960fd6b8fdac493336e965953dfabdc983c187a492047daef881aa",
     "35b65445af813ff1ab8a2d05ef861c897d544f1d2a7a390783dfd97ea4074597"),
    ("885323c7fb13a5e802202bf1bd89959805886e988a4c92aee247d554fc66d552",
     "9b0cc6df8dcdab2a0b82555b51119c33dff8b667024dfc76cf690a3061f41f71"),
)
BADGE = "7bfadbdb80516fc582a8ed0aaa7e0755b444e663eb8f388e218f5f3bfe9c9473"


def digest(text):
    return sha256(text.encode("utf-8")).hexdigest()


def once(text, before, after):
    if text.count(before) != 1:
        raise ValueError("Missing or duplicate HUD anchor: " + before[:100])
    return text.replace(before, after)


def patch_top(top):
    metric = f"    instance-of p0, p0, {P}FuelHud$Top;"
    extra = "".join(f"    instance-of v0, p0, {P}{name};\n\n    if-nez v0, :cond_12\n\n"
                    for name in ("Menu_InGame$9", "Menu_InGame$10", "ManpowerSupport$ManpowerTop"))
    top = once(top, metric, extra + metric)
    # press(III)V: v2 is dead at the validated hit, p0/p1 still hold x/y.
    hit = f"    :cond_86\n    sput-object v1, {P}Top397w;->pressed:{P}MenuElement;"
    top = once(top, hit, f"""    :cond_86
    invoke-static {{}}, {HOOK}ready()Z

    move-result v2

    if-eqz v2, :cond_a8

    sput-object v1, {P}Top397w;->pressed:{P}MenuElement;""")
    # A missing press (cancel, multi-touch, blocked down) consumes the click.
    top = once(top, "    if-eqz v0, :cond_39\n\n    if-ne v0, p1, :cond_38",
               "    if-ne v0, p1, :cond_38")
    top = once(top, "    :cond_39\n    if-ne v0, p1, :cond_51\n\n", "    :cond_39\n")
    # A hold always ends here, even if frame could no longer display the tooltip.
    # Never merge the former boolean p0 with the SliderMenu argument at :cond_51.
    start = top.index("    .line 69\n", top.index(".method static click("))
    end = top.index("    :cond_8d\n", start)
    return top[:start] + f"""    return v1

    .line 71
    :cond_51
    sget v0, {P}Top397w;->downPart:I

    invoke-static {{p0, p1, v0}}, {HOOK}tap({P}SliderMenu;{P}MenuElement;I)V

""" + top[end:]


def patch_layout(layout):
    # pack: p4 is the actual row height. v11 is overwritten by the following move.
    anchor = "    move-result v0\n\n    .line 17\n    move v11, v8"
    return once(layout, anchor, f"""    move-result v0

    move/from16 v11, p4

    invoke-static {{v0, v11}}, {HOOK}badgeSpace(II)I

    move-result v0

    .line 17
    move v11, v8""")


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    paths = [root / (name + ".smali") for name in ("Top397w", "HudPlacement", "Top353")]
    raw = [path.read_bytes().decode("utf-8") for path in paths]
    top, layout, badge = [text.replace("\r\n", "\n") for text in raw]
    state = digest(top), digest(layout)
    if digest(badge) != BADGE or state not in HASHES:
        raise ValueError("HUD layout or gesture drift, or partial v399s19 HUD patch")
    if state != HASHES[0]:
        return
    updated = patch_top(top), patch_layout(layout)
    if tuple(map(digest, updated)) != HASHES[1]:
        raise ValueError("Unexpected v399s19 HUD patch result")
    for path, old, new in zip(paths, raw, updated):
        newline = "\r\n" if "\r\n" in old else "\n"
        path.write_bytes(new.replace("\n", newline).encode("utf-8"))
