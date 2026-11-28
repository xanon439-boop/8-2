"""Retire the Zetvl focus runtime while retaining its save data types."""
from pathlib import Path

from patch388 import P, cut, method, once

MENU = P + "Menu;"
CIV = P + "Civilization;"
SAVE_FOCUS = P + "Save_Game_CivFocus;"


def body_with(body, registers, instructions):
    header = body.splitlines()[0]
    return f"{header}\n    .registers {registers}\n\n{instructions}\n.end method"


def stop(body, registers):
    return body_with(body, registers, "    return-void")


def disabled(body, registers):
    return body_with(body, registers, "    const/4 v0, 0x0\n\n    return v0")


def hide_button(body):
    return stop(body, 2) + """

.method protected getVisible()Z
    .registers 2

    const/4 v0, 0x0

    return v0
.end method"""


def redirect_view(body):
    anchor = "    .registers 13\n"
    return once(body, anchor, anchor + f"""
    sget-object v0, {MENU}->zCREATE_SCENARIO_FOCUS_TREE:{MENU}

    if-ne p1, v0, :regular_view392

    sget-object p1, {MENU}->eCREATE_SCENARIO_SETTINGS:{MENU}

    :regular_view392
""")


def open_current_focus(body):
    return body_with(body, 4, f"""    sget-boolean v0, {P}CFG;->SPECTATOR_MODE:Z

    if-nez v0, :closed392

    invoke-static {{}}, {P}FocusTrees;->open()V

    :closed392
    return-void""")


def scenario_review(body):
    # v8 was initialized within the retired check and is also used by the event checks.
    anchor = "    move-object/from16 v7, p0\n\n"
    boundary = "    .line 43\n    :cond_bc\n"
    return cut(body, anchor, boundary, anchor + "    const/4 v8, 0x1\n\n")


def edit(root, filename, signature, transform):
    path = root / (filename + ".smali")
    source = path.read_text(encoding="utf-8")
    path.write_text(method(source, signature, transform), encoding="utf-8")


def patch(root: Path):
    # Keep the classes, save fields and original access flags for old saves.
    for filename, signature, registers in (
        ("Civilization", "runFocus()V", 1),
        ("Civilization", "runFocusOfPlayer()V", 1),
        ("AI_Style", "seekSureFocus(I)V", 2),
        ("Focus", "accomplish()V", 1),
        ("FocusManager", "showFocus(I)V", 1),
        ("FocusRepair", f"repair({CIV})V", 1),
        ("Save_Game_CivFocus", "initLoad()V", 1),
        ("LanguageManager", "initFocusBundle(Ljava/lang/String;)V", 2),
        ("X", "rebuildFocusTreeList()V", 0),
        ("MenuManager", "rebuildEditor_FocusTree()V", 1),
        ("ScenarioReview", "lambda$scan$3(I)V", 1),
        ("Zetvl", "Zetvltest_focus()V", 0),
    ):
        edit(root, filename, signature, lambda b: stop(b, registers))

    for signature, registers in (("canCarried(I)Z", 3), ("presentAccomplish(I)Z", 3), ("presentAccomplish(II)Z", 4)):
        edit(root, "Focus", signature, lambda b: disabled(b, registers))

    edit(root, "Save_Game_CivFocus", "loadCivFocus(Ljava/lang/String;)V", lambda b: body_with(
        b, 2, f"    iput-object p1, p0, {SAVE_FOCUS}->civTag:Ljava/lang/String;\n\n    return-void"))
    edit(root, "LanguageManager", "getFocus(Ljava/lang/String;)Ljava/lang/String;",
         lambda b: body_with(b, 2, "    return-object p1"))
    edit(root, "Menu_CreateScenario_Settings$17", "actionElement(I)V", hide_button)
    edit(root, "MenuManager", f"getViewID({MENU})I", redirect_view)
    edit(root, "MenuManager", "rebuildInGame_Focus(II)V", open_current_focus)
    edit(root, "ScenarioReview", "scan()V", scenario_review)
