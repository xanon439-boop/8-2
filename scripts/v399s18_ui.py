"""Install the live political card decorations after v399s17."""
import hashlib
import re
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
BOX = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIII"
PANEL = P + "Panel399s18;->"
CHROME = P + "CountryPanelChrome399s9;->"

# The portrait and cabinet rectangles are both live here, before the deputy and labels.
PORTRAIT = ("    invoke-static {v2, v7, v11, v3, v13}, "
            + P + "CountryPanelLive399s9;->drawPortrait(" + BOX + ")V")
CARD = PORTRAIT + f"""

    invoke-static {{v2, v7, v11, v3, v13}}, {PANEL}leader({BOX})V

    invoke-static {{v2, v14, v11, v15, v13}}, {PANEL}cabinet({BOX})V"""

# The inner surface precedes both the empty state and the scrolling content.
SURFACE = ("    invoke-static/range {v11 .. v16}, " + P + "AdaptiveUi$Theme;->rect("
           + BOX + "Lcom/badlogic/gdx/graphics/Color;)V")
SPIRITS = SURFACE + f"\n\n    invoke-static/range {{v11 .. v15}}, {PANEL}spirits({BOX})V"

# v7 is the consumed patch inset. Save the boolean result there. Keep v11 (packed
# float), v14 (hover), the outline and every player/foreign branch intact.
PATCH = ("    invoke-static/range {v1 .. v8}, " + CHROME
         + "patch(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
         + P + "CountryPanelAssets399s9$Asset;IIIIII)Z")
WELL = "    invoke-static {v9, v1, v2, v3, v4}, " + CHROME + "drawWell(" + BOX + ")V"
FOCUS = f"""    if-eqz v7, :native_well_399s18

    invoke-static {{v9, v1, v2, v3, v4}}, {PANEL}focus({BOX})Z

    move-result v7

    if-nez v7, :end_well_399s18

    :native_well_399s18
{WELL}

    :end_well_399s18"""

TARGETS = (
    ("CountryPanelLive399s9", "drawPoliticsCard",
     "b56ebf2bd4b6bf42984b6206ea16c56449e7fe202b8a9a609326b1b07cd12b6a",
     ((PORTRAIT, CARD),)),
    ("CountryPanelChrome399s9", "drawFocusBadge",
     "acce97ce429155cef2fda5994a68063cfe63b36480770ba99fbe2b083392da26",
     ((PATCH, PATCH + "\n\n    move-result v7"), (WELL, FOCUS))),
    ("CountrySpirits$View", "draw",
     "e38fc1c9798c8d839dc5a85ded6683675069ac983ff0d516f3e414cde305fcfc",
     ((SURFACE, SPIRITS),)),
)


def patch_all(smali_dir: Path) -> None:
    root = smali_dir / PKG
    if not root.is_dir():
        root = smali_dir
    staged = {}
    for owner, method, digest, changes in TARGETS:
        path = root / (owner + ".smali")
        label = owner + "." + method
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        source = raw.replace("\r\n", "\n")
        pattern = r"(?ms)^\.method [^\n]* " + re.escape(method) + r"\(.*?^\.end method$"
        matches = list(re.finditer(pattern, source))
        if len(matches) != 1:
            raise ValueError(label + ": expected a unique method")
        match = matches[0]
        body = match.group()
        if source.count(PANEL) != body.count(PANEL):
            raise ValueError(label + ": unexpected hook outside method")

        # Undo exact hooks in memory to check the same s17 fingerprint on every run.
        patched = PANEL in body
        original = body
        if patched:
            for old, new in changes:
                if original.count(new) != 1:
                    raise ValueError(label + ": partial or duplicate hook")
                original = original.replace(new, old)
        if hashlib.sha256(original.encode("utf-8")).hexdigest() != digest:
            raise ValueError(label + ": unexpected s17 method layout")
        if not patched:
            for old, new in changes:
                if body.count(old) != 1:
                    raise ValueError(label + ": unexpected anchor")
                body = body.replace(old, new)
            updated = source[:match.start()] + body + source[match.end():]
            staged[path] = updated.replace("\n", nl).encode("utf-8")

    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial v399s18 panel patch")
    for path, data in staged.items():
        path.write_bytes(data)
    print("Panel399s18: 4/4 live hooks " + ("installed" if staged else "verified"))
