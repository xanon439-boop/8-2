"""Wire the v399s9 country panel renderer into the game and spirit overlays."""

import re

from patch388 import P, method, once
from v399s6b_dip import edit, font
from v399s7_spirit import once as once_pattern, replace_body

SOURCES = tuple("src/v399s9-panel/" + name for name in (
    "CountryPanelAssets399s9.java",
    "CountryPanelInput399s9.java",
    "CountryPanelLayout399s9.java",
    "CountryPanelRenderer399s9.java",
    "CountryPanelText399s9.java",
    "CountryPanelChrome399s9.java",
))

PACKAGE = "age/of/civilizations2/jakowski/lukasz"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
MENU = P + "SliderMenu;"
CHROME = P + "CountryPanelChrome399s9;->"
DRAW = f"draw({BATCH}IIZ)V"
DRAW2 = f"    invoke-virtual/range {{v1 .. v8}}, {P}Image;->draw2({BATCH}IIIIZZ)V\n"
BADGE_ARGS = f"({P}MenuElement;{BATCH}III)V"
SLOT_ARGS = f"({BATCH}IIIIZ)V"


def menu_chrome(source, edge, edge_register, following, hook, registers, setup=""):
    start = f"    sget {edge_register}, {P}Images;->{edge}:I\n"
    # Stay within this edge's drawing block and stop at its first draw2.
    pattern = (re.escape(start) + r"(?:(?![^\n]*->draw2\()[^\n]*\n)*"
               + re.escape(DRAW2 + "\n" + following))

    def change(body):
        once_pattern(body, pattern, hook)
        anchor = re.search(pattern, body).group()
        call = f"    invoke-static {{{registers}}}, {CHROME}{hook}({MENU}{BATCH}II)V\n\n"
        return once(body, anchor, anchor[:-len(following)] + setup + call + following)

    return method(source, DRAW, change)


def header_chrome(source):
    sync = f"    invoke-static {{p0, v12, v1}}, {P}AdaptiveUi;->syncDockOffset({MENU}II)V\n\n"
    following = f"    sget-object v1, {P}CFG;->game:{P}Game;\n"
    start = f"    sget v1, {P}Images;->new_game_top_edge:I\n"
    old_plate = re.escape(start) + r"(?:(?![^\n]*->draw2\()[^\n]*\n)*" + re.escape(DRAW2 + "\n")

    def change(body):
        once_pattern(body, old_plate, "old header plate")
        body = re.sub(old_plate, "", body, count=1)
        # The move/from16 before sync already holds p3 in v1. The next sget redefines v1.
        call = f"    invoke-static {{p0, p1, v12, v1}}, {CHROME}drawHeaderChrome({MENU}{BATCH}II)V\n\n"
        return once(body, sync + following, sync + call + following)

    return method(source, DRAW, change)


def stats_chrome(source):
    clip = f"    invoke-virtual {{v0, v9, v13, v10, v11}}, {MENU}->beginClip({BATCH}IIZ)V\n"
    return menu_chrome(source, "new_game_top_edge_line", "v4", clip,
                       "drawStatsChrome", "v0, v9, v13, v10")


def actions_chrome(source):
    clip = f"    invoke-virtual {{p0, p1, p2, p3, p4}}, {MENU}->beginClip({BATCH}IIZ)V\n"
    return menu_chrome(source, "new_game_top_edge_line", "v2", clip,
                       "drawActionsChrome", "p0, p1, p2, p3")


def focus_badge(source):
    def change(body):
        anchor = f"    invoke-static/range {{p4 .. p4}}, {P}FocusTrees;->state(I){P}FocusTrees$CountryState;\n"
        once_pattern(body, re.escape(anchor), "FocusBadge.draw")
        return replace_body(body, 5, [
            f"invoke-static {{p0, p1, p2, p3, p4}}, {CHROME}drawFocusBadge{BADGE_ARGS}",
            "return-void",
        ])

    return method(source, "draw" + BADGE_ARGS, change)


def spirit_slot(source):
    def change(body):
        anchor = f"    invoke-static {{}}, {P}SpiritLayout400s7;->border()I\n"
        once_pattern(body, re.escape(anchor), "SpiritTile400s7.bg")
        return replace_body(body, 6, [
            f"invoke-static/range {{p0 .. p5}}, {CHROME}drawSpiritSlotBg{SLOT_ARGS}",
            "return-void",
        ])

    return method(source, "bg" + SLOT_ARGS, change)


def spirit_rule(source):
    signature = f"drawHeader({BATCH}III{P}SpiritLayout400s7$Layout;)V"
    anchor = (
        f"    invoke-static {{}}, {P}SpiritLayout400s7;->border()I\n\n"
        "    move-result v5\n\n"
        f"    sget-object v6, {P}SpiritTile400s7;->EDGE:Lcom/badlogic/gdx/graphics/Color;\n\n"
        "    move-object v1, p1\n\n"
        f"    invoke-static/range {{v1 .. v6}}, {P}AdaptiveUi$Theme;->rect("
        f"{BATCH}IIIILcom/badlogic/gdx/graphics/Color;)V\n"
    )
    replacement = (
        "    move-object v1, p1\n\n"
        f"    invoke-static {{v1, v2, v3, v4}}, {CHROME}drawSpiritRule({BATCH}III)V\n"
    )
    return method(source, signature, lambda body: once(body, anchor, replacement))


def apply(tree, sources=None):
    root = tree / PACKAGE
    edit(root, "Menu_InGame_CivInfo", header_chrome)
    edit(root, "Menu_InGame_CivInfo_Stats", stats_chrome)
    edit(root, "FocusBadge", focus_badge)
    edit(root, "Menu_InGame_CivInfo_Stats_Actions", actions_chrome)
    if sources is not None:
        font(root, sources)


def apply_post_overlay(smali):
    root = smali / PACKAGE
    edit(root, "SpiritTile400s7", spirit_slot)
    edit(root, "CountrySpirits$View", spirit_rule)
