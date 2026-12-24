"""Build a fixture from DEX methods, keeping calendar, event DTO, and save code real."""

import re
import shutil
import sys
from pathlib import Path

PKG = Path("age/of/civilizations2/jakowski/lukasz")
P = f"L{PKG}/"
source, target = map(Path, sys.argv[1:3])
source /= PKG
target /= PKG
target.mkdir(parents=True, exist_ok=True)


def load(owner):
    return (source / (owner + ".smali")).read_text(encoding="utf-8")


def method(text, signature):
    match = re.search(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$",
                      text, re.M | re.S)
    if not match:
        raise ValueError(signature)
    return match.group(0)


def write(owner, contents):
    (target / (owner + ".smali")).write_text(contents + "\n", encoding="utf-8")


def project(owner, signatures):
    text = load(owner)
    header = text[:text.index(".method ")].strip()
    write(owner, header + "\n\n" + "\n\n".join(method(text, signature) for signature in signatures))


for owner in ("Events_GameData", "Event_Date", "Event_GameData", "Event_PopUp",
              "Event_Trigger", "Event_Decision", "Event_Outcome", "Event_Conditions",
              "EventClock399s", "Save_GameData_11"):
    shutil.copyfile(source / (owner + ".smali"), target / (owner + ".smali"))

helper_file = source / "OrdinaryEventWindow399.smali"
if helper_file.exists():
    shutil.copyfile(helper_file, target / helper_file.name)
project("Calendar398k", (f"scan({P}EventsManager;)V", f"valid({P}Event_Date;)Z",
                         f"compare({P}Event_Date;III)I"))
project("Record399e", (f"template({P}Event_GameData;)Z",))
project("Game_Calendar", ("<clinit>()V", "getNumOfDaysInMonth(I)I", "nextDays(I)V",
                         "updateDateNextTurn()V"))
with (target / "Game_Calendar.smali").open("a", encoding="utf-8") as file:
    file.write("\n.method static updateAge()V\n    .registers 0\n    return-void\n.end method\n")

opening = f"invoke-static {{}}, {P}OrdinaryEventWindow399;->opening()V"
new_game = load("Game_NewGame")
for entry in ("newGame()V", "newRandomGame()V"):
    body = method(new_game, entry)
    if (opening in body) != helper_file.exists():
        raise ValueError(f"{entry}: opening hook presence does not match fixture")
line = "    " + opening + "\n" if helper_file.exists() else ""
write("Game_NewGame", f""".class {P}Game_NewGame;
.super Ljava/lang/Object;

.method static startFixture()V
    .registers 0
{line}    return-void
.end method""")
