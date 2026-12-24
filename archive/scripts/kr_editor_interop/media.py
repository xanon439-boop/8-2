"""Route workbench media through the selected scenario's file source."""

import re
from pathlib import Path

from .opening import PACKAGE, edit_method, replace_once


HELPER = PACKAGE + "ScenarioStudioMedia;"
FILES = "Lcom/badlogic/gdx/Files;"
HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"
STRING = "Ljava/lang/String;"
FILE_METHOD = f"({STRING}){HANDLE}"
MEDIA_METHOD = f"({FILES}{STRING}){HANDLE}"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def java_sources():
    return sorted((Path(__file__).resolve().parents[2] / "src/v399s3-editor-interop/media").glob("*.java"))


def routing(body, operation, method):
    anchor = rf"invoke-interface (\{{[^\n]+\}}), {re.escape(FILES)}->{operation}{re.escape(FILE_METHOD)}"
    output, count = re.subn(anchor, rf"invoke-static \1, {HELPER}->{method}{MEDIA_METHOD}", body)
    if not count:
        raise ValueError(f"无法定位素材读取 {operation}")
    return output


def leader_archive(body):
    marker = "    .line 28\n"
    loading = "    .line 33\n"
    head, before, old = body.partition(marker)
    discarded, after, tail = old.partition(loading)
    if not before or not after or "->readLocalFiles()" not in discarded:
        raise ValueError("无法定位领导人档案的原读取")
    return head + f"""    invoke-static {{p0}}, {HELPER}->leaderFile{FILE_METHOD}

    move-result-object v0

""" + tail.replace("    :cond_28\n", "", 1)


def leader_editor(text):
    lookup = f"leaderFile{FILE_METHOD}"
    body = f""".method static {lookup}
    .locals 1

    invoke-static {{p0}}, {HELPER}->{lookup}

    move-result-object v0

    return-object v0
.end method
"""
    text = edit_method(text, lookup, lambda _: body)
    def append_names(method):
        return replace_once(method, "    :cond_2d\n", f"""    :cond_2d
    invoke-static {{}}, {HELPER}->leaderDirectory(){HANDLE}

    move-result-object v1

    if-eqz v1, :after_studio_leaders

    invoke-static {{p0, v1}}, {PACKAGE}EventFiles399s;->collect(Ljava/util/Set;{HANDLE})V

    :after_studio_leaders
""")
    return edit_method(text, "names([Ljava/lang/String;)[Ljava/lang/String;", append_names)


def focus_file(body):
    begin = "    .registers 5\n"
    end = "    :cond_20\n"
    head, first, rest = body.partition(begin)
    old, after, tail = rest.partition(end)
    if not first or not after or "frontline/focuses/scenario/" not in old:
        raise ValueError("无法定位国策专属图片解析")
    return head + begin + f"""
    const/4 v1, 0x0

    invoke-static {{p0}}, {HELPER}->validFocusPath({STRING})Z

    move-result v0

    if-nez v0, :valid_studio_path

    return-object v1

    :valid_studio_path
    invoke-static {{p0}}, {HELPER}->focusOverride{FILE_METHOD}

    move-result-object v0

    if-eqz v0, :unscoped_focus_art

    return-object v0

    :unscoped_focus_art
    const-string v0, "frontline/focuses/scenario/"

    invoke-virtual {{p0, v0}}, {STRING}->startsWith({STRING})Z

    move-result v0

    if-eqz v0, :shared_focus_art

    invoke-static {{p0}}, {HELPER}->missingScenarioFocus{FILE_METHOD}

    move-result-object v0

    return-object v0

    :shared_focus_art
""" + tail


def focus_cache(body):
    return replace_once(body, "    :cond_6\n", f"""    :cond_6
    invoke-static {{}}, {HELPER}->beforeFocus()V

""")


def tech_icon(body):
    body = replace_once(body, "    .registers 15\n", f"""    .registers 15

    invoke-static {{p1}}, {HELPER}->validFocusReference({STRING})Z

    move-result v0

    if-eqz v0, :cond_107
""")
    return replace_once(body, "    :cond_19\n", f"""    :cond_19
    invoke-static {{p1}}, {HELPER}->hasFocusOverride({STRING})Z

    move-result v0

    if-nez v0, :cond_12

""")


def deputy_portrait(body):
    body = routing(body, "local", "publicLocal")
    return replace_once(body, "    .line 107\n", f"""    invoke-static {{}}, {HELPER}->portraitChanged()Z

    move-result v1

    if-nez v1, :cond_19

    .line 107
""")


def apply(root):
    def event(body):
        return routing(body, "internal", "eventInternal")

    def public(body):
        return routing(body, "internal", "publicInternal")

    def public_with_local(body):
        return routing(public(body), "local", "publicOverrideLocal")

    patches = {
        "EventPaper282": [("loadPicture()V", event)],
        "Menu_InGame_Event": [("<init>()V", event)],
        "Menu_InGame_NewEvent": [("<init>(Z)V", event)],
        "Menu_InGame_EnhanceEvent": [("<init>(Z)V", event)],
        "Menu_InGame_TFR_SuperEvent": [("<init>()V", event)],
        "Menu_InGame_TNO_SuperEvent": [("<init>()V", event)],
        "Leaders399h": [(f"read({STRING}){PACKAGE}LeaderOfCiv_GameData;", leader_archive)],
        "ScenarioFocusAuthority": [(f"imageFile{FILE_METHOD}", focus_file)],
        "FocusIcons399n": [(f"draw({BATCH}{STRING}III)Z", focus_cache)],
        "FocusTrees": [(f"drawTechIcon({BATCH}{STRING}III)V", tech_icon)],
        "CFG": [("setActiveCivInfo(I)V", public_with_local)],
        "Event_Outcome_Leader": [("outcomeAction()V", public_with_local)],
        "PartyScenario": [(f"portrait({PACKAGE}ScenarioSetup$Panel;{PACKAGE}PartyScenario$Draft;)V", public)],
        "PartyScenario$PortraitCard": [(f"draw({BATCH}IIZZ)V", public)],
        "PBTextInput": [(f"iconExists({STRING})Z", event)],
        "DeputySupport": [(f"portrait({STRING}){PACKAGE}Image;", deputy_portrait)],
    }
    transformed = {}
    for name, methods in patches.items():
        source = root / f"{name}.smali"
        text = source.read_text(encoding="utf-8")
        for signature, transform in methods:
            text = edit_method(text, signature, transform)
        transformed[source] = text
    source = root / "EventFiles399s.smali"
    transformed[source] = leader_editor(source.read_text(encoding="utf-8"))
    for source, text in transformed.items():
        source.write_text(text, encoding="utf-8")
