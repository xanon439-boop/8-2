"""三天制日历、旧档时标、建设和科研的共同结算入口。"""
import re

from patch388 import P, method, once

TIME = P + "Tempo390;->"
AGE = P + "Game_Ages;"
CAL = P + "Game_Calendar;"
COUNTRY = P + "IndustryRules$Country;"
PROVINCE = P + "Save_Provinces_GameData;"
PANEL = P + "FocusTrees$Panel;"
FOCUS = P + "FocusTrees$CountryState;"
NODE = P + "FocusTrees$Node;"
RULES = P + "ScenarioSetup$GlobalRules;"


def replace_n(source, old, new, count):
    if source.count(old) != count:
        raise ValueError("三天制补丁定位数不符：" + old)
    return source.replace(old, new)


def fallback(source, signature, reg):
    return method(source, signature, lambda m: once(m, "const/4 " + reg + ", 0x6", "const/4 " + reg + ", 0x3"))


def ages(source):
    def set_days(m):
        # 仅历史记录的旧档分支继续按当时的时代与游戏速度倒推。
        return (m.replace("getAge_TurnDays", "legacyTurnDays390", 1) + "\n\n"
                ".method protected final getAge_TurnDays(I)I\n    .registers 2\n\n"
                "    const/4 p1, 0x3\n\n    return p1\n.end method")
    return method(source, "getAge_TurnDays(I)I", set_days)


def save_header(source, name):
    cls = P + name + ";"
    anchor = ".field protected iTurnID:I"
    source = once(source, anchor, anchor + "\n\n.field tempoClock390:I")
    at = "    iput v0, p0, " + cls + "->iTurnID:I"
    return method(source, "buildData()V", lambda m: once(m, at, at + "\n\n"
            "    invoke-static {}, " + TIME + "saveClock()I\n\n    move-result v0\n\n"
            "    iput v0, p0, " + cls + "->tempoClock390:I"))


def game(source):
    for name, reg in (("Save_GameData", "v0"), ("Save_GameData_1", "v1")):
        cls = P + name + ";"
        at = "    iget v3, " + reg + ", " + cls + "->iTurnID:I\n\n    sput v3, " + CAL + "->TURN_ID:I"
        source = once(source, at, at + "\n\n    iget v3, " + reg + ", " + cls + "->tempoClock390:I\n\n"
                      "    invoke-static {v3}, " + TIME + "loadClock(I)V")
    op = "    invoke-virtual {v7, v8, v9}, " + P + "Civilization;->setGuarantee(II)Z"
    return replace_n(source, op, "    invoke-static {v9}, " + TIME + "oldGuarantee(I)I\n\n"
                     "    move-result v9\n\n" + op, 2)


def guarantees(source):
    source = method(source, "setGuarantee(II)Z", lambda m: once(m, "const/16 v1, 0x64", "const/16 v1, 0xc8"))
    return method(source, "getGuarantee(I)I", lambda m: once(m, "    move-result p1\n",
                  "    move-result p1\n\n    and-int/lit16 p1, p1, 0xff\n"))


def cores(source):
    source = fallback(fallback(source, "turns()I", "v1"), "daysLeft(" + PROVINCE + ")I", "v0")
    field = PROVINCE + "->coreEnd357:I"
    read = r"    iget (\w+), (\w+), " + re.escape(field)
    source, count = re.subn(read, lambda m: "    invoke-static {" + m[2] + "}, " + TIME + "coreEnd(" + PROVINCE
                           + ")I\n\n    move-result " + m[1], source)
    if count != 5:
        raise ValueError("核心期限读取位置不符")
    return once(source, "    iput p1, p0, " + field, "    invoke-static {p0, p1}, " + TIME + "startCore(" + PROVINCE + "I)V")


def recruits(source, ledger):
    queue = P + "DivisionModel$Recruit;"
    reads = r"    iget (\w+), (\w+), " + re.escape(queue + "->due:I")
    source, count = re.subn(reads, lambda m: "    invoke-static {" + m[2] + "}, " + TIME + "recruitEnd("
                            + queue + ")I\n\n    move-result " + m[1], source)
    if count != 3:
        raise ValueError("募兵队列的截止时间位置不符")
    if not ledger:
        return source
    source = once(source, "    iput v8, v3, " + queue + "->due:I", "    invoke-static {v3, v8}, " + TIME
                  + "bookRecruit(" + queue + "I)V")
    # 退款按完整训练时长的剩余比例，创建回合继续负责“当回合取消”移动点退款。
    start = "    invoke-static {p1}, " + TIME + "recruitEnd(" + queue + ")I\n\n    move-result v5"
    stop = "    sub-long/2addr v5, v7"
    def refund(m):
        i, j = m.index(start), m.index(stop) + len(stop)
        return m[:i] + "    iget v5, p1, " + queue + "->duration390:I\n\n    int-to-long v5, v5" + m[j:]
    return method(source, "cancelConnected(" + P + "DivisionModel$State;" + queue + P + "DivisionModel$Resources;)V", refund)


def dip_defaults(m):
    for field, original, new in (("BASE_CLAIM_TURNS", "1e", "3c"), ("CLAIM_VALID_TURNS", "19", "32"),
                                 ("stalemateTurns", "3c", "78")):
        suffix = "\n\n    sput v0, " + P + "WarDiplomacyRules;->" + field + ":I"
        m = once(m, "const/16 v0, 0x" + original + suffix, "const/16 v0, 0x" + new + suffix)
    return m


def claims(source):
    source = once(source, "final DAYS_PER_TURN:I = 0x6", "final DAYS_PER_TURN:I = 0x3")
    source, count = re.subn(r"(    mul-int/lit8 \w+, \w+, )0x6$", r"\g<1>0x3", source, flags=re.M)
    if count != 6:
        raise ValueError("宣称日期与提示不符")
    source = method(method(source, "<clinit>()V", dip_defaults), "resetGlobalRules()V", dip_defaults)
    source = method(source, "requiredTurns(II)I", lambda m: once(m, "const/4 p0, 0x5", "const/16 p0, 0xa"))
    at = "    check-cast v8, [I"
    source = method(source, "restoreFromSave()V", lambda m: once(m, at, at + "\n\n"
                    "    invoke-static {v8}, " + TIME + "readClaim([I)[I\n\n    move-result-object v8"))
    return method(source, "syncPersistence()V", lambda m: once(m, "    filled-new-array {v5, v6, v7, v1}, [I",
                  "    invoke-static {v5, v6, v7, v1}, " + TIME + "packClaim(IIII)[I"))


def scenario_rules(source):
    source = once(source, ".field claimBaseTurns:I", ".field claimBaseTurns:I\n\n.field clock390:Z")
    # 构造默认剧本时转换一次，旧对象反序列化会绕过构造并在应用时补迁移。
    call = "    invoke-static {p0}, " + TIME + "updateRules(" + RULES + ")V\n\n"
    source = method(source, "<init>()V", lambda m: once(m, "    return-void", call + "    return-void"))
    def apply(m):
        m = once(m, "    .line 21\n", call + "    .line 21\n")
        m = once(m, "const/16 v1, 0x16d", "const/16 v1, 0x2da")
        m = once(m, "const/16 v0, 0x3e7", "const/16 v0, 0x7ce")
        return m
    return method(source, "applyToRuntime()V", apply)


def editor(source):
    s = once(source, r" (6\u5929/\u56de\u5408)", r" (3\u5929/\u56de\u5408)")
    return once(s, "const/16 v4, 0x16d", "const/16 v4, 0x2da")


def calendar(source):
    source = once(source, ".method private static backwardsDays(", ".method static backwardsDays(")
    return once(source, "invoke-virtual {v3, v5}, " + AGE + "->getAge_TurnDays(I)I",
                "invoke-static {v3, v5, v1}, " + TIME + "backwardDays(" + AGE + "II)I")


def research_calendar(source):
    source = fallback(research(source, 7), "turnDays(I)I", "p0")
    at = "    int-to-long v0, p0"
    return method(source, "date(I)Ljava/util/Calendar;", lambda m: once(m, at, "    invoke-static {p0}, "
                  + TIME + "historicalDate(I)Ljava/util/Calendar;\n\n    move-result-object v0\n\n"
                  "    if-eqz v0, :normal390\n\n    return-object v0\n\n    :normal390\n" + at))


def focus_clock(source):
    sig = "advanceProgress(I" + FOCUS + ")V"
    source = fallback(source, sig, "v1")
    at = "    iget v2, p0, " + COUNTRY + "->focusAdvancedTurn:I"
    end = "\n\n    add-int/lit8 v3, v0, -0x1"
    return method(source, sig, lambda m: once(m, at + end, "    iget v2, p0, " + COUNTRY
                  + "->focusDayCarry148:I\n\n    if-gtz v2, :cond_2a\n\n" + at + end))


def focus_pause(source):
    save = "    invoke-static {p1}, " + P + "FocusTrees;->suspend253("
    source = method(source, "closeUnavailable(I" + FOCUS + "Ljava/lang/String;)V", lambda m: once(m, save,
                    "    invoke-static {p0, p1}, " + TIME + "pauseFocus(I" + FOCUS + ")V\n\n" + save))
    active = "    iput v1, v0, " + FOCUS + "->progress:I"
    return method(source, "start(ILjava/lang/String;)Z", lambda m: once(m, active, active + "\n\n"
                  "    invoke-static {p0, p1}, " + TIME + "resumeFocus(ILjava/lang/String;)V"))


def focus_panel(source, card):
    def progress(m):
        # 读取组件已有的 Panel，显示实际三日回合，原始六日存档单位保持兼容。
        if card:
            before = r"    iget-object (v[45]), \1, " + re.escape(PANEL + "->st:" + FOCUS) + r"\n\n    iget \1, \1, " + re.escape(FOCUS + "->progress:I")
            after = lambda x: "    invoke-static {" + x[1] + "}, " + TIME + "focusTurns(" + PANEL + ")I\n\n    move-result " + x[1]
        else:
            before = r"    iget-object (v(?:12|14)), v1, " + re.escape(PANEL + "->st:" + FOCUS) + r"\n\n    iget \1, \1, " + re.escape(FOCUS + "->progress:I")
            after = lambda x: "    invoke-static {v1}, " + TIME + "focusTurns(" + PANEL + ")I\n\n    move-result " + x[1]
        m, count = re.subn(before, after, m)
        if count != 2:
            raise ValueError("国策进度显示的读取位置不符")
        reads = r"(    iget (v\d+), v\d+, " + re.escape(NODE + "->turns:I") + r")"
        m, count = re.subn(reads, lambda x: x[1] + "\n\n    invoke-static {" + x[2] + "}, " + TIME
                           + "doubleTurns(I)I\n\n    move-result " + x[2], m)
        if count != 3:
            raise ValueError("国策总时长显示的读取位置不符")
        return m
    return progress(source)


def construction(source):
    source = once(source, "final DAYS_PER_TURN:I = 0x6", "final DAYS_PER_TURN:I = 0x3")
    source = method(source, "output(IDD)D", lambda m: once(m, "0x4000000000000000L    # 2.0", "0x3ff0000000000000L    # 1.0"))
    at = "    invoke-static {p0}, " + P + "ResearchSettlement;->displayDate(I)"
    return method(source, "timing(I)Ljava/lang/String;", lambda m: once(m, at, "    invoke-static {p0}, "
                  + TIME + "doubleTurns(I)I\n\n    move-result p0\n\n" + at))


def outputs(source, signature, count):
    op = "    return-wide v0"
    return method(source, signature, lambda m: replace_n(m, op, "    invoke-static {v0, v1}, " + TIME
                  + "half(D)D\n\n    move-result-wide v0\n\n" + op, count))


def research(source, count):
    name = "speed(I" + P + "Research$State;" + P + "Research$Project;)D"
    return replace_n(source, P + "Research;->" + name, TIME + name.replace("speed(", "research("), count)


def political(source):
    def wrap(m):
        return (m.replace(" gainPerTurn(", " baseGain390(", 1) + "\n\n.method static gainPerTurn(I)I\n"
                "    .registers 2\n\n    const/4 v0, 0x0\n\n    invoke-static {p0, v0}, " + TIME +
                "political(IZ)I\n\n    move-result v0\n\n    return v0\n.end method")
    source = method(source, "gainPerTurn(I)I", wrap)
    op = "    invoke-static {p0}, " + P + "PoliticalPower;->gainPerTurn(I)I"
    return method(source, "advanceCiv(I)V", lambda m: once(m, op, "    invoke-static {p0, v3}, " + TIME + "political(IZ)I"))


def economy_speed(source, register, count):
    # 原有游戏速度继续调节经济，固定三日周期只缩放每次入账。
    at = "    sget " + register + ", " + CAL + "->GAME_SPEED:F"
    return replace_n(source, at, at + "\n\n    invoke-static {" + register + "}, " + TIME
                     + "halfSpeed(F)F\n\n    move-result " + register, count)


def patch(root):
    transforms = {
        "Game_Ages": ages,
        "Game_Calendar": calendar,
        "CampaignSession": lambda s: method(s, "beforeWorldChange()V", lambda m: once(m, "    .registers 1",
                    "    .registers 1\n\n    invoke-static {}, " + TIME + "newWorld()V")),
        "Save_GameData": lambda s: save_header(s, "Save_GameData"),
        "Save_GameData_1": lambda s: save_header(s, "Save_GameData_1"),
        "Game": game,
        "Civilization": guarantees,
        "Save_Provinces_GameData": lambda s: once(s, ".field coreEnd357:I", ".field coreEnd357:I\n\n.field coreClock390:Z"),
        "Core357": cores,
        "DivisionModel$Recruit": lambda s: once(s, ".field due:I", ".field due:I\n\n.field duration390:I"),
        "DivisionRuntime$World": lambda s: method(s, "waitTurns(II)I", lambda m: once(m, "    return p1",
                "    invoke-static {p1}, " + TIME + "doubleTurns(I)I\n\n    move-result p1\n\n    return p1")),
        "RecruitLedger": lambda s: recruits(s, True),
        "DivisionUi$Panel": lambda s: recruits(s, False),
        "DiplomacyTransition": lambda s: method(s, "guaranteeTurns()I", lambda m: once(
                    once(m, "const/16 v0, 0x3c", "const/16 v0, 0x78"), "const/16 v0, 0x64", "const/16 v0, 0x78")),
        "WarDiplomacyRules": claims,
        "ScenarioSetup$GlobalRules": scenario_rules,
        "WarBaseMapEditor$MapPage": editor,
        "FrontlineRules": lambda s: once(s, r"\u6bcf\u56de\u5408\u516d\u5929", r"\u6bcf\u56de\u5408\u4e09\u5929"),
        "Occ357": lambda s: fallback(s, "rate(DZ)D", "p2"),
        "PartyDrift": lambda s: fallback(s, "days()I", "v0"),
        "Tension359": lambda s: fallback(s, "advance()V", "v1"),
        "FocusRewards": focus_clock,
        "FocusTrees": focus_pause,
        "FocusTrees$Panel": lambda s: focus_panel(s, False),
        "FocusTrees$NodeCard": lambda s: focus_panel(s, True),
        "ResearchSettlement": research_calendar,
        "ResearchSettlement$Receipt": lambda s: research(s, 1),
        "IndustrialPlan291": lambda s: fallback(s, "turnDays()I", "v0"),
        "ConstructionCalendar": construction,
        "Equipment": lambda s: outputs(s, "baseOutput(I)D", 3),
        "ProductionDesk": lambda s: outputs(s, "output(I)D", 1),
        "IndustryRules$Country": lambda s: once(s, ".field persistedPpActive:Z", ".field persistedPpActive:Z\n\n.field ppCarry390:I\n\n.field ppTurn390:I\n\n.field pausedFocusDays390:Ljava/util/HashMap;"),
        "PoliticalPower": political,
        "ManpowerSupport": lambda s: method(s, "progress(" + P + "Civilization;)V", lambda m: once(
                    m, "0x3f60624dd2f1a9fcL    # 0.002", "0x3f50624dd2f1a9fcL    # 0.001")),
        "Game_NextTurnUpdate": lambda s: economy_speed(economy_speed(s, "p1", 2), "v0", 2),
        "Turn_NewTurn": lambda s: economy_speed(s, "v4", 4),
    }
    for name, transform in transforms.items():
        path = root / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
