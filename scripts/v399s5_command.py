"""Keep sea control, army reinforcement and rail supply consistent with native rules."""

import re
from pathlib import Path


SOURCES = ["src/v399s5/command/VolunteerRoster399s5.java"]
PACKAGE = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PACKAGE}/"
STATE = f"{P}DivisionModel$State;"
UNIT = f"{P}DivisionModel$Division;"
PLAN = f"{P}BattlePlans$Plan;"
FLEET = f"{P}NavalRules$Fleet;"
STATUS = f"{P}SeaBattle$Status;"
NAVAL = f"{P}NavalRules;"
RAIL = f"{P}Rail361;"
MAP = "Ljava/util/HashMap;"


def once(source, before, after):
    if source.count(before) != 1:
        raise ValueError(f"Expected one command patch anchor: {before}")
    return source.replace(before, after, 1)


def method(source, signature, transform):
    pattern = re.compile(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise ValueError(f"Expected one command patch method: {signature}")
    match = matches[0]
    return source[:match.start()] + transform(match[0]) + source[match.end():]


def sea_control(source):
    # A legacy fleet without combat status still starts with full organization.
    native_score = f"    invoke-static {{p0}}, {NAVAL}->fleetSupremacyScore({FLEET})D"
    return method(source, f"score({FLEET})D", lambda body: once(body, native_score, f"""    iget-object v0, p0, {FLEET}->combat:{STATUS}

    if-eqz v0, :score_ready

    iget v0, v0, {STATUS}->org:I

    if-lez v0, :cond_f

    :score_ready
{native_score}"""))


def army_reinforcement(source):
    def availability(body):
        body = once(body, "    .registers 6", "    .registers 7")
        start = "    iget-object p0, p0, " + STATE + "->divisions:Ljava/util/List;"
        body = once(body, start, f"""    invoke-static {{}}, {P}FrontRoster;->country()I

    move-result v5

{start}""")
        return once(body, f"    iget v3, v2, {UNIT}->men:I\n\n    if-lez v3, :cond_39", f"""    invoke-static {{v2, v5, v5}}, {P}Army378Ops;->fieldUnit({UNIT}II)Z

    move-result v3

    if-eqz v3, :cond_39""")

    def reserve(body):
        body = once(body, "    .registers 9", "    .registers 11")
        anchor = f"    invoke-static {{p0}}, {P}ArmySlots;->sync({STATE})V"
        body = once(body, "    :cond_10\n" + anchor, f"""    :cond_10
    invoke-static {{}}, {P}FrontRoster;->country()I

    move-result v6

{anchor}""")
        anchor = f"    iget-boolean v5, v5, {UNIT}->moving:Z"
        return once(body, anchor, f"""    if-eqz v5, :cond_51

    invoke-static {{v5, v6, v6}}, {P}Army378Ops;->fieldUnit({UNIT}II)Z

    move-result v7

    if-eqz v7, :cond_51

{anchor}""")

    source = method(source, f"available({STATE})Ljava/util/List;", availability)
    return method(source, f"autoAssign({STATE}{PLAN})V", reserve)


def rail_sea_route(source):
    # A search holds one country. Cache overlapping sea provinces by zone for that search only.
    def naval(body):
        body = once(body, "    .registers 25", "    .registers 26")
        anchor = "    :cond_31\n    sget-object v6, " + RAIL + "->searches:Ljava/lang/ThreadLocal;"
        body = once(body, anchor, f"""    :cond_31
    new-instance v6, {MAP}

    invoke-direct {{v6}}, {MAP}-><init>()V

    move-object/16 v22, v6

    sget-object v6, {RAIL}->searches:Ljava/lang/ThreadLocal;""")
        return once(body, f"""    invoke-static {{v9}}, {P}MaritimePlans;->blocked(I)Z

    move-result v5

    if-eqz v5, :cond_e6""", f"""    move-object/from16 v5, v22

    invoke-static {{v1, v9, v5}}, {RAIL}->seaRouteAllowed399s5(II{MAP})Z

    move-result v5

    if-nez v5, :cond_e6""")

    return method(source, "naval(II[F)Z", naval) + f"""
.method private static seaRouteAllowed399s5(II{MAP})Z
    .registers 5

    invoke-static {{p1}}, {NAVAL}->zoneOf(I)I

    move-result v0

    if-ltz v0, :unmapped_sea

    invoke-static {{v0}}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;

    move-result-object v0

    invoke-virtual {{p2, v0}}, {MAP}->get(Ljava/lang/Object;)Ljava/lang/Object;

    move-result-object v1

    check-cast v1, Ljava/lang/Boolean;

    if-nez v1, :cached_zone

    invoke-static {{p0, p1}}, {NAVAL}->seaSupplyAllowed(II)Z

    move-result p0

    invoke-static {{p0}}, Ljava/lang/Boolean;->valueOf(Z)Ljava/lang/Boolean;

    move-result-object v1

    invoke-virtual {{p2, v0, v1}}, {MAP}->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

    return p0

    :cached_zone
    invoke-virtual {{v1}}, Ljava/lang/Boolean;->booleanValue()Z

    move-result v0

    return v0

    :unmapped_sea
    const/4 v0, 0x1

    return v0
.end method
"""


def restore_volunteers(source):
    anchor = f"    invoke-static {{}}, {P}Vol343;->loaded380v()V"
    restore = f"    invoke-static/range {{p0 .. p0}}, {P}VolunteerRoster399s5;->restore({P}Game;)V"
    for signature in ("loadSavedGame(I)V", "loadSavedGame_NEW(I)V"):
        source = method(source, signature, lambda body: once(body, anchor, restore + "\n\n" + anchor))
    return source


def apply(smali_root):
    root = Path(smali_root)
    if (root / PACKAGE).is_dir():
        root /= PACKAGE
    transforms = {
        "SeaBattle": sea_control,
        "ArmyDesk": army_reinforcement,
        "Rail361": rail_sea_route,
        "Game": restore_volunteers,
    }
    changes = {}
    for name, transform in transforms.items():
        path = root / f"{name}.smali"
        changes[path] = transform(path.read_text(encoding="utf-8"))
    for path, body in changes.items():
        path.write_text(body, encoding="utf-8")
