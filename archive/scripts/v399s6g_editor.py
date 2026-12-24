"""v399s6g 补丁：剧本编辑器“省份归属”页涂色增强（普通/连片填充/吸管、按笔撤销、重做）。

1. Map_TouchManager$27.extraAction(II)V：
   - 方法体开头（.registers 之后）插入 AssignTools400.intercept() 拦截填充与吸管模式；
   - 唯一一处 CFG.addUndoAssignProvinces(II)V 之前插入 AssignTools400.beforePaint() 记录笔划；
2. Menu_CreateScenario_Assign.actionElement(I)V：
   - 撤销分支标签处开头插入 AssignTools400.undoStroke()，使原版“撤销”按钮也按笔撤销，无笔划时落回原版单省撤销；
3. Menu_CreateScenario_Settings_Top.actionElement(I)V：
   - 弹出 Dialog.SAVE_SCENARIO 之前插入 ScenarioGuard400.beforeSave()Z 体检转发；
4. 字库补入 AssignTools400、AssignBar400、CoreBatch400、ScenarioGuard400 新增的汉字。

每个锚点必须恰好匹配 1 次，否则抛出 ValueError。
"""

import re

from patch388 import P, method
from v399s3_trade import desk
from v399s6c_army import edit

SOURCES = (
    "src/v399s6g-editor/AssignTools400.java",
    "src/v399s6g-editor/AssignBar400.java",
    "src/v399s6g-editor/CoreBatch400.java",
    "src/v399s6g-editor/ScenarioGuard400.java",
)

TOOLS = P + "AssignTools400;->"
GUARD = P + "ScenarioGuard400;->"
EXTRA_SIG = "extraAction(II)V"
ACTION_SIG = "actionElement(I)V"


def map_touch_assign(source):
    reg_pat = re.compile(r"(    \.registers \d+\n)")
    undo_add_pat = re.compile(
        r"(    invoke-static \{p1, p2\}, "
        + re.escape(P + "CFG;->addUndoAssignProvinces(II)V")
        + r"\n)"
    )

    def change(body):
        if len(reg_pat.findall(body)) != 1:
            raise ValueError("Map_TouchManager$27.extraAction 中找不到唯一的 .registers 行")
        intercept_block = (
            f"\n    invoke-static {{}}, {TOOLS}intercept()Z\n\n"
            f"    move-result v0\n\n"
            f"    if-eqz v0, :assign400_go\n\n"
            f"    return-void\n\n"
            f"    :assign400_go\n"
        )
        body = reg_pat.sub(lambda m: m.group(1) + intercept_block, body, count=1)

        if len(undo_add_pat.findall(body)) != 1:
            raise ValueError("Map_TouchManager$27.extraAction 中找不到唯一的 CFG.addUndoAssignProvinces(II)V 调用")
        before_paint = f"    invoke-static {{}}, {TOOLS}beforePaint()V\n\n"
        return undo_add_pat.sub(lambda m: before_paint + m.group(1), body, count=1)

    return method(source, EXTRA_SIG, change)


def menu_assign(source):
    undo_branch_pat = re.compile(
        r"(    :\w+\n)"
        r"((?:    \.line \d+\n|\n)*"
        r"    sget-object p1, "
        + re.escape(P + "CFG;->lCreateScenario_UndoAssignProvincesCivID:Ljava/util/List;")
        + r"\n"
        r"(?:    \.line \d+\n|\n)*"
        r"    invoke-interface \{p1\}, Ljava/util/List;->size\(\)I\n"
        r"(?:    \.line \d+\n|\n)*"
        r"    move-result p1\n"
        r"(?:    \.line \d+\n|\n)*"
        r"    if-lez p1, :\w+\n)"
    )

    def change(body):
        if len(undo_branch_pat.findall(body)) != 1:
            raise ValueError("Menu_CreateScenario_Assign.actionElement 中找不到唯一的撤销分支")
        undo_block = (
            f"    invoke-static {{}}, {TOOLS}undoStroke()Z\n\n"
            f"    move-result p1\n\n"
            f"    if-eqz p1, :assign400_undo1\n\n"
            f"    return-void\n\n"
            f"    :assign400_undo1\n"
        )
        return undo_branch_pat.sub(lambda m: m.group(1) + undo_block + m.group(2), body, count=1)

    return method(source, ACTION_SIG, change)


def menu_settings_top(source):
    save_pat = re.compile(
        r"(    sget-object p1, "
        + re.escape(P + "Dialog;->SAVE_SCENARIO:" + P + "Dialog;")
        + r"\n"
        r"(?:    \.line \d+\n|\n)*"
        r"    invoke-static \{p1\}, "
        + re.escape(P + "CFG;->setDialogType(" + P + "Dialog;)V")
        + r"\n)"
    )

    def change(body):
        if len(save_pat.findall(body)) != 1:
            raise ValueError("Menu_CreateScenario_Settings_Top.actionElement 中找不到唯一的 Dialog.SAVE_SCENARIO 分支")
        guard_block = (
            f"    invoke-static {{}}, {GUARD}beforeSave()Z\n\n"
            f"    move-result v0\n\n"
            f"    if-eqz v0, :guard400_go\n\n"
            f"    return-void\n\n"
            f"    :guard400_go\n"
        )
        return save_pat.sub(lambda m: guard_block + m.group(1), body, count=1)

    return method(source, ACTION_SIG, change)


def font(root, sources):
    saved = desk.EXTERNAL
    desk.EXTERNAL = ()
    try:
        return desk.font(root / "LanguageManager.smali", sources, root)
    finally:
        desk.EXTERNAL = saved


def apply(tree, sources=None):
    root = tree / "age/of/civilizations2/jakowski/lukasz"
    edit(root, "Map_TouchManager$27", map_touch_assign)
    edit(root, "Menu_CreateScenario_Assign", menu_assign)
    edit(root, "Menu_CreateScenario_Settings_Top", menu_settings_top)
    if sources:
        font(root, sources)
