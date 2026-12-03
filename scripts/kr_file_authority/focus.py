"""Apply the selected scenario's enhanced focus file."""

from patch388 import P, method, once

AUTH = P + "ScenarioFocusAuthority;"
FOCUS = P + "FocusSource399s;"
TREES = P + "FocusTrees;"
ICONS = P + "FocusIcons399n;"
HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"
STRING = "Ljava/lang/String;"
JSON = "Lcom/badlogic/gdx/utils/JsonValue;"
MAP = "Ljava/util/Map;"
LEGACY = P + "FocusLegacy321;->nodes()Ljava/util/Map;"


def patch_install(body):
    body = once(body, "    .registers 9\n", "    .registers 10\n")
    body = once(
        body,
        "    move-result-object v0\n\n    .line 66",
        "    move-result-object v0\n\n    move-object v8, v0\n\n    .line 66",
    )
    body = once(body, "    .line 82\n    const-class v0", f"""    invoke-static {{v8, v1}}, {AUTH}->prepareLegacy({JSON}{MAP}){MAP}

    move-result-object v8

    .line 82
    const-class v0""")
    publication = f"    sput-object v1, {TREES}->TREES:{MAP}"
    return once(body, publication, f"    sput-object v8, {AUTH}->legacy:{MAP}\n\n{publication}")


def patch_source(text):
    text = method(text, f"install({STRING})V", patch_install)
    text = once(text, f".method private static value({JSON})Ljava/lang/Object;",
                f".method static value({JSON})Ljava/lang/Object;")
    signature = f"source(I){HANDLE}"
    text = method(text, signature, lambda body: once(body, "    .registers 3\n", f"""    .registers 3

    invoke-static {{}}, {AUTH}->authoritative()Z

    move-result v0

    if-eqz v0, :focus_global_source

    if-nez p0, :focus_no_source

    invoke-static {{}}, {AUTH}->focusFile(){HANDLE}

    move-result-object p0

    return-object p0

    :focus_no_source
    const/4 p0, 0x0

    return-object p0

    :focus_global_source
"""))
    return method(text, "load()V", patch_load_source)


def patch_load_source(body):
    body = once(body, "    .registers 3\n", f"""    .registers 4

    invoke-static {{}}, {AUTH}->load()Z

    move-result v0

    if-eqz v0, :focus_global_load

    return-void

    :focus_global_load
""")
    body = once(body, "    :catch_60\n    move-exception v1\n", f"""    :catch_60
    move-exception v1

    invoke-virtual {{v1}}, Ljava/lang/RuntimeException;->getMessage(){STRING}

    move-result-object v3
""")
    message = r'    const-string v1, " focuses.json \u8bfb\u53d6\u6216\u683c\u5f0f\u9519\u8bef"'
    append = message + f"\n\n    invoke-virtual {{v2, v1}}, Ljava/lang/StringBuilder;->append({STRING})Ljava/lang/StringBuilder;"
    return once(body, append + "\n\n    move-result-object v1", f"""{append}

    if-eqz v3, :focus_shared_warning

    const-string v1, "："

    invoke-virtual {{v2, v1}}, Ljava/lang/StringBuilder;->append({STRING})Ljava/lang/StringBuilder;

    invoke-virtual {{v2, v3}}, Ljava/lang/StringBuilder;->append({STRING})Ljava/lang/StringBuilder;

    :focus_shared_warning
    move-object v1, v2""")


def patch_trees(text):
    loaded = f"    sget-boolean v1, {TREES}->loaded:Z"
    text = method(text, "ensureLoaded()V", lambda body: once(body, loaded, f"""    invoke-static {{}}, {AUTH}->refreshSelection()Z

    move-result v1

    if-eqz v1, :focus_same_source

    const/4 v1, 0x0

    sput-boolean v1, {TREES}->loaded:Z

    invoke-static {{}}, {FOCUS}->clearGoodFile()V

    invoke-static {{}}, {P}FocusPresentation392;->reload()V

    :focus_same_source
{loaded}"""))
    return method(text, "reload()V", lambda body: once(
        body, "    :try_start_4\n", f"    :try_start_4\n    invoke-static {{}}, {AUTH}->invalidate()V\n\n",
    ))


def patch_icons(text):
    return method(text, f"texture(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)Lcom/badlogic/gdx/graphics/Texture;",
                  lambda body: once(body, f"""    sget-object v3, Lcom/badlogic/gdx/Gdx;->files:Lcom/badlogic/gdx/Files;

    iget-object v4, p0, {ICONS}->path:{STRING}

    invoke-interface {{v3, v4}}, Lcom/badlogic/gdx/Files;->internal({STRING}){HANDLE}

    move-result-object v4
""", f"""    iget-object v4, p0, {ICONS}->path:{STRING}

    invoke-static {{v4}}, {AUTH}->imageFile({STRING}){HANDLE}

    move-result-object v4

    if-eqz v4, :focus_icon_missing
""").replace("    sget-object v1, " + ICONS + "->missing:Ljava/util/Set;", "    :focus_icon_missing\n    sget-object v1, " + ICONS + "->missing:Ljava/util/Set;", 1))


def patch_stats(text):
    text = method(text, f"source(){STRING}", lambda body: once(body, "    .registers 5\n", f"""    .registers 5

    invoke-static {{}}, {TREES}->ensureLoaded()V

    invoke-static {{}}, {AUTH}->authoritative()Z

    move-result v0

    if-eqz v0, :focus_global_audit

    invoke-static {{}}, {AUTH}->read(){STRING}

    move-result-object v0

    return-object v0

    :focus_global_audit
"""))
    signature = "lambda$4(" + P + "Stats398e$Session;" + STRING * 6 + "I)V"
    return method(text, signature, lambda body: once(body, f"""    sget-object p2, Lcom/badlogic/gdx/Gdx;->files:Lcom/badlogic/gdx/Files;

    const-string p3, "AoC2_Frontline/focuses.json"

    invoke-interface {{p2, p3}}, Lcom/badlogic/gdx/Files;->external({STRING}){HANDLE}

    move-result-object p2
""", f"""    invoke-static {{}}, {AUTH}->editableFile(){HANDLE}

    move-result-object p2

    if-nez p2, :focus_write_file

    const-string p0, "内置剧本的国策文件为只读，请从本地剧本编辑"

    invoke-static {{p0}}, {P}SeaMap;->note({STRING})V

    return-void

    :focus_write_file
""").replace(
        '    const-string p0, "\\u672a\\u80fd\\u66f4\\u65b0\\u5171\\u4eab\\u56fd\\u7b56\\u6587\\u4ef6\\uff0c\\u8bf7\\u590d\\u5236 AoC2_Frontline/focuses.json"',
        '    const-string p0, "未能更新当前国策文件，请确认文件可写"',
        1,
    ))


def patch_author(text):
    signature = f"spec({STRING}){P}EventData$Spec;"
    return method(text, signature, lambda body: once(
        body, "    .registers 12\n", f"    .registers 12\n\n    invoke-static {{}}, {TREES}->ensureLoaded()V\n",
    ))


def patch_clock(text):
    previous = f"previousTree({STRING}{STRING})Ljava/util/List;"
    text = method(text, previous, lambda body: once(
        once(body, LEGACY, f"{AUTH}->legacyNodes()Ljava/util/Map;"),
        '    :cond_4\n    const-string v1, "any"',
        f'''    :cond_4
    invoke-static {{}}, {AUTH}->authoritative()Z

    move-result v1

    if-nez v1, :cond_11

    const-string v1, "any"''',
    ))
    text = method(text, previous, lambda body: once(
        body, '    :cond_3a\n    const-string p1, "jap"',
        f'''    :cond_3a
    invoke-static {{}}, {AUTH}->authoritative()Z

    move-result v1

    if-nez v1, :cond_54

    const-string p1, "jap"''',
    ))
    return method(text, f"select(I{STRING})Ljava/util/List;", lambda body: once(
        body, "    if-eqz v2, :cond_13\n\n    goto/16 :goto_c7",
        f"""    if-eqz v2, :cond_13

    invoke-static {{}}, {AUTH}->authoritative()Z

    move-result v2

    if-eqz v2, :goto_c7

    return-object v0""",
    ))


def patch_session(text):
    instruction = f"    sput-object v0, {TREES}->sessionGame:Ljava/lang/Object;"
    return method(text, "invalidateCountryCaches()V", lambda body: once(
        body, instruction, instruction + f"\n\n    invoke-static {{}}, {AUTH}->invalidate()V",
    ))


def clear_good_file(text):
    return text + f"""
.method static clearGoodFile()V
    .registers 1

    const/4 v0, 0x0

    sput-boolean v0, {FOCUS}->hasGoodFile:Z

    sput-object v0, {FOCUS}->activeText:{STRING}

    return-void
.end method
"""


def apply(root):
    patches = {
        "FocusSource399s": lambda text: clear_good_file(patch_source(text)),
        "FocusTrees": patch_trees,
        "FocusIcons399n": patch_icons,
        "Stats398eFocus": patch_stats,
        "CampaignSession": patch_session,
        "Author398h": patch_author,
        "FocusClock391": patch_clock,
        "Focus321": patch_legacy,
    }
    modified = {}
    for name, patch in patches.items():
        path = root / (name + ".smali")
        original = path.read_text(encoding="utf-8")
        updated = patch(original)
        if updated == original:
            raise ValueError(f"未找到国策修改点：{name}")
        modified[path] = updated
    for path, updated in modified.items():
        path.write_text(updated, encoding="utf-8")
    (root / "FocusLegacy321.smali").unlink()


def patch_legacy(text):
    if text.count(LEGACY) != 2:
        raise ValueError("无法定位两个旧国策兼容入口")
    return text.replace(LEGACY, f"{AUTH}->legacyNodes()Ljava/util/Map;")
