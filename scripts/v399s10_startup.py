"""Startup menu hooks for the v399s9 smali tree."""
import re

import v399s6b_dip

SOURCES = [
    # Phase 1
    "src/v399s10-startup/StartupConfig399s10.java",
    "src/v399s10-startup/StartupAssets399s10.java",
    "src/v399s10-startup/StartupMusic399s10.java",
    "src/v399s10-startup/StartupSave399s10.java",
    "src/v399s10-startup/StartupMenu399s10.java",
    "src/v399s10-startup/StartupScenario399s10.java",
    "src/v399s10-startup/StartupLobbyData399s10.java",
    "src/v399s10-startup/StartupLobby399s10.java",
    "src/v399s10-startup/StartupLoading399s10.java",
    "src/v399s10-startup/StartupDispatch399s10.java",
    "src/v399s10-startup/StartupFlow399s10.java",
]
PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
SB = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
START = P + "StartupMenu399s10;"
MENU = P + "Menu;"
FLOW = P + "StartupFlow399s10;"


def inject(text, signature, registers, params, code, anchor=None, flags="protected"):
    pattern = (r"(?m)^\.method " + re.escape(flags + " " + signature)
               + r"\n    \.(registers|locals) (\d+)\n")
    matches = list(re.finditer(pattern, text))
    if len(matches) != 1:
        raise ValueError(signature)
    match = matches[0]
    if int(match[2]) != registers - (params if match[1] == "locals" else 0):
        raise ValueError("Unexpected register layout: " + signature)
    start = match.end()
    body = text[start:text.index(".end method", start)]
    if code in body:
        return text
    if P + "Startup" in body or ":v399s10_" in body:
        raise ValueError("Partial hook: " + signature)
    pos = start + (anchor(body) if anchor else 0)
    return text[:pos] + code + text[pos:]


def draw(text, tno):
    def anchor(body):
        bg = f"{P}CFG_Zetvl;->drawBG({SB}I)V"
        if tno:
            end = body.index(bg, body.index("Images;->menu_main:I")) + len(bg)
            clip = body.index("->beginClip(", end)
            pos = body.rindex("\n", end, clip) + 1
            if not re.fullmatch(r"\s*:\w+\s*", body[end:pos]):
                raise ValueError("Unexpected TNO background branch")
            return pos
        first = body.index(bg, body.index("Images;->backgroundLast:I"))
        end = body.index(bg, body.index("Images;->background:I", first)) + len(bg)
        body.index("Images;->gradient:I", end)
        return end + 1

    # p1 is v15 / v10. Both fit invoke-static and v1/v2 are dead on return.
    return inject(text, f"draw({SB}IIZ)V", 14 if tno else 19, 5, f"""
    sget v1, {P}CFG;->GAME_WIDTH:I
    sget v2, {P}CFG;->GAME_HEIGHT:I
    invoke-static {{p1, v1, v2}}, {START}->draw({SB}II)V
    return-void

""", anchor)


def manager(text):
    for name in ("setViewID", "setViewIDWithoutAnimation"):
        text = inject(text, f"{name}({MENU})V", 4, 2, f"""
    sget-object v0, {MENU}->eGAMES:{MENU}
    if-ne p1, v0, :v399s10_{name}_check
    sget-object p1, {MENU}->eMAINMENU:{MENU}
    :v399s10_{name}_check
    sget-object v0, {MENU}->eMAINMENU:{MENU}
    if-ne p1, v0, :v399s10_{name}_leave
    invoke-static {{}}, {START}->onEnter()V
    goto :v399s10_{name}_continue
    :v399s10_{name}_leave
    invoke-virtual {{p0}}, {P}MenuManager;->getInMainMenu()Z
    move-result v0
    if-eqz v0, :v399s10_{name}_continue
    invoke-static {{}}, {START}->onLeave()V
    :v399s10_{name}_continue
""", flags="protected final")
    for action, count in (("Down", 10), ("Move", 9), ("Up", 9)):
        code = intercept("interceptMenu" + action, "p1, p2", "II")
        text = inject(text, f"action{action}(II)Z", count, 3, code, flags="protected final")
    return text


def intercept(name, args, types):
    return f"""
    invoke-static {{{args}}}, {FLOW}->{name}({types})Z
    move-result v0
    if-eqz v0, :v399s10_{name}_pass
    return v0
    :v399s10_{name}_pass
"""


def pick(text):
    # p0 is v38, outside the four-bit invoke-static register range.
    text = inject(text, f"drawBookmark({SB})V", 39, 1, f"""
    invoke-static/range {{p0 .. p0}}, {P}StartupScenario399s10;->draw({SB})V
    return-void
""", flags="static")
    for action, count in (("Down", 6), ("Move", 5), ("Up", 7)):
        code = intercept("pick" + action, "p0, p1, p2", "III")
        text = inject(text, f"{action.lower()}(III)Z", count, 3, code, flags="static")
    return inject(text, "pinch()Z", 2, 0, intercept("interceptPinch", "", ""), flags="static")


def lobby(text):
    page = ".method static currentPage()I\n"
    text = text.replace(".method private static currentPage()I\n", page)
    at(page)(text)

    start = at(f".method static draw({SB})V\n")(text)
    end = text.index(".end method", start)
    body = text[start:end]
    bookmark = f"    invoke-static {{p0}}, {P}Pick368;->drawBookmark({SB})V\n"
    back = f"    invoke-static {{p0}}, {P}Kr373;->drawMenuBack({SB})V\n"
    pos = at(bookmark, after=True)(body)
    legacy = "\n    .line 85\n" + back
    if body.startswith(legacy, pos):
        at(back)(body)
        body = body[:pos] + body[pos + len(legacy):]
    if not body.startswith("\n    goto :goto_6a\n", pos) or back in body:
        raise ValueError("Unexpected BOOKMARK branch")
    text = text[:start] + body + text[end:]

    # p0 is v34.
    return inject(text, f"drawScreen({SB})V", 35, 1, f"""
    invoke-static/range {{p0 .. p0}}, {P}StartupLobby399s10;->draw({SB})V
    return-void
""", flags="private static")


def at(line, after=False):
    def anchor(body):
        if body.count(line) != 1:
            raise ValueError("Expected one anchor: " + line)
        return body.index(line) + (len(line) if after else 0)
    return anchor


def loading(text):
    signature = f"draw({SB}IIZ)V"
    start = text.index(".method protected " + signature + "\n")
    end = text.index(".end method", start)
    body = text[start:end]
    color = "Lcom/badlogic/gdx/graphics/Color;"
    first = at("    :try_start_0\n", after=True)(body)
    base = at(f"    invoke-super {{p0, p1, p2, p3, p4}}, {P}SliderMenu;->{signature}")(body)
    white = (f"    sget-object v0, {color}->WHITE:{color}\n"
             f"    invoke-virtual {{p1, v0}}, {SB}->setColor({color})V\n\n")
    visuals = body[first:base]
    if visuals != white:
        # Also upgrade trees where the previous hook already removed s1/s2.
        if (not visuals.startswith(f"    new-instance v0, {color}\n")
                or visuals.count("->draw2(") != 2 or re.search(r"(?m)^\s*:", visuals)):
            raise ValueError("Unexpected loading visuals or label")
        body = body[:first] + white + body[base:]
    if "    :try_start_231\n" in body:
        numbers = at("    :try_start_231\n")(body)
        resume = body.index("    goto :goto_285\n", numbers)
        if "->DONE_CIVS:I" not in body[numbers:resume] or body.count("->drawText(") != 1:
            raise ValueError("Unexpected loading text layout")
        body = body[:numbers] + body[resume:]
    text = text[:start] + body + text[end:]

    # p1 (v11) is still the batch at setColor, then becomes boolean true.
    tail = (f"    invoke-virtual {{p1, p2}}, {SB}->setColor(Lcom/badlogic/gdx/graphics/Color;)V\n\n"
            "    const/4 p1, 0x1\n\n"
            f"    invoke-static {{p1}}, {P}CFG;->setRender_3(Z)V")
    def before_reuse(body):
        return at(tail)(body) + tail.index("    const/4")
    text = inject(text, signature, 15, 5,
                  f"    invoke-static {{p1}}, {FLOW}->drawLoadingFromMenu({SB})V\n\n",
                  before_reuse)
    return inject(text, "done()V", 3, 0,
                  f"    invoke-static {{}}, {P}StartupDispatch399s10;->onEnterGame()V\n\n",
                  at("    return-void\n"), flags="protected static final")


def game(text):
    text = inject(text, "dispose()V", 5, 1,
                  f"    invoke-static {{}}, {FLOW}->dispose()V\n",
                  at("    :goto_f0\n", after=True), flags="public")
    overlay = f"\n    invoke-static {{v6}}, {FLOW}->drawInGameOverlay({SB})V\n"
    old = f"    invoke-static {{v6}}, {P}Kr373;->draw({SB})V\n"
    board = f"    invoke-static {{v6}}, {P}Board400;->draw({SB})V\n"
    text = text.replace(old + overlay, old, 1)
    text = inject(text, "render()V", 19, 1, overlay, at(board, after=True), flags="public")
    at(board + overlay)(text)

    # HUD uses raw p1/p2/p3. Intercept before it initializes the action in v0.
    for method, action, count in (("touchDown", "Down", 7), ("touchDragged", "Move", 10),
                                  ("touchUp", "Up", 10)):
        types = "III" if action == "Move" else "IIII"
        args = "p1, p2, p3" if action == "Move" else "p1, p2, p3, p4"
        call = f"    invoke-static {{{args}}}, {P}Board400;->{action.lower()}({types})Z"
        code = intercept("interceptDispatch" + action, "p1, p2, p3", "III")
        # Remove the previous pre-Board hook when upgrading a patched tree.
        text = text.replace(code + call, call, 1)
        text = inject(text, f"{method}({types})Z", count, len(types) + 1, code,
                      flags="public")
    text = inject(text, "touchCancelled(IIII)Z", 6, 5,
                  intercept("interceptDispatchCancel", "p3", "I"), flags="public")
    text = inject(text, "scrolled(FF)Z", 4, 3, intercept("isDispatchBlocking", "", ""),
                  flags="public")
    return inject(text, "keyUp(I)Z", 18, 2, intercept("handleBackKey", "", ""),
                  at(f"    invoke-static {{}}, {P}GameUiPolish399s9;->handleOrderMenuBack()Z"),
                  flags="public")


def apply(root, sources):
    root = root / PKG
    v399s6b_dip.font(root, sources)
    hooks = {"Menu_Main": draw, "Menu_TNOMain": draw, "MenuManager": manager,
             "Pick368": pick, "Kr373": lobby, "Menu_StartTheGame": loading, "AoCGame": game}
    for name, hook in hooks.items():
        path = root / (name + ".smali")
        old = path.read_text(encoding="utf-8")
        new = draw(old, name == "Menu_TNOMain") if hook is draw else hook(old)
        if new != old:
            path.write_text(new, encoding="utf-8", newline="\n")