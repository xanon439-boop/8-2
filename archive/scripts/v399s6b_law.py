"""v399s6b 第三批：钢4式“法律与政党”整屏面板（只改界面与交互，不改规则数值，不新增存档字段）。

面板的规则、数据、布局、绘制和触控都在 src/v399s6b-law/（Law400、LawData400、LawLayout400、LawView400、LawDesk400），
这里只做 smali 注入，所有钩子都放在 v399s6b_dip.apply 之后，锚定在外交面板生成的标签上：
- AoCGame 的 touchDown / touchDragged / touchUp / touchCancelled / scrolled / keyDown / keyUp / keyTyped / mouseMoved
  紧跟在外交面板的钩子之后再交给本面板（三个面板互斥，打开时全部吞掉），在 DipDesk400.draw 之后绘制，
  pause / dispose / 地图平移同样追加一行；HudInput399s.route 对本面板像 DipDesk400.modal() 一样放行，
  HudInput399s.cancel、Gesture379a.systemCancel 各追加一行取消手势；TradeDesk400.show 紧接外交面板之后先关本面板；
  DipDesk400.show（源码）先关本面板；
- 入口：PartyDecisions.open() / openParty(String) 与 Law341.occMenu(int, Runnable) 方法头先尝试打开面板，
  放不下、没有政党数据或打开失败时落回原来的菜单；政党菜单（Decide358）的入口标题和分隔条都改名“法律与政党”；
- PartyDecisions 的 blocked / price / unavailable / apply / cooldown / current / snapshot / targetShare / matches / choose
  改为包内可见（必须在生成桩之前），旧确认回调 lambda$6 的执行段改调 Law400.partyLegacy，玩家只有一套规则；
  电脑的 PartyDecisions.ai / aiRepeal / readyCount 与 Law341.ai 的方法体不变；
- 字库补入面板新增的汉字。
"""

import re

from patch388 import P, method, once, public_in_package
from v399s3_trade import desk

LAW = P + "LawDesk400;->"
DIP = P + "DipDesk400;->"
GAME = P + "AoCGame;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
LAW400 = P + "Law400;->"
PD = P + "PartyDecisions;"
STATE = P + "PartyPolitics$State;"
ACTION = P + "PartyDecisions$Action;"
PREVIEW = P + "PartyDecisions$Preview;"

SOURCES = (
    "src/v399s6b-law/Law400.java",
    "src/v399s6b-law/LawData400.java",
    "src/v399s6b-law/LawLayout400.java",
    "src/v399s6b-law/LawView400.java",
    "src/v399s6b-law/LawDesk400.java",
)

# 面板里直接显示的外部文字：法名、政党决议名与预览、路线、换届、稳定度、贸易面板的出口文字。
# 与 tests/v399s6b/law/check_dex.py 的 EXTERNAL 逐项一致（那边没有 .smali 后缀），构建和静态核对扫描同一批类。
EXTERNAL = ("Law341.smali", "TradeLaw399s.smali", "TradeMarket399s.smali", "PartyDecisions.smali",
            "PartyDecisions$Action.smali", "PartyDecisions$Preview.smali", "PartyRoutes.smali",
            "PartyRoutes$Route.smali", "PartyGovernment.smali", "PartyPolitics.smali", "PartyElections.smali",
            "Dip345.smali", "Equipment.smali")

PARTY_PUBLIC = ("blocked", "price", "unavailable", "apply", "cooldown", "current", "snapshot", "targetShare",
                "matches", "choose")


def edit(root, name, transform):
    path = root / f"{name}.smali"
    path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")


# ---------------------------------------------------------------- AoCGame

def guard(call, label):
    return (f"\n    {call}\n\n    move-result v0\n\n    if-eqz v0, :{label}\n\n"
            f"    invoke-direct/range {{p0 .. p0}}, {GAME}->clearTradeMapMove400()V\n\n"
            f"    return v0\n\n    :{label}\n")


def after_dip_guard(source, signature, call, label):
    """在该方法里外交面板钩子的“返回真则收手”块（以 :dipdesk400 结尾）之后，追加本面板的同样一块。"""
    pattern = re.compile(
        r"(    invoke-static(?:/range)? \{[^\n]*\}, " + re.escape(DIP) + r"[^\n]*\n\n    move-result v0\n\n"
        r"    if-eqz v0, :dipdesk400\n\n    invoke-direct/range \{p0 \.\. p0\}, " + re.escape(GAME)
        + r"->clearTradeMapMove400\(\)V\n\n    return v0\n\n    :dipdesk400\n)")

    def change(body):
        if len(pattern.findall(body)) != 1:
            raise ValueError("AoCGame 的 DipDesk400 钩子位置与预期不同 " + signature)
        return pattern.sub(lambda m: m.group(1) + guard(call, label), body)
    return method(source, signature, change)


def ao_c_game(source):
    hooks = (
        ("touchDown(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {LAW}down(IIII)Z"),
        ("touchDragged(III)Z", f"invoke-static {{p1, p2, p3}}, {LAW}move(III)Z"),
        ("touchUp(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {LAW}up(IIII)Z"),
        ("touchCancelled(IIII)Z", f"invoke-static {{p3}}, {LAW}cancel(I)Z"),
        ("scrolled(FF)Z", f"invoke-static {{p2}}, {LAW}scrolled(F)Z"),
        ("keyDown(I)Z", f"invoke-static {{p1}}, {LAW}keyDown(I)Z"),
        ("keyUp(I)Z", f"invoke-static/range {{p1 .. p1}}, {LAW}keyUp(I)Z"),
        ("keyTyped(C)Z", f"invoke-static {{}}, {LAW}modal()Z"),
        ("mouseMoved(II)Z", f"invoke-static {{}}, {LAW}modal()Z"),
    )
    for signature, call in hooks:
        source = after_dip_guard(source, signature, call, "lawdesk400")
    draw = f"    invoke-static {{v6}}, {DIP}draw({BATCH})V\n"
    source = once(source, draw, draw + f"\n    invoke-static {{v6}}, {LAW}draw({BATCH})V\n")
    cancel = f"    invoke-static {{}}, {DIP}cancelInteraction()V\n"
    source = method(source, "pause()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {LAW}cancelInteraction()V\n"))
    dispose = f"    invoke-static {{}}, {DIP}dispose()V\n"
    source = method(source, "dispose()V", lambda body: once(body, dispose, dispose + f"\n    invoke-static {{}}, {LAW}dispose()V\n"))
    # 地图平移：外交面板的 :dip_pan400 跳转之后，本面板打开时同样清掉平移状态。
    pan = (f"    invoke-static {{}}, {DIP}modal()Z\n\n    move-result v0\n\n    if-nez v0, :dip_pan400\n")
    return once(source, pan, pan + f"\n    invoke-static {{}}, {LAW}modal()Z\n\n    move-result v0\n\n    if-nez v0, :dip_pan400\n")


# ---------------------------------------------------------------- 取消手势与放行

def hud_input(source):
    cancel = f"    invoke-static {{}}, {DIP}cancelInteraction()V\n"
    source = method(source, "cancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {LAW}cancelInteraction()V\n"))
    anchor = "    :dip_pass400\n"
    block = f"""    :dip_pass400
    invoke-static {{}}, {LAW}modal()Z

    move-result v0

    if-eqz v0, :law_pass400

    invoke-static {{p3}}, {P}HudInput399s;->cancelPointer399s6a(I)V

    const/4 v0, 0x0

    return v0

    :law_pass400
"""
    return method(source, "route(IIII)Z", lambda body: once(body, anchor, block))


def gesture(source):
    cancel = f"    invoke-static {{}}, {DIP}cancelInteraction()V\n"
    return method(source, "systemCancel()V", lambda body: once(body, cancel, cancel + f"\n    invoke-static {{}}, {LAW}cancelInteraction()V\n"))


def trade_desk(source):
    anchor = f"    invoke-static {{}}, {DIP}exclusive()V\n"
    return method(source, f"show({P}CampaignTrade$Desk;)Z", lambda body: once(
        body, anchor, anchor + f"\n    invoke-static {{}}, {LAW}exclusive()V\n"))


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


def party_decisions(source):
    source = public_in_package(source, PARTY_PUBLIC)
    source = head(source, "open()V", f"invoke-static {{}}, {LAW}openParties()Z", "law_pass400")
    source = head(source, "openParty(Ljava/lang/String;)V",
                  f"invoke-static {{p0}}, {LAW}openParty(Ljava/lang/String;)Z", "law_pass400")
    signature = (f"lambda$6({PREVIEW}{P}Game;II{STATE}Ljava/lang/String;I{STATE}{ACTION}I)V")
    text = f""".method static synthetic lambda$6({PREVIEW}{P}Game;II{STATE}Ljava/lang/String;I{STATE}{ACTION}I)V
    .registers 19

    if-nez p9, :law_done

    iget-object v0, p0, {PREVIEW}->reason:Ljava/lang/String;

    if-eqz v0, :law_go

    return-void

    :law_go
    invoke-static {{p1, p2, p3, p4}}, {PD}->current({P}Game;II{STATE})Z

    move-result v0

    if-nez v0, :law_current

    const-string v0, "{desk.escape("确认已跨回合或国家切换")}"

    invoke-static {{v0}}, {P}FieldTouch;->note(Ljava/lang/String;)V

    return-void

    :law_current
    move-object v0, p0

    move-object v1, p1

    move v2, p2

    move v3, p3

    move-object v4, p4

    move-object v5, p5

    move v6, p6

    move-object/from16 v7, p7

    move-object/from16 v8, p8

    invoke-static/range {{v0 .. v8}}, {LAW400}partyLegacy({PREVIEW}{P}Game;II{STATE}Ljava/lang/String;I{STATE}{ACTION})Z

    move-result v0

    if-nez v0, :law_open

    const-string v0, "{desk.escape("政党支持率、资格或点数已变化 · 请重新查看预览")}"

    invoke-static {{v0}}, {P}FieldTouch;->note(Ljava/lang/String;)V

    :law_open
    invoke-static {{}}, {PD}->open()V

    :law_done
    return-void
.end method"""
    return method(source, signature, lambda body: text)


def law341(source):
    return head(source, "occMenu(ILjava/lang/Runnable;)V",
                f"invoke-static {{p0, p1}}, {LAW}openOcc(ILjava/lang/Runnable;)Z", "law_pass400")


def decide(source):
    """政党菜单入口的两处文案：标题“政党决议 · ”和分隔条“—— 政党决议 ——”，都与“法律与政党”保持一致，其余不动。"""
    old = '"' + desk.escape("政党决议 · ") + '"'
    source = once(source, old, '"' + desk.escape("法律与政党 · ") + '"')
    old = '"' + desk.escape("—— 政党决议 ——") + '"'
    return once(source, old, '"' + desk.escape("—— 法律与政党 ——") + '"')


# ---------------------------------------------------------------- 字库

def font(root, sources):
    """面板新增的汉字补进字库；外部类文字（法名、决议名、预览等）一并核对。"""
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
    edit(root, "PartyDecisions", party_decisions)
    edit(root, "Law341", law341)
    edit(root, "Decide358", decide)
    if sources:
        font(root, sources)
