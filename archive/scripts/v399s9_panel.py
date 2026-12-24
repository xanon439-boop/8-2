"""Wire the v399s9 country panel renderer into the game and spirit overlays."""

import re
import struct
from pathlib import Path

from patch388 import P, method, once, public_in_package
from v399s6b_dip import edit, font
from v399s7_spirit import once as once_pattern, replace_body

SOURCES = tuple("src/v399s9-panel/" + name for name in (
    "CountryPanelAssets399s9.java",
    "CountryPanelInput399s9.java",
    "CountryPanelLayout399s9.java",
    "CountryPanelRenderer399s9.java",
    "CountryPanelText399s9.java",
    "CountryPanelChrome399s9.java",
    "CountryPanelLive399s9.java",
    "CountryPanelTabs399s9.java",
    "GameUiPolish399s9.java",
    "PartyPanel399s9.java",
    "IntelPanel399s9.java",
    "SpiritPanel399s9.java",
    "ModalGuard399s9.java",
)) + ("src/v399s3-trade/TradeDeskView400.java",)

PACKAGE = "age/of/civilizations2/jakowski/lukasz"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
MENU = P + "SliderMenu;"
MANAGER = P + "MenuManager;"
CHROME = P + "CountryPanelChrome399s9;->"
LIVE = P + "CountryPanelLive399s9;->"
TABS = P + "CountryPanelTabs399s9;->"
POLISH = P + "GameUiPolish399s9;->"
SPIRIT_PANEL = P + "SpiritPanel399s9;->"
MODAL_GUARD = P + "ModalGuard399s9;->"
PARTY_PANEL = P + "PartyPanel399s9;->"
INTEL_PANEL = P + "IntelPanel399s9;->"
LIST = "Ljava/util/ArrayList;"
DRAW = f"draw({BATCH}IIZ)V"
DRAW_REGISTERS = "{p0, p1, p2, p3, p4}"
BEGIN_CLIP = f"    invoke-virtual {DRAW_REGISTERS}, {MENU}->beginClip({BATCH}IIZ)V\n"
END_CLIP = f"    invoke-virtual {DRAW_REGISTERS}, {MENU}->endClip({BATCH}IIZ)V\n"
LEFT_EDGE = f"    sget p4, {P}AoCGame;->LEFT:I\n"
SMALI_INSTRUCTIONS = r"(?:(?!    :)[^\n]*\n)*?"
DRAW2 = f"    invoke-virtual/range {{v1 .. v8}}, {P}Image;->draw2({BATCH}IIIIZZ)V\n"
BADGE_ARGS = f"({P}MenuElement;{BATCH}III)V"
SLOT_ARGS = f"({BATCH}IIIIZ)V"
LETTER_ARGS = f"({BATCH}IIIIZ{P}CivBonus_GameData;II)V"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
INTEL_ARGS = f"({BATCH}Ljava/lang/String;IIII{COLOR}Z)V"
BUTTON_BG = f"drawButtonBG({BATCH}IIZ)V"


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


def great_power_badge(source):
    start = f"    sget v1, {P}Images;->dialog_title:I\n"
    end = (
        "    invoke-virtual {v1, v10}, "
        "Lcom/badlogic/gdx/graphics/g2d/BitmapFont$BitmapFontData;->setScale(F)V\n\n"
    )
    # Preserve both branch labels. Their offsets vary across disassemblies.
    pattern = (r"(    :cond_[0-9a-f]+\n)" + re.escape(start)
               + r"(?:(?!    :)[^\n]*\n)*?" + re.escape(end)
               + r"(?=    :cond_[0-9a-f]+\n)")
    call = (
        "    move-object v1, p0\n\n"
        "    move-object v2, p1\n\n"
        "    move v3, v12\n\n"
        "    move/from16 v4, p3\n\n"
        f"    iget-object v5, v0, {P}Menu_InGame_CivInfo;->sGreatPower:Ljava/lang/String;\n\n"
        f"    invoke-static/range {{v1 .. v5}}, {CHROME}drawGreatPowerBadge("
        f"{MENU}{BATCH}IILjava/lang/String;)V\n\n"
    )

    def change(body):
        once_pattern(body, pattern, "Great Power drawing block")
        return re.sub(pattern, lambda match: match[1] + call, body, count=1)

    return method(source, DRAW, change)


def actions_chrome(source):
    return menu_chrome(source, "new_game_top_edge_line", "v2", BEGIN_CLIP,
                       "drawActionsChrome", "p0, p1, p2, p3")


def slider_menu_scroll_helper(source):
    return source.rstrip() + "\n\n" + replace_body(".method final setMenuPosYNow399s9(I)V", 5, [
        f"invoke-virtual {{p0}}, {MENU}->getPosY()I",
        "move-result v0",
        f"iget v1, p0, {MENU}->iMaxSliderPositionY:I",
        f"invoke-virtual {{p0}}, {MENU}->getHeight()I",
        "move-result v2",
        "sub-int/2addr v1, v2",
        "const/4 v2, 0x0",
        "invoke-static {v2, v1}, Ljava/lang/Math;->max(II)I",
        "move-result v1",
        "sub-int v1, v0, v1",
        "invoke-static {v0, p1}, Ljava/lang/Math;->min(II)I",
        "move-result v2",
        "invoke-static {v1, v2}, Ljava/lang/Math;->max(II)I",
        "move-result v2",
        f"iput v2, p0, {MENU}->iNewMenuPositionY:I",
        f"iput v2, p0, {MENU}->iMenuPosY:I",
        f"invoke-virtual {{p0}}, {MENU}->updateMenuElements_IsInView()V",
        "return-void",
    ]) + "\n"


def adaptive_ui_civinfo_isolation(source):
    old = (
        '    const-string v3, "Menu_InGame_CivInfo"\n\n'
        "    invoke-virtual {v2, v3}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z\n"
    )
    shift = f"    invoke-static {{v2}}, {TABS}shouldAdaptiveShift(Ljava/lang/String;)Z\n"
    target_y = (
        "    invoke-virtual {v1}, Ljava/lang/Object;->getClass()Ljava/lang/Class;\n\n"
        "    move-result-object v3\n\n"
        "    invoke-virtual {v3}, Ljava/lang/Class;->getSimpleName()Ljava/lang/String;\n\n"
        "    move-result-object v3\n\n"
        f"    invoke-static {{v2, v10, v3}}, {TABS}adaptiveTargetY(IILjava/lang/String;)I\n\n"
        "    move-result v2\n"
    )
    exit_anchor = "    if-nez v1, :cond_10e\n\n    .line 59\n    .line 60\n"
    ret = "    return-void\n"
    sync = (
        f"    sget-object v1, {P}CFG;->menuManager:{MANAGER}\n\n"
        f"    invoke-static {{v1}}, {TABS}syncLowerPanel({MANAGER})V\n\n"
    )

    def change(body):
        body = once(body, old, shift)
        body = once(body, "    add-int/2addr v2, v10\n", target_y)
        return once(body, exit_anchor + ret, exit_anchor + sync + ret)

    return method(source, f"drawTop({MENU}{BATCH}II)V", change)


def tab_hover_hook(source, slot):
    return method(source, "buildElementHover()V", lambda body: replace_body(body, 2, [
        f"const/4 v0, {slot:#x}",
        f"invoke-static {{p0, v0}}, {TABS}buildTabHover({P}MenuElement;I)V",
        "return-void",
    ]))


def tab_bar_hooks(source):
    # The AoCGame.LEFT read follows the second add, and v0-v2 are reloaded.
    add = f"    invoke-virtual {{v6, v0}}, {LIST}->add(Ljava/lang/Object;)Z\n\n"
    following = f"    sget v2, {P}AoCGame;->LEFT:I\n"
    init_tabs = (
        f"    invoke-static {{}}, {P}FocusBadge;->panelWidth()I\n\n"
        "    move-result v0\n\n"
        f"    sget v1, {P}CFG;->PADDING:I\n\n"
        "    mul-int/lit8 v1, v1, 0x3\n\n"
        f"    sget v2, {P}CFG;->TEXT_HEIGHT:I\n\n"
        "    add-int/2addr v1, v2\n\n"
        f"    invoke-static {{v6, v0, v1}}, {TABS}initTabElements({LIST}II)V\n\n"
    )
    source = method(source, "<init>()V",
                    lambda body: once(body, add + following, add + init_tabs + following))
    source = method(source, "actionElement(I)V", lambda body: replace_body(body, 2, [
        f"invoke-static {{p1}}, {TABS}onTabClick(I)V",
        "return-void",
    ]))
    old = f"    invoke-virtual {DRAW_REGISTERS}, {MENU}->drawMenu({BATCH}IIZ)V\n"
    new = f"    invoke-static {DRAW_REGISTERS}, {TABS}drawTabBar({MENU}{BATCH}IIZ)V\n"
    slide_exit = "    :goto_46\n"
    top_edge = f"    sget v0, {P}Images;->new_game_top_edge_line:I\n"
    title_box = f"    invoke-static {{p1, v0, v1, v2, v3}}, {P}CFG;->drawRect_InfoBox_Left_Title({BATCH}IIII)V\n\n"
    top = re.escape(slide_exit + top_edge) + SMALI_INSTRUCTIONS + re.escape(title_box + BEGIN_CLIP)
    ret = "    return-void\n.end method"
    left = (
        re.escape(END_CLIP + "\n" + LEFT_EDGE + "\n    if-eqz p4, :cond_ce\n")
        + SMALI_INSTRUCTIONS + re.escape("    :cond_ce\n" + ret)
    )

    def change(body):
        once_pattern(body, top, "tab bar legacy top draws")
        body = re.sub(top, lambda _: slide_exit + BEGIN_CLIP, body, count=1)
        once_pattern(body, left, "tab bar legacy left stroke")
        body = re.sub(left, lambda _: END_CLIP + "\n" + ret, body, count=1)
        return once(body, old, new)

    return method(source, DRAW, change)


def diplomacy_action_close(source):
    if re.search(r"^\.method (?:[^\n]+ )?actionClose\(\)V$", source, re.M):
        return source
    return source.rstrip() + "\n\n" + replace_body(".method protected actionClose()V", 2, [
        "const/4 v0, 0x0",
        f"invoke-super {{p0, v0}}, {MENU}->setVisible(Z)V",
        "return-void",
    ]) + "\n"


def hide_redundant_title(source, owner):
    signature = f"<init>({P}{owner};Ljava/lang/String;IZZ)V"
    anchor = (
        f"    invoke-direct {{p0, p2, p3, p4, p5}}, {P}SliderMenuTitle;->"
        "<init>(Ljava/lang/String;IZZ)V\n"
    )
    source = method(source, signature, lambda body: once(body, anchor, "    const/4 p3, 0x0\n\n" + anchor))
    return method(source, f"draw{SLOT_ARGS}", lambda body: replace_body(body, 7, ["return-void"]))


def opinion_row_style(source):
    return method(source, BUTTON_BG, lambda body: replace_body(body, 5, [
        f"invoke-static {{p0, p1, p2, p3, p4}}, {POLISH}drawOpinionRowBG({P}MenuElement;{BATCH}IIZ)V",
        "return-void",
    ]))


def civ_info_tabs_sync(source):
    exit_anchor = "    return-void\n.end method"
    manager = P + "MenuManager;"
    sync = f"    invoke-static {{p0}}, {TABS}syncLowerPanel({manager})V\n\n"
    for signature in (
        "setVisible_InGame_CivInfo(Z)V",
        "setVisible_InGame_CivInfo_Decisions(Z)V",
        "rebuildInGame_Civ_Info_Diplomacy()V",
        "rebuildInGame_Civ_Info_Decisions()V",
        "rebuildInGame_Civ_Info_Actions()V",
        "rebuildInGame_Civ_Info_Opinions()V",
    ):
        source = method(source, signature, lambda body: once(body, exit_anchor, sync + exit_anchor))

    # Both branches overwrite p1 and store the inverse of the original argument.
    toggle = (
        f"    iget-boolean v0, p0, {manager}->INGAME_CIV_INFO_ACTIONS_VISIBLE:Z\n\n"
        "    xor-int/lit8 v0, v0, 0x1\n\n"
        f"    invoke-static {{p0, v0}}, {TABS}onLegacyOpinionsToggle({manager}Z)V\n\n"
    )
    rebuild = f"    invoke-virtual {{p0}}, {manager}->rebuildInGame_Civ_Info_Opinions()V\n"
    return method(source, "setVisible_InGame_CivInfo_Stats_Opinions(Z)V",
                  lambda body: once(body, rebuild, toggle + rebuild))


def dept314_alert_labels(source):
    def change(body):
        body = once(body, r'"\u53ef\u4efb\u547d\u987e\u95ee"', r'"\u4efb\u547d\u987e\u95ee"')
        return once(body, r'"\u53ef\u6267\u884c\u51b3\u8bae"', r'"\u53ef\u9009\u51b3\u8bae"')

    return method(source, "alerts(Ljava/util/List;)V", change)


def politics_card(source):
    registers = "v0, v9, v13, v10, v11"
    virtual = f"    invoke-virtual {{{registers}}}, {MENU}->"
    begin = virtual + f"beginClip({BATCH}IIZ)V\n\n"
    end = virtual + f"endClip({BATCH}IIZ)V\n"
    old_chart = (
        f"    invoke-static {{v0, v9, v13, v10}}, {P}PartyChart;->draw({MENU}{BATCH}II)V\n\n"
    )
    old_tail = old_chart + virtual + f"drawMenu({BATCH}IIZ)V\n\n"
    pattern = (re.escape(begin) + r"(?:(?![^\n]*->(?:beginClip|endClip)\()[^\n]*\n)*?"
               + re.escape(old_tail + end))
    call = f"    invoke-static {{{registers}}}, {LIVE}drawPoliticsCard({MENU}{BATCH}IIZ)V\n\n"

    def change(body):
        once_pattern(body, pattern, "drawPoliticsCard")
        return once(body, re.search(pattern, body).group(), begin + call + end)

    return method(source, DRAW, change)


def deputy_position(source):
    for signature in ("getPosX()I", "getPosY()I"):
        source = method(source, signature, lambda body, signature=signature: replace_body(body, 2, [
            f"invoke-super {{p0}}, {P}Button_Rank;->{signature}",
            "move-result v0",
            "return v0",
        ]))
    return source


def politics_height(source):
    below = f"    invoke-static {{v5}}, {P}CountrySpirits;->belowStrip(I)I\n"
    height = f"    invoke-static {{v5}}, {LIVE}politicsHeight(I)I\n\n    move-result v5\n\n"
    return method(source, "<init>()V", lambda body: once(body, below, height + below))


def diplomacy_layout(source):
    rows = f"    invoke-static {{v0, v6, v4, v5}}, {P}DiplomaticIntel;->rows({MENU}{LIST}II)V\n\n"
    below = f"    invoke-static {{v3}}, {P}CountrySpirits;->belowStrip(I)I\n"
    fit = (
        f"    invoke-static {{v6, v5}}, {LIVE}fitDiplomacyHeight({LIST}I)I\n\n"
        "    move-result v5\n\n"
    )
    source = method(source, "<init>()V", lambda body: once(body, rows + below, rows + fit + below))
    exit_anchor = "    return-void\n.end method"
    sync = f"    invoke-static {{p0}}, {LIVE}syncDiplomacyTitle({MENU})V\n\n"
    return method(source, "updateLanguage()V", lambda body: once(body, exit_anchor, sync + exit_anchor))


def decisions_layout(source):
    height = f"    invoke-static {{v5}}, {P}CountrySpirits;->listHeight(I)I\n\n    move-result v5\n\n"
    init = f"    invoke-virtual/range {{v0 .. v8}}, {MENU}->initMenu({P}SliderMenuTitle;IIIILjava/util/List;ZZ)V\n"
    layout = f"    invoke-static {{v6, v4}}, {LIVE}layoutDecisions({LIST}I)V\n\n"
    pad = f"\n    invoke-static {{v0}}, {LIVE}padDecisionsMenu({MENU})V\n"
    source = method(source, "<init>()V", lambda body: once(body, height + init, height + layout + init + pad))
    old = f"    invoke-virtual {DRAW_REGISTERS}, {MENU}->drawMenu({BATCH}IIZ)V\n"
    new = f"    invoke-static {DRAW_REGISTERS}, {LIVE}drawDecisionsGrid({MENU}{BATCH}IIZ)V\n"
    slide_exit = "    :goto_46\n"
    top_edge = f"    sget v0, {P}Images;->new_game_top_edge_line:I\n"
    top = re.escape(slide_exit + top_edge) + SMALI_INSTRUCTIONS + re.escape(DRAW2 + "\n" + BEGIN_CLIP)
    chrome = f"    invoke-static {{p0, p1, p2, p3}}, {CHROME}drawActionsChrome({MENU}{BATCH}II)V\n\n"
    white = f"    invoke-virtual {{p1, v0}}, {BATCH}->setColor({COLOR})V\n\n"
    ret = "    return-void\n.end method"
    bottom = SMALI_INSTRUCTIONS.join(map(re.escape, (
        END_CLIP + f"\n    sget-object p4, {P}CFG;->COLOR_CREATE_NEW_GAME_BOX_PLAYERS:{COLOR}\n",
        f"    sget p4, {P}Images;->line_32_off1:I\n",
        "    const/high16 v1, 0x3f000000    # 0.5f\n",
        white + LEFT_EDGE,
    )))
    bottom += (
        r"\n    if-eqz p4, (:cond_[0-9a-f]+)\n"
        + SMALI_INSTRUCTIONS + r"    \1\n" + re.escape(ret)
    )

    def change(body):
        once_pattern(body, top, "decisions legacy top draw")
        body = re.sub(top, lambda _: slide_exit + chrome + BEGIN_CLIP, body, count=1)
        once_pattern(body, bottom, "decisions legacy bottom draws")
        body = re.sub(bottom, lambda _: END_CLIP + "\n" + white + ret, body, count=1)
        return once(body, old, new)

    return method(source, DRAW, change)


def focus_badge(source):
    def change(body):
        anchor = f"    invoke-static/range {{p4 .. p4}}, {P}FocusTrees;->state(I){P}FocusTrees$CountryState;\n"
        once_pattern(body, re.escape(anchor), "FocusBadge.draw")
        return replace_body(body, 5, [
            f"invoke-static {{p0, p1, p2, p3, p4}}, {CHROME}drawFocusBadge{BADGE_ARGS}",
            "return-void",
        ])

    source = method(source, "draw" + BADGE_ARGS, change)
    title = "(I)Ljava/lang/String;"

    def change_title(body):
        anchor = f"    invoke-static {{p0}}, {P}FocusTrees;->state(I){P}FocusTrees$CountryState;\n"
        once_pattern(body, re.escape(anchor), "FocusBadge.fullTitle")
        return replace_body(body, 2, [
            f"invoke-static {{p0}}, {CHROME}focusHoverTitle{title}",
            "move-result-object v0",
            "return-object v0",
        ])

    return method(source, "fullTitle" + title, change_title)


def party_chart_focus_tap(source):
    gate = (
        f"    invoke-static {{}}, {P}FrontRoster;->country()I\n\n"
        "    move-result p0\n\n"
        "    if-ne v0, p0, :cond_4a\n\n"
        f"    invoke-static {{}}, {P}FocusTrees;->open()V\n"
    )
    call = f"    invoke-static {{v0}}, {LIVE}openFocusTree(I)V\n"
    return method(source, f"tap({MENU}I)Z", lambda body: once(body, gate, call))


def focus_panel_fog(source):
    def change(body):
        for registers, original, replacement, signature in (
            ("v0", "state", "panelFocusState", f"(I){P}FocusTrees$CountryState;"),
            ("v4, v5", "canStart", "panelCanStart", f"(I{P}FocusTrees$Node;)Z"),
            ("v7, v9", "isCompleted", "panelIsCompleted", "(ILjava/lang/String;)Z"),
            ("v12, v5", "isExcluded", "panelIsExcluded", f"(I{P}FocusTrees$Node;)Z"),
        ):
            invoke = f"    invoke-static {{{registers}}}, "
            body = once(body, f"{invoke}{P}FocusTrees;->{original}{signature}\n",
                        f"{invoke}{LIVE}{replacement}{signature}\n")
        label = "    :goto_3e8\n"
        # v4 is unused here until move v4, v7, before the button constructor.
        call = (
            f"    iget v4, v1, {P}FocusTrees$Panel;->cid:I\n\n"
            f"    invoke-static {{v4, v2}}, {LIVE}panelActionLabel(ILjava/lang/String;)Ljava/lang/String;\n\n"
            "    move-result-object v2\n\n"
        )
        tail = "    nop\n\n    .line 825\n    nop\n\n    .line 826\n    move-object v14, v0\n"
        return once(body, label + tail, label + call + tail)

    return method(source, "rebuild()V", change)


def focus_panel_start_guard(source):
    cid = f"    iget v0, v0, {P}FocusTrees$Panel;->cid:I\n\n"
    selected = (
        f"    iget-object v1, p0, {P}FocusTrees$Panel$9;->val$selFinal:{P}FocusTrees$Node;\n\n"
        f"    iget-object v1, v1, {P}FocusTrees$Node;->id:Ljava/lang/String;\n\n"
        f"    invoke-static {{v0, v1}}, {P}FocusTrees;->start(ILjava/lang/String;)Z\n"
    )
    guard = (
        f"    invoke-static {{v0}}, {LIVE}allowFocusStart(I)Z\n\n"
        "    move-result v1\n\n"
        "    if-eqz v1, :cond_20\n\n"
    )
    return method(source, "run()V", lambda body: once(body, cid + selected, cid + guard + selected))


def focus398f_fog(source):
    label = "    :goto_292\n"
    cache = f"    sget-object v1, {P}Focus398f;->models:Ljava/util/WeakHashMap;\n"
    mask = f"    invoke-static {{p0, v0}}, {LIVE}maskForeignFocusModel({P}FocusTrees$Panel;{P}Focus398f$Model;)V\n\n"
    eligibility = f"    invoke-static {{v7, v2}}, {P}FocusTrees;->canStart(I{P}FocusTrees$Node;)Z\n"
    safe_eligibility = f"    invoke-static {{v7, v2}}, {LIVE}panelCanStart(I{P}FocusTrees$Node;)Z\n"

    def change(body):
        body = once(body, eligibility, safe_eligibility)
        return once(body, label + cache, label + mask + cache)

    source = method(source, f"prepare({P}FocusTrees$Panel;)V", change)
    excluded = f"    invoke-static {{v0, v2}}, {P}FocusTrees;->isExcluded(I{P}FocusTrees$Node;)Z\n"
    safe_excluded = f"    invoke-static {{v0, v2}}, {LIVE}panelIsExcluded(I{P}FocusTrees$Node;)Z\n"
    signature = f"reason({P}FocusTrees$Panel;{P}Focus398f$Model;{P}Focus398f$Item;)Ljava/lang/String;"
    return method(source, signature, lambda body: once(body, excluded, safe_excluded))


def minimap_clearance(source):
    set_pos = f"    invoke-super {{p0, p1}}, {MENU}->setPosY(I)V\n"
    clamp_pos = f"    invoke-static {{p0, p1}}, {LIVE}clampPosYAboveMinimap({MENU}I)I\n\n    move-result p1\n\n"
    update = f"    invoke-virtual {{p0}}, {MENU}->updateMenuElements_IsInView()V\n"
    clamp = f"    invoke-static {{p0}}, {LIVE}clampAboveMinimap({MENU})V\n\n"

    def change(body):
        body = once(body, set_pos, clamp_pos + set_pos)
        return once(body, update, clamp + update)

    return method(source, "setPosY(I)V", change)


def spirit_slot(source):
    def change(body):
        anchor = f"    invoke-static {{}}, {P}SpiritLayout400s7;->border()I\n"
        once_pattern(body, re.escape(anchor), "SpiritTile400s7.bg")
        return replace_body(body, 6, [
            f"invoke-static/range {{p0 .. p5}}, {CHROME}drawSpiritSlotBg{SLOT_ARGS}",
            "return-void",
        ])

    source = method(source, "bg" + SLOT_ARGS, change)
    return method(source, "letterTile" + LETTER_ARGS, lambda body: replace_body(body, 9, [
        f"invoke-static/range {{p0 .. p8}}, {CHROME}drawSpiritLetterTile{LETTER_ARGS}",
        "return-void",
    ]))


def intel_label(source):
    return method(source, "drawLabel" + INTEL_ARGS, lambda body: replace_body(body, 8, [
        f"invoke-static/range {{p0 .. p7}}, {CHROME}drawIntelLabel{INTEL_ARGS}",
        "return-void",
    ]))


def intel_value(source):
    setup = (
        f"    sget-object v32, {P}DiplomaticIntel$IntelCard;->VALUE:{COLOR}\n\n"
        "    const/16 v33, 0x1\n\n"
        "    move-object/from16 v26, p1\n\n"
        "    move/from16 v31, v4\n\n"
        "    invoke-static/range {v26 .. v33}, "
    )
    old = setup + f"{P}UiLayout;->text{INTEL_ARGS}\n"
    new = setup + f"{CHROME}drawIntelValue{INTEL_ARGS}\n"
    footer = (
        f"    sget-object v19, {P}DiplomaticIntel$IntelCard;->LABEL:{COLOR}\n\n"
        "    const/16 v20, 0x1\n\n"
        "    move-object/from16 v13, p1\n\n"
        "    invoke-static/range {v13 .. v20}, "
    )

    def change(body):
        body = once(body, old, new)
        return once(body, footer + f"{P}UiLayout;->text{INTEL_ARGS}\n",
                    footer + f"{CHROME}drawIntelFooter{INTEL_ARGS}\n")

    return method(source, f"drawText({BATCH}IIZ)V", change)


def spirit_strip_layout(source):
    source = method(source, "nominalWidth()I", lambda body: replace_body(body, 2, [
        f"invoke-static {{}}, {P}FocusBadge;->panelWidth()I",
        "move-result v0",
        f"invoke-static {{}}, {P}SpiritLayout400s7;->inset()I",
        "move-result v1",
        "mul-int/lit8 v1, v1, 0x2",
        "sub-int/2addr v0, v1",
        "return v0",
    ]))
    source = method(source, "maxRows()I", lambda body: replace_body(body, 1, [
        "const/4 v0, 0x1",
        "return v0",
    ]))
    return method(source, "box(II)I", lambda body: once(
        body, f"    sget p1, {P}CFG;->TEXT_HEIGHT:I\n\n    add-int/2addr p0, p1\n\n", "",
    ))


def diplo_tab_bg(source, opinions_selected):
    manager = f"sget-object v0, {P}CFG;->menuManager:{P}MenuManager;"
    visible = f"invoke-virtual {{v0}}, {P}MenuManager;->getVisible_InGame_CivInfo_Stats_Opinions()Z"

    def change(body):
        once_pattern(body, re.escape(f"    {manager}\n\n    {visible}\n"), BUTTON_BG)
        # Copy the five incoming arguments into a contiguous range with selected.
        lines = [
            manager,
            "const/4 v5, 0x0",
            "if-eqz v0, :selection_ready",
            visible,
            "move-result v5",
        ]
        if not opinions_selected:
            lines.append("xor-int/lit8 v5, v5, 0x1")
        lines.extend([
            ":selection_ready",
            "move-object v0, p0",
            "move-object v1, p1",
            "move v2, p2",
            "move v3, p3",
            "move v4, p4",
            f"invoke-static/range {{v0 .. v5}}, {POLISH}drawDiploTabBG({P}MenuElement;{BATCH}IIZZ)V",
            "return-void",
        ])
        return replace_body(body, 11, lines)

    return method(source, BUTTON_BG, change)


def action_button_style(source):
    source = method(source, BUTTON_BG, lambda body: replace_body(body, 5, [
        f"invoke-static {{p0, p1, p2, p3, p4}}, {POLISH}drawActionRowBG({P}MenuElement;{BATCH}IIZ)V",
        "return-void",
    ]))
    return method(source, f"getColor(Z){COLOR}", lambda body: replace_body(body, 4, [
        f"invoke-virtual {{p0}}, {P}MenuElement;->getClickable()Z",
        "move-result v0",
        f"invoke-virtual {{p0}}, {P}MenuElement;->getIsHovered()Z",
        "move-result v1",
        f"invoke-static {{p1, v0, v1}}, {POLISH}actionTextColor(ZZZ){COLOR}",
        "move-result-object v0",
        "return-object v0",
    ]))


def province_resources_bar(source):
    source = public_in_package(source, ("update",))
    source = method(source, f"draw({MENU}{BATCH}III)V", lambda body: replace_body(body, 5, [
        f"invoke-static {DRAW_REGISTERS}, {POLISH}drawProvinceResourcesBar({MENU}{BATCH}III)V",
        "return-void",
    ]))
    height = (
        f"    invoke-virtual {{p0}}, {MENU}->getHeight()I\n\n"
        "    move-result v4\n\n"
    )
    old = (
        "    mul-int/lit8 v6, v1, 0x2\n\n"
        "    sub-int/2addr v4, v6\n\n"
        f"    sget v6, {P}CFG;->TEXT_HEIGHT:I\n\n"
        "    mul-int/lit8 v6, v6, 0x2\n\n"
        "    add-int/2addr v6, v1\n\n"
        "    const/16 v7, 0x1c\n\n"
        "    invoke-static {v7, v6}, Ljava/lang/Math;->max(II)I\n\n"
        "    move-result v6\n\n"
        "    invoke-static {v4, v6}, Ljava/lang/Math;->min(II)I\n\n"
        "    move-result v4\n"
    )
    new = (
        f"    invoke-static {{v4, v1}}, {POLISH}provinceResourcesBoxHeight(II)I\n\n"
        "    move-result v4\n"
    )
    return method(source, f"layout({MENU})V", lambda body: once(body, height + old, height + new))


def alert_strip_width(source, *, legacy):
    old = f"    invoke-virtual {{p0}}, {MENU}->getWidth()I\n"
    new = f"    invoke-static {{p0}}, {POLISH}alertStripUsableWidth({MENU})I\n"
    if legacy:
        following = f"\n    move-result v5\n\n    iget v2, v2, {P}Alert352;->start:I\n"
        return once(source, old + following, new + following)
    return method(source, f"place({MENU}III)I", lambda body: once(body, old, new))


def campaign_bounds(source):
    bounds = P + "CampaignWindow$Bounds;->"
    branch = "    :cond_79\n"
    store = f"    iput p1, p0, {bounds}bodyTop:I\n"
    clamp = (
        f"    iget p2, p0, {bounds}headerHeight:I\n\n"
        f"    iget p3, p0, {bounds}tabHeight:I\n\n"
        f"    iget p4, p0, {bounds}bodyHeight:I\n\n"
        f"    iget p5, p0, {bounds}footerHeight:I\n\n"
        f"    sget p6, {P}CFG;->PADDING:I\n\n"
        f"    invoke-static/range {{p1 .. p6}}, {POLISH}clampModalBodyTop(IIIIII)I\n\n"
        "    move-result p1\n\n"
    )
    clamp_height = (
        "\n    move p2, p4\n\n"
        "    move p3, p5\n\n"
        "    move p4, p6\n\n"
        f"    invoke-static/range {{p1 .. p4}}, {POLISH}clampModalBodyHeight(IIII)I\n\n"
        "    move-result p4\n\n"
        f"    iput p4, p0, {bounds}bodyHeight:I\n"
    )
    return method(source, "<init>(IIIIIIII)V",
                  lambda body: once(body, branch + store, branch + clamp + store + clamp_height))


def compact_policy_back_row(source):
    def change(body):
        for register, following in (
            ("v5", '    const-string v1, "\\u8fd4\\u56de"\n'),
            ("p2", f"    iget v0, p0, {P}PolicyCards$Page;->pad:I\n"),
        ):
            old = f"    iget {register}, p0, {P}PolicyCards$Page;->rh:I\n\n"
            new = (
                f"    invoke-static {{}}, {POLISH}compactBackRowHeight()I\n\n"
                f"    move-result {register}\n\n"
            )
            body = once(body, old + following, new + following)
        return body

    return method(source, f"<init>({MENU}Ljava/lang/Runnable;)V", change)


def spirit_panel_hooks(source):
    source = method(source, "showNationalSpirits(I)V", lambda body: replace_body(body, 3, [
        "const/4 v0, 0x0",
        f"invoke-static {{p1, v0}}, {SPIRIT_PANEL}open(II)V",
        "return-void",
    ]))
    return method(source, "showNationalSpiritDetail(I)V", lambda body: replace_body(body, 2, [
        f"invoke-static {{p1}}, {SPIRIT_PANEL}openDetail(I)V",
        "return-void",
    ]))


def modal_guard_hooks(source, owner):
    close = f"    invoke-static {{}}, {MODAL_GUARD}closeAll()V\n\n"
    line_directives = r"(?:\n|    \.line \d+\n)*"

    def insert(body, before, following, hook):
        pattern = re.escape(before) + line_directives + re.escape(following)
        once_pattern(body, pattern, following.strip())
        anchor = re.search(pattern, body).group()
        offset = len(anchor) - len(following)
        return once(body, anchor, anchor[:offset] + hook + anchor[offset:])

    def entry(body, following, hook):
        pattern = r"(?m)^    \.registers (\d+)\n" + line_directives
        if following:
            pattern += re.escape(following)
        once_pattern(body, pattern, "modal guard method entry")
        anchor = re.search(pattern, body).group()
        offset = len(anchor) - len(following)
        return once(body, anchor, anchor[:offset] + hook + anchor[offset:])

    if owner == "MenuManager":
        def back(body):
            # p0 is v6, and v0 is dead at the original :cond_33 target.
            once_pattern(body, r"(?m)^    \.registers 7$", "MenuManager.onBackPressed registers")
            return insert(body, "    :cond_33\n", f"    iget-object v2, p0, {MANAGER}->orderOfMenu:", (
                f"    invoke-static {{p0}}, {MODAL_GUARD}handleBack({MANAGER})Z\n\n"
                "    move-result v0\n\n"
                "    if-eqz v0, :cond_399s9_back\n\n"
                "    return-void\n\n"
                "    :cond_399s9_back\n"
            ))

        source = method(source, "onBackPressed()V", back)
        reset = f"    invoke-virtual {{p0}}, {MANAGER}->resetHoverActive()V\n"
        for name in ("setViewID", "setViewIDWithoutAnimation"):
            source = method(source, f"{name}({P}Menu;)V",
                            lambda body: once(body, reset, reset + "\n" + close))
        return method(source, "setVisible_InGame_CivInfo(Z)V", lambda body: entry(
            body, f"    iget-object v0, p0, {MANAGER}->menus:",
            "    if-nez p1, :cond_399s9_civvis\n\n" + close + "    :cond_399s9_civvis\n",
        ))

    if owner == "Hoi4Hud":
        return method(source, "panelBlocking()Z", lambda body: insert(
            body, "    :cond_6\n", f"    sget-object v2, {P}DivisionUi;->PANELS:",
            f"    invoke-static {{v0}}, {MODAL_GUARD}isAnyOpen({MANAGER})Z\n\n"
            "    move-result v2\n\n"
            "    if-eqz v2, :cond_399s9_hudblk\n\n"
            "    return v1\n\n"
            "    :cond_399s9_hudblk\n",
        ))

    if owner == "HudInput399s":
        return method(source, f"captureResult(Z{MANAGER})Z", lambda body: entry(
            body, f"    invoke-static {{}}, {P}Touch399s6b;->passing()Z\n",
            f"    invoke-static {{p1}}, {MODAL_GUARD}isAnyOpen({MANAGER})Z\n\n"
            "    move-result v0\n\n"
            "    if-eqz v0, :cond_399s9_cap\n\n"
            "    const/4 v0, 0x1\n\n"
            "    return v0\n\n"
            "    :cond_399s9_cap\n",
        ))

    return method(source, f"show(Ljava/lang/String;Ljava/util/List;{P}OrderMenu$Pick;Ljava/lang/Runnable;)V",
                  lambda body: entry(body, "", close))


def spirit_view_action(source):
    return method(source, "actionElement(I)V", lambda body: replace_body(body, 4, [
        f"invoke-virtual {{p0}}, {MENU}->getVisible()Z",
        "move-result v0",
        "if-eqz v0, :done",
        "if-ltz p1, :done",
        f"invoke-virtual {{p0}}, {MENU}->getMenuElementsSize()I",
        "move-result v0",
        "if-ge p1, v0, :done",
        f"invoke-virtual {{p0, p1}}, {MENU}->getMenuElement(I){P}MenuElement;",
        "move-result-object v0",
        f"invoke-virtual {{v0}}, {P}MenuElement;->getIsInView()Z",
        "move-result v0",
        "if-eqz v0, :done",
        f"invoke-static {{}}, {P}CFG;->getActiveCivInfo()I",
        "move-result v0",
        f"invoke-static {{v0, p1}}, {SPIRIT_PANEL}open(II)V",
        ":done",
        "return-void",
    ]))


def province_bar_chrome(source):
    draw = f"    invoke-virtual/range {{v1 .. v6}}, {P}Image;->draw2({BATCH}IIII)V\n\n"
    following = "    if-ltz v10, :cond_a2\n"
    chrome = (
        "    move-object v1, v0\n\n"
        "    move-object v2, v9\n\n"
        "    move/from16 v3, p2\n\n"
        "    move/from16 v4, p3\n\n"
        "    move/from16 v5, v16\n\n"
        f"    invoke-static/range {{v1 .. v5}}, {POLISH}drawProvinceBarChrome({MENU}{BATCH}III)V\n\n"
    )
    return method(source, DRAW, lambda body: once(body, draw + following, draw + chrome + following))


def replace_legacy_plate(source, edge, draw, following, chrome):
    color = (
        f"    sget-object v0, {COLOR}->WHITE:{COLOR}\n\n"
        f"    invoke-virtual {{p1, v0}}, {BATCH}->setColor({COLOR})V\n\n"
    )
    start = f"    sget v1, {P}Images;->{edge}:I\n"
    end = re.escape(draw + following)
    pattern = re.escape(color + start) + rf"(?:(?!{end})[^\n]*\n)*" + end

    def change(body):
        once_pattern(body, pattern, edge)
        return re.sub(pattern, lambda match: color + chrome + following, body, count=1)

    return method(source, DRAW, change)


def flag_action_chrome(source):
    draw = f"    invoke-virtual/range {{v2 .. v8}}, {P}Image;->draw2({BATCH}IIIIZ)V\n\n"
    following = f"    sget-object v1, {P}CFG;->game:{P}Game;\n"
    chrome = (
        "    move-object v1, p0\n\n"
        "    move-object v2, p1\n\n"
        "    move v3, p2\n\n"
        "    move v4, p3\n\n"
        "    const/4 v5, 0x0\n\n"
        f"    invoke-static/range {{v1 .. v5}}, {POLISH}drawLegacyHeaderChrome({MENU}{BATCH}III)V\n\n"
    )
    source = replace_legacy_plate(source, "new_game_top_edge_title", draw, following, chrome)
    if re.search(r"^\.method (?:[^\n]+ )?setPosY\(I\)V$", source, re.M):
        return minimap_clearance(source)
    return source.rstrip() + "\n\n" + replace_body(".method public setPosY(I)V", 2, [
        f"invoke-static {{p0, p1}}, {LIVE}clampPosYAboveMinimap({MENU}I)I",
        "move-result p1",
        f"invoke-super {{p0, p1}}, {MENU}->setPosY(I)V",
        f"invoke-static {{p0}}, {LIVE}clampAboveMinimap({MENU})V",
        f"invoke-virtual {{p0}}, {MENU}->updateMenuElements_IsInView()V",
        "return-void",
    ]) + "\n"


def war_details_chrome(source):
    draw = f"    invoke-virtual/range {{v2 .. v9}}, {P}Image;->draw2({BATCH}IIIIZZ)V\n\n"
    following = f"    new-instance v1, {COLOR}\n"
    chrome = (
        "    move-object v1, p0\n\n"
        "    move-object v2, p1\n\n"
        "    move v3, p2\n\n"
        "    move v4, p3\n\n"
        f"    invoke-static/range {{v1 .. v4}}, {POLISH}drawLegacyPanelChrome({MENU}{BATCH}II)V\n\n"
    )
    return replace_legacy_plate(source, "new_game_top_edge", draw, following, chrome)


def legacy_chrome_phase_two(root):
    gap = r"(?:\n|    \.line \d+\n)*"
    draw_args = re.escape(f"{P}Image;->draw2({BATCH}")
    any_draw = rf"    invoke-virtual/range \{{v\d+ \.\. v\d+\}}, {draw_args}I{{3,4}}Z{{0,2}}\)V\n"
    between_draws = rf"(?:(?!    :|    (?:goto|if-|return|packed-switch|sparse-switch|throw)|{any_draw})[^\n]*\n)*"

    def plate(register, edge, following, *, registers=None, count=2, before=""):
        start = (r"    sget v\d+" if register is None else f"    sget {register}")
        start += re.escape(f", {P}Images;->new_game_top_edge{edge}:I\n")
        draw = any_draw if registers is None else re.escape(
            f"    invoke-virtual/range {{{registers}}}, {P}Image;->draw2({BATCH}IIIIZZ)V\n"
        )
        return before + "(" + start + (between_draws + draw) * count + ")" + gap + f"(?={following})"

    def chrome(hook, first, arguments, move_suffix=""):
        moves = "".join(
            f"    move{kind}{move_suffix} v{register}, {argument}\n\n"
            for register, (kind, argument) in enumerate(zip(("-object", "-object", "", ""), arguments), first)
        )
        return moves + f"    invoke-static/range {{v{first} .. v{first + 3}}}, {POLISH}{hook}({MENU}{BATCH}II)V\n"

    panel_args = ("p0", "p1", "p2", "p3")
    normal = chrome("drawLegacyPanelChrome", 1, panel_args)
    tight = chrome("drawLegacyPanelChromeTight", 1, panel_args)
    tight_high = chrome("drawLegacyPanelChromeTight", 0, panel_args, "/from16")
    tight_high_v6 = tight_high + "\n    const/4 v6, 0x1\n"
    options = chrome("drawOptionsCardChrome", 1, ("v0", "v9", "v10", "v11"))
    new_color_v0 = re.escape(f"    new-instance v0, {COLOR}\n")
    new_color_v1 = re.escape(f"    new-instance v1, {COLOR}\n")
    super_draw = f"    invoke-super {DRAW_REGISTERS}, {MENU}->"
    budget_color = re.escape(f"    invoke-virtual {{v8, v12}}, {BATCH}->setColor({COLOR})V\n")
    budget = plate(None, "", new_color_v0, before=budget_color + gap)

    def change(body, registers, replacements):
        once_pattern(body, rf"(?m)^    \.registers {registers}$", "legacy chrome registers")
        for pattern, call, *expected in replacements:
            matches = list(re.finditer(pattern, body))
            count = expected[0] if expected else 1
            if len(matches) != count:
                raise ValueError(f"Expected {count} legacy chrome draw block(s), found {len(matches)}")
            offset = matches[0].start()
            anchor = body[offset:matches[-1].end()]
            replacement = anchor
            for match in reversed(matches):
                start, end = match.span(1)
                replacement = replacement[:start - offset] + call + replacement[end - offset:]
            body = body[:offset] + replacement + body[matches[-1].end():]
        return body

    for panel, registers, replacements in (
        ("Wars", 15, ((plate("v1", "", new_color_v1, registers="v2 .. v9",
                             before=re.escape(f"    invoke-virtual {{p1, v0}}, {BATCH}->setColor({COLOR})V\n") + gap),
                       normal),)),
        ("MapModes", 14, (
            (plate("v0", "", re.escape(super_draw + f"drawMenu({BATCH}IIZ)V\n")), tight),
            (plate("v0", "", re.escape(super_draw + DRAW), before=re.escape("    :cond_cb\n") + gap), tight),
        )),
        ("FlagAction_Bot", 15, (
            (plate("v0", "", r"(?:    goto(?:/16|/32)? :[^\n]+\n" + gap + r")?    :cond_88\n",
                   registers="v1 .. v8"), tight),
            (plate("v1", "_line", new_color_v1, registers="v2 .. v9", count=1,
                   before=re.escape("    :cond_88\n") + gap), tight),
        )),
        ("FlagAction_Stats", 18, ((plate("v0", "_line", new_color_v0, registers="v0 .. v7"), tight_high_v6),)),
        ("FlagAction_Budget", 23, ((budget, tight_high_v6, 2),)),
        ("Options", 22, ((plate("v1", "", re.escape("    move/from16 v1, p4\n"), registers="v1 .. v8",
                                before=re.escape("    :goto_175\n") + gap), options),)),
    ):
        edit(root, "Menu_InGame_" + panel, lambda text: method(
            text, DRAW, lambda body: change(body, registers, replacements),
        ))


def normalize_before(body, anchor, register, prefix=""):
    normalize = (
        f"    invoke-static {{{register}}}, {POLISH}normalizeGlyphs(Ljava/lang/String;)Ljava/lang/String;\n\n"
        f"    move-result-object {register}\n\n"
    )
    return once(body, prefix + anchor, prefix + normalize + anchor)


def ui_layout_hooks(source):
    source = method(source, "fit(Ljava/lang/String;IF)Ljava/lang/String;", lambda body: normalize_before(
        body, f"    invoke-static {{p0}}, {P}CFG;->frontTextWidth(Ljava/lang/String;)I\n",
        "p0", prefix="    :cond_5\n",
    ))
    source = method(source, f"label({BATCH}Ljava/lang/String;II{COLOR}F)V",
                    lambda body: normalize_before(
                        body, f"    sget-object v0, {P}CFG;->fontMain:Lcom/badlogic/gdx/graphics/g2d/BitmapFont;\n",
                        "p1",
                    ))
    return method(source, "text" + INTEL_ARGS, lambda body: replace_body(body, 8, [
        f"invoke-static/range {{p0 .. p7}}, {POLISH}drawBoundedText{INTEL_ARGS}",
        "return-void",
    ]))


def top_hud_button(source, extra):
    source = method(source, "getWidth()I", lambda body: replace_body(body, 3, [
        f"const/4 v0, {extra:#x}",
        f"invoke-static {{p0, v0}}, {POLISH}topHudButtonWidth({P}Text;I)I",
        "move-result v0",
        "return v0",
    ]))
    return method(source, f"draw({BATCH}IIZZ)V", lambda body: replace_body(body, 6, [
        f"invoke-static {DRAW_REGISTERS}, {POLISH}drawTopHudButton({P}Text;{BATCH}IIZ)V",
        "return-void",
    ]))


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


def spirit_header_hint(source):
    layout = f"{P}SpiritLayout400s7$Layout;"
    bonuses = f"{P}CountrySpirits$View;->bonuses:Ljava/util/List;"
    anchor = (
        "    new-instance v0, Ljava/lang/StringBuilder;\n\n"
        r'    const-string v1, "\u6c11\u65cf\u7cbe\u795e  "' "\n\n"
        "    invoke-direct {v0, v1}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V\n\n"
        f"    iget-object v1, p0, {bonuses}\n\n"
        "    invoke-interface {v1}, Ljava/util/List;->size()I\n\n"
        "    move-result v1\n\n"
        "    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;\n\n"
        "    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;\n\n"
        "    move-result-object v3\n"
    )
    replacement = (
        f"    iget-object v0, p0, {bonuses}\n\n"
        "    invoke-interface {v0}, Ljava/util/List;->size()I\n\n"
        "    move-result v0\n\n"
        f"    invoke-virtual {{p5}}, {layout}->scrollable()Z\n\n"
        "    move-result v1\n\n"
        f"    invoke-static {{v0, v1}}, {CHROME}spiritHeaderText(IZ)Ljava/lang/String;\n\n"
        "    move-result-object v3\n"
    )
    return method(source, f"drawHeader({BATCH}III{layout})V",
                  lambda body: once(body, anchor, replacement))


def spirits_anchor_tabbar(source):
    field = f"    iget v6, v5, {MANAGER}->INGAME_CIV_INFO_"
    return method(source, f"anchor({MENU}II)V",
                  lambda body: once(body, field + "DIPLOMACY:I\n", field + "DIPLO_ACTIONS:I\n"))


def skip_modern_spirit_empty_label(source):
    header = (
        f"    invoke-direct/range {{v1 .. v6}}, "
        f"{P}CountrySpirits$View;->drawHeader({BATCH}III{P}SpiritLayout400s7$Layout;)V\n"
    )
    block = re.escape(header) + SMALI_INSTRUCTIONS + r"(?=    :cond_bd\n)"

    def change(body):
        once_pattern(body, block, "CountrySpirits$View.draw modern empty branch")
        old = re.search(block, body).group()
        once_pattern(old, r"Ljava/util/List;->isEmpty\(\)Z", "CountrySpirits$View.draw empty check")
        once_pattern(old, r'"(?:\\u6682\\u65e0|暂无)"', "CountrySpirits$View.draw empty label")
        once_pattern(body, r"(?m)^    :goto_f7$", "CountrySpirits$View.draw modern exit")
        return once(body, old, header + "\n    goto :goto_f7\n\n")

    return method(source, DRAW, change)


def army_band_palette(source):
    constants = (
        ("v1, 0x3d4ccccd", "v1, 0x3e189375", "0.05f", "0.149f"),
        ("v2, 0x3f51eb85", "v2, 0x3f666666", "0.82f", "0.9f"),
        ("v5, 0x3dcccccd", "v5, 0x3db020c5", "0.1f", "0.086f"),
        ("v6, 0x3db851ec", "v6, 0x3df1a9fc", "0.09f", "0.118f"),
    )
    definitions = [
        rf"    const {old}(?:[ \t]+# {re.escape(old_float)})?\n"
        for old, _, old_float, _ in constants
    ]
    constructor = f"    invoke-direct {{v0, v5, v6, v1, v2}}, {COLOR}-><init>(FFFF)V\n"
    store = f"    sput-object v0, {P}Army379;->BAND:{COLOR}\n"
    block = r"(?m)^(?:(?:" + "|".join(definitions) + r")\n*){4}"
    block += re.escape(constructor) + r"\n*" + re.escape(store)

    def change(body):
        once_pattern(body, block, "Army379.<clinit> BAND")
        anchor = re.search(block, body).group()
        updated = anchor
        for definition, (_, new, _, new_float) in zip(definitions, constants):
            once_pattern(anchor, definition, f"Army379.<clinit> BAND {new}")
            line = re.search(definition, anchor).group()
            updated = once(updated, line, f"    const {new}    # {new_float}\n")
        return once(body, anchor, updated)

    return method(source, "<clinit>()V", change)


def hoi4_phase_three(root):
    edit(root, "Army379", army_band_palette)

    command = P + "Command376;->"
    run = f"    sput-object v0, {command}RUN:{COLOR}\n\n"
    hashmap = "    new-instance v0, Ljava/util/HashMap;\n"
    anchor_pattern = re.escape(run) + r"(?:    \.line 35\n)?" + re.escape(hashmap)
    color_set = f"    invoke-virtual {{v0, v1, v2, v3, v4}}, {COLOR}->set(FFFF){COLOR}\n\n"
    palette = (
        f"    sget-object v0, {command}TAB:{COLOR}\n\n"
        "    const v1, 0x3dd91687    # 0.106f\n\n"
        "    const v2, 0x3e10624e    # 0.141f\n\n"
        "    const v3, 0x3e3851ec    # 0.180f\n\n"
        "    const v4, 0x3f70a3d7    # 0.94f\n\n"
        + color_set
        + f"    sget-object v0, {command}SUB:{COLOR}\n\n"
        "    const v1, 0x3f3cac08    # 0.737f\n\n"
        "    const v2, 0x3f46a7f0    # 0.776f\n\n"
        "    const v3, 0x3f50e560    # 0.816f\n\n"
        "    const/high16 v4, 0x3f800000    # 1.0f\n\n"
        + color_set
    )

    def command_palette(body):
        once_pattern(body, anchor_pattern, "Command376.<clinit> RUN to HashMap")
        anchor = re.search(anchor_pattern, body).group()
        return once(body, anchor, run + palette + anchor[len(run):])

    edit(root, "Command376", lambda text: method(text, "constructor <clinit>()V", command_palette))

    register_line = r"(?m)^    \.registers (\d+)\n"

    def at_entry(body, minimum, hook, *, exact=False):
        once_pattern(body, register_line, "Phase 3 method registers")
        match = re.search(register_line, body)
        registers = int(match[1])
        if registers < minimum or (exact and registers != minimum):
            raise ValueError(f"Unexpected Phase 3 register count: {registers}")
        return once(body, match[0], match[0] + "\n" + hook)

    title = P + "SliderMenuTitle;"
    title_hook = (
        f"    invoke-static/range {{p0 .. p6}}, {POLISH}drawInGameTitleChrome({title}{BATCH}IIIIZ)Z\n\n"
        "    move-result v0\n\n"
        "    if-eqz v0, :cond_399s9_title\n\n"
        f"    invoke-virtual/range {{p0 .. p6}}, {title}->drawText2{SLOT_ARGS}\n\n"
        "    return-void\n\n"
        "    :cond_399s9_title\n"
    )
    edit(root, "SliderMenuTitle", lambda text: method(
        text, "draw" + SLOT_ARGS, lambda body: at_entry(body, 16, title_hook, exact=True),
    ))

    for family, hook in (
        ("Game", "drawGameButtonBG"),
        ("FlagActionSliderStyle", "drawFlagActionButtonBG"),
        ("Build_Destroy", "drawBuildRowBG"),
        ("Options_NS", "drawOptionsButtonBG"),
        ("View", "drawViewTabBG"),
        ("RTO2", "drawNextTurnButtonBG"),
    ):
        button_hook = (
            f"    invoke-static/range {{p0 .. p4}}, {POLISH}{hook}({P}MenuElement;{BATCH}IIZ)Z\n\n"
            "    move-result v0\n\n"
            "    if-eqz v0, :cond_399s9_btn\n\n"
            "    return-void\n\n"
            "    :cond_399s9_btn\n"
        )
        edit(root, "Button_" + family, lambda text, button_hook=button_hook: method(
            text, BUTTON_BG, lambda body: at_entry(body, 6, button_hook),
        ))

    sliders = ("Slider", "Slider_Recruit", "Slider_RecruitInstantly", "Slider_Regroup", "Slider_Disband")
    bar = f"    invoke-virtual/range {{v3 .. v8}}, {P}Image;->draw2({BATCH}IIII)V\n"
    bar_hook = f"\n    invoke-static/range {{p0 .. p3}}, {POLISH}drawSliderBarChrome({MENU}{BATCH}II)V\n"
    for slider in sliders:
        edit(root, "Menu_InGame_" + slider, lambda text: method(
            text, DRAW, lambda body: once(body, bar, bar + bar_hook),
        ))

    excluded = set(sliders) | {
        "FlagAction", "FlagAction_Bot", "FlagAction_Bot_Left", "FlagAction_Stats", "FlagAction_Budget",
        "MapModes", "Options", "ProvinceAction", "ProvinceInfo", "WarDetails", "Wars", "RTO2",
    }
    draw_method = re.compile(rf"(?m)^\.method (?:[^\n]+ )?{re.escape(DRAW)}$")
    menu_draw = rf"    invoke-\S+ [^\n]+, {re.escape(MENU)}->(?:draw|drawMenu|drawMenuElements)\("
    draw2 = rf"    invoke-virtual/range \{{[vp]\d+ \.\. [vp]\d+\}}, {re.escape(f'{P}Image;->draw2({BATCH}IIIIZZ)V')}\n"
    setup = rf"(?:(?!    :|    (?:goto|if-|return|packed-switch|sparse-switch|throw)|[^\n]*->draw2\(|{menu_draw})[^\n]*\n)*"
    edge = rf"    sget [vp]\d+, {re.escape(P)}Images;->new_game_top_edge"
    plates = re.compile(rf"(?m)^{edge}(?::I\n{setup}{draw2}{setup}{draw2}|_line:I\n(?:{setup}{draw2}){{1,2}})")
    overlay = f"\n    invoke-static/range {{p0 .. p3}}, {POLISH}drawLegacyPanelChrome({MENU}{BATCH}II)V\n"
    province_hook = f"\n    invoke-static/range {{p0 .. p3}}, {POLISH}drawProvinceActionBarChrome({MENU}{BATCH}II)V\n"
    lookup_setup = rf"(?:(?!    :|    (?:goto|if-|return|packed-switch|sparse-switch|throw)|[^\n]*->(?:draw2|getImage)\(|{menu_draw})[^\n]*\n)*"
    # Look ahead so overlapping lookups can each be checked against the receiver.
    action_background = re.compile(
        rf"(?m)^(?=    sget (?P<field>[vp]\d+), {re.escape(P)}Images;->bg_game_action:I\n"
        rf"(?P<before_lookup>{lookup_setup})"
        rf"    invoke-static(?:/range)? \{{(?P<arg>[vp]\d+)(?: \.\. (?P<arg_end>[vp]\d+))?\}}, "
        rf"{re.escape(P)}ImageManager;->getImage\(I\){re.escape(P)}Image;\n"
        rf"(?:[ \t]*(?:\.[^\n]*|#[^\n]*)?\n)*"
        rf"    move-result-object (?P<image>[vp]\d+)\n"
        rf"(?P<before_draw>{setup})"
        rf"    invoke-virtual/range \{{(?P<receiver>[vp]\d+) \.\. [vp]\d+\}}, "
        rf"(?P<draw_call>{re.escape(f'{P}Image;->draw2({BATCH}IIIIZZ)V')}\n))"
    )
    write_dest = re.compile(
        r"(?P<opcode>const\S*|move\S*|[sia]get\S*|new-instance|new-array|array-length|"
        r"check-cast|instance-of|cmp\S*|(?:neg|not|add|sub|rsub|mul|div|rem|and|or|xor|shl|shr|ushr)-\S+|"
        r"\w+-to-\w+) (?P<reg>[vp]\d+)(?=,|\s|$)"
    )
    wide_result = re.compile(r"(?:-wide|-long|-double)(?:/|$)")
    int_result = re.compile(
        r"(?:const(?:/4|/16|/high16)?|(?:neg|not|add|sub|rsub|mul|div|rem|and|or|xor|shl|shr|ushr)"
        r"-int(?:/2addr|/lit8|/lit16)?|rsub-int|(?:int|long|float|double)-to-(?:int|byte|char|short)|"
        r"cmp(?:-long|[lg]-(?:float|double))|array-length|instance-of|"
        r"[sia]get-(?:boolean|byte|char|short))"
    )

    def reachable(starts, edges, stop=()):
        queue = list(starts)
        seen = set(queue)
        for index in queue:
            if index in stop:
                continue
            for target in edges[index]:
                if target not in seen:
                    seen.add(target)
                    queue.append(target)
        return seen

    def patch_draw(body, *, province_action=False):
        registers = re.search(register_line, body)
        if registers is None or int(registers[1]) < 5:
            return body
        first_param = int(registers[1]) - 5

        def register_slot(reg):
            return int(reg[1:]) + (first_param if reg[0] == "p" else 0)

        def write(text):
            match = write_dest.match(text)
            if match is None:
                return range(0), ""
            opcode = match["opcode"]
            slot = register_slot(match["reg"])
            width = 2 if wide_result.search(opcode) and not opcode.startswith("cmp") else 1
            return range(slot, slot + width), opcode

        def clobbers_params(text):
            slots, opcode = write(text)
            for slot in slots:
                if first_param <= slot <= first_param + 1:
                    return True
                if first_param + 2 <= slot <= first_param + 3:
                    if int_result.fullmatch(opcode):
                        continue
                    if opcode in ("iget", "sget") and text.split("#", 1)[0].rstrip().endswith(":I"):
                        continue
                    return True
            return False

        instructions = []
        labels = {}
        label_offsets = {}
        for line in re.finditer(r"(?m)^    (?P<text>[^\s.\#][^\n]*)\n?", body):
            text = line["text"]
            if text.startswith(":"):
                label = text.split()[0]
                labels[label] = len(instructions)
                label_offsets[label] = line.start()
            else:
                instructions.append((line.start(), line.end(), text))

        successors = [[] for _ in instructions]
        predecessors = [[] for _ in instructions]
        terminals = set()
        fg_nodes = set()
        for index, (_, _, text) in enumerate(instructions):
            opcode = text.split()[0]
            if opcode in ("packed-switch", "sparse-switch"):
                return body
            if re.match(menu_draw, "    " + text):
                fg_nodes.add(index)
            if opcode.startswith("return") or opcode == "throw":
                terminals.add(index)
                continue
            if opcode.startswith(("goto", "if-")):
                target = re.search(r"(:[^\s,#]+)\s*(?:#.*)?$", text)
                destination = labels.get(target[1], len(instructions)) if target else len(instructions)
                if destination == len(instructions):
                    return body
                successors[index].append(destination)
            if not opcode.startswith("goto") and index + 1 < len(instructions):
                successors[index].append(index + 1)
            for destination in successors[index]:
                predecessors[destination].append(index)

        catch_range = re.compile(r"\{(:[^\s.]+)\s*\.\.\s*(:[^\s}]+)\}\s*(:[^\s]+)")
        protected_spans = []
        for directive in re.finditer(r"(?m)^    \.catch(?:all)?\b[^\n]*", body):
            match = catch_range.search(directive[0])
            if match is None or any(label not in labels for label in match.groups()):
                return body
            start, end, handler = (labels[label] for label in match.groups())
            if not 0 <= start < end <= len(instructions) or handler >= len(instructions):
                return body
            protected_spans.append((label_offsets[match[1]], label_offsets[match[2]]))
            for index in range(start, end):
                successors[index].append(handler)
                predecessors[handler].append(index)

        if not instructions:
            return body
        reach_from_entry = reachable((0,), successors)
        instruction_at_end = {end: index for index, (_, end, _) in enumerate(instructions)}

        def params_intact(offset):
            # The hook runs after the draw, before any labels at the insertion offset.
            ins_idx = instruction_at_end.get(offset)
            if ins_idx not in reach_from_entry:
                return False
            can_reach_ins = reachable((ins_idx,), predecessors)
            return not any(clobbers_params(instructions[node][2])
                           for node in reach_from_entry & can_reach_ins)

        if province_action:
            proven = []
            for match in action_background.finditer(body):
                field = register_slot(match["field"])
                arg = register_slot(match["arg"])
                image = register_slot(match["image"])
                receiver = register_slot(match["receiver"])
                if (field != arg or (match["arg_end"] is not None and arg != register_slot(match["arg_end"]))
                        or image != receiver
                        or any(field in write(line.strip())[0] for line in match["before_lookup"].splitlines())
                        or any(image in write(line.strip())[0] for line in match["before_draw"].splitlines())):
                    continue
                proven.append(match.end("draw_call"))
            if len(proven) != 1:
                raise ValueError(f"Menu_InGame_ProvinceAction expected one proven background draw, got {len(proven)}")
            offset = proven[0]
            if not params_intact(offset):
                raise ValueError("Menu_InGame_ProvinceAction background draw has clobbered or unreachable parameters")
            if any(start <= offset <= end for start, end in protected_spans):
                raise ValueError("Menu_InGame_ProvinceAction background draw is inside a protected span")
            return body[:offset] + province_hook + body[offset:]

        after_fg = reachable({target for index in fg_nodes for target in successors[index]}, successors)
        reaches_fg = reachable(fg_nodes, predecessors)
        insertions = []
        for plate in plates.finditer(body):
            offset = plate.end()
            if any(start <= offset <= end for start, end in protected_spans) or not params_intact(offset):
                continue
            index = instruction_at_end[offset] + 1
            if (index in reaches_fg and index not in after_fg
                    and not terminals.intersection(reachable((index,), successors, fg_nodes))):
                insertions.append(offset)
        for offset in reversed(insertions):
            body = body[:offset] + overlay + body[offset:]
        return body

    def province_action_bar(body):
        changed = patch_draw(body, province_action=True)
        if changed == body:
            raise ValueError("Menu_InGame_ProvinceAction draw could not be analyzed")
        return changed

    edit(root, "Menu_InGame_ProvinceAction", lambda text: method(text, DRAW, province_action_bar))

    patched_b = set()
    for smali in sorted(root.glob("Menu_InGame_*.smali")):
        panel = smali.stem[len("Menu_InGame_"):]
        if "$" in panel or panel.startswith("CivInfo") or panel in excluded:
            continue
        source = smali.read_text(encoding="utf-8")
        if not draw_method.search(source):
            continue
        changed = method(source, DRAW, patch_draw)
        if changed != source:
            edit(root, smali.stem, lambda _, changed=changed: changed)
            patched_b.add(smali.stem)
    required_b = {"Menu_InGame_Build"} | {
        f"Menu_InGame_View_{view}" for view in (
            "Army", "Buildings", "Development", "Diseases", "Economy", "Goverments",
            "GrowthRate", "Happiness", "Income", "Musics", "Population", "ProvinceStability",
            "ProvinceValue", "Recruitable", "Terrain", "Unrest",
        )
    }
    missing_b = required_b - patched_b
    if len(patched_b) < 120 or missing_b:
        raise ValueError(
            f"Phase 3 panel sweep patched {len(patched_b)} panels, expected at least 120. "
            f"Missing required panels: {', '.join(sorted(missing_b)) or 'none'}"
        )


def patch_hoi4_command_bar(root):
    def change(source, old, new, count=1):
        old_count = source.count(old)
        new_count = source.count(new)
        if old_count == 0 and new_count == count:
            return source
        if old_count != count or new_count:
            raise RuntimeError(f"Batch 7D expected {count} occurrence(s) of {old.splitlines()[0].strip()}")
        return source.replace(old, new)

    def block(*lines):
        return "\n\n".join("    " + line for line in lines) + "\n"

    def labels(body):
        updated = replace_body(body, 10, [
            rf'const-string v{i}, "{label}"'
            for i, label in enumerate((
                r"\u653f\u6cbb", r"\u51b3\u8bae", r"\u56fd\u7b56", r"\u79d1\u7814",
                r"\u5916\u4ea4", r"\u8d38\u6613", r"\u5efa\u8bbe", r"\u751f\u4ea7",
                r"\u9646\u519b", r"\u6d77\u519b",
            ))
        ] + [
            "filled-new-array/range {v0 .. v9}, [Ljava/lang/String;",
            "move-result-object v0",
            "return-object v0",
        ])
        if body == updated:
            return body
        once_pattern(body, r"(?m)^    filled-new-array/range \{v0 \.\. v7\}, \[Ljava/lang/String;$",
                     "Ops330.labels eight-tab array")
        return updated

    def actions(body):
        def payload(values):
            return "    .array-data 4\n" + "".join(
                f"        {value:#x}\n" for value in values
            ) + "    .end array-data\n"

        body = change(body, "    const/16 v0, 0x8\n", "    const/16 v0, 0xa\n")
        return change(body, payload((10, 12, 16, 11, 13, 1, 17, 2)),
                      payload((10, 18, 16, 11, 12, 17, 13, 1, 19, 2)))

    def icon(body):
        checks = ""
        for label, field, branch in (
            (r"\u51b3\u8bae", "diplo_message", ":cond_v399s9_decisions"),
            (r"\u9646\u519b", "diplo_army", ":cond_v399s9_army"),
        ):
            checks += block(
                rf'const-string v0, "{label}"',
                "invoke-virtual {v0, p0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z",
                "move-result v0",
                f"if-eqz v0, {branch}",
                f"sget v0, {P}Images;->{field}:I",
                "return v0",
                branch,
            ) + "\n"
        prefix = "    .registers 2\n\n"
        if body.count(prefix + checks) == 1:
            return body
        if any(branch in body for branch in (":cond_v399s9_decisions", ":cond_v399s9_army")):
            raise RuntimeError("Batch 7D found an incomplete Ops330.icon patch")
        return once(body, prefix, prefix + checks)

    def open_department(body):
        trade = block(f"invoke-static {{}}, {P}CommandHud326;->trade()V", "goto :goto_43")
        switch = block("const/4 v1, 0x0", "packed-switch p0, :pswitch_data_44")
        match = re.search(re.escape(trade) + r"\n    :cond_18\n\n?"
                          + r"(?=    (?:const/4 v1, 0x0|const/16 v1, 0x12)\n)", body)
        if not match or not body.index("    :try_start_0\n") < match.start() < body.index("    :try_end_3d\n"):
            raise RuntimeError("Batch 7D could not locate the trade branch inside Dept314.open's try block")
        dispatch = block(
            "const/16 v1, 0x12",
            "if-ne p0, v1, :cond_v399s9_12",
            f"invoke-static {{}}, {P}DecisionDesk;->open()V",
            "goto :goto_43",
            ":cond_v399s9_12",
            "const/16 v1, 0x13",
            "if-ne p0, v1, :cond_v399s9_13",
            f"invoke-static {{}}, {P}ArmyDesk400;->openPool()Z",
            "move-result v1",
            "if-eqz v1, :cond_v399s9_13_fb",
            "goto :goto_43",
            ":cond_v399s9_13_fb",
            "const/4 v1, 0x0",
            "goto :pswitch_1d",
            ":cond_v399s9_13",
        )
        anchor = match.group()
        return change(body, anchor + switch, anchor + dispatch + "\n" + switch)

    def instructions(body, replacements):
        for old, new in replacements:
            body = change(body, f"    {old}\n", f"    {new}\n")
        return body

    def tab(body):
        panel = f"    instance-of v0, p0, {P}IndustryUi$Panel;\n"
        once_pattern(body, re.escape(panel), "Dept397y.tab industry panel")
        start = body.index(panel)
        end = body.index(f"    instance-of v0, p0, {P}OrderMenu;\n", start)
        industry = instructions(body[start:end], (
            ("const/4 v2, 0x5", "const/4 v2, 0x7"),
            ("const/4 v1, 0x4", "const/4 v1, 0x6"),
        ))
        industry = change(industry, "    const/4 v1, 0x5\n", "    const/4 v1, 0x7\n", count=2)
        return body[:start] + industry + body[end:]

    def switch_to(body):
        production = block("const/4 v0, 0x1", "if-ne p1, p0, :cond_be")
        navy = block("if-ne p1, p0, :cond_c5", f"invoke-static {{}}, {P}Naval338;->open()V")
        body = change(body, block("const/4 p0, 0x5") + "\n" + production,
                      block("const/4 p0, 0x7") + "\n" + production)
        return change(body, block("const/4 p0, 0x7") + "\n" + navy,
                      block("const/16 p0, 0x9") + "\n" + navy)

    def diplomacy_map_label(body):
        lookup = block(
            "const/16 v0, 0x8",
            f"invoke-virtual {{p0, v0}}, {MENU}->getMenuElement(I){P}MenuElement;",
            "move-result-object v0",
            f"sget-object v1, {P}CFG;->langManager:{P}LanguageManager;",
            'const-string v2, "Diplomacy"',
            f"invoke-virtual {{v1, v2}}, {P}LanguageManager;->get(Ljava/lang/String;)Ljava/lang/String;",
            "move-result-object v1",
        ) + "\n"
        rename = block(
            r'const-string v2, "\u5916\u4ea4"',
            "invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z",
            "move-result v2",
            "if-eqz v2, :cond_v399s9_diplomap",
            r'const-string v1, "\u5916\u4ea4\u56fe"',
            ":cond_v399s9_diplomap",
        ) + "\n"
        set_text = block(f"invoke-virtual {{v0, v1}}, {P}MenuElement;->setText(Ljava/lang/String;)V")
        return change(body, lookup + set_text, lookup + rename + set_text)

    mark = block(f"invoke-static {{v0}}, {P}Dept397y;->mark(I)V")
    patches = {
        "Ops330": (("labels()[Ljava/lang/String;", labels), ("actions()[I", actions),
                   ("icon(Ljava/lang/String;)I", icon)),
        "Dept314": (("open(I)V", open_department),),
        "Dept397y": (
            ("at(II)I", lambda body: instructions(body, (
                ("mul-int/lit8 p1, p1, 0x8", "mul-int/lit8 p1, p1, 0xa"),
                ("div-int/lit8 v0, v0, 0x8", "div-int/lit8 v0, v0, 0xa"),
            ))),
            (f"title({BATCH}Ljava/lang/String;IIIILcom/badlogic/gdx/graphics/Color;Z)V",
             lambda body: instructions(body, (
                 ("const/16 v13, 0x8", "const/16 v13, 0xa"),
                 ("mul-int/lit8 v2, v2, 0x8", "mul-int/lit8 v2, v2, 0xa"),
                 ("mul-int/lit8 v3, v15, 0x7", "mul-int/lit8 v3, v15, 0x9"),
             ))),
            (f"tab({MENU})I", tab),
            (f"switchTo({MENU}I)V", switch_to),
        ),
        "Menu_InGame": (("updateLanguage()V", diplomacy_map_label),),
    }

    updated = {}
    for owner, methods in patches.items():
        try:
            source = (root / f"{owner}.smali").read_text(encoding="utf-8")
            result = source
            for signature, transform in methods:
                result = method(result, signature, transform)
            if result != source:
                updated[owner] = result
        except (OSError, ValueError, RuntimeError) as exc:
            raise RuntimeError(f"Batch 7D {owner}.smali: {exc}") from exc

    # const/4 has a signed four-bit literal. Navy's index 9 requires const/16.
    for owner, old, new in (
        ("Vol340", "const/4 v0, 0x1", "const/4 v0, 0x4"),
        ("FleetDesk", "const/4 v0, 0x7", "const/16 v0, 0x9"),
        ("Naval338", "const/4 v0, 0x7", "const/16 v0, 0x9"),
    ):
        try:
            source = (root / f"{owner}.smali").read_text(encoding="utf-8")
            result = change(source, block(old) + "\n" + mark, block(new) + "\n" + mark)
            if result != source:
                updated[owner] = result
        except (OSError, RuntimeError) as exc:
            raise RuntimeError(f"Batch 7D {owner}.smali: {exc}") from exc

    for owner, result in updated.items():
        edit(root, owner, lambda _, result=result: result)


def patch_phase8_unify_and_hoi4_ux(root):
    SLIDER_MENU = MENU
    clinit = "constructor <clinit>()V"
    register_line = r"(?m)^    \.registers (\d+)\n"

    def block(*instructions):
        return "\n\n".join(f"    {instruction}" for instruction in instructions) + "\n"

    def registers(body, minimum):
        once_pattern(body, register_line, "Batch 8B method registers")
        match = re.search(register_line, body)
        if int(match[1]) < minimum:
            raise ValueError(f"Batch 8B requires at least {minimum} registers, found {match[1]}")
        return match

    def installed(body, marker, expected):
        if marker not in body:
            return False
        once_pattern(body, re.escape(expected), "Batch 8B installed patch")
        if body.count(marker) != expected.count(marker):
            raise ValueError(f"Batch 8B found duplicate patch marker: {marker}")
        return True

    def literals(body, replacements):
        for old, new in replacements:
            old_pattern = rf"\b{old}\b"
            new_pattern = rf"\b{new}\b"
            if re.search(old_pattern, body):
                once_pattern(body, old_pattern, f"Batch 8B palette literal {old}")
                if re.search(new_pattern, body):
                    raise ValueError(f"Batch 8B found both palette literals {old} and {new}")
                body = re.sub(old_pattern, new, body)
            else:
                once_pattern(body, new_pattern, f"Batch 8B palette literal {new}")
        return body

    def shell_palette(source):
        source = method(source, clinit, lambda body: literals(body, (
            ("0x101413", "0x0e1318"), ("0x2c3532", "0x1b242e"), ("0x555e57", "0x3a4856"),
            ("0xa6aa99", "0x8e9ba8"), ("0xe2dfcf", "0xe6eaf0"), ("0x211f18", "0x1a212a"),
            ("0x534d35", "0x3b3526"), ("0x746746", "0x7d673e"), ("0xa99660", "0xb89a62"),
            ("0xd3bf88", "0xe6c578"),
        )))
        for tone, old, new in (
            ("panel", "0x1e2523", "0x141b22"), ("row", "0x2c3532", "0x1e2833"),
            ("alt", "0x343e39", "0x24303c"), ("active", "0x534d35", "0x2b3b4b"),
            ("edge", "0x646958", "0x4a5b6c"), ("gold", "0xc7b37b", "0xd9b86c"),
            ("text", "0xede9da", "0xf1eee6"), ("muted", "0xb4b7a9", "0xb0bcc8"),
        ):
            source = method(source, f"{tone}({COLOR}){COLOR}",
                            lambda body: literals(body, ((old, new),)))
        return source

    edit(root, "ShellSkin327", shell_palette)

    def color_tail(body, owner, fields):
        registers(body, 5)
        instructions = []
        for field, *rgba in fields:
            instructions.append(f"sget-object v0, {P}{owner};->{field}:{COLOR}")
            for index, bits in enumerate(rgba, 1):
                instructions.append(f"const v{index}, {bits:#x}")
            instructions.append(f"invoke-virtual {{v0, v1, v2, v3, v4}}, {COLOR}->set(FFFF){COLOR}")
        tail = block("return-void")
        patched = block(*instructions) + "\n" + tail
        if installed(body, block(instructions[0]), patched):
            return body
        return once(body, tail, patched)

    for owner, fields in (
        ("Hud390", (
            ("PANEL", 0x3da0a0a1, 0x3dd8d8d9, 0x3e088889, 0x3f800000),
        )),
        ("Army378", (
            ("BTN", 0x3dd8d8d9, 0x3e109091, 0x3e38b8b9, 0x3f70a3d7),
            ("BTN_ON", 0x3e2cadad, 0x3e6ceced, 0x3e969697, 0x3f7851ec),
            ("EDGE", 0x3f38b8b9, 0x3f1a9a9b, 0x3ec4c4c5, 0x3f733333),
        )),
        ("Army378Detail", (
            ("BG", 0x3d808081, 0x3da0a0a1, 0x3dc8c8c9, 0x3f70a3d7),
            ("HEAD", 0x3e109091, 0x3e44c4c5, 0x3e74f4f5, 0x3f7851ec),
            ("ROW", 0x3dd8d8d9, 0x3e109091, 0x3e38b8b9, 0x3f733333),
            ("TRACK", 0x3e24a4a5, 0x3e50d0d1, 0x3e808081, 0x3f800000),
        )),
    ):
        edit(root, owner, lambda text: method(text, clinit, lambda body: color_tail(body, owner, fields)))

    def button_entry(body, family, hook, extra):
        register_match = registers(body, 11 if extra else 6)
        entry = register_match[0]
        label = f":cond_399s9_p8_{family.lower()}"
        args = f"{P}MenuElement;{BATCH}IIZ"
        setup = []
        arguments = "{p0 .. p4}"
        if extra:
            # A 22c field read can only encode four-bit registers.
            if family == "Statistics" and int(register_match[1]) > 21:
                extra = extra.replace("v5, p0,", "v5, v0,")
            setup = [
                "move-object/from16 v0, p0",
                "move-object/from16 v1, p1",
                "move/from16 v2, p2",
                "move/from16 v3, p3",
                "move/from16 v4, p4",
                extra,
            ]
            args += "Z"
            arguments = "{v0 .. v5}"
        patched = entry + "\n" + block(
            *setup,
            f"invoke-static/range {arguments}, {POLISH}{hook}({args})Z",
            "move-result v0", f"if-eqz v0, {label}", "return-void", label,
        )
        if installed(body, block(label), patched):
            return body
        return once(body, entry, patched)

    for family, hook, extra in (
        ("Statistics_Title", "drawStatisticsTitleBG", ""),
        ("Diplomacy_MessageAlliance", "drawInGameDiplomacyRowBG", ""),
        ("Diplomacy_Demand", "drawInGameDiplomacyRowBG", ""),
        ("Diplomacy_Demands", "drawInGameDiplomacyRowBG", ""),
        ("NS_Opinion", "drawInGameDiplomacyRowBG", ""),
        ("Game_Checkbox", "drawCheckboxButtonBG", ""),
        ("Statistics", "drawStatisticsRowBG", f"iget-boolean v5, p0, {P}Button_Statistics;->row:Z"),
        ("Build", "drawBuildCardBG", "const/4 v5, 0x0"),
        ("Build_Building_Destroy", "drawBuildCardBG", "const/4 v5, 0x1"),
    ):
        edit(root, f"Button_{family}", lambda text: method(
            text, BUTTON_BG, lambda body: button_entry(body, family, hook, extra),
        ))

    def flag_panel(body):
        hook = block(f"invoke-static/range {{p0 .. p3}}, {POLISH}drawLegacyPanelChromeTight({SLIDER_MENU}{BATCH}II)V")
        edge = block(f"sget v1, {P}Images;->new_game_top_edge:I")
        draw = block(f"invoke-virtual/range {{v2 .. v9}}, {P}Image;->draw2({BATCH}IIIIZZ)V")
        setup = r"(?:(?!    (?:\.end|:|goto|if-|return|packed-switch|sparse-switch|throw)|[^\n]*->draw2\()[^\n]*\n)*?"
        pattern = re.escape(edge) + setup + re.escape(draw)
        if installed(body, hook, hook):
            if re.search(pattern, body):
                raise ValueError("Batch 8B flag panel still has the legacy draw block")
            return body
        once_pattern(body, pattern, "Batch 8B flag panel draw block")
        return once(body, re.search(pattern, body)[0], hook)

    edit(root, "Menu_InGame_FlagAction_Bot_Right_Right", lambda text: method(text, DRAW, flag_panel))

    def top_bar(body):
        industry = block(
            f"invoke-static {{p0, p1}}, {P}IndustryUi;->click({SLIDER_MENU}I)Z",
            "move-result v0", "if-eqz v0, :cond_1c", "return-void", ":cond_1c",
        )
        label = ":cond_v399s9_topbar"
        patched = industry + "\n" + block(
            f"invoke-static {{p0, p1}}, {POLISH}handleTopBarClick({SLIDER_MENU}I)Z",
            "move-result v0", f"if-eqz v0, {label}", "return-void", label,
        )
        if installed(body, block(label), patched):
            return body
        return once(body, industry, patched)

    edit(root, "Menu_InGame", lambda text: method(text, "actionElement(I)V", top_bar))

    def metric_menu(body):
        legacy = (
            "invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;",
            "move-result-object p1",
            "const/4 v0, 0x0",
            f"invoke-static {{p0, p1, v0, v0}}, {P}OrderMenu;->show("
            f"Ljava/lang/String;Ljava/util/List;{P}OrderMenu$Pick;Ljava/lang/Runnable;)V",
        )
        hook = block(f"invoke-static {{p0, p1}}, {POLISH}openMetricShortcutMenu(Ljava/lang/String;Z)V")
        if "openMetricShortcutMenu" in body:
            return body
        gap = r"(?:[ \t]*(?:\.line[ \t]+\d+[ \t]*)?\n)*"
        pattern = (
            "(?m)^" + gap.join(re.escape(f"    {instruction}") + r"[ \t]*\n" for instruction in legacy)
        )
        once_pattern(body, pattern, "Batch 8B metric menu dead-end")
        return once(body, re.search(pattern, body)[0], hook)

    edit(root, "Top397w", lambda text: method(text, f"click({SLIDER_MENU}I)Z", metric_menu))


def patch_phase9_submenu_palettes(root):
    clinit = "constructor <clinit>()V"
    register_line = r"(?m)^    \.registers (\d+)\n"
    return_line = r"(?m)^[ \t]*return-void[ \t]*(?:#[^\n]*)?\n"
    marker = "    # Batch 9D submenu palette\n"

    def color_tail(body, owner, fields):
        context = f"Batch 9D {owner}.<clinit>"
        once_pattern(body, register_line, f"{context} registers")
        register_count = int(re.search(register_line, body)[1])
        if register_count < 5:
            raise ValueError(f"{context} requires at least 5 registers, found {register_count}")

        once_pattern(body, return_line, f"{context} return-void")
        tail = re.search(return_line, body)[0]
        instructions = []
        for field, *rgba in fields:
            instructions.append(f"sget-object v0, {P}{owner};->{field}:{COLOR}")
            for index, bits in enumerate(rgba, 1):
                instructions.append(f"const v{index}, {bits:#x}")
            instructions.append(f"invoke-virtual {{v0, v1, v2, v3, v4}}, {COLOR}->set(FFFF){COLOR}")
        patched = marker + "\n\n".join(f"    {instruction}" for instruction in instructions) + "\n\n" + tail
        if marker in body:
            once_pattern(body, re.escape(marker), f"{context} palette marker")
            once_pattern(body, re.escape(patched), f"{context} installed palette")
            return body
        return once(body, tail, patched)

    for owner, fields in (
        ("CombatPanel397q", (
            ("brass", 0x3f59d9da, 0x3f38b8b9, 0x3ed8d8d9, 0x3f800000),
            ("dark", 0x3d808081, 0x3da0a0a1, 0x3dc8c8c9, 0x3f800000),
            ("edge", 0x3e949495, 0x3eb6b6b7, 0x3ed8d8d9, 0x3f800000),
            ("steel", 0x3dd8d8d9, 0x3e109091, 0x3e38b8b9, 0x3f800000),
        )),
        ("BattleDesk397p", (
            ("rail", 0x3da0a0a1, 0x3dd8d8d9, 0x3e088889, 0x3f800000),
        )),
        ("Outline340", (
            ("IDLE", 0x3dd8d8d9, 0x3e109091, 0x3e38b8b9, 0x3f733333),
        )),
    ):
        edit(root, owner, lambda text: method(text, clinit, lambda body: color_tail(body, owner, fields)))


def patch_phase10_chrome_and_polish(root):
    def patch(name, helper, pattern, count=1, signature=DRAW):
        hook = f"    invoke-static/range {{p0 .. p3}}, {POLISH}{helper}({MENU}{BATCH}II)V"

        def replace(body):
            matches = list(re.finditer(pattern, body, re.M))
            if body.count(hook) == count and not matches:
                return body
            if hook in body or len(matches) != count:
                raise ValueError(f"Batch 10B {name}: expected {count} intact {helper} sites")
            for match in reversed(matches):
                start, end = match.span("legacy")
                body = body[:start] + hook + "\n" + body[end:]
            return body

        edit(root, name, lambda text: method(text, signature, replace))

    border = (f"    invoke-static/range {{v1 .. v6}}, {P}CampaignWindow;->border("
              f"{BATCH}IIII{COLOR})V\n")
    patch("CampaignWindow", "drawCampaignWindowChrome",
          "^" + re.escape(border) + r"(?P<legacy>)(?:\n|    \.line \d+\n)*" + re.escape(BEGIN_CLIP),
          signature=f"static draw({MENU}{BATCH}IIZ)V")

    # Keep both WHITE calls around each hook. Only the left panel branches
    # inside its decoration, so allow just its two pairs of local labels.
    reset = f"    invoke-virtual {{v8, v12}}, {BATCH}->setColor({COLOR})V\n"
    last_draw = f"    invoke-virtual/range {{v0 .. v5}}, {P}Image;->draw({BATCH}IIII)V\n"
    debug = r"(?:\n|    \.line \d+\n)*"
    for side, helper, first in (
        ("Left", "drawFlagBotLeftChrome", f"    invoke-static {{}}, {P}CFG;->isAndroid()Z"),
        ("Right_Left", "drawFlagBotRightLeftChrome",
         f"    sget v0, {P}Images;->new_game_top_edge_line_horizontal:I"),
    ):
        lines = SMALI_INSTRUCTIONS
        if side == "Left":
            lines = r"(?:(?!    :)[^\n]*\n|    :(?:cond_e3|goto_112|cond_222|goto_251)\n)*?"
        patch("Menu_InGame_FlagAction_Bot_" + side, helper,
              "^" + re.escape(reset) + debug + "(?P<legacy>" + re.escape(first + "\n")
              + lines + re.escape(last_draw) + ")" + debug + re.escape(reset), count=2)

    def image_block(image, last):
        first = f"    sget v0, {P}Images;->{image}:I\n"
        return "^(?P<legacy>" + re.escape(first) + SMALI_INSTRUCTIONS + re.escape(last + "\n") + ")"

    white = f"    sget-object v0, {COLOR}->WHITE:{COLOR}\n"
    patch("Menu_InGame_CreateAVassal_Info", "drawLegacyPanelChromeTight",
          image_block("new_game_top_edge",
                      f"    invoke-virtual/range {{v1 .. v8}}, {P}Image;->draw({BATCH}IIIIZZ)V")
          + debug + re.escape(white))

    action = image_block("bg_game_action",
                         f"    invoke-virtual/range {{v3 .. v10}}, {P}Image;->draw2({BATCH}IIIIZZ)V")
    for suffix in ("ActionInfo", "ActionInfo_RegroupArmy"):
        patch("Menu_InGame_" + suffix, "drawActionInfoBarChrome", action)
    for suffix in ("Colonize", "NuclearAttack", "Uncivilized"):
        patch("Menu_InGame_ProvinceAction_" + suffix, "drawProvinceSubActionBarChrome", action)


def patch_phase11_hoi4_signature_ui(root):
    plate = f"{POLISH}drawArmyCardPlate({BATCH}IIII{COLOR})Z"
    rect = f"invoke-static/range {{v1 .. v6}}, {P}Command376;->rect({BATCH}IIII{COLOR})V"

    def block(*lines):
        return "\n\n".join("    " + line for line in lines)

    def patch(name, signature, *changes):
        def replace(body):
            for old, new, count in changes:
                if body.count(new) == count:
                    continue
                if new in body or body.count(old) != count:
                    raise ValueError(f"Batch 11C {name}.{signature}: expected {count} sites for {old[:80]}")
                body = body.replace(old, new)
            return body

        edit(root, name, lambda text: method(text, signature, replace))

    def after(anchor, *lines):
        return block(anchor), block(anchor, *lines), 1

    def box(start):
        return (f"invoke-static/range {{v{start} .. v{start + 6}}}, "
                f"{P}ArmyDesk;->box({BATCH}IIII{COLOR}Ljava/lang/String;)V")

    # Wait for the original group/army accent in v19. The plate owns the top stripe.
    patch("Command376", f"static drawCard({BATCH}JIII)V",
          (block(box(2)), "    # Phase 11: draw after resolving the accent", 1),
          (block("add-int/lit8 v15, p3, 0x1", "add-int/lit8 v16, p4, 0x1",
                 "add-int/lit8 v17, v10, -0x2", "const/16 v18, 0x2",
                 "move-object/from16 v14, p0",
                 f".line 112\n    invoke-static/range {{v14 .. v19}}, {P}Command376;->rect({BATCH}IIII{COLOR})V"),
           block("move-object/from16 v14, p0", "move/from16 v15, p3", "move/from16 v16, p4",
                 "move/from16 v17, v10", "move/from16 v18, p5",
                 f"invoke-static/range {{v14 .. v19}}, {plate}"), 1))

    # Keep the inset coordinates for the separate vertical group-color marker.
    tab = f"sget-object v6, {P}Command376;->TAB:{COLOR}"
    group_plate = block("const/4 v6, 0x0", f"invoke-static/range {{v1 .. v6}}, {plate}")
    patch("Command376", f"static draw({BATCH})V",
          (block(rect, "add-int/lit8 v17, v21, 0x1", "add-int/lit8 v18, v14, 0x1",
                 "add-int/lit8 v4, v22, -0x2", "add-int/lit8 v19, v15, -0x2",
                 ".line 211\n    " + tab, "move-object/from16 v1, p0", "move/from16 v2, v17",
                 "move/from16 v3, v18", "move/from16 v5, v19", rect),
           group_plate + "\n\n" + block("add-int/lit8 v17, v21, 0x1", "add-int/lit8 v18, v14, 0x1",
                                       "add-int/lit8 v19, v15, -0x2"), 1),
          (block("move/from16 v5, v25", rect, "add-int/lit8 v2, v14, 0x1",
                 "add-int/lit8 v3, v10, 0x1", "add-int/lit8 v4, v16, -0x2",
                 "add-int/lit8 v5, v25, -0x2", ".line 225\n    " + tab, "move-object/from16 v1, p0", rect),
           block("move/from16 v5, v25") + "\n\n" + group_plate, 1))

    for name, start in (("drawEmpty", 0), ("paint", 1)):
        patch("FormationDockUi", f"private static {name}({BATCH}IIIIIII)V",
              (block(box(start)), block(f"const/4 v{start + 5}, 0x0",
                                       f"invoke-static/range {{v{start} .. v{start + 5}}}, {plate}"), 1))

    # The compact add button can span multiple card widths but owns only slots[count].
    bounds = P + "FormationDockUi$Bounds;"
    index = block("div-int/2addr p1, p2", f"iget p2, p0, {bounds}->count:I")
    branch = block("if-ge p1, p2, :cond_77")
    patch("FormationDockUi", f"private static find({bounds}II)I",
          (index + "\n\n" + branch,
           index + "\n\n" + block("invoke-static {p1, p2}, Ljava/lang/Math;->min(II)I",
                                  "move-result p1") + "\n\n" + branch, 1))

    # Height and total are in v5/v7. Reuse p1 for occupied width and p3 for the offset.
    # Pass occupied width as v8 so Placement cannot apply a second screen-center shift.
    placement = P + "FormationDockUi$Placement;"
    init = f"invoke-direct/range {{v0 .. v8}}, {placement}-><init>(IIIIIIII)V"
    patch("FormationDockUi", f"private static bottomRow(IIIILjava/util/List;){placement}",
          (block("move v7, p3", init),
           block("move v7, p3", "const/4 p1, 0x0", "invoke-static {p1, v6}, Ljava/lang/Math;->max(II)I",
                 "move-result p1", "mul-int/2addr p1, v3", "add-int/2addr p1, v4",
                 "sub-int p3, v8, p1", "div-int/lit8 p3, p3, 0x2", "add-int/2addr v1, p3",
                 "move v8, p1", init), 4))

    # SpriteBatch uses -(y + h). Recover the UI rectangle before the helper flips it.
    patch("Tension358", f"static draw({BATCH}IIII)V",
          after(f"invoke-virtual/range {{v1 .. v12}}, {BATCH}->draw(Lcom/badlogic/gdx/graphics/Texture;FFFFIIIIZZ)V",
                "move-object v2, v13", "float-to-int v3, v3", "float-to-int v4, v4",
                "float-to-int v5, v5", "float-to-int v6, v6", "neg-int v4, v4", "sub-int/2addr v4, v6",
                "int-to-float v7, v0", "const/high16 v8, 0x42c80000", "div-float/2addr v7, v8",
                f"invoke-static/range {{v2 .. v7}}, {POLISH}drawTensionRingOverlay({BATCH}IIIIF)V"))

    patch("Button_Flag_JustFrame", f"protected drawButtonBG({BATCH}IIZ)V",
          after(":goto_102", f"instance-of v1, p0, {P}Menu_InGame$4;", "if-eqz v1, :phase11_flag_done",
                f"invoke-virtual {{p4}}, {P}Image;->getWidth()I", "move-result v1",
                f"invoke-virtual {{p4}}, {P}Image;->getHeight()I", "move-result v2",
                f"invoke-static {{p1, v0, p2, v1, v2}}, {POLISH}drawTopFlagFrameOverlay({BATCH}IIII)V",
                ":phase11_flag_done"))

    # Save the item before borrowing v1 for the batch, while v2 still holds the left edge.
    patch("Alert397x", f"static draw({P}Alert352;{BATCH}II)V",
          after(f"invoke-virtual/range {{p0 .. p0}}, {P}Alert352;->getHeight()I\n\n    move-result v5",
                "move-object v7, v1", "move-object/from16 v1, p1",
                f"iget-boolean v6, v0, {P}Alert352;->inputReady:Z",
                f"invoke-static/range {{v1 .. v6}}, {POLISH}drawAlertHookChrome({BATCH}IIIIZ)V",
                "move-object v1, v7"))
    patch("HeaderRows", f"static messages({MENU}I)V",
          after("invoke-static {v0, p1}, Ljava/lang/Math;->max(II)I\n\n    move-result p1",
                "add-int/lit8 p1, p1, 0x3"))


def patch_phase12_hoi4_operation_logic(root):
    guard = f"invoke-static {{}}, {P}ModalGuard399s9;->closeAll()V"
    redraw = f"invoke-static {{v0}}, {P}CFG;->setRender_3(Z)V"

    def block(*lines):
        return "\n\n".join("    " + line for line in lines)

    def patch(name, signature, *changes):
        def replace(body):
            for old, new in changes:
                if body.count(new) == 1:
                    continue
                body = once(body, old, new)
            return body

        edit(root, name, lambda text: method(text, signature, replace))

    def guarded(call):
        return block(call), block(guard, call)

    def allow_active_tab(body):
        skip = "if-eq v2, v3, :cond_35"
        front = f"invoke-static {{p0, p1}}, {P}Dept397y;->front(II)Z"
        old = block(f"sget v3, {P}Dept397y;->activeTab:I", skip, front)
        if old in body:
            body = once(body, old, block(front))
        if skip in body or body.count(block(front)) != 1:
            raise ValueError("Batch 12B: unexpected Dept397y.up active-tab guard")
        return body

    edit(root, "Dept397y", lambda text: method(text, "up(III)Z", allow_active_tab))

    # v0 holds the validated tab at :cond_f. v3 is free until production opens.
    # Keep the underlying industry panel only when switching back to its tab.
    patch("Dept397y", f"switchTo({MENU}I)V",
          ("    :cond_f\n", "    :cond_f\n" + block("xor-int v3, v0, p1") + "\n\n"),
          (block("if-ne v0, p1, :cond_33", "return-void"),
           block("if-ne v0, p1, :cond_33", "if-eqz v3, :cond_33", "return-void")),
          ("    :goto_50\n", "    :goto_50\n" + block(
              "if-nez v3, :phase12_open", "const/4 v0, 0x1", redraw, "return-void"
          ) + "\n\n    :phase12_open\n"),
          guarded(f"invoke-static {{v2, v1}}, {P}Top397w;->industry(IZ)V"),
          guarded(f"invoke-static {{}}, {P}Naval338;->open()V"))
    patch("Dept314", "open(I)V", ("    :cond_7\n", "    :cond_7\n" + block(guard) + "\n\n"))

    # v1 remains true for the shared handled-click return.
    patch("Top397w", f"click({MENU}I)Z",
          (block(f"invoke-static {{p0, v1}}, {P}Top397w;->industry(IZ)V"),
           block("const/4 v0, 0x0", f"invoke-static {{p0, v0}}, {P}Top397w;->industry(IZ)V")),
          (block(f"invoke-static {{}}, {P}Fuel391;->details()V"),
           block("const/4 v0, 0x0", f"invoke-static {{v0}}, {P}Top397w;->trade(Z)V")))

    industry = f"invoke-static {{v0, v1}}, {P}IndustryUi;->open(Z{P}IndustryEvent;)V"
    for number, kind in ((6, "Resource"), (7, "Manpower")):
        patch(f"Alert352${number}", "run()V",
              (block(industry), block(f"invoke-static {{}}, {POLISH}open{kind}ShortageAlert()V")))
    for name, call in (
        ("Alert352$2", f"invoke-static {{v0}}, {P}Core357;->open(I)V"),
        ("Alert352$3", f"invoke-static {{}}, {P}TechView;->open()V"),
        ("Alert352$4", f"invoke-static {{}}, {P}ProductionDesk;->openShips()V"),
        ("Alert352$5", f"invoke-static {{}}, {P}FuelHud;->details()V"),
        ("Hoi4Hud$2", industry),
        ("Hoi4Hud$3", f"invoke-static {{}}, {P}FocusTrees;->open()V"),
        ("Hoi4Hud$4", f"invoke-static {{}}, {P}InventoryReport;->alert()V"),
        ("Hoi4Hud$7", f"invoke-static {{}}, {P}Dept314;->claims()V"),
    ):
        patch(name, "run()V", guarded(call))

    # Wrap only the collapsed and expanded tap sites, keeping release branch offsets intact.
    open_group = f"invoke-static {{p0, p1}}, {P}FormationDockUi;->openGroup(J)V"
    tap = f"invoke-static {{p0, p1}}, {P}FormationDockUi;->tapArmyCard(J)V"
    helper = ".method private static tapArmyCard(J)V\n    .registers 6\n\n" + block(
        "const-wide/16 v0, 0x0",
        "cmp-long v2, p0, v0",
        "if-lez v2, :open",
        f"sget-wide v0, {P}ArmyDesk;->slot:J",
        "cmp-long v2, p0, v0",
        "if-nez v2, :open",
        # ArmyDesk timestamps dock presses with nanoTime. Match TouchCommand's 320 ms hold.
        "invoke-static {}, Ljava/lang/System;->nanoTime()J",
        "move-result-wide v0",
        f"sget-wide v2, {P}ArmyDesk;->pressedAt:J",
        "sub-long/2addr v0, v2",
        "const-wide/32 v2, 0x1312d000",
        "cmp-long v0, v0, v2",
        "if-gez v0, :open",
        f"invoke-static {{}}, {P}FieldTouch;->refreshSelection()V",
        f"sget-object v0, {P}FieldTouch;->units:Ljava/util/Set;",
        "invoke-interface {v0}, Ljava/util/Set;->isEmpty()Z",
        "move-result v0",
        "if-eqz v0, :open",
        "const-wide/16 v0, 0x0",
        f"sput-wide v0, {P}ArmyDesk;->slot:J",
        "const/4 v0, 0x1", redraw, "return-void",
        ":open", open_group, "return-void",
    ) + "\n.end method"

    def army_taps(text):
        def release(body):
            if body.count(tap) == 2 and helper in text and open_group not in body:
                return body
            if body.count(open_group) != 2 or "tapArmyCard(" in text:
                raise ValueError("Batch 12B: unexpected FormationDockUi tap sites")
            return body.replace(open_group, tap) + "\n\n" + helper

        return method(text, "release(II)V", release)

    edit(root, "FormationDockUi", army_taps)


def patch_phase13_silky_sliders_and_flattening(root):
    slider = P + "Slider;"
    element = P + "MenuElement;"
    desk = P + "TradeDesk400;"
    layout = P + "TradeDeskLayout400$Layout;"
    snap = P + "TradeDeskData400$Snap;"

    def block(*lines):
        return "\n\n".join("    " + line for line in lines)

    def patch(name, signature, *changes):
        def replace(body):
            for old, new in changes:
                if body.count(new) != 1:
                    body = once(body, old, new)
            return body

        edit(root, name, lambda text: method(text, signature, replace))

    def update(body):
        if "->computeSmoothSliderValue(" in body:
            return body
        # Negative X is the initialization/refresh sentinel. Always measure it.
        start = body.index("    if-ltz p1, :cond_1e")
        end = body.index("    :cond_1e\n", start)
        body = body[:start] + block(
            "const/4 v2, 0x1",
            "if-ltz p1, :cond_1e",
            f"invoke-virtual {{p0}}, {element}->getPosX()I",
            "move-result v0",
            "sub-int/2addr p1, v0",
            f"iget v0, p0, {slider}->iMin:I",
            f"iget v1, p0, {slider}->iMax:I",
            f"invoke-static {{p0, p1, v0, v1}}, {POLISH}computeSmoothSliderValue({slider}III)I",
            "move-result p1",
            f"iget v2, p0, {slider}->iCurrent:I",
            "xor-int/2addr v2, p1",
            f"iput p1, p0, {slider}->iCurrent:I",
            "goto :goto_2d",
        ) + "\n\n" + body[end:]
        measure = f"invoke-virtual {{p0}}, {slider}->updateTextWidth()V"
        return once(body, block(measure), block(
            "if-eqz v2, :phase13_reset_delta", measure, ":phase13_reset_delta"))

    edit(root, "Slider", lambda text: method(text, "updateSlider(I)V", update))

    def smooth_fill(body):
        if "->getSmoothSliderPosX(" in body:
            return body
        pattern = rf"^    iget (p[345]), p0, {re.escape(slider)}->iCurrentPosX:I$"

        def smooth(match):
            reg = match[1]
            return match[0] + "\n\n" + block(
                f"invoke-static {{p0, {reg}}}, {POLISH}getSmoothSliderPosX({slider}I)I",
                f"move-result {reg}")

        body, count = re.subn(pattern, smooth, body, flags=re.M)
        if count != 6:
            raise ValueError("Unexpected Slider.drawSliderBG position reads")
        return body

    edit(root, "Slider", lambda text: method(text, f"drawSliderBG({BATCH}IIZZ)V", smooth_fill))

    set_mode = f"iput-boolean p1, p0, {MANAGER}->sliderMode:Z"
    patch("MenuManager", "setSliderMode(Z)V", (
        block(set_mode, "return-void"),
        block(set_mode, "if-nez p1, :phase13_mode_done",
              f"invoke-static {{}}, {POLISH}endSliderDrag()V",
              ":phase13_mode_done", "return-void")))

    sample = f"invoke-virtual {{p2, p1}}, {element}->updateSlider(I)V"
    patch("MenuManager", "actionDown(II)Z", (
        block("sub-int/2addr p1, v2", sample),
        block("sub-int/2addr p1, v2",
              f"iput-boolean v0, p0, {MANAGER}->sliderMenuMode:Z",
              f"check-cast p2, {slider}",
              f"invoke-virtual {{p2}}, {element}->getPosX()I",
              "move-result v2",
              "sub-int v2, p1, v2",
              f"invoke-static {{p2, v2}}, {POLISH}beginSliderDrag({slider}I)V",
              sample)))

    active = f"invoke-virtual {{p0}}, {MANAGER}->getActiveMenuElement(){element}"
    render = f"invoke-static {{p1}}, {P}CFG;->setRender_3(Z)V"
    patch("MenuManager", "actionMoveSlider(II)V", (
        block(render),
        block(render, active, "move-result-object p1", f"check-cast p1, {slider}",
              f"invoke-static {{p1}}, {POLISH}shouldFireSliderMoveCallback({slider})Z",
              "move-result p1", "if-eqz p1, :cond_ba")))

    # Keep p1 (screen X) until the final sample and v2 for captureResult.
    stop = f"iput-boolean v0, p0, {MANAGER}->sliderMode:Z"
    clickable = f"invoke-virtual {{p1}}, {element}->getClickable()Z"
    patch("MenuManager", "actionUp(II)Z", (
        block(stop, active, "move-result-object p1", clickable, "move-result p1",
              "if-eqz p1, :cond_176"),
        block(stop, active, "move-result-object p2",
              f"invoke-virtual {{p2}}, {element}->getClickable()Z",
              "move-result v1", "if-eqz v1, :phase13_end_drag",
              f"invoke-virtual {{p0}}, {MANAGER}->getActiveMenu()Ljava/util/List;",
              "move-result-object v3",
              f"iget v4, p0, {MANAGER}->activeSliderMenuID:I",
              "invoke-interface {v3, v4}, Ljava/util/List;->get(I)Ljava/lang/Object;",
              "move-result-object v3", f"check-cast v3, {MENU}",
              f"invoke-virtual {{v3}}, {MENU}->getPosX()I", "move-result v3",
              "sub-int/2addr p1, v3",
              f"invoke-virtual {{p2}}, {element}->getPosX()I", "move-result v3",
              "invoke-static {p1, v3}, Ljava/lang/Math;->max(II)I", "move-result p1",
              sample, ":phase13_end_drag", f"invoke-static {{}}, {POLISH}endSliderDrag()V",
              "if-eqz v1, :cond_176")))

    adjust = f"invoke-static {{p0}}, {POLISH}adjustTradeSliderTouchX(I)I"
    down = f"invoke-static {{p3, p0}}, {desk}->sliderAt({layout}I)I"
    move = f"invoke-static {{p2, p0}}, {desk}->sliderAt({layout}I)I"
    # Mirror sliderAt's unlimited position. v0/v1 are dead on this branch.
    patch("TradeDesk400", "touchDown(IIII)V", (
        block(down),
        block(f"sget-object v0, {desk}->snap:{snap}",
              f"iget v1, v0, {snap}->budgetMax:I", "add-int/lit8 v1, v1, 0x1",
              f"iget v0, v0, {snap}->budget:I", "if-gez v0, :phase13_center",
              "move v0, v1", ":phase13_center",
              f"invoke-virtual {{p3, v0, v1}}, {layout}->sliderCenter(II)I",
              "move-result v0", f"invoke-virtual {{p3}}, {layout}->sliderKnobW()I",
              "move-result v1", "shr-int/lit8 v1, v1, 0x1",
              f"invoke-static {{p0, v0, v1}}, {POLISH}beginTradeSliderDrag(III)V",
              adjust, "move-result p0", down)))
    patch("TradeDesk400", "touchMove(III)V", (
        block(move), block(adjust, "move-result p0", move)))
    # Capture adjusted X before resetTouch clears the offset.
    reset = f"invoke-static {{}}, {desk}->resetTouch()V"
    patch("TradeDesk400", "touchUp(IIII)V",
          (block(reset), block("if-eqz v0, :phase13_reset_touch", adjust,
                               "move-result p0", ":phase13_reset_touch", reset)))
    patch("TradeDesk400", "resetTouch()V", (
        block(".registers 1"),
        block(".registers 1", f"invoke-static {{}}, {POLISH}endTradeSliderDrag()V")))
    patch("Menu_InGame_ProvinceAction", "updateLanguage()V",
          ('const-string v2, "More"', 'const-string v2, "Build"'))


def patch_phase14_subclasses_and_trade_drag(root):
    slider = P + "Slider;"
    desk = P + "TradeDesk400;->"
    layout = P + "TradeDeskLayout400$Layout;->"
    seller = P + "TradeDeskData400$Seller;"
    string = "Ljava/lang/String;"

    def block(*lines):
        return "\n\n".join("    " + line for line in lines)

    draw = re.compile(r"^\.method [^\n]* (?:draw|drawSliderBG)\([^\n]*\n.*?^\.end method", re.M | re.S)
    read = re.compile(r"^    iget ([vp]\d+), ([vp]\d+), " + re.escape(slider + "->iCurrentPosX:I")
                      + r"(?!\s+invoke-static [^\n]*->getSmoothSliderPosX\()", re.M)

    def smooth(match):
        dest, receiver = match.groups()
        return match.group() + "\n\n" + block(
            f"invoke-static {{{receiver}, {dest}}}, {POLISH}getSmoothSliderPosX({slider}I)I",
            f"move-result {dest}")

    def guard(body):
        if ":phase14_refresh" in body:
            return body
        body = body.replace(".registers 2", ".registers 4")
        update = f"invoke-super {{p0, p1}}, {slider}->updateSlider(I)V"
        current = f"invoke-virtual {{p0}}, {slider}->getCurrent()I"
        return once(body, block(update), block(
            current, "move-result v0", update, "if-ltz p1, :phase14_refresh",
            current, "move-result v1", "if-ne v0, v1, :phase14_refresh",
            "return-void", ":phase14_refresh"))

    def subclass(text):
        return draw.sub(lambda m: read.sub(smooth, m.group()), text)

    for suffix in (
        "Age", "BG_CNG", "CrossTheBorder", "Defensive", "FlagAction", "FlagAction_Clear",
        "FlagAction_Clear_Flag", "FlagAction_Clear_Flag_Tribute", "FlagAction_Date",
        "FlagAction_Gold", "FlagAction_Military", "FlagAction_Taxes", "Guarantee",
        "MilitartAccess", "Pact", "Relations", "Relations2", "Truce",
    ):
        name = "Slider_" + suffix
        edit(root, name, subclass)
        if suffix in ("FlagAction_Date", "CrossTheBorder"):
            edit(root, name, lambda text: method(text, "updateSlider(I)V", guard))

    # Both paths resolve the absolute row in v0 against the current seller list.
    def lookup(fail):
        return (
            f"if-ltz v0, {fail}", f"sget-object v1, {desk}sellers:Ljava/util/List;",
            "invoke-interface {v1}, Ljava/util/List;->size()I", "move-result v2",
            f"if-ge v0, v2, {fail}",
            "invoke-interface {v1, v0}, Ljava/util/List;->get(I)Ljava/lang/Object;",
            "move-result-object v1", f"check-cast v1, {seller}", f"if-eqz v1, {fail}")

    def down(body):
        if "->beginTradeSellerDrag(" in body:
            return body
        # The existing pressed, scrollbar and inList checks precede this branch.
        body = once(body, ".registers 6", ".registers 12")
        anchor = f".line 429\n    sput-boolean p2, {desk}listDrag:Z"
        return once(body, block(anchor), block(
            anchor, f"sget v6, {desk}downX:I", "move v7, p1",
            f"iget v0, p3, {layout}tableX:I", f"iget v1, p3, {layout}rowW:I",
            "add-int/2addr v0, v1", "if-ge v6, v0, :phase14_done",
            f"iget v0, p3, {layout}listY:I", "sub-int v0, v7, v0",
            f"iget v1, p3, {layout}rowStep:I", "if-lez v1, :phase14_done",
            "rem-int v2, v0, v1", f"iget v3, p3, {layout}rowH:I",
            "if-ge v2, v3, :phase14_done", "div-int/2addr v0, v1",
            f"iget v1, p3, {layout}visibleRows:I", "if-ge v0, v1, :phase14_done",
            f"iget v1, p3, {layout}firstRow:I", "add-int/2addr v0, v1",
            *lookup(":phase14_done"),
            f"iget-object v2, v1, {seller}->key:{string}", f"sget v3, {desk}tab:I",
            f"iget v4, v1, {seller}->mine:I", f"iget-boolean v5, v1, {seller}->canPlus:Z",
            f"iget v1, v1, {seller}->civ:I",
            f"invoke-static/range {{v0 .. v7}}, {POLISH}beginTradeSellerDrag(II{string}IIZII)V",
            ":phase14_done"))

    def move(body):
        if "->moveTradeSellerDrag(" in body:
            return body
        anchor = f"sget-boolean v2, {desk}dragged:Z"
        return once(body, block(anchor), block(
            f"invoke-static {{p0, p1}}, {POLISH}moveTradeSellerDrag(II)I", "move-result v2",
            "if-eqz v2, :phase14_scroll", "if-eq v2, v1, :phase14_pending",
            f"sput-boolean v1, {desk}dragged:Z", "const/4 v2, 0x0",
            f"sput-boolean v2, {desk}listDrag:Z", f"invoke-static {{}}, {desk}redraw()V",
            ":phase14_pending", "return-void", ":phase14_scroll", anchor))

    def up(body):
        if "->isTradeSellerDragHorizontal(" in body:
            return body
        anchor = f"sget-boolean p2, {desk}dragged:Z"
        reset = f"invoke-static {{}}, {desk}resetTouch()V"
        get = f"invoke-static {{}}, {POLISH}getTradeSellerDrag"
        return once(body, block(anchor), block(
            f"invoke-static {{}}, {POLISH}isTradeSellerDragHorizontal()Z",
            "move-result v0", "if-eqz v0, :phase14_legacy",
            get + "Tab()I", "move-result v0", f"sget v1, {desk}tab:I",
            "if-ne v0, v1, :phase14_cancel", get + "Row()I", "move-result v0",
            *lookup(":phase14_cancel"),
            get + "Civ()I", "move-result v2", f"iget v3, v1, {seller}->civ:I",
            "if-ne v2, v3, :phase14_cancel", get + "Key()" + string, "move-result-object v2",
            f"iget-object v3, v1, {seller}->key:{string}",
            "if-eq v2, v3, :phase14_key_ok", "if-eqz v2, :phase14_cancel",
            "invoke-virtual {v2, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z",
            "move-result v2", "if-eqz v2, :phase14_cancel", ":phase14_key_ok",
            get + "StartLots()I", "move-result v2", f"iget v3, v1, {seller}->mine:I",
            "if-ne v2, v3, :phase14_cancel", get + "PreviewLots()I", "move-result v3",
            "sub-int/2addr v3, v2", reset, "if-eqz v3, :phase14_return",
            f"invoke-static {{v1, v3}}, {desk}setLots({seller}I)Z",
            ":phase14_return", "return-void", ":phase14_cancel", reset, "return-void",
            ":phase14_legacy", anchor))

    def reset_touch(body):
        if "->endTradeSellerDrag(" in body:
            return body
        return once(body, block(".registers 1"), block(
            ".registers 1", f"invoke-static {{}}, {POLISH}endTradeSellerDrag()V"))

    def trade(text):
        for signature, change in (("touchDown(IIII)V", down), ("touchMove(III)V", move),
                                  ("touchUp(IIII)V", up), ("resetTouch()V", reset_touch)):
            # The added branches can put the original exit beyond an 8-bit goto.
            text = method(text, signature, lambda body: change(body).replace("goto :", "goto/16 :"))
        return text

    edit(root, "TradeDesk400", trade)


def patch_phase15_hoi4_shortcuts(root):
    def hold_tick(body):
        old = "    const-wide/16 v2, 0x5f\n\n    div-long/2addr p3, v2"
        new = old.replace("0x5f", "0x32")
        return body if new in body else once(body, old, new)

    edit(root, "Touch397s", lambda text: method(text, "allocation(IIIJ)I", hold_tick))

    def reorder(text, registers, register, hook):
        init = (f"    invoke-virtual/range {{{registers}}}, {MENU}->initMenu("
                f"{P}SliderMenuTitle;IIIILjava/util/List;ZZ)V")
        call = f"    invoke-static {{{register}}}, {POLISH}{hook}(Ljava/util/List;)V"
        return text if call in text else once(text, init, call + "\n\n" + init)

    edit(root, "Menu_InGame_FlagAction_Budget", lambda text: reorder(
        text, "v3 .. v11", "v9", "reorderBudgetMenuElements"))
    edit(root, "Menu_InGame_MapModes", lambda text: reorder(
        text, "v2 .. v10", "v0", "reorderMapModesElements"))
    edit(root, "Menu_InGame_Build", lambda text: reorder(
        text, "v1 .. v9", "v7", "reorderBuildMenuElements"))


def patch_phase16_final_legacy_banners(root):
    fading = ("War", "AllianceInfo", "CapitalMoved", "CityFounded", "GameSaved",
              "VassalReleased")
    hook = f"{POLISH}drawLegacyBannerRectAlpha({BATCH}IIIIF)V"

    def banner(body, name):
        fade = name in fading
        rto = name == "RTO_Bot2"
        first = 1 if fade else 0
        getter = f"invoke-virtual {{p0}}, {MENU}->" if rto else (
            f"invoke-direct {{p0}}, {P}Menu_InGame_{name};->")
        lines = [f"move-object/from16 v{first}, p1"]
        for i, field in enumerate(("PosX", "PosY", "Width", "Height"), 1):
            reg = f"v{first + i}"
            lines.extend((f"{getter}get{field}{'' if rto else '2'}()I", f"move-result {reg}"))
            if i <= 2:
                lines.append(f"add-int {reg}, {reg}, p{i + 1}")
        lines.append("move v6, v8" if fade else "const/high16 v5, 0x3f800000    # 1.0f")
        lines.append(f"invoke-static/range {{v{first} .. v{first + 5}}}, {hook}")
        if fade:
            # The foreground still uses these values from the old background.
            lines.extend(("const/high16 v9, 0x3f800000    # 1.0f",
                          "mul-float v10, v8, v9", "const/4 v11, 0x1"))
        elif name == "Uncolonized_BorderOrArmy":
            lines.append("const v1, 0x3f266666    # 0.65f")
        replacement = "    " + "\n\n    ".join(lines)
        if replacement in body:
            return body

        if rto:
            start = body.index(f"    sget v0, {P}Images;->new_game_box:I")
            last = f"{P}Image;->draw({BATCH}III)V"
            anchor = start
        else:
            color = "v1" if fade else "p4"
            start = body.index(f"    new-instance {color}, Lcom/badlogic/gdx/graphics/Color;")
            anchor = body.rindex(f"{P}Images;->line_32_off1:I", start)
            last = f"{P}Image;->draw({BATCH}IIII)V"
        end = body.index(last, anchor) + len(last)
        return once(body, body[start:end], replacement)

    for name in (*fading, "Uncolonized_BorderOrArmy", "UncolonizedJust", "RTO_Bot2"):
        edit(root, "Menu_InGame_" + name,
             lambda text, name=name: method(text, DRAW, lambda body: banner(body, name)))


def patch_phase17_outliner_and_hud_polish(root):
    def outliner(body):
        store_y = f"    sput v4, {P}Outline340;->y:I"
        clamp = f"    invoke-static {{v4, v6}}, {POLISH}clampOutlinerY(II)I"
        if clamp not in body:
            # The original tab setup loads v6 only after y is stored.
            height = f"    sget v6, {P}Outline340;->h:I"
            body = once(body, store_y, f"{height}\n\n{clamp}\n\n    move-result v4\n\n{store_y}")

        tab = (f"    invoke-static/range {{v2 .. v8}}, {P}CommandHud326;->tab("
               f"{BATCH}IIII{COLOR}Ljava/lang/String;)V")
        trim = f"    invoke-static/range {{v2 .. v6}}, {POLISH}drawOutlinerTabTrim({BATCH}IIII)V"
        return body if trim in body else once(body, tab, tab + "\n\n" + trim)

    edit(root, "Outline340", lambda text: method(text, f"draw({BATCH})V", outliner))


def patch_phase18_simplified_land_warfare(root):
    def block(*lines):
        return "\n\n".join("    " + line for line in lines)

    def patch(name, signature, *changes):
        def transform(body):
            for old, new in changes:
                if new in body:
                    continue
                # Baksmali renumbers labels. Repeated targets must still agree.
                labels = {}

                def match_label(match):
                    label = match.group()
                    if label in labels:
                        return rf"(?P={labels[label]})"
                    name = labels[label] = f"target{len(labels)}"
                    return rf"(?P<{name}>:\w+)\b"

                pattern = re.sub(r":(?:cond|phase18)_\w+", match_label, re.escape(new))
                if not re.search(pattern, body):
                    body = once(body, old, new)
            return body

        edit(root, name, lambda text: method(text, signature, transform))

    bounds = P + "FormationDockUi$Bounds;"
    reset = f"sput-object v10, {P}Command376;->drawn:{bounds}"
    patch("Command376", f"static draw({BATCH})V",
          (block(reset), block(reset, "return-void")))
    for name in ("down", "move", "pinch", "up"):
        signature = name + ("()Z" if name == "pinch" else "(III)Z")
        args = "" if name == "pinch" else "p0, p1, p2"
        pick = block(f"invoke-static {{{args}}}, {P}Pick368;->{signature}", "move-result v0")
        patch("Command376", "static " + signature, (pick, pick + "\n\n    return v0"))

    # Army379 falls back to its normal command hint for an empty group name.
    empty = 'const-string v1, ""'
    patch("GroupStrip379a", "static groupName(J)Ljava/lang/String;",
          (block(empty), block(empty, "return-object v1")))
    group = (f"invoke-static {{v12, v0, v1}}, {P}Command375;->groupOfArmy("
             f"{P}Command375$State;J){P}Command375$Group;")
    patch("Army378Detail", f"static draw({BATCH}JI)V",
          (block(group, "move-result-object v12", "new-instance v14, Ljava/lang/StringBuilder;"),
           block("const/4 v12, 0x0", "new-instance v14, Ljava/lang/StringBuilder;")))

    # Lambda7 -> lambda$5 runs v2.get(index) directly. Remove both parallel
    # entries and retain only the roster pair from Command375.dock.
    create = P + "FormationDockUi$$ExternalSyntheticLambda4;"
    add = "Ljava/util/List;->add(Ljava/lang/Object;)Z"
    page = "if-lez p1, :cond_39"
    patch("FormationDockUi", f"private static showGroups({bounds}I)V",
          (block("if-lt v3, v0, :cond_59", r'const-string v3, "+ \u65b0\u96c6\u56e2\u519b"',
                 f"invoke-interface {{v1, v3}}, {add}", f"new-instance v3, {create}",
                 f"invoke-direct {{v3}}, {create}-><init>()V", f"invoke-interface {{v2, v3}}, {add}", page),
           block("if-lt v3, v0, :cond_59", page)),
          (block(f"invoke-static {{v1, v2}}, {P}Command375;->dock(Ljava/util/List;Ljava/util/List;)V"),
           block(r'const-string v3, "\u5c06\u9886\u540d\u518c \u203a"',
                 f"invoke-interface {{v1, v3}}, {add}", f"new-instance v3, {P}Command375$2;",
                 f"invoke-direct {{v3}}, {P}Command375$2;-><init>()V",
                 f"invoke-interface {{v2, v3}}, {add}")))

    # In command view, Details at index 0 replaces the space taken by
    # Disband at SlotStrip.count()-1. Return keeps its original desk ID.
    army = P + "Army378;->"
    extra = f"sget v3, {army}extra:I"
    key = f"invoke-static {{p0}}, {army}actionKey(I)I"
    mapped = block(key, "move-result p0")
    patch("Army378", "static actionKey(I)I",
          (block("sub-int/2addr p0, v0", "return p0"),
           block("sub-int/2addr p0, v0", "if-eqz v0, :phase18_key",
                 f"invoke-static {{}}, {P}SlotStrip;->count()I", "move-result v0",
                 "add-int/lit8 v0, v0, -0x1", "if-lt p0, v0, :phase18_key",
                 "add-int/lit8 p0, p0, 0x1", ":phase18_key\n    return p0")))
    patch("Army378", "static prepareDesk()V",
          (block("move-result v1", extra, "add-int/2addr v1, v3", "if-lt v1, v2, :cond_159"),
           block("move-result v1", "if-lt v1, v2, :cond_159")),
          (block("sub-int v4, v3, v4"),
           block(f"invoke-static {{v3}}, {army}actionKey(I)I", "move-result v4")))
    for signature in ("static actionLabel(I)Ljava/lang/String;", "private static lit(I)Z"):
        patch("Army378", signature,
              (block(f"sget v0, {army}extra:I", "sub-int/2addr p0, v0"), mapped))
    patch("Army378", "static tap(I)V", (block("sub-int/2addr p0, v0"), mapped))


def patch_phase19_focus_and_research_ui(root):
    focus = P + "Focus398f"
    node = P + "FocusTrees$Node;"
    panel = P + "FocusTrees$Panel;"
    state = P + "Research$State;"
    research = P + "Research;->"
    accent = f"invoke-static/range {{v2 .. v12}}, {P}UiPolish399b;->cardAccent({BATCH}IIIIIIIIII)V"
    button = f"drawButtonBG({BATCH}IIZ)V"

    def background(body):
        chrome = f"{POLISH}drawFocusNodeChrome({BATCH}IIIIIFZ)V"
        if chrome in body:
            return body
        # At the original accent call v8 is percent, v9..v12 are the clip bounds.
        # Keep those intact until contains succeeds. v22/v23 hold panel/model.
        return once(body, accent, f"""invoke-virtual {{v13, v3, v4, v5, v6}}, {focus}$Clip;->contains(IIII)Z
    move-result v14
    if-eqz v14, :phase19_clipped

    if-nez v7, :phase19_state
    move-object/from16 v10, v22
    iget v10, v10, {panel}->cid:I
    iget-object v11, v0, {focus}$Item;->n:{node}
    invoke-static {{v10, v11}}, {LIVE}panelIsExcluded(I{node})Z
    move-result v10
    if-eqz v10, :phase19_state
    const/4 v7, 0x4

    :phase19_state
    int-to-float v8, v8
    const/high16 v10, 0x42c80000
    div-float/2addr v8, v10
    move-object/from16 v10, v23
    iget-object v10, v10, {focus}$Model;->selected:{focus}$Item;
    const/4 v9, 0x0
    if-ne v0, v10, :phase19_draw
    const/4 v9, 0x1

    :phase19_draw
    invoke-static/range {{v2 .. v9}}, {chrome}
    goto :phase19_reset

    :phase19_clipped
    {accent}

    :phase19_reset""")

    def lines(body):
        for old, new, count in (("BRIGHT", "GOLD", 2), ("ROSE", "RED", 1)):
            load = f"sget-object v6, {focus};->"
            before, after = (f"{load}{color}:{COLOR}" for color in (old, new))
            if body.count(before) + body.count(after) != count:
                raise ValueError("Unexpected Focus398f.lines connector loads for " + old)
            body = body.replace(before, after)
        return body

    def patch_focus(text):
        text = method(text, f"background({P}FocusTrees$NodeCard;{BATCH}IIZ)V", background)
        return method(text, f"lines({panel}{BATCH}II)V", lines)

    def slot(body):
        chrome = f"{POLISH}drawResearchSlotBlueprintChrome({BATCH}IIIIZZF)V"
        if chrome in body:
            return body
        body = once(body, ".registers 5", ".registers 13")
        element = P + "MenuElement;"
        card = f"invoke-static {{p0, p1, p2, p3, p4}}, {P}AdaptiveUi$Theme;->card({element}{BATCH}IIZ)V"
        # Mirror ResearchUi.header's cursor lookup before filling v0..v4 with geometry.
        body = once(body, "const/4 p4, 0x0", """const/4 v5, 0x0
    const/4 v6, 0x1
    const/4 v7, 0x0""")
        return once(body, card, f"""iget-object v0, p0, {P}TechView$Panel$3;->this$1:{P}TechView$Panel;
    if-eqz v0, :phase19_slot
    iget v0, v0, {P}TechView$Panel;->cid:I
    invoke-static {{v0}}, {research}state(I){state}
    move-result-object v0
    if-eqz v0, :phase19_slot
    invoke-static {{v0}}, {research}slot({state})I
    move-result v1
    if-ltz v1, :phase19_slot
    iget-object v2, v0, {state}->running:[Ljava/lang/String;
    if-eqz v2, :phase19_slot
    array-length v3, v2
    if-ge v1, v3, :phase19_slot
    aget-object v1, v2, v1
    if-eqz v1, :phase19_slot
    sget-object v2, {research}catalog:Ljava/util/Map;
    if-eqz v2, :phase19_slot
    invoke-interface {{v2, v1}}, Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v2
    check-cast v2, {P}Research$Project;
    if-eqz v2, :phase19_slot
    const/4 v5, 0x1
    const/4 v6, 0x0
    iget-object v2, v2, {P}Research$Project;->n:{node}
    if-eqz v2, :phase19_slot
    iget v2, v2, {node}->turns:I
    if-lez v2, :phase19_slot
    iget-object v3, v0, {state}->progress:Ljava/util/Map;
    if-eqz v3, :phase19_slot
    invoke-static {{v0, v1}}, {research}progress({state}Ljava/lang/String;)D
    move-result-wide v3
    double-to-float v7, v3
    int-to-float v2, v2
    div-float/2addr v7, v2

    :phase19_slot
    move-object v0, p1
    invoke-virtual {{p0}}, {element}->getPosX()I
    move-result v1
    add-int/2addr v1, p2
    invoke-virtual {{p0}}, {element}->getPosY()I
    move-result v2
    add-int/2addr v2, p3
    invoke-virtual {{p0}}, {element}->getWidth()I
    move-result v3
    invoke-virtual {{p0}}, {element}->getHeight()I
    move-result v4
    invoke-static/range {{v0 .. v7}}, {chrome}""")

    def node_accent(body):
        call = f"invoke-static/range {{v2 .. v12}}, {POLISH}drawResearchNodeAccent({BATCH}IIIIIIIIII)V"
        return body if call in body else once(body, accent, call)

    edit(root, "Focus398f", patch_focus)
    edit(root, "TechView$Panel$3", lambda text: method(text, button, slot))
    edit(root, "TechView$NodeCard", lambda text: method(text, button, node_accent))


def patch_phase20_combat_ui(root):
    box = f"{P}CombatPanel397q;->box({BATCH}IIII{COLOR})V"
    chrome = f"{POLISH}drawBattleCardChrome({BATCH}IIIII)V"

    def after(anchor, call, setup=""):
        def insert(body):
            if call in body:
                return body
            return once(body, anchor, f"{anchor}\n\n    {setup}{call}")
        return insert

    def panel(text):
        frame = f"invoke-static/range {{v0 .. v5}}, {box}"
        draw = f"invoke-static/range {{v0 .. v5}}, {chrome}"
        text = method(text, f"lambda$0(Ljava/lang/String;{BATCH}IIII)V",
                      after(frame, draw, "const/4 v5, 0x0\n\n    "))
        # p3 is v25, within the 8-bit source field of add-int/lit8.
        text = method(text, f"side({BATCH}{P}CombatPanel397q$Side;ZIIII)V",
                      after(f"invoke-static/range {{v1 .. v6}}, {box}",
                            f"invoke-static/range {{v1 .. v6}}, {chrome}",
                            "add-int/lit8 v6, p3, 0x1\n\n    "))
        return method(text, f"lambda$6(ILjava/lang/String;Ljava/lang/String;{BATCH}IIII)V",
                      after(frame, draw, "const/4 v5, 0x3\n\n    "))

    def bubbles(text):
        background = (f"sget-object v24, {P}BattleBubble397j;->BG_DARK:{COLOR}\n\n"
                      "    move-object/from16 v19, p0\n\n"
                      f"    invoke-static/range {{v19 .. v24}}, {P}IndustryUi$StockCard;->rect({BATCH}IIII{COLOR})V")
        call = f"invoke-static/range {{v19 .. v23}}, {POLISH}drawCombatBubbleFrame({BATCH}IIII)V"
        return method(text, f"drawPlannedBubbles({BATCH}F)V", after(background, call))

    edit(root, "CombatPanel397q", panel)
    edit(root, "BattleBubble397j", bubbles)


def patch_phase21_22_news_war_diplo(root: Path):
    signature = f"draw({BATCH}IIZ)V"
    paper = f"{P}EventPaper282;->"
    layout = f"{P}EventPaperLayout282;"

    def newspaper(body):
        if "drawEventNewspaperFrame" not in body:
            gold = f"sget-object v7, {paper}GOLD:{COLOR}"
            rect = f"invoke-static/range {{v2 .. v7}}, {paper}rect({BATCH}IIII{COLOR})V"
            rules = "\n\n    ".join([
                "add-int/lit8 v4, v11, 0x5",
                "add-int/lit8 v8, v12, -0xa",
                "const/4 v6, 0x1", gold,
                "move-object/from16 v2, p1",
                "move v3, v14", "move v5, v8", rect,
                "add-int/2addr v13, v11",
                "add-int/lit8 v4, v13, -0x6", gold, rect,
            ])
            frame = f"invoke-static {{v10, v0, v11, v12, v13}}, {POLISH}drawEventNewspaperFrame({BATCH}IIII)V"
            body = once(body, rules, frame)

        if "drawEventNewspaperMasthead" not in body:
            # Both picture paths join here. v3/v9 hold the inner x/width,
            # v11 still holds the paper top, and v2/v4/v6 are dead.
            options = (f"iget-object v0, v1, {paper}box:{layout}\n\n"
                       f"    iget v0, v0, {layout}->optionY:I")
            body = once(body, options, "\n\n    ".join([
                f"iget-object v2, v1, {paper}box:{layout}",
                f"iget v4, v2, {layout}->titleY:I",
                "add-int/2addr v4, v11",
                f"iget v6, v2, {layout}->titleH:I",
                f"invoke-static {{v10, v3, v4, v9, v6}}, {POLISH}drawEventNewspaperMasthead({BATCH}IIII)V",
                f"sget-object v2, {COLOR}->WHITE:{COLOR}",
                f"invoke-virtual {{v10, v2}}, {BATCH}->setColor({COLOR})V",
                options,
            ]))
        return body

    edit(root, "EventPaper282", lambda text: method(text, signature, newspaper))

    def overlay(name, chrome, hook):
        def insert(body):
            if hook in body:
                return body
            args = f"({MENU}{BATCH}II)V"
            anchor = chrome + args
            call = f"invoke-static/range {{p0 .. p3}}, {POLISH}{hook}{args}"
            return once(body, anchor, f"{anchor}\n\n    {call}")
        edit(root, name, lambda text: method(text, signature, insert))

    overlay("Menu_InGame_Event", POLISH + "drawLegacyPanelChrome", "drawLegacyEventNewspaperOverlay")
    overlay("Menu_InGame_WarDetails", POLISH + "drawLegacyPanelChrome", "drawWarOverviewChrome")
    overlay("Menu_InGame_CivInfo_Stats_Diplomacy", CHROME + "drawActionsChrome", "drawDiplomacyRelationChrome")


def patch_phase24_25_province_focus_tech(root: Path):
    def reorder(body):
        def payload(order):
            values = "".join(f"        {value:#x}\n" for value in order)
            return f"    .array-data 4\n{values}    .end array-data"

        old = payload([0, 1, 2, 7, 3, 4, 5, 6])
        new = payload([1, 2, 7, 0, 5, 6, 3, 4])
        return body if new in body else once(body, old, new)

    edit(root, "ProvinceBox389", lambda text: method(text, "<clinit>()V", reorder))

    def button_position(text):
        superclass, = re.findall(r"^\.super (L\S+;)$", text, re.M)
        return method(text, "getPosX()I", lambda body: replace_body(body, 2, [
            f"invoke-super {{p0}}, {superclass}->getPosX()I",
            "move-result v0",
            "return v0",
        ]))

    for index in range(4, 8):
        edit(root, f"Menu_InGame_ProvinceAction${index}", button_position)

    node = P + "FocusTrees$Node;"

    def patch_tap(view, kind, eligibility):
        panel = f"{P}{view}$Panel;"
        tap = f"{P}{view}$Panel$11;"
        start = f"{P}{view}$Panel$9;"
        selected = f"{panel}->selectedId:Ljava/lang/String;"

        def run(body):
            # Keep the panel, node and tapped ID live across both checks.
            return replace_body(body, 5, [
                f"iget-object v0, p0, {tap}->this$1:{panel}",
                f"iget-object v1, p0, {tap}->val$n:{node}",
                f"iget-object v2, v1, {node}->id:Ljava/lang/String;",
                f"iget-object v3, v0, {selected}",
                f"invoke-static {{v3, v2}}, {POLISH}check{kind}DoubleTap(Ljava/lang/String;Ljava/lang/String;)Z",
                "move-result v3",
                "if-eqz v3, :select_node",
                f"iget v3, v0, {panel}->cid:I",
                eligibility,
                "move-result v3",
                "if-eqz v3, :select_node",
                f"new-instance v3, {start}",
                f"invoke-direct {{v3, v0, v1}}, {start}-><init>({panel}{node})V",
                f"invoke-virtual {{v3}}, {start}->run()V",
                "return-void",
                ":select_node",
                f"iput-object v2, v0, {selected}",
                f"invoke-virtual {{v0}}, {panel}->rebuild()V",
                "return-void",
            ])

        def clear_on_gesture(body):
            suppress = re.escape(f"iput-boolean v3, v0, {panel}->suppressClick:Z")
            clear = f"invoke-static {{}}, {POLISH}clear{kind}DoubleTap()V"
            # Pinch entry and drag threshold, excluding the pinch-to-drag handoff.
            for anchor in (re.escape(f"iput-boolean v14, v0, {panel}->dragging:Z"),
                           r"if-lez v8, :\S+"):
                pattern = anchor + r"\s+(?:\.line \d+\s+)?" + suppress
                match, = re.finditer(pattern, body)
                end = match.end()
                if not body[end:].lstrip().startswith(clear):
                    body = body[:end] + "\n\n    " + clear + body[end:]
            return body

        edit(root, f"{view}$Panel", lambda text: method(text, "handleTouch()V", clear_on_gesture))
        edit(root, f"{view}$Panel$11", lambda text: method(text, "run()V", run))

    patch_tap("FocusTrees", "Focus", f"invoke-static {{v3, v1}}, {LIVE}panelCanStart(I{node})Z")
    patch_tap("TechView", "Tech", f"invoke-static {{v3, v2}}, {POLISH}canDoubleTapStartTech(ILjava/lang/String;)Z")


def patch_phase27_math_fixes(root: Path):
    slider = P + "Slider;->"
    layout = P + "TradeDeskLayout400$Layout;"
    snap = P + "TradeDeskData400$Snap;"

    def refresh(body):
        call = f"invoke-direct {{p0}}, {slider}updateCurrentPosX()V"
        tail = call + "\n\n    return-void"
        return body if tail in body else once(body, "return-void", tail)

    def patch_slider(text):
        text = method(text, "updateCurrentPosX()V", lambda body: replace_body(body, 5, [
            f"iget v0, p0, {slider}iCurrent:I",
            f"iget v1, p0, {slider}iMin:I",
            f"iget v2, p0, {slider}iMax:I",
            f"invoke-virtual {{p0}}, {P}MenuElement;->getWidth()I",
            "move-result v3",
            f"invoke-static {{v0, v1, v2, v3}}, {POLISH}computeSliderPosX(IIII)I",
            "move-result v0",
            f"iput v0, p0, {slider}iCurrentPosX:I",
            "return-void",
        ]))
        # The rebuilt setters accept longs and clamp them to int fields.
        for signature in ("setMin(J)V", "setMax(J)V"):
            text = method(text, signature, refresh)
        return text

    def slider_at(body):
        # Rounded interior centers can coincide with either track endpoint.
        return replace_body(body, 5, [
            f"sget-object v1, {P}TradeDesk400;->snap:{snap}",
            f"iget v0, v1, {snap}->budgetMax:I",
            "add-int/lit8 v0, v0, 0x1",
            "const/4 v2, 0x0",
            f"invoke-virtual {{p0, v2, v0}}, {layout}->sliderCenter(II)I",
            "move-result v2",
            "if-gt p1, v2, :check_right",
            "const/4 v2, 0x0",
            "return v2",
            ":check_right",
            f"invoke-virtual {{p0, v0, v0}}, {layout}->sliderCenter(II)I",
            "move-result v2",
            "if-lt p1, v2, :interior",
            "return v0",
            ":interior",
            f"iget v1, v1, {snap}->budget:I",
            "if-gez v1, :check_center",
            "move v1, v0",
            ":check_center",
            f"invoke-virtual {{p0, v1, v0}}, {layout}->sliderCenter(II)I",
            "move-result v2",
            "if-ne p1, v2, :position",
            "return v1",
            ":position",
            f"invoke-virtual {{p0, p1, v0}}, {layout}->sliderPosition(II)I",
            "move-result v2",
            "return v2",
        ])

    edit(root, "Slider", patch_slider)
    edit(root, "TradeDesk400", lambda text: method(text, f"sliderAt({layout}I)I", slider_at))


def patch_phase28_night_map_visuals(root: Path):
    def tune(body, constants):
        # Match register and IEEE-754 bits, independent of baksmali comments.
        for reg, old, new, *context in constants:
            originals = old if isinstance(old, tuple) else (old,)
            before = "|".join("0x" + struct.pack(">f", value).hex() for value in originals)
            after = "0x" + struct.pack(">f", new).hex()
            pattern = (rf"(?m)^([ \t]*)const(?:/high16)? v{reg}, ({before}|{after})"
                       r"[ \t]*(?:#.*)?$" + "".join(context))
            matches = list(re.finditer(pattern, body))
            if len(matches) != 1:
                raise ValueError(f"Expected one v{reg} constant {old} or {new} in {body.splitlines()[0]}")
            match = matches[0]
            if match[2] != after:
                opcode = "const/high16" if after.endswith("0000") else "const"
                line = f"{match[1]}{opcode} v{reg}, {after}    # {new}f"
                body = body[:match.start()] + line + body[match.end():]
        return body

    def light(text):
        # FRAG field and the inlined shader must agree with rebuild's CPU path.
        for old, previous, new in (
            ("shadowA=nightAmt*0.38;", "shadowA=nightAmt*0.62;", "shadowA=nightAmt*0.46;"),
            ("vec3(0.006,0.015,0.044)*nightAmt", "vec3(0.009,0.022,0.055)*nightAmt",
             "vec3(0.014,0.028,0.068)*nightAmt"),
        ):
            text = text.replace(previous, new)
            if text.count(old) + text.count(new) != 2:
                raise ValueError(f"Expected two Light397 shader sites for {old}")
            text = text.replace(old, new)
        return method(text, "rebuild(IFFFF)V", lambda body: tune(body, (
            (5, (0.38, 0.62), 0.46), (17, (0.006, 0.009), 0.014),
            (18, (0.015, 0.022), 0.028), (17, (0.044, 0.055), 0.068),
        )))

    def city_lights(body):
        return tune(body, (
            (16, 1.85, 2.0), (17, 0.34, 0.40),
            (16, 1.60, 1.75), (17, 0.25, 0.30),
            (16, 1.38, 1.48), (17, 0.16, 0.19),
            # Another v2 already holds 0.72 earlier in draw.
            (2, 0.62, 0.72, r"(?=\s+const v12, )"), (12, 0.20, 0.28),
            (19, 0.62, 0.69), (21, 0.86, 0.98), (8, 0.84, 0.91),
        ))

    def remove_pre_layout_width(body):
        width = (f"    sget v1, {P}CFG;->PADDING:I\n\n"
                 f"    sget v2, {P}CFG;->BUTTON_WIDTH:I\n\n"
                 f"    invoke-virtual {{p0, v0, v1, v2}}, {MENU}->updateButtonWidth(III)I\n\n")
        layout = (f"    sget v0, {P}CFG;->PADDING:I\n\n"
                  f"    sget v1, {P}CFG;->BUTTON_WIDTH:I\n\n"
                  f"    invoke-static {{p0, v0, v1}}, {P}ProvinceBox389;->layout({MENU}II)V")
        if "->updateButtonWidth(" not in body and body.count(layout) == 1:
            return body
        return once(body, width + layout, layout)

    def inset_planned_accent(body):
        setup = (f"sget-object v24, {P}BattleBubble397j;->PLANNED_ACCENT:{COLOR}\n\n"
                 "    const/16 v23, 0x2\n\n"
                 "    move-object/from16 v19, p0\n\n    ")
        rect = f"invoke-static/range {{v19 .. v24}}, {P}IndustryUi$StockCard;->rect({BATCH}IIII{COLOR})V"
        # Restore the original Y before v4 copies it and plannedBar reads it.
        inset = ("add-int/lit8 v21, v21, 0x2\n\n    " + rect
                 + "\n\n    add-int/lit8 v21, v21, -0x2")
        if setup + inset in body:
            return body
        return once(body, setup + rect, setup + inset)

    city_draw = f"draw({BATCH}Lcom/badlogic/gdx/graphics/Texture;FFFIF)V"
    edit(root, "Province", lambda text: method(
        text, f"draw({BATCH}IIFI)V", lambda body: tune(body, [(1, (255.0, 384.0), 320.0)])))
    edit(root, "Light397", light)
    edit(root, "CityLights399a", lambda text: method(text, city_draw, city_lights))
    edit(root, "Menu_InGame_ProvinceAction", lambda text: method(
        text, "updateLanguage()V", remove_pre_layout_width))
    edit(root, "BattleBubble397j", lambda text: method(
        text, f"drawPlannedBubbles({BATCH}F)V", inset_planned_accent))


def patch_phase31_gameplay_logic_fixes(root: Path):
    def labor(body):
        capacity = f"{P}Kr398g;->capacity(ID)D"
        if capacity in body:
            return body
        return once(body, "    return-wide v0", f"""    invoke-static {{p0, v0, v1}}, {capacity}
    move-result-wide v0
    return-wide v0""")

    state = P + "WarDiplomacyRules$ConferenceState;->"
    payer = state + "dmzPayers:Ljava/util/Map;"
    points = P + "PeaceTreaty_Demands;->iVictoryPointsLeft:I"
    taken = P + "PeaceTreaty_DrawData;->isTaken:I"
    paid = P + "WarDiplomacyRules;->PAID_COSTS:Ljava/util/Map;"
    override = P + "WarDiplomacyRules;->CONTEST_COST_OVERRIDE:Ljava/lang/ThreadLocal;"

    def conference(source):
        # ConferenceState is not Serializable. Keep payer references local to its lifetime.
        if payer in source:
            return source
        field = ".field final manualDmz:Ljava/util/Set;"
        source = once(source, field, ".field final dmzPayers:Ljava/util/Map;\n\n" + field)
        init = f"    iput-object v0, p0, {state}bidCost:Ljava/util/Map;"
        return once(source, init, init + f"""
    new-instance v0, Ljava/util/HashMap;
    invoke-direct {{v0}}, Ljava/util/HashMap;-><init>()V
    iput-object v0, p0, {payer}""")

    def peace(body):
        if payer in body:
            return body
        # v8..v11 are free after computing the counterbid. False returns precede
        # demand/points changes, but adjustedProvinceCost can already write PAID_COSTS.
        start = body.index("    if-eqz v3,", body.index("    invoke-static {p0, v3}, " + P + "WarDiplomacyRules;->findDemands"))
        end = body.index(f"    sget-object v0, {override}", start)
        commit = body[start:end]
        reset = commit.index(f"    iput v0, v2, {taken}")
        commit = commit[:reset] + commit[commit.index(f"    sget-object v0, {paid}"):]
        remove = f"    invoke-virtual {{v3, p1}}, {P}PeaceTreaty_Demands;->removeDemandOnProvince(I)V"
        # A demand for the same beneficiary is already present (add is deduplicated).
        commit = once(commit, remove, f"""    iget v4, v3, {P}PeaceTreaty_Demands;->iCivID:I
    if-eq v4, p2, :phase31_keep_demand
{remove}
    :phase31_keep_demand""")
        success = body.index("    new-instance p0, Ljava/lang/StringBuilder;", end)
        body = body[:start] + f"""    iget v8, v2, {taken}
    sget-object v9, {paid}
    invoke-interface {{v9, p0}}, Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v9
    check-cast v9, Ljava/util/Map;
    invoke-static {{p1}}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
    move-result-object v10
    const/4 v11, 0x0
    if-eqz v9, :phase31_attempt
    invoke-interface {{v9, v10}}, Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v11
    :phase31_attempt
    iput v0, v2, {taken}
    sget-object v4, {override}
    invoke-static {{v7}}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
    move-result-object v0
    invoke-virtual {{v4, v0}}, Ljava/lang/ThreadLocal;->set(Ljava/lang/Object;)V
    :phase31_try
    invoke-virtual {{p0, p1, p2, p3}}, {P}PeaceTreaty_Data;->makeDemand_Province(III)Z
    move-result v0
    :phase31_end
    .catchall {{:phase31_try .. :phase31_end}} :phase31_exception
    invoke-virtual {{v4}}, Ljava/lang/ThreadLocal;->remove()V
    if-nez v0, :phase31_commit
    iput v8, v2, {taken}
    const/4 v0, 0x1
    if-nez v9, :phase31_restore_cost
    sget-object v9, {paid}
    invoke-interface {{v9, p0}}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;
    return v0
    :phase31_restore_cost
    if-nez v11, :phase31_restore_entry
    invoke-interface {{v9, v10}}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;
    return v0
    :phase31_restore_entry
    invoke-interface {{v9, v10, v11}}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    return v0
    :phase31_exception
    move-exception v0
    iput v8, v2, {taken}
    invoke-virtual {{v4}}, Ljava/lang/ThreadLocal;->remove()V
    if-nez v9, :phase31_exception_restore_cost
    sget-object v9, {paid}
    invoke-interface {{v9, p0}}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;
    goto :phase31_rethrow
    :phase31_exception_restore_cost
    if-nez v11, :phase31_exception_restore_entry
    invoke-interface {{v9, v10}}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;
    goto :phase31_rethrow
    :phase31_exception_restore_entry
    invoke-interface {{v9, v10, v11}}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    :phase31_rethrow
    throw v0
    :phase31_commit
{commit}    invoke-virtual {{p0, p1}}, {P}PeaceTreaty_Data;->removeProvincesLeftToTake(I)V
    iput p2, v2, {taken}
""" + body[success:]
        # Remove the displaced catch handler, leaving the normal selection label intact.
        handler = body.index("    move-exception p0", body.index(":phase31_commit"))
        body = body[:body.rindex("\n    :", 0, handler)] + body[body.index("\n    :", handler):]

        # Capture the paying demands object before v1 is reused for the province key.
        dmz = f"    iget-object p2, v1, {state}manualDmz:Ljava/util/Set;"
        body = body.replace(dmz, f"    iget-object v6, v1, {payer}\n" + dmz, 1)
        add = "    invoke-interface {p2, v1}, Ljava/util/Set;->add(Ljava/lang/Object;)Z"
        body = once(body, add, add + """
    invoke-interface {v6, v1, v3}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;""")
        cancel = "    invoke-interface {p2, v1}, Ljava/util/Set;->remove(Ljava/lang/Object;)Z"
        body = once(body, cancel, cancel + f"""
    invoke-interface {{v6, v1}}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v6
    if-eqz v6, :phase31_cancel
    check-cast v6, {P}PeaceTreaty_Demands;
    move-object v3, v6
    :phase31_cancel""")
        annex = "    invoke-interface {p0, v3}, Ljava/util/Set;->remove(Ljava/lang/Object;)Z"
        return once(body, annex, annex + f"""
    move-result v6
    if-eqz v6, :phase31_annex
    iget-object v6, v1, {payer}
    invoke-interface {{v6, v3}}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v6
    check-cast v6, {P}PeaceTreaty_Demands;
    if-eqz v6, :phase31_annex
    iget v7, v2, {P}PeaceTreaty_DrawData;->iProvinceValue:I
    div-int/lit8 v7, v7, 0x5
    invoke-static {{v5, v7}}, Ljava/lang/Math;->max(II)I
    move-result v7
    iget v8, v6, {points}
    add-int/2addr v8, v7
    iput v8, v6, {points}
    :phase31_annex""")

    def occupation(body):
        sanitize = POLISH + "sanitizePercent(D)D"
        if sanitize in body:
            return body
        # Sanitize resistance before it also feeds the compliance delta.
        resistance = "    add-float/2addr v1, v2"
        body = once(body, resistance, resistance + f"""
    float-to-double v7, v1
    invoke-static {{v7, v8}}, {sanitize}
    move-result-wide v7
    double-to-float v1, v7""")
        start = body.index("    const/high16 v7, 0x42c80000", body.index("    add-float/2addr v2, v7"))
        end = body.index(f"    iput v1, v9, {P}Save_Provinces_GameData;->occComply340:F", start)
        body = body[:start] + f"""    iput v1, v9, {P}Save_Provinces_GameData;->occResist340:F
    float-to-double v7, v2
    invoke-static {{v7, v8}}, {sanitize}
    move-result-wide v7
    double-to-float v1, v7
""" + body[end:]
        revolt = f"    invoke-static {{v0, v11}}, {P}Occ340;->revolt({P}Province;I)V"
        jump = body.index("    goto ", body.index(revolt))
        return once(body, revolt, revolt + f"""
    invoke-virtual {{v0}}, {P}Province;->getCivID()I
    move-result v1
    if-eq v1, v10, {body[jump:].split()[1]}""")

    def plan(body):
        active = "已更新战线；执行中".encode("unicode_escape").decode()
        previous = "已更新战线；已启动".encode("unicode_escape").decode()
        if previous in body:
            return once(body, previous, active)
        if active in body:
            return body
        idle = "已更新战线；点击启动即可".encode("unicode_escape").decode()
        anchor = f'    const-string v2, "{idle}"'
        return once(body, anchor, f"""    iget-boolean v3, v1, {P}BattlePlans$Plan;->enabled:Z
    if-eqz v3, :phase31_idle
    const-string v2, "{active}"
    goto :phase31_status
    :phase31_idle
{anchor}
    :phase31_status""")

    edit(root, "CampaignTrade", lambda s: method(s, "baseLabor(I)D", labor))
    edit(root, "WarDiplomacyRules$ConferenceState", conference)
    edit(root, "WarDiplomacyRules", lambda s: method(s, f"handlePeaceTap({P}PeaceTreaty_Data;III)Z", peace))
    signature = f"province({P}Game;ILjava/util/Map;Ljava/util/Map;Ljava/util/Map;I)V"
    edit(root, "Occ340", lambda s: method(s, signature, occupation))
    edit(root, "BattlePlans", lambda s: method(s, "finish398v(Z)V", plan))


def patch_phase27_data_fixes(root: Path):
    """Reapply after Pass 2 restores BoardData400 and DipData400."""
    labor = P + "IndustryRules$Labor;"
    card = P + "BoardLayout400$Card;"

    def civilian(body):
        # Both the denominator and the displayed total already include consumer labor.
        for total, consumer, following in (
            ("v1", "v3", "const-wide v3,"),
            ("v8", "v10", f"invoke-static {{v8, v9}}, {P}BoardData400;->num(D)"),
        ):
            load = f"iget-wide {total}, p1, {labor}->total:D"
            extra = (f"\n\n    iget-wide {consumer}, p1, {labor}->consumer:D"
                     f"\n\n    add-double/2addr {total}, {consumer}")
            tail = "\n\n    " + following
            if load + tail not in body:
                body = once(body, load + extra + tail, load + tail)
        return body

    def stocks(body):
        value = (f"invoke-static {{p0}}, {POLISH}formatOccupiedProductivity(I)Ljava/lang/String;"
                 "\n\n    move-result-object v4")
        return body if value in body else once(body, 'const-string v4, "40%"', value)

    def board(text):
        text = method(text, f"civilian(I{labor}){card}", civilian)
        return method(text, f"stocks(I){card}", stocks)

    def tenths(body):
        return replace_body(body, 1, [
            f"invoke-static {{p0}}, {POLISH}formatDipTenths(I)Ljava/lang/String;",
            "move-result-object p0",
            "return-object p0",
        ])

    edit(root, "BoardData400", board)
    edit(root, "DipData400", lambda text: method(text, "tenths(I)Ljava/lang/String;", tenths))


def apply(tree, sources=None):
    root = tree / PACKAGE
    edit(root, "SliderMenu", slider_menu_scroll_helper)
    edit(root, "Menu_InGame_CivInfo", header_chrome)
    edit(root, "Menu_InGame_CivInfo", great_power_badge)
    edit(root, "Menu_InGame_CivInfo_Stats", stats_chrome)
    edit(root, "FocusBadge", focus_badge)
    edit(root, "Menu_InGame_CivInfo_Stats_Actions", actions_chrome)
    edit(root, "Menu_InGame_CivInfo_Stats_Diplomacy", actions_chrome)
    edit(root, "Menu_InGame_CivInfo_Stats_Opinions", actions_chrome)
    edit(root, "AdaptiveUi", adaptive_ui_civinfo_isolation)
    edit(root, "Menu_InGame_CivInfo_Stats_DiploActions", tab_bar_hooks)
    for slot in range(2):
        edit(root, f"Menu_InGame_CivInfo_Stats_DiploActions${slot + 1}",
             lambda text, slot=slot: tab_hover_hook(text, slot))
    edit(root, "Menu_InGame_CivInfo_Stats_Diplomacy", diplomacy_action_close)
    for section, number in (("Diplomacy", 9), ("Decisions", 13)):
        owner = f"Menu_InGame_CivInfo_Stats_{section}"
        edit(root, f"{owner}${number}", lambda text, owner=owner: hide_redundant_title(text, owner))
    edit(root, "MenuManager", civ_info_tabs_sync)
    edit(root, "MenuManager", spirit_panel_hooks)
    for owner in ("MenuManager", "Hoi4Hud", "HudInput399s", "OrderMenu"):
        edit(root, owner, lambda text, owner=owner: modal_guard_hooks(text, owner))
    edit(root, "Dept314", dept314_alert_labels)
    edit(root, "PartyChart", lambda text: public_in_package(text, ("displayShares", "texture", "familyName")))
    edit(root, "PartyChart", party_chart_focus_tap)
    edit(root, "PartyChart", lambda text: method(text, f"details({P}Game;I)V",
                                                lambda body: replace_body(body, 2, [
        f"invoke-static {{p0, p1}}, {PARTY_PANEL}open({P}Game;I)V",
        "return-void",
    ])))
    edit(root, "FocusTrees$Panel", focus_panel_fog)
    edit(root, "FocusTrees$Panel$9", focus_panel_start_guard)
    edit(root, "Focus398f", focus398f_fog)
    edit(root, "Menu_InGame_CivInfo_Stats", politics_card)
    edit(root, "Menu_InGame_CivInfo_Stats", politics_height)
    edit(root, "DeputyButton", deputy_position)
    edit(root, "Menu_InGame_CivInfo_Stats_Diplomacy", diplomacy_layout)
    edit(root, "Menu_InGame_CivInfo_Stats_Decisions", decisions_layout)
    for section in ("Decisions", "Actions", "Opinions"):
        edit(root, f"Menu_InGame_CivInfo_Stats_{section}", minimap_clearance)
    edit(root, "IntelMetricLayout", intel_label)
    edit(root, "DiplomaticIntel", lambda text: public_in_package(
        text, ("sourceVisible", "viewer", "snapshot", "exact", "observedTurn", "metric"),
    ))
    edit(root, "DiplomaticIntel", lambda text: method(text, f"details({MENU})V",
                                                     lambda body: replace_body(body, 1, [
        f"invoke-static {{p0}}, {INTEL_PANEL}open({MENU})V",
        "return-void",
    ])))
    edit(root, "DiplomaticIntel$IntelCard", intel_value)
    edit(root, "Button_Diplo_Actions", lambda text: diplo_tab_bg(text, opinions_selected=False))
    edit(root, "Button_Diplo_Opinions", lambda text: diplo_tab_bg(text, opinions_selected=True))
    edit(root, "Button_Diplomacy_Action", action_button_style)
    edit(root, "Button_Diplomacy_Opinion", opinion_row_style)
    edit(root, "ProvinceResources279", province_resources_bar)
    edit(root, "Alert352", lambda text: alert_strip_width(text, legacy=True))
    edit(root, "Alert397x", lambda text: alert_strip_width(text, legacy=False))
    edit(root, "CampaignWindow$Bounds", campaign_bounds)
    edit(root, "PolicyCards$Page", compact_policy_back_row)
    edit(root, "Menu_InGame_ProvinceInfo", province_bar_chrome)
    edit(root, "Menu_InGame_FlagAction", flag_action_chrome)
    edit(root, "Menu_InGame_WarDetails", war_details_chrome)
    legacy_chrome_phase_two(root)
    edit(root, "CFG", lambda text: method(text, "frontTextWidth(Ljava/lang/String;)I",
                                        lambda body: normalize_before(
        body, f"    invoke-static {{}}, {P}TextMetrics;->layout()Lcom/badlogic/gdx/graphics/g2d/GlyphLayout;\n",
        "p0",
    )))
    edit(root, "UiLayout", ui_layout_hooks)
    edit(root, "ResourceUi", lambda text: method(text, "display(Ljava/lang/String;)Ljava/lang/String;",
                                               lambda body: normalize_before(body, "    return-object p0\n", "p0")))
    for slot, extra in ((5, 0), (6, 1)):
        edit(root, f"Menu_InGame${slot}", lambda text, extra=extra: top_hud_button(text, extra))
    edit(root, "CampaignWindow$Header", lambda text: method(text, "draw" + SLOT_ARGS,
                                                           lambda body: replace_body(body, 7, [
        f"invoke-static/range {{p0 .. p6}}, {POLISH}drawModalHeader({P}SliderMenuTitle;{BATCH}IIIIZ)V",
        "return-void",
    ])))
    edit(root, "CampaignWindow$PageButton", lambda text: method(text, BUTTON_BG,
                                                               lambda body: replace_body(body, 12, [
        "move-object v0, p0",
        "move-object v1, p1",
        "move v2, p2",
        "move v3, p3",
        "move v4, p4",
        f"iget-boolean v5, p0, {P}CampaignWindow$PageButton;->selected:Z",
        f"iget-boolean v6, p0, {P}CampaignWindow$PageButton;->caution:Z",
        f"invoke-static/range {{v0 .. v6}}, {POLISH}drawPageButtonBG({P}MenuElement;{BATCH}IIZZZ)V",
        "return-void",
    ])))
    edit(root, "AdaptiveUi$Theme", lambda text: method(text, f"card({P}MenuElement;{BATCH}IIZ)V",
                                                      lambda body: replace_body(body, 5, [
        f"invoke-static {DRAW_REGISTERS}, {POLISH}drawModalRowBG({P}MenuElement;{BATCH}IIZ)V",
        "return-void",
    ])))
    if sources is not None:
        font(root, sources)
    hoi4_phase_three(root)
    patch_hoi4_command_bar(root)
    patch_phase8_unify_and_hoi4_ux(root)
    patch_phase9_submenu_palettes(root)
    patch_phase10_chrome_and_polish(root)
    patch_phase11_hoi4_signature_ui(root)
    patch_phase12_hoi4_operation_logic(root)
    patch_phase13_silky_sliders_and_flattening(root)
    patch_phase14_subclasses_and_trade_drag(root)
    patch_phase15_hoi4_shortcuts(root)
    patch_phase16_final_legacy_banners(root)
    patch_phase17_outliner_and_hud_polish(root)
    patch_phase18_simplified_land_warfare(root)
    patch_phase19_focus_and_research_ui(root)
    patch_phase20_combat_ui(root)
    patch_phase21_22_news_war_diplo(root)
    patch_phase24_25_province_focus_tech(root)
    patch_phase27_math_fixes(root)
    patch_phase28_night_map_visuals(root)
    patch_phase31_gameplay_logic_fixes(root)
    patch_phase32_ai_fixes(root)
    patch_phase33_hoi4_top_hud(root)
    patch_phase36_interaction_polish(root)
    patch_phase37_hoi4_map_and_chrome(root)
    patch_phase38_decisions_merge_and_drawer(root)
    patch_phase27_data_fixes(root)


def patch_phase32_ai_fixes(root: Path):
    import re

    # allies already passes the rounded 40% to quota. distribute takes
    # only the context, that quota map and the source set.
    def distribute(text):
        march = f"{P}Army333$Ctx;->march({P}DivisionModel$Division;I)Z"
        failure = re.compile(
            "(" + re.escape(march) + r"\s+move-result v2\s+if-eqz v2, (:\w+)"
            r"(?:(?!\.end method).)*?goto/16 (:\w+)\s+(?:\.line \d+\s+)?\2\s+)"
            r"invoke-static \{v4\}, Ljava/lang/Integer;->valueOf\(I\)"
            r"(?:(?!\.end method).)*?invoke-interface \{p1, v1, v2\}, Ljava/util/Map;->put[^\n]+\s+"
            r"goto/16 \3", re.S,
        )
        return failure.sub(r"\1goto/16 \3", text, count=1)

    def candidates(text):
        cost = f"{P}WarDiplomacyRules;->provinceCost(III)I"
        call = f"    invoke-static {{v7, v9, p1}}, {cost}"
        text = text.replace(f"    invoke-static {{p1, v9, v7}}, {cost}", call)
        raw = f"    iget v7, v7, {P}PeaceTreaty_DrawData;->iProvinceValue:I"
        prefix = "    invoke-interface {v7, v9}, Ljava/util/List;->get(I)Ljava/lang/Object;\n\n"
        prefix += f"    move-result-object v7\n\n    check-cast v7, {P}PeaceTreaty_DrawData;\n\n"
        anchor = prefix + raw + "\n\n    if-lt p2, v7,"
        return text.replace(anchor, (
            prefix + raw + "\n\n"
            f"{call}\n\n"
            "    move-result v7\n\n"
            "    if-lt p2, v7,"
        ), 1)

    def buy(body):
        if (f"{P}Civilization;->getControlledByPlayer()Z" in body
                and "add-int/lit8 v0, v1, -0x1" in body):
            return body
        market = f"{P}CampaignTrade$Market;"
        default = f"    invoke-virtual {{p0, p1}}, {market}->autoBeforeBudget399s(I)V"
        limit = "    sub-int v0, v1, v0"
        # Unlimited imports bypass the budget path. Route only eligible AI
        # through the existing temporary reservation and catchall restore.
        player = (
            f"    sget-object v2, {P}CFG;->game:{P}Game;\n"
            f"    invoke-virtual {{v2, p1}}, {P}Game;->getCiv(I){P}Civilization;\n"
            "    move-result-object v2\n"
            f"    invoke-virtual {{v2}}, {P}Civilization;->getControlledByPlayer()Z\n"
            "    move-result v2\n"
        )
        body = body.replace(default, (
            f"    iget-object v1, p0, {market}->factories:[I\n"
            "    aget v1, v1, p1\n"
            "    const/4 v2, 0x2\n"
            "    if-lt v1, v2, :phase32_default\n"
            + player +
            "    if-nez v2, :phase32_default\n"
            "    move v0, v1\n"
            "    goto :phase32_reserve\n"
            "    :phase32_default\n" + default
        ), 1)
        return body.replace(limit, (
            "    if-lt v0, v1, :phase32_allowance\n"
            "    const/4 v2, 0x2\n"
            "    if-lt v1, v2, :phase32_allowance\n"
            + player +
            "    if-nez v2, :phase32_allowance\n"
            "    :phase32_reserve\n"
            "    add-int/lit8 v0, v1, -0x1\n"
            "    :phase32_allowance\n" + limit
        ), 1)

    edit(root, "Army333", distribute)
    edit(root, "TradeBudget399s", lambda text: method(text, f"buy({P}CampaignTrade$Market;I)V", buy))
    edit(root, "PeaceTreaty_Data", candidates)


def patch_phase33_hoi4_top_hud(root: Path):
    import re

    batch = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
    color = "Lcom/badlogic/gdx/graphics/Color;"
    cell = f"{P}GameUiPolish399s9;->drawTopMetricCell({batch}IIII)V"

    def tab(body):
        brass = f"    sget-object v0, {P}CommandHud326;->BRASS:{color}"
        if re.search(r"const/4 v4, 0x3\s+" + re.escape(brass.strip()), body):
            return body
        bottom = "    add-int/lit8 v2, v0, -0x2"
        start = body.index(bottom)
        active = body.index(brass, start)
        height = "    const/4 v4, 0x1"
        shared = body.index(height, active)
        # Keep the shared bottom rect and the inactive inset. Only the
        # BRASS branch paints a thin top edge and moves the underline up.
        highlight = (
            "    move-object/from16 v0, p0\n"
            "    move v1, v15\n"
            "    add-int/lit8 v2, p2, 0x1\n"
            "    move/from16 v3, v16\n"
            f"    sget-object v5, {P}CommandHud326;->EDGE:{color}\n"
            f"    invoke-static/range {{v0 .. v5}}, {P}IndustryUi$StockCard;->rect({batch}IIII{color})V\n"
            "    add-int v2, p2, v8\n"
            "    add-int/lit8 v2, v2, -0x4\n"
            "    const/4 v4, 0x3\n"
        )
        return (body[:start] + height + "\n" + body[start:active] + highlight
                + body[active:shared] + body[shared + len(height):])

    def metric(body, name):
        if cell in body:
            return body
        # At entry only parameters are live. Manpower has just one local.
        frame = re.search(r"(?m)^    \.(registers|locals) (\d+)", body)
        size = max(int(frame[2]), 11 if frame[1] == "registers" else 5)
        code = ["    move-object/from16 v0, p1"]
        for i, getter in enumerate(("getPosX", "getPosY", "getWidth", "getHeight"), 1):
            code.append(f"    invoke-virtual/range {{p0 .. p0}}, {P}{name};->{getter}()I")
            code.append(f"    move-result v{i}")
            if i <= 2:
                code.append(f"    add-int v{i}, v{i}, p{i + 1}")
        code.append(f"    invoke-static/range {{v0 .. v4}}, {cell}")
        return body[:frame.start(2)] + str(size) + "\n\n" + "\n".join(code) + body[frame.end():]

    edit(root, "CommandHud326", lambda text: method(
        text, f"tab({batch}IIII{color}Ljava/lang/String;)V", tab))
    for name in ("StabilityTop", "AdaptiveUi$WarTop", "ManpowerSupport$ManpowerTop", "IndustryUi$Top"):
        edit(root, name, lambda text: method(text, f"draw({batch}IIZZ)V", lambda body: metric(body, name)))


def patch_phase36_interaction_polish(root: Path):
    import re

    polish = f"{P}GameUiPolish399s9;->"

    def back(body):
        handler = polish + "handleOrderMenuBack()Z"
        if handler in body:
            return body
        touch = f"{P}Touch399s6b;->keyUp(I)Z"
        anchor = re.search(
            re.escape(touch) + r"\s+move-result v0\s+if-eqz v0, (:\S+)\s+return v0\s+"
            r"\1\s+move-object/from16 v1, p0\s+move/from16 v2, p1(?=\s+const/4 v3, 0x1\b)",
            body)
        if not anchor:
            raise ValueError("Missing Touch399s6b keyUp fallback")
        # v2 holds p1. The original next instruction initializes v3 on both paths.
        code = (
            "\n    const/4 v3, 0x4\n"
            "    if-ne v2, v3, :phase36_continue\n"
            f"    invoke-static {{}}, {handler}\n"
            "    move-result v0\n"
            "    if-eqz v0, :phase36_continue\n"
            "    return v0\n"
            "    :phase36_continue"
        )
        return body[:anchor.end()] + code + body[anchor.end():]

    def panel(text, name, clear):
        target = re.escape(f"{P}{name}$Panel;->setVisible(Z)V")
        save = f"invoke-static {{v0}}, {P}UiControls397p;->save({P}{name}$Panel;)V"
        for regs, anchor in (("v0, v1", save), ("v1, v2", "const/4 v2, 0x1")):
            pattern = (
                rf"{re.escape(anchor)}\s+"
                rf"(?:invoke-static(?:/range)? \{{\}}, {re.escape(clear)}\s+)?"
                rf"(invoke-virtual \{{{regs}\}}, {target})"
            )
            match, = re.finditer(pattern, text)
            if clear not in match[0]:
                pos = match.start(1)
                text = text[:pos] + f"invoke-static {{}}, {clear}\n    " + text[pos:]
        return text

    edit(root, "AoCGame", lambda text: method(text, "keyUp(I)Z", back))
    edit(root, "FocusTrees", lambda text: panel(text, "FocusTrees", polish + "clearFocusDoubleTap()V"))
    edit(root, "TechView", lambda text: panel(text, "TechView", polish + "clearTechDoubleTap()V"))


def patch_phase37_hoi4_map_and_chrome(root: Path):
    def constants(name, signature, changes):
        def update(body):
            for reg, old, new in changes:
                pattern = rf"(?m)^([ \t]*const v{reg}, )0x(?:{old}|{new})[ \t]*(?:#.*)?$"
                body, count = re.subn(pattern, rf"\g<1>0x{new}", body)
                if count != 1:
                    raise ValueError(f"Expected one v{reg} 0x{old}/0x{new} in {name}.{signature}")
            return body
        edit(root, name, lambda text: method(text, signature, update))

    constants("Tilt381", "target(F)F", [(0, "3ebd70a4", "3e6b851f")])
    constants("Map382", f"tintName({COLOR})V", [
        (1, "3f47ae14", "3f6b851f"),
        (1, "3dcccccd", "3f5cdcdd"),
        (2, "3db851ec", "3f66e6e7"),
        (3, "3da3d70a", "3f72f2f3"),
    ])
    constants("Map382", f"drawGlow({BATCH}F)V", [
        (14, "3e4ccccd", "3e99999a"), (0, "3eae147b", "3f051eb8"),
    ])
    constants("Map382", f"borders({BATCH}Z)V", [
        (2, "3f6147ae", "3ee147ae"), (2, "3df5c28f", "3d75c28f"),
    ])
    constants("CFG", "<clinit>()V", [(2, "3d8f5c29", "3d23d70a")])

    def action_color(text):
        signature = f"getColor(Z){COLOR}"
        if re.search(rf"(?m)^\.method .* {re.escape(signature)}[ \t]*$", text):
            return text
        return text.rstrip() + f"""

.method protected {signature}
    .locals 2

    invoke-virtual {{p0}}, {P}MenuElement;->getClickable()Z
    move-result v0

    invoke-virtual {{p0}}, {P}MenuElement;->getIsHovered()Z
    move-result v1

    invoke-static {{v0, v1, p1}}, {P}GameUiPolish399s9;->provinceActionTextColor(ZZZ){COLOR}
    move-result-object v0
    return-object v0
.end method
"""

    for index in range(1, 8):
        edit(root, f"Menu_InGame_ProvinceAction${index}", action_color)
    edit(root, "ProvinceBox389", action_color)


def patch_phase38_decisions_merge_and_drawer(root: Path):
    def replace_once(body, old, new):
        if body.count(new) == 1:
            return body
        if body.count(old) != 1 or new in body:
            raise ValueError(f"Unexpected phase 38 anchor: {old}")
        return body.replace(old, new)

    def logical(reg):
        return (f"invoke-static {{{reg}}}, {P}Dept397y;->logicalTab(I)I\n"
                f"    move-result {reg}")

    def has_mapping(body, reg):
        target = re.escape(f"{P}Dept397y;->logicalTab(I)I")
        return re.search(rf"(?m)^\s*invoke-static\s+\{{\s*{reg}\s*\}}\s*,\s*{target}\b", body)

    def hit(body):
        if has_mapping(body, "p1"):
            return body
        body = replace_once(body, "mul-int/lit8 p1, p1, 0xa", "mul-int/lit8 p1, p1, 0x9")
        body = replace_once(body, "div-int/lit8 v0, v0, 0xa", "div-int/lit8 v0, v0, 0x9")
        return replace_once(body, "move v1, p1", logical("p1") + "\n    move v1, p1")

    def title(body):
        if has_mapping(body, "v0"):
            return body
        body = replace_once(body, "const/16 v13, 0xa", "const/16 v13, 0x9")
        # Keep the original strip width. v8 already holds the next visual slot.
        end = "add-int/2addr v1, v2"
        return replace_once(body, end, end + "\n    " + logical("v0"))

    def department(text):
        text = method(text, "at(II)I", hit)
        text = method(text, f"title({BATCH}Ljava/lang/String;IIII{COLOR}Z)V", title)
        if ".method static logicalTab(I)I" in text:
            return text
        return text.rstrip() + """

.method static logicalTab(I)I
    .locals 0
    if-lez p0, :done
    add-int/lit8 p0, p0, 0x1
    :done
    return p0
.end method
"""

    def labels(body):
        # MapRail sizes, paints and hit-tests using its private LABELS array.
        store = f"sput-object v0, {P}MapRail;->LABELS:[Ljava/lang/String;"
        init = f"""const/16 v1, 0x9
    new-array v1, v1, [Ljava/lang/String;
    const/4 v2, 0x0
    aget-object v3, v0, v2
    aput-object v3, v1, v2
    const/4 v2, 0x2
    const/4 v3, 0x1
    const/16 v4, 0x8
    invoke-static {{v0, v2, v1, v3, v4}}, Ljava/lang/System;->arraycopy(Ljava/lang/Object;ILjava/lang/Object;II)V
    sput-object v1, {P}MapRail;->LABELS:[Ljava/lang/String;"""
        if "".join(init.split()) in "".join(body.split()):
            return body
        body = replace_once(body, ".registers 1", ".registers 5")
        return replace_once(body, store, init)

    def dispatch(body):
        if has_mapping(body, "p1"):
            return body
        code = f"invoke-static {{p1}}, {P}CommandHud326;->code(I)I"
        return replace_once(body, code, logical("p1") + "\n    " + code)

    def rail(text):
        text = method(text, "<clinit>()V", labels)
        return method(text, "apply(I)V", dispatch)

    def drawer(body):
        # Page.w feeds both cell() and finish(). Scale the cap with game text.
        if f"instance-of v2, v6, {P}DecisionDesk;" in body:
            return body
        store = f"iput p1, p0, {P}PolicyCards$Page;->w:I"
        return replace_once(body, store, f"""instance-of v2, v6, {P}DecisionDesk;
    if-eqz v2, :phase38_width
    sget v2, {P}CFG;->GAME_WIDTH:I
    mul-int/lit8 v2, v2, 0x30
    div-int/lit8 v2, v2, 0x64
    sget v3, {P}CFG;->TEXT_HEIGHT:I
    mul-int/lit8 v3, v3, 0x20
    invoke-static {{v2, v3}}, Ljava/lang/Math;->min(II)I
    move-result v2
    invoke-static {{p1, v2}}, Ljava/lang/Math;->max(II)I
    move-result p1
    :phase38_width
    {store}""")

    edit(root, "Dept397y", department)
    edit(root, "MapRail", rail)
    init = f"<init>({P}SliderMenu;Ljava/lang/Runnable;)V"
    edit(root, "PolicyCards$Page", lambda text: method(text, init, drawer))


def apply_post_overlay(smali):
    root = smali / PACKAGE
    edit(root, "CountrySpirits", spirits_anchor_tabbar)
    edit(root, "SpiritTile400s7", spirit_slot)
    edit(root, "CountrySpirits$View", spirit_rule)
    edit(root, "CountrySpirits$View", spirit_header_hint)
    edit(root, "CountrySpirits$View", skip_modern_spirit_empty_label)
    edit(root, "CountrySpirits$View", spirit_view_action)
    edit(root, "SpiritLayout400s7", spirit_strip_layout)
