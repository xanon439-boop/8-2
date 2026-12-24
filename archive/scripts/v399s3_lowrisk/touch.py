"""撤销 Android 系统取消的触控序列。"""
from patch388 import PKG, method, once


GAME = f"L{PKG}/"


def op(owner, call):
    return f"    invoke-static {{}}, {GAME}{owner};->{call}\n\n"


def patch_system_cancel(source):
    def complete(body):
        cleanup = "".join(op(owner, call) for owner, call in (
            ("MapPinch385", "clear()V"),
            ("Dept397y", "cancelAllTouch()V"),
            ("FieldTouch", "cancel()V"),  # 同时丢弃尚未提交的地图命令。
            ("ArmyDesk", "cancelTouch()V"),  # 恢复画线前的草稿。
            ("LineDrag", "cancel()V"),
            ("ScenarioBrush", "pinch()V"),
            ("Command376", "cancelTouch()V"),
            ("Top397w", "end()V"),
            ("UiControls397p", "clear()V"),
            ("Ui394", "cancelTouch()V"),
            ("Army382", "cancelTouch()V"),
            ("DivisionStackPopup", "cancelTouch()V"),
            ("Hit397p", "clear()V"),
            ("PartyHold", "clear()V"),
        ))
        cleanup += f"""    const/4 v0, 0x0

    sput-boolean v0, {GAME}FieldTouch;->pinch:Z

    sput-boolean v0, {GAME}FieldTouch;->swallowed:Z

    sput v0, {GAME}SeaAreas;->pressed:I

    sget-object v0, {GAME}CFG;->map:{GAME}AoCMap;

    if-eqz v0, :cancel_done

    sget-object v0, {GAME}CFG;->menuManager:{GAME}MenuManager;

    if-eqz v0, :cancel_done

{op("Touch", "resetAllModes()V")}    :cancel_done
"""
        return once(body, "    return-void\n", cleanup + "    return-void\n")
    return method(source, "systemCancel()V", complete)


def patch_dept(source):
    return source + f"""

.method static cancelAllTouch()V
    .registers 1

    const/4 v0, 0x0

    sput v0, {GAME}Dept397y;->swallowed:I

{op("Dept397y", "clear()V")}    return-void
.end method
"""


def patch_command(source):
    return source + f"""

.method static cancelTouch()V
    .registers 1

    const/4 v0, 0x0

    sput-object v0, {GAME}Command376;->pressed:{GAME}FormationDockUi$Bounds;

    sput-boolean v0, {GAME}Command376;->cancelled:Z

    sput-boolean v0, {GAME}Pick368;->pressed:Z

    sput-boolean v0, {GAME}Pick368;->cancelled:Z

    return-void
.end method
"""



def clear_capture(source, owner, *fields):
    writes = "".join(
        f"    sput{'-object' if field_type.startswith('L') else '-boolean'} v0, "
        f"{GAME}{owner};->{field}:{field_type}\n\n"
        for field, field_type in fields
    )
    return source + f"""

.method static cancelTouch()V
    .registers 1

    const/4 v0, 0x0

{writes}    return-void
.end method
"""

def patch(tree):
    edits = {
        PKG + "/Gesture379a.smali": patch_system_cancel,
        PKG + "/Dept397y.smali": patch_dept,
        PKG + "/Command376.smali": patch_command,
    }
    updated = {}
    captures = {
        "Ui394": (("pressedItem", GAME + "Ui394$Item;"),),
        "Army382": (("tracking", "Z"), ("pressed", "Ljava/lang/Object;")),
        "DivisionStackPopup": (("pressedPanel", "Z"),),
    }
    for owner, fields in captures.items():
        target = tree / PKG / (owner + ".smali")
        updated[target] = clear_capture(target.read_text(encoding="utf-8"), owner, *fields)
    for filename, transform in edits.items():
        target = tree / filename
        updated[target] = transform(target.read_text(encoding="utf-8"))
    for target, content in updated.items():
        target.write_text(content, encoding="utf-8")
