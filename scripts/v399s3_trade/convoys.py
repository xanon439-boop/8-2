"""将当期贸易法工业产出修正用于运输船建造与 ETA。"""

from patch388 import P, method, once
from v399s3_trade.market import replace_body


HELPER = P + "ConvoyTrade399s;->"
SHIPS = P + "Shipyards398z;->"
CONTEXT = P + "ProductionDesk$Context;"
RESULT = P + "CampaignTrade$Result;"
COUNTRY = P + "IndustryRules$Country;"
STATE = P + "NavalRules$SavedState;"
BONUS = RESULT + "->convoyOutputBonus:D"


def result(source):
    field = ".field transportBooked398z:I"
    source = once(source, field, field + "\n\n.field convoyOutputBonus:D")
    ret = "    return-object v0\n"
    return method(source, f"copyForExports(){RESULT}", lambda body: once(
        body, ret, f"    iget-wide v1, p0, {BONUS}\n\n    iput-wide v1, v0, {BONUS}\n\n" + ret))


def trade(source):
    return method(source, f"readNavalWork(I{RESULT}{COUNTRY}I)V", lambda body: once(
        body, "    .line 512\n", f"    invoke-static {{p0, p1}}, {HELPER}capture(I{RESULT})V\n\n    .line 512\n"))


def settle(body):
    # v4 先保留仓容与有效订单的共同上限，完成取整后才复用为队列索引。
    body = once(body, "    .line 34\n    const/4 v4, 0x0\n\n", "    .line 34\n")
    carry = f"    iget-wide v6, p1, {STATE}->transportFraction398z:D\n"
    body = once(body, carry, carry + f"\n    invoke-static {{v6, v7}}, {HELPER}fraction(D)D\n\n    move-result-wide v6\n")
    body = once(body, f"    invoke-static {{v5, v6, v7}}, {SHIPS}shifts(ID)I\n\n    move-result p0\n",
                f"    invoke-static {{v5, v4, v6, v7}}, {HELPER}shifts(IID)I\n\n    move-result p0\n\n"
                "    const/4 v4, 0x0\n")
    start = body.index("    .line 46\n")
    end = body.index(f"    iput-wide v0, p1, {STATE}->transportFraction398z:D", start)
    return body[:start] + f"""    .line 46
    invoke-static {{v6, v7}}, {HELPER}fraction(D)D

    move-result-wide v0

""" + body[end:]


def forecast(body):
    ordered = "    invoke-static {v3, v4}, Ljava/lang/Math;->min(II)I\n"
    body = once(body, ordered, "    move-wide/from16 v6, p8\n\n"
                f"    invoke-static {{v3, v4, v6, v7}}, {HELPER}window(IID)I\n")
    body = once(body, "    invoke-static {v15, v1}, Ljava/lang/Math;->min(II)I\n",
                "    move-wide/from16 v7, p8\n\n"
                f"    invoke-static {{v15, v1, v7, v8}}, {HELPER}window(IID)I\n")
    carry = f"    iget-wide v12, v12, {STATE}->transportFraction398z:D\n"
    body = once(body, carry, carry + f"\n    invoke-static {{v12, v13}}, {HELPER}fraction(D)D\n\n    move-result-wide v12\n")
    start = body.index("    .line 87\n")
    end = body.index("    .line 88\n", start)
    return body[:start] + f"""    .line 87
    move/from16 v13, v18

    invoke-static {{v1, v13, v3, v4}}, {HELPER}shifts(IID)I

    move-result v1

    invoke-static {{v3, v4}}, {HELPER}fraction(D)D

    move-result-wide v21

    const-wide/16 v13, 0x0

""" + body[end:]


def shipyards(source):
    source = replace_body(source, f"rate({RESULT})D", f"""    .registers 3

    invoke-static {{p0}}, {HELPER}rate({RESULT})D

    move-result-wide v0

    return-wide v0""")
    source = method(source, f"settle(I{STATE})V", settle)
    return method(source, f"forecast({CONTEXT}Ljava/util/List;IIDDD)[I", forecast)


def apply(root):
    for name, transform in (("CampaignTrade$Result", result), ("CampaignTrade", trade), ("Shipyards398z", shipyards)):
        path = root / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
