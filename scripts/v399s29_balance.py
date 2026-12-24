"""Capture ongoing land battle rosters and replace only the display lookup."""
from hashlib import sha256

from v399s28_org import BUBBLE, LIST, PKG, _call, _normalize

HOOK = "BubbleBalance399s29"
TARGETS = {
    "Rules397k": "3534e60e92d4346e32e5b7c773d654b95378d3af38e72ea763df8476ba840b26",
    "Land397l": "6549c0293a4dca533d30f23be567c3a934701f9326b9fa22480a1497a7048bc5",
    "BattleAssessment": "f5d1dfbfcea339dca12f7cfbd79d72ae4d3f45c77bd6c9123f284990dbec3a97",
}
CAPTURE = (HOOK, "capture", f"({BUBBLE})V")
REFRESH = (HOOK, "refresh", f"({BUBBLE})V")
RECORD = (HOOK, "record", f"({BUBBLE}{LIST}{LIST})V")
ATTACKER = (HOOK, "attacker", f"({BUBBLE})D")
PERSPECTIVE = ("BattleAssessment", "perspective", f"({BUBBLE}I)D")
CALLS = {
    ("Rules397k", "markBubble", f"(I{LIST})V"): {CAPTURE: 1},
    ("Rules397k", "refreshAfterCancel", "(I)V"): {REFRESH: 1},
    ("Land397l", "restoreBattles", "()V"): {RECORD: 1},
    PERSPECTIVE: {ATTACKER: 1},
}

# The two Rules stores also occur in the other method. Match their context.
# The cancel hook sees the new duration even when one ally keeps fighting.
MARK = f"    :goto_26\n    iput-object v1, v0, {BUBBLE}->ongoing397k:{LIST}\n"
DAYS = f"    iput v2, v0, {BUBBLE}->days397k:I\n"
CANCEL = "\n    if-nez v2, :cond_6\n"
LOAD = f"    iput v3, v1, {BUBBLE}->days397k:I\n"
READ = f"    iget-wide v2, p0, {BUBBLE}->attackerPct:D\n"
EDITS = {
    "Rules397k": (
        (MARK, MARK + _call(CAPTURE, "v0")),
        (DAYS + CANCEL, DAYS + _call(REFRESH, "v0") + CANCEL),
    ),
    "Land397l": ((LOAD, LOAD + _call(RECORD, "v1, v6, v7")),),
    "BattleAssessment": ((READ, _call(ATTACKER, "p0") + "    move-result-wide v2\n"),),
}


def _change(name, source, reverse):
    for before, after in EDITS[name]:
        old, new = (after, before) if reverse else (before, after)
        if source.count(old) != 1:
            raise ValueError(f"Expected one battle display hook in {name} at {old[:55]!r}")
        source = source.replace(old, new)
    return source


def restore(name, source):
    source, newline = _normalize(source)
    base = _change(name, source, True)
    if sha256(base.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected battle display baseline in {name}")
    return base.replace("\n", newline)


def patch_all(smali):
    changes = {}
    for name, digest in TARGETS.items():
        path = smali / PKG / (name + ".smali")
        base, newline = _normalize(path.read_bytes().decode())
        if sha256(base.encode()).hexdigest() != digest:
            restore(name, base)
            continue
        new = _change(name, base, False)
        if restore(name, new) != base:
            raise ValueError(f"Nonreversible battle display overlay in {name}")
        changes[path] = new.replace("\n", newline).encode()
    if changes and len(changes) != len(TARGETS):
        raise ValueError("Partial battle display installation")
    for path, raw in changes.items():
        path.write_bytes(raw)
