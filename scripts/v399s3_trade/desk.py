"""把钢4式贸易整屏面板挂进主绘制、触控、返回键与顶栏入口。

面板的逻辑、布局和绘制都在 src/v399s3-trade/TradeDesk*400.java，这里只做 smali 注入：
- Trade339.main 打开新版面板，移除旧主页及其专用动作；
- 顶栏“贸易”和生产面板的入口改调 TradeDesk400.enter，每次进入都回到面板；
- AoCGame 的 touchDown / touchDragged / touchUp / touchCancelled / scrolled / keyDown / keyUp
  在最前面交给面板，打开时全部吞掉，底层地图、顶栏、部门条都不再收到触控；
- 面板在 PartyHold.draw 之后绘制，盖住地图和所有底层按钮；
- CampaignTrade$Desk 增加 canIncrease400，给面板使用原有的“能否加批数”判断；
- 字库补入面板新增的汉字。
"""

import re

from patch388 import P, method, once
from v399s3_trade.market import replace_body

DESK = P + "CampaignTrade$Desk;"
HOOK = P + "TradeDesk400;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
PACKAGE_FILES = ("TradeDesk400", "TradeDeskView400", "TradeDeskData400", "TradeDeskLayout400")
SRC_DIR = None


def entry(path, old_register):
    text = path.read_text(encoding="utf-8")
    old = f"    invoke-static {{{old_register}}}, {P}Trade339;->main({DESK})V"
    new = f"    invoke-static {{{old_register}}}, {HOOK}enter({DESK})V"
    path.write_text(once(text, old, new), encoding="utf-8")


def guard(call, move_label):
    return (f"\n    {call}\n\n    move-result v0\n\n    if-eqz v0, :{move_label}\n\n"
            f"    invoke-direct/range {{p0 .. p0}}, {P}AoCGame;->clearTradeMapMove400()V\n\n"
            f"    return v0\n\n    :{move_label}\n")


def after_registers(signature, hook):
    def change(body):
        first, rest = body.split("\n", 2)[0:2], body.split("\n", 2)[2]
        head = "\n".join(first)
        if not first[1].strip().startswith(".registers"):
            raise ValueError("缺少 .registers 行 " + signature)
        return head + "\n" + hook + rest
    return lambda text: method(text, signature, change)


def aocgame(path):
    text = path.read_text(encoding="utf-8")
    label = "tradedesk400"
    hooks = [
        ("touchDown(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {HOOK}down(IIII)Z"),
        ("touchDragged(III)Z", f"invoke-static {{p1, p2, p3}}, {HOOK}move(III)Z"),
        ("touchUp(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {HOOK}up(IIII)Z"),
        ("touchCancelled(IIII)Z", f"invoke-static {{p3}}, {HOOK}cancel(I)Z"),
        ("scrolled(FF)Z", f"invoke-static {{p2}}, {HOOK}scrolled(F)Z"),
        ("keyDown(I)Z", f"invoke-static {{p1}}, {HOOK}keyDown(I)Z"),
        # keyUp 有 18 个寄存器，p1 是 v17，不能用 35c 形式。
        ("keyUp(I)Z", f"invoke-static/range {{p1 .. p1}}, {HOOK}keyUp(I)Z"),
        ("keyTyped(C)Z", f"invoke-static {{}}, {HOOK}modal()Z"),
        ("mouseMoved(II)Z", f"invoke-static {{}}, {HOOK}modal()Z"),
    ]
    for signature, call in hooks:
        text = after_registers(signature, guard(call, label))(text)
    draw = f"    invoke-static {{v6}}, {P}PartyHold;->draw({BATCH})V\n"
    text = once(text, draw, draw + f"\n    invoke-static {{v6}}, {HOOK}draw({BATCH})V\n")
    cancel = f"    invoke-static {{}}, {HOOK}cancelInteraction()V\n"
    text = after_registers("resize(II)V", "\n" + cancel)(text)
    text = after_registers("pause()V", "\n" + cancel
                           + f"\n    invoke-direct {{p0}}, {P}AoCGame;->clearTradeMapMove400()V\n")(text)
    text = after_registers("dispose()V", f"\n    invoke-static {{}}, {HOOK}dispose()V\n")(text)
    pan = f"    invoke-direct/range {{p0 .. p0}}, {P}AoCGame;->updateMoveMap()V"
    text = once(text, pan, f"""    invoke-static {{}}, {HOOK}modal()Z

    move-result v0

    if-eqz v0, :trade_map_move

    invoke-direct/range {{p0 .. p0}}, {P}AoCGame;->clearTradeMapMove400()V

    goto :trade_map_move_done

    :trade_map_move
{pan}

    :trade_map_move_done""")
    text += """
.method private clearTradeMapMove400()V
    .registers 2

    const/4 v0, 0x0
"""
    for direction in ("LEFT", "RIGHT", "TOP", "BOT"):
        text += f"\n    iput-boolean v0, p0, {P}AoCGame;->MAP_MOVE_{direction}:Z\n"
    text += "\n    return-void\n.end method\n"
    path.write_text(text, encoding="utf-8")


def cancel_and_scale(root):
    gesture = root / "Gesture379a.smali"
    text = gesture.read_text(encoding="utf-8")
    text = after_registers("systemCancel()V", f"\n    invoke-static {{}}, {HOOK}cancelInteraction()V\n")(text)
    gesture.write_text(text, encoding="utf-8")

    surface = root / "MenuSurface.smali"
    text = surface.read_text(encoding="utf-8")
    owner = P + "MenuSurface;"
    text += f"""
.method static tradeScale400()F
    .registers 4

    sget-object v0, {owner}->current:{owner}

    if-eqz v0, :default

    iget v1, v0, {owner}->width:I

    iget v2, v0, {owner}->height:I

    if-lez v1, :default

    if-lez v2, :default

    int-to-float v1, v1

    int-to-float v2, v2

    iget v3, v0, {owner}->logicalWidth:I

    int-to-float v3, v3

    div-float/2addr v3, v1

    iget v0, v0, {owner}->logicalHeight:I

    int-to-float v0, v0

    div-float/2addr v0, v2

    invoke-static {{v3, v0}}, Ljava/lang/Math;->max(FF)F

    move-result v0

    return v0

    :default
    const/high16 v0, 0x3f800000

    return v0
.end method
"""
    surface.write_text(text, encoding="utf-8")


def trade339(path):
    text = path.read_text(encoding="utf-8")
    text = replace_body(text, f"main({DESK})V", f"""    .registers 1

    invoke-static {{p0}}, {HOOK}enter({DESK})V

    return-void""")
    path.write_text(text, encoding="utf-8")
    for callback in ("2", "3", "4", "5", "5$1", "6", "7"):
        (path.parent / f"Trade339${callback}.smali").unlink()


def desk_class(path):
    text = path.read_text(encoding="utf-8")
    menu = f"    invoke-static {{v1, v0, v2, v3}}, {P}OrderMenu;->show("
    text = method(text, "overview()V", lambda body: once(body, "    const/4 v3, 0x0\n\n" + menu,
                   f"    invoke-static {{p0}}, {HOOK}advancedBack({DESK})Ljava/lang/Runnable;\n\n"
                   "    move-result-object v3\n\n" + menu))
    text = once(text, ".method refresh()Z\n    .registers 6", ".method refresh400(Z)Z\n    .registers 7")
    warning = '    const-string v0, "\\u56fd\\u5bb6\\u6570\\u636e\\u5f85\\u6838\\u5bf9'
    def silent_refresh(body):
        return once(body, warning, "    if-nez p1, :show_trade_data_warning\n\n    return v1\n\n"
                    "    :show_trade_data_warning\n" + warning)
    text = method(text, "refresh400(Z)Z", silent_refresh)
    text += f"""
.method refresh()Z
    .registers 2

    const/4 v0, 0x1

    invoke-virtual {{p0, v0}}, {DESK}->refresh400(Z)Z

    move-result v0

    return v0
.end method

.method canIncrease400(Ljava/lang/String;I)Z
    .registers 4

    invoke-direct {{p0, p1, p2}}, {DESK}->canIncrease(Ljava/lang/String;I)Z

    move-result v0

    return v0
.end method
"""
    path.write_text(text, encoding="utf-8")


def escape(chars):
    return "".join(c if ord(c) < 128 else "\\u%04x" % ord(c) for c in chars)


def cjk(c):
    o = ord(c)
    return 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF


# 面板直接显示的外部类文字：贸易法名（Law341.TRADE）、资源名（CampaignTrade.NAMES）、外交禁运相关（Dip345）。
EXTERNAL = ("Law341.smali", "CampaignTrade.smali", "Dip345.smali")


def smali_chars(path):
    """取一个 smali 类里全部 const-string 的东亚字符；\\uXXXX 转义先还原。"""
    text = path.read_text(encoding="utf-8")
    used = set()
    for m in re.finditer(r'const-string(?:/jumbo)? \w+, "((?:[^"\\\n]|\\.)*)"', text):
        raw = re.sub(r"\\u([0-9a-fA-F]{4})", lambda x: chr(int(x.group(1), 16)), m.group(1))
        used.update(c for c in raw if cjk(c))
    return used


def font(path, sources, root=None):
    """面板新增的汉字补进字库字符串；TreeSet 去重，重复补入无害。

    sources 是 src/v399s3-trade 下的全部 .java（只取字符串字面量，注释里的字不进字库）；
    root 给出时，再从 EXTERNAL 里的 smali 常量字符串补字，面板显示的其他类文字也不会缺字。
    """
    used = set()
    for source in sources:
        literals = re.findall(r'"(?:[^"\\\n]|\\.)*"', source.read_text(encoding="utf-8"))
        used.update(c for c in "".join(literals) if cjk(c))
    if root is not None:
        for name in EXTERNAL:
            external = root / name
            if not external.exists():
                raise ValueError("缺少外部类 smali：" + name)
            used |= smali_chars(external)
    text = path.read_text(encoding="utf-8")
    found = list(re.finditer(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")', text))
    if len(found) != 1:
        raise ValueError("字库字符串与预期不同")
    m = found[0]
    old = set(re.sub(r"\\u([0-9a-fA-F]{4})", lambda x: chr(int(x.group(1), 16)), m.group(2)))
    extra = "".join(sorted(used - old))
    path.write_text(text[:m.end(2)] + escape(extra) + text[m.end(2):], encoding="utf-8")
    # 复核：写回后字库必须覆盖全部用到的字符，否则构建失败。
    again = list(re.finditer(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',
                             path.read_text(encoding="utf-8")))
    have = set(re.sub(r"\\u([0-9a-fA-F]{4})", lambda x: chr(int(x.group(1), 16)), again[0].group(2)))
    missing = used - have
    if missing:
        raise ValueError("字库仍缺字：" + "".join(sorted(missing)))
    return extra


def apply(root, sources=None):
    entry(root / "Top397w.smali", "v2")
    entry(root / "CampaignTrade.smali", "v0")
    trade339(root / "Trade339.smali")
    desk_class(root / "CampaignTrade$Desk.smali")
    aocgame(root / "AoCGame.smali")
    cancel_and_scale(root)
    if sources:
        font(root / "LanguageManager.smali", sources, root)
