"""Route s26 spectator hits through the player's battle target and native panels."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
OBS = "ObserverBattle399s26"
TARGET = "Markers397r$Target"
PANEL = "CombatPanel397q"
DESK = "BattleDesk397p"
VIEW = "BattleViewer399s27"
BUBBLE = f"{P}DivisionMap$CombatBubble;"
STATE = f"{P}DivisionModel$State;"
DIVISION = f"{P}DivisionModel$Division;"
TARGETS = {
    PANEL: "17c5e3003d1f6698d024d6ca8e0ea42bfc1c02a03ff2e0b9d095d0035f21551c",
    OBS: "00bbf37f3d6d0342600da32c4226ff9764cd20f1d9f962fc58b1bbb98798e10a",
    TARGET: "b816457546767fd1dbc869cd836ba997e7ec260e16efb501e91c1173c8f5fb3b",
    DESK: "c9059673a02425b058cc95c94fbd3a48f86ee0f21bb6fb047f306280cde459a0",
}

OPEN = (VIEW, "open", f"({BUBBLE})Z")
VISIBLE = (VIEW, "visible", "(I)Z")
ROSTER = (VIEW, "state", f"(I){STATE}")
FIND = (VIEW, "find", f"({STATE}J){DIVISION}")
DEFENDERS = (VIEW, "defenders", "(Ljava/util/List;II)V")
LINE = f"{P}Roster397r;"
SNAPSHOT = (VIEW, "snapshot", f"({P}{DESK};{LINE}){LINE}")
DEFENDING = (VIEW, "defending", "(Ljava/util/List;II)Ljava/util/List;")
CALLS = {
    (PANEL, "layout", "()V"): {SNAPSHOT: 1, DEFENDING: 1},
    (OBS, "tap", "(II)Z"): {OPEN: 1},
    (TARGET, "valid", "()Z"): {VISIBLE: 1},
    (DESK, "isActive", "(I)Z"): {VISIBLE: 1, ROSTER: 1},
    (DESK, "load", "()V"): {ROSTER: 1, FIND: 1, DEFENDERS: 1},
}

# v3 holds the exact record that passed the session, age and hit tests.
# Reuse the boolean return register v2 inside the existing try range.
OLD_TAP = f"""    invoke-static {{v3}}, {P}{OBS};->detail({BUBBLE})Ljava/lang/String;

    move-result-object p0

    invoke-static {{}}, Ljava/util/Collections;->emptyList()Ljava/util/List;

    move-result-object p1

    const/4 v0, 0x0

    invoke-static {{p0, p1, v0, v0}}, {P}OrderMenu;->show(Ljava/lang/String;Ljava/util/List;{P}OrderMenu$Pick;Ljava/lang/Runnable;)V"""
NEW_TAP = f"""    invoke-static {{v3}}, {P}{VIEW};->open({BUBBLE})Z

    move-result v2"""


def redirect(registers, owner, target, method=None):
    _, name, proto = target
    prefix = f"    invoke-static {{{registers}}}, {P}"
    return (f"{prefix}{owner};->{method or name}{proto}",
            f"{prefix}{VIEW};->{name}{proto}")


# v3 is dead after the cast, v7 is the optional roster used below for
# width and unit membership. No register changes in the native layout.
CAST = f"    check-cast v7, {LINE}"
DETACH = f"""{CAST}

    iget-object v3, p0, {P}{PANEL};->battle:{P}{DESK};

    invoke-static {{v3, v7}}, {P}{VIEW};->snapshot{SNAPSHOT[2]}

    move-result-object v7"""


EDITS = {
    PANEL: [
        (CAST, DETACH),
        redirect("v1, v3, v8", "BattleLineRepair", DEFENDING),
    ],
    OBS: [(OLD_TAP, NEW_TAP)],
    TARGET: [redirect("v0", "FrontlineRules", VISIBLE)],
    DESK: [
        redirect("p0", "FrontlineRules", VISIBLE),
        redirect("v1", "DivisionRoster", ROSTER),
        redirect("v5", "DivisionRoster", ROSTER),
        redirect("v5, v7, v8", "DivisionModel", FIND),
        redirect("v2, v1, v3", "DivisionCombat", DEFENDERS, "collectDefenders"),
    ],
}


def transform(name, source, reverse):
    for old, new in EDITS[name]:
        before, after = (new, old) if reverse else (old, new)
        if source.count(before) != 1:
            raise ValueError(f"Missing or ambiguous battle hook in {name}")
        source = source.replace(before, after)

    if name == OBS:
        # Keep a reversible copy only in smali comments. Neither these methods
        # nor their old strings or calls are assembled into the shipped DEX.
        for method in ("detail", "side", "nation"):
            tag = "#s27 "
            prefix = tag if reverse else ""
            pattern = rf"^{prefix}\.method [^\n]* {method}\([^\n]*\n.*?^{prefix}\.end method$"
            (body,) = re.findall(pattern, source, re.MULTILINE | re.DOTALL)
            lines = body.split("\n")
            if reverse:
                if not all(line.startswith(tag) for line in lines):
                    raise ValueError(f"Damaged s26 method {method}")
                body_new = "\n".join(line[len(tag):] for line in lines)
            else:
                body_new = "\n".join(tag + line for line in lines)
            source = source.replace(body, body_new)
    return source


def restore(name: str, source: str) -> str:
    original = transform(name, source.replace("\r\n", "\n"), True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected s26 battle baseline for {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    pending = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        if "\r" in source or ("\r\n" in raw and "\n" in raw.replace("\r\n", "")):
            raise ValueError(f"Inconsistent line endings for {name}")
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        updated = transform(name, source, False)
        restore(name, updated)
        newline = "\r\n" if "\r\n" in raw else "\n"
        pending[path] = updated.replace("\n", newline).encode()
    for path, data in pending.items():
        path.write_bytes(data)
