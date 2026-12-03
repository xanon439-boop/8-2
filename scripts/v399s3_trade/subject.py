"""直属附庸的进口民工按买卖双方当期累计装运量收费。"""

from patch388 import P, method, once
from v399s3_trade.market import replace_body


MARKET = P + "CampaignTrade$Market;"
SHIPMENT = P + "CampaignTrade$Market$Shipment;"
ORDER = P + "CampaignTrade$Market$ManualOrder;"
ROUTE = P + "TradeRoutes$Route;"
RESULT = P + "CampaignTrade$Result;"
HELPER = P + "SubjectTrade399s;->"
INFLUENCE = P + "TradeInfluence399s;->"
QUOTE = f"quoteCargo(III{ROUTE}IIIILjava/util/Map;J){SHIPMENT}"


def receipt(source):
    field = ".field stockOilRemainder:D"
    source = once(source, field, field + """

.field subjectPacked399s:Ljava/util/Map;
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "Ljava/util/Map<",
            "Ljava/lang/String;",
            "Ljava/lang/Long;",
            ">;"
        }
    .end annotation
.end field""")
    read = "    invoke-virtual {p1}, Ljava/io/ObjectInputStream;->defaultReadObject()V\n"
    source = method(source, "readObject(Ljava/io/ObjectInputStream;)V", lambda body: once(
        body, read, read + f"\n    invoke-static {{p0}}, {HELPER}validateLedger({RESULT})V\n"))
    ret = "    return-object v0\n"
    return method(source, f"copyForExports(){RESULT}", lambda body: once(
        body, ret, f"    invoke-static {{p0, v0}}, {HELPER}copy({RESULT}{RESULT})V\n\n" + ret))


def gate(body, market, buyer, value, branch):
    old = f"""    iget-object {value}, {market}, {MARKET}->factories:[I

    aget {value}, {value}, {buyer}

    {branch}"""
    new = f"""    invoke-static {{{market}, {buyer}}}, {HELPER}canBuy({MARKET}I)Z

    move-result {value}

    {branch}"""
    return once(body, old, new)


def plan_work(body, market, shipment, plan, count):
    old = f"    invoke-direct {{{market}, {shipment}}}, {MARKET}->work({SHIPMENT})I"
    new = f"    invoke-static {{{market}, {plan}, {shipment}}}, {HELPER}planWork({MARKET}Ljava/lang/Iterable;{SHIPMENT})I"
    if body.count(old) != count:
        raise ValueError("找不到真实组合报价的预算检查")
    return body.replace(old, new)


def additional(body):
    body = once(body, "    .registers 30\n", "    .registers 32\n")
    body = once(body, "    move/from16 v20, v2\n", "    move/from16 v20, v2\n\n    const/16 v21, 0x0\n")
    early = "    if-lez v16, :cond_d8\n\n"
    if body.count(early) != 2:
        raise ValueError("找不到报价试算的两次预算检查")
    body = body.replace(early, "")
    start = body.index("    .line 1699\n")
    end = body.index("    move-object/from16 v0, p0\n", start)
    body = body[:start] + f"""    .line 1699
    move-object v0, v12

    move v1, v13

    move v2, v14

    move/from16 v3, v16

    move/from16 v4, v21

    invoke-static/range {{v0 .. v4}}, {HELPER}budgetUnits({MARKET}IIII)I

    move-result v22

    invoke-static/range {{v22 .. v22}}, {HELPER}lots(I)I

    move-result v5

""" + body[end:]
    carry = "    move-object/from16 p7, v8\n"
    body = once(body, carry, carry + """
    move/from16 v8, v22

    invoke-static {v7, v8}, Ljava/lang/Math;->min(II)I

    move-result v7
""")
    body = once(body, f"    invoke-direct {{v12, v0}}, {MARKET}->work({SHIPMENT})I",
                "    move/from16 v2, v21\n\n"
                f"    invoke-static {{v12, v0, v2}}, {HELPER}work({MARKET}{SHIPMENT}I)I")
    return once(body, "    sub-int v17, v17, v1\n", "    add-int v21, v21, v1\n\n    sub-int v17, v17, v1\n")


def quote(body):
    body = gate(body, "v12", "v1", "v5", "if-lez v5, :cond_71")
    start = body.index(f"    invoke-direct {{p0, v1, v2, v5}}, {MARKET}->labor(II{ROUTE})I")
    end = body.index("    move-result v0\n", start)
    return body[:start] + f"    invoke-static {{p0, v1, v2, v6, v0}}, {HELPER}budgetedLots({MARKET}IIII)I\n\n" + body[end:]


def fill(body):
    body = gate(body, "v12", "v13", "v0", "if-gtz v0, :cond_58")
    start = body.index(f"    invoke-direct {{v12, v13, v1, v4}}, {MARKET}->labor(II{ROUTE})I")
    end = body.index("    move-result v5\n", start)
    return body[:start] + f"""    iget v5, v10, {ORDER}->left:I

    invoke-static {{v12, v13, v1, v0, v5}}, {HELPER}budgetedLots({MARKET}IIII)I

""" + body[end:]


def offers(body):
    body = once(body, "    .registers 24\n", "    .registers 25\n")
    anchor = "    move-result-object v14\n"
    body = once(body, anchor, anchor + f"""
    const/4 v8, 0x0

    if-eqz v14, :subject_offer_budget

    move/from16 v8, p5

    invoke-static {{v10, v11, v12, v8}}, {HELPER}canAfford({MARKET}III)Z

    move-result v8

    :subject_offer_budget
    move/from16 v17, v8
""")
    # p5 仍以真实民工数传给追加报价，v17 只做资格判定。
    # 保留追加报价寄存器中的真实民工数。
    for old, new in (
        ("    if-lez p5, :cond_31\n", "    move/from16 v8, v17\n\n    if-eqz v8, :cond_31\n"),
        ("    if-lez p5, :cond_51\n", "    move/from16 v8, v17\n\n    if-eqz v8, :cond_51\n"),
        ("    if-gtz p5, :cond_8f\n", "    move/from16 v8, v17\n\n    if-nez v8, :cond_8f\n"),
    ):
        body = once(body, old, new)
    return body


def auto_buy(body):
    body = gate(body, "v8", "v9", "v1", "if-gtz v1, :cond_1f")
    body = plan_work(plan_work(body, "v8", "v4", "v14", 1), "v8", "v1", "v14", 1)
    body = once(body, "    if-lez v12, :cond_cc\n", """    invoke-interface {v14}, Ljava/util/List;->isEmpty()Z

    move-result v1

    if-nez v1, :cond_cc
""")
    return once(body, "    int-to-double v12, v12\n\n    div-double/2addr v15, v12\n", f"""    move v1, v12

    move-wide/from16 v12, v15

    invoke-static {{v12, v13, v1}}, {HELPER}score(DI)D

    move-result-wide v15
""")


def search_auto(body):
    body = plan_work(body, "v8", "v15", "v10", 2)
    body = once(body, "    if-nez v11, :cond_1c\n", """    invoke-interface {v10}, Ljava/util/List;->isEmpty()Z

    move-result v0

    if-eqz v0, :cond_1c
""")
    return once(body, "    int-to-double v2, v11\n\n    div-double/2addr v0, v2\n", f"""    invoke-static {{v0, v1, v11}}, {HELPER}score(DI)D

    move-result-wide v0
""")


def market(source):
    allocation = "allocateBeforeInfluence399s()V" if "allocateBeforeInfluence399s()V" in source else "allocate()V"
    source = method(source, allocation, lambda body: gate(
        gate(body, "p0", "v7", "v8", "if-lez v8, :cond_6c"), "p0", "v6", "v7", "if-gtz v7, :cond_8f"))
    auto = "autoBeforeBudget399s(I)V" if "autoBeforeBudget399s(I)V" in source else "auto(I)V"
    source = method(source, auto, auto_buy)
    source = method(source, "contracts(IZ)V", lambda body: gate(body, "v9", "v10", "v0", "if-gtz v0, :cond_54"))
    source = method(source, "fillStockpile(IZ)V", fill)
    source = method(source, f"quote0(IIIII){SHIPMENT}", quote)
    source = method(source, f"chooseContract(IIILjava/util/List;Ljava/util/List;II{P}CampaignTrade$Market$ContractPlan;)V",
                    lambda body: plan_work(body, "v9", "v1", "v11", 2))
    source = method(source, f"searchAuto(IILjava/util/List;Ljava/util/List;II{P}CampaignTrade$Market$AutoChoice;)V",
                    search_auto)
    source = method(source, f"additionalPurchase(III{ROUTE}{ROUTE}III)I", additional)
    source = method(source, f"purchaseOffer(IIIIII){P}CampaignTrade$Market$SellerOffer;", offers)
    source = method(source, QUOTE, lambda body: once(body, "    move-result p7\n",
                   f"    move-result p7\n\n    invoke-static {{p0, p1, p2, p7}}, {HELPER}limit({MARKET}III)I\n\n"
                   "    move-result p7\n"))
    source = replace_body(source, f"work({SHIPMENT})I", f"""    .registers 3

    invoke-static {{p0, p1}}, {HELPER}work({MARKET}{SHIPMENT})I

    move-result v0

    return v0""")
    return method(source, f"commit({SHIPMENT})V", lambda body: once(body, "    .line 1552\n",
                  f"    invoke-static {{p0, p1}}, {HELPER}record({MARKET}{SHIPMENT})V\n\n    .line 1552\n"))


def apply(root):
    for name, transform in (("CampaignTrade$Market", market), ("CampaignTrade$Result", receipt)):
        path = root / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
