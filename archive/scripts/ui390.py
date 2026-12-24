"""修复省份栏、群指挥页、海陆命令触控与顶部绘制。"""
from patch388 import BATCH, P, STATE, method, once

PLAN = P + "BattlePlans$Plan;"
GROUP = P + "Command375$Group;"
BOX = P + "ProvinceBox389;"
MENU = P + "SliderMenu;"
HUD = P + "Hud390;->"
DRAW = "draw(" + BATCH + "IIZ)V"


def fleet_guard(source, signature, result):
    def insert(m):
        # 仅在入口使用空闲的局部寄存器 v0，原方法的寄存器编号无需移动。
        anchor = m.index("\n", m.index("    .registers "))
        guard = ("\n\n    invoke-static {}, " + HUD + "fleetControls()Z\n\n    move-result v0\n\n"
                 "    if-eqz v0, :army390\n\n    const/4 v0, 0x0\n\n    " + result +
                 " v0\n\n    :army390\n")
        return m[:anchor] + guard + m[anchor:]
    return method(source, signature, insert)


def scroll(source):
    at = "    iput-boolean v1, p0, " + MENU + "->scrollableX:Z"
    code = (at + "\n\n    if-nez v1, :scroll390\n\n    instance-of v1, p0, " + P +
            "Menu_InGame_ProvinceAction;\n\n    if-eqz v1, :scroll390\n\n    iget v1, p0, " + MENU +
            "->iPosX:I\n\n    iput v1, p0, " + MENU + "->iMenuPosX:I\n\n    iput v1, p0, " +
            MENU + "->iNewMenuPositionX:I\n\n    :scroll390")
    return method(source, "updateScrollable()V", lambda m: once(m, at, code))


def rail(source):
    def sync(m):
        call = "    invoke-static {}, " + BOX + "->syncFallback()V"
        m = once(m, call + "\n", "")
        return once(m, "    :cond_2d\n", "    :cond_2d\n" + call + "\n\n")
    source = method(source, "sync()V", sync)
    return begin_draw(source, DRAW, "p1")


def begin_draw(source, signature, register):
    def change(m):
        at = m.index("\n", m.index("    .registers "))
        return m[:at] + "\n\n    invoke-static/range {" + register + " .. " + register + "}, " + HUD + "begin(" + BATCH + ")V" + m[at:]
    return method(source, signature, change)


def land_menu(source):
    def edit(m):
        start = "    :cond_88\n"
        end = "    .line 396\n"
        # 跳过画进攻线和只能在群指挥页编辑的分段设置，保留查看、选择部队。
        m = once(m, start, start + "    iget-wide v2, p1, " + PLAN + "->marshalGroup389:J\n\n"
                 "    const-wide/16 v4, 0x0\n\n    cmp-long v2, v2, v4\n\n    if-nez v2, :managed390\n\n")
        return once(m, end, "    :managed390\n" + end)
    return method(source, "open(" + PLAN + "Ljava/util/Set;)V", edit)


def patch(root):
    top = "    invoke-static/range {p0 .. p3}, " + P + "AdaptiveUi;->top("
    army = "invoke-static {v9, v4, v5}, " + P + "Command375;->armyName(" + STATE + "J)Ljava/lang/String;"
    changes = {
        "SliderMenu": scroll,
        "MapRail": rail,
        "Menu_InGame": lambda s: method(s, DRAW, lambda m: once(m, top, "    invoke-static/range {p1 .. p1}, " +
                                                HUD + "begin(" + BATCH + ")V\n\n" + top)),
        "Hoi4Hud$AlertBar": lambda s: begin_draw(s, DRAW, "p1"),
        "CommandHud326": lambda s: method(s, "tab(" + BATCH + "IIIILcom/badlogic/gdx/graphics/Color;Ljava/lang/String;)V",
                lambda m: once(m, P + "CommandHud326;->PANEL:", P + "Hud390;->PANEL:")),
        "Army379": lambda s: fleet_guard(fleet_guard(s, "layout()Z", "return"), "inputAvailable(I)Z", "return"),
        "ArmyDesk": lambda s: fleet_guard(s, "dock()Z", "return"),
        "Army382": lambda s: fleet_guard(s, "surface()Z", "return"),
        "FormationDockUi": lambda s: fleet_guard(s, "placement0()" + P + "FormationDockUi$Placement;", "return-object"),
        "Command375$Group": lambda s: once(s, ".field volatile marshalLine389:Ljava/util/List;",
                ".field volatile marshalLine389:Ljava/util/List;\n\n.field marshalRoute390:Ljava/util/List;"),
        "Command375Ui": lambda s: method(s, "group(J)V", lambda m: once(m, army,
                "invoke-static {v9, v11, v4, v5}, " + P + "Marshal389Ui;->armyRow(" + STATE + GROUP + "J)Ljava/lang/String;")),
        "LandPlanTouch273$Context": land_menu,
    }
    for name, change in changes.items():
        f = root / (name + ".smali")
        f.write_text(change(f.read_text(encoding="utf-8")), encoding="utf-8")
