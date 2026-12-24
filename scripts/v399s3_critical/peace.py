"""Bind pending and executed peace proposals to a current WAR_TAG."""
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
GAME = f"L{PKG}/"
G = GAME + "Game;"
DATA = GAME + "PeaceTreaty_GameData;"
W = GAME + "War_GameData;"
HELPER = GAME + "PeaceIdentity399;"
DM = GAME + "DiplomacyManager;"
CFG = GAME + "CFG;"
RULES = GAME + "WarDiplomacyRules;"


def once(source, old, new):
    if source.count(old) != 1:
        raise ValueError(f"Peace patch expected one anchor: {old}")
    return source.replace(old, new, 1)


def edit(source, sig, transform):
    pattern = re.compile(r"(^\.method [^\n]*\b" + re.escape(sig) + r"\n.*?^\.end method)", re.M | re.S)
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise ValueError(f"Peace patch expected one method: {sig}")
    found = matches[0]
    return source[:found.start()] + transform(found[0]) + source[found.end():]


def direct(header, registers, body):
    return f"{header}\n    .registers {registers}\n\n{body}\n.end method"


def reply(source, operation):
    header = f".method protected static final {operation}PeaceTreaty(ILjava/lang/String;)V"
    lookup = (
        f"    sget-object v0, {CFG}->game:{G}\n\n"
        f"    invoke-virtual {{v0, p1}}, {G}->getPeaceTreaty_GameDataID(Ljava/lang/String;)I\n\n"
        "    move-result p1\n\n"
    )
    source = once(source, lookup, "")
    source = once(source, header, f".method static {operation}PeaceNative399(II)V")
    if operation == "accept":
        source = guard_native_resolution(source)
    wrapper = direct(header, 2, (
        f"    invoke-static {{p0, p1}}, {HELPER}->{operation}(ILjava/lang/String;)V\n\n"
        "    return-void"
    ))
    return wrapper + "\n\n" + source


def guard_native_resolution(source):
    first_effect = "    if-eqz v3, :cond_210b\n\n"
    source = once(source, first_effect, first_effect + (
        f"    invoke-static {{}}, {HELPER}->nativeStarted()V\n\n"
    ))
    for label in ("2ce", "2d1", "9f3", "b9d", "1fff", "1f8a"):
        pattern = re.compile(
            rf"(?m)^    :catch_{label}\n"
            r"(?:    move-exception p0\n\n    goto[^\n]*\n\n)?"
        )
        matches = list(pattern.finditer(source))
        if len(matches) != 1:
            raise ValueError(f"Missing native peace failure handler {label}")
        match = matches[0]
        replacement = (
            f"    :catch_{label}\n"
            "    move-exception p0\n\n"
            f"    invoke-static {{p0}}, {HELPER}->reportFailure(Ljava/lang/Throwable;)V\n\n"
            "    return-void\n\n"
        )
        source = source[:match.start()] + replacement + source[match.end():]
    finish_remove = "    invoke-interface {p0, p1}, Ljava/util/List;->remove(I)Ljava/lang/Object;"
    source = once(source, finish_remove,
                  finish_remove.replace("->remove(I)", "->get(I)"))
    cleanup = f"    invoke-static {{}}, {RULES}->postPeaceCleanup()V\n\n"
    return once(source, cleanup, cleanup + (
        f"    invoke-static {{}}, {HELPER}->nativeSucceeded()V\n\n"
    ))


def send(source):
    header = f".method protected static final sendPeaceTreaty(ZI{DATA})V"
    source = once(source, header, f".method static sendPeaceNative399(ZI{DATA})V")
    prepare = f"    invoke-virtual {{p0, p1}}, {GAME}PeaceTreaty_Data;->preparePeaceTreatyToSend(I)V\n\n"
    source = once(source, prepare, prepare + (
        f"    invoke-static {{p2}}, {HELPER}->validToQueue({DATA})Z\n\n"
        "    move-result p0\n\n"
        "    if-nez p0, :valid_peace_to_queue\n\n"
        "    return-void\n\n"
        "    :valid_peace_to_queue\n"
    ))
    return direct(header, 3, (
        f"    invoke-static {{p0, p1, p2}}, {HELPER}->send(ZI{DATA})V\n\n"
        "    return-void"
    )) + "\n\n" + source


def queued(source):
    source = once(source, f"{GAME}WarRepair195;->enqueued({DATA})Z", f"{HELPER}->prepareQueued({DATA})Z")
    before, marker, remainder = source.partition("    .line 895\n    :cond_69\n")
    if not marker or remainder.count(".end method") != 1:
        raise ValueError("Missing start of forced acceptance")
    return before + marker + (
        f"    invoke-static {{p0}}, {HELPER}->force({DATA})V\n\n"
        "    .line 909\n"
        "    :cond_d8\n"
        "    return-void\n"
        ".end method"
    )


def remove_war(source):
    header = ".method public final removeWarData(I)V"
    source = once(source, header, ".method final removeWarNative399(I)V")
    size_update = f"    iput p1, p0, {G}->iWarsSize:I\n\n"
    source = once(source, size_update, size_update + (
        f"    invoke-static {{p0}}, {HELPER}->refreshIndexes({G})V\n\n"
    ))
    return direct(header, 2, (
        f"    invoke-static {{p0, p1}}, {HELPER}->removeWar({G}I)V\n\n"
        "    return-void"
    )) + "\n\n" + source


def patch(tree):
    folder = tree / PKG
    changed = {}
    name = "DiplomacyManager"
    source = (folder / f"{name}.smali").read_text()
    for kind in ("accept", "decline"):
        source = edit(source, f"{kind}PeaceTreaty(ILjava/lang/String;)V",
                      lambda body: reply(body, kind))
    changed[name] = edit(source, f"sendPeaceTreaty(ZI{DATA})V", send)

    name = "WarRepair195"
    source = (folder / f"{name}.smali").read_text()
    changed[name] = edit(source, "pendingTreaty(I)Z", lambda body: direct(
        ".method static pendingTreaty(I)Z", 1,
        f"    invoke-static {{p0}}, {HELPER}->pending(I)Z\n\n"
        "    move-result p0\n\n"
        "    return p0",
    ))

    name = "WarDiplomacyRules"
    source = (folder / f"{name}.smali").read_text()
    changed[name] = edit(source, f"onPeaceTreatySent({DATA})V", queued)

    name = "Message_PeaceTreaty"
    source = (folder / f"{name}.smali").read_text()
    changed[name] = edit(source, "onAction(I)V", lambda body: once(
        body, f"    invoke-virtual {{v0, v1}}, {G}->getPeaceTreaty_GameDataID(Ljava/lang/String;)I",
        f"    invoke-static {{v1}}, {HELPER}->viewIndex(Ljava/lang/String;)I",
    ))

    name = "Game"
    source = (folder / f"{name}.smali").read_text()
    changed[name] = edit(source, "removeWarData(I)V", remove_war)

    name = "AI_Style"
    source = (folder / f"{name}.smali").read_text()
    changed[name] = once(
        source, f"    invoke-virtual {{v5, v1, v7}}, {G}->getPeaceTreaty_GameData_AlreadySent(II)Z",
        f"    invoke-static {{v5, v4, v1, v7}}, {HELPER}->alreadySent({G}III)Z",
    )

    name = "CFG"
    source = (folder / f"{name}.smali").read_text()
    start = "\n    :pswitch_f03\n"
    stop = f"    invoke-static {{v1, v2, v3}}, {DM}->sendPeaceTreaty(ZI{DATA})V"
    if source.count(start) != 1 or source.count(stop) != 1:
        raise ValueError("Expected unique player confirmation entry")
    before, _, suffix = source.partition(start)
    current, marker, after = suffix.partition(stop)
    if f"{G}->getWar(I){W}" not in current:
        raise ValueError("Missing player send cached war lookup")
    new = (
        "    const/4 v1, 0x0\n\n"
        f"    sget-object v2, {CFG}->game:{G}\n\n"
        f"    sget v3, {CFG}->PLAYER_TURNID:I\n\n"
        f"    invoke-virtual {{v2, v3}}, {G}->getPlayer(I){GAME}Player;\n\n"
        "    move-result-object v2\n\n"
        f"    invoke-virtual {{v2}}, {GAME}Player;->getCivID()I\n\n"
        "    move-result v2\n\n"
        f"    sget-object v3, {CFG}->peaceTreatyData:{GAME}PeaceTreaty_Data;\n\n"
        f"    iget-object v3, v3, {GAME}PeaceTreaty_Data;->peaceTreatyGameData:{DATA}\n\n"
    )
    changed[name] = before + start + new + marker + after

    for name, content in changed.items():
        (folder / f"{name}.smali").write_text(content)
