"""v399s9c 战争预读、成员资格、跨战场投降与中立区存档。"""

from patch388 import P, cut, method, once
from v399s6c_army import edit

WAR = P + "War_GameData;"
RULES = P + "WarDiplomacyRules;"
LEDGER = P + "WarDiplomacyRules$WarLedger;"
SETTLE = P + "WarSettlement399s9c;"


def preflight(body):
    # validateList 已检查战争行类型。保留原档名和实际国家数给内层检查。
    body = once(body, "    :cond_f8\n    new-instance p1, Ljava/util/HashSet;", """    :cond_f8
    move-object v2, p1
    if-eqz p2, :warFile
    const-string v3, "_7"
    invoke-virtual {v2, v3}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2

    :warFile
    invoke-interface {v1}, Ljava/util/List;->size()I
    move-result v3
    new-instance p1, Ljava/util/HashSet;""")
    return once(body, f"""    iget-object p2, p2, {WAR}->WAR_TAG:Ljava/lang/String;

    invoke-interface {{p1, p2}}, Ljava/util/Set;->add(Ljava/lang/Object;)Z""",
                f"    invoke-virtual {{p2, p1, v3, v2}}, {WAR}->validate399s9c(Ljava/util/Set;ILjava/lang/String;)V")


def membership(src):
    # 直接在序列化类内读取原始私有列表，不改变字段布局、可见性或 serialVersionUID。
    src += f"""
.method final validate399s9c(Ljava/util/Set;ILjava/lang/String;)V
    .registers 6
    iget-object v0, p0, {WAR}->lAggressors:Ljava/util/List;
    iget-object v1, p0, {WAR}->lDefenders:Ljava/util/List;
    invoke-static/range {{v0 .. v5}}, {SETTLE}->validate(Ljava/util/List;Ljava/util/List;{WAR}Ljava/util/Set;ILjava/lang/String;)V
    return-void
.end method
"""
    for side in ("Aggressor", "Defender"):
        remove = f"    iget-object p1, p0, {WAR}->l{side}s:Ljava/util/List;"
        src = method(src, f"remove{side}(I)V", lambda body: once(body, remove, f"""    const/4 p1, 0x0
    invoke-static {{p0, v1, p1}}, {SETTLE}->leave({WAR}II)V
{remove}"""))
    # 必须在并国方法覆盖 p1/p2 以前处理。原方法随后会合并两方或替换单独参战方。
    return method(src, "updateAfterUnion(II)V", lambda body: once(
        body, "    .registers 6", f"""    .registers 6

    invoke-static {{p0, p2, p1}}, {SETTLE}->leave({WAR}II)V"""))


def capitulation(body):
    # 保留原来的实际转移及分成比例。布尔参数由下方两个唯一调用点传入结算范围。
    return cut(body, "    .line 690\n", "    .line 702\n", f"""    invoke-static {{p0, p1, p2, p3}}, {SETTLE}->recipient({WAR}IZ{LEDGER})I
    move-result p0
    if-gez p0, :newSettlement
    return-void

    :newSettlement
    const/4 v0, 0x0

""")


def save_dmz(body):
    # 全图数据仅存一份。沿用旧存档的国家表，持有者与区域内各省归属无关。
    return cut(body, "    .line 153\n", f"    invoke-static {{v0}}, {P}IndustryRules;->country(I){P}IndustryRules$Country;\n\n    move-result-object v0\n\n    new-instance v1, Ljava/util/HashMap;", f"""    sget-object v0, {RULES}->DMZ_PROVINCES:Ljava/util/Map;
    invoke-interface {{v0}}, Ljava/util/Map;->isEmpty()Z
    move-result v0
    if-nez v0, :goto_72

    sget-object v0, {P}CFG;->game:{P}Game;
    invoke-virtual {{v0}}, {P}Game;->getCivsSize()I
    move-result v1
    const/4 v0, 0x1

    :dmzHolder
    if-ge v0, v1, :goto_72
    invoke-static {{v0}}, {P}FrontlineRules;->valid(I)Z
    move-result v2
    if-nez v2, :writeDmz
    add-int/lit8 v0, v0, 0x1
    goto :dmzHolder

    :writeDmz
""")


def diplomacy(src):
    for caller, national in (("checkSideCapitulations", 1), ("forceMinorCapitulations", 0)):
        src = method(src, f"{caller}({WAR}Z{LEDGER})V", lambda body: once(
            body, "    xor-int/lit8 v3, p1, 0x1", f"    const/4 v3, 0x{national}"))
    src = method(src, f"capitulateCountry({WAR}IZ{LEDGER})V", capitulation)
    return method(src, "syncPersistence()V", save_dmz)


def apply(pkg):
    edit(pkg, "CampaignChecks399s9b", lambda src: method(
        src, "validate(Ljava/util/Map;Ljava/lang/String;Z)V", preflight))
    edit(pkg, "War_GameData", membership)
    edit(pkg, "WarDiplomacyRules", diplomacy)
