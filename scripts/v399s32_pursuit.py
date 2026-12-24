"""Reversible s31 land resolution and recovery hooks, no new DEX registers."""
from hashlib import sha256
from pathlib import Path
from v399s10_startup import P, PKG

TARGETS = {
    "DivisionCombat": "6c0b166c9fcbcf48f4b0855a9642e7f17e839ccb30e07606bd599a16c770f5eb",
    "DivisionManeuver": "1ae45502079e7dd47a2d638b091cb02b24ccbbdc9dd43828819a169b87790631",
    "PhaseClock380h": "f163802b105a36a670a63eac72f01fa775f1b1f6df2a996e1f55cd35d8dd54df",
}
PATCHED = {
    "DivisionCombat": "f8a189640eae3104502b018a7ed61fdd50cdd331700073f06cf687987830192e",
    "DivisionManeuver": "aeaad3c0177fe407ae02487eea14f1babe27d39d66d2d683adb58f89b5b3667b",
    "PhaseClock380h": "a0dcf4a185e4ae1b9043dd2c9e721222f013a532036c57e5bfd1644567cbb5b8",
}
D, F, B = (P + s + ";" for s in ("DivisionModel$Division", "DivisionCombat$Force", "Pursuit399s32"))
L, S = "Ljava/util/List;", "Ljava/util/Set;"
R = P + "Rally399s32;"
STAGE = f"    invoke-static {{}}, {R}->finish()V"
# v13/v14 are overwritten by count() after snapshot. v10 is the full list
# (later v59), preserving the final check even for sheltered divisions.
START = f"""    invoke-static {{v1, v10, v3, v4}}, {P}Daily398t;->open({L}{L}II)V

    invoke-static {{v10, v3, v4}}, {P}BattleLineRepair;->defending({L}II){L}"""
SURVEY = f"""    :goto_509
    invoke-interface/range {{v59 .. v59}}, {L}->iterator()Ljava/util/Iterator;"""
DECIDE = f"""    :cond_5b9
    iget v5, v2, {F}->c:I"""
ROUTES = f"""    if-nez v6, :cond_5e0

    move-object v8, v4

    iget-object v4, v2, {F}->d:{D}

    iget v6, v2, {F}->c:I

    iget-object v7, v2, {F}->d:{D}

    invoke-static {{v6, v7, v5}}, {P}DivisionManeuver;->destination(I{D}{L})I

    move-result v5

    sget v6, {P}Game_Calendar;->TURN_ID:I

    invoke-static {{v2, v5, v6}}, {P}Land397l;->forced({F}II)V"""
SWEEP = f"""    invoke-static {{}}, {P}ArmyTransit;->checkAll()V

    return-void

    :cond_3d"""
# v11 is dead on both paths to :goto_509 and reset to 1 after the loop.
# Leave the native commit, cancelOrdersFor and captureTrapped399c untouched.
EDITS = {
    "DivisionCombat": (
        (START, f"""    invoke-static {{v10}}, {B}->screen({L}){L}

    move-result-object v13

{START.replace("v10", "v13")}"""),
        (f"    invoke-static {{v1, v10, v4, v3}}, {P}CampaignOps;->snapshot",
         f"    invoke-static {{v1, v13, v4, v3}}, {P}CampaignOps;->snapshot"),
        (SURVEY, SURVEY.replace("    invoke-interface", f"""    move-object/from16 v5, v59

    invoke-static {{v5, v4, v3}}, {B}->begin({L}{S}I){B}

    move-result-object v11

    invoke-interface""")),
        (DECIDE, DECIDE.replace("    iget", f"""    invoke-static {{v11, v2}}, {B}->stay({B}{F})Z

    move-result v5

    if-nez v5, :cond_50d

    iget""")),
        (ROUTES, f"""    if-eqz v6, :s32_route

    invoke-static {{v11, v2}}, {B}->trapped({B}{F})V

    goto :cond_5e0

    :s32_route
    move-object v8, v4

    invoke-static {{v11, v2, v5}}, {B}->withdraw({B}{F}{L})V"""),
        (SWEEP, SWEEP.replace("    return-void", STAGE + "\n\n    return-void")),
    ),
    "DivisionManeuver": ((
        "    const-wide/high16 v7, 0x4014000000000000L    # 5.0\n\n    mul-double v3, v3, v7",
        f"    invoke-static {{p0, v3, v4}}, {R}->rate({D}D)D\n\n    move-result-wide v3"),),
    "PhaseClock380h": ((
        ".method static combatDone()V\n    .registers 3",
        ".method static combatDone()V\n    .registers 3\n\n" + STAGE),),
}
CALLS = {
    ("DivisionCombat", "turnlogBody_resolve", f"({L}I)V"): {
        ("Pursuit399s32", "screen", f"({L}){L}"): 1,
        ("Pursuit399s32", "begin", f"({L}{S}I){B}"): 1,
        ("Pursuit399s32", "stay", f"({B}{F})Z"): 1,
        ("Pursuit399s32", "trapped", f"({B}{F})V"): 1,
        ("Pursuit399s32", "withdraw", f"({B}{F}{L})V"): 1,
        ("DivisionCombat", "captureTrapped399c", f"({L}II)V"): 1,
    },
    ("DivisionCombat", "advance", "()V"): {("Rally399s32", "finish", "()V"): 1},
    ("PhaseClock380h", "combatDone", "()V"): {("Rally399s32", "finish", "()V"): 1},
    ("DivisionManeuver", "recover", f"({D}{P}DivisionModel$Resources;)Z"):
        {("Rally399s32", "rate", f"({D}D)D"): 1},
}


def digest(source):
    return sha256(source.encode()).hexdigest()


def convert(name, source, reverse=False):
    before, after = (PATCHED, TARGETS) if reverse else (TARGETS, PATCHED)
    if digest(source) != before[name]:
        raise ValueError("Unknown input for " + name)
    for old, new in EDITS[name]:
        if reverse:
            old, new = new, old
        if source.count(old) != 1:
            raise ValueError(f"Invalid anchor in {name}: {old[:40]}")
        source = source.replace(old, new, 1)
    if digest(source) != after[name]:
        raise ValueError("Wrong result for " + name)
    return source


def restore(name, source):
    return convert(name, source, True)


def patch_all(smali: Path):
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name in TARGETS:
        path = root / (name + ".smali")
        raw = path.read_bytes().decode()
        source = raw.replace("\r\n", "\n")
        if "\r" in source or "\r\n" in raw and "\n" in raw.replace("\r\n", ""):
            raise ValueError("Mixed line endings for " + name)
        if digest(source) == PATCHED[name]:
            restore(name, source)
            continue
        new = convert(name, source)
        if restore(name, new) != source:
            raise ValueError("Cannot restore " + name)
        staged[path] = new.replace("\n", "\r\n") if "\r\n" in raw else new
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial s32 patch")
    for path, source in staged.items():
        path.write_bytes(source.encode())
