"""Persist explicit province values edited in the native scenario industry page."""

from patch388 import P, method, once

GAME = P + "Game;"
SCENARIOS = P + "Game_Scenarios;"
PROVINCE = P + "Province;"
FILL = P + "ScenarioMapFiles$FillData;"
HELPER = P + "ScenarioStudioProvinceStats;"
PANEL = P + "IndustryUi$Panel;"


def edit(path, signature, transform):
    source = path.read_text(encoding="utf-8")
    path.write_text(method(source, signature, transform), encoding="utf-8")


def hook_save(body):
    anchor = f"    invoke-direct {{p0}}, {GAME}->saveScenario_Info()V"
    return once(body, anchor, f"    invoke-static {{}}, {HELPER}->writeEditor()V\n\n" + anchor)


def hook_saved(body):
    anchor = "    return v0"
    return once(body, anchor, f"    invoke-static {{v0}}, {HELPER}->saved(Z)V\n\n" + anchor)


def hook_load(body):
    anchor = f"    invoke-virtual {{v2, p1}}, {SCENARIOS}->loadProvincesData(Z)V"
    return once(body, anchor, anchor + f"\n\n    invoke-static {{p0}}, {HELPER}->load({GAME})V")


def hook_callback(body, owner, index):
    signature, sep, remainder = body.partition("    .registers ")
    if not sep:
        raise ValueError("省份开局设置器缺少寄存器声明")
    _, line_end, content = remainder.partition("\n")
    if not line_end:
        raise ValueError("省份开局设置器缺少方法体")
    prefix = signature + "    .registers 8\n\n    move-wide v3, p1\n" + content
    record = f"""    iget-object v0, p0, {owner}->val$prov:{PROVINCE}

    iget-object v1, p0, {owner}->this$1:{PANEL}

    iget-boolean v1, v1, {PANEL}->editor:Z

    const/16 v2, {index}

    invoke-static {{v0, v1, v2, v3, v4}}, {HELPER}->record({PROVINCE}ZID)V

"""
    return once(prefix, "    return-void", record + "    return-void")


def apply(root):
    game = root / "Game.smali"
    edit(game, "saveScenarioFiles399s()V", hook_save)
    edit(game, "saveScenarioResult399s()Z", hook_saved)
    edit(game, f"loadPreparedScenario(Z{FILL})V", hook_load)
    for index in range(8):
        name = f"IndustryUi$Panel${52 + index}"
        owner = P + name + ";"
        edit(root / (name + ".smali"), "set(D)V", lambda body: hook_callback(body, owner, index))
