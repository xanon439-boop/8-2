"""接入集团军软上限，保留原名册、任命和经验记录。"""
from patch388 import BATCH, P, STATE, cut, method, once

PLAN = P + "BattlePlans$Plan;"
DIV = P + "DivisionModel$Division;"
RESULT = P + "CommandStrength376a$Result;"
RULE = P + "ArmyLimit389;->"


def body(source, registers, ops):
    first = source.splitlines()[0]
    return first + "\n    .registers " + str(registers) + "\n\n    " + "\n\n    ".join(ops) + "\n.end method"


def literal(source, old, new):
    def quote(s):
        return '"' + s.encode("unicode_escape").decode("ascii") + '"'
    return once(source, quote(old), quote(new))


def generals(s):
    s = method(s, "overCommandPenalty(I)D", lambda m: body(m, 3, [
        "const-wide/high16 v0, 0x3ff0000000000000L", "return-wide v0"]))
    s = method(s, "bonusEfficiency(I)D", lambda m: body(m, 3, [
        "invoke-static {p0}, " + RULE + "efficiency(I)D", "move-result-wide v0", "return-wide v0"]))
    s = method(s, "supplyUseMultiplier(I" + DIV + ")D", lambda m: body(m, 4, [
        "invoke-static {p0, p1}, " + RULE + "supply(I" + DIV + ")D", "move-result-wide v0", "return-wide v0"]))
    def summary(m):
        start = "    sget v2, " + P + "Generals;->maxDivisions:I\n\n    if-le v0, v2, :cond_86"
        return cut(m, start, "    :cond_86\n", "    invoke-static {v0}, " + RULE + "status(I)Ljava/lang/String;\n\n"
                   "    move-result-object v2\n\n    invoke-virtual {v1, v2}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;\n\n"
                   "    move-result-object v1\n\n")
    return method(s, "summary(" + PLAN + ")Ljava/lang/String;", summary)


def command(s):
    def resolve(m):
        # p1 的师对象在入口已复制到 v1，后续可保存整军师数。旧档异常路径默认 0。
        m = once(m, "    const/4 v2, 0x0", "    const/4 v2, 0x0\n\n    move/16 p1, v2")
        m = once(m, "    :goto_50\n", "    :goto_50\n    move/16 p1, v8\n\n")
        m = cut(m, "    invoke-static {v8}, " + P + "Generals;->bonusEfficiency(I)D", "    add-double/2addr v12, v5\n\n    mul-double v12, v12, v10")
        m = once(m, "    new-instance v0, " + RESULT, "    move/from16 v0, p1")
        return once(m, "    invoke-direct {v0, v2, v3, v4}, " + RESULT + "-><init>(Ljava/lang/String;D)V",
                    "    invoke-static {v2, v3, v4, v0}, " + RULE + "result(Ljava/lang/String;DI)" + RESULT +
                    "\n\n    move-result-object v0")
    return method(s, "resolve(I" + DIV + "Z)" + RESULT, resolve)


def result(s):
    s = once(s, ".field final power:D", ".field fullPower389:D\n\n.field weight389:D\n\n.field final power:D")
    # 唯一的原构造器也用于 NORMAL，保留其默认权重。
    return method(s, "<init>(Ljava/lang/String;D)V", lambda m: once(m, "    return-void",
        "    iput-wide p2, p0, " + RESULT + "->fullPower389:D\n\n"
        "    const-wide/high16 p2, 0x3ff0000000000000L\n\n    iput-wide p2, p0, " + RESULT + "->weight389:D\n\n    return-void"))


def xp(s):
    sig = "(I" + DIV + "Z)D"
    power = "    iget-wide v0, v2, " + RESULT + "->power:D"
    def combat(m):
        m = once(m, power, "    move-object/16 p1, v2\n\n" + power)
        return cut(m, "    mul-double v2, v2, v0", "    :try_end_5a\n",
            "    move-object/from16 v6, p1\n\n    invoke-static {v6, v2, v3}, " + RULE +
            "withExperience(" + RESULT + "D)D\n\n    move-result-wide v0\n")
    def estimate(m):
        m = once(once(m, ".registers 13", ".registers 14"), power, "    move-object v10, v2\n\n" + power)
        return cut(m, "    mul-double p0, p0, v0", "    :try_end_25\n",
            "    invoke-static {v10, p0, p1}, " + RULE + "withExperience(" + RESULT + "D)D\n\n    move-result-wide p0\n")
    return method(method(s, "combat" + sig, combat), "estimate" + sig, estimate)


def march(s):
    def change(m):
        m = once(m, "    :goto_33\n", "    :goto_33\n    invoke-static {v2, v3, p0}, " +
            RULE + "count(" + STATE + "Ljava/lang/Long;" + PLAN + ")I\n\n    move-result v12\n\n")
        return once(m, "    mul-double v0, v0, p0", "    invoke-static {p0, p1, v12}, " + RULE +
            "adjust(DI)D\n\n    move-result-wide p0\n\n    mul-double v0, v0, p0")
    return method(s, "turnlogBody_marchCost(" + DIV + "I)D", change)


def planning(s):
    def change(m):
        m = once(m, "    move-result p0\n\n    if-eqz p0, :cond_62",
                 "    move-result v3\n\n    if-eqz v3, :cond_62")
        return once(m, "    :try_end_76\n", "    invoke-static {p0, p1}, " + RULE + "planWeight(I" +
                    PLAN + ")D\n\n    move-result-wide v2\n\n    mul-double/2addr v0, v2\n    :try_end_76\n")
    return method(s, "advance(I" + PLAN + "II)I", change)


def desk(s):
    s = method(s, "fitsArmy(Ljava/util/Set;Z)Z", lambda m: body(m, 3, ["const/4 v0, 0x1", "return v0"]))
    def recruit(m):
        m = cut(m, "    sget v0, " + P + "Generals;->maxDivisions:I", "    :cond_29\n", "    const/4 v3, 0x0\n\n")
        return once(m, "    if-ne v3, v0, :cond_30", "    goto :cond_30")
    s = method(s, "recruit(Z)V", recruit)
    def auto(m):
        m = cut(m, "    invoke-interface {v0}, Ljava/util/Set;->size()I\n\n    move-result v5", "    :cond_41\n")
        # 本军已编入的预备师均可上战线。自动从外部调入仍以填满标准编制为目标，
        # 让手动编入决定是否超过指挥门槛，避免一键把全国所有空闲师塞进本军。
        return m
    return method(s, "autoAssign(" + STATE + PLAN + ")V", auto)


def cards(s):
    rule = "    sget v3, " + P + "Command375;->ARMY_LIMIT:I"
    s = method(s, "strip(" + BATCH + ")V", lambda m: cut(m, "    :cond_d7\n" + rule, "    :cond_de\n", "    :cond_d7\n"))
    # 合法目标即使超编也保持可编入的高亮，锁定和无权限仍显示禁用色。
    s = method(s, "card(" + BATCH + "JIII)V", lambda m: once(m,
        "    sget v2, " + P + "Command375;->ARMY_LIMIT:I\n\n    sub-int/2addr v2, v8\n\n    if-gt v9, v2, :cond_4d\n", ""))
    s = method(s, "strip(" + BATCH + ")V", lambda m: once(m,
        "    sget v4, " + P + "Command375;->ARMY_LIMIT:I\n\n    sub-int/2addr v4, v12\n\n    if-gt v2, v4, :cond_21d\n", ""))
    return method(s, "transferLabel(JII)Ljava/lang/String;", lambda m: cut(m,
        "    :cond_77\n", ".end method", "    :cond_77\n    invoke-static {p2, p3, p1, p0}, " + RULE +
        "preview(IIILjava/lang/String;)Ljava/lang/String;\n\n    move-result-object p0\n\n    return-object p0\n"))


def transfer_note(s):
    def change(m):
        return cut(m, "    sget p1, " + P + "Command375;->ARMY_LIMIT:I", "    :cond_78\n",
            "    invoke-static {p0}, " + RULE + "status(I)Ljava/lang/String;\n\n    move-result-object p0\n\n"
            "    invoke-virtual {p3, p0}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;\n\n    move-result-object p3\n\n")
    return method(s, "transferNote(" + STATE + "JII)V", change)


def patch(root):
    changes = {
        "Create379a$Request": lambda s: method(s, "invalid()Ljava/lang/String;", lambda m:
            cut(m, "    :cond_9\n", "    :cond_16\n", "    :cond_9\n")),
        "Army379": cards, "Army382": transfer_note, "ArmyDesk": desk,
        "Army378Ops": lambda s: method(s, "commit(" + P + "Army378Ops$Selection;J)I", lambda m: cut(m,
            "    :cond_9c\n", "    :cond_b3\n", "    :cond_9c\n")),
        "Army378Detail": lambda s: once(s, '    const-string v11, "' + " 超编".encode("unicode_escape").decode("ascii") + '"',
            "    invoke-static {v11}, " + RULE + "status(I)Ljava/lang/String;\n\n    move-result-object v11"),
        "Generals": generals, "Command375": march, "CommandStrength376a": command,
        "CommandStrength376a$Result": result, "GeneralXp292": xp, "Planning376a": planning,
        "Command375Ui": lambda s: literal(s, "在集团军卡片里给集团军任命将领；满编 24 个师，超编会削减加成",
                                            "在集团军卡片中任命将领。24 师满额，超编后将领加成线性下降，29 师起为零"),
        "BattlePlans": lambda s: literal(literal(s, " 师将按比例削减将领加成并惩罚战力", " 师仍可编入，超编 0–20% 时将领加成线性降至零"),
                                        " 师（消除超编惩罚）", " 师（标准编制）"),
        "BattlePlans$12": lambda s: literal(s, " 师，超出将吃超编惩罚！", " 师，超编后将领加成线性下降，超编 20% 时为零"),
        "Alert352": lambda s: literal(s, " 个师）", " 个师），超编后将领加成线性下降，超编 20% 时为零"),
    }
    for name, change in changes.items():
        path = root / (name + ".smali")
        path.write_text(change(path.read_text(encoding="utf-8")), encoding="utf-8")
