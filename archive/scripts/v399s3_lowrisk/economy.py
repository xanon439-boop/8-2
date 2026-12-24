"""修正 v399s3 战争支持顾问与紧急燃油征购。"""
import re

from patch388 import PKG


GAME = f"L{PKG}"
CIV = GAME + "/Civilization;"
DESK = GAME + "/DecisionDesk;"
ORDER = GAME + "/DecisionDesk$Decision;"
STATUS = GAME + "/DecisionDesk$Status;"
FUEL = GAME + "/EmergencyFuel399;"
SUPPORT = GAME + "/WarSupportRules;"


def replace_once(source, before, after):
    if source.count(before) != 1:
        raise ValueError(f"未找到唯一经济补丁位置 {before.splitlines()[0]!r}")
    return source.replace(before, after, 1)


def patch_method(source, signature, transform):
    pattern = re.compile(r"^\.method (?:[^\n]* )?" + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise ValueError(f"未找到唯一经济补丁方法 {signature}")
    match = matches[0]
    return source[:match.start()] + transform(match[0]) + source[match.end():]


def patch_support(source):
    points = f"""
.method private static advisorPoints({CIV})F
    .registers 4

    const/4 v2, 0x0

    if-eqz p0, :done

    invoke-virtual {{p0}}, {CIV}->getCivID()I

    move-result v0

    invoke-static {{v0}}, {GAME}/FrontlineRules;->valid(I)Z

    move-result v1

    if-eqz v1, :done

    invoke-static {{v0}}, {GAME}/Advisors;->warSupportBonus(I)D

    move-result-wide v0

    double-to-float v0, v0

    const/high16 v1, 0x42c80000    # 100.0f

    mul-float/2addr v0, v1

    invoke-static {{v0, v2}}, {SUPPORT}->finite(FF)F

    move-result v2

    :done
    return v2
.end method

"""
    value_decl = f".method static valueAtBase({CIV}F)F"
    before = f"    invoke-static {{p0}}, {SUPPORT}->weariness({CIV})F"
    add = f"""    invoke-static {{p0}}, {SUPPORT}->advisorPoints({CIV})F

    move-result v0

    add-float/2addr p1, v0

"""
    source = patch_method(source, f"valueAtBase({CIV}F)F", lambda body: replace_once(body, before, add + before))
    # The existing breakdown continues directly with the negative war-weariness row.
    line = r'    const-string v2, "\n\u538c\u6218\uff1a-"'
    tooltip = f"""    invoke-static {{p0}}, {SUPPORT}->advisorPoints({CIV})F

    move-result v2

    const/4 v4, 0x0

    cmpl-float v4, v2, v4

    if-eqz v4, :no_advisors

    const-string v4, "\\n顾问修正："

    invoke-virtual {{v1, v4}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    invoke-static {{v2}}, {SUPPORT}->percent(F)Ljava/lang/String;

    move-result-object v2

    invoke-virtual {{v1, v2}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    :no_advisors
"""
    source = patch_method(source, f"hover({CIV})Ljava/lang/String;", lambda body: replace_once(body, line, tooltip + line))
    return replace_once(source, value_decl, points + value_decl)


def patch_status(source):
    field = f"    iput p1, p0, {STATUS}->country:I"
    quote = f"""

    invoke-static {{p1}}, {FUEL}->hasRoom(I)Z

    move-result v0

    iput-boolean v0, p0, {STATUS}->fuelSpace:Z"""
    source = patch_method(source, "<init>(I)V", lambda body: replace_once(body, field, field + quote))
    matches = f"    iget v0, p0, {STATUS}->points:I"
    compare = f"""    iget-boolean v0, p0, {STATUS}->fuelSpace:Z

    iget-boolean v1, p1, {STATUS}->fuelSpace:Z

    if-ne v0, v1, :cond_69

"""
    source = patch_method(source, f"matches({STATUS})Z", lambda body: replace_once(body, matches, compare + matches))
    requirement = "    .registers 8\n"
    check = f"""
    sget-object v0, {ORDER}->SUPPLY:{ORDER}

    if-ne p1, v0, :original_requirements

    iget-boolean v0, p0, {STATUS}->fuelSpace:Z

    if-nez v0, :original_requirements

    const-string v0, "燃油库存须有 250 的余量"

    return-object v0

    :original_requirements
"""
    source = patch_method(source, f"requirement({ORDER})Ljava/lang/String;",
                          lambda body: replace_once(body, requirement, requirement + check))
    return replace_once(source, "# instance fields\n", "# instance fields\n.field final fuelSpace:Z\n\n")


def patch_purchase(method):
    start = f"    iget v0, p0, {STATUS}->country:I"
    equipment_type = f"""    sget-object v1, {ORDER}->SUPPLY:{ORDER}

    const/4 v2, 0x0

    if-ne p1, v1, :cond_9

    const/4 v1, 0x5

    goto :goto_a

    :cond_9
    move v1, v2"""
    new_type = f"""    sget-object v1, {ORDER}->SUPPLY:{ORDER}

    if-ne p1, v1, :infantry

    iget-object v1, p0, {STATUS}->civ:{CIV}

    :try_start_emergency_fuel
    invoke-static {{v0, v1}}, {FUEL}->purchase(I{CIV})Z

    move-result v0
    :try_end_emergency_fuel
    .catch Ljava/lang/RuntimeException; {{:try_start_emergency_fuel .. :try_end_emergency_fuel}} :catch_emergency_fuel

    return v0

    :catch_emergency_fuel
    move-exception v0

    invoke-static {{v0}}, {GAME}/CFG;->exceptionStack(Ljava/lang/Throwable;)V

    const-string v0, "燃油未入库 · 花费已退回"

    invoke-static {{v0}}, {GAME}/FieldTouch;->note(Ljava/lang/String;)V

    const/4 v0, 0x0

    return v0

    :infantry
    const/4 v2, 0x0

    move v1, v2"""
    method = replace_once(method, start + "\n\n" + equipment_type, start + "\n\n" + new_type)
    quantity = f"""    sget-object v5, {ORDER}->SUPPLY:{ORDER}

    if-ne p1, v5, :cond_15

    const/16 v5, 0xfa

    goto :goto_17

    :cond_15
    const/16 v5, 0x78

    :goto_17"""
    return replace_once(method, quantity, "    const/16 v5, 0x78\n")


def patch_ai(method):
    prior = f"""    invoke-virtual {{v1}}, {CIV}->getMoney()J

    move-result-wide v13

    const-wide/16 v15, 0x2710

    const/4 v4, 0x1

    if-ltz v4, :cond_19a

"""
    before = f'    const-string v4, "emergency_supply"'
    last = f"    invoke-static {{v0, v6, v9, v10}}, {GAME}/Equipment;->add(IID)V"
    head, start, rest = method.partition(before)
    old, end, tail = rest.partition(last)
    if not start or not end or "250.0" not in old or "->adoptDecision(" not in old:
        raise ValueError("未找到 AI 燃油购入分支")
    method = head + f"    invoke-static {{v0, v1}}, {FUEL}->purchase(I{CIV})Z" + tail
    return replace_once(method, prior, "")


def patch(tree):
    package = tree / PKG
    changes = (
        ("WarSupportRules", patch_support),
        ("DecisionDesk$Status", patch_status),
        ("DecisionDesk", lambda source: patch_method(source, f"purchaseEquipment({STATUS}{ORDER})Z", patch_purchase)),
        ("DecisionsUi", lambda source: patch_method(source, "ai(I)V", patch_ai)),
    )
    for owner, transform in changes:
        path = package / (owner + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
