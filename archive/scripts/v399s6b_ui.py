"""v399s6b：统一 48 dp 触控下限、地图模式条不吞地图手势、点击容差按 dp、集团军详情关闭与提醒块禁用态。

只改交互：不改规则、数值和存档字段。dp 换算、手势状态机与详情关闭逻辑在 Touch399s6b，
这里只在原方法里插入最短的挂钩。贸易面板概况卡间距在 TradeDeskLayout400.java 中恢复为 8 dp。
"""

import re

from patch388 import P, PKG, method, once, public_in_package

SOURCES = (
    "src/v399s6b/touch/Touch399s6b.java",
    "src/v399s3-trade/TradeDeskLayout400.java",
)

TOUCH = P + "Touch399s6b;"
HUD = P + "HudInput399s;"
GAME = P + "AoCGame;"
ALERT = P + "Alert352;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def call_int(register, name):
    """对单个寄存器调用 Touch399s6b 的 (I)I 方法并写回。"""
    number = int(register[1:])
    if number <= 15:
        invoke = f"    invoke-static {{{register}}}, {TOUCH}->{name}(I)I"
    else:
        invoke = f"    invoke-static/range {{{register} .. {register}}}, {TOUCH}->{name}(I)I"
    return f"{invoke}\n\n    move-result {register}\n"


BUTTON_HEIGHT = re.compile(
    r"(    mul-int/lit8 (v\d+), \2, 0x3\n\n    div-int/lit8 \2, \2, 0x5\n\n"
    r"    invoke-static \{v\d+, \2\}, Ljava/lang/Math;->max\(II\)I\n\n    move-result (v\d+)\n)")


def touch_height(body, expected=1):
    """把 max(文字高 + 内边距, 按钮高 * 3 / 5) 的结果再取 48 dp 下限。"""
    found = BUTTON_HEIGHT.findall(body)
    if len(found) != expected:
        raise ValueError(f"按钮高度表达式数量 {len(found)} 与预期 {expected} 不符")
    return BUTTON_HEIGHT.sub(lambda m: m.group(1) + "\n" + call_int(m.group(3), "atLeastTouch"), body)


SELLER = P + "TradeDeskData400$Seller;"
VIEW = P + "TradeDeskView400;"


def trade_view(source):
    """窄屏第二行压缩到最后也要留住瓶颈原因：原方法改名，新壳在结果丢掉 limit 时补回。"""
    signature = f"fitOrderLine({SELLER}I)Ljava/lang/String;"

    def wrap(body):
        base = body.replace(f"fitOrderLine({SELLER}I)", f"fitOrderLine399s6bBase({SELLER}I)", 1)
        return base + f"""

.method static fitOrderLine({SELLER}I)Ljava/lang/String;
    .registers 4

    invoke-static {{p0, p1}}, {VIEW}->fitOrderLine399s6bBase({SELLER}I)Ljava/lang/String;

    move-result-object v0

    invoke-static {{p0, p1, v0}}, {TOUCH}->fitLimit({SELLER}ILjava/lang/String;)Ljava/lang/String;

    move-result-object v0

    return-object v0
.end method"""
    return method(source, signature, wrap)


def army378_place(source):
    """集团军台的两行预留按放大前的行高（Touch399s6b.deskRow），命令条自己的行高仍随 48 dp。"""
    def change(body):
        anchor = re.compile(r"(    \.line 275\n)    invoke-static \{\}, " + re.escape(P) + r"Army378;->rowH\(\)I\n")
        if len(anchor.findall(body)) != 1:
            raise ValueError("Army378.placeBar 的台下预留位置与预期不同")
        return anchor.sub(lambda m: m.group(1) + f"    invoke-static {{}}, {TOUCH}->deskRow()I\n", body)
    return method(source, "placeBar()V", change)


def trade_compact(source):
    """紧凑卖家行改走 Touch399s6b.compactLine，按压缩比 0.6 去掉次要项。"""
    layout = P + "TradeDeskLayout400$Layout;"
    old = f"    invoke-static {{v15, v5}}, {VIEW}->compactSellerLine({SELLER}Z)Ljava/lang/String;\n"
    new = f"    invoke-static {{v15, v5, v8}}, {TOUCH}->compactLine({SELLER}Z{layout})Ljava/lang/String;\n"
    return method(source, f"drawCompactSellers(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;{layout}IZ)V",
                  lambda body: once(body, old, new))


def edit(root, name, transform):
    path = root / f"{name}.smali"
    path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")


# ---------------------------------------------------------------- 1. 48 dp 触控下限

def army378(source):
    source = army378_place(source)
    source = method(source, "rowH()I", touch_height)
    # 详情打开时，面板内触控不穿透、面板外轻点先关详情（逻辑见 Touch399s6b.armyDown / armyMove / armyUp）。
    for name, target in (("down", "armyDown"), ("move", "armyMove"), ("up", "armyUp")):
        source = method(source, f"{name}(III)Z", lambda body, target=target, name=name: f""".method static {name}(III)Z
    .registers 4

    invoke-static {{p0, p1, p2}}, {TOUCH}->{target}(III)Z

    move-result v0

    return v0
.end method""")
    return source


def army382(source):
    return method(source, "place()Z", touch_height)


def army378_detail(source):
    source = method(source, "fits(I)Z", touch_height)
    return method(source, f"draw({BATCH}JI)V", touch_height)


def command376(source):
    return method(source, f"draw({BATCH})V", touch_height)


def outline340(source):
    def change(body):
        height = re.compile(r"(    move-result (v\d+)\n\n)(    sput \2, " + re.escape(P) + r"Outline340;->h:I)")
        width = re.compile(r"(    sput (v\d+), " + re.escape(P) + r"Outline340;->w:I)")
        if len(height.findall(body)) != 1 or len(width.findall(body)) != 1:
            raise ValueError("Outline340.draw 的宽高赋值与预期不同")
        body = height.sub(lambda m: m.group(1) + call_int(m.group(2), "atLeastTouch") + "\n" + m.group(3), body)
        return width.sub(lambda m: call_int(m.group(2), "atLeastTouch") + "\n" + m.group(1), body)
    return method(source, f"draw({BATCH})V", change)


def hoi4_hud(source):
    # 原版提醒条的最低高度 0x18 像素改为不小于 48 dp（该方法当前被提前 return 关闭，条目由底栏提醒块承担）。
    def change(body):
        anchor = re.compile(r"(    invoke-static \{v6, v4\}, Ljava/lang/Math;->max\(II\)I\n\n    move-result (v\d+)\n)")
        if len(anchor.findall(body)) != 1:
            raise ValueError("syncAlertBar 的高度下限与预期不同")
        return anchor.sub(lambda m: m.group(1) + "\n" + call_int(m.group(2), "atLeastTouch"), body)
    return method(source, f"syncAlertBar({P}MenuManager;I)V", change)


def front_roster(source):
    old = "    const/high16 v1, 0x42300000    # 44.0f\n"
    return method(source, "touchSize(Landroid/app/Activity;)I", lambda body: once(
        body, old, "    const/high16 v1, 0x42400000    # 48.0f\n"))


def dept397y(source):
    anchor = "    invoke-static {v1, v2}, Ljava/lang/Math;->min(II)I\n\n    move-result v16\n"
    return method(source, f"title({BATCH}Ljava/lang/String;IIIILcom/badlogic/gdx/graphics/Color;Z)V",
                  lambda body: once(body, anchor, anchor + f"""
    move v1, v0

    move/from16 v2, v16

    move v3, v15

    invoke-static {{v1, v2, v3}}, {TOUCH}->strip(III)I

    move-result v16
"""))


# ---------------------------------------------------------------- 3. 点击容差 >= 8 dp

def slop_tail(source):
    tail = "    move-result v0\n\n    return v0\n"
    return method(source, "slop()I", lambda body: once(body, tail, f"""    move-result v0

    invoke-static {{v0}}, {TOUCH}->slop(I)I

    move-result v0

    return v0
"""))


def gesture379a(source):
    anchor = ("    const/4 v1, 0x3\n\n    invoke-static {v1, v0}, Ljava/lang/Math;->max(II)I\n\n"
              "    move-result v0\n\n    int-to-long v1, p0\n")
    return method(source, "close(II)Z", lambda body: once(body, anchor, anchor.replace(
        "    int-to-long v1, p0\n", f"    invoke-static {{v0}}, {TOUCH}->slop(I)I\n\n    move-result v0\n\n    int-to-long v1, p0\n")))


# ---------------------------------------------------------------- 2. 地图模式条

def hud_input(source):
    source = public_in_package(source, ("captured", "modeOwner", "outside"))
    # TradeDesk400.modal 的放行之后、原有按下逻辑之前先问手势状态机。
    entry = f"    sget-object v0, {P}CFG;->menuManager:{P}MenuManager;\n"
    source = method(source, "route(IIII)Z", lambda body: once(body, entry, f"""    invoke-static {{p0, p1, p2, p3}}, {TOUCH}->gate(IIII)I

    move-result v0

    if-eqz v0, :gate_old399s6b

    const/4 v1, 0x1

    if-eq v0, v1, :gate_swallow399s6b

    const/4 v0, 0x0

    return v0

    :gate_swallow399s6b
    return v1

    :gate_old399s6b
""" + entry))
    source = method(source, "cancelPointer399s6a(I)V", lambda body: once(
        body, "    .registers 4\n", f"    .registers 4\n\n    invoke-static {{p0}}, {TOUCH}->cancelPointer(I)V\n"))
    source = method(source, "clearPointers399s6()V", lambda body: once(
        body, "    .registers 1\n", f"    .registers 1\n\n    invoke-static {{}}, {TOUCH}->reset()V\n"))

    def capture(body):
        return once(body, "    .registers 2\n\n    if-nez p0, :cond_15\n", f"""    .registers 3

    invoke-static {{}}, {TOUCH}->passing()Z

    move-result v0

    if-eqz v0, :capture_normal399s6b

    if-nez p0, :capture_yes399s6b

    invoke-static {{p1}}, {HUD}->order({P}MenuManager;)Z

    move-result v0

    return v0

    :capture_yes399s6b
    const/4 v0, 0x1

    return v0

    :capture_normal399s6b
    if-nez p0, :cond_15
""")
    return method(source, f"captureResult(Z{P}MenuManager;)Z", capture)


def alert352(source):
    return method(source, f"drawText({BATCH}IIZ)V", lambda body: f""".method protected drawText({BATCH}IIZ)V
    .registers 5

    invoke-static {{p0, p1, p2, p3}}, {P}Alert397x;->draw({ALERT}{BATCH}II)V

    invoke-static {{p0, p1, p2, p3}}, {TOUCH}->dimAlert({ALERT}{BATCH}II)V

    return-void
.end method""")


def ao_c_game(source):
    replay = re.compile(r"(" + re.escape(HUD) + r"->route\(IIII\)Z\n\n    move-result v0\n\n"
                        r"    if-eqz v0, (:cond_\w+)\n\n    return v0\n\n    \2\n)")
    hook = f"\n    invoke-static {{p0}}, {TOUCH}->replay({GAME})V\n"
    for name in ("touchDown(IIII)Z", "touchDragged(III)Z"):
        def change(body):
            if len(replay.findall(body)) != 1:
                raise ValueError("AoCGame 的 HUD 放行位置与预期不同 " + name)
            return replay.sub(lambda m: m.group(1) + hook, body)
        source = method(source, name, change)

    def key_down(body):
        anchor = re.compile(r"(TradeDesk400;->keyDown\(I\)Z\n\n    move-result v0\n\n    if-eqz v0, (:cond_\w+)\n\n"
                            r"    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME)
                            + r"->clearTradeMapMove400\(\)V\n\n    return v0\n\n    \2\n)")
        if len(anchor.findall(body)) != 1:
            raise ValueError("keyDown 的面板挂钩位置与预期不同")
        return anchor.sub(lambda m: m.group(1) + f"""
    invoke-static {{p1}}, {TOUCH}->keyDown(I)Z

    move-result v0

    if-eqz v0, :detail_key399s6b

    return v0

    :detail_key399s6b
""", body)

    def key_up(body):
        anchor = re.compile(r"(TradeDesk400;->keyUp\(I\)Z\n\n    move-result v0\n\n    if-eqz v0, (:cond_\w+)\n\n"
                            r"    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME)
                            + r"->clearTradeMapMove400\(\)V\n\n    return v0\n\n    \2\n)")
        if len(anchor.findall(body)) != 1:
            raise ValueError("keyUp 的面板挂钩位置与预期不同")
        return anchor.sub(lambda m: m.group(1) + f"""
    invoke-static/range {{p1 .. p1}}, {TOUCH}->keyUp(I)Z

    move-result v0

    if-eqz v0, :detail_key399s6b

    return v0

    :detail_key399s6b
""", body)
    source = method(source, "keyDown(I)Z", key_down)
    return method(source, "keyUp(I)Z", key_up)


def touch(source):
    anchor = re.compile(r"(MenuManager;->actionUp\(II\)Z\n\n    move-result p3\n\n    if-nez p3, (:cond_\w+)\n)")

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("Touch.actionUp 的菜单接手位置与预期不同")
        return anchor.sub(lambda m: m.group(1) + f"""
    invoke-static {{}}, {TOUCH}->closeDetailOnTap()Z

    move-result p3

    if-nez p3, {m.group(2)}
""", body)
    source = method(source, "actionUp(III)V", change)
    # 收尾：无论 actionUp 从哪个出口返回，都清掉未被消费的“面板外轻点”标记。
    source = method(source, "actionUp(III)V", lambda body: body.replace(
        ".method protected final actionUp(III)V", ".method private actionUp399s6bBase(III)V", 1) + f"""

.method protected final actionUp(III)V
    .registers 4

    invoke-direct {{p0, p1, p2, p3}}, {P}Touch;->actionUp399s6bBase(III)V

    invoke-static {{}}, {TOUCH}->clearClose()V

    return-void
.end method""")
    return method(source, "resetAllModes()V", lambda body: once(
        body, "    .registers 2\n", f"    .registers 2\n\n    invoke-static {{}}, {TOUCH}->clearClose()V\n"))


EDITS = (
    ("Army378", army378),
    ("Army382", army382),
    ("Army378Detail", army378_detail),
    ("Command376", command376),
    ("Outline340", outline340),
    ("Hoi4Hud", hoi4_hud),
    ("FrontRoster", front_roster),
    ("Dept397y", dept397y),
    ("FieldTouch", slop_tail),
    ("Army378Input", slop_tail),
    ("Gesture379a", gesture379a),
    ("HudInput399s", hud_input),
    ("Alert352", alert352),
    ("AoCGame", ao_c_game),
    ("Touch", touch),
    ("TradeDeskView400", lambda source: trade_compact(trade_view(source))),
)


def apply(tree):
    root = tree / PKG
    for name, transform in EDITS:
        edit(root, name, transform)
