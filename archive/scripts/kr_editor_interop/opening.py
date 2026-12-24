"""Keep scenario railway and opening caches bound to the selected generation."""

import re


PACKAGE = "Lage/of/civilizations2/jakowski/lukasz/"
GAME = PACKAGE + "Game;"
HELPER = PACKAGE + "ScenarioOpeningFiles;"
RAIL = PACKAGE + "Rail361;"
SCENARIO = PACKAGE + "Scenario_GameData;"
JSON = "Lcom/badlogic/gdx/utils/JsonValue;"


def replace_once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"无法定位唯一的剧本编辑修改点 {old}")
    return text.replace(old, new, 1)


def edit_method(text, signature, patch):
    pattern = re.compile(r"^\.method (?:[^\n ]+ )*" + re.escape(signature) + r"\n.*?^\.end method\n", re.M | re.S)
    result, count = pattern.subn(lambda match: patch(match.group()), text)
    if count != 1:
        raise ValueError(f"无法定位唯一的剧本编辑方法 {signature}")
    return result


def rail_scenario(method):
    if '"_RAIL.json"' not in method or "->clearScenarioRails(" not in method:
        raise ValueError("无法识别原开局铁路读取")
    return f""".method static scenario({SCENARIO})V
    .locals 4

    if-eqz p0, :done

    sget-object v0, {PACKAGE}CFG;->game:{GAME}

    invoke-virtual {{v0}}, {GAME}->getScenarioID()I

    move-result v1

    new-instance v2, {HELPER}

    const-string v3, "_RAIL.json"

    invoke-direct {{v2, v0, v1, v3}}, {HELPER}-><init>({GAME}ILjava/lang/String;)V

    :try_start
    invoke-virtual {{v2}}, {HELPER}->read(){JSON}

    move-result-object v1

    if-nez v1, :apply

    invoke-static {{v0}}, {RAIL}->clearScenarioRails({GAME})V

    goto :done

    :apply
    invoke-static {{v1}}, {RAIL}->apply({JSON})V
    :try_end
    .catch Ljava/lang/RuntimeException; {{:try_start .. :try_end}} :error

    goto :done

    :error
    move-exception v0

    new-instance v1, Ljava/lang/StringBuilder;

    const-string v2, "铁路数据未能读取 · "

    invoke-direct {{v1, v2}}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {{v1, v0}}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;

    move-result-object v1

    invoke-virtual {{v1}}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v1

    invoke-static {{v1}}, {PACKAGE}SystemEvents;->log(Ljava/lang/String;)V

    :done
    return-void
.end method
"""


def file_cache(text):
    text = replace_once(text, "# instance fields\n", """# static fields
.field private static volatile selection:Ljava/lang/Object;

# instance fields
.field private final selectionAtLoad:Ljava/lang/Object;

""")
    init = "invoke-direct {p0}, Ljava/lang/Object;-><init>()V"
    text = edit_method(
        text, f"<init>({GAME}ILjava/lang/String;)V",
        lambda body: replace_once(body, init, init + f"""

    sget-object v0, {HELPER}->selection:Ljava/lang/Object;

    iput-object v0, p0, {HELPER}->selectionAtLoad:Ljava/lang/Object;
"""),
    )
    text = edit_method(
        text, f"matches({GAME}I)Z",
        lambda body: replace_once(body, "    .registers 7\n", f"""    .registers 7

    sget-object v0, {HELPER}->selection:Ljava/lang/Object;

    iget-object v1, p0, {HELPER}->selectionAtLoad:Ljava/lang/Object;

    if-eq v0, v1, :same_selection

    const/4 v0, 0x0

    return v0

    :same_selection
"""),
    )
    return text + f"""

.method static refreshSelection()V
    .locals 1

    new-instance v0, Ljava/lang/Object;

    invoke-direct {{v0}}, Ljava/lang/Object;-><init>()V

    sput-object v0, {HELPER}->selection:Ljava/lang/Object;

    return-void
.end method
"""


def refresh_after_selection(method):
    return replace_once(
        method, f"    iput p1, p0, {GAME}->scenarioID:I\n",
        f"    iput p1, p0, {GAME}->scenarioID:I\n\n"
        f"    invoke-static {{}}, {HELPER}->refreshSelection()V\n",
    )


def refresh_when_opened(method):
    # Cold startup and warm loading reach this method only after successful file preflight.
    record_start = f"    invoke-static {{p0}}, {PACKAGE}CampaignIdentity399s;->recordStart({GAME})V"
    return replace_once(
        method, record_start,
        f"    invoke-static {{}}, {HELPER}->refreshSelection()V\n\n" + record_start,
    )


def apply(root):
    rail = root / "Rail361.smali"
    game = root / "Game.smali"
    helper = root / "ScenarioOpeningFiles.smali"
    rail_text = edit_method(rail.read_text(), f"scenario({SCENARIO})V", rail_scenario)
    game_text = edit_method(game.read_text(), "setScenarioID(I)V", refresh_after_selection)
    game_text = edit_method(
        game_text, f"loadPreparedScenario(Z{PACKAGE}ScenarioMapFiles$FillData;)V", refresh_when_opened,
    )
    helper_text = file_cache(helper.read_text())
    rail.write_text(rail_text)
    game.write_text(game_text)
    helper.write_text(helper_text)
