"""在旧档和分卷读档恢复战役身份，不改剧本目录和存档事件。"""
from pathlib import Path

from patch388 import PKG, method, once


P = "L" + PKG + "/"
OWNER = P + "CampaignIdentity399s;"
STATE = P + "CampaignIdentity399s$Identity;"
GAME = P + "Game;"
STRING = "Ljava/lang/String;"


def restore_method(body, saved_class, saved_reg, tag_reg):
    save = P + saved_class + ";"
    cast = f"    check-cast {saved_reg}, {save}\n\n"
    body = once(body, cast, cast + (
        f"    invoke-static {{p0, {saved_reg}}}, {OWNER}->restore({GAME}{save})V\n\n"
    ))
    late_tag = f"""    sget-object v3, {P}CFG;->game:{GAME}

    invoke-virtual {{v3}}, {GAME}->getGameScenarios(){P}Game_Scenarios;

    move-result-object v3

    iget-object {tag_reg}, {saved_reg}, {save}->sActiveScenarioTag:{STRING}

    iput-object {tag_reg}, v3, {P}Game_Scenarios;->sActiveScenarioTag:{STRING}

"""
    return once(body, late_tag, "")


def patch_game(source):
    source = once(source, ".field private scenarioID:I\n",
                  f".field campaignIdentity399s:{STATE}\n\n.field private scenarioID:I\n")
    source = method(source, "loadSavedGame(I)V",
                    lambda body: restore_method(body, "Save_GameData", "v0", "v5"))
    source = method(source, "loadSavedGame_NEW(I)V",
                    lambda body: restore_method(body, "Save_GameData_1", "v1", "v1"))

    def clear_identity(body, assignment, register):
        return once(body, assignment, assignment
                    + f"\n    const/4 {register}, 0x0\n\n"
                    + f"    iput-object {register}, p0, {GAME}->campaignIdentity399s:{STATE}\n")

    source = method(source, "setScenarioID(I)V", lambda body: clear_identity(
        body, f"    iput p1, p0, {GAME}->scenarioID:I\n", "v0"))
    source = method(source, "updateDaultScenarioID_ForMap()V", lambda body: clear_identity(
        body, f"    iput v0, p0, {GAME}->scenarioID:I\n", "v1"))
    source = method(source, "disposeMapData()V", lambda body: clear_identity(
        body, f"    iput v0, p0, {GAME}->scenarioID:I\n", "v2"))
    return method(source, "loadScenario(Z)V", lambda body: once(
        body, "    .registers 10\n\n",
        f"    .registers 10\n\n    invoke-static {{p0}}, {OWNER}->recordStart({GAME})V\n\n"))


def patch_save(source, model):
    save = P + model + ";"
    source = once(source, f".field protected sActiveScenarioTag:{STRING}\n",
                  f""".field protected sActiveScenarioTag:{STRING}

.field scenarioMap399s:{STRING}

.field scenarioOpening399s:I

.field scenarioSource399s:I
""")

    def capture(body):
        start = f"    iget-object v0, p0, {save}->sActiveScenarioTag:{STRING}\n"
        head, marker, tail = body.partition(start)
        if not marker or tail.count("    return-void\n") != 1 or tail.count("sActiveScenarioTag:") != 4:
            raise ValueError("存档写入剧本标识的代码结构不同")
        return head + f"""    invoke-static {{p0}}, {OWNER}->capture({save})V

    return-void
.end method"""

    return method(source, "buildData()V", capture)


def patch_opening(source):
    source = method(source, f"openingDate({GAME}I)I", lambda _: f""".method private static openingDate({GAME}I)I
    .registers 3

    invoke-static {{p0}}, {OWNER}->openingDate({GAME})I

    move-result v0

    if-eqz v0, :estimate

    if-gt v0, p1, :estimate

    return v0

    :estimate
    invoke-static {{p1}}, {P}PartyElections;->estimateOpening(I)I

    move-result v0

    return v0
.end method""")
    return source + f"""

.method static resetCalendar399s()V
    .registers 1

    const/4 v0, 0x0

    sput-object v0, {P}PartyElections;->lastCalendarGame:{GAME}

    return-void
.end method
"""


def patch_official(source):
    return method(source, "official()Z", lambda _: f""".method static official()Z
    .registers 2

    sget-object v0, {P}CFG;->game:{GAME}

    invoke-static {{v0}}, {OWNER}->tag({GAME}){STRING}

    move-result-object v0

    const-string v1, "kaissreich"

    invoke-virtual {{v1, v0}}, {STRING}->equals(Ljava/lang/Object;)Z

    move-result v0

    return v0
.end method""")


def patch_province_buffs(source):
    source = method(source, "scenarioTag()Ljava/lang/String;", lambda body: once(
        body, "    .registers 2\n\n", f"""    .registers 2

    invoke-static {{}}, {OWNER}->provinceBuffTag(){STRING}

    move-result-object v0

    if-eqz v0, :selected_tag

    return-object v0

    :selected_tag
"""))

    def source_file(body):
        start = "    sget-object v1, Lcom/badlogic/gdx/Gdx;->files:Lcom/badlogic/gdx/Files;\n"
        head, present, tail = body.partition(start)
        old, label, end = tail.partition("    :cond_2b\n")
        if not present or not label or "Files;->internal(" not in old or "Files;->local(" not in old:
            raise ValueError("省份增益剧本文件来源的代码结构不同")
        body = head + f"""    invoke-static {{v0}}, {OWNER}->provinceBuffFile({STRING})Lcom/badlogic/gdx/files/FileHandle;

    move-result-object v1

    if-eqz v1, :cond_73

""" + end
        return body

    return method(source, "loadScenarioBuffs()V", source_file)


def patch_saved_buffs(source):
    field = f"    sput-object v0, {P}PBManager;->sPinnedEditorTag:{STRING}\n"
    start = "    const/4 v0, 0x0\n\n"
    return method(source, "restore()V", lambda body: once(
        body, start + field, start + f"    sput-boolean v0, {P}PBManager;->bEditorActive:Z\n\n" + field,
    ))


def patch_index(source):
    return once(source, ".method private static readInfo(", ".method static readInfo(")


def patch(tree):
    transforms = {
        "Game": patch_game,
        "Save_GameData": lambda source: patch_save(source, "Save_GameData"),
        "Save_GameData_1": lambda source: patch_save(source, "Save_GameData_1"),
        "PartyElections": patch_opening,
        "Calendar398k": patch_official,
        "ScenarioIndex399s": patch_index,
        "PBManager": patch_province_buffs,
        "PBSaveData": patch_saved_buffs,
    }
    source = Path(tree) / PKG
    updates = {}
    for name, transform in transforms.items():
        path = source / (name + ".smali")
        updates[path] = transform(path.read_text(encoding="utf-8"))
    for path, text in updates.items():
        path.write_text(text, encoding="utf-8")
