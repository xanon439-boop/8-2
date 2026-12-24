"""v399s6c 开发构建：钢4式“军队调拨”整屏面板 ArmyDesk400（只改界面与交互，不改部队规则数值，不新增存档字段）。

注意：ArmyDesk 是原来的命令台，ArmyDesk400 才是这个面板；命令台关闭时面板才能打开，两者不同时存在。
面板的规则、数据、布局、绘制和触控都在 src/v399s6c-army/（Army400、ArmyData400、ArmyLayout400、ArmyView400、ArmyDesk400），
这里只做 smali 注入，所有钩子都放在 v399s6b_law.apply 之后，锚定在法律面板生成的标签上，四个整屏面板顺序固定为 贸易 → 外交 → 法律 → 军队：
- AoCGame 的 touchDown / touchDragged / touchUp / touchCancelled / scrolled / keyDown / keyUp / keyTyped / mouseMoved
  紧跟在法律面板的钩子之后再交给本面板（四个面板互斥，打开时全部吞掉），在 LawDesk400.draw 之后绘制，
  pause / dispose / 地图平移同样追加一行；HudInput399s.route 对本面板像 LawDesk400.modal() 一样放行，
  HudInput399s.cancel、Gesture379a.systemCancel 各追加一行取消手势；TradeDesk400.show 紧接法律面板之后先关本面板；
  DipDesk400.show、LawDesk400.show（源码）各先关本面板；
- 入口（都落回旧界面作为后备）：提醒条“未编入集团军的师”的回调 Unassigned391$1.run 方法头先 openPool；
  FormationDockUi.createFromDock 在地图上没有选中师时打开面板并聚焦“新建集团军”；命令台“集团军与将领”菜单后加一行“调拨面板 ›”；
  集团军详情卡（Army378Detail）没有框选师时中间一格是“调拨面板”（代码 3），有框选时仍是“编入已选”，按钮最多三个，每格不够 48 dp 就不加；
  底部卡片轻点、地图框选编入、长按都保持原样；
- ArmyGroups.locked 改为包内可见（必须在生成桩之前）；Army378Ops.commit、ArmyGroups.remove、Create379a.empty、ArmySlots.appoint、
  Unassigned391.roster、ArmyLimit389.* 与电脑的 DivisionAi、FrontlineAi、AI_* 方法体不变；
- 字库补入面板新增的汉字。

锚点只锚定脚本生成的标签或不会变的调用语句，每个锚点必须恰好匹配 1 次，否则 ValueError。
"""

import re

from patch388 import P, method, once, public_in_package
from v399s3_trade import desk

ARMY = P + "ArmyDesk400;->"
LAW = P + "LawDesk400;->"
GAME = P + "AoCGame;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
DETAIL = P + "Army378Detail;"

SOURCES = (
    "src/v399s6c-army/Army400.java",
    "src/v399s6c-army/ArmyData400.java",
    "src/v399s6c-army/ArmyLayout400.java",
    "src/v399s6c-army/ArmyView400.java",
    "src/v399s6c-army/ArmyDesk400.java",
)

# 面板里直接显示的外部文字：集团军名、超编状态与预览、将领名、调拨提示、解散、未编师提醒。
# 与 tests/v399s6b/army/check_dex.py 的 EXTERNAL 逐项一致（那边没有 .smali 后缀），构建和静态核对扫描同一批类。
EXTERNAL = ("Command375.smali", "ArmyLimit389.smali", "Generals.smali", "Army382.smali", "Army378Ops.smali",
            "ArmyGroups.smali", "Unassigned391.smali")


def edit(root, name, transform):
    path = root / f"{name}.smali"
    path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")


def plain(body):
    """去掉调试行号（.line N），便于按语句锚定；对代码没有影响。"""
    return re.sub(r"^    \.line \d+\n", "", body, flags=re.M)


# ---------------------------------------------------------------- AoCGame

def guard(call, label):
    return (f"\n    {call}\n\n    move-result v0\n\n    if-eqz v0, :{label}\n\n"
            f"    invoke-direct/range {{p0 .. p0}}, {GAME}->clearTradeMapMove400()V\n\n"
            f"    return v0\n\n    :{label}\n")


def after_law_guard(source, signature, call, label):
    """在该方法里法律面板钩子的“返回真则收手”块（以 :lawdesk400 结尾）之后，追加本面板的同样一块。"""
    pattern = re.compile(
        r"(    invoke-static(?:/range)? \{[^\n]*\}, " + re.escape(LAW) + r"[^\n]*\n\n    move-result v0\n\n"
        r"    if-eqz v0, :lawdesk400\n\n    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME)
        + r"->clearTradeMapMove400\(\)V\n\n    return v0\n\n    :lawdesk400\n)")

    def change(body):
        if len(pattern.findall(body)) != 1:
            raise ValueError("AoCGame 的 LawDesk400 钩子位置与预期不同 " + signature)
        return pattern.sub(lambda m: m.group(1) + guard(call, label), body)
    return method(source, signature, change)


def ao_c_game(source):
    hooks = (
        ("touchDown(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {ARMY}down(IIII)Z"),
        ("touchDragged(III)Z", f"invoke-static {{p1, p2, p3}}, {ARMY}move(III)Z"),
        ("touchUp(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {ARMY}up(IIII)Z"),
        ("touchCancelled(IIII)Z", f"invoke-static {{p3}}, {ARMY}cancel(I)Z"),
        ("scrolled(FF)Z", f"invoke-static {{p2}}, {ARMY}scrolled(F)Z"),
        ("keyDown(I)Z", f"invoke-static {{p1}}, {ARMY}keyDown(I)Z"),
        ("keyUp(I)Z", f"invoke-static/range {{p1 .. p1}}, {ARMY}keyUp(I)Z"),
        ("keyTyped(C)Z", f"invoke-static {{}}, {ARMY}modal()Z"),
        ("mouseMoved(II)Z", f"invoke-static {{}}, {ARMY}modal()Z"),
    )
    for signature, call in hooks:
        source = after_law_guard(source, signature, call, "armydesk400")
    draw = f"    invoke-static {{v6}}, {LAW}draw({BATCH})V\n"
    source = once(source, draw, draw + f"\n    invoke-static {{v6}}, {ARMY}draw({BATCH})V\n")
    cancel = f"    invoke-static {{}}, {LAW}cancelInteraction()V\n"
    source = method(source, "pause()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {ARMY}cancelInteraction()V\n"))
    dispose = f"    invoke-static {{}}, {LAW}dispose()V\n"
    source = method(source, "dispose()V", lambda body: once(body, dispose, dispose + f"\n    invoke-static {{}}, {ARMY}dispose()V\n"))
    # 地图平移：法律面板的 modal 判断之后，本面板打开时同样跳到 :dip_pan400 清掉平移状态。
    pan = f"    invoke-static {{}}, {LAW}modal()Z\n\n    move-result v0\n\n    if-nez v0, :dip_pan400\n"
    return once(source, pan, pan + f"\n    invoke-static {{}}, {ARMY}modal()Z\n\n    move-result v0\n\n    if-nez v0, :dip_pan400\n")


# ---------------------------------------------------------------- 取消手势与放行

def hud_input(source):
    cancel = f"    invoke-static {{}}, {LAW}cancelInteraction()V\n"
    source = method(source, "cancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {ARMY}cancelInteraction()V\n"))
    anchor = "    :law_pass400\n"
    block = f"""    :law_pass400
    invoke-static {{}}, {ARMY}modal()Z

    move-result v0

    if-eqz v0, :army_pass400

    invoke-static {{p3}}, {P}HudInput399s;->cancelPointer399s6a(I)V

    const/4 v0, 0x0

    return v0

    :army_pass400
"""
    return method(source, "route(IIII)Z", lambda body: once(body, anchor, block))


def gesture(source):
    cancel = f"    invoke-static {{}}, {LAW}cancelInteraction()V\n"
    return method(source, "systemCancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {ARMY}cancelInteraction()V\n"))


def trade_desk(source):
    anchor = f"    invoke-static {{}}, {LAW}exclusive()V\n"
    return method(source, f"show({P}CampaignTrade$Desk;)Z", lambda body: once(
        body, anchor, anchor + f"\n    invoke-static {{}}, {ARMY}exclusive()V\n"))


# ---------------------------------------------------------------- 入口改道

def head(source, signature, call, label):
    """方法头（.registers 之后）：面板打开成功就直接返回，否则落回原方法体。v0 此时还没有被使用。"""
    hook = (f"    {call}\n\n    move-result v0\n\n    if-eqz v0, :{label}\n\n    return-void\n\n    :{label}\n")

    def change(body):
        found = list(re.finditer(r"^    \.registers \d+\n", body, re.M))
        if len(found) != 1:
            raise ValueError("入口方法的 .registers 位置与预期不同 " + signature)
        m = found[0]
        return body[:m.end()] + "\n" + hook + body[m.end():]
    return method(source, signature, change)


def unassigned(source):
    """提醒条“未编入集团军的师”的回调：先试面板，打不开再走原来的“选中全部未编师”。"""
    return head(source, "run()V", f"invoke-static {{}}, {ARMY}openPool()Z", "army_pass400")


def formation_dock(source):
    """createFromDock：地图上没有选中师（原来只提示“先在地图上点选…”）时先试面板并聚焦“新建集团军”，打不开再提示。"""
    old = '    const-string v0, "' + desk.escape("先在地图上点选或框选要编组的师") + '"\n'
    hook = f"""    invoke-static {{}}, {ARMY}openCreate()Z

    move-result v1

    if-eqz v1, :army_pass400

    return-void

    :army_pass400
"""
    return method(source, "createFromDock()V", lambda body: once(body, old, hook + old))


def army_desk(source):
    """命令台“集团军与将领”菜单后追加“调拨面板 ›”一行（名称列表 v0、回调列表 v1；v2 此时空闲）。"""
    anchor = (f"    new-instance v2, {P}ArmyDesk$$ExternalSyntheticLambda21;\n\n"
              f"    invoke-direct {{v2}}, {P}ArmyDesk$$ExternalSyntheticLambda21;-><init>()V\n\n"
              "    invoke-interface {v1, v2}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n")
    block = f"""
    invoke-static {{}}, {ARMY}menuLabel()Ljava/lang/String;

    move-result-object v2

    invoke-interface {{v0, v2}}, Ljava/util/List;->add(Ljava/lang/Object;)Z

    invoke-static {{}}, {ARMY}desk()Ljava/lang/Runnable;

    move-result-object v2

    invoke-interface {{v1, v2}}, Ljava/util/List;->add(Ljava/lang/Object;)Z
"""
    return method(source, "more()V", lambda body: once(plain(body), anchor, anchor + block))


def army_detail(source):
    """集团军详情卡的按钮条：没有框选师时是 任命将领 / 调拨面板 / 关闭，有框选时仍是 任命将领 / 编入已选 / 关闭，按钮最多三个（与原来一样）。

    ArmyDesk400.detailButtons(picked, 内宽, 间距) 决定按钮数：没有框选时只有每格不小于 48 dp 且放得下文字才是 3 个，否则退回原来的 2 个；
    它同时把“本帧是否画了调拨面板按钮”记在 ArmyDesk400.detailPanel，buttonAt 据此把中间一格映射成按钮代码 3。
    """
    button = f"{DETAIL}->button(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIILjava/lang/String;)V"
    flag = f"{ARMY}detailPanel:Z"

    def draw(body):
        body = plain(body)
        # picked 在 v0，内宽在 v26，按钮间距在 v4；v1~v3 此时空闲（随后都会被重新赋值）。非 range 调用放不下 v26，所以先挪到连续的低寄存器。
        nb = f"    sput v7, {DETAIL}->nb:I\n"
        call = (f"    move v1, v0\n\n    move/from16 v2, v26\n\n    move v3, v4\n\n"
                f"    invoke-static/range {{v1 .. v3}}, {ARMY}detailButtons(III)I\n\n    move-result v7\n\n")
        body = once(body, nb, call + nb)
        # “编入已选”只在框选了师（picked > 0）时画；原来用 nb == 3 判断，现在 nb == 3 也可能是调拨面板。
        pattern = re.compile(r"    sget v1, " + re.escape(DETAIL) + r"->nb:I\n\n    const/4 v2, 0x3\n\n    if-ne v1, v2, (:cond_\w+)\n")
        if len(pattern.findall(body)) != 1:
            raise ValueError("Army378Detail.draw 的“编入已选”条件与预期不同")
        body = pattern.sub(lambda m: f"    if-lez v0, {m.group(1)}\n", body)
        pattern = re.compile(r"(    :cond_\w+\n)(    sget v14, " + re.escape(DETAIL) + r"->bwid:I\n\n    add-int/2addr v4, v14\n)")
        if len(pattern.findall(body)) != 1:
            raise ValueError("Army378Detail.draw 的“关闭”按钮位置与预期不同")
        block = f"""    sget-boolean v12, {flag}

    if-eqz v12, :army_nopanel400

    sget v14, {DETAIL}->bwid:I

    add-int v12, v27, v14

    add-int/2addr v12, v4

    sget v13, {DETAIL}->btnY:I

    sget v15, {DETAIL}->btnH:I

    invoke-static {{}}, {ARMY}detailLabel()Ljava/lang/String;

    move-result-object v16

    move-object/from16 v11, p0

    invoke-static/range {{v11 .. v16}}, {button}

    :army_nopanel400
"""
        return pattern.sub(lambda m: m.group(1) + block + m.group(2), body)

    def button_at(body):
        body = plain(body)
        pattern = re.compile(r"(    const/4 p0, 0x1\n\n    sub-int/2addr v3, p0\n\n)    if-ne v2, v3, :(cond_\w+)\n\n    const/4 p0, 0x2\n\n")
        if len(pattern.findall(body)) != 1:
            raise ValueError("Army378Detail.buttonAt 的按钮序号映射与预期不同")
        # 最后一格仍是关闭（2）；中间一格原来是编入已选（1），本帧画了调拨面板按钮时改为 3。
        return pattern.sub(lambda m: m.group(1) + f"""    if-ne v2, v3, :army_mid400

    const/4 p0, 0x2

    goto :{m.group(2)}

    :army_mid400
    sget-boolean v3, {flag}

    if-eqz v3, :{m.group(2)}

    const/4 p0, 0x3

""", body)

    def up(body):
        body = plain(body)
        pattern = re.compile(r"(    invoke-static \{\}, " + re.escape(P) + r"ArmyDesk;->generals\(\)V\n\n    goto (:goto_\w+)\n\n    :cond_\w+\n)")
        if len(pattern.findall(body)) != 1:
            raise ValueError("Army378Detail.up 的“任命将领”分支与预期不同")
        return pattern.sub(lambda m: m.group(1) + f"""    const/4 p1, 0x3

    if-ne p0, p1, :army_skip400

    invoke-static {{}}, {ARMY}openFromDetail()V

    goto {m.group(2)}

    :army_skip400
""", body)

    source = method(source, f"draw({BATCH}JI)V", draw)
    source = method(source, "buttonAt(II)I", button_at)
    return method(source, "up(II)V", up)


# ---------------------------------------------------------------- 字库

def font(root, sources):
    """面板新增的汉字补进字库；外部类文字（集团军名、超编状态、预览等）一并核对。"""
    saved = desk.EXTERNAL
    desk.EXTERNAL = EXTERNAL
    try:
        return desk.font(root / "LanguageManager.smali", sources, root)
    finally:
        desk.EXTERNAL = saved


def apply(tree, sources=None):
    root = tree / "age/of/civilizations2/jakowski/lukasz"
    edit(root, "AoCGame", ao_c_game)
    edit(root, "HudInput399s", hud_input)
    edit(root, "Gesture379a", gesture)
    edit(root, "TradeDesk400", trade_desk)
    edit(root, "Unassigned391$1", unassigned)
    edit(root, "FormationDockUi", formation_dock)
    edit(root, "ArmyDesk", army_desk)
    edit(root, "Army378Detail", army_detail)
    # ArmyGroups.locked 在生成桩之前改为包内可见，面板的 canDisband 才能调用它。
    edit(root, "ArmyGroups", lambda source: public_in_package(source, ("locked",)))
    if sources:
        font(root, sources)
