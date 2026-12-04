"""v399s6b 第二批：钢4式外交整屏面板（只改界面与交互，不改外交规则数值，不新增存档字段）。

面板的规则、数据、布局、绘制和触控都在 src/v399s6b-dip/（Dip400、DipData400、DipLayout400、DipView400、DipDesk400），
这里只做 smali 注入，对共享钩子只做最小追加：
- AoCGame 的 touchDown / touchDragged / touchUp / touchCancelled / scrolled / keyDown / keyUp / keyTyped / mouseMoved
  紧跟在 TradeDesk400 的钩子之后再交给外交面板（两个面板互斥，打开时全部吞掉），在 TradeDesk400.draw 之后绘制，
  pause / dispose / 地图平移同样追加一行；HudInput399s.route 对外交面板像 TradeDesk400.modal() 一样放行，
  HudInput399s.cancel、Gesture379a.systemCancel 各追加一行取消手势；TradeDesk400.show 先关外交面板；
- 入口：DiplomaticIntel 的“外交关系总览 ›”改为“外交面板 ›”并打开面板；国家页左栏的整列新行动换成一行“外交行动 ›”
  （放不下时回落到原来的整列）；外交部门国家列表选国家后直接打开面板；
- Dip345 里武官 / 禁运 / 政党的匿名回调改调 Dip400 的同一套方法，玩家只有一套规则；
- 字库补入面板新增的汉字。
"""

import re

from patch388 import P, method, once, public_in_package
from v399s3_trade import desk

DESK = P + "DipDesk400;->"
TRADE = P + "TradeDesk400;->"
GAME = P + "AoCGame;"
DIP = P + "Dip400;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"

SOURCES = (
    "src/v399s6b-dip/Dip400.java",
    "src/v399s6b-dip/DipData400.java",
    "src/v399s6b-dip/DipLayout400.java",
    "src/v399s6b-dip/DipView400.java",
    "src/v399s6b-dip/DipDesk400.java",
)

# 面板里直接显示的外部文字：装备类名、政党名、外交行动名。
EXTERNAL = ("Law341.smali", "CampaignTrade.smali", "Dip345.smali", "Equipment.smali")


def edit(root, name, transform):
    path = root / f"{name}.smali"
    path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")


# ---------------------------------------------------------------- AoCGame

def guard(call, label):
    return (f"\n    {call}\n\n    move-result v0\n\n    if-eqz v0, :{label}\n\n"
            f"    invoke-direct/range {{p0 .. p0}}, {GAME}->clearTradeMapMove400()V\n\n"
            f"    return v0\n\n    :{label}\n")


def after_trade_guard(source, signature, call, label):
    """在该方法里 TradeDesk400 钩子的“返回真则收手”块之后，追加外交面板的同样一块。"""
    pattern = re.compile(
        r"(" + re.escape(TRADE) + r"[^\n]*\n\n    move-result v0\n\n"
        r"(?:    invoke-static \{p3\}, " + re.escape(P) + r"HudInput399s;->cancelPointer399s6a\(I\)V\n\n)?"
        r"    if-eqz v0, (:cond_\w+)\n\n    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME)
        + r"->clearTradeMapMove400\(\)V\n\n    return v0\n\n    \2\n)")

    def change(body):
        if len(pattern.findall(body)) != 1:
            raise ValueError("AoCGame 的 TradeDesk400 钩子位置与预期不同 " + signature)
        return pattern.sub(lambda m: m.group(1) + guard(call, label), body)
    return method(source, signature, change)


def ao_c_game(source):
    hooks = (
        ("touchDown(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {DESK}down(IIII)Z"),
        ("touchDragged(III)Z", f"invoke-static {{p1, p2, p3}}, {DESK}move(III)Z"),
        ("touchUp(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {DESK}up(IIII)Z"),
        ("touchCancelled(IIII)Z", f"invoke-static {{p3}}, {DESK}cancel(I)Z"),
        ("scrolled(FF)Z", f"invoke-static {{p2}}, {DESK}scrolled(F)Z"),
        ("keyDown(I)Z", f"invoke-static {{p1}}, {DESK}keyDown(I)Z"),
        ("keyUp(I)Z", f"invoke-static/range {{p1 .. p1}}, {DESK}keyUp(I)Z"),
        ("keyTyped(C)Z", f"invoke-static {{}}, {DESK}modal()Z"),
        ("mouseMoved(II)Z", f"invoke-static {{}}, {DESK}modal()Z"),
    )
    for signature, call in hooks:
        source = after_trade_guard(source, signature, call, "dipdesk400")
    draw = f"    invoke-static {{v6}}, {TRADE}draw({BATCH})V\n"
    source = once(source, draw, draw + f"\n    invoke-static {{v6}}, {DESK}draw({BATCH})V\n")
    cancel = f"    invoke-static {{}}, {TRADE}cancelInteraction()V\n"
    source = method(source, "pause()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {DESK}cancelInteraction()V\n"))
    dispose = f"    invoke-static {{}}, {TRADE}dispose()V\n"
    source = method(source, "dispose()V", lambda body: once(body, dispose, dispose + f"\n    invoke-static {{}}, {DESK}dispose()V\n"))
    # 地图平移：面板打开时同样清掉平移状态。
    pattern = re.compile(
        r"(    invoke-static \{\}, " + re.escape(TRADE) + r"modal\(\)Z\n\n    move-result v0\n\n    if-eqz v0, (:cond_\w+)\n\n"
        r"    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME) + r"->clearTradeMapMove400\(\)V\n\n    goto (:goto_\w+)\n\n    \2\n"
        r"    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME) + r"->updateMoveMap\(\)V)")
    if len(pattern.findall(source)) != 1:
        raise ValueError("AoCGame 的地图平移 modal 位置与预期不同")
    return pattern.sub(lambda m: (
        f"    invoke-static {{}}, {DESK}modal()Z\n\n    move-result v0\n\n    if-nez v0, :dip_pan400\n\n"
        + m.group(1).replace(f"    invoke-direct/range {{p0 .. p0}}, {GAME}->clearTradeMapMove400()V",
                             f"    :dip_pan400\n    invoke-direct/range {{p0 .. p0}}, {GAME}->clearTradeMapMove400()V", 1)), source)


# ---------------------------------------------------------------- 取消手势与放行

def hud_input(source):
    cancel = f"    invoke-static {{}}, {TRADE}cancelInteraction()V\n"
    source = method(source, "cancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {DESK}cancelInteraction()V\n"))
    pattern = re.compile(
        r"(" + re.escape(TRADE) + r"modal\(\)Z\n\n    move-result v0\n\n    if-eqz v0, (:cond_\w+)\n\n"
        r"    invoke-static \{p3\}, " + re.escape(P) + r"HudInput399s;->cancelPointer399s6a\(I\)V\n\n"
        r"    const/4 v0, 0x0\n\n    return v0\n\n(?:    \.line \d+\n)?    \2\n)")

    def change(body):
        if len(pattern.findall(body)) != 1:
            raise ValueError("HudInput399s.route 的面板放行位置与预期不同")
        return pattern.sub(lambda m: m.group(1) + f"""    invoke-static {{}}, {DESK}modal()Z

    move-result v0

    if-eqz v0, :dip_pass400

    invoke-static {{p3}}, {P}HudInput399s;->cancelPointer399s6a(I)V

    const/4 v0, 0x0

    return v0

    :dip_pass400
""", body)
    return method(source, "route(IIII)Z", change)


def gesture(source):
    cancel = f"    invoke-static {{}}, {TRADE}cancelInteraction()V\n"
    return method(source, "systemCancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {DESK}cancelInteraction()V\n"))


def trade_desk(source):
    return method(source, f"show({P}CampaignTrade$Desk;)Z", lambda body: once(
        body, "    .registers 5\n", f"    .registers 5\n\n    invoke-static {{}}, {DESK}exclusive()V\n"))


# ---------------------------------------------------------------- 入口

def intel(source):
    old = f"    invoke-static {{p0}}, {P}Dip345;->overview({P}SliderMenu;)V\n"
    source = once(source, old, f"    invoke-static {{p0}}, {DESK}openFor({P}SliderMenu;)V\n")
    label = "外交关系总览 ›"
    new = "外交面板 ›"
    return once(source, '"' + desk.escape(label) + '"', '"' + desk.escape(new) + '"')


def civ_actions(source):
    old = f"    invoke-static {{v13}}, {P}Dip345;->extend(Ljava/util/List;)V\n"
    return once(source, old, f"    invoke-static {{v13}}, {DESK}extend(Ljava/util/List;)V\n")


def country_pick(source):
    anchor = (f"    invoke-virtual {{p1, v0}}, {P}MenuManager;->setVisible_InGame_CivInfo(Z)V\n")
    return once(source, anchor, anchor + f"\n    invoke-static {{}}, {DESK}openActive()V\n")


# ---------------------------------------------------------------- Dip345 的旧回调改调 Dip400

def dip_run(callee, regs="v0, v1"):
    """Runnable.run()：把外层捕获的 me / t 交给 Dip400 的同名旧行入口。"""
    def build(index):
        owner = f"{P}Dip345${index};"
        return f""".method public run()V
    .registers 3

    iget v0, p0, {owner}->val$me:I

    iget v1, p0, {owner}->val$t:I

    invoke-static {{{regs}}}, {DIP}{callee}(II)V

    return-void
.end method"""
    return build


def replace_method(source, signature, text):
    return method(source, signature, lambda body: text)


def dip_party_choice(source):
    owner = f"{P}Dip345$12;"
    ctx = f"{P}Dip345$Context;"
    state = f"{P}PartyPolitics$State;"
    return replace_method(source, "choose(I)V", f""".method public choose(I)V
    .registers 10

    iget-object v0, p0, {owner}->val$idx:Ljava/util/List;

    iget-object v1, p0, {owner}->val$context:{ctx}

    iget v2, p0, {owner}->val$me:I

    iget v3, p0, {owner}->val$t:I

    iget-object v4, p0, {owner}->val$st:{state}

    iget-object v5, p0, {owner}->val$parties:[Ljava/lang/String;

    move v6, p1

    invoke-static/range {{v0 .. v6}}, {DIP}partyLegacy(Ljava/util/List;{ctx}II{state}[Ljava/lang/String;I)V

    return-void
.end method""")


def dip345_callbacks(root):
    for index, callee in ((7, "recallLegacy"), (8, "attacheLegacy"), (9, "liftLegacy"), (10, "embargoLegacy")):
        edit(root, f"Dip345${index}", lambda text, i=index, c=callee: replace_method(text, "run()V", dip_run(c)(i)))
    edit(root, "Dip345$12", dip_party_choice)
    # Dip400 需要的两个私有方法改为包内可见（support 是政党支持的唯一写入，partyReady 是冷却读取）。
    edit(root, "Dip345", lambda text: public_in_package(text, ("support", "partyReady")))
    edit(root, "Top397w", lambda text: public_in_package(text, ("origins",)))


# ---------------------------------------------------------------- 字库

def font(root, sources):
    """面板新增的汉字补进字库；外部类文字（装备名等）一并核对。"""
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
    edit(root, "DiplomaticIntel", intel)
    edit(root, "Menu_InGame_CivInfo_Stats_Actions", civ_actions)
    edit(root, "Ui366$4", country_pick)
    dip345_callbacks(root)
    if sources:
        font(root, sources)
