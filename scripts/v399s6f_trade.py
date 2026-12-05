"""v399s6f 补丁：修复贸易“实到 0 · 待下次结算”长期不变与附庸 0 民工手动单被丢弃。

1. TradeDeskData400.limit 整段方法体转发给 TradeLimit400s6f.limit（不改方法头、不增字段）；
2. CampaignTrade$Market.chooseContract 移除递归终点 `if-nez v12` 提前返回，并把 `gain / v12` 改为调用
   `TradeScore400s6f.score(DI)D`，使附庸免费额度下的 0 民工手动单正常参与评分与成交；
3. 字库补入 TradeLimit400s6f 新增的汉字。

每个锚点必须恰好匹配 1 次，否则抛出 ValueError。
"""

import re

from patch388 import P, method
from v399s3_trade import desk
from v399s6c_army import edit

SOURCES = (
    "src/v399s6f-trade/TradeLimit400s6f.java",
    "src/v399s6f-trade/TradeScore400s6f.java",
)

LIMIT_SIG = (
    f"limit({P}CampaignTrade$Desk;{P}CampaignTrade$Market;"
    f"{P}TradeDeskData400$Seller;I[I)V"
)
CHOOSE_SIG = (
    f"chooseContract(IIILjava/util/List;Ljava/util/List;II"
    f"{P}CampaignTrade$Market$ContractPlan;)V"
)
SCORE_CALL = f"{P}TradeScore400s6f;->score(DI)D"
LIMIT_CALL = f"{P}TradeLimit400s6f;->{LIMIT_SIG}"


def trade_desk_data(source):
    def change(body):
        header = body.split("\n", 1)[0]
        return (
            f"{header}\n"
            f"    .registers 5\n\n"
            f"    invoke-static/range {{p0 .. p4}}, {LIMIT_CALL}\n\n"
            f"    return-void\n"
            f".end method"
        )
    return method(source, LIMIT_SIG, change)


def market_choose_contract(source):
    zero_pat = re.compile(
        r"(?:    \.line \d+\n)?    if-nez v12, (:\w+)\n\n    return-void\n\n((?:    \.line \d+\n)?    \1\n)"
    )
    div_pat = re.compile(
        r"(    sub-double/2addr v0, v2\n(?:\n    \.line \d+\n)?)\n"
        r"    int-to-double v2, v12\n(?:\n    \.line \d+\n)?\n"
        r"    div-double/2addr v0, v2\n"
    )

    def change(body):
        if len(zero_pat.findall(body)) != 1:
            raise ValueError("chooseContract 中找不到唯一的 if-nez v12 / return-void 递归终点")
        body = zero_pat.sub(r"\2", body, count=1)
        if len(div_pat.findall(body)) != 1:
            raise ValueError("chooseContract 中找不到唯一的 sub-double / int-to-double v2, v12 / div-double 评分段")
        return div_pat.sub(
            lambda m: (
                m.group(1)
                + f"\n    invoke-static {{v0, v1, v12}}, {SCORE_CALL}\n\n"
                + "    move-result-wide v0\n"
            ),
            body,
            count=1,
        )

    return method(source, CHOOSE_SIG, change)


def font(root, sources):
    saved = desk.EXTERNAL
    desk.EXTERNAL = ()
    try:
        return desk.font(root / "LanguageManager.smali", sources, root)
    finally:
        desk.EXTERNAL = saved


def apply(tree, sources=None):
    root = tree / "age/of/civilizations2/jakowski/lukasz"
    edit(root, "TradeDeskData400", trade_desk_data)
    edit(root, "CampaignTrade$Market", market_choose_contract)
    if sources:
        font(root, sources)
