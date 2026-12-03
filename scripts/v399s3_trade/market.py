"""将本期国内留用与出口市场预留接到 v399s3 资源结算。"""

from patch388 import P, method, once


TRADE = P + "CampaignTrade;"
MARKET = P + "CampaignTrade$Market;"
RESULT = P + "CampaignTrade$Result;"
SHIPMENT = P + "CampaignTrade$Market$Shipment;"
HELPER = P + "TradeMarket399s;->"
COUNTRY = P + "IndustryRules$Country;"
CIV = P + "Civilization;"
SPIRIT = P + "CivBonus_GameData;"
RESERVE = RESULT + "->reservedExport399s:[I"


def replace_body(source, signature, replacement):
    return method(source, signature, lambda body: body.split("\n", 1)[0] + "\n" + replacement + "\n.end method")


def result(source):
    field = ".field domesticHalfMask390:I"
    source = once(source, field, field + "\n\n.field reservedExport399s:[I")
    source = replace_body(source, "stocked(I)D", f"""    .registers 6

    invoke-static {{p0, p1}}, {HELPER}deliveredSupply({RESULT}I)D

    move-result-wide v0

    invoke-direct {{p0, p1}}, {RESULT}->opening(I)D

    move-result-wide v2

    add-double/2addr v0, v2

    return-wide v0""")
    returned = "    return-object v0\n"
    source = method(source, f"copyForExports(){RESULT}", lambda body: once(
        body, returned, f"    iget-object v1, p0, {RESERVE}\n\n    iput-object v1, v0, {RESERVE}\n\n" + returned))
    for name, delegate in (("marketReserve399s", "marketReserve"), ("homeOutput399s", "homeOutput")):
        source += f"""
.method {name}(I)I
    .registers 3

    invoke-static {{p0, p1}}, {HELPER}{delegate}({RESULT}I)I

    move-result v0

    return v0
.end method
"""
    return source


def market(source):
    source = replace_body(source, "surplus(II)I", f"""    .registers 4

    invoke-static {{p0, p1, p2}}, {HELPER}available({MARKET}II)I

    move-result v0

    return v0""")
    # 组合报价可能同时含同一出口方的同类货物。先检查预留数量，再沿用既有港口、运力与费用。
    route = f"    .line 1458\n    iget-object v0, p2, {SHIPMENT}->route:"
    source = method(source, f"fits(Ljava/util/List;{SHIPMENT})Z", lambda body: once(
        body, route, f"""    invoke-static {{p0, p1, p2}}, {HELPER}fitsSupply({MARKET}Ljava/lang/Iterable;{SHIPMENT})Z

    move-result v0

    if-nez v0, :export_reserve_fits

    return v0

    :export_reserve_fits
""" + route))
    # 档位、关系、航线以及合同流程仍由原生报价负责。成交只从对应预留中核销。
    source = method(source, f"commit({SHIPMENT})V", lambda body: once(
        body, "    .line 1519\n", f"    invoke-static {{p0, p1}}, {HELPER}requireSupply({MARKET}{SHIPMENT})V\n\n"
        "    .line 1519\n"))
    return source


def campaign(source):
    def factory(body):
        use = "    move-object/from16 v1, p1\n"
        body = once(body, use, use + f"\n    invoke-static {{v1, v0}}, {HELPER}reserve({RESULT}I)V\n")
        start = body.index("    .line 504\n")
        end = body.index("    .line 505\n", start)
        return body[:start] + f"""    .line 504
    invoke-static {{v1, v3}}, {HELPER}domestic({RESULT}I)I

    move-result v0

    int-to-double v9, v0

    invoke-static {{v1, v3}}, {RESULT}->access$2({RESULT}I)D

    move-result-wide v11

    add-double/2addr v9, v11

""" + body[end:]

    source = method(source, f"readFactoryWork(I{RESULT}{COUNTRY}Ljava/util/Map;)V", factory)

    def oil(body):
        start = body.index("    .line 129\n")
        end = body.index("    if-ltz p0, :cond_32\n", start)
        return body[:start] + f"""    .line 129
    invoke-static {{p0, v2}}, {HELPER}deliveredSupply({RESULT}I)D

    move-result-wide v0

    const-wide/high16 v3, 0x4018000000000000L    # 6.0

    cmpl-double p0, v0, v3

""" + body[end:]

    source = method(source, "hasReliableOil(I)Z", oil)
    return source + f"""
.method static invalidateMarketPolicy399s()V
    .registers 2

    const/4 v0, 0x0

    sput-object v0, {TRADE}->preview:{MARKET}

    sput-object v0, {TRADE}->previewGame:{P}Game;

    sget-object v1, {TRADE}->productionEstimates:Ljava/util/Map;

    invoke-interface {{v1}}, Ljava/util/Map;->clear()V

    return-void
.end method
"""


def spirits(source):
    signature = f"add({CIV}{SPIRIT})Z"
    source = method(source, signature, lambda body: once(body, f" {signature}", f" addBeforeMarket399s({CIV}{SPIRIT})Z"))
    source += f"""
.method static {signature}
    .registers 3

    invoke-static {{p0, p1}}, {HELPER}spiritAdded({CIV}{SPIRIT})Z

    move-result v0

    return v0
.end method
"""
    line = "    invoke-interface {p0, p1}, Ljava/util/List;->remove(Ljava/lang/Object;)Z\n\n"
    source = method(source, f"remove({CIV}{SPIRIT})V", lambda body: once(
        body, line, line + f"""    move-result p0

    if-eqz p0, :export_spirit_unchanged

    invoke-static {{p1}}, {HELPER}spiritPolicyChanged({SPIRIT})V

    :export_spirit_unchanged
"""))
    inactive = f"    iput-boolean v3, v2, {SPIRIT}->systemSpiritInactive:Z\n"
    return method(source, f"update({CIV})V", lambda body: once(
        body, inactive, inactive + f"\n    invoke-static {{v2}}, {HELPER}spiritPolicyChanged({SPIRIT})V\n"))


def apply(root):
    for name, transform in (
        ("CampaignTrade$Result", result),
        ("CampaignTrade$Market", market),
        ("CampaignTrade", campaign),
        ("SpiritRules", spirits),
    ):
        path = root / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
