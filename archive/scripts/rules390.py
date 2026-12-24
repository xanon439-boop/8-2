"""在 v389 DEX 上接入真实编制、超编提醒和无经验副作用的战力估算。"""

from patch388 import P, STATE, cut, method, once, public_in_package

DIV = P + "DivisionModel$Division;"
PLAN = P + "BattlePlans$Plan;"
PANEL = P + "DivisionUi$Panel;"
RULE = P + "ArmyLimit389;->"
COUNT = "count(I" + STATE + "Ljava/lang/Long;" + PLAN + ")I"
BODY = "turnlogBody_strength(Ljava/util/List;ZI)D"
BODY_WITH_MODE = "turnlogBody_strength(Ljava/util/List;ZIZ)D"
STRENGTH = "strength(Ljava/util/List;ZI)D"
COMBAT_STRENGTH = "combatStrength(Ljava/util/List;ZI)D"
COMBAT = P + "DivisionCombat;->"
XP = P + "GeneralXp292;->"


def command_strength(source):
    result = P + "CommandStrength376a$Result;"
    return method(source, "resolve(I" + DIV + "Z)" + result, lambda body: cut(
        body, "    if-eqz v1, :cond_3e\n", "    move/16 p1, v8\n",
        "    invoke-static {v0, v7, v1, v8}, " + RULE + COUNT + "\n\n"
        "    move-result v8\n\n"))


def march(source):
    old = "    invoke-static {v2, v3, p0}, " + RULE + "count(" + STATE + "Ljava/lang/Long;" + PLAN + ")I"
    return method(source, "turnlogBody_marchCost(" + DIV + "I)D",
                  lambda body: once(body, old, "    invoke-static {p1, v2, v3, p0}, " + RULE + COUNT))


def alerts(source):
    return method(source, "collectAlerts(I)Ljava/util/List;", lambda body: cut(
        body, "    .line 273\n", "    .line 286\n",
        "    :cond_a6\n    :goto_a6\n"
        "    invoke-static {p0, v0}, " + RULE + "addOverloadAlerts(ILjava/util/List;)V\n\n"))


def alert_hint(source):
    def literal(text):
        return '"' + text.encode("unicode_escape").decode("ascii") + '"'

    def hint(body):
        body = once(body, literal("有作战计划的师数超过将领可指挥上限（"),
                    literal("集团军全军在册师数（含预备）或独立战线师数超过标准编制（"))
        return once(body, literal(" 个师），超编后将领加成线性下降，超编 20% 时为零"),
                    literal(" 个师）。打开集团军名册可调整编制，独立战线可暂停后精简"))

    return method(source, "hint(Ljava/lang/String;)Ljava/lang/String;", hint)


def generals(source):
    return method(source, "summary(" + PLAN + ")Ljava/lang/String;", lambda body: once(
        body, "    invoke-static {p0}, " + P + "ArmySlots;->size(" + PLAN + ")I",
        "    invoke-static {p0}, " + RULE + "currentPlanCount(" + PLAN + ")I"))


def land_plan_rows(source):
    return method(source, "rows(" + PANEL + ")V", lambda body: cut(
        body, "    .line 200\n", "    .line 212\n",
        "    invoke-static {p0, v0}, " + RULE + "planOverloadRow(" + PANEL + PLAN + ")V\n\n"))


def sea_plan_rows(source):
    info = "    invoke-static {p0, p1}, " + RULE + "planOverloadRow(" + PANEL + PLAN + ")V\n\n"
    def insert(body):
        for anchor in ("    if-eqz v0, :cond_15\n\n", "    :cond_1c\n"):
            body = once(body, anchor, anchor + info)
        return body
    return method(source, "rows(" + PANEL + PLAN + ")Z", insert)


def experience(source):
    source = public_in_package(source, ["record", "START_LEVEL"])
    record = "    invoke-static {p0, p1, v2}, " + XP + "record(ILjava/lang/String;Z)[D"
    return method(source, "estimate(I" + DIV + "Z)D", lambda body: once(
        body, record, "    invoke-static {p0, p1}, " + RULE + "estimateRecord(ILjava/lang/String;)[D"))


def combat_strength(source):
    def share(body):
        body = once(body, BODY, BODY_WITH_MODE)
        body = once(body, ".registers 21", ".registers 22")
        body = once(body, '">;ZI)D"', '">;ZIZ)D"')
        record = "    invoke-static {v10, v9, v0}, " + XP + "combat(I" + DIV + "Z)D"
        select = (
            "    if-eqz p3, :rules390_estimate\n\n" + record + "\n\n"
            "    move-result-wide v9\n\n"
            "    goto :rules390_strength_ready\n\n"
            "    :rules390_estimate\n"
            "    invoke-static {v10, v9, v0}, " + XP + "estimate(I" + DIV + "Z)D\n\n"
            "    move-result-wide v9\n\n"
            "    :rules390_strength_ready")
        return once(body, record + "\n\n    move-result-wide v9", select)

    source = method(source, BODY, share)
    for signature, flag in ((BODY, 0), (COMBAT_STRENGTH, 1)):
        source += (
            "\n.method private static " + signature + "\n"
            "    .registers 5\n\n"
            "    move-object v1, p0\n\n"
            "    move v2, p1\n\n"
            "    move v3, p2\n\n"
            "    const/4 v4, " + str(flag) + "\n\n"
            "    invoke-static {v1, v2, v3, v4}, " + COMBAT + BODY_WITH_MODE + "\n\n"
            "    move-result-wide v0\n\n"
            "    return-wide v0\n"
            ".end method\n")
    def record_settlement(body):
        for operands in ("v1, v15, v3", "v4, v15, v3"):
            entry = "    invoke-static {" + operands + "}, " + COMBAT
            body = once(body, entry + STRENGTH, entry + COMBAT_STRENGTH)
        return body
    return method(source, "turnlogBody_resolve(Ljava/util/List;I)V", record_settlement)


def patch(root):
    changes = {
        "CommandStrength376a": command_strength,
        "Command375": march,
        "Hoi4Hud": alerts,
        "Alert352": alert_hint,
        "Generals": generals,
        "BattlePlans": land_plan_rows,
        "SeaPlan": sea_plan_rows,
        "GeneralXp292": experience,
        "DivisionCombat": combat_strength,
    }
    output = {}
    for name, transform in changes.items():
        path = root / (name + ".smali")
        output[path] = transform(path.read_text(encoding="utf-8"))
    for path, content in output.items():
        path.write_text(content, encoding="utf-8")
