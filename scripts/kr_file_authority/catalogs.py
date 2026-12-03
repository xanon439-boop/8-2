"""让独立配置文件成为指挥、科研、编制和增长的正式来源。"""

import re

from patch388 import P, method, once

AUTHORITY = P + "CatalogFilesAuthority;->"
FILE = "Lcom/badlogic/gdx/Files;"
JSON = "Lcom/badlogic/gdx/utils/JsonValue;"
STATE = P + "Research$State;"
PROJECT = P + "Research$Project;"
ADMIRALS = P + "AdmiralCatalog$Catalog;"


def replace(source, signature, instructions, registers):
    body = f"    .registers {registers}\n\n{instructions}\n.end method"
    return method(source, signature, lambda original: original.split("\n", 1)[0] + "\n" + body)


def call(source, signature, invoke, returns="void", registers=0):
    result = "    return-void" if returns == "void" else (
        ("    move-result-object v0\n\n    return-object v0") if returns == "object"
        else "    move-result v0\n\n    return v0")
    return replace(source, signature, f"    {invoke}\n\n{result}", registers)


def remove_method(source, signature):
    updated, count = re.subn(r"(?m)^\.method (?:[^\n]+ )?" + re.escape(signature)
                             + r"\n[\s\S]*?^\.end method\n\n?", "", source)
    if count != 1:
        raise ValueError(f"未能唯一定位 {signature}")
    return updated


def remove_const(source, field):
    updated, count = re.subn(rf"(?m)^\.field [^\n]+ {field}:Ljava/lang/String; = [^\n]+\n\n", "", source)
    if count != 1:
        raise ValueError(f"未能唯一定位配置副本 {field}")
    return updated


def people(source, name):
    source = call(source, "ensureLoaded()V", f"invoke-static {{}}, {AUTHORITY}{name}()V")
    source = call(source, "loadFromJson(Ljava/lang/String;)V",
                  f"invoke-static {{p0}}, {AUTHORITY}load{name.title()}(Ljava/lang/String;)V", registers=1)
    for signature in ("readGdxFile(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
                      "writeGdxExternal(Ljava/lang/String;Ljava/lang/String;)V",
                      "num(Ljava/lang/Object;)D", "str(Ljava/lang/Object;)Ljava/lang/String;"):
        source = remove_method(source, signature)
    return remove_const(source, "DEFAULT_JSON")


def research(source):
    source = call(source, "load()V", f"invoke-static {{}}, {AUTHORITY}research()V")
    def validate_projects(body):
        start = body.index(f"    invoke-static {{p0}}, {P}PolicyFixes;->parse(")
        end = body.index(f"    invoke-static {{p0}}, {P}Research;->install(", start)
        return body[:start] + f"""    invoke-static {{p0}}, {AUTHORITY}researchProjects(Ljava/lang/String;)Ljava/util/List;

    move-result-object p0

""" + body[end:]

    source = method(source, "parse(Ljava/lang/String;)V", validate_projects)
    source = call(source, f"branch({STATE})Ljava/lang/String;",
                  f"invoke-static {{p0}}, {AUTHORITY}researchBranch({STATE})Ljava/lang/String;",
                  returns="object", registers=2)
    source = once(source, f"    invoke-static {{}}, {P}Research321;->legacy()V\n\n", "")
    before = f"    invoke-static {{p0}}, {P}ReactorResearch;->migrate({STATE})V"
    source = once(source, before, f"    invoke-static {{p0}}, {AUTHORITY}legacy({STATE})V")
    prefix = f"    invoke-static {{p0}}, {P}ReactorResearch;->ensureProject(Ljava/util/List;)Ljava/util/List;"
    source = method(source, "install(Ljava/util/List;)V", lambda body: once(
        body, prefix + "\n\n    move-result-object p0\n\n", ""))
    guard = (f"    sget-object v0, {P}Research;->catalog:Ljava/util/Map;\n\n"
             "    invoke-interface {v0, p1}, Ljava/util/Map;->containsKey(Ljava/lang/Object;)Z\n")
    source = method(source, f"grant({STATE}Ljava/lang/String;)V", lambda body: once(
        body, guard, f"    invoke-static {{p1}}, {AUTHORITY}editableResearch(Ljava/lang/String;)Z\n"))
    signature = "start(ILjava/lang/String;)Z"
    eligible = f"    invoke-static {{p0, v0}}, {P}Research;->eligible({STATE}{PROJECT})Z"
    source = method(source, signature, lambda body: once(body, eligible, f"""    invoke-static {{v0}}, {AUTHORITY}hidden({PROJECT})Z

    move-result v1

    if-nez v1, :cond_2d

{eligible}"""))
    cast = f"    check-cast v1, {PROJECT}\n\n"
    return method(source, "specs()V", lambda body: once(body, cast + "    new-instance v2,",
                  cast + f"    invoke-static {{v1}}, {AUTHORITY}hidden({PROJECT})Z\n\n"
                  "    move-result v2\n\n    if-nez v2, :goto_be\n\n    new-instance v2,"))


def research_compat(source):
    source = call(source, f"hidden({PROJECT})Z", f"invoke-static {{p0}}, {AUTHORITY}hidden({PROJECT})Z",
                  returns="boolean", registers=2)
    cast = f"    check-cast v7, {PROJECT}\n"
    source = once(source, cast + "\n    if-nez v7, :cond_7e",
                  cast + "\n    if-nez v7, :legacy_next")
    return once(source, f"    iput v8, v7, {PROJECT}->kind:I\n\n    add-int/lit8 v6, v6, 0x1",
                f"    iput v8, v7, {PROJECT}->kind:I\n\n"
                f"    invoke-static {{v7}}, {AUTHORITY}markLegacy({PROJECT})V\n\n"
                "    :legacy_next\n    add-int/lit8 v6, v6, 0x1")


def research_reload(source):
    def reset(body):
        begin = body.index("    .line 722\n")
        stop = body.index("    return-void\n", begin)
        return body[:begin] + f"    invoke-static {{}}, {AUTHORITY}resetResearch()V\n\n" + body[stop:]
    return method(source, "reloadCatalog()V", reset)


def research_ui(source):
    end = "    check-cast p0, Ljava/util/List;\n\n    return-object p0"
    return method(source, "treeFor(I)Ljava/util/List;", lambda body: once(body, end, """    check-cast p0, Ljava/util/List;

    if-nez p0, :authority_tree_ready

    invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;

    move-result-object p0

    :authority_tree_ready
    return-object p0"""))


def tech_view(source):
    anchor = f"    invoke-static {{}}, {P}FieldTouch;->enteringChild()V"
    return method(source, "open()V", lambda body: once(body, anchor, f"""    invoke-static {{}}, {AUTHORITY}openResearch()Z

    move-result v0

    if-nez v0, :authority_research_ready

    return-void

    :authority_research_ready
{anchor}"""))


def reactor(source):
    source = remove_method(source, "ensureProject(Ljava/util/List;)Ljava/util/List;")
    source = remove_method(source, f"migrate({STATE})V")
    source = remove_method(source, "$r8$lambda$mJCBHaIHYyGDaPvvQl5Aomz10zE(DD)D")
    source = once(source, ".field private static legacyAlias:Ljava/lang/String;\n\n", "")
    def unlock(body):
        start = body.index(f"    invoke-static {{p0}}, {P}ReactorResearch;->migrate({STATE})V")
        stop = body.index("    return p0\n", start)
        return body[:start] + f"""    invoke-static {{p0}}, {AUTHORITY}reactorUnlocked({STATE})Z

    move-result p0

""" + body[stop:]
    return method(source, f"unlocked({P}Civilization;)Z", unlock)


def policy(source):
    signature = f"researchSlots({STATE}I)V"
    source = method(source, signature, lambda body: re.sub(r"(    \.registers \d+\n)",
                  rf"\1\n    invoke-static {{p0}}, {AUTHORITY}legacy({STATE})V\n\n"
                  rf"    invoke-static {{p0}}, {AUTHORITY}preservePausedResearch({STATE})V\n", body, count=1))
    def advisors_audit(body):
        start = body.index('    const-string v0, "AoC2_Frontline/advisors.json"')
        end = body.index("    move-result-object v0\n", start)
        body = body[:start] + f"""    const-string v0, "advisors.json"

    invoke-static {{v0}}, {AUTHORITY}auditText(Ljava/lang/String;)Ljava/lang/String;

""" + body[end:]
        warning = r'    const-string v0, "\u987e\u95ee JSON \u65e0\u6cd5\u8bfb\u53d6"'
        return once(body, warning,
                    f"    invoke-static {{v0}}, {AUTHORITY}advisorAuditFailure(Ljava/lang/RuntimeException;)Ljava/lang/String;\n\n"
                    "    move-result-object v0")
    return method(source, f"audit({P}ScenarioReview;)V", advisors_audit)


def rule(source, name, begin, end, files, label, target):
    start = source.index(begin)
    stop = source.index(end, start)
    return source[:start] + f"""    const-string {label}, "{name}"

    invoke-static {{{files}, {label}}}, {AUTHORITY}rule({FILE}Ljava/lang/String;){JSON}

    move-result-object {target}

""" + source[stop:]


def formation(source):
    source = method(source, f"load({FILE}){P}FormationConfig;", lambda body: rule(
        body, "formation_rules.json", '    const-string v2, "frontline/formation_rules.json"',
        "    new-instance v3, " + P + "FormationConfig;", "p0", "v2", "v2"))
    return call(source, "report(Ljava/lang/String;)V", f"invoke-static {{p0}}, {AUTHORITY}report(Ljava/lang/String;)V",
                registers=1)


def growth(source):
    signature = "load()V"
    def load(body):
        start = body.index("    :try_start_a\n")
        stop = body.index("    const-wide/high16 v4", start)
        body = body[:start] + body[stop:]
        start = body.index("    :try_start_17\n")
        stop = body.index("    const-string v7, \"population\"", start)
        body = body[:start] + f"""    :try_start_27
    sput-boolean v2, {P}GrowthRules292;->loaded:Z

    const-string v7, "growth_rules.json"

    invoke-static {{v0, v7}}, {AUTHORITY}rule({FILE}Ljava/lang/String;){JSON}

    move-result-object v0

""" + body[stop:]
        old = f"    invoke-static {{v0}}, {P}SystemEvents;->log(Ljava/lang/String;)V"
        # 保留原回退数值，只把报错送到同一诊断出口。
        body = once(body, old, f"    invoke-static {{v0}}, {AUTHORITY}report(Ljava/lang/String;)V")
        return once(body, "    .catch Ljava/lang/RuntimeException; {:try_start_161 .. :try_end_179} :catch_179\n",
                    "").replace("    :catch_179\n", "")
    return method(source, signature, load)


def command(source, name):
    source = re.sub(rf"(?m)^    sget (\w+), {P}(?:Generals;->maxDivisions|Command375;->ARMY_LIMIT):I$",
                    rf"    invoke-static {{}}, {AUTHORITY}armyLimit()I\n\n    move-result \1", source)
    def replace_value(text, pattern, helper):
        def invoke(match):
            output = match.group(1)
            jump = "move-result-object" if helper != "armyLimit" else "move-result"
            kind = "Ljava/lang/String;" if helper != "armyLimit" else "I"
            return f"    invoke-static {{}}, {AUTHORITY}{helper}(){kind}\n\n    {jump} {output}"
        text, count = re.subn(pattern, invoke, text, flags=re.M)
        if count != 1:
            raise ValueError(f"{name}: {helper} 不是唯一挂点")
        return text
    if name in ("Command376", "Army378Detail"):
        source = replace_value(source, r'^    const-string (\w+), "/24"$', "armyLimitText")
        source = replace_value(source, r"^    const/16 (\w+), 0x18$", "armyLimit")
    elif name == "Command375Ui":
        for pattern, helper in (
            (r'^    const-string (\w+), "/24 [^\n]+"$', "armyLimitDivisions"),
            (r"^    const/16 (\w+), 0x18$", "armyLimit"),
            (r'^    const-string (\w+), "[^\n]+ 5 [^\n]+ 24 [^\n]+"$', "groupHeading"),
            (r'^    const-string (\w+), "[^\n]+24 [^\n]+29 [^\n]+"$', "commandHelp"),
        ):
            source = replace_value(source, pattern, helper)
    elif name == "CommandStrength376a":
        source = once(source, "    div-int/lit8 p0, p0, 0x18",
                      f"    invoke-static {{}}, {AUTHORITY}armyLimit()I\n\n"
                      "    move-result v3\n\n    div-int/2addr p0, v3")
    return source


def apply(root):
    transforms = {
        "Generals": lambda source: command(people(source, "generals"), "Generals"),
        "Advisors": lambda source: people(source, "advisors"),
        "AdmiralCatalog": lambda source: call(remove_const(source, "FALLBACK"), f"load(){ADMIRALS}",
            f"invoke-static {{}}, {AUTHORITY}admirals(){ADMIRALS}", returns="object", registers=1),
        "Research": research,
        "Research321": research_compat,
        "ResearchSettlement": research_reload,
        "ResearchUi": research_ui,
        "TechView": tech_view,
        "ReactorResearch": reactor,
        "PolicyFixes": policy,
        "FormationConfig": formation,
        "GrowthRules292": growth,
        "GeneralXp292": lambda source: call(source, "readFile()Ljava/lang/String;",
            f"invoke-static {{}}, {AUTHORITY}experience()Ljava/lang/String;", returns="object", registers=1),
    }
    for name in ("Army379", "Alert352", "ArmyLimit389", "ArmyLimit389$4", "BattlePlans", "ArmyDesk",
                 "Command375Ui", "Command376", "CommandStrength376a", "Army378Detail"):
        transforms[name] = lambda source, name=name: command(source, name)
    for name, patch in transforms.items():
        path = root / (name + ".smali")
        path.write_text(patch(path.read_text(encoding="utf-8")), encoding="utf-8")
    (root / "ReactorResearch$$ExternalSyntheticLambda0.smali").unlink()
