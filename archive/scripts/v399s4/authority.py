"""Attach scenario-authored rules and remove the script engine's stock content."""

import json
from pathlib import Path
import re

from patch388 import P, cut, method, once, public_in_package

SOURCES = [
    Path("src/v399s4/authority") / name for name in (
        "ScenarioRules399s.java", "ScenarioFocusHooks399s.java",
        "ScenarioFocusRuntime399s.java", "ScenarioFlowRules399s.java", "ScenarioCatalogs399s.java",
    )
]

STR = "Ljava/lang/String;"
OBJ = "Ljava/lang/Object;"
MAP = "Ljava/util/Map;"
LIST = "Ljava/util/List;"
NODE = P + "FocusTrees$Node;"
COUNTRY = P + "FocusTrees$CountryState;"
RULES = P + "ScenarioRules399s;->"
HOOKS = P + "ScenarioFocusHooks399s;->"
RUNTIME = P + "ScenarioFocusRuntime399s;->"
FLOW = P + "ScenarioFlowRules399s;->"
CATALOG = P + "ScenarioCatalogs399s;->"
POLITICS = P + "PoliticsFilesAuthority$Config;"
ADMIRALS = P + "AdmiralCatalog$Catalog;"
FILES = "Lcom/badlogic/gdx/Files;"
HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"
SHARED = P + "CatalogFilesAuthority;->source(" + FILES + STR + ")" + HANDLE
SELECTED = CATALOG + "selected(" + FILES + STR + ")" + HANDLE


def delegate(source, signature, target, params, result):
    def body(old):
        registers = len(params) + (2 if result == "D" else 1)
        values = ", ".join(f"p{i}" for i in range(len(params)))
        assembly = f"    .registers {registers}\n\n    invoke-static {{{values}}}, {target}\n\n"
        if result == "V":
            assembly += "    return-void"
        elif result == "D":
            assembly += "    move-result-wide v0\n\n    return-wide v0"
        else:
            suffix = "-object" if result.startswith(("L", "[")) else ""
            assembly += f"    move-result{suffix} v0\n\n    return{suffix} v0"
        return old.splitlines()[0] + "\n" + assembly + "\n.end method"
    return method(source, signature, body)


def patch_focus_rules(source):
    source, count = re.subn(r"(?m)^\.field private static final KEYS:[^\n]*\n", "", source)
    if count != 1:
        raise ValueError("无法定位旧国策树键字段")
    source = method(source, "<clinit>()V", lambda body: cut(
        body, "    .line 16\n", "    .line 17\n",
    ))
    source = delegate(source, f"base({STR}){STR}", f"{RULES}base({STR}){STR}", (STR,), STR)
    source = delegate(source, f"foreign({STR})I", f"{RULES}foreign({STR})I", (STR,), "I")
    source = delegate(source, f"ideology(I){STR}", f"{RUNTIME}ideology(I){STR}", ("I",), STR)
    return method(source, f"eval(I{STR}{OBJ}I)Z", lambda body: once(
        body, "    .registers 15\n",
        f"""    .registers 15

    invoke-static {{p0, p1, p2, p3}}, {HOOKS}gate(I{STR}{OBJ}I)I

    move-result v0

    if-ltz v0, :authority_focus_expression

    return v0

    :authority_focus_expression
""",
    ))


def patch_kr(source):
    source = method(source, "<clinit>()V", lambda body: cut(body, "    .line 7\n", "    .line 8\n"))
    source, count = re.subn(r"(?ms)^\.field private static final enabled:[^\n]*\n.*?^\.end field\n", "", source)
    if count != 1:
        raise ValueError("无法定位旧脚本版本字段")
    source = delegate(source, f"begin(I{NODE})V", f"{HOOKS}started(I{NODE})V", ("I", NODE), "V")
    source = delegate(source, f"mark({NODE}{MAP})V", f"{HOOKS}read({NODE}{MAP})V", (NODE, MAP), "V")
    source = delegate(source, f"complete(I{STR}Z)V", f"{RUNTIME}complete(I{STR}Z)V", ("I", STR, "Z"), "V")
    source = delegate(source, f"tick(I{COUNTRY}{LIST})V", f"{RUNTIME}tick(I{COUNTRY}{LIST})V",
                      ("I", COUNTRY, LIST), "V")
    source = method(source, "seedCalendar399k(I)V", lambda body: once(
        body,
        f"    const/16 v7, 0x790\n\n    invoke-static {{v7, v5, v5}}, {P}Kr398g;->day(III)I",
        f"    invoke-static {{}}, {RULES}calendarOrigin()I",
    ))
    source = public_in_package(source, ("seedCalendar399k",))
    source = method(source, f"act(I{LIST}{STR})V", lambda body: once(
        body, "    .registers 3\n",
        f"""    .registers 4

    invoke-static {{p0, p1, p2}}, {HOOKS}action(I{LIST}{STR})Z

    move-result v0

    if-eqz v0, :authority_script_action

    return-void

    :authority_script_action
""",
    ))
    return method(source, f"tag(I){STR}", lambda body: cut(
        body,
        f"    invoke-virtual {{p0}}, {P}Civilization;->getCivTag(){STR}",
        ".end method",
        f"""    invoke-virtual {{p0}}, {P}Civilization;->getCivTag(){STR}

    move-result-object v0

    invoke-static {{v0}}, {RULES}base({STR}){STR}

    move-result-object v0

    return-object v0
""",
    ))


def patch_clock(source):
    source = delegate(source, f"nationalKey(I{STR}){STR}", f"{RULES}tree(I{STR}){STR}", ("I", STR), STR)
    source = delegate(source, f"previousTree({STR}{STR}){LIST}", f"{RUNTIME}previousTree({STR}{STR}){LIST}",
                      (STR, STR), LIST)
    source = method(source, f"legacyCard({NODE}{LIST}II){NODE}", lambda body: once(
        body, "    return-object v0",
        f"    invoke-static {{v0, p0}}, {HOOKS}inherit({NODE}{NODE})V\n\n    return-object v0",
    ))
    return delegate(source, f"immediate(I{COUNTRY}{NODE})V", f"{RUNTIME}immediate(I{COUNTRY}{NODE})V",
                    ("I", COUNTRY, NODE), "V")


def patch_ai(body):
    return once(body, "    div-double v0, v1, v3\n\n    .line 407\n    cmpl-double v2, v0, v19\n\n    if-lez v2, :cond_211",
                f"""    div-double v0, v1, v3

    invoke-static {{v0, v1, v7}}, {HOOKS}aiScore(D{NODE})D

    move-result-wide v0

    .line 407
    cmpl-double v2, v0, v19

    if-ltz v2, :cond_211

    if-gtz v2, :authority_higher_score

    move/from16 v2, p0

    move-object/from16 v3, p1

    invoke-static {{v2, v7, v3}}, {HOOKS}tie(I{NODE}{NODE}){NODE}

    move-result-object v2

    move-object/from16 p1, v2

    goto :cond_211

    :authority_higher_score""")


def patch_trees(source):
    source = method(source, f"aiPickFocus(I{LIST}){NODE}", patch_ai)
    receipt = f"    invoke-static {{v1}}, {P}FocusRewards;->committed(I)V"
    return method(source, "advanceAll()V", lambda body: once(
        body, receipt, receipt + f"\n\n    invoke-static {{v1, v3}}, {HOOKS}completed(I{NODE})V",
    ))


def patch_rewards(source):
    signature = f"complete(I{COUNTRY}{NODE})Z"
    return method(source, signature, lambda body: once(
        body, "    .line 62\n",
        f"""    invoke-static {{p0, p2}}, {HOOKS}allowCompletion(I{NODE})Z

    move-result v0

    if-nez v0, :authority_completion_allowed

    return v0

    :authority_completion_allowed
    .line 62
""",
    ))


def patch_flow(source):
    for member in ("APATHY", "LAND"):
        source, count = re.subn(rf"(?m)^\.field static final {member}:[^\n]*\n", "", source)
        if count != 1:
            raise ValueError("无法定位旧任务字段 " + member)
    source = public_in_package(source, ("completeMission",))
    args = {
        "due": (("I", STR), "I", "due"),
        "mission": (("I", STR, STR, "I", STR), "V", "mission"),
        "tick": (("I",), "V", "tick"),
        "timedMission": ((STR,), "Z", "timed"),
        "stateGuard": ((STR, "I", "I", "I", STR, LIST), "I", "stateGuard"),
        "anger": (("I", STR, "D", "Z", STR), "V", "anger"),
    }
    for old, (params, result, new) in args.items():
        signature = "(" + "".join(params) + ")" + result
        if old == "anger":
            source = method(source, old + signature, lambda body: body.splitlines()[0] + f"""
    .registers 6

    invoke-static/range {{p0 .. p5}}, {FLOW}anger{signature}

    return-void
.end method""")
        elif old == "stateGuard":
            source = method(source, old + signature, lambda body: body.splitlines()[0] + f"""
    .registers 7

    invoke-static/range {{p0 .. p5}}, {FLOW}stateGuard{signature}

    move-result v0

    return v0
.end method""")
        else:
            source = delegate(source, old + signature, FLOW + new + signature, params, result)
    return method(source, f"act(I{LIST}{STR})V", lambda body: cut(
        body, '    :cond_b6\n', '    :cond_d1\n',
        f"""    :cond_b6
    invoke-static {{p0, p1, p2}}, {FLOW}namedAction(I{LIST}{STR})Z

    move-result v2

    if-nez v2, :cond_11c

""",
    ))


def patch_checks(source):
    source = delegate(source, f"extraCountry({STR})I", f"{RULES}extraCountry({STR})I", (STR,), "I")
    source = delegate(source, f"idMatchesElection({STR})Z", f"{RULES}contextualEvent({STR})Z", (STR,), "Z")
    return method(source, f"country({STR}III)I", lambda body: re.sub(
        r"(?ms)(    :cond_[a-z0-9]+\n)    invoke-virtual \{p0\}, Ljava/lang/String;->length\(\)I\n\n"
        r"    move-result p1\n\n    const/4 p2, 0x3\n\n    if-eq p1, p2, :cond_[a-z0-9]+\n\n"
        r"    return v2\n\n    \.line \d+\n    :cond_[a-z0-9]+\n"
        r"(    invoke-static \{p0\}, [^\n]+->foreign\()",
        r"\1\2", body, count=1,
    ))


def patch_geo(source):
    return method(source, "load()V", lambda body: cut(
        body, "    :cond_211\n", f"    iget v7, v7, {P}Geo399g$Anchor;->p:I\n",
        f"""    :cond_211
    invoke-interface {{v6}}, Ljava/util/Map$Entry;->getKey(){OBJ}

    move-result-object v6

    check-cast v6, {STR}

    invoke-static {{v6}}, {RULES}region({STR}){STR}

    move-result-object v6

    if-eqz v6, :cond_81

""",
    ))


def patch_music(source):
    source = delegate(source, f"civByTag({STR})I", f"{RULES}musicCountry({STR})I", (STR,), "I")
    return source.replace(
        r"\uff08\u4f8b\u5982\u67cf\u6797\uff09", "",
    )


def patch_ai_stock(source):
    return method(source, f"aiValue(I{NODE})D", lambda body: body.splitlines()[0] + """
    .registers 4

    const-wide/16 v0, 0x0

    return-wide v0
.end method""")


def patch_catalogs(source):
    source = delegate(source, "generals()V", CATALOG + "generals()V", (), "V")
    source = delegate(source, "advisors()V", CATALOG + "advisors()V", (), "V")
    source = delegate(source, f"experience(){STR}", f"{CATALOG}experience(){STR}", (), STR)
    source = delegate(source, f"admirals(){ADMIRALS}", f"{CATALOG}admirals(){ADMIRALS}", (), ADMIRALS)
    return method(source, f"auditText({STR}){STR}", lambda body: once(
        once(body, f"    invoke-static {{v0, p0}}, {SHARED}", f"    invoke-static {{v0, p0}}, {SELECTED}"),
        "    move-result-object p0\n\n    .line 60",
        f"""    move-result-object p0

    if-nez p0, :authority_audit_source

    const-string v0, "所选剧本未声明此目录"

    invoke-static {{v0}}, {P}CatalogFilesAuthority;->invalid({STR})Ljava/lang/IllegalArgumentException;

    move-result-object v0

    throw v0

    :authority_audit_source
    .line 60""",
    ))

def patch_admirals(source):
    source = delegate(source, f"roster(){ADMIRALS}", f"{CATALOG}admirals(){ADMIRALS}", (), ADMIRALS)
    return method(source, "reload()V", lambda body: once(
        body, "    return-void", f"    invoke-static {{}}, {CATALOG}resetAdmirals()V\n\n    return-void",
    ))


def patch_politics(source):
    config = POLITICS + "->"
    source = once(source, ".field checked:Z", f".field scenarioScope:{OBJ}\n\n.field checked:Z")
    return method(source, f"read(){OBJ}", lambda body: once(
        body, f"    iget-object v1, p0, {config}files:{FILES}",
        f"""    invoke-static {{}}, {RULES}scope(){OBJ}

    move-result-object v1

    iget-object v2, p0, {config}scenarioScope:{OBJ}

    if-eq v1, v2, :authority_same_catalog_scope

    iput-object v1, p0, {config}scenarioScope:{OBJ}

    const/4 v3, 0x0

    iput-boolean v3, p0, {config}checked:Z

    invoke-direct {{p0, v3}}, {config}clearSource({STR})V

    const-string v2, ""

    iput-object v2, p0, {config}problem:{STR}

    :authority_same_catalog_scope
    iget-object v1, p0, {config}name:{STR}

    invoke-static {{v1}}, {CATALOG}enabled({STR})Z

    move-result v1

    if-nez v1, :authority_use_political_catalog

    iget-object v1, p0, {config}unavailable:{OBJ}

    return-object v1

    :authority_use_political_catalog
    iget-object v1, p0, {config}files:{FILES}""",
    ).replace(SHARED, SELECTED, 1))


def patch_experience(source):
    return method(source, "load()V", lambda body: once(
        body, "    :try_start_3\n",
        f"""    :try_start_3
    invoke-static {{}}, {CATALOG}resetExperience()Z

    move-result v1

    if-eqz v1, :authority_experience_loaded

    const/4 v1, 0x0

    sput-boolean v1, {P}GeneralXp292;->loaded:Z

    :authority_experience_loaded
""",
    ))


def patch_selected_focus(source):
    empty_tree = json.dumps('{"trees":{}}')
    source = method(source, "invalidate()V", lambda body: once(
        body, "    return-void", f"    invoke-static {{}}, {RULES}invalidate()V\n\n    return-void",
    ))
    source = method(source, "load()Z", lambda body: once(
        body, "    if-nez v3, :cond_18\n\n    return v2",
        f"""    if-nez v3, :cond_18

    const-string v2, {empty_tree}

    invoke-static {{v2}}, {P}FocusSource399s;->install({STR})V

    sput-object v5, {P}FocusSource399s;->warning:{STR}

    goto :goto_54""",
    ))
    return method(source, f"read(){STR}", lambda body: once(
        body, '    const-string v1, "UTF-8"',
        f"""    invoke-virtual {{v0}}, {HANDLE}->exists()Z

    move-result v1

    if-nez v1, :authority_read_foci

    const-string v0, {empty_tree}

    return-object v0

    :authority_read_foci
    const-string v1, "UTF-8" """.rstrip(),
    ))


def apply(root):
    patches = {
        "KrFocus391": patch_focus_rules, "Kr398g": patch_kr, "FocusClock391": patch_clock,
        "FocusTrees": patch_trees, "FocusRewards": patch_rewards, "Flow399g": patch_flow,
        "Checks398n": patch_checks, "Geo399g": patch_geo, "Music358": patch_music,
        "GenericFocusRules": patch_ai_stock,
        "CatalogFilesAuthority": patch_catalogs,
        "PoliticsFilesAuthority$Config": patch_politics,
        "GeneralXp292": patch_experience,
        "AdmiralCatalog": patch_admirals,
        "ScenarioFocusAuthority": patch_selected_focus,
        "EventClock399s": lambda source: delegate(
            source, "legacyTimers(Ljava/util/HashMap;)V", f"{FLOW}legacyTimers(Ljava/util/HashMap;)V",
            ("Ljava/util/HashMap;",), "V"),
    }
    changed = {}
    for name, patch in patches.items():
        file = root / (name + ".smali")
        source = file.read_text()
        updated = patch(source)
        if source == updated:
            raise ValueError("无权威规则改动 " + name)
        changed[file] = updated
    for file, source in changed.items():
        file.write_text(source)
