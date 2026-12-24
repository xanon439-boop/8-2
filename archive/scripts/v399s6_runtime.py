"""Preflight complete saved campaigns and pin scenario politics to each campaign."""

from pathlib import Path
import re

from patch388 import P, PKG, method, once

SOURCES = (
    "src/v399s3-critical/identity/CampaignIdentity399s.java",
    "src/v399s3-critical/identity/CampaignRules399s.java",
    "src/v399s3-critical/identity/CampaignSaveRead399s.java",
    "src/v399s3-critical/identity/ScenarioNativeMission399s.java",
    "src/v399s3-file-authority/opening/ScenarioOpeningFiles.java",
    "src/v399s4/authority/ScenarioCatalogs399s.java",
    "src/v399s3-editor-interop/exchange/ScenarioStudioImport.java",
    "src/v399s3-editor-interop/exchange/ScenarioStudioData.java",
)

GAME = P + "Game;"
MENU = P + "Game_NewGame;"
IDENTITY = P + "CampaignIdentity399s;->"
RULES = P + "CampaignRules399s;"
READER = P + "CampaignSaveRead399s;->"
HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"
OBJECT = "Ljava/lang/Object;"
STRING = "Ljava/lang/String;"
FILL = P + "ScenarioMapFiles$FillData;"


def payload_reads(body, expected):
    pattern = (
        rf"    invoke-virtual \{{(v\d+)\}}, {re.escape(HANDLE)}->readBytes\(\)\[B\n\n"
        rf"    move-result-object \1\n\n"
        rf"    invoke-static \{{\1\}}, {re.escape(P)}CFG;->deserialize\(\[B\){re.escape(OBJECT)}"
    )
    body, count = re.subn(pattern, rf"    invoke-static {{\1}}, {READER}take({HANDLE}){OBJECT}", body)
    if count != expected:
        raise ValueError(f"存档载入使用了 {count} 处结构匹配的解析，应为 {expected} 处")
    return body


def tags(body, handle, register):
    return once(body, f"""    invoke-virtual {{{handle}, {register}}}, {HANDLE}->readString({STRING}){STRING}

    move-result-object {handle}

    const-string {register}, ";"

    invoke-virtual {{{handle}, {register}}}, {STRING}->split({STRING})[{STRING}

    move-result-object {handle}""", f"""    invoke-static {{}}, {READER}tags()[{STRING}

    move-result-object {handle}""")


def prepared_legacy(body):
    data = P + "Save_GameData;"
    body = body.replace(".method public final loadSavedGame(I)V", ".method final applyLegacySave399s(I)V", 1)
    body = tags(body, "v2", "v3")
    for register in ("v3", "v0"):
        body = once(body, f"""    invoke-virtual {{{register}}}, {HANDLE}->exists()Z

    move-result {register}

    if-nez {register}, :cond_613

""", "")
    body = once(body, f"""    :cond_613
    :try_start_613
    invoke-virtual {{p0, p1}}, {GAME}->loadSavedGame_NEW(I)V
    :try_end_616
    .catch Lcom/badlogic/gdx/utils/GdxRuntimeException; {{:try_start_613 .. :try_end_616}} :catch_39
    .catch Ljava/lang/ClassNotFoundException; {{:try_start_613 .. :try_end_616}} :catch_36
    .catch Ljava/io/IOException; {{:try_start_613 .. :try_end_616}} :catch_33
    .catch Ljava/lang/IndexOutOfBoundsException; {{:try_start_613 .. :try_end_616}} :catch_30

    return-void

""", "")
    body = payload_reads(body, 4)
    body = once(body, f"    invoke-static {{p0, v0}}, {IDENTITY}restore({GAME}{data})V",
                f"    invoke-static {{p0}}, {READER}installIdentity({GAME})V")
    return body + wrapper("loadSavedGame", False)


def prepared_split(body):
    header = P + "Save_GameData_1;"
    provinces = P + "Save_GameData_4;"
    body = body.replace(".method public final loadSavedGame_NEW(I)V", ".method final applySplitSave399s(I)V", 1)
    body = tags(body, "v0", "v1")
    body = once(body, f"""    invoke-virtual {{v3}}, {HANDLE}->exists()Z

    move-result v5

    if-eqz v5, :cond_245

""", "")
    body = payload_reads(body, 14)
    body = once(body, f"""    invoke-static {{p0, v1, v10}}, {IDENTITY}restore({GAME}{header}{HANDLE}){provinces}

    move-result-object v10""", f"""    invoke-static {{p0}}, {READER}installIdentity({GAME})V

    invoke-static {{}}, {READER}takeProvinces(){provinces}

    move-result-object v10""")
    return body + wrapper("loadSavedGame_NEW", True)


def wrapper(name, split):
    return f"""

.method public final {name}(I)V
    .registers 3

    const/4 v0, {int(split):#x}

    invoke-static {{p0, p1, v0}}, {READER}load({GAME}IZ)V

    return-void
.end method"""


def patch_game(source):
    source = method(source, "loadSavedGame(I)V", prepared_legacy)
    source = method(source, "loadSavedGame_NEW(I)V", prepared_split)
    save_aggression = f"{P}SaveSafe;->restoreAggressiveness({HANDLE}Z)Z"
    if source.count(save_aggression) != 2:
        raise ValueError("预期两种存档载入格式恢复 AI 好战度")
    source = source.replace(save_aggression, f"{READER}applyAggressiveness({HANDLE}Z)Z")
    source = method(source, f"loadPreparedScenario(Z{FILL})V", lambda body: once(
        body, f"    invoke-static {{p0}}, {IDENTITY}recordStart({GAME})V\n\n", ""))
    source = method(source, "loadStartupScenario(Z)V", lambda body: once(
        body, f"    invoke-direct {{p0, p1, v0}}, {GAME}->loadPreparedScenario(Z{FILL})V",
        f"""    invoke-static {{p0}}, {IDENTITY}start({GAME})V

    invoke-direct {{p0, p1, v0}}, {GAME}->loadPreparedScenario(Z{FILL})V"""))
    return method(source, "tryLoadScenario(Z)Z", lambda body: once(
        once(body, "    .registers 3\n", "    .registers 4\n"),
        "    if-nez v0, :cond_d\n\n",
        f"""    if-eqz v0, :keep_previous_scenario

    invoke-static {{p0}}, {IDENTITY}recordStart({GAME})Z

    move-result v1

    if-nez v1, :cond_d

    :keep_previous_scenario
"""))


def patch_menu(source):
    return method(source, "loadGame(I)V", lambda body: once(
        body, ".method protected final loadGame(I)V", ".method final applyLoadedGame399s(I)V") + f"""

.method protected final loadGame(I)V
    .registers 2

    invoke-static {{p0, p1}}, {READER}open({MENU}I)V

    return-void
.end method""")


def patch_save(source):
    layout = f".field scenarioLayout399s:{STRING}\n"
    return once(source, layout, layout + f"\n.field scenarioRules399s:{RULES}\n")


def patch_focus_review(source):
    file = "Ljava/io/File;"
    signature = "lambda$4(" + P + "Stats398e$Session;" + STRING * 6 + "I)V"
    return method(source, signature, lambda body: once(
        once(body, f"    invoke-virtual {{p3, p2}}, {file}->renameTo({file})Z",
             f"    invoke-static {{p3, p2, p5}}, {P}ScenarioStudioImport;->replaceReviewedFocus({file}{file}{STRING})Z"),
        r'    const-string p0, "\u672a\u80fd\u66f4\u65b0\u5171\u4eab\u56fd\u7b56\u6587\u4ef6\uff0c\u8bf7\u590d\u67e5 AoC2_Frontline/focuses.json"',
        '    const-string p0, "未能更新国策文件，请重新打开剧本或核对国策文件。"'))


def apply(tree):
    package = Path(tree) / PKG
    for class_name, patch in (
        ("Game", patch_game), ("Game_NewGame", patch_menu),
        ("Save_GameData", patch_save), ("Save_GameData_1", patch_save),
        ("Stats398eFocus", patch_focus_review),
    ):
        path = package / (class_name + ".smali")
        path.write_text(patch(path.read_text(encoding="utf-8")), encoding="utf-8")
