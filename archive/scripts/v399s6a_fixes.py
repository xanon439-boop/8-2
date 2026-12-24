"""v399s6a：补回读档遗漏的名册标记，清理被取消指针的 HUD 捕获位，并让贸易面板不被地图模式条吞触。"""

from pathlib import Path

from patch388 import P, PKG, method, once

SOURCES = ()
COUNTRY = P + "IndustryRules$Country;"
HUD = P + "HudInput399s;"
DESK = P + "TradeDesk400;"
GAME_OBJECT = "Ljava/io/ObjectInputStream$GetField;"


def roster_flag(source):
    """readObject 用 GetField 逐字段还原，scenarioRoster399s4 此前没有被读回。"""
    carry = f"    iput v4, p0, {COUNTRY}->materialHalfCarry399s5:I"
    return method(source, "readObject(Ljava/io/ObjectInputStream;)V", lambda body: once(
        body, carry, carry + f"""

    const-string v1, "scenarioRoster399s4"
    const/4 v2, 0x0
    invoke-virtual {{v0, v1, v2}}, {GAME_OBJECT}->get(Ljava/lang/String;Z)Z
    move-result v4
    iput-boolean v4, p0, {COUNTRY}->scenarioRoster399s4:Z"""))


def hud(source):
    # 面板打开时 HUD 不再抢指针；面板打开前已被捕获的指针顺便放掉，避免捕获位残留。
    entry = "    .registers 14\n"
    source = method(source, "route(IIII)Z", lambda body: once(body, entry, entry + f"""
    invoke-static {{}}, {DESK}->modal()Z

    move-result v0

    if-eqz v0, :desk_closed399s6a

    invoke-static {{p3}}, {HUD}->cancelPointer399s6a(I)V

    const/4 v0, 0x0

    return v0

    :desk_closed399s6a
"""))
    return source + f"""
.method static cancelPointer399s6a(I)V
    .registers 4

    if-ltz p0, :done

    const/16 v0, 0x20

    if-ge p0, v0, :done

    const/4 v0, 0x1

    shl-int/2addr v0, p0

    not-int v0, v0

    sget v1, {HUD}->captured:I

    and-int/2addr v1, v0

    sput v1, {HUD}->captured:I

    sget v1, {HUD}->outside:I

    and-int/2addr v1, v0

    sput v1, {HUD}->outside:I

    :done
    return-void
.end method
"""


def touch_cancelled(source):
    native = f"""    invoke-static {{p3}}, {DESK}->cancel(I)Z

    move-result v0
"""
    return method(source, "touchCancelled(IIII)Z", lambda body: once(
        body, native, native + f"\n    invoke-static {{p3}}, {HUD}->cancelPointer399s6a(I)V\n"))


def apply(tree):
    root = Path(tree) / PKG
    edits = {"IndustryRules$Country": roster_flag, "HudInput399s": hud, "AoCGame": touch_cancelled}
    changes = {}
    for name, transform in edits.items():
        path = root / f"{name}.smali"
        changes[path] = transform(path.read_text(encoding="utf-8"))
    for path, source in changes.items():
        path.write_text(source, encoding="utf-8")
