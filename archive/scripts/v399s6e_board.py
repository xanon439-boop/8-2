"""v399s6e 开发构建：政治、建设、海军三页的钢4式“看板”整屏面板 Board400（只改界面与入口，不改规则数值，不新增存档字段）。

面板的版式、取数、绘制和触控都在 src/v399s6d-board/（BoardLayout400、BoardData400、Board400），这里只做 smali 注入。
所有钩子都放在 v399s6c_army.apply 之后，锚定在军队调拨面板生成的标签上，五个整屏面板顺序固定为 贸易 → 外交 → 法律 → 军队 → 看板：
- AoCGame 的 touchDown / touchDragged / touchUp / touchCancelled / scrolled / keyDown / keyUp / keyTyped / mouseMoved
  紧跟在军队面板的钩子之后再交给看板（五个面板互斥，打开时全部吞掉），在 ArmyDesk400.draw 之后绘制，
  pause / dispose / 地图平移同样追加一行；HudInput399s.route 对看板像 ArmyDesk400.modal() 一样放行，
  HudInput399s.cancel、Gesture379a.systemCancel 各追加一行取消手势；TradeDesk400.show 紧接军队面板之后先关看板；
  DipDesk400.show、LawDesk400.show、ArmyDesk400.show（源码）各先关看板；
- 入口（打不开时一律落回旧菜单）：DomesticDesk.open（部门菜单“政治”）、Top397w.buildTab（“建设”）、Naval338.open（“海军”）方法头先试看板；
  看板里的按钮调用原有的详细窗口（FocusTrees.open、Advisors、DecisionsUi、经济/征兵法案、Top397w.industry、Naval338 的舰队菜单等），
  这些调用不经过上面三个入口，不会绕回看板；
- DomesticDesk.openChild、Naval338.fleet、Naval338.line 改为包内可见（必须在生成桩之前），方法体不变；
- 字库补入看板新增的汉字，以及卡片上直接显示的其他类文字。

锚点只锚定脚本生成的标签或不会变的调用语句，每个锚点必须恰好匹配 1 次，否则 ValueError。
"""

import re

from patch388 import P, method, once, public_in_package
from v399s3_trade import desk
from v399s6c_army import edit, head

BOARD = P + "Board400;->"
ARMY = P + "ArmyDesk400;->"
GAME = P + "AoCGame;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"

SOURCES = (
    "src/v399s6d-board/BoardLayout400.java",
    "src/v399s6d-board/BoardData400.java",
    "src/v399s6d-board/Board400.java",
)

# 卡片上直接显示的外部文字：建造队列条目、舰队行、国策时长、经济/征兵法案名与效果、顾问效果、民心、执政党。
EXTERNAL = ("ConstructionOverview.smali", "IndustryRules.smali", "Naval338.smali", "FocusClock391.smali",
            "FocusTrees.smali", "EconomyRules.smali", "ManpowerSupport.smali", "Advisors.smali", "Top397w.smali",
            "PartyPolitics.smali", "PoliticalPower.smali", "Law341.smali")


# ---------------------------------------------------------------- AoCGame

def guard(call, label):
    return (f"\n    {call}\n\n    move-result v0\n\n    if-eqz v0, :{label}\n\n"
            f"    invoke-direct/range {{p0 .. p0}}, {GAME}->clearTradeMapMove400()V\n\n"
            f"    return v0\n\n    :{label}\n")


def after_army_guard(source, signature, call, label):
    """在该方法里军队面板钩子的“返回真则收手”块（以 :armydesk400 结尾）之后，追加看板的同样一块。"""
    pattern = re.compile(
        r"(    invoke-static(?:/range)? \{[^\n]*\}, " + re.escape(ARMY) + r"[^\n]*\n\n    move-result v0\n\n"
        r"    if-eqz v0, :armydesk400\n\n    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME)
        + r"->clearTradeMapMove400\(\)V\n\n    return v0\n\n    :armydesk400\n)")

    def change(body):
        if len(pattern.findall(body)) != 1:
            raise ValueError("AoCGame 的 ArmyDesk400 钩子位置与预期不同 " + signature)
        return pattern.sub(lambda m: m.group(1) + guard(call, label), body)
    return method(source, signature, change)


def ao_c_game(source):
    hooks = (
        ("touchDown(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {BOARD}down(IIII)Z"),
        ("touchDragged(III)Z", f"invoke-static {{p1, p2, p3}}, {BOARD}move(III)Z"),
        ("touchUp(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {BOARD}up(IIII)Z"),
        ("touchCancelled(IIII)Z", f"invoke-static {{p3}}, {BOARD}cancel(I)Z"),
        ("scrolled(FF)Z", f"invoke-static {{p2}}, {BOARD}scrolled(F)Z"),
        ("keyDown(I)Z", f"invoke-static {{p1}}, {BOARD}keyDown(I)Z"),
        ("keyUp(I)Z", f"invoke-static/range {{p1 .. p1}}, {BOARD}keyUp(I)Z"),
        ("keyTyped(C)Z", f"invoke-static {{}}, {BOARD}modal()Z"),
        ("mouseMoved(II)Z", f"invoke-static {{}}, {BOARD}modal()Z"),
    )
    for signature, call in hooks:
        source = after_army_guard(source, signature, call, "boarddesk400")
    draw = f"    invoke-static {{v6}}, {ARMY}draw({BATCH})V\n"
    source = once(source, draw, draw + f"\n    invoke-static {{v6}}, {BOARD}draw({BATCH})V\n")
    cancel = f"    invoke-static {{}}, {ARMY}cancelInteraction()V\n"
    source = method(source, "pause()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {BOARD}cancelInteraction()V\n"))
    dispose = f"    invoke-static {{}}, {ARMY}dispose()V\n"
    source = method(source, "dispose()V", lambda body: once(body, dispose, dispose + f"\n    invoke-static {{}}, {BOARD}dispose()V\n"))
    # 地图平移：军队面板的 modal 判断之后，看板打开时同样跳到 :dip_pan400 清掉平移状态。
    pan = f"    invoke-static {{}}, {ARMY}modal()Z\n\n    move-result v0\n\n    if-nez v0, :dip_pan400\n"
    return once(source, pan, pan + f"\n    invoke-static {{}}, {BOARD}modal()Z\n\n    move-result v0\n\n    if-nez v0, :dip_pan400\n")


# ---------------------------------------------------------------- 取消手势与放行

def hud_input(source):
    cancel = f"    invoke-static {{}}, {ARMY}cancelInteraction()V\n"
    source = method(source, "cancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {BOARD}cancelInteraction()V\n"))
    anchor = "    :army_pass400\n"
    block = f"""    :army_pass400
    invoke-static {{}}, {BOARD}modal()Z

    move-result v0

    if-eqz v0, :board_pass400

    invoke-static {{p3}}, {P}HudInput399s;->cancelPointer399s6a(I)V

    const/4 v0, 0x0

    return v0

    :board_pass400
"""
    return method(source, "route(IIII)Z", lambda body: once(body, anchor, block))


def gesture(source):
    cancel = f"    invoke-static {{}}, {ARMY}cancelInteraction()V\n"
    return method(source, "systemCancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {BOARD}cancelInteraction()V\n"))


def trade_desk(source):
    anchor = f"    invoke-static {{}}, {ARMY}exclusive()V\n"
    return method(source, f"show({P}CampaignTrade$Desk;)Z", lambda body: once(
        body, anchor, anchor + f"\n    invoke-static {{}}, {BOARD}exclusive()V\n"))


# ---------------------------------------------------------------- 入口改道

def domestic(source):
    source = head(source, "open()V", f"invoke-static {{}}, {BOARD}openPolitics()Z", "board_pass400")
    return public_in_package(source, ("openChild",))


def build_tab(source):
    return head(source, "buildTab()V", f"invoke-static {{}}, {BOARD}openIndustry()Z", "board_pass400")


def naval(source):
    source = head(source, "open()V", f"invoke-static {{}}, {BOARD}openNavy()Z", "board_pass400")
    return public_in_package(source, ("fleet", "line"))


# ---------------------------------------------------------------- 字库

def font(root, sources):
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
    edit(root, "DomesticDesk", domestic)
    edit(root, "Top397w", build_tab)
    edit(root, "Naval338", naval)
    if sources:
        font(root, sources)
