"""将默认海军、工业和 AI 编制限定为所选剧本的数据。"""
import re

from patch388 import P, method, once

SOURCES = ["src/v399s4/roster/ScenarioRoster399s.java"]

ROSTER = P + "ScenarioRoster399s;"
COUNTRY = P + "IndustryRules$Country;"
CIV = P + "Civilization;"
STATUS = P + "ScenarioSetup$Data;"
INDUSTRY = P + "IndustryRules;"
NAVAL = P + "NavalRules$SavedState;"
NAVY = P + "Navy320;"
STATE = P + "DivisionModel$State;"
TEMPLATE = P + "DivisionModel$Template;"
WORKS = P + "Works398o;"
JSON = "Lcom/badlogic/gdx/utils/JsonValue;"


def industry(source):
    def apply_opening(body):
        missing = "    :cond_11\n    new-instance p0, "
        entry = "    .registers 6\n"
        body = once(body, entry, entry + "\n    const/4 v2, 0x0\n")
        body = once(body, missing, "    :cond_11\n    const/4 v2, 0x1\n\n    new-instance p0, ")
        old = f"""    invoke-static {{p0}}, {WORKS}->unspecified({COUNTRY})Z

    move-result v1

    iput-boolean v1, p0, {COUNTRY}->opening398o:Z"""
        return once(body, old, f"    invoke-static {{p0, v2}}, {ROSTER}->markOpening({COUNTRY}Z)V")

    source = method(source, f"apply({STATUS}{CIV})V", apply_opening)
    old = f"""    invoke-static {{v2}}, {INDUSTRY}->seed(I)V

    iput-boolean v0, v3, {COUNTRY}->opening398o:Z"""
    source = method(source, "ensure()V", lambda body: once(body, old, f"""    iget-boolean v4, v3, {COUNTRY}->scenarioRoster399s4:Z

    if-eqz v4, :cond_66

    iget-boolean v4, v3, {COUNTRY}->opening398o:Z

    if-eqz v4, :cond_66

    invoke-static {{v2}}, {INDUSTRY}->seed(I)V"""))
    return method(source, "seed(I)V", lambda body: body.splitlines()[0] + f"""
    .registers 1

    invoke-static {{p0}}, {ROSTER}->openingIndustry(I)V

    return-void
.end method""")


def naval_state(source):
    def change(body):
        begin = f"    invoke-static {{p0}}, {P}NavalRules;->countPorts(I)I"
        end = f"    iput-object v1, v0, {COUNTRY}->persistedNaval:{NAVAL}"
        return body[:body.index(begin)] + f"""    iget-boolean v2, v0, {COUNTRY}->scenarioRoster399s4:Z

    if-eqz v2, :save_empty_roster

    invoke-static {{p0, v1}}, {ROSTER}->openingNavy(I{NAVAL})V

    :save_empty_roster
""" + body[body.index(end):]
    return method(source, f"state(I){NAVAL}", change)


def authored_navy(source):
    source = method(source, "<clinit>()V", lambda body: "")
    source = method(source, "load()V", lambda body: "")
    source, count = re.subn(r"(?ms)^\.field private static final COUNTRIES:.*?^\.end field\n\n"
                            r"^\.field private static loaded:Z\n", "", source)
    if count != 1:
        raise ValueError("无法定位全局海军配置缓存")
    def change(body):
        start = f"    invoke-static {{}}, {NAVY}->load()V"
        end = f"    iget-object v5, v0, {NAVAL}->reserve:[I"
        return body[:body.index(start)] + f"""    if-eqz v0, :cond_18e

    move/from16 v2, p0

    invoke-static {{v2}}, {ROSTER}->navy(I){JSON}

    move-result-object v3

    const/4 v4, 0x0

    sget-object v1, {P}CFG;->game:{P}Game;

    invoke-virtual {{v1, v2}}, {P}Game;->getCiv(I){CIV}

    move-result-object v1

    invoke-virtual {{v1}}, {CIV}->getCivTag()Ljava/lang/String;

    move-result-object v1

""" + body[body.index(end):]
    return method(source, f"opening(I{NAVAL})V", change)


def reserve_targets(source):
    old = """    const/16 v0, 0x50

    const/16 v1, 0x28

    const/16 v2, 0xc8

    const/16 v3, 0x3c

    filled-new-array {v2, v3, v0, v0, v1}, [I

    move-result-object v0"""
    source = method(source, "<clinit>()V", lambda body: once(body, old, """    const/4 v0, 0x5

    new-array v0, v0, [I"""))
    old = f"""    sget-object p0, {WORKS}->DEFAULT:[I

    aget p0, p0, p1

    int-to-double v0, p0"""
    def target(body):
        body = once(body, "    goto :goto_d", "    const-wide/16 v0, 0x0\n\n    return-wide v0")
        return once(body, old, f"""    invoke-static {{p1}}, {ROSTER}->equipmentTarget(I)D

    move-result-wide v0""")
    return method(source, f"target({COUNTRY}I)D", target)


def ai_designs(source):
    old = """    iget-object p1, v0, """ + TEMPLATE + """->support:[Z

    const/4 p2, 0x4

    const/4 v1, 0x1

    invoke-static {v0}, """ + P + """ArmyDesign398s;->groupNew(""" + TEMPLATE + """)V

    aput-boolean v1, p1, p2"""
    source = method(source, f"add({STATE}Ljava/lang/String;[I)V", lambda body: once(body, old,
        f"    invoke-static {{v0}}, {P}ArmyDesign398s;->groupNew({TEMPLATE})V"))
    return method(source, "prepare(I)V", lambda body: body.split("    :cond_13\n", 1)[0] + f"""    :cond_13
    invoke-static {{v2, p0}}, {ROSTER}->prepareAi(I{STATE})V

    return-void
.end method""")



def ai_refit(source):
    target = r'.field static final TARGET:Ljava/lang/String; = "AI\u00b7\u70ae\u5175\u6b65\u5175\u5e08"'
    source = once(source, target, "")
    def refit(body):
        entry = "    :cond_2f\n"
        body = once(body, entry, entry + f"""    invoke-static {{}}, {ROSTER}->aiRefitTemplate()Ljava/lang/String;

    move-result-object v8

    if-eqz v8, :cond_f7

""")
        return once(body, r'    const-string v6, "AI\u00b7\u70ae\u5175\u6b65\u5175\u5e08"', "    move-object v6, v8")
    source = method(source, "refitBody(I)I", refit)
    division = P + "DivisionModel$Division;"
    def candidate(body):
        old = r'    const-string v1, "AI\u00b7"' + "\n\n" + (
            "    invoke-virtual {v0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z"
        )
        return once(body, old, f"    invoke-static {{v0}}, {ROSTER}->isAiTemplate(Ljava/lang/String;)Z")
    return method(source, f"candidate({division}{TEMPLATE})Z", candidate)


def apply(root):
    for owner, transform in (
        ("IndustryRules", industry),
        ("IndustryRules$Country", lambda source: once(source, ".field opening398o:Z",
                                                      ".field opening398o:Z\n\n.field scenarioRoster399s4:Z")),
        ("NavalRules", naval_state),
        ("Navy320", authored_navy),
        ("Works398o", reserve_targets),
        ("DivisionAi", ai_designs),
        ("Ai318", ai_refit),
        ("Ai310", lambda source: method(once(source, ".method private static add(", ".method static add("),
                                       f"upgrade({STATE})V", lambda body: "")),
    ):
        path = root / (owner + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
    (root / "OpeningNavyFile.smali").unlink()
