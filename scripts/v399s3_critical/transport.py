"""Keep a country's retreat pending until its transport delivery has settled."""

import re

from patch388 import PKG


P = f"L{PKG}/"
GAME = f"{P}Game;"
BITSET = "Ljava/util/BitSet;"
WORK = f"{P}ReleaseState$Work;"
PHASE = f"{P}PhaseSettlement;"
NAVAL = f"{P}NavalSettlement;"
PHASE_ARGS = GAME + BITSET * 2 + "IZ"
DEFERRED_ARGS = PHASE_ARGS + BITSET + "Z"
RETREAT_ARGS = GAME + "I" + BITSET + "Z"
REPLAY = f"{P}PendingTurnReplay;"
BLOCKED = f"{P}NavalSettlement$Blocked;"
ARMY = f"{P}DivisionModel$State;"
RETREAT_REPLAY_ARGS = WORK + "I" + ARMY
RETREAT_RUN = f"{P}DeferredTransportRetreat;"


def once(text, before, after):
    if text.count(before) != 1:
        raise ValueError(f"Expected a unique transport patch point: {before!r}")
    return text.replace(before, after, 1)


def edit(path, signature, change):
    text = path.read_text(encoding="utf-8")
    pattern = re.compile(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(text))
    if len(matches) != 1:
        raise ValueError(f"Expected one {path.name} method {signature}")
    match = matches[0]
    path.write_text(text[:match.start()] + change(match[0]) + text[match.end():], encoding="utf-8")


def add_naval_readiness(method):
    return method + f"""

.method static retreatReady({GAME}I)Z
    .registers 4

    iget v0, p0, {GAME}->campaignPhaseMask:I

    and-int/lit8 v0, v0, 0x10

    if-nez v0, :ready

    iget-object v0, p0, {GAME}->navalTurnWork:{BITSET}

    if-nez v0, :check_receipt

    # Old interrupted saves without a receipt use the existing no-replay migration.
    iget-boolean v1, p0, {GAME}->phaseNavyUnresolved:Z

    if-nez v1, :ready

    :check_receipt
    invoke-static {{v0, p1}}, {NAVAL}->retreatReceiptReady({BITSET}I)Z

    move-result v0

    return v0

    :ready
    const/4 v0, 0x1

    return v0
.end method

.method static retreatReceiptReady({BITSET}I)Z
    .registers 5

    if-eqz p0, :check_port

    const/4 v0, 0x3

    invoke-virtual {{p0, v0}}, {BITSET}->get(I)Z

    move-result v0

    if-nez v0, :ready

    invoke-static {{p1}}, {NAVAL}->slot(I)I

    move-result v0

    const/4 v1, 0x2

    invoke-virtual {{p0, v1}}, {BITSET}->get(I)Z

    move-result v1

    if-nez v1, :slot_ready

    # Match work() conversion from the legacy country stride.
    add-int/lit8 v0, v0, -0x10

    :slot_ready
    invoke-virtual {{p0, v0}}, {BITSET}->get(I)Z

    move-result v0

    if-nez v0, :ready

    :check_port
    invoke-static {{p1}}, {P}NavalIndustry;->hasPort(I)Z

    move-result v0

    xor-int/lit8 v0, v0, 0x1

    return v0

    :ready
    const/4 v0, 0x1

    return v0
.end method"""


def advance(method):
    early = f"    and-int/lit16 v7, v7, 0x400"
    method = once(method, early, "    const/4 v13, 0x0\n\n" + early)
    first = f"    sget-object v7, {PHASE}->retreats:{BITSET}"
    start = method.index(first)
    match = re.search(r"    if-eqz v7, (?P<label>:\w+)", method[start:])
    if match is None:
        raise ValueError("Expected the closing branch for the initial retreat pass")
    last = f"    iput v7, v1, {GAME}->campaignPhaseMask:I"
    end = method.index(last, start) + len(last)
    method = method[:start] + f"""    new-instance v13, {BITSET}

    invoke-direct {{v13}}, {BITSET}-><init>()V

    invoke-static {{v1, v2, v13, v5}}, {PHASE}->settleRetreats({RETREAT_ARGS})V""" + method[end:]
    late = f"    invoke-static {{}}, {P}PhaseClock380h;->navyDone()V"
    return once(method, late, f"""    # Retry only countries deferred for transport, not another failure in retreat execution.
    if-eqz v13, :transport_retry_done

    invoke-virtual {{v13}}, {BITSET}->isEmpty()Z

    move-result v3

    if-nez v3, :transport_retry_done

    invoke-static {{v1, v2, v13, v4}}, {PHASE}->settleRetreats({RETREAT_ARGS})V

    :transport_retry_done
{late}""")


def army_phase(method):
    internal = once(method, f" settleArmyPhase({PHASE_ARGS})Z", f" settleArmyPhaseWithTransports({DEFERRED_ARGS})Z")
    internal = once(internal, "    .registers 8", "    .registers 10")
    # p0 becomes the current country when the loop starts. Keep the game in v1
    # after selecting the saved work bitmap, where the work object is no longer used.
    anchor = f"    invoke-virtual {{p1}}, {BITSET}->clear()V"
    internal = once(internal, anchor, f"    move-object v1, p0\n\n{anchor}")

    call = f"    invoke-static {{p0, p3, p4}}, {PHASE}->settleArmyStep(IIZ)Z"
    next_country = re.search(r"    if-eqz v0, (?P<label>:\w+)\n\n" + re.escape(call), internal)
    if next_country is None:
        raise ValueError("Expected country loop and retreat execution")
    label = next_country["label"]
    internal = once(internal, call, f"""    if-eqz p5, :settle_country

    if-eqz p6, :check_transport

    invoke-virtual {{p5, p0}}, {BITSET}->get(I)Z

    move-result v0

    if-eqz v0, {label}

    :check_transport
    invoke-static {{v1, p0}}, {NAVAL}->retreatReady({GAME}I)Z

    move-result v0

    if-nez v0, :settle_country

    invoke-virtual {{p5, p0}}, {BITSET}->set(I)V

    goto {label}

    :settle_country
{call}""")
    return f""".method private static settleArmyPhase({PHASE_ARGS})Z
    .registers 12

    move-object v0, p0

    move-object v1, p1

    move-object v2, p2

    move v3, p3

    move v4, p4

    const/4 v5, 0x0

    const/4 v6, 0x0

    invoke-static/range {{v0 .. v6}}, {PHASE}->settleArmyPhaseWithTransports({DEFERRED_ARGS})Z

    move-result v0

    return v0
.end method

{internal}

.method private static settleRetreats({RETREAT_ARGS})V
    .registers 11

    iget v0, p0, {GAME}->campaignPhaseMask:I

    and-int/lit16 v0, v0, 0x400

    if-nez v0, :done

    move-object v0, p0

    sget-object v1, {PHASE}->retreats:{BITSET}

    sget-object v2, {PHASE}->olderRetreats:{BITSET}

    move v3, p1

    const/4 v4, 0x0

    move-object v5, p2

    move v6, p3

    invoke-static/range {{v0 .. v6}}, {PHASE}->settleArmyPhaseWithTransports({DEFERRED_ARGS})Z

    move-result v0

    if-eqz v0, :done

    iget v0, p0, {GAME}->campaignPhaseMask:I

    or-int/lit16 v0, v0, 0x400

    iput v0, p0, {GAME}->campaignPhaseMask:I

    :done
    return-void
.end method"""


def replay_country(method):
    start_prefix = f"    iget-object p3, p0, {WORK}->retreat:{BITSET}"
    start = method.index(start_prefix)
    stop_prefix = f"    iget-object p3, p0, {WORK}->exercise:{BITSET}"
    stop = method.index(stop_prefix, start)
    chunk = method[start:stop]
    boundary = re.search(r"    if-eqz p3, (?P<skip>:\w+)", chunk)
    if boundary is None:
        raise ValueError("Expected the saved retreat phase skip")
    skip = boundary["skip"]
    label = chunk.index(f"    {skip}\n")
    end = chunk.rfind("\n    .line ", 0, label)
    if end == -1 or not re.fullmatch(r"\n    \.line [0-9]+\n", chunk[end:label]):
        end = label
    retreat = chunk[:end].replace(skip, ":retreat_done")
    retreat = re.sub(r"\bp3\b", "v1", retreat)
    retreat = re.sub(r"\bp4\b", "v2", retreat)
    anchor = f"    const/4 v0, 0x2"
    retreat = once(retreat, anchor, f"""    invoke-static {{p0, p1}}, {REPLAY}->waitingForTransport({WORK}I)Z

    move-result v0

    if-nez v0, :retreat_done

{anchor}""")
    method = method[:start] + f"""    invoke-static {{p0, p1, p2}}, {REPLAY}->replayRetreatCountry({RETREAT_REPLAY_ARGS})V

""" + method[start + end:stop].replace(f"    {skip}\n", "") + method[stop:]
    return method + f"""

.method static replayRetreatCountry({RETREAT_REPLAY_ARGS})V
    .registers 6

{retreat}
    :retreat_done
    return-void
.end method

.method private static waitingForTransport({WORK}I)Z
    .registers 4

    iget-object v0, p0, {WORK}->retreat:{BITSET}

    if-eqz v0, :not_waiting

    invoke-virtual {{v0, p1}}, {BITSET}->get(I)Z

    move-result v0

    if-eqz v0, :not_waiting

    iget-object v0, p0, {WORK}->naval:{BITSET}

    if-eqz v0, :not_waiting

    invoke-static {{v0, p1}}, {NAVAL}->retreatReceiptReady({BITSET}I)Z

    move-result v0

    xor-int/lit8 v0, v0, 0x1

    return v0

    :not_waiting
    const/4 v0, 0x0

    return v0
.end method"""


def replay(method):
    method = once(method, "    .registers 19", "    .registers 20")
    # Keep a local receipt of departures gated by transport in the first pass.
    method = once(method, "    new-array v8, v7, [Z", f"""    new-array v8, v7, [Z

    new-instance v0, {BITSET}

    invoke-direct {{v0}}, {BITSET}-><init>()V

    move-object/16 v16, v0

    invoke-static/range {{p0 .. p0}}, {REPLAY}->roster({WORK})Ljava/util/Map;

    move-result-object v0""")
    # The initial roster load was moved below initialization to preserve v0.
    method = once(method, f"""    invoke-static/range {{p0 .. p0}}, {REPLAY}->roster({WORK})Ljava/util/Map;

    move-result-object v0

    .line 88
""", "")
    first = f"    invoke-static {{v14, v15}}, {P}PhaseClock;->run(ILjava/lang/Runnable;)V"
    method = once(method, first, first + f"""

    invoke-static {{v6, v11}}, {REPLAY}->waitingForTransport({WORK}I)Z

    move-result v0

    if-eqz v0, :transport_wait_checked

    move-object/from16 v0, v16

    invoke-virtual {{v0, v11}}, {BITSET}->set(I)V

    :transport_wait_checked""")
    naval = f"    invoke-static {{v6, v0}}, {REPLAY}->replayNaval({WORK}{BLOCKED})V"
    return once(method, naval, naval + f"""

    move-object/from16 v0, v16

    move/from16 v1, p1

    invoke-static {{v6, v0, v1}}, {REPLAY}->retryTransportRetreats({WORK}{BITSET}I)V""") + retry_transport_retreats()


def retry_transport_retreats():
    return f"""

.method private static retryTransportRetreats({WORK}{BITSET}I)V
    .registers 13

    invoke-virtual {{p1}}, {BITSET}->isEmpty()Z

    move-result v0

    if-nez v0, :done

    invoke-static {{p0, p2}}, {REPLAY}->retryWindow({WORK}I)Z

    move-result v0

    if-eqz v0, :done

    invoke-static {{p0}}, {REPLAY}->completeReceipt({WORK})Z

    move-result v0

    if-eqz v0, :done

    invoke-static {{p0}}, {REPLAY}->roster({WORK})Ljava/util/Map;

    move-result-object v0

    if-eqz v0, :done

    invoke-static {{p0}}, {REPLAY}->hasPlanSignature({WORK})Z

    move-result v1

    iget v2, p0, {WORK}->turn:I

    const/4 v3, 0x1

    :next_country
    invoke-virtual {{p1, v3}}, {BITSET}->nextSetBit(I)I

    move-result v3

    if-ltz v3, :done

    invoke-static {{p0, v3}}, {REPLAY}->waitingForTransport({WORK}I)Z

    move-result v4

    if-nez v4, :advance

    invoke-static {{v3}}, {P}DivisionRuntime;->active(I)Z

    move-result v4

    if-eqz v4, :advance

    invoke-static {{v3}}, {P}TurnRecovery;->landReady(I)Z

    move-result v4

    if-eqz v4, :advance

    invoke-static {{v3}}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;

    move-result-object v4

    invoke-interface {{v0, v4}}, Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;

    move-result-object v5

    check-cast v5, Ljava/lang/Long;

    if-eqz v5, :advance

    invoke-virtual {{v5}}, Ljava/lang/Long;->longValue()J

    move-result-wide v5

    invoke-static {{v3}}, {P}DivisionRuntime;->state(I){ARMY}

    move-result-object v7

    invoke-static {{v7, v1}}, {REPLAY}->signature({ARMY}Z)J

    move-result-wide v8

    cmp-long v5, v5, v8

    if-nez v5, :advance

    new-instance v5, {RETREAT_RUN}

    invoke-direct {{v5, p0, v3, v7}}, {RETREAT_RUN}-><init>({RETREAT_REPLAY_ARGS})V

    invoke-static {{v2, v5}}, {P}PhaseClock;->run(ILjava/lang/Runnable;)V

    invoke-static {{v7, v1}}, {REPLAY}->signature({ARMY}Z)J

    move-result-wide v8

    invoke-static {{v8, v9}}, Ljava/lang/Long;->valueOf(J)Ljava/lang/Long;

    move-result-object v5

    invoke-interface {{v0, v4, v5}}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

    :advance
    add-int/lit8 v3, v3, 0x1

    goto :next_country

    :done
    return-void
.end method"""


def retreat_runnable():
    return f""".class final {RETREAT_RUN}
.super Ljava/lang/Object;
.implements Ljava/lang/Runnable;

.field private final work:{WORK}
.field private final country:I
.field private final army:{ARMY}

.method constructor <init>({RETREAT_REPLAY_ARGS})V
    .registers 4

    invoke-direct {{p0}}, Ljava/lang/Object;-><init>()V

    iput-object p1, p0, {RETREAT_RUN}->work:{WORK}

    iput p2, p0, {RETREAT_RUN}->country:I

    iput-object p3, p0, {RETREAT_RUN}->army:{ARMY}

    return-void
.end method

.method public run()V
    .registers 4

    iget-object v0, p0, {RETREAT_RUN}->work:{WORK}

    iget v1, p0, {RETREAT_RUN}->country:I

    iget-object v2, p0, {RETREAT_RUN}->army:{ARMY}

    invoke-static {{v0, v1, v2}}, {REPLAY}->replayRetreatCountry({RETREAT_REPLAY_ARGS})V

    return-void
.end method
"""

def patch(tree):
    package = tree / PKG
    edit(package / "NavalSettlement.smali", f"finished({GAME})Z", add_naval_readiness)
    edit(package / "PhaseSettlement.smali", "advance(Z)V", advance)
    edit(package / "PhaseSettlement.smali", f"settleArmyPhase({PHASE_ARGS})Z", army_phase)
    edit(package / "PendingTurnReplay.smali", f"lambda$0({RETREAT_REPLAY_ARGS}Z[Z)V", replay_country)
    edit(package / "PendingTurnReplay.smali", f"replay({WORK}I{BLOCKED})V", replay)
    path = package / "DeferredTransportRetreat.smali"
    if path.exists():
        raise ValueError("DeferredTransportRetreat already exists")
    path.write_text(retreat_runnable(), encoding="utf-8")
