"""复用原有触控行和订单回调，显示同一张资源账中的预留、发货和国产留用。"""

import json

from patch388 import P, method, once

DESK = P + "CampaignTrade$Desk;"
RESULT = P + "CampaignTrade$Result;"
TRADE = P + "CampaignTrade;"
PANELS = P + "TradePanels399s;->"
BUILDER = "Ljava/lang/StringBuilder;"


def word(value):
    return json.dumps(value, ensure_ascii=True)


def home(body):
    body = once(body, f"invoke-static {{v2}}, {TRADE}->current323(I){RESULT}",
                f"invoke-static {{p0}}, {PANELS}ledger({DESK}){RESULT}")
    start = body.index("    const-string v8, " + word("\n产 "))
    end = body.index("    :cond_93\n", start)
    body = body[:start] + (
        f"    invoke-static {{v7, p0, v2, v6}}, {PANELS}account({BUILDER}{DESK}{RESULT}I)V\n\n"
    ) + body[end:]
    return once(body, word(" · 出口上限 "), word(" · 法定出口 "))


def resource(body):
    body = once(body, word("每批每回合占用 1 座民工，最多发运 8 单位。供货不足或航线受损会减少到货。优先履行手动订单，自动购买补足剩余缺口。"),
                word("1 座民工通常可买 8 单位，向同一直属附庸可买 40 单位。每批最多装 8 单位，海损会减少到货。手动订单优先。"))
    body = once(body, f"invoke-static {{v4}}, {TRADE}->current323(I){RESULT}",
                f"invoke-static {{p0}}, {PANELS}ledger({DESK}){RESULT}")
    start = body.index("    const-string v6, " + word(" · 产 "))
    end = body.index(f"    invoke-virtual {{v7}}, {BUILDER}->toString()", start)
    body = body[:start] + (
        f"    invoke-static {{v7, p0, v4, p1}}, {PANELS}account({BUILDER}{DESK}{RESULT}I)V\n\n"
    ) + body[end:]
    end = body.index("    :cond_174\n")
    anchor = f"    invoke-virtual {{v8}}, {BUILDER}->toString()"
    start = body.rindex(anchor, 0, end)
    body = body[:start] + (
        f"    const/4 v9, 0x0\n    aget v9, v7, v9\n"
        f"    invoke-static {{v8, p0, v9, p1}}, {PANELS}seller({BUILDER}{DESK}II)V\n\n"
    ) + body[start:]
    return once(body, word(" · 可卖 "), word(" · 预计可卖 "))


def land_price(body):
    start = body.index("    .line 1659\n")
    end = body.index("    .line 1660\n", start)
    return body[:start] + (
        f"    invoke-static {{p1, p2}}, {PANELS}landPrice(II)Ljava/lang/String;\n"
        "    move-result-object v0\n\n"
    ) + body[end:]


def legacy_detail(body):
    body = once(body, word("自动贸易已关 · 点下面的国家加减批数（1 批 = 8 单位，占 1 座民工）"),
                word("自动贸易已关 · 点国家调整批数，每批最多装 8 单位。直属附庸每 40 单位占 1 座民工。"))
    return once(body, word(" · 卖家（每国最多出口产量的一半）"), word(" · 卖家（可售量取决于各国贸易法）"))


def by_country(body):
    anchor = "    :goto_5b\n"
    start = body.index(f"    invoke-virtual {{v3}}, {BUILDER}->toString()", body.index(anchor))
    return body[:start] + (
        f"    iget-object v4, p0, {P}Trade339$19;->val$d:{DESK}\n"
        f"    iget v5, p0, {P}Trade339$19;->val$s:I\n"
        f"    invoke-static {{v3, v4, v5, v2}}, {PANELS}seller({BUILDER}{DESK}II)V\n\n"
    ) + body[start:]


def apply(root):
    path = root / "Trade339.smali"
    text = method(path.read_text(encoding="utf-8"), f"main({DESK})V", home)
    text = method(text, f"resource({DESK}I)V", resource)
    text = method(text, f"market({DESK}){P}CampaignTrade$Market;", lambda b: once(
        b, "->civ:I", "->turn:I"))
    path.write_text(text, encoding="utf-8")
    path = root / "Trade339$19.smali"
    path.write_text(method(path.read_text(encoding="utf-8"), "run()V", by_country), encoding="utf-8")
    path = root / "CampaignTrade$Market.smali"
    route = P + "TradeRoutes$Route;"
    path.write_text(method(path.read_text(encoding="utf-8"), f"offerStatus(III{route}{route})Ljava/lang/String;", land_price),
                    encoding="utf-8")
    path = root / "Trade323.smali"
    path.write_text(method(path.read_text(encoding="utf-8"), f"detail({DESK}I)V", legacy_detail), encoding="utf-8")
