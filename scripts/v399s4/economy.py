"""把贸易结算、同期期初库存和征购记录接入正式发布版 DEX。"""

from patch388 import P, method, once

SOURCES = [
    "src/v399s3-trade/TradeDesk400.java",
    "src/v399s3-trade/TradeDeskData400.java",
    "src/v399s3-trade/TradeDeskLayout400.java",
    "src/v399s3-trade/TradeDeskView400.java",
    "src/v399s3-trade/TradeLaw399s.java",
    "src/v399s3-trade/TradeMarket399s.java",
    "src/v399s3-trade/TradePanels399s.java",
    "src/v399s4/economy/EmergencyFuelLedger399s.java",
]

MARKET = P + "CampaignTrade$Market;"
RESULT = P + "CampaignTrade$Result;"
COUNTRY = P + "IndustryRules$Country;"
CIV = P + "Civilization;"
INFLUENCE = P + "TradeInfluence399s;"
SUBJECT = P + "SubjectTrade399s;"
PANELS = P + "TradePanels399s;"
PERIOD = P + "Fuel391$Period;"
LEDGER = P + "EmergencyFuelLedger399s;"


def market(source):
    def schedule(body):
        # 两轮手单成交、两轮手动目标、自动补货，各阶段共用同一份市场账。
        before = f"    invoke-direct {{p0, v6, v7}}, {MARKET}->contracts(IZ)V"
        current = body.index(before)
        end = body.index("    .line 1056\n    :cond_c3", current)
        body = body[:current] + before + "\n\n" + body[end:]
        can_buy = f"    invoke-static {{p0, v6}}, {SUBJECT}->canBuy({MARKET}I)Z"
        body = once(body, can_buy, f"""    if-nez v4, :order_recorded399s4

    invoke-static {{p0, v6}}, {PANELS}->recordOrders({MARKET}I)V

    :order_recorded399s4
""" + can_buy)
        body = once(body, "if-nez v7, :cond_be", "if-nez v7, :cond_c3")
        finish = f"    invoke-static {{p0}}, {INFLUENCE}->nativeFinalization({MARKET})Z"
        return once(body, finish, f"""    invoke-direct {{p0, v0, v2, v9}}, {MARKET}->autoRemainder399s4(III)V

""" + finish)

    source = method(source, "allocateBeforeInfluence399s()V", schedule)
    return source + f"""
.method private autoRemainder399s4(III)V
    .registers 9

    const/4 v0, 0x0
    const/4 v1, 0x1

    :next_buyer
    if-ge v0, p3, :done

    add-int/lit8 v2, p2, -0x1
    add-int/2addr v2, v0
    rem-int/2addr v2, p1
    add-int/2addr v2, v1

    invoke-direct {{p0, v2}}, {MARKET}->active(I)Z
    move-result v3
    if-eqz v3, :skip

    iget-object v3, p0, {MARKET}->locked:Ljava/util/BitSet;
    invoke-virtual {{v3, v2}}, Ljava/util/BitSet;->get(I)Z
    move-result v3
    if-nez v3, :skip

    invoke-static {{p0, v2}}, {SUBJECT}->canBuy({MARKET}I)Z
    move-result v3
    if-eqz v3, :skip

    invoke-static {{v2}}, {P}CountryControl;->player(I)I
    move-result v3
    invoke-static {{v2, v3}}, {P}Trade339;->control(II)I
    move-result v3
    if-ltz v3, :auto

    invoke-static {{v2, v1}}, {P}Trade339;->alsoAuto(II)Z
    move-result v3
    if-eqz v3, :skip

    :auto
    invoke-direct {{p0, v2}}, {MARKET}->auto(I)V

    :skip
    add-int/lit8 v0, v0, 0x1
    goto :next_buyer

    :done
    return-void
.end method
"""


def result(source):
    source = once(source, ".field stockAtOpening:[I", ".field ordersAtOpening399s4:Ljava/util/Map;\n\n.field stockAtOpening:[I")
    source = once(source, ".method private opening(I)D", ".method opening(I)D")
    source = once(source, ".method private required(I)D", ".method required(I)D")
    field = f"{RESULT}->ordersAtOpening399s4:Ljava/util/Map;"
    source = method(source, f"copyForExports(){RESULT}", lambda body: once(body, "    return-object v0", f"""    iget-object v1, p0, {field}

    iput-object v1, v0, {field}

    return-object v0"""))
    return source.replace(f"invoke-direct {{p0, p1}}, {RESULT}->opening(I)D",
                          f"invoke-virtual {{p0, p1}}, {RESULT}->opening(I)D").replace(
                              f"invoke-direct {{p0, p1}}, {RESULT}->required(I)D",
                              f"invoke-virtual {{p0, p1}}, {RESULT}->required(I)D")


def purchase(source):
    adopted = f"""    invoke-static {{v7, v0, v4, v5}}, {P}DecisionsUi;->adoptDecision(ILjava/lang/String;II)Z

    move-result v0
"""
    return method(source, f"purchase(I{CIV})Z", lambda body: once(body, adopted, adopted + f"""
    if-eqz v0, :purchase_result399s4

    sub-double v4, v15, v13

    invoke-static {{v10, v4, v5}}, {LEDGER}->posted({COUNTRY}D)V

    :purchase_result399s4
"""))


def period(source):
    field = f"{PERIOD}->requisition399s4:D"
    source = once(source, ".field refill:D", ".field refill:D\n\n.field requisition399s4:D")
    return method(source, f"copy(){PERIOD}", lambda body: once(body, "    return-object v0", f"""    iget-wide v1, p0, {field}

    iput-wide v1, v0, {field}

    return-object v0"""))


def fuel_accounts(source):
    source = method(source, f"income({PERIOD})D", lambda body: once(body, "    return-wide v0", f"""    iget-wide v2, p0, {PERIOD}->requisition399s4:D

    add-double/2addr v0, v2

    return-wide v0"""))
    return method(source, f"actual([{PERIOD})Ljava/lang/String;", lambda body: once(
        body, "    .line 73\n", f"    invoke-static {{v0, v2}}, {LEDGER}->describe(Ljava/lang/StringBuilder;{PERIOD})V\n\n    .line 73\n"))


def apply(root):
    for name, transform in (
        ("CampaignTrade$Market", market),
        ("CampaignTrade$Result", result),
        ("EmergencyFuel399", purchase),
        ("Fuel391$Period", period),
        ("FuelAccounts", fuel_accounts),
    ):
        path = root / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
