"""将元帅线接入 v388 的集团军群菜单、原有画线工具与陆军回合。"""

from pathlib import Path
import re

P = "Lage/of/civilizations2/jakowski/lukasz/"
MODEL = P + "Marshal389;->"
UI = P + "Marshal389Ui;->"
STATE = P + "DivisionModel$State;"
PLAN = P + "BattlePlans$Plan;"
PANEL = P + "DivisionUi$Panel;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def once(source, old, new):
    if source.count(old) != 1:
        raise ValueError("找不到唯一元帅线挂点 " + old.strip()[:100])
    return source.replace(old, new, 1)


def method(source, signature, transform):
    pattern = r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method"
    matches = list(re.finditer(pattern, source, re.M | re.S))
    if len(matches) != 1:
        raise ValueError("找不到唯一元帅线方法 " + signature)
    block = matches[0]
    return source[:block.start()] + transform(block.group()) + source[block.end():]


def guard(body, before, call):
    stub = (call + "\n\n    move-result v0\n\n"
            "    if-eqz v0, :marshal389_continue\n\n    return-void\n\n    :marshal389_continue\n\n")
    return once(body, before, stub + before)


def group_menu(source):
    anchor = "    invoke-static {v9, v11}, " + P + "Command375Ui;->listedArmies("
    hook = ("    invoke-static {v9, v10, v11, v12, v13}, " + UI + "append(" + STATE
            + P + "Command375$State;" + P + "Command375$Group;Ljava/util/List;Ljava/util/List;)V\n\n")
    source = method(source, "group(J)V", lambda body: once(body, anchor, hook + anchor))
    def remove_army(body):
        at = "    :cond_3a\n    monitor-exit p0\n\n    return-void\n"
        body = once(body, at, at.replace("    return-void", "    goto :marshal389_after_unlock"))
        return once(body, ".end method", "    :marshal389_after_unlock\n"
                    "    invoke-static {}, " + MODEL + "structureChanged()V\n\n    return-void\n.end method")
    return method(source, "removeArmy(" + STATE + "J)V", remove_army)


def membership_action(source, end):
    anchor = "    .catchall " + end + "\n"
    hook = "\n    invoke-static {}, " + MODEL + "structureChanged()V\n"
    return method(source, "run()V", lambda body: once(body, anchor, anchor + hook))


def editor(source):
    anchor = "    invoke-static {}, " + P + "Touch304;->repairDraft()V\n"
    call = "    invoke-static {}, " + UI + "commitDraft()Z"
    source = method(source, "commit(Z)V", lambda body: once(
        body, anchor, anchor + "\n" + call + "\n\n    move-result v0\n\n"
        "    if-eqz v0, :marshal389_normal_commit\n\n    return-void\n\n    :marshal389_normal_commit\n"))
    def clear(body):
        anchor = "    .registers 3\n"
        return once(body, anchor, anchor + "\n    invoke-static {}, " + UI + "clearDraft()V\n")
    source = method(source, "clearMode()V", clear)
    call = "    invoke-static {p1}, " + UI + "managed(" + PLAN + ")Z"
    remove = "    invoke-static {p1}, " + P + "Assignments;->locked("
    source = method(source, "confirmRemove(" + PANEL + PLAN + "Ljava/lang/Runnable;)V",
                    lambda body: guard(body, remove, call))
    execute = "    sget-object v0, " + P + "ArmyDesk;->s:" + STATE
    source = method(source, "executeConfirmed(Z" + PLAN + ")V",
                    lambda body: guard(body, execute, call))
    def start(body):
        registers = "    .registers 15\n"
        hook = ("\n    sget-object v0, " + P + "ArmyDesk;->line:" + PLAN
                + "\n\n    invoke-static {p0, v0}, " + UI + "managedMode(I" + PLAN + ")Z\n\n"
                "    move-result v0\n\n    if-eqz v0, :marshal389_start\n\n    return-void\n\n    :marshal389_start\n")
        return once(body, registers, registers + hook)
    return method(source, "start(I)V", start)


def plans(source):
    rendered = "    invoke-static {v0}, " + P + "LandPlanTouch273;->renderedCountry(" + STATE + ")V\n"
    draw = "\n    invoke-static {p0, p1, v0}, " + UI + "draw(" + BATCH + "F" + STATE + ")V\n"
    source = method(source, "draw(" + BATCH + "F)V", lambda body: once(body, rendered, rendered + draw))
    start = "    invoke-static {p0}, " + P + "ArmyDesk;->turnStart(I)V\n\n"
    get_state = ("    invoke-static {p0}, " + P + "DivisionRuntime;->state(I)" + STATE
                 + "\n\n    move-result-object v0\n\n")
    update = "    invoke-static {p0, v0}, " + MODEL + "turn(I" + STATE + ")V\n\n"
    return method(source, "player(I)V", lambda body: once(body, start + get_state, get_state + update + start))


def step(source):
    return method(source, "step(I" + PLAN + "Z)V", lambda body: guard(
        body, "    if-nez p2, :cond_4b",
        "    invoke-static {p0, p1}, " + MODEL + "step(I" + PLAN + ")Z"))


def patch(root: Path):
    transforms = {
        "Command375$Group": lambda source: once(source, ".field marshal:Ljava/lang/String;\n",
                                                 ".field marshal:Ljava/lang/String;\n\n"
                                                 ".field volatile marshalLine389:Ljava/util/List;\n"),
        "BattlePlans$Plan": lambda source: once(source, ".field marine:Z\n",
                                               ".field marine:Z\n\n.field marshalGroup389:J\n"),
        "Command375Ui": group_menu,
        "Command375Ui$6": lambda source: membership_action(source, "{:try_start_3 .. :try_end_11} :catchall_34"),
        "Command375Ui$8": lambda source: membership_action(source, "{:try_start_3 .. :try_end_d} :catchall_2b"),
        "Command375Ui$10": lambda source: membership_action(source, "{:try_start_39 .. :try_end_55} :catchall_7f"),
        "Command375Ui$11": lambda source: membership_action(source, "{:try_start_3 .. :try_end_9} :catchall_f"),
        "Command375Ui$13": lambda source: membership_action(source, "{:try_start_22 .. :try_end_45} :catchall_77"),
        "ArmyDesk": editor,
        "BattlePlans": plans,
        "ArmySlots": step,
    }
    edits = {}
    for name, transform in transforms.items():
        path = root / (name + ".smali")
        edits[path] = transform(path.read_text(encoding="utf-8"))
    for path, data in edits.items():
        path.write_text(data, encoding="utf-8")
