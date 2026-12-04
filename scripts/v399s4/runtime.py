"""Patch save entry points and keep their serialized map identity fields."""

from patch388 import P, method, once


SOURCES = [
    "src/v399s3-editor-interop/exchange/GlobalStudioInstall.java",
    "src/v399s3-editor-interop/transaction/ScenarioGeneration399s.java",
    "src/v399s3-file-authority/mapdata/ScenarioMapFiles.java",
    "src/v399s3-critical/identity/CampaignIdentity399s.java",
]

GAME = P + "Game;"
IDENTITY = P + "CampaignIdentity399s;"
MONOLITH = P + "Save_GameData;"
HEADER = P + "Save_GameData_1;"
PROVINCES = P + "Save_GameData_4;"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"


def after_map_preflight(body):
    resets = "".join(f"    invoke-static {{}}, {P}{owner};->{name}()V\n\n" for owner, name in (
        ("PhaseSettlement", "reset"),
        ("EditorMapPicker", "reset"),
        ("DiplomaticIntel", "reset"),
        ("DivisionFeedback", "clearPreview"),
    ))
    body = once(body, resets, "")
    failure = f"    invoke-static {{p1}}, {P}SaveSafe;->loadError(Ljava/lang/Throwable;)V"
    skip = f"""    invoke-static {{p1}}, {IDENTITY}->reportLoadFailure(Ljava/lang/Throwable;)Z

    move-result v0

    if-eqz v0, :clear_failed_save_tag

    return-void

    :clear_failed_save_tag"""
    return once(body, failure, skip)


def preload_split_provinces(body):
    body = after_map_preflight(body)
    body = once(body, "    .registers 12\n", "    .registers 13\n")
    decode_header = f"    invoke-virtual {{v1}}, {FILE}->readBytes()[B\n"
    body = once(body, "    :goto_cb\n" + decode_header,
                "    :goto_cb\n    move-object v10, v1\n\n" + decode_header)
    old_restore = f"    invoke-static {{p0, v1}}, {IDENTITY}->restore({GAME}{HEADER})V"
    body = once(body, old_restore, f"""    invoke-static {{p0, v1, v10}}, {IDENTITY}->restore({GAME}{HEADER}{FILE}){PROVINCES}

    move-result-object v10""")

    start = body.index("    :cond_452\n")
    first_try_end = body.index("    :try_end_456\n", start)
    next_try_start = body.index("    :try_start_45a\n", first_try_end) + len("    :try_start_45a\n")
    finish = body.index(f"    check-cast v3, {PROVINCES}\n", next_try_start) + len(f"    check-cast v3, {PROVINCES}\n")
    catches = body[first_try_end:next_try_start]
    catches = once(catches, '    const-string v5, "_4"\n\n    if-eqz v3, :cond_484\n\n', "")
    return body[:start] + "    :cond_452\n" + catches + "    move-object v3, v10\n" + body[finish:]


def apply(root):
    game = root / "Game.smali"
    source = once(game.read_text(encoding="utf-8"), ".field transient scenarioMapLoadedRow:I\n",
                  ".field transient scenarioMapLoadedSource:I\n")
    source = method(source, "loadSavedGame(I)V", after_map_preflight)
    source = method(source, "loadSavedGame_NEW(I)V", preload_split_provinces)
    game.write_text(source, encoding="utf-8")

    anchor = ".field scenarioMap399s:Ljava/lang/String;\n"
    fields = anchor + "\n.field scenarioLayout399s:Ljava/lang/String;\n\n.field scenarioProvinceCount399s:I\n"
    for name in ("Save_GameData", "Save_GameData_1"):
        save = root / (name + ".smali")
        source = save.read_text(encoding="utf-8")
        if ".field private static final serialVersionUID:J\n" not in source:
            raise ValueError("存档类型缺少固定序列版本 " + name)
        save.write_text(once(source, anchor, fields), encoding="utf-8")
