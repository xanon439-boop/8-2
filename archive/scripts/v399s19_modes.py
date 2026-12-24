"""Install the in-game map mode paint hooks. No changes to menu actions or hit tests."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
SB = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
HOOK = P + "MapModes399s19;->"
BUTTON = "Button_Options_NS_MapModes"
MENU = "Menu_InGame_MapModes"

ENTRY = "    move-object v8, p1"
RETURN = """
    move-result v0

    if-eqz v0, :native_modes_399s19

    return-void

    :native_modes_399s19
""" + ENTRY
ROW = (f"    invoke-static/range {{p0 .. p4}}, {HOOK}row({P}{BUTTON};{SB}IIZ)Z\n"
       + RETURN)
# p0..p6 = v12..v18. Build a contiguous temporary argument range. Leave all
# original parameters intact on fallback, including the high registers p4/p5.
TITLE = f"""    iget-object v0, p0, {P}{MENU}$5;->this$0:{P}{MENU};

    move-object v1, p1

    move v2, p2

    move v3, p3

    move/from16 v4, p4

    move/from16 v5, p5

    invoke-static/range {{v0 .. v5}}, {HOOK}title({P}{MENU};{SB}IIII)Z
""" + RETURN

# v0 held the consumed renderer and is next assigned by sget-object. Branch
# around just the water shader. Leave relief, clouds, lighting and capitals live.
SEA = f"    invoke-static {{p0}}, {P}Map394;->sea({SB})V"
PRESSURE = f"""    invoke-static {{}}, {HOOK}pressure()Z

    move-result v0

    if-nez v0, :keep_pressure_399s19

{SEA}

    :keep_pressure_399s19"""

TARGETS = (
    (BUTTON, "drawButtonBG", ENTRY, ROW,
     "c4f7e0527962822b30c98132dc3e1cd57928d9cca1687f94ad0cb4ad0a478751"),
    (BUTTON + "2", "drawButtonBG", ENTRY, ROW,
     "2657dc665c2e2feade2f53dec60f30e0ec354d15556d791f6e9cec8ba0410a17"),
    (MENU + "$5", "draw", ENTRY, TITLE,
     "fd75fec42714f33280e6b3da13354c5eee50b23cf79fcd86ddb3443ff93c8586"),
    ("Game_Render", "draw", SEA, PRESSURE,
     "295d29c7c4390d9518b5fac7963c2c4aff5408ad7b8cb1f903b4f19352134e4c"),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG
    if not root.is_dir():
        root = smali
    staged = {}
    for owner, method, old, new, digest in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        pattern = r"(?ms)^\.method [^\n]* " + method + r"\(.*?^\.end method$"
        matches = list(re.finditer(pattern, source))
        if len(matches) != 1:
            raise ValueError(f"{owner}: cannot identify unique {method}")
        match = matches[0]
        body = match.group()
        installed = new in body
        if source.count(HOOK) != int(installed) or body.count(old) != 1:
            raise ValueError(f"{owner}: partial, misplaced or duplicate map mode hook")
        native = body.replace(new, old)
        if sha256(native.encode("utf-8")).hexdigest() != digest:
            raise ValueError(f"{owner}: unexpected {method} layout")
        if not installed:
            updated = source[:match.start()] + body.replace(old, new) + source[match.end():]
            newline = "\r\n" if "\r\n" in raw else "\n"
            staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete map mode installation")
    for path, data in staged.items():
        path.write_bytes(data)
