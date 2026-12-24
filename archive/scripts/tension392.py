"""Restrict world tension growth to declarations, events, and national focuses."""
from pathlib import Path

from patch388 import P, cut, method, once

SNAP = P + "TensionBalance$Snapshot;"
BALANCE = P + "TensionBalance;->"
LEGACY = P + "Tension359;->"
QUEUE = P + "Tension390;->"
MIGRATE = P + "Tension392;->migrate(" + SNAP + ")V"
DECISION = P + "DecisionDesk$Decision;"


def edit(root, filename, signature, transform):
    path = root / (filename + ".smali")
    source = path.read_text(encoding="utf-8")
    path.write_text(method(source, signature, transform), encoding="utf-8")


def stop(signature, registers):
    return f".method static {signature}\n    .registers {registers}\n\n    return-void\n.end method"


def queue_source(source):
    source = method(source, "positive(" + SNAP + "IF)Z", lambda b: cut(
        b, "    const/4 v0, 0x4\n", "    const/4 p0, 0x1\n"))
    for signature, registers in (("claim(" + SNAP + "IIF)V", 4), ("treaty(" + SNAP + "IF)V", 3)):
        source = method(source, signature, lambda b: stop(signature, registers))
    source = method(source, "war(" + SNAP + "IIF)V", lambda b: once(
        b, "    :cond_61\n", "    :cond_61\n    if-eqz v3, :no_war_record392\n\n"))
    source = method(source, "war(" + SNAP + "IIF)V", lambda b: once(
        b, "\n    return-void\n", "\n    :no_war_record392\n    return-void\n"))
    return method(source, "migrateDeferred(" + SNAP + "F)V", lambda b: cut(
        b, "    cmpg-float v1, p1, v0\n", "    iput v0, p0, " + SNAP + "->deferredApplied",
        f"    const/4 v1, 0x0\n\n    :try_start_6\n"
        f"    invoke-static {{p0, v1, v1, p1}}, {QUEUE}append({SNAP}IIF)V\n\n"))


def ledger_source(source):
    source = method(source, "ledger()" + SNAP, lambda b: once(
        b, "    :cond_8\n", "    :cond_8\n    invoke-static {v0}, " + MIGRATE + "\n\n"))
    source = method(source, "restore()V", lambda b: once(
        b, "    :goto_be\n", "    :goto_be\n    invoke-static {v1}, " + MIGRATE + "\n\n"))
    source = method(source, "activityDelta(F)F", lambda b: once(
        b, "    .registers 1\n\n    return p0",
        "    .registers 2\n\n    const/4 v0, 0x0\n\n"
        "    invoke-static {p0, v0}, Ljava/lang/Math;->min(FF)F\n\n"
        "    move-result p0\n\n    return p0"))
    source = method(source, "set(F)V", lambda b: once(
        b, "    sub-float/2addr p0, v2\n",
        "    sub-float/2addr p0, v2\n\n"
        "    const/4 v2, 0x0\n\n"
        "    cmpl-float v2, p0, v2\n\n"
        "    if-gtz v2, :cond_35\n"))
    source = method(source, "breakdown()Ljava/lang/String;", breakdown)
    return method(source, "scriptOperation(Ljava/lang/String;DI)Z", script_operation)


def breakdown(body):
    body = once(body, r'\n%s \u00b7 \u5ba3\u6218 +%.1f \u00b7 \u5ba3\u79f0 +%.1f\n\u541e\u5e76/\u5176\u4ed6 %+.1f \u00b7 \u548c\u7ea6 %.1f\n\u9010\u6761\u56de\u843d %.1f \u00b7 \u56fd\u7b56\u4e8b\u4ef6 %+.1f',
                r'\n%1$s · 宣战 %2$+.1f · 事件与国策 %7$+.1f\n外交活动 %4$+.1f · 和平 %5$+.1f · 自然回落 %6$+.1f\n升温来源：事件、国策、实际宣战')
    start = body.index("    iget v3, v0, " + SNAP + "->deferredClaims:F")
    end = body.index("    iget-object v3, v0, " + SNAP + "->targetSource:Ljava/lang/String;", start)
    return body[:start] + body[end:]


def script_operation(body):
    body = once(body, "scriptOperation(Ljava/lang/String;DI)Z", "scriptOperation(Ljava/lang/String;DIZ)Z")
    body = once(body, "    .registers 11", "    .registers 13")
    anchor = f"    invoke-static {{v0}}, {BALANCE}targetOrValue({SNAP})F\n"
    body = once(body, anchor, "    move-object v7, v0\n\n" + anchor)
    anchor = "    move-result-wide v0\n"
    body = once(body, anchor, anchor + f"""
    if-eqz p4, :script_allowed392

    cmpl-double v4, v0, v2

    if-gtz v4, :cond_32

    iget v4, v7, {SNAP}->value:F

    float-to-double v4, v4

    cmpl-double v4, v0, v4

    if-gtz v4, :cond_32

    :script_allowed392
""")
    return f""".method static scriptOperation(Ljava/lang/String;DI)Z
    .registers 5

    const/4 v0, 0x0

    invoke-static {{p0, p1, p2, p3, v0}}, {BALANCE}scriptOperation(Ljava/lang/String;DIZ)Z

    move-result v0

    return v0
.end method

""" + body


def legacy_source(source):
    source = method(source, "claimDone(II)V", lambda b: stop("claimDone(II)V", 2))
    source = method(source, "treaty(" + P + "PeaceTreaty_GameData;)V", lambda b: f""".method static treaty({P}PeaceTreaty_GameData;)V
    .registers 2

    if-eqz p0, :done392

    const/4 v0, 0x0

    iput-boolean v0, p0, {P}PeaceTreaty_GameData;->pending359e:Z

    :done392
    return-void
.end method""")
    source = method(source, "decay(" + SNAP + "F)V", lambda b: once(
        b, "    add-double/2addr v4, v12\n",
        "    cmpg-float v9, v9, v11\n\n"
        "    if-ltz v9, :negative_entry392\n\n"
        "    add-double/2addr v4, v12\n\n"
        "    :negative_entry392\n"))
    source = method(source, "war(II)V", lambda b: cut(b, "    :cond_15\n", "    :cond_39\n", "    :cond_15\n"))
    return method(source, "scriptOperation(ILjava/lang/String;DI)Z", actor_script_operation)


def actor_script_operation(body):
    overload = once(body, "scriptOperation(ILjava/lang/String;DI)Z", "scriptOperation(ILjava/lang/String;DIZ)Z")
    overload = once(overload, "    .registers 7\n", "    .registers 8\n")
    overload = once(overload, f"invoke-static {{p1, p2, p3, p4}}, {BALANCE}scriptOperation(Ljava/lang/String;DI)Z",
                    f"invoke-static {{p1, p2, p3, p4, p5}}, {BALANCE}scriptOperation(Ljava/lang/String;DIZ)Z")
    return body + "\n\n" + overload


def campaign_apply(body):
    body = once(body, "apply(ILjava/lang/String;)V", "apply(ILjava/lang/String;Z)V")
    body = once(body, "    .registers 12\n", "    .registers 13\n")
    anchor = f"    invoke-static {{p0, v2, v3, v4, v5}}, {LEGACY}scriptOperation(ILjava/lang/String;DI)Z"
    # The long and the source flag make six DEX argument words. Use a contiguous range.
    body = once(body, anchor, f"""    move v1, p0

    move v6, p2

    invoke-static/range {{v1 .. v6}}, {LEGACY}scriptOperation(ILjava/lang/String;DIZ)Z""")
    return f""".method static apply(ILjava/lang/String;)V
    .registers 3

    const/4 v0, 0x0

    invoke-static {{p0, p1, v0}}, {P}CampaignRules;->apply(ILjava/lang/String;Z)V

    return-void
.end method

""" + body


def patch(root: Path):
    schema = root / "TensionBalance$Snapshot.smali"
    schema.write_text(once(schema.read_text(encoding="utf-8"), ".field tensionSources390:Ljava/util/Set;\n",
                           ".field tensionSources390:Ljava/util/Set;\n\n.field volatile sourcesMigrated392:Z\n"), encoding="utf-8")
    for name, transform in (("Tension390", queue_source), ("Tension359", legacy_source), ("TensionBalance", ledger_source)):
        path = root / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")

    edit(root, "CampaignRules", "apply(ILjava/lang/String;)V", campaign_apply)
    edit(root, "CampaignRules", f"tick({P}Civilization;{P}CivBonus_GameData;J)V", lambda b: once(
        b, f"    invoke-static {{p0, p1}}, {P}CampaignRules;->apply(ILjava/lang/String;)V",
        f"    const/4 v0, 0x1\n\n    invoke-static {{p0, p1, v0}}, {P}CampaignRules;->apply(ILjava/lang/String;Z)V"))

    add_war = f"    invoke-virtual {{p0, p1, p2}}, {P}Game;->addWarData(II)V\n\n"
    charge_war = f"    invoke-static {{p1, p2}}, {BALANCE}war(II)V\n"
    count_wars = f"    invoke-virtual {{p0}}, {P}Game;->getWarsSize()I\n\n"
    edit(root, "Game", "declareWar(IIZ)V", lambda b: once(
        b, add_war + charge_war, count_wars + "    move-result v2\n\n" + add_war
        + count_wars + "    move-result v0\n\n    if-le v0, v2, :existing_war392\n\n"
        + charge_war + "\n    :existing_war392\n"))

    edit(root, "EconomyRules", f"adopt({P}Civilization;I)Z", lambda b: cut(
        b, "    const/4 p0, 0x2\n\n    if-le p1, v3, :cond_43", "    :cond_43\n"))
    edit(root, "DecisionDesk", f"apply({P}DecisionDesk$Status;{DECISION})Z", lambda b: once(
        b, f"    const/high16 p0, 0x40000000    # 2.0f\n\n    invoke-static {{v0, p0}}, {LEGACY}add(IF)V\n\n", ""))
    edit(root, "DecisionsUi", "ai(I)V", lambda b: once(
        b, f"    const/high16 v9, 0x40000000    # 2.0f\n\n    invoke-static {{v0, v9}}, {LEGACY}add(IF)V\n\n", ""))
    edit(root, "DecisionDesk$Decision", "<clinit>()V", lambda b: once(
        b, r'\uff0c\u4e16\u754c\u7d27\u5f20\u5ea6 +2%', ""))
    edit(root, "DecisionDesk$Status", f"effect({DECISION})Ljava/lang/String;", lambda b: cut(
        b, "    .line 378\n", "    .line 377\n    invoke-virtual {p1}, Ljava/lang/StringBuilder;->toString()"))
