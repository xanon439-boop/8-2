"""Share fleet readiness, reset canceled HUD input and reconstruct legacy dates."""

import re

from v399s5_command import PACKAGE, P, method, once


SOURCES = ["src/v399s6/command/LegacyHistory399s6.java"]
FLEET = f"{P}NavalRules$Fleet;"
STATUS = f"{P}SeaBattle$Status;"
SEA = f"{P}SeaBattle;"
HUD = f"{P}HudInput399s;"
TEMPO = f"{P}Tempo390;"


def fleet_readiness(source):
    ready = f"{SEA}->missionReady399s6({FLEET})Z"
    score = f"    invoke-static {{p0}}, {P}NavalRules;->fleetSupremacyScore({FLEET})D"
    # The release decoder generates labels from instruction offsets.
    pattern = re.compile(
        rf"    iget-object v0, p0, {re.escape(FLEET)}->combat:{re.escape(STATUS)}\n\n"
        rf"    if-eqz v0, (:\w+)\n\n    iget v0, v0, {re.escape(STATUS)}->org:I\n\n"
        rf"    if-lez v0, (:\w+)\n\n    \1\n{re.escape(score)}"
    )

    def replace_score(body):
        match = pattern.search(body)
        if match is None:
            raise ValueError("The released naval score is missing its organization guard")
        return once(body, match[0], f"""    invoke-static {{p0}}, {ready}

    move-result v0

    if-eqz v0, {match[2]}

{score}""")

    source = method(source, f"score({FLEET})D", replace_score)
    for name in ("raid", "screen"):
        native = f"    invoke-static {{p0}}, {SEA}->{name}BeforeFuel230({FLEET})D"
        source = method(source, f"{name}({FLEET})D", lambda body: once(body, native, f"""    invoke-static {{p0}}, {ready}

    move-result v0

    if-nez v0, :mission_ready

    const-wide/16 v0, 0x0

    return-wide v0

    :mission_ready
{native}"""))
    return source + f"""
.method private static missionReady399s6({FLEET})Z
    .registers 2

    iget-object v0, p0, {FLEET}->combat:{STATUS}

    if-eqz v0, :ready

    iget v0, v0, {STATUS}->org:I

    if-lez v0, :unready

    :ready
    const/4 v0, 0x1

    return v0

    :unready
    const/4 v0, 0x0

    return v0
.end method
"""


def hud_pointers(source):
    state = f"""    const/4 v0, 0x0

    .line 10
    sput v0, {HUD}->outside:I

    sput v0, {HUD}->captured:I"""
    source = method(source, "cancel()V", lambda body: once(
        body, state, f"    invoke-static {{}}, {HUD}->clearPointers399s6()V"))
    source = method(source, "route(IIII)Z", lambda body: once(body, "    shl-int v5, v3, p3", f"""    shl-int v5, v3, p3

    if-nez p0, :pointer_state_known

    not-int v6, v5

    sget v7, {HUD}->outside:I

    and-int/2addr v7, v6

    sput v7, {HUD}->outside:I

    sget v7, {HUD}->captured:I

    and-int/2addr v7, v6

    sput v7, {HUD}->captured:I

    :pointer_state_known"""))
    return source + f"""
.method static clearPointers399s6()V
    .registers 1

{state}

    return-void
.end method
"""


def system_cancel(source):
    native = f"    invoke-static {{}}, {P}TradeDesk400;->cancelInteraction()V"
    return method(source, "systemCancel()V", lambda body: once(
        body, native, f"    invoke-static {{}}, {HUD}->clearPointers399s6()V\n\n" + native))


def rewind(source):
    start = "    const/4 v0, 0x0\n\n    move v1, v0"
    return method(source, "backwardsDays(Ljava/util/List;I)Ljava/util/List;", lambda body: once(body, start, f"""    invoke-static {{p0, p1}}, {TEMPO}->rewindLegacy399s6(Ljava/util/List;I)Z

    move-result v0

    if-eqz v0, :ordinary_rewind

    return-object p0

    :ordinary_rewind
{start}"""))


def legacy_clock(source):
    reset = f"    invoke-static {{}}, {P}LegacyEconomyClock399s5;->reset()V"
    for signature in ("newWorld()V", "loadClock(I)V"):
        source = method(source, signature, lambda body: once(
            body, reset, reset + f"\n\n    invoke-static {{}}, {P}LegacyHistory399s6;->reset()V"))
    return source + f"""
.method static rewindLegacy399s6(Ljava/util/List;I)Z
    .registers 3

    sget v0, {TEMPO}->cutover:I

    invoke-static {{p0, p1, v0}}, {P}LegacyHistory399s6;->rewind(Ljava/util/List;II)Z

    move-result v0

    return v0
.end method
"""


def apply(smali_root):
    folder = smali_root / PACKAGE
    edits = {"SeaBattle": fleet_readiness, "Gesture379a": system_cancel,
             "HudInput399s": hud_pointers, "Game_Calendar": rewind, "Tempo390": legacy_clock}
    changes = {}
    for name, transform in edits.items():
        path = folder / f"{name}.smali"
        changes[path] = transform(path.read_text(encoding="utf-8"))
    for path, source in changes.items():
        path.write_text(source, encoding="utf-8")
