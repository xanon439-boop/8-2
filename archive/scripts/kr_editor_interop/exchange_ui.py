"""Expose scenario studio exchange from the selected row of the existing output screen."""

import re


PACKAGE = "Lage/of/civilizations2/jakowski/lukasz/"
SCREEN = PACKAGE + "Menu_OutputFile_Scenarios;"
UI = PACKAGE + "ScenarioStudioUi;"
ANDROID = PACKAGE + "ScenarioStudioAndroid;"
LINK = PACKAGE + "AndroidLinkHandler;"
EXPORT = PACKAGE + "ScenarioStudioLegacyExport;"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"


def replace_once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"无法定位唯一的制作台交换入口 {old}")
    return text.replace(old, new, 1)


def edit_method(text, signature, patch):
    pattern = re.compile(r"^\.method (?:[^\n ]+ )*" + re.escape(signature) + r"\n.*?^\.end method\n", re.M | re.S)
    result, count = pattern.subn(lambda match: patch(match.group()), text)
    if count != 1:
        raise ValueError(f"无法定位唯一的制作台交换方法 {signature}")
    return result


def output_page(text):
    before = f"    invoke-static {{}}, {SCREEN}->clickLoadScenario()V"
    text = edit_method(
        text, "actionElement(I)V",
        lambda body: replace_once(body, before, f"    invoke-static {{p0}}, {UI}->open({SCREEN})V"),
    )
    active = f"    sput p0, {SCREEN}->iPreviewScenarioID:I"
    text = edit_method(
        text, "loadPreview(I)V",
        lambda body: replace_once(body, active, f"    invoke-static {{}}, {UI}->selectionChanged()V\n\n" + active),
    )
    text = edit_method(
        text, "setVisible(Z)V",
        lambda body: replace_once(
            body, "    .registers 3", f"    .registers 3\n\n    invoke-static {{}}, {UI}->selectionChanged()V",
        ),
    )
    flags = []

    def split_back(body):
        start = "    const/4 v0, 0x0\n"
        navigation = f"    sget-object v0, {PACKAGE}CFG;->menuManager:{PACKAGE}MenuManager;"
        head, tail = body.split(start, 1)
        cleanup, go_back = tail.split(navigation, 1)
        flags.append(
            ".method final disposeStudioFlags()V\n    .registers 5\n\n"
            + start + cleanup + "    return-void\n.end method\n",
        )
        return (
            head + f"    invoke-static {{}}, {UI}->selectionChanged()V\n\n"
            f"    invoke-virtual {{p0}}, {SCREEN}->disposeStudioFlags()V\n\n" + navigation + go_back
        )

    text = edit_method(text, "onBackPressed()V", split_back)
    return text + "\n" + flags[0]


def android_link(text):
    fields = (
        f".field private pendingSourceFile:{FILE}\n\n",
        ".field private pendingSuccessCallback:Ljava/lang/Runnable;\n\n",
        ".field private pendingErrorCallback:Ljava/lang/Runnable;\n\n",
    )
    for field in fields:
        text = replace_once(text, field, "")
    text = replace_once(text, "# instance fields\n", f"# instance fields\n.field private final studioExport:{EXPORT}\n\n")
    constructor = f"    iput-object p1, p0, {LINK}->mActivity:Landroid/app/Activity;"
    text = edit_method(
        text, "<init>(Landroid/app/Activity;)V",
        lambda body: replace_once(body, constructor, constructor + f"""

    new-instance v0, {EXPORT}

    invoke-direct {{v0, p1}}, {EXPORT}-><init>(Landroid/app/Activity;)V

    iput-object v0, p0, {LINK}->studioExport:{EXPORT}

    invoke-static {{p1}}, {ANDROID}->attach(Landroid/app/Activity;)V"""),
    )
    text = edit_method(text, "copyFileUsingContentResolver(Landroid/net/Uri;)V", lambda body: "")
    text = edit_method(
        text, f"saveFileToDirectory({FILE}Ljava/lang/Runnable;Ljava/lang/Runnable;)V",
        lambda body: f""".method public saveFileToDirectory({FILE}Ljava/lang/Runnable;Ljava/lang/Runnable;)V
    .locals 2

    iget-object v0, p0, {LINK}->studioExport:{EXPORT}

    const-string v1, "application/octet-stream"

    if-eqz p1, :dispatch

    invoke-virtual {{p1}}, {FILE}->extension()Ljava/lang/String;

    move-result-object v1

    invoke-direct {{p0, v1}}, {LINK}->getMimeType(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v1

    :dispatch
    invoke-virtual {{v0, p1, p2, p3, v1}}, {EXPORT}->save({FILE}Ljava/lang/Runnable;Ljava/lang/Runnable;Ljava/lang/String;)V

    return-void
.end method
""",
    )
    return edit_method(
        text, "handleActivityResult(IILandroid/content/Intent;)Z",
        lambda body: f""".method public handleActivityResult(IILandroid/content/Intent;)Z
    .locals 2

    iget-object v0, p0, {LINK}->mActivity:Landroid/app/Activity;

    invoke-static {{v0, p1, p2, p3}}, {ANDROID}->handleResult(Landroid/app/Activity;IILandroid/content/Intent;)Z

    move-result v0

    if-nez v0, :handled

    const/16 v0, 0x3e9

    if-eq p1, v0, :export

    const/16 v0, 0x3ea

    if-eq p1, v0, :choose

    const/16 v0, 0x3eb

    if-eq p1, v0, :choose

    const/4 v0, 0x0

    return v0

    :export
    iget-object v0, p0, {LINK}->studioExport:{EXPORT}

    invoke-virtual {{v0, p2, p3}}, {EXPORT}->handle(ILandroid/content/Intent;)V

    goto :handled

    :choose
    invoke-direct {{p0, p1, p2, p3}}, {LINK}->handleFileSelectionResult(IILandroid/content/Intent;)V

    :handled
    const/4 v0, 0x1

    return v0
.end method
""",
    )


def launcher(text):
    dispatch = f"    invoke-virtual {{v0, p1, p2, p3}}, {LINK}->handleActivityResult(IILandroid/content/Intent;)Z"
    return edit_method(
        text, "onActivityResult(IILandroid/content/Intent;)V",
        lambda body: replace_once(body, dispatch, dispatch + """

    move-result v0

    if-nez v0, :handled

    invoke-super {p0, p1, p2, p3}, Lcom/badlogic/gdx/backends/android/AndroidApplication;->onActivityResult(IILandroid/content/Intent;)V

    :handled"""),
    )


def apply(root):
    screen = root / "Menu_OutputFile_Scenarios.smali"
    android = root / "AndroidLinkHandler.smali"
    activity = root / "AndroidLauncher.smali"
    screen_text = output_page(screen.read_text())
    android_text = android_link(android.read_text())
    activity_text = launcher(activity.read_text())
    screen.write_text(screen_text)
    android.write_text(android_text)
    activity.write_text(activity_text)
