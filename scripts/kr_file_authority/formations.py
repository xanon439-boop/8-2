"""Keep imported formation names usable and limit names entered in the designer."""

from pathlib import Path

from .opening import PACKAGE, edit_method, replace_once


TEMPLATE = PACKAGE + "DivisionModel$Template;"
PANEL = PACKAGE + "DivisionUi$Panel;"
DESIGNER = PACKAGE + "Designer398s;"
SESSION = PACKAGE + "Designer398s$Session;"
KEYBOARD = PACKAGE + "TemplateWorkbench$1$1;"
STRING = "Ljava/lang/String;"
NAME_ERROR = r'\u7f16\u5236\u540d\u79f0\u9700\u4e3a1\u81f340\u5b57'
BLANK_ERROR = r'\u7f16\u5236\u540d\u79f0\u4e0d\u80fd\u4e3a\u7a7a'

NAME_METHODS = f"""
.method static editedNameError({STRING}{STRING}){STRING}
    .registers 4

    if-eqz p1, :invalid_name

    invoke-virtual {{p1}}, {STRING}->trim(){STRING}

    move-result-object v0

    invoke-virtual {{v0}}, {STRING}->isEmpty()Z

    move-result v0

    if-nez v0, :invalid_name

    invoke-virtual {{p1, p0}}, {STRING}->equals(Ljava/lang/Object;)Z

    move-result v0

    if-nez v0, :valid_name

    invoke-virtual {{p1}}, {STRING}->length()I

    move-result v0

    const/4 v1, 0x0

    invoke-virtual {{p1, v1, v0}}, {STRING}->codePointCount(II)I

    move-result v0

    const/16 v1, 0x28

    if-gt v0, v1, :invalid_name

    :valid_name
    const/4 v0, 0x0

    return-object v0

    :invalid_name
    const-string v0, "{NAME_ERROR}"

    return-object v0
.end method

.method validateEditedName({TEMPLATE})V
    .registers 4

    const/4 v0, 0x0

    if-eqz p1, :check_name

    iget-object v0, p1, {TEMPLATE}->name:{STRING}

    :check_name
    iget-object v1, p0, {TEMPLATE}->name:{STRING}

    invoke-static {{v0, v1}}, {TEMPLATE}->editedNameError({STRING}{STRING}){STRING}

    move-result-object v0

    if-eqz v0, :valid_name

    new-instance v1, Ljava/lang/IllegalArgumentException;

    invoke-direct {{v1, v0}}, Ljava/lang/IllegalArgumentException;-><init>({STRING})V

    throw v1

    :valid_name
    return-void
.end method
"""


def validate(method):
    start = f"    iget-object v0, p0, {TEMPLATE}->name:{STRING}\n\n"
    limit = "    if-gt v0, v1, :cond_9a\n\n"
    prefix, separator, tail = method.partition("    if-nez v0, :cond_9a\n\n")
    removed, end, body = tail.partition(limit)
    if not separator or not end or not removed.startswith(start) or "->codePointCount(II)I" not in removed:
        raise ValueError("无法定位运行时编制名称长度校验")
    return replace_once(prefix + separator + body, NAME_ERROR, BLANK_ERROR) + NAME_METHODS


def save_template(method):
    method = replace_once(method, f"""    iget-object v0, p0, {PANEL}->working:{TEMPLATE}

    invoke-virtual {{v0}}, {TEMPLATE}->validate()V

""", "")
    return replace_once(method, """    :goto_39
    const/4 v4, 0x1""", f"""    :goto_39
    iget-object v4, p0, {PANEL}->working:{TEMPLATE}

    invoke-virtual {{v4, v2}}, {TEMPLATE}->validateEditedName({TEMPLATE})V

    invoke-virtual {{v4}}, {TEMPLATE}->validate()V

    const/4 v4, 0x1""")


def classic_name(method):
    return f""".method public input({STRING})V
    .registers 5

    iget-object v0, p0, {KEYBOARD}->val$t:{TEMPLATE}

    iget-object v1, v0, {TEMPLATE}->name:{STRING}

    invoke-static {{v1, p1}}, Ljava/util/Objects;->equals(Ljava/lang/Object;Ljava/lang/Object;)Z

    move-result v2

    if-nez v2, :done

    if-eqz p1, :check_name

    invoke-virtual {{p1}}, {STRING}->trim(){STRING}

    move-result-object p1

    :check_name
    invoke-static {{v1, p1}}, {TEMPLATE}->editedNameError({STRING}{STRING}){STRING}

    move-result-object v2

    if-nez v2, :invalid_name

    iput-object p1, v0, {TEMPLATE}->name:{STRING}

    goto :rebuild

    :invalid_name
    iget-object p1, p0, {KEYBOARD}->val$p:{PANEL}

    iput-object v2, p1, {PANEL}->message:{STRING}

    :rebuild
    iget-object p1, p0, {KEYBOARD}->val$p:{PANEL}

    invoke-virtual {{p1}}, {PANEL}->rebuild()V

    :done
    return-void
.end method
"""


def modern_name(method):
    prefix, separator, _ = method.partition("    if-eqz p3, :cond_1c\n")
    if not separator:
        raise ValueError("无法定位编制设计器的改名回调")
    prefix = replace_once(prefix, "    .registers 5", "    .registers 6")
    return prefix + f"""    if-eqz p3, :cond_1c

    iget-object v0, p1, {TEMPLATE}->name:{STRING}

    invoke-virtual {{p3, v0}}, {STRING}->equals(Ljava/lang/Object;)Z

    move-result v1

    if-nez v1, :cond_1c

    invoke-virtual {{p3}}, {STRING}->trim(){STRING}

    move-result-object p3

    invoke-static {{v0, p3}}, {TEMPLATE}->editedNameError({STRING}{STRING}){STRING}

    move-result-object v0

    if-nez v0, :invalid_name

    invoke-static {{p2}}, {DESIGNER}->remember({SESSION})V

    iput-object p3, p1, {TEMPLATE}->name:{STRING}

    goto :rebuild

    :invalid_name
    iput-object v0, p0, {PANEL}->message:{STRING}

    :rebuild
    invoke-virtual {{p0}}, {PANEL}->rebuild()V

    :cond_1c
    return-void
.end method
"""


def apply(root):
    root = Path(root)
    patches = (
        ("DivisionModel$Template", "validate()V", validate),
        ("DivisionUi$Panel", "saveTemplate(Z)V", save_template),
        ("TemplateWorkbench$1$1", f"input({STRING})V", classic_name),
        ("Designer398s", f"lambda$4({PANEL}{TEMPLATE}{SESSION}{STRING})V", modern_name),
    )
    updates = {}
    for name, signature, transform in patches:
        path = root / (name + ".smali")
        updates[path] = edit_method(path.read_text(encoding="utf-8"), signature, transform)
    for path, source in updates.items():
        path.write_text(source, encoding="utf-8")
