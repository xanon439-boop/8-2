"""v399s9b 战役预检、外交快照、联军占领贡献和已结战争清理。"""

from patch388 import P, method, once
from v399s6c_army import edit

RULES = P + "WarDiplomacyRules;"
LEDGER = P + "WarDiplomacyRules$WarLedger;"
WAR = P + "War_GameData;"
READER = P + "CampaignSaveRead399s;"


def preflight(body):
    # 两种格式共用的准备出口仍在原存档 I/O 的 try 区间内。
    return once(body, "    :goto_b3\n    return-object p2", f"""    :goto_b3
    iget-object v0, p2, {READER}->parts:Ljava/util/Map;
    iget-object v1, p2, {READER}->tag:Ljava/lang/String;
    iget-boolean v2, p2, {READER}->split:Z
    invoke-static {{v0, v1, v2}}, {P}CampaignChecks399s9b;->validate(Ljava/util/Map;Ljava/lang/String;Z)V
    return-object p2""")


def snapshot(body):
    # 读档后未打开外交面板时，也要先恢复旧表。此处不走 advanceTurn。
    start = body.index("\n", body.index("    .registers ")) + 1
    return body[:start] + f"""
    invoke-static {{}}, {RULES}->ensure()V
    invoke-static {{}}, {RULES}->syncPersistence()V
""" + body[start:]


def ledger(body):
    # 保留 p0 中的战争对象。新账本和读回的战分账本都走同一绑定点。
    body = once(body, f"""    iget-object p0, p0, {WAR}->WAR_TAG:Ljava/lang/String;

    invoke-interface {{v1, p0, v0}}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;""",
                f"""    iget-object v2, p0, {WAR}->WAR_TAG:Ljava/lang/String;

    invoke-interface {{v1, v2, v0}}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;""")
    # 保留 WarLedger 的 final 表。首次访问读回一次，之后同一张表随战争保存。
    return once(body, "    :cond_26\n    return-object v0", f"""    :cond_26
    iget-object v1, p0, {WAR}->occupationBy399s9b:Ljava/util/Map;
    iget-object v2, v0, {LEDGER}->occupationBy:Ljava/util/Map;
    if-eq v1, v2, :ledgerReady
    if-eqz v1, :bindOccupation
    invoke-interface {{v2, v1}}, Ljava/util/Map;->putAll(Ljava/util/Map;)V

    :bindOccupation
    iput-object v2, p0, {WAR}->occupationBy399s9b:Ljava/util/Map;

    :ledgerReady
    return-object v0""")


def close_war(body):
    # 原版移除战争后已刷新和约索引、紧张度与历史。按唯一标签清理，不按易变的下标。
    return once(body, "    return-void", f"""    sget-object p1, {P}CFG;->game:{P}Game;
    if-ne p0, p1, :closed
    invoke-static {{}}, {RULES}->ensure()V
    sget-object p1, {RULES}->LEDGERS:Ljava/util/Map;
    iget-object v0, v0, {WAR}->WAR_TAG:Ljava/lang/String;
    invoke-interface {{p1, v0}}, Ljava/util/Map;->remove(Ljava/lang/Object;)Ljava/lang/Object;

    :closed
    return-void""")


def apply(pkg):
    edit(pkg, "CampaignSaveRead399s", lambda src: method(
        src, f"prepare({P}Game;IZ){READER}", preflight))
    for name in ("Save_GameData", "Save_GameData_2"):
        edit(pkg, name, lambda src: method(src, "buildData()V", snapshot))
    # 现有 serialVersionUID 保持不变。旧档缺少的贡献表按空表处理，不从总战分反推。
    tag = ".field protected WAR_TAG:Ljava/lang/String;"
    edit(pkg, "War_GameData", lambda src: once(
        src, tag, tag + "\n\n.field occupationBy399s9b:Ljava/util/Map;"))
    edit(pkg, "WarDiplomacyRules", lambda src: method(src, f"ledger({WAR}){LEDGER}", ledger))
    edit(pkg, "Game", lambda src: method(src, "removeWarNative399(I)V", close_war))
