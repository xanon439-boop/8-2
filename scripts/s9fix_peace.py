"""v399s9 复查：投降及赔款共用燃油转账，和会非军事区只延长。"""

from patch388 import P, cut, method, once
from v399s6c_army import edit


def fuel_transfer(body):
    # 保留外交入口及原有权限；缴获按调整收支入账，不计作对外援助。
    # 在原转账中加一个布尔参数，原 p0..p3 仍为 v12..v15，p4 只用于 if-*z。
    body = once(body, "    .registers 16\n", f"""    .registers 6

    const/4 v0, 0x1
    invoke-static {{p0, p1, p2, p3, v0}}, {P}FuelAccounts;->moveStock399s9(IIDZ)D
    move-result-wide v0
    return-wide v0
.end method

.method static moveStock399s9(IIDZ)D
    .registers 17
""")
    gate = f"    invoke-static {{p0, p1}}, {P}Equipment;->canLendLease(II)Z"
    body = once(body, gate, "    if-eqz p4, :cond_10\n\n" + gate)
    # 不改双锁顺序、仓容上限、供方余额、库存双写、修订号、贸易缓存及库存报表。
    for reg, side in (("v1", "Out"), ("v0", "In")):
        aid = f"{P}Fuel391$Period;->aid{side}:D"
        begin = f"    iget-wide v6, {reg}, {aid}"
        end = f"    iput-wide v6, {reg}, {aid}"
        original = body[body.index(begin):body.index(end) + len(end)]
        captured = original.replace(aid, f"{P}Fuel391$Period;->adjustment{side}:D")
        body = once(body, original, f"""    if-eqz p4, :captured{side}
{original}
    goto :posted{side}

    :captured{side}
{captured}
    :posted{side}""")
    return body


def surrender(body):
    # v8 始终保留投降国编号，p0 为接收国。先同步旧档的 stock 与第 5 格。
    body = once(body, f"    invoke-static {{p1}}, {P}IndustryRules;->country(I){P}IndustryRules$Country;",
                f"    invoke-static {{p1}}, {P}Equipment;->ensure(I){P}IndustryRules$Country;")
    return once(body, "    :cond_118\n", f"""    :cond_118
    const/4 v3, 0x5
    if-ne v0, v3, :ordinaryCapture
    const/4 v3, 0x0
    invoke-static {{v8, p0, v6, v7, v3}}, {P}FuelAccounts;->moveStock399s9(IIDZ)D
    move-result-wide v6
    goto :goto_124

    :ordinaryCapture
""")


def reparations(body):
    # 数量仍取提案冻结值，统计只累加实际交付。v3 在读取 amounts 后可复用。
    body = once(body, "    .registers 8\n", "    .registers 9\n")
    take = f"    invoke-static {{v4, v2, v5, v6}}, {P}Equipment;->take(IID)D"
    body = once(body, take, f"""    const/4 v3, 0x5
    if-ne v2, v3, :ordinaryPayment
    iget v3, p0, {P}PeaceTreatyTerms399s4$EquipmentReparations;->to:I
    const/4 v7, 0x0
    invoke-static {{v4, v3, v5, v6, v7}}, {P}FuelAccounts;->moveStock399s9(IIDZ)D
    move-result-wide v3
    goto :paid

    :ordinaryPayment
{take}""")
    return once(body, "    add-double/2addr v0, v3", "    :paid\n    add-double/2addr v0, v3")


def border(body):
    return cut(body,
               f"    sget-object v2, {P}WarDiplomacyRules;->DMZ_PROVINCES:Ljava/util/Map;",
               "    goto :goto_60\n\n    .line 1008\n    :cond_5d",
               f"    invoke-static {{v1, v0}}, {P}WarDiplomacyRules;->extendEventDmz(II)V\n\n")


def manual(body):
    return once(body, f"{P}WarDiplomacyRules;->setDmz(II)V",
                f"{P}WarDiplomacyRules;->extendEventDmz(II)V")


def apply(root):
    edit(root, "FuelAccounts", lambda src: method(src, "transfer(IID)D", fuel_transfer))
    edit(root, "WarDiplomacyRules", lambda src: method(
        method(src, f"capitulateCountry({P}War_GameData;IZ{P}WarDiplomacyRules$WarLedger;)V", surrender),
        "markPostPeaceDmz(III)V", border))
    edit(root, "PeaceTreatyTerms399s4$EquipmentReparations", lambda src: method(src, "apply()V", reparations))
    edit(root, "PeaceTreatyTerms399s4", lambda src: method(
        src, f"applyDmz({P}PeaceTreaty_GameData;{P}PeaceTreatyTerms399s4;)V", manual))
