"""Naval warfare hooks for the v399s14 smali tree."""
import re
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
NAVAL = P + "NavalWarfare399s14;->"
STATE = P + "NavalRules$SavedState;"
PLAN = P + "BattlePlans$Plan;"
FLEET = P + "NavalRules$Fleet;"
CONTACT = P + "SeaBattle$Contact;"
REPORT = P + "NavalEngagement$Report;"
LINE = P + "NavalEngagement$FleetLine;"
LIST = "Ljava/util/List;"


def method(text, signature, registers, edit):
    header = r"(?m)^\.method (?:private )?static " + re.escape(signature) + r"$"
    matches = list(re.finditer(header, text))
    if len(matches) != 1:
        raise ValueError("Expected one static method: " + signature)
    start = matches[0].end() + 1
    end = text.index(".end method", start)
    body = text[start:end]
    counts = registers if isinstance(registers, tuple) else (registers,)
    if not body.startswith(tuple(f"    .registers {n}\n" for n in counts)) or ".method " in body:
        raise ValueError("Unexpected method layout: " + signature)
    return text[:start] + edit(body) + text[end:]


def replace_ops(body, old, new):
    call, = [op.split(NAVAL)[1] for op in new if NAVAL in op]
    count = body.count(NAVAL + call.split("(")[0] + "(")
    if count > 1:
        raise ValueError("Duplicate hook: " + call)
    gap = r"(?:[ \t]+#.*)?\n(?:[ \t]*(?:\.line \d+)?\n)*    "
    pattern = r"(?m)^    " + gap.join(map(re.escape, new if count else old)) + r"(?:[ \t]+#.*)?$"
    hits = list(re.finditer(pattern, body))
    if len(hits) != 1:
        raise ValueError("Unexpected instruction context: " + call)
    if count:
        return body
    block = "\n".join("    " + op for op in new)
    return body[:hits[0].start()] + block + body[hits[0].end():]


def manage(body):
    peace = f"invoke-static {{p0, p1}}, {P}WarAtSea;->peace(I{STATE})V"
    defend = [f"invoke-static {{p0, p1}}, {P}MaritimePlans;->defend(I{STATE})Z",
              "move-result v3", "if-eqz v3, :cond_41", "return-void"]
    body = replace_ops(body, [peace, *defend],
                       [peace, f"invoke-static {{p0, p1}}, {NAVAL}coordinateLandingFleets(I{STATE})V",
                        *defend])
    # v0 remains the actual war flag passed to the s11 dispatch hook.
    war = [f"invoke-virtual {{v0}}, {P}Civilization;->isAtWar()Z", "move-result v0"]
    dispatch = [f"invoke-static {{p0, p1, v0}}, {P}AiCoastalSortie;->dispatch(I{STATE}Z)V",
                ":cond_4d", "return-void"]
    body = replace_ops(body, [*war, "if-nez v0, :cond_4d", *dispatch],
                       [*war, "if-eqz v0, :s14_dispatch",
                        f"invoke-static {{p0}}, {NAVAL}shouldAllowWartimeSortie(I)Z",
                        "move-result v3", "if-eqz v3, :cond_4d", ":s14_dispatch", *dispatch])
    if body.count(":s14_dispatch") != 2:
        raise ValueError("Conflicting dispatch label")
    return body


def landing(body):
    # The old read clamp would make the helper's hard timeout unreachable.
    read = ["invoke-virtual {v14}, Ljava/lang/Number;->intValue()I", "move-result v0",
            "const/16 v14, 0x8", "invoke-static {v14, v0}, Ljava/lang/Math;->min(II)I",
            "move-result v0", "const/4 v14, 0x0"]
    body = replace_ops(body, read, [*read[:2], f"invoke-static {{}}, {NAVAL}landingStallReadLimit()I",
                                   "move-result v14", *read[3:]])

    # v1 holds the plan. p0 is v42 and needs move/from16.
    wait = ["invoke-interface {v10, v13, v14}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
            "const/16 v10, 0x8", "if-lt v0, v10, :cond_3b7"]
    prune = ["invoke-interface {v8, v13}, Ljava/util/List;->add(Ljava/lang/Object;)Z",
             ":cond_3b7", "move-object/from16 v25, v15"]
    return replace_ops(body, [*wait, *prune],
                       [*wait, "move/from16 v14, p0",
                        f"invoke-static {{v14, v1, v0}}, {NAVAL}shouldPauseLandingStallForPlan(I{PLAN}I)Z",
                        "move-result v10", "if-nez v10, :cond_3b7", *prune])


def exchange(body):
    damage = ["invoke-static {v11, v12, v9, v10}, Ljava/lang/Math;->min(DD)D",
              "move-result-wide v9", "div-double/2addr v9, v11"]
    hit = [f"iget-object v5, v1, {CONTACT}->fleet:{FLEET}",
           f"invoke-static {{v5, v9, v10}}, {P}SeaBattle;->hit({FLEET}D)I"]
    return replace_ops(body, [*damage, *hit],
                       [*damage, f"invoke-static {{v9, v10}}, {NAVAL}scaleNavalDamage(D)D",
                        "move-result-wide v9", *hit])


def hit(body):
    if not re.search(r"(?m)^[ \t]*:goto_cd[ \t]*(?:#.*)?\n"
                     r"[ \t]*const-wide/16 v4, 0x0[ \t]*(?:#.*)?$", body):
        raise ValueError("Expected :goto_cd followed by const-wide/16 v4, 0x0 in SeaBattle.hit")
    multiply = "mul-double/2addr v4, v6"
    roll = f"invoke-static {{v4, v5}}, {P}SeaBattle;->rollHits386(D)I"
    body = replace_ops(body, [multiply, roll],
                       [multiply, f"invoke-static {{v4, v5}}, {NAVAL}scaleNavalHits(D)D",
                        "move-result-wide v4", roll])
    pick = [f"invoke-static {{v8, v9}}, {P}NavalFire300;->pick([ILjava/util/Random;)I",
            "move-result v8"]
    decode = ["move v9, v2", ":goto_48", f"iget-object v10, v0, {FLEET}->ships:[I"]
    return replace_ops(body, [*pick, *decode],
                       [*pick, f"iget-object v9, v0, {FLEET}->ships:[I",
                        f"iget-object v10, v3, {P}SeaBattle$Status;->hull:[[I",
                        "const/4 v11, 0x0",
                        f"invoke-static {{v8, v9, v10, v11}}, {NAVAL}pickFocusedTargetIndex(I[I[[II)I",
                        "move-result v8", "if-ltz v8, :goto_cd", *decode])


def spots(body):
    # Compare in [0,1] units, keeping the original deterministic roll.
    roll = ["add-long/2addr v3, p0", "rem-long/2addr v3, p0"]
    branch = "if-gez p0, :cond_72"
    return replace_ops(body, [*roll, "int-to-long p0, v0", "cmp-long p0, v3, p0", branch],
                       [*roll, "long-to-double v5, p0", "int-to-double v7, v0",
                        "div-double/2addr v7, v5",
                        f"invoke-static {{v7, v8}}, {NAVAL}scaleEngagementChance(D)D",
                        "move-result-wide v7", "long-to-double v3, v3",
                        "div-double/2addr v3, v5", "cmpg-double p0, v3, v7", branch])


def reports(body):
    old = [f"iget-object v0, p0, {REPORT}->lines:{LIST}", "if-eqz v0, :cond_20",
           f"iget-object p0, p0, {REPORT}->lines:{LIST}",
           "invoke-interface {p0}, Ljava/util/List;->iterator()Ljava/util/Iterator;",
           "move-result-object p0", ":cond_a",
           "invoke-interface {p0}, Ljava/util/Iterator;->hasNext()Z",
           "move-result v0", "if-eqz v0, :cond_20",
           "invoke-interface {p0}, Ljava/util/Iterator;->next()Ljava/lang/Object;",
           "move-result-object v0", f"instance-of v1, v0, {LINE}",
           "if-eqz v1, :cond_a", f"check-cast v0, {LINE}",
           f"iget v0, v0, {LINE}->civ:I", "if-ne v0, p1, :cond_a",
           "const/4 p0, 0x1", "return p0", ":cond_20", "const/4 p0, 0x0", "return p0"]
    return replace_ops(body, old, [
        f"invoke-static {{p0, p1}}, {NAVAL}hasRealLosses({REPORT}I)Z",
        "move-result v0", "return v0"])


HEADING_ARGS = f"(Ljava/lang/StringBuilder;{REPORT}I)V"


def heading(body):
    # Keep p1 and p2 intact through both waiting386 branches.
    start = [f"invoke-static {{p0, p1, p2}}, {P}Fleet397v;->brief{HEADING_ARGS}",
             f"iget-object v0, p1, {REPORT}->waiting386:Ljava/util/Set;",
             "if-eqz v0, :cond_18"]
    box = "invoke-static {p2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;"
    contains = "Ljava/util/Set;->contains(Ljava/lang/Object;)Z"
    notice = r'"\n\u9996\u6b21\u63a5\u654c \u00b7 \u672c\u56de\u5408\u6682\u7f13\u4ea4\u706b"'
    append = "Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;"
    old = [".registers 4", *start, f"iget-object p1, p1, {REPORT}->waiting386:Ljava/util/Set;",
           box, "move-result-object p2", f"invoke-interface {{p1, p2}}, {contains}",
           "move-result p1", "if-eqz p1, :cond_18", f"const-string p1, {notice}",
           f"invoke-virtual {{p0, p1}}, {append}", ":cond_18", "return-void"]
    new = [".registers 5", *start, f"iget-object v0, p1, {REPORT}->waiting386:Ljava/util/Set;",
           box, "move-result-object v1", f"invoke-interface {{v0, v1}}, {contains}",
           "move-result v0", "if-eqz v0, :cond_18", f"const-string v0, {notice}",
           f"invoke-virtual {{p0, v0}}, {append}", ":cond_18",
           f"invoke-static {{p0, p1, p2}}, {NAVAL}appendClearBattleSummary{HEADING_ARGS}", "return-void"]
    return replace_ops(body, old, new)


def apply(smali_dir: str):
    root = Path(smali_dir) / PKG
    zone = P + "NavalRules$SeaZone;"
    round_type = P + "NavalEngagement$Round;"
    hooks = {
        "NavalRules": [(f"aiManage(I{STATE})V", 11, manage)],
        "LandingPlan": [(f"step(I{PLAN})V", 44, landing)],
        "NavalCombat386": [(f"exchange({zone}{round_type}{LIST}Ljava/util/Map;)V", 27, exchange)],
        "SeaBattle": [(f"hit({FLEET}D)I", 24, hit),
                      (f"spots({CONTACT}{CONTACT}I)Z", 12, spots)],
        "NavalAlerts386": [(f"heading{HEADING_ARGS}", (4, 5), heading)],
        "SeaReports": [(f"hasLosses({REPORT}I)Z", 4, reports)],
    }
    pending = {}
    for name, edits in hooks.items():
        path = root / (name + ".smali")
        original = text = path.read_text(encoding="utf-8")
        for signature, registers, edit in edits:
            text = method(text, signature, registers, edit)
        checked = text
        for signature, registers, edit in edits:
            checked = method(checked, signature, registers, edit)
        if checked != text:
            raise ValueError("Non-idempotent naval patch: " + name)
        if original != text:
            pending[path] = text
    for path, text in pending.items():
        path.write_text(text, encoding="utf-8")