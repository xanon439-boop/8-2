"""Pin normal New Game to the Earth opening. Leave the shared scenario index intact."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
GUARD = P + "StartupScenario399s10;->prepareNewGame(Z)Z"
SHOW = P + "Menu_Games;->showNewGame399s23()V"


def _method(source, signature, edit):
    pattern = r"(?ms)^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$"
    updated, count = re.subn(pattern, lambda m: edit(m.group()), source)
    if count != 1 or updated == source:
        raise ValueError(f"Expected one editable {signature}")
    return updated


def _games(source):
    # Split the original view switch out so the tutorial can keep using it.
    wrapper = f""".method protected static final clickNewGame()V
    .registers 1

    const/4 v0, 0x0
    invoke-static {{v0}}, {GUARD}
    move-result v0
    if-eqz v0, :done
    invoke-static {{}}, {SHOW}
    :done
    return-void
.end method

"""
    return _method(source, "clickNewGame()V", lambda body:
                   wrapper + body.replace("clickNewGame()V", "showNewGame399s23()V"))


def _dialog(body):
    # Only ALL_NOT_SAVED_PROGRESS_WILL_BE_LOST. v1 is overwritten by the
    # original sget-object. Leave the existing load, failure and init chain.
    anchor = "    :pswitch_685\n"
    guard = f"""    const/4 v1, 0x1
    invoke-static {{v1}}, {GUARD}
    move-result v1
    if-nez v1, :s23_selected
    return-void
    :s23_selected
"""
    # Both original calls here just opened the view, including START_TUTORIAL.
    return body.replace(anchor, anchor + guard, 1).replace(P + "Menu_Games;->clickNewGame()V", SHOW)


def _top(source):
    # Keyboard shortcut and hidden title both enter clickChooseScenario.
    source = _method(source, "clickChooseScenario()V", lambda body:
                     body.splitlines()[0] + "\n    .registers 0\n\n    return-void\n.end method")
    # Preserve the two non-scenario actions (2, 3), remove previous/next (4, 5).
    def actions(body):
        start = body.index("    const/4 v2, -0x1")
        end = body.index("    :cond_8e\n")
        return body[:start] + "    return-void\n\n" + body[end:]
    return _method(source, "actionElement(I)V", actions)


def _options(source):
    # After initMenu: v1 = this, v0 = false, v2 is dead. Keep indices intact.
    anchor = f"    invoke-virtual {{v1, v0}}, {P}Menu_CreateNewGame_Options_v2;->setVisible(Z)V"
    disable = "".join(f"""
    const/4 v2, {index}
    invoke-virtual {{v1, v2}}, {P}SliderMenu;->getMenuElement(I){P}MenuElement;
    move-result-object v2
    invoke-virtual {{v2, v0}}, {P}MenuElement;->setClickable(Z)V""" for index in ("0x0", "0x3"))
    source = _method(source, "<init>()V", lambda body: body.replace(anchor, anchor + disable))

    def actions(body):
        # Route map (0) and scenario list (3) straight to the common return.
        body = body[:body.index("    :pswitch_20d\n")] + body[body.index("    :pswitch_213\n"):]
        return (body[:body.index("    :pswitch_254\n")] + "    :pswitch_254\n    :pswitch_20d\n"
                + body[body.index("    :goto_25f\n"):])
    return _method(source, "actionElement(I)V", actions)


# Pin the complete classes, including method bodies, switch tables and register counts.
TARGETS = (
    ("Menu_Games", _games,
     "f21fb04cbf6aaa12ec71d35059b34e4f8d0dffb63e6562a6f9f0949bc0c23c2b",
     "cde753dfda452f0ba979ab4527c8036a4812b0e45a08c95370d4b410f7583fcc"),
    ("CFG", lambda s: _method(s, "dialog_True()V", _dialog),
     "db5bfcf16651461d933cd1a5ae84b92c03f5af6c120c60b2e3791ddb1224ff21",
     "794d8dae085119505c8addcf50cb95b578840c4b9751de24c1d02d6763f08720"),
    ("Menu_CreateNewGame_Top", _top,
     "f469e575dbf45ed9d168c35f2dfd305359dc8231aab07df5c59fcb0abd778ea8",
     "6f3d2794659ddd4bb4ba8074a6ff82973fa0bc1505210714caaa08892028cfcd"),
    ("Menu_CreateNewGame_Options_v2", _options,
     "f0dae38bad9e884179709c47a7982eab3cea2edb53f9f4c5d86d8b9ff507a3b1",
     "5171cb887ed12ef6c79e410e5a49c5e55d6efd6466891da399f045943a79dd73"),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for owner, transform, before, after in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        digest = sha256(source.encode()).hexdigest()
        if digest == after:
            continue
        if digest != before:
            raise ValueError(f"Unexpected or partially patched scenario entry in {owner}")
        updated = transform(source)
        if sha256(updated.encode()).hexdigest() != after:
            raise ValueError(f"Scenario patch mismatch in {owner}")
        staged[path] = updated.replace("\n", "\r\n") if "\r\n" in raw else updated
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Mixed s22 and s23 scenario entries")
    for path, updated in staged.items():
        path.write_bytes(updated.encode("utf-8"))
