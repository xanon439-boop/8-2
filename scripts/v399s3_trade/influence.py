"""按真实可执行订单分配稀缺出口份额，并展示双方贸易影响。"""

from patch388 import P, method, once
from v399s3_trade.market import replace_body


CLASS = P + "TradeInfluence399s;"
HELPER = CLASS + "->"
MARKET = P + "CampaignTrade$Market;"
SHIPMENT = P + "CampaignTrade$Market$Shipment;"
ROUTE = P + "TradeRoutes$Route;"
OLD = P + "Trade359;->"


def market(source):
    field = ".field final initialFactories:[I"
    source = once(source, field, field + f"\n\n.field influence399s:{P}TradeInfluence399s$Clearing;")
    source = once(source, ".field final routeCache:Ljava/util/Map;", ".field routeCache:Ljava/util/Map;")
    source += f"""
.method activeForInfluence399s(I)Z
    .registers 3

    invoke-direct {{p0, p1}}, {MARKET}->active(I)Z

    move-result v0

    return v0
.end method
"""

    def loop(body):
        body = once(body, ".method allocate()V", ".method allocateBeforeInfluence399s()V")
        body = once(body, "    .registers 10\n", "    .registers 11\n")
        start = "    add-int/2addr v2, v1\n\n    .line 1055\n"
        body = once(body, start, f"""    add-int/2addr v2, v1

    invoke-static {{p0, v2}}, {HELPER}firstBuyer({MARKET}I)I

    move-result v2

    invoke-static {{p0, v0}}, {HELPER}buyerCount({MARKET}I)I

    move-result v9

    .line 1055
""")
        body = once(body, "    if-lt v4, v0, :cond_45\n", "    if-lt v4, v9, :cond_45\n")
        body = once(body, "    if-lt v5, v0, :cond_75\n", "    if-lt v5, v9, :cond_75\n")
        return once(body, "    .line 1069\n    nop\n\n    :goto_18\n", f"""    .line 1069
    invoke-static {{p0}}, {HELPER}nativeFinalization({MARKET})Z

    move-result v0

    if-nez v0, :goto_18

    return-void

    :goto_18
""")

    source = method(source, "allocate()V", loop)
    source += f"""
.method allocate()V
    .registers 1

    invoke-static {{p0}}, {HELPER}allocate({MARKET})V

    return-void
.end method
"""
    # 保留禁运判定与原生运输、工厂预算。只替换固定关系折供。
    old_share = f"    invoke-static {{p1, p2, p7}}, {OLD}share(III)I"
    new_share = f"    invoke-static {{p0, p1, p2, p3, p7}}, {HELPER}limit({MARKET}IIII)I"
    blocked = f"    invoke-static {{p1, p2}}, {P}Dip345;->blocked(II)Z"
    source = method(source, f"quoteCargo(III{ROUTE}IIIILjava/util/Map;J){SHIPMENT}", lambda body: once(
        once(body, old_share, new_share), blocked, f"    invoke-static {{p0, p1, p2}}, {HELPER}blocked({MARKET}II)Z"))

    def selection(body):
        old = f"    invoke-virtual {{p0, v1, p2}}, {MARKET}->surplus(II)I"
        new = f"    invoke-static {{p0, p1, v1, p2}}, {HELPER}sellerSupply({MARKET}III)I"
        if body.count(old) != 2:
            raise ValueError("找不到卖方出货检查")
        return body.replace(old, new)

    source = method(source, "sellers0(IIZ)Ljava/util/List;", selection)
    route = f"    .line 1458\n    iget-object v0, p2, {SHIPMENT}->route:"
    source = method(source, f"fits(Ljava/util/List;{SHIPMENT})Z", lambda body: once(
        body, route, f"""    invoke-static {{p0, p1, p2}}, {HELPER}fits({MARKET}Ljava/lang/Iterable;{SHIPMENT})Z

    move-result v0

    if-nez v0, :influence_plan_fits

    return v0

    :influence_plan_fits
""" + route))

    def shipment(body):
        body = once(body, "    .registers 11\n", "    .registers 12\n")
        body = once(body, "    .line 1515\n", "    move-object v9, p1\n\n"
                    f"    invoke-static {{p0, p1}}, {HELPER}beforeCommit({MARKET}{SHIPMENT})V\n\n    .line 1515\n")
        body = once(body, f"    iget-boolean v3, p0, {MARKET}->recordShipping:Z",
                    f"    invoke-static {{p0}}, {HELPER}recordsShipping({MARKET})Z\n\n    move-result v3")
        return once(body, "    .line 1553\n    return-void\n",
                    f"    .line 1553\n    invoke-static {{p0, v9}}, {HELPER}afterCommit({MARKET}{SHIPMENT})V\n\n"
                    "    return-void\n")

    return method(source, f"commit({SHIPMENT})V", shipment)


def routes(source):
    for name in ("berthRoutes", "shortestBerthRoutes", "forecastCharts"):
        source = once(source, f".field private final {name}:Ljava/util/Map;", f".field {name}:Ljava/util/Map;")
    return source


def label(source):
    source = replace_body(source, "label(Ljava/lang/String;I)Ljava/lang/String;", f"""    .registers 2

    invoke-static {{p0, p1}}, {HELPER}label(Ljava/lang/String;I)Ljava/lang/String;

    move-result-object p0

    return-object p0""")
    source = replace_body(source, "factor(II)F", """    .registers 3

    const/high16 v0, 0x3f800000

    return v0""")
    return replace_body(source, "share(III)I", """    .registers 3

    return p2""")


def diplomacy(source):
    rail = f"    invoke-static {{p2, v1}}, {P}Rail361;->relationChanged(Ljava/lang/Object;Ljava/lang/Object;)V"
    source = method(source, "setRelation(IF)V", lambda body: once(
        body, rail, rail + f"\n\n    invoke-static {{p2, v1}}, {HELPER}relationChanged(Ljava/lang/Object;Ljava/lang/Object;)V"))
    subject = f"    iput p1, v0, {P}Save_Civ_GameData;->iPuppetOfCivID:I"
    return method(source, "setPuppetOfCivID(I)V", lambda body: once(
        body, subject, f"    iget v1, v0, {P}Save_Civ_GameData;->iPuppetOfCivID:I\n\n"
        + subject + f"\n\n    invoke-static {{v1, p1}}, {HELPER}subjectChanged(II)V"))


def apply(root):
    for name, transform in (("CampaignTrade$Market", market), ("TradeRoutes", routes), ("Trade359", label),
                            ("Civilization", diplomacy)):
        path = root / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
