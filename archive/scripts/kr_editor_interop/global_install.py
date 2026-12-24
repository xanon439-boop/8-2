"""Synchronize workbench APK resource changes before the native asset readers run."""

from patch388 import P, method, once

INSTALL = P + "GlobalStudioInstall;"
FILES = "Lcom/badlogic/gdx/Files;"
HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"


def edit(path, signature, transform):
    source = path.read_text(encoding="utf-8")
    path.write_text(method(source, signature, transform), encoding="utf-8")


def before_config(body):
    anchor = f"    invoke-static {{}}, {P}ConfigINI;->readConfig()V"
    return once(body, anchor, f"    invoke-static {{}}, {INSTALL}->startup()V\n\n" + anchor)


def custom_civilizations(body):
    calls = {
        "v3, v4",
        "v9, v13",
    }
    for registers in sorted(calls):
        call = f"    invoke-interface {{{registers}}}, {FILES}->local(Ljava/lang/String;){HANDLE}"
        body = once(body, call,
                    f"    invoke-static {{{registers}}}, {INSTALL}->customCivilization({FILES}Ljava/lang/String;){HANDLE}")
    return body


def apply(root):
    edit(root / "AoCGame.smali", "create()V", before_config)
    edit(root / "Menu_Editor_Civilizations.smali", "<init>()V", custom_civilizations)
