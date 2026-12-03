"""Keep player army-plan anchors and stages when their computed front is out of range."""
import re
from patch388 import PKG

GAME = f"L{PKG}/"
PLAN = GAME + "BattlePlans$Plan;"
STATE = GAME + "DivisionModel$State;"
ARMY = GAME + "ArmySlots;"
ARGS = f"I{PLAN}{STATE}"
ORIGINAL = f"followFront({ARGS})V"
REFRESH = f"refreshFront({ARGS}Z)Z"
WAITING = "前线失联，等待重连"


def once(source, needle, replacement):
    if source.count(needle) != 1:
        raise ValueError(f"Expected exactly one front update anchor: {needle}")
    return source.replace(needle, replacement, 1)


def front_update(match):
    body = match[0]
    original_header = ".method static " + ORIGINAL
    # The marshal uses a disposable Plan to project a border. Preserve the existing
    # entry point and its empty-list result when that projection is impossible.
    wrapper = f"""{original_header}
    .locals 1

    const/4 v0, 0x0

    invoke-static {{p0, p1, p2, v0}}, {ARMY}->{REFRESH}

    return-void
.end method"""
    body = once(body, original_header, ".method private static " + REFRESH)
    body = once(body, ".registers 8", ".registers 9")
    reset = f"    const/4 p0, 0x0\n\n    iput-boolean p0, p1, {PLAN}->enabled:Z"
    body = once(body, reset, f"""    if-eqz p3, :clear_projection

    const-string p0, "{WAITING}"

    iput-object p0, p1, {PLAN}->status:Ljava/lang/String;

    const/4 p0, 0x0

    return p0

    :clear_projection
{reset}""")
    # Reconnect even if the new front equals the original anchors. Status is only
    # presentation; the boolean result controls whether any orders may run.
    returns = body.split("    return-void")
    if len(returns) != 3 or not returns[2].startswith("\n.end method"):
        raise ValueError("Unexpected exits from ArmySlots.followFront")
    body = returns[0] + f"""    if-eqz p3, :front_ready

    const-string p0, "{WAITING}"

    iget-object v0, p1, {PLAN}->status:Ljava/lang/String;

    invoke-virtual {{p0, v0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result p0

    if-eqz p0, :front_ready

    const-string p0, "前线已重连"

    iput-object p0, p1, {PLAN}->status:Ljava/lang/String;

    :front_ready
    const/4 p0, 0x1

    return p0""" + returns[1] + "    const/4 p0, 0x1\n\n    return p0" + returns[2]
    return wrapper + "\n\n" + body


def patch(tree):
    path = tree / PKG / "ArmySlots.smali"
    source = path.read_text(encoding="utf-8")
    method = re.compile(r"^\.method static " + re.escape(ORIGINAL) + r"\n.*?^\.end method$", re.M | re.S)
    if len(method.findall(source)) != 1:
        raise ValueError("Expected exactly one ArmySlots.followFront")
    source = method.sub(front_update, source, count=1)
    advance = f"    invoke-static {{p0, p1}}, {ARMY}->advanceStages(I{PLAN})V"
    source = once(source, advance + "\n", "")
    call = f"    invoke-static {{p0, p1, p2}}, {ARMY}->{ORIGINAL}"
    source = once(source, call, f"""    const/4 v0, 0x1

    invoke-static {{p0, p1, p2, v0}}, {ARMY}->{REFRESH}

    move-result v1

    if-nez v1, :front_connected

    return-void

    :front_connected
    iget-object v2, p1, {PLAN}->stages:Ljava/util/List;

    # Older plans can have no stage list. advanceStages has no work for those.
    if-eqz v2, :front_updated

    invoke-interface {{v2}}, Ljava/util/List;->size()I

    move-result v3

    if-eqz v3, :front_updated

{advance}

    invoke-interface {{v2}}, Ljava/util/List;->size()I

    move-result v1

    if-eq v3, v1, :front_updated

    # A completed stage replaces the front with its achieved objectives.
    invoke-static {{p0, p1, p2, v0}}, {ARMY}->{REFRESH}

    move-result v1

    if-nez v1, :front_updated

    return-void

    :front_updated""")
    path.write_text(source, encoding="utf-8")
