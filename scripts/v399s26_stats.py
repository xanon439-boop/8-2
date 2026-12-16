"""Bind non-legacy templates to the shared land stats and designer readout."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
TEMPLATE = "DivisionModel$Template"
DIVISION = "DivisionModel$Division"
STATS = "ArmyStats399s26"
UI = "TemplateStatsUi"
SNAPSHOT = UI + "$Snapshot"
SHOT = P + SNAPSHOT + ";"
SESSION = P + "Designer398s$Session;"
STRING = "Ljava/lang/String;"
T, D, PANEL = (P + c + ";" for c in (TEMPLATE, DIVISION, "DivisionUi$Panel"))
HOOK = P + STATS + ";->"

TARGETS = {
    TEMPLATE: "cc15cbd6d332c618c5c1dec198e21a87f475594d0d10671ab2056c24a8d59cc8",
    DIVISION: "8cd6dac7d904b01c9fcb67c1f117ed55a01a5318c56d5cbb43daa7a0f38ac1c3",
    "Equipment": "c2df55c725c23956adcdd5bb0ad73f2a67a312a7c57ee62fa8d6e28917dfdeb8",
    "Designer398s": "7f89cd5d981a010e4da6188561e732446516d0be2e77d91cd0fe09031d8e976b",
    SNAPSHOT: "c90452f90adc0727f9f09877d0fa8a602551194836b6bf0282d0166f4a1ac361",
    UI: "65d04d05b0de0fefbdc76ba0112e66436a6011acbfd72c63421d39014470178d",
}

EDITS = {name: [] for name in TARGETS}
CALLS = {}


def _forward(owner, method, first, args, registers, result="D"):
    # At least v0/v1 are free on entry. /range also works where the
    # original p0 is above v15. Legacy and empty templates fall through.
    static = owner not in (DIVISION, TEMPLATE)
    proto = f"({first if static else ''}{args}){result}"
    header = f".method {'static ' if static else ''}{method}{proto}\n    .registers {registers}\n"
    last = {"": 0, "Z": 1, "D": 2}[args]
    kind = "object" if result == "[D" else "wide"
    test = f"({first})Z"
    target = f"({first}{args}){result}"
    CALLS[owner, method, proto] = {(STATS, "legacy", test): 1, (STATS, method, target): 1}
    EDITS[owner].append((header, header + f"""
    invoke-static/range {{p0 .. p0}}, {HOOK}legacy{test}

    move-result v0

    if-nez v0, :original_stats_399s26

    invoke-static/range {{p0 .. p{last}}}, {HOOK}{method}{target}

    move-result-{kind} v0

    return-{kind} v0

    :original_stats_399s26
"""))


_forward(TEMPLATE, "stabilityCap", T, "", 3)
_forward(TEMPLATE, "recovery", T, "", 19)
_forward(TEMPLATE, "modifier", T, "Z", 18)
_forward(DIVISION, "piercing", D, "", 3)
_forward(DIVISION, "breakthrough", D, "D", 8)
_forward("Equipment", "loadedPower", D, "Z", 25)
_forward("Designer398s", "stats", T, "", 23, "[D")

# v4/v5 already holds the readiness-adjusted value. Specialist roles have
# been counted in loadedPower, so skip the former second scaling. That
# scaling was unity for legacy templates (FormationTraits.code == 0).
POWER = "    mul-double v4, v4, v6\n\n"
SCREEN = "    sub-double/2addr v2, v0"
EDITS[DIVISION].append((
    POWER + f"    iget-object v6, p0, {D}->template:{T}\n\n"
    f"    invoke-static {{v6, v4, v5, p1}}, {P}BattalionTuning;->power({T}DZ)D\n\n"
    "    move-result-wide v4\n\n" + SCREEN, POWER + SCREEN))
CALLS[DIVISION, "power", "(ZD)D"] = {("Equipment", "loadedPower", f"({D}Z)D"): 1}

# Only replace the first text row. Continue at the original movement and
# terrain rows. v1 is dead at this boundary and v0 remains the template.
ROW = "    .line 129\n    :cond_10\n"
MARCH = "    .line 131\n"
EDITS["Designer398s"].extend((
    (ROW, ROW + f"""    invoke-static {{p0, v0}}, {HOOK}details({PANEL}{T})Z

    move-result v1

    if-nez v1, :stats_march_399s26

"""),
    (MARCH, "    :stats_march_399s26\n" + MARCH),
))
CALLS["Designer398s", "details", f"({PANEL})V"] = {(STATS, "details", f"({PANEL}{T})Z"): 1}

# In rebuild v12 is the live session, v7 the row index and v21 current
# points. Move the high array register into dead v0 for invoke-static.
# Skip the native arrow and before value only for a legacy conversion.
TITLE = r'    const-string v1, "\u6ee1\u88c5 \u00b7 \u7f16\u8f91\u524d \u2192 \u5f53\u524d"'
CELLS = "    new-instance v0, Ljava/lang/StringBuilder;\n\n    aget-wide v1, v6, v7"
CAPTION = "    .line 182\n    new-instance v1, Ljava/lang/StringBuilder;"
EDITS["Designer398s"].extend((
    (TITLE, f"""    invoke-static {{v12}}, {HOOK}editorTitle({SESSION}){STRING}

    move-result-object v1"""),
    (CELLS, f"""    move-object/from16 v0, v21

    invoke-static {{v12, v0, v7}}, {HOOK}currentOnly({SESSION}[DI){STRING}

    move-result-object v0

    if-nez v0, :caption_399s26

""" + CELLS),
    (CAPTION, "    :caption_399s26\n" + CAPTION),
))
CALLS["Designer398s", "rebuild", f"({PANEL})V"] = {
    (STATS, "editorTitle", f"({SESSION}){STRING}"): 1,
    (STATS, "currentOnly", f"({SESSION}[DI){STRING}"): 1,
}

# Snapshot.<init> has 36 registers. v2 is dead at the final values store.
# Take the template from p1 (v35) and keep v0 and the v3 array intact.
VALUES = f"    iput-object v3, v0, {SHOT}->values:[D"
EDITS[SNAPSHOT].append((VALUES, f"""    move-object/from16 v2, p1

    invoke-static {{v2, v3}}, {HOOK}snapshot({T}[D)V

""" + VALUES))
CALLS[SNAPSHOT, "<init>", f"({T})V"] = {(STATS, "snapshot", f"({T}[D)V"): 1}

# The comparison's v0/v1 hold the edited and saved templates. In addStat,
# v0/v1/v7 are panel, label and stat index. Keep the wide values in v2..v5.
SAVED = (f"    invoke-static {{v1, v2, v3}}, {P}FormationRefit;->saved({P}DivisionModel$State;J){T}\n\n"
         "    move-result-object v1")
FORMAT = "    move/from16 v7, p3\n\n    move v9, v12"
EDITS[UI].extend((
    (SAVED, SAVED + f"""

    invoke-static {{v0, v1}}, {HOOK}prior({T}{T}){T}

    move-result-object v1"""),
    (FORMAT, FORMAT + f"""

    invoke-static {{v0, v7, v1}}, {HOOK}label({PANEL}I{STRING}){STRING}

    move-result-object v1

    invoke-static {{v0, v7}}, {HOOK}format({PANEL}I)I

    move-result v7"""),
))
CALLS[UI, "compare", f"({PANEL})V"] = {(STATS, "prior", f"({T}{T}){T}"): 1}
CALLS[UI, "addStat", f"({PANEL}{SHOT}{SHOT}I)V"] = {
    (STATS, "label", f"({PANEL}I{STRING}){STRING}"): 1,
    (STATS, "format", f"({PANEL}I)I"): 1,
}


def _transform(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unexpected stats target {name}")
    for before, after in EDITS[name]:
        old, new = (after, before) if reverse else (before, after)
        if source.count(old) != 1:
            raise ValueError(f"Missing or ambiguous stats anchor in {name}: {old[:70]!r}")
        source = source.replace(old, new)
    return source


def restore(name: str, source: str) -> str:
    original = _transform(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Stats baseline mismatch in {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        updated = _transform(name, source, False)
        restore(name, updated)
        newline = "\r\n" if "\r\n" in raw else "\n"
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial stats installation")
    for path, data in staged.items():
        path.write_bytes(data)
