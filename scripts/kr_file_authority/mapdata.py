"""Use the selected scenario files for province owners, resources and opening hubs."""

from pathlib import Path
import re

from patch388 import P, method, once

SOURCE = Path(__file__).resolve().parents[2] / "src/v399s3-file-authority/mapdata"
GAME = P + "Game;"
SCENARIOS = P + "Game_Scenarios;"
DATA = P + "Scenario_GameData;"
OWNER_DATA = P + "Scenario_GameData_Province2;"
FILES = P + "ScenarioMapFiles;"
FILL = P + "ScenarioMapFiles$FillData;"
IDENTITY = P + "CampaignIdentity399s$Identity;"
HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"
LIST = "Ljava/util/List;"
MAP = "Ljava/util/Map;"
RESOURCE = P + "ResourceDeposits;"
FLAG = GAME + "->resourceScenarioSource:Z"


def java_sources():
    return sorted(SOURCE.glob("*.java"))


def patch_load(body):
    body = once(body, f"loadCivilizations(Z){LIST}\n    .registers 25", f"loadCivilizations(Z{FILL}){LIST}\n    .registers 26")
    annotation_start = body.index("    .annotation system Ldalvik/annotation/Signature;")
    annotation_end = body.index("    .end annotation\n", annotation_start) + len("    .end annotation\n")
    signature = body[annotation_start:annotation_end]
    body = once(body, signature, once(signature, '"(Z)"', f'"(Z{FILL})"'))
    start = f"    iget-object v6, v0, {SCENARIOS}->isInternal:{LIST}"
    end = f"    invoke-static {{v6}}, {P}HubSupply;->stage({DATA})V"
    begin = body.index(start)
    finish = body.index(end, begin)
    separators = [line for line in body[begin:finish].splitlines()
                  if line.strip() == 'const-string v10, "/"']
    if len(separators) != 1:
        raise ValueError("无法唯一定位文明文件路径使用的分隔符寄存器")
    separator = separators[0]
    body = body[:begin] + f"""{separator}

    move-object/from16 v7, p2

    :try_start_15d
    iget-object v6, v7, {FILL}->main:{DATA}

    iget-object v7, v7, {FILL}->owners:{LIST}

""" + body[finish:]
    load = (f"    invoke-static {{v7, v6}}, {P}KrScenarioOwners;->readOwners({HANDLE}{DATA}){LIST}\n\n"
            "    move-result-object v3")
    body = once(body, load, "    move-object v3, v7")
    # Capitals are assigned to civs as metadata. Only the _PD file assigns province ownership.
    start = f"    :goto_498\n    invoke-interface {{v4, v5}}, {LIST}->get(I)Ljava/lang/Object;"
    end = "    :cond_4b7\n    move v8, v5"
    begin = body.index(start)
    finish = body.index(end, begin)
    body = body[:begin] + "    :goto_498\n" + body[finish + len("    :cond_4b7\n"):]
    return f""".method protected final loadCivilizations(Z){LIST}
    .registers 4
{signature}

    sget-object v0, {P}CFG;->game:{GAME}

    invoke-static {{v0, p0}}, {FILES}->loadSelected({GAME}{SCENARIOS}){FILL}

    move-result-object v0

    if-nez v0, :scenario_map_files_ready

    invoke-static {{}}, Ljava/util/Collections;->emptyList(){LIST}

    move-result-object v0

    return-object v0

    :scenario_map_files_ready
    invoke-virtual {{p0, p1, v0}}, {SCENARIOS}->loadCivilizations(Z{FILL}){LIST}

    move-result-object v0

    return-object v0
.end method

""" + body


def patch_fill(body):
    body = body.replace(P + "KrScenarioOwners", P + "ScenarioMapFiles")
    return once(body, f"    invoke-static {{p0}}, {FILES}->readFill({SCENARIOS}){FILL}\n\n    move-result-object v7\n",
                f"""    sget-object v7, {P}CFG;->game:{GAME}

    invoke-static {{v7, p0}}, {FILES}->loadFill({GAME}{SCENARIOS}){FILL}

    move-result-object v7

    if-nez v7, :scenario_map_fill_ready

    const/4 v0, 0x0

    sput-boolean v0, {P}CFG;->FILL_THE_MAP:Z

    return-void

    :scenario_map_fill_ready
""")


def patch_game_load(body):
    body = once(body, "loadScenario(Z)V\n    .registers 10\n", f"""loadScenario(Z)V
    .registers 2

    invoke-virtual {{p0, p1}}, {GAME}->tryLoadScenario(Z)Z

    return-void
.end method

.method public final tryLoadScenario(Z)Z
    .registers 3

    iget-object v0, p0, {GAME}->gameScenarios:{SCENARIOS}

    invoke-static {{p0, v0}}, {FILES}->loadSelected({GAME}{SCENARIOS}){FILL}

    move-result-object v0

    if-nez v0, :scenario_map_files_ready

    invoke-static {{p0}}, {FILES}->restoreSelectedRow({GAME})V

    const/4 v0, 0x0

    return v0

    :scenario_map_files_ready

    invoke-direct {{p0, p1, v0}}, {GAME}->loadPreparedScenario(Z{FILL})V

    const/4 v0, 0x1

    return v0
.end method

.method final loadStartupScenario(Z)V
    .registers 3

    iget-object v0, p0, {GAME}->gameScenarios:{SCENARIOS}

    invoke-static {{p0, v0}}, {FILES}->loadStartupSelected({GAME}{SCENARIOS}){FILL}

    move-result-object v0

    invoke-direct {{p0, p1, v0}}, {GAME}->loadPreparedScenario(Z{FILL})V

    return-void
.end method

.method private final loadPreparedScenario(Z{FILL})V
    .registers 11
""")
    body = once(body, f"    invoke-virtual {{v0, p1}}, {SCENARIOS}->loadCivilizations(Z){LIST}",
                f"    invoke-virtual {{v0, p1, p2}}, {SCENARIOS}->loadCivilizations(Z{FILL}){LIST}")
    tail = "    return-void\n.end method"
    position = body.rindex(tail)
    return body[:position] + f"""    invoke-static {{p0}}, {FILES}->rememberLoaded({GAME})V

    return-void
.end method"""


LOAD_CALL = re.compile(r"^    invoke-virtual \{([vp]\d+), ([vp]\d+)\}, "
                       + re.escape(GAME + "->loadScenario(Z)V") + r"$", re.M)


def guard_callers(root):
    startup = root / "Menu_InitGame.smali"
    edit(startup, lambda source: method(source, "loadAssets()V", lambda body: once(
        body, f"    invoke-virtual {{v7, v8}}, {GAME}->loadScenario(Z)V",
        f"    invoke-virtual {{v7, v8}}, {GAME}->loadStartupScenario(Z)V")))
    main_menu = {"Menu_LoadMap", "Menu_Load_GeneratePreDefinedBorders"}
    for path in sorted(root.glob("*.smali")):
        before = path.read_text(encoding="utf-8")
        if not LOAD_CALL.search(before):
            continue
        occurrence = 0

        def guard(call):
            nonlocal occurrence
            occurrence += 1
            # Each original receiver is dead immediately after the void call.
            receiver, flag = call.groups()
            exit_action = "    return-void\n"
            if path.stem in main_menu:
                exit_action = f"    invoke-static {{}}, {FILES}->returnToMainMenu()V\n\n" + exit_action
            if path.stem == "Menu_Load_GeneratePreDefinedBorders" and occurrence == 1:
                exit_action = ("    const/4 v1, 0x1\n\n"
                               f"    iput-boolean v1, p0, {P}{path.stem};->scenarioMapRejected:Z\n")
            success = f":scenario_map_load_ready_{occurrence}"
            return (f"    invoke-virtual {{{receiver}, {flag}}}, {GAME}->tryLoadScenario(Z)Z\n\n"
                    f"    move-result {receiver}\n\n    if-nez {receiver}, {success}\n\n"
                    f"{exit_action}\n    {success}")

        source = LOAD_CALL.sub(guard, before)
        if path.stem == "Menu_Load_GeneratePreDefinedBorders":
            source = once(source, "# direct methods\n", "# instance fields\n.field private scenarioMapRejected:Z\n\n\n# direct methods\n")
            source = method(source, "loadData()V", lambda body: once(body, "    .registers 5\n", f"""    .registers 5

    iget-boolean v0, p0, {P}{path.stem};->scenarioMapRejected:Z

    if-eqz v0, :scenario_map_initial_load_ok

    invoke-static {{}}, {FILES}->returnToMainMenu()V

    return-void

    :scenario_map_initial_load_ok
"""))
        path.write_text(source, encoding="utf-8")


def patch_hubs(body):
    original = f"    iget-object v1, p0, {DATA}->supplyHubs:{MAP}\n"
    body = once(body, original, f"    invoke-static {{v0, p0}}, {FILES}->hubs({GAME}{DATA}){MAP}\n\n    move-result-object v1\n")
    body = once(body, "    :cond_c\n    new-instance v1, Ljava/util/ArrayList;",
                "    :cond_c\n    move-object p0, v1\n\n    new-instance v1, Ljava/util/ArrayList;")
    return once(body, f"    iget-object p0, p0, {DATA}->supplyHubs:{MAP}\n\n", "")


def patch_resource_source(body):
    signature = f"    iget-object v2, p0, {DATA}->depositsMapKey:Ljava/lang/String;\n"
    body = once(body, signature, signature + f"""
    if-eqz v1, :scenario_resource_signature_ready

    invoke-static {{v0, v2}}, {FILES}->resourceSignature({GAME}Ljava/lang/String;)Ljava/lang/String;

    move-result-object v2

    :scenario_resource_signature_ready
""")
    stage = f"    invoke-static {{v0, v1, v2}}, {RESOURCE}->stage({GAME}{MAP}Ljava/lang/String;)V\n"
    return once(body, stage, stage + f"\n    const/4 v1, 0x1\n\n    iput-boolean v1, v0, {FLAG}\n")


def edit(path, transform):
    before = path.read_text(encoding="utf-8")
    path.write_text(transform(before), encoding="utf-8")


def remember_world(source):
    def remember(body):
        return once(body, "    return-void\n.end method", f"    invoke-static {{p0}}, {FILES}->rememberLoaded({GAME})V\n\n"
                    "    return-void\n.end method")

    for signature in ("loadSavedGame(I)V", "loadSavedGame_NEW(I)V", "loadScenario_RandomGame()V"):
        source = method(source, signature, remember)
    return source


def apply(root):
    root = Path(root)
    edit(root / "Game_Scenarios.smali", lambda source: method(
        method(source, f"loadCivilizations(Z){LIST}", patch_load), "enableFillTheMap()V", patch_fill))
    edit(root / "Game.smali", lambda source: remember_world(method(once(
        once(source, f"    invoke-static {{v7, v6}}, {P}KrScenarioOwners;->markEdited({HANDLE}{OWNER_DATA})V\n\n", ""),
        ".field transient resourceReviewRequired:Z\n", ".field transient resourceReviewRequired:Z\n\n"
        ".field transient resourceScenarioSource:Z\n\n"
        ".field transient scenarioMapLoadedPath:Ljava/lang/String;\n\n"
        ".field transient scenarioMapLoadedProvinces:I\n\n"
        ".field transient scenarioMapLoadedRow:I\n\n"
        ".field transient scenarioMapLoadedTag:Ljava/lang/String;\n\n"
        f".field transient scenarioMapLoadedIdentity:{IDENTITY}\n"), "loadScenario(Z)V", patch_game_load)))
    edit(root / "HubSupply.smali", lambda source: once(
        source, f"    invoke-static {{p0}}, {P}KaissreichOpening;->prepare({DATA})V\n\n", ""))
    edit(root / "ScenarioChanges.smali", lambda source: method(source, f"restore({DATA})V", patch_hubs))
    edit(root / "ResourceDeposits.smali", lambda source: method(
        method(method(source, f"restoreScenario({DATA})V", patch_resource_source),
               f"stage({GAME}{MAP}Ljava/lang/String;)V", lambda body: once(
                   body, f"    iput-boolean p2, p0, {GAME}->resourceReviewRequired:Z\n",
                   f"    iput-boolean p2, p0, {GAME}->resourceReviewRequired:Z\n\n    iput-boolean p2, p0, {FLAG}\n")),
        f"clearForScenario({GAME})V", lambda body: once(
            body, f"    iput-boolean v1, p0, {GAME}->resourceReviewRequired:Z\n",
            f"    iput-boolean v1, p0, {GAME}->resourceReviewRequired:Z\n\n    iput-boolean v1, p0, {FLAG}\n")))
    guard_callers(root)
    for name in ("KrScenarioOwners*.smali", "KrOwnerAuthorData.smali", "EarthResourcePairs399s.smali",
                 "KaissreichOpening*.smali"):
        for path in root.glob(name):
            path.unlink()
