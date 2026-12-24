"""Recheck equipment before a queued double march and scale shore support by fleet fuel."""

import re

from patch388 import PKG


PACKAGE = f"L{PKG}/"


def replace_once(text, original, replacement):
    if text.count(original) != 1:
        raise ValueError(f"Expected a unique military patch point: {original!r}")
    return text.replace(original, replacement, 1)


def patch_method(path, signature, transform):
    text = path.read_text(encoding="utf-8")
    pattern = re.compile(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(text))
    if len(matches) != 1:
        raise ValueError(f"Expected one {path.name} method {signature}")
    method = matches[0]
    path.write_text(text[:method.start()] + transform(method[0]) + text[method.end():], encoding="utf-8")


def shore_support(method):
    method = replace_once(method, "    long-to-double v0, v2", "    move-wide v0, v2")
    method = replace_once(method, "    cmp-long v1, v8, v10", f"""    long-to-double v8, v8

    invoke-static {{v0, v8, v9}}, {PACKAGE}FuelLogistics;->missionPower({PACKAGE}NavalRules$Fleet;D)D

    move-result-wide v8

    cmpl-double v1, v8, v10""")
    method = replace_once(method, "    add-long v0, v2, v8", "    add-double v0, v2, v8")
    method = replace_once(method, "    const-wide/16 v2, 0x1e",
                          "    const-wide/high16 v2, 0x403e000000000000L    # 30.0")
    return replace_once(method, "    cmp-long v2, v0, v2", "    cmpl-double v2, v0, v2")


def check_routes(method):
    check = f"""    invoke-static {{v3, v4, v5, v0}}, {PACKAGE}MobileReserve;->settlementAllowed({PACKAGE}DivisionRuntime$World;II{PACKAGE}DivisionCombat$Job;)Z

    move-result v4

    if-eqz v4, """
    pattern = re.escape(check) + r"(?P<fallback>:\w+)\n\n    goto (?P<loop>:\w+)"
    match = re.search(pattern, method)
    failure = rf"""    if-eqz v3, (?P<stop>:\w+)

    (?:\.line [0-9]+\n    )?invoke-static {{}}, {re.escape(PACKAGE)}TurnRecovery;->beforeCombatWrite\(\)V"""
    failure_match = re.search(failure, method)
    if match is None or failure_match is None:
        raise ValueError("Expected double-march validation and cleanup branches")
    # Route or control failures retain the existing first-leg fallback. Equipment failure never starts either leg.
    replacement = check + match["fallback"] + f"""

    invoke-static {{v0, v2}}, {PACKAGE}MobileReserve;->queuedGearAllows({PACKAGE}DivisionCombat$Job;I)Z

    move-result v4

    if-nez v4, {match["loop"]}

    invoke-static {{}}, {PACKAGE}TurnRecovery;->beforeCombatWrite()V

    invoke-interface {{p0}}, Ljava/util/Iterator;->remove()V

    iget v4, v0, {PACKAGE}DivisionCombat$Job;->c:I

    invoke-static {{v4}}, {PACKAGE}CountryControl;->player(I)I

    move-result v4

    if-ltz v4, {failure_match["stop"]}

    const-string v4, "部队或装备不足，跨省行军已中止。"

    invoke-static {{v4}}, {PACKAGE}PBEditSafety;->toast(Ljava/lang/String;)V

    goto {failure_match["stop"]}"""
    return method[:match.start()] + replacement + method[match.end():] + queued_gear_method()


def queued_gear_method():
    return f"""

.method private static queuedGearAllows({PACKAGE}DivisionCombat$Job;I)Z
    .registers 10

    invoke-static {{p1}}, {PACKAGE}MobileReserve;->roughLegCost(I)I

    move-result v0

    iget-object v1, p0, {PACKAGE}DivisionCombat$Job;->order:{PACKAGE}DivisionModel$Order;

    iget v2, v1, {PACKAGE}DivisionModel$Order;->to:I

    invoke-static {{v2}}, {PACKAGE}MobileReserve;->roughLegCost(I)I

    move-result v2

    add-int/2addr v0, v2

    iget v2, v1, {PACKAGE}DivisionModel$Order;->from:I

    iget-object v1, v1, {PACKAGE}DivisionModel$Order;->divisions:Ljava/util/List;

    if-eqz v1, :unavailable

    invoke-interface {{v1}}, Ljava/util/List;->iterator()Ljava/util/Iterator;

    move-result-object v1

    iget v3, p0, {PACKAGE}DivisionCombat$Job;->c:I

    invoke-static {{v3}}, {PACKAGE}DivisionRuntime;->state(I){PACKAGE}DivisionModel$State;

    move-result-object v3

    const/4 v4, 0x0

    :next_division
    invoke-interface {{v1}}, Ljava/util/Iterator;->hasNext()Z

    move-result v5

    if-eqz v5, :done

    invoke-interface {{v1}}, Ljava/util/Iterator;->next()Ljava/lang/Object;

    move-result-object v5

    instance-of v6, v5, Ljava/lang/Long;

    if-eqz v6, :next_division

    check-cast v5, Ljava/lang/Long;

    invoke-virtual {{v5}}, Ljava/lang/Long;->longValue()J

    move-result-wide v5

    invoke-static {{v3, v5, v6}}, {PACKAGE}DivisionModel;->find({PACKAGE}DivisionModel$State;J){PACKAGE}DivisionModel$Division;

    move-result-object v5

    if-eqz v5, :next_division

    iget-boolean v6, v5, {PACKAGE}DivisionModel$Division;->moving:Z

    if-eqz v6, :next_division

    iget v6, v5, {PACKAGE}DivisionModel$Division;->men:I

    if-lez v6, :next_division

    iget v6, v5, {PACKAGE}DivisionModel$Division;->province:I

    if-ne v6, v2, :next_division

    invoke-static {{v5}}, {PACKAGE}CrossProvinceMarch;->roughLegs({PACKAGE}DivisionModel$Division;)I

    move-result v6

    if-lt v6, v0, :unavailable

    const/4 v4, 0x1

    goto :next_division

    :unavailable
    const/4 v4, 0x0

    :done
    return v4
.end method"""


def patch(tree):
    package = tree / PKG
    patch_method(package / "ShoreSupport399s.smali", "bombardment(II)D", shore_support)
    patch_method(package / "MobileReserve.smali", "turnlogBody_checkRoutes(Ljava/util/List;)V", check_routes)
