"""Give ordinary events one eligibility pass over each campaign date interval."""

import re
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
HELPER = f"{P}OrdinaryEventWindow399;"
DATA_FIELD = ".field ordinaryEventsCheckedThrough:Ljava/lang/Long;"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Expected one calendar patch point: {old}")
    return text.replace(old, new, 1)


def replace_method(text, signature, edit):
    pattern = re.compile(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(text))
    if len(matches) != 1:
        raise ValueError(f"Expected one method: {signature}")
    method = matches[0]
    return text[:method.start()] + edit(method[0]) + text[method.end():]


def scan(method):
    if method.count(f"{P}EventsManager;->checkCondtsitionsAndTryRun(I)V") != 1:
        raise ValueError("Calendar event evaluator changed")
    header = method.splitlines()[0]
    return f"""{header}
    .registers 1

    invoke-static {{p0}}, {HELPER}->scan({P}EventsManager;)V

    return-void
.end method"""


def opening(method, register):
    marker = f"    sput {register}, {P}Game_Calendar;->TURN_ID:I"
    return once(method, marker, marker + f"\n\n    invoke-static {{}}, {HELPER}->opening()V")


def new_game(text):
    text = replace_method(text, "newGame()V", lambda method: opening(method, "v1"))
    return replace_method(text, "newRandomGame()V", lambda method: opening(method, "v0"))


def before_advance(method):
    marker = f"    invoke-static {{v0}}, {P}Game_Calendar;->nextDays(I)V"
    return once(method, marker, f"    invoke-static {{}}, {HELPER}->beforeAdvance()V\n\n" + marker)


def patch(tree):
    package = Path(tree) / PKG
    changes = {
        "Calendar398k": lambda text: replace_method(text, f"scan({P}EventsManager;)V", scan),
        "Game_NewGame": new_game,
        "Game_Calendar": lambda text: replace_method(text, "updateDateNextTurn()V", before_advance),
        "Events_GameData": lambda text: once(text, "# instance fields\n", f"# instance fields\n{DATA_FIELD}\n\n"),
    }
    updated = {}
    for owner, edit in changes.items():
        path = package / f"{owner}.smali"
        text = path.read_text(encoding="utf-8")
        if HELPER in text or DATA_FIELD in text:
            raise ValueError(f"Already patched: {path}")
        updated[path] = edit(text)
    for path, text in updated.items():
        path.write_text(text, encoding="utf-8")
