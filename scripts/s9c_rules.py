"""让事件属性与国策规则和科研目录共享同一版本。"""

from patch388 import P, method, once
from v399s6c_army import edit

DATA = P + "EventData;"
SYNC = f"    invoke-static {{}}, {DATA}->syncCatalog399s9c()V"
CATALOG = P + "ResearchSettlement;->catalogRevision:I"


def event_data(source):
    # 保留原生属性定义。动态项目、分组和旧版迁移规则完全由原目录加载器提供。
    source = once(source, ".field static final SPECS:Ljava/util/List;", """.field private static final baseSpecs399s9c:Ljava/util/List;

.field private static specRevision399s9c:I = -0x1

.field static SPECS:Ljava/util/List;""")
    start = source.index(f"    invoke-static {{v1}}, {P}CampaignStats;->extend(")
    end = source.index("\n", source.index(f"    sput-object v1, {DATA}->SPECS:", start))
    extend = source[start:end]
    source = source[:start] + f"""    sput-object v1, {DATA}->baseSpecs399s9c:Ljava/util/List;
{SYNC}""" + source[end:]
    # reloadCatalog 延迟到下一次访问才装载。读取后使用完成装载的版本号。
    source += f"""
.method static syncCatalog399s9c()V
    .registers 2

    sget v0, {CATALOG}
    sget v1, {DATA}->specRevision399s9c:I
    if-eq v0, v1, :ready
    invoke-static {{}}, {P}CatalogFilesAuthority;->research()V
    sget-object v0, {P}CampaignStats;->extra:Ljava/util/Map;
    invoke-interface {{v0}}, Ljava/util/Map;->clear()V
    sget-object v1, {DATA}->baseSpecs399s9c:Ljava/util/List;
{extend}
    sget-object v0, {P}CampaignRules;->conditionCache:Ljava/util/Map;
    invoke-interface {{v0}}, Ljava/util/Map;->clear()V
    sget-object v0, {P}CampaignRules;->effectCache:Ljava/util/Map;
    invoke-interface {{v0}}, Ljava/util/Map;->clear()V
    sget v0, {CATALOG}
    sput v0, {DATA}->specRevision399s9c:I

    :ready
    return-void
.end method
"""
    return method(source, f"spec(Ljava/lang/String;){P}EventData$Spec;", checked)


def checked(body):
    at = body.index("\n", body.index("    .registers ")) + 1
    if body[at:].lstrip().startswith(".annotation "):
        at = body.index("\n", body.index(".end annotation", at)) + 1
    return body[:at] + SYNC + "\n" + body[at:]


def research(source):
    # specs 只有 CampaignStats.extend 一个调用者。装载已统一前移，避免反向嵌套。
    source = method(source, "specs()V", lambda b: once(b, f"    invoke-static {{}}, {P}Research;->load()V", ""))
    return method(source, "load()V", lambda b: once(b, "    return-void", SYNC + "\n    return-void"))


def apply(pkg):
    edit(pkg, "Research", research)
    edit(pkg, "EventData", event_data)
    for name, sig in (("CampaignRules", "parse(Ljava/lang/String;Z)Ljava/util/List;"),
                      ("CampaignStats", "known(Ljava/lang/String;)Z"),
                      ("TechnologyRetirement", "eventSpecs()Ljava/util/List;")):
        edit(pkg, name, lambda s: method(s, sig, checked))
