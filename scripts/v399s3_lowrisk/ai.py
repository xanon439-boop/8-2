from pathlib import Path
import re
import sys

PKG = "age/of/civilizations2/jakowski/lukasz"
C = "L" + PKG + "/"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"
OLD_CODE = f"""    invoke-virtual {{p1}}, {FILE}->readBytes()[B

    move-result-object p1

    invoke-static {{p1}}, {C}CFG;->deserialize([B)Ljava/lang/Object;

    move-result-object p1

    check-cast p1, {C}Save_GameData2;

    iget p1, p1, {C}Save_GameData2;->AI_AGGRESSIVNESS:F

    sput p1, {C}Game_Calendar;->AI_AGGRESSIVNESS:F"""
HELPER = f"""
.method static restoreAggressiveness({FILE}Z)Z
    .registers 6

    :try_start_p103
    invoke-virtual {{p0}}, {FILE}->type()Lcom/badlogic/gdx/Files$FileType;

    move-result-object v0

    sget-object v1, Lcom/badlogic/gdx/Files$FileType;->Local:Lcom/badlogic/gdx/Files$FileType;

    if-ne v0, v1, :asset_exists_p103

    invoke-static {{p0}}, {C}ScenarioIndex399s;->localExists({FILE})Z

    move-result v0

    if-eqz v0, :missing_p103

    invoke-static {{p0}}, {C}ScenarioIndex399s;->readableLocalFile({FILE})Ljava/io/File;

    move-result-object v0

    new-instance v1, {FILE}

    invoke-direct {{v1, v0}}, {FILE}-><init>(Ljava/io/File;)V

    goto :read_p103

    :asset_exists_p103
    invoke-virtual {{p0}}, {FILE}->exists()Z

    move-result v0

    if-eqz v0, :missing_p103

    move-object v1, p0

    :read_p103
    invoke-virtual {{v1}}, {FILE}->readBytes()[B

    move-result-object v0

    invoke-static {{v0}}, {C}CFG;->deserialize([B)Ljava/lang/Object;

    move-result-object v0

    instance-of v1, v0, {C}Save_GameData2;

    if-eqz v1, :invalid_p103

    check-cast v0, {C}Save_GameData2;

    iget v0, v0, {C}Save_GameData2;->AI_AGGRESSIVNESS:F

    invoke-static {{v0}}, Ljava/lang/Float;->isNaN(F)Z

    move-result v1

    if-nez v1, :invalid_p103

    invoke-static {{v0}}, Ljava/lang/Float;->isInfinite(F)Z

    move-result v1

    if-nez v1, :invalid_p103

    goto :apply_p103

    :missing_p103
    if-nez p1, :invalid_p103

    # Same default as Menu_Games.clickNewGame().
    const/4 v0, 0x0

    :apply_p103
    sput v0, {C}Game_Calendar;->AI_AGGRESSIVNESS:F

    const/4 v0, 0x1

    return v0

    :invalid_p103
    new-instance v0, Ljava/io/IOException;

    new-instance v1, Ljava/lang/StringBuilder;

    const-string v2, "Missing or invalid AI aggressiveness in "

    invoke-direct {{v1, v2}}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {{p0}}, {FILE}->path()Ljava/lang/String;

    move-result-object v2

    invoke-virtual {{v1, v2}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    invoke-virtual {{v1}}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v1

    invoke-direct {{v0, v1}}, Ljava/io/IOException;-><init>(Ljava/lang/String;)V
    :try_end_p103
    .catch Ljava/io/IOException; {{:try_start_p103 .. :try_end_p103}} :catch_p103
    .catch Ljava/lang/ClassNotFoundException; {{:try_start_p103 .. :try_end_p103}} :catch_p103
    .catch Ljava/lang/RuntimeException; {{:try_start_p103 .. :try_end_p103}} :catch_p103

    goto :error_p103

    :catch_p103
    move-exception v0

    :error_p103
    invoke-static {{v0}}, {C}SaveSafe;->loadError(Ljava/lang/Throwable;)V

    const/4 v0, 0x0

    return v0
.end method
"""


def replace_method(text, name, required):
    pat = rf"(?m)^\.method [^\n]*\b{re.escape(name)}\(I\)V\n"
    match = re.search(pat, text)
    if not match:
        raise ValueError(f"Missing {name}(I)V")
    end = text.index("\n.end method", match.end())
    body = text[match.start():end]
    if body.count(OLD_CODE) != 1:
        raise ValueError(f"{name}: expected exactly one compatible _2 read")
    code = f"""    const/4 v0, 0x{int(required)}

    invoke-static {{p1, v0}}, {C}SaveSafe;->restoreAggressiveness({FILE}Z)Z

    move-result v0

    if-nez v0, :settings_ready_p103

    const/4 v0, 0x0

    sput-object v0, {C}SaveManager;->saveTag:Ljava/lang/String;

    return-void

    :settings_ready_p103"""
    return text[:match.start()] + body.replace(OLD_CODE, code) + text[end:]


def patch(tree):
    package = Path(tree) / PKG
    game = package / "Game.smali"
    safe = package / "SaveSafe.smali"
    game_text = game.read_text()
    safe_text = safe.read_text()
    if "restoreAggressiveness(" in safe_text:
        raise ValueError("P1-03 helper already installed")
    game_text = replace_method(game_text, "loadSavedGame", False)
    game_text = replace_method(game_text, "loadSavedGame_NEW", True)
    game.write_text(game_text)
    safe.write_text(safe_text.rstrip() + "\n\n" + HELPER)


if __name__ == "__main__":
    patch(sys.argv[1])
