"""把钢4式贸易整屏面板挂进主绘制、触控、返回键与顶栏入口。

面板的逻辑、布局和绘制都在 src/v399s3-trade/TradeDesk*400.java，这里只做 smali 注入：
- Trade339.main 改成打开面板，原主页菜单更名为 legacy400，作为降级入口；
- 顶栏“贸易”和生产面板的入口改调 TradeDesk400.enter，每次进入都回到面板；
- AoCGame 的 touchDown / touchDragged / touchUp / touchCancelled / scrolled / keyDown / keyUp
  在最前面交给面板，打开时全部吞掉，底层地图、顶栏、部门条都不再收到触控；
- 面板在 PartyHold.draw 之后绘制，盖住地图和所有底层按钮；
- CampaignTrade$Desk 增加 canIncrease400，给面板使用原有的“能否加批数”判断；
- 字库补入面板新增的汉字。
"""

import re

from patch388 import P, method, once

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


def guard(call, move_label, extra_return="return v0"):
    return (f"\n    {call}\n\n    move-result v0\n\n    if-eqz v0, :{move_label}\n\n"
            f"    {extra_return}\n\n    :{move_label}\n")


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
        ("touchDown(IIII)Z", f"invoke-static {{p1, p2, p3}}, {HOOK}down(III)Z"),
        ("touchDragged(III)Z", f"invoke-static {{p1, p2, p3}}, {HOOK}move(III)Z"),
        ("touchUp(IIII)Z", f"invoke-static {{p1, p2, p3}}, {HOOK}up(III)Z"),
        ("touchCancelled(IIII)Z", f"invoke-static {{p3}}, {HOOK}cancel(I)Z"),
        ("scrolled(FF)Z", f"invoke-static {{p2}}, {HOOK}scrolled(F)Z"),
        ("keyDown(I)Z", f"invoke-static {{p1}}, {HOOK}keyDown(I)Z"),
        # keyUp 有 18 个寄存器，p1 是 v17，不能用 35c 形式。
        ("keyUp(I)Z", f"invoke-static/range {{p1 .. p1}}, {HOOK}keyUp(I)Z"),
    ]
    for signature, call in hooks:
        text = after_registers(signature, guard(call, label))(text)
    draw = f"    invoke-static {{v6}}, {P}PartyHold;->draw({BATCH})V\n"
    text = once(text, draw, draw + f"\n    invoke-static {{v6}}, {HOOK}draw({BATCH})V\n")
    path.write_text(text, encoding="utf-8")


def trade339(path):
    text = path.read_text(encoding="utf-8")
    header = f".method static main({DESK})V"
    text = once(text, header, f".method static legacy400({DESK})V")
    text += f"""
.method static main({DESK})V
    .registers 1

    invoke-static {{p0}}, {HOOK}route({DESK})V

    return-void
.end method
"""
    path.write_text(text, encoding="utf-8")


def desk_class(path):
    text = path.read_text(encoding="utf-8")
    text += f"""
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


def font(path, sources):
    """面板新增的汉字补进字库字符串；TreeSet 去重，重复补入无害。"""
    used = set()
    for source in sources:
        # 只取字符串字面量，注释里的字不进字库。
        literals = re.findall(r'"(?:[^"\\\n]|\\.)*"', source.read_text(encoding="utf-8"))
        for c in "".join(literals):
            o = ord(c)
            if 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF:
                used.add(c)
    text = path.read_text(encoding="utf-8")
    found = list(re.finditer(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")', text))
    if len(found) != 1:
        raise ValueError("字库字符串与预期不同")
    m = found[0]
    old = set(re.sub(r"\\u([0-9a-fA-F]{4})", lambda x: chr(int(x.group(1), 16)), m.group(2)))
    extra = "".join(sorted(used - old))
    path.write_text(text[:m.end(2)] + escape(extra) + text[m.end(2):], encoding="utf-8")
    return extra


def apply(root, sources=None):
    entry(root / "Top397w.smali", "v2")
    entry(root / "CampaignTrade.smali", "v0")
    trade339(root / "Trade339.smali")
    desk_class(root / "CampaignTrade$Desk.smali")
    aocgame(root / "AoCGame.smali")
    if sources:
        font(root / "LanguageManager.smali", sources)
