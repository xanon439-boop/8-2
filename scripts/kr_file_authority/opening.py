"""Use the selected scenario's opening population and politics in the shipped DEX."""

import re
from pathlib import Path


PACKAGE = "Lage/of/civilizations2/jakowski/lukasz/"
GAME = PACKAGE + "Game;"
CIV = PACKAGE + "Civilization;"
POPULATION = PACKAGE + "KrOpeningPopulation;"
STATS = PACKAGE + "Stats398e;"
STATE = PACKAGE + "PartyPolitics$State;"
FILES = PACKAGE + "ScenarioOpeningFiles;"
CATALOG = PACKAGE + "Command375$Catalog;"
JSON = "Lcom/badlogic/gdx/utils/JsonValue;"


def replace_once(source, old, new):
    if source.count(old) != 1:
        raise ValueError(f"开局修改点不唯一：{old[:100]!r}")
    return source.replace(old, new, 1)


def edit_method(source, signature, transform):
    pattern = re.compile(r"^\.method (?:[^\n ]+ )*" + re.escape(signature) + r"\n.*?^\.end method\n", re.M | re.S)
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise ValueError(f"无法定位唯一的开局方法 {signature}")
    match = matches[0]
    return source[:match.start()] + transform(match[0]) + source[match.end():]


def population_enabled(method):
    # Keep the existing mode guards for game start and country selection.
    prefix, tail = method.split("    :cond_12\n", 1)
    if f'const-string v0, "kaissreich"' not in tail:
        raise ValueError("无法定位原开局人口的剧本条件")
    prefix = replace_once(
        prefix, "    if-eqz v0, :cond_12\n\n    goto :goto_34\n\n", "    if-nez v0, :cond_34\n\n"
    )
    return prefix + """    if-eqz p0, :cond_34

    const/4 v1, 0x1

    :cond_34
    return v1
.end method
"""


def population_apply(method):
    start = "    move-result v9\n"
    end = "    const/4 v1, 0x1\n"
    prefix, guards = method.split(start, 1)
    old, body = guards.split(end, 1)
    if old.count("sget-boolean") != 4:
        raise ValueError("无法定位开始游戏的人口模式条件")
    prefix = replace_once(prefix, ".registers 10", ".registers 9")
    body = replace_once(
        body, f"invoke-static {{v2, v9}}, {STATS}->target({CIV}Z)I",
        f"invoke-static {{v2}}, {STATS}->custom({CIV})I",
    )
    return prefix + "    move-result v1\n\n    if-eqz v1, :cond_6b\n\n" + end + body


def population_preview(method):
    return replace_once(
        method,
        f"    invoke-virtual {{p0}}, {CIV}->getCivTag()Ljava/lang/String;\n\n"
        "    move-result-object v0\n\n"
        f"    invoke-static {{v0}}, {POPULATION}->targetFor(Ljava/lang/String;)I",
        f"    invoke-static {{p0}}, {STATS}->custom({CIV})I",
    )


def stats_values(method):
    return replace_once(
        method,
        f"    sget-object v1, {PACKAGE}CFG;->game:{GAME}\n\n"
        f"    invoke-static {{v1}}, {POPULATION}->enabled({GAME})Z\n\n"
        "    move-result v1\n\n"
        f"    invoke-static {{p0, v1}}, {STATS}->target({CIV}Z)I",
        f"    invoke-static {{p0}}, {STATS}->custom({CIV})I",
    )


def party_catalog_opening(method):
    prefix, remainder = method.split("    const/4 v1, 0x0\n", 1)
    old, generic = remainder.split("    :cond_a\n", 1)
    if f"->krOpening({CIV}{STATE}){STATE}" not in old:
        raise ValueError("无法定位政党目录的剧本替换调用")
    return prefix + generic


def party_scenario_apply(method):
    return replace_once(
        method, f"    :goto_f\n    invoke-static {{p1, p0}}, "
        f"{PACKAGE}PartyPolitics;->krOpening({CIV}{STATE}){STATE}\n\n"
        "    move-result-object p0\n",
        "    :goto_f\n",
    )


def navy_load(method):
    navy = PACKAGE + "Navy320;"
    return f""".method private static declared-synchronized load()V
    .registers 2

    const-class v0, {navy}

    monitor-enter v0

    :try_start_config
    sget-boolean v1, {navy}->loaded:Z

    if-nez v1, :done

    sget-object v1, {navy}->COUNTRIES:Ljava/util/Map;

    invoke-static {{v1}}, {PACKAGE}OpeningNavyFile;->load(Ljava/util/Map;)Z

    move-result v1

    sput-boolean v1, {navy}->loaded:Z
    :try_end_config
    .catchall {{:try_start_config .. :try_end_config}} :failed

    :done
    monitor-exit v0

    return-void

    :failed
    move-exception v1

    monitor-exit v0

    throw v1
.end method
"""


def navy_opening(method):
    prefix, remainder = method.split("    if-nez v3, :cond_5e\n", 1)
    zero_missing, configured = remainder.split("    :cond_5e\n", 1)
    if "->kaiserreich()Z" not in zero_missing or "->dockyards:I" not in zero_missing:
        raise ValueError("无法定位未配置国家的开局海军清零")
    return prefix + "    if-nez v3, :cond_5e\n\n    return-void\n\n    :cond_5e\n" + configured



def bookmark_file(method):
    header, separator, body = method.partition("    :goto_c\n")
    if not separator or "->getScenarioID()I" not in header:
        raise ValueError("无法定位选国书签的剧本索引读取")
    method = header.split('    const-string v0, "map/"', 1)[0] + f"""    const/4 v1, -0x1

    sget-object v2, {PACKAGE}CFG;->game:{GAME}

    if-eqz v2, :no_game

    invoke-virtual {{v2}}, {GAME}->getScenarioID()I

    move-result v2

    goto :goto_c

    :no_game
    move v2, v1

    :goto_c
""" + body
    method = replace_once(method, """    if-ne v2, v3, :cond_21

    return-void""", f"""    if-ne v2, v3, :cond_21

    sget-object v3, {PACKAGE}Pick368;->bookmarkFile:{FILES}

    if-eqz v3, :cond_21

    sget-object v4, {PACKAGE}CFG;->game:{GAME}

    invoke-virtual {{v3, v4, v2}}, {FILES}->matches({GAME}I)Z

    move-result v3

    if-eqz v3, :cond_21

    return-void""")
    setup, start, remainder = method.partition("    :try_start_44\n")
    old, end, rest = remainder.partition("    :try_end_9e\n")
    if not start or not end or '"_BOOKMARK.json"' not in old:
        raise ValueError("无法定位选国书签的剧本分片读取")
    rest = replace_once(rest, f"    sget-object v0, {PACKAGE}CFG;->game:{GAME}\n\n",
                        f"    sget-object v0, {PACKAGE}CFG;->game:{GAME}\n\n"
                        "    if-nez v0, :populate_bookmark\n\n"
                        "    return-void\n\n    :populate_bookmark\n")
    return setup + f"""    new-instance v5, {FILES}

    sget-object v6, {PACKAGE}CFG;->game:{GAME}

    const-string v7, "_BOOKMARK.json"

    invoke-direct {{v5, v6, v2, v7}}, {FILES}-><init>({GAME}ILjava/lang/String;)V

    sput-object v5, {PACKAGE}Pick368;->bookmarkFile:{FILES}

{start}    invoke-virtual {{v5}}, {FILES}->read(){JSON}

    move-result-object v0

    sput-object v0, {PACKAGE}Pick368;->cfg:{JSON}
""" + end + rest


def command_read(method):
    return f""".method private static read({CATALOG}){JSON}
    .registers 1

    iget-object p0, p0, {CATALOG}->openingFile:{FILES}

    invoke-virtual {{p0}}, {FILES}->read(){JSON}

    move-result-object p0

    return-object p0
.end method
"""


def command_inject(method):
    return replace_once(
        method,
        f"    invoke-static {{v1, v3}}, {PACKAGE}Command375;->read({GAME}I){JSON}",
        f"    invoke-static {{v4}}, {PACKAGE}Command375;->read({CATALOG}){JSON}",
    )


def command_catalog_constructor(method):
    return replace_once(method, f"    iput p3, p0, {CATALOG}->scenario:I", f"""    iput p3, p0, {CATALOG}->scenario:I

    check-cast p1, {GAME}

    new-instance p2, {FILES}

    const-string v0, "_COMMANDERS.json"

    invoke-direct {{p2, p1, p3, v0}}, {FILES}-><init>({GAME}ILjava/lang/String;)V

    iput-object p2, p0, {CATALOG}->openingFile:{FILES}""")


def command_catalog_matches(method):
    return replace_once(method, f"""    iget-object p1, p0, {CATALOG}->map:Ljava/lang/Object;

    if-ne p1, p2, :cond_e

    iget p1, p0, {CATALOG}->scenario:I

    if-ne p1, p3, :cond_e

    const/4 p1, 0x1""", f"""    iget-object v0, p0, {CATALOG}->map:Ljava/lang/Object;

    if-ne v0, p2, :cond_e

    iget v0, p0, {CATALOG}->scenario:I

    if-ne v0, p3, :cond_e

    iget-object v0, p0, {CATALOG}->openingFile:{FILES}

    invoke-virtual {{v0, p1, p3}}, {FILES}->matches({GAME}I)Z

    move-result p1""")

def apply(root):
    """Update the published DEX package decompiled by baksmali."""
    root = Path(root)
    patches = {
        "KrOpeningPopulation": (
            ("apply()V", population_apply),
            (f"enabled({GAME})Z", population_enabled),
            ("targetFor(Ljava/lang/String;)I", lambda _: ""),
        ),
        "Pick368": (
            (f"people({CIV})Ljava/lang/String;", population_preview),
            ("load()V", bookmark_file),
        ),
        "Command375": (("inject()V", command_inject), (f"read({GAME}I){JSON}", command_read)),
        "Command375$Catalog": (
            ("<init>(Ljava/lang/Object;Ljava/lang/Object;I)V", command_catalog_constructor),
            (f"matches({GAME}Ljava/lang/Object;I)Z", command_catalog_matches),
        ),
        "Stats398e": (
            (f"target({CIV}Z)I", lambda _: ""),
            (f"values({CIV})[J", stats_values),
        ),
        "PartyPolitics": (
            (f"krOpening({CIV}{STATE}){STATE}", lambda _: ""),
            (f"opening({CIV}){STATE}", party_catalog_opening),
        ),
        "PartyScenario": (
            (f"apply({PACKAGE}ScenarioSetup$Data;{CIV})V", party_scenario_apply),
        ),
        "Navy320": (
            ("kaiserreich()Z", lambda _: ""),
            ("readFile()Ljava/lang/String;", lambda _: ""),
            ("load()V", navy_load),
            (f"opening(I{PACKAGE}NavalRules$SavedState;)V", navy_opening),
        ),
    }
    updates = {}
    for name, methods in patches.items():
        path = root / (name + ".smali")
        source = path.read_text(encoding="utf-8")
        for signature, transform in methods:
            source = edit_method(source, signature, transform)
        if name == "Pick368":
            source = source.replace("krPreview", "populationPreview")
            source = replace_once(source, "# static fields\n",
                                  f"# static fields\n.field private static bookmarkFile:{FILES}\n\n")
        if name == "Command375$Catalog":
            source = replace_once(source, "# instance fields\n",
                                  f"# instance fields\n.field final openingFile:{FILES}\n\n")
        updates[path] = source
    resolver = root / "KrParty370.smali"
    if not resolver.is_file():
        raise ValueError("找不到原版剧本政党替换类 KrParty370")
    for path, source in updates.items():
        path.write_text(source, encoding="utf-8")
    resolver.unlink()
