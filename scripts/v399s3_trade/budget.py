"""给自动补货设置可保存的民工预算，手动合同继续优先结算。"""

from patch388 import P, method, once

MARKET = P + "CampaignTrade$Market;"
COUNTRY = P + "IndustryRules$Country;"
DESK = P + "CampaignTrade$Desk;"
BUDGET = P + "TradeBudget399s;->"


def apply(root):
    path = root / "IndustryRules$Country.smali"
    text = path.read_text(encoding="utf-8")
    field = ".field tradeNoAuto324:I"
    text = once(text, field, field + "\n\n.field autoImportBudgetPlusOne399s:I")
    def load(body):
        start = body.index('    const-string v1, "tradeNoAuto324"')
        anchor = f"    iput v4, p0, {COUNTRY}->tradeNoAuto324:I"
        end = body.index(anchor, start) + len(anchor)
        existing = body[start:end]
        return body[:end] + "\n\n" + existing.replace("tradeNoAuto324", "autoImportBudgetPlusOne399s") + body[end:]
    text = method(text, "readObject(Ljava/io/ObjectInputStream;)V", load)
    path.write_text(text, encoding="utf-8")

    path = root / "CampaignTrade$Market.smali"
    text = path.read_text(encoding="utf-8")
    text = once(text, ".method private auto(I)V", ".method autoBeforeBudget399s(I)V")
    text += f"""
.method private auto(I)V
    .registers 2

    invoke-static {{p0, p1}}, {BUDGET}buy({MARKET}I)V
    return-void
.end method
"""
    path.write_text(text, encoding="utf-8")

    path = root / "Trade339.smali"
    text = path.read_text(encoding="utf-8")
    def row(body):
        # 放在六种原料和四档法律之后，保留原菜单的点击顺序。
        line = '    const-string v0, "\\u8d38\\u6613"'
        return once(body, line, f"    invoke-static {{p0, v4, v5}}, {BUDGET}row({DESK}Ljava/util/List;Ljava/util/List;)V\n\n" + line)
    path.write_text(method(text, f"main({DESK})V", row), encoding="utf-8")
