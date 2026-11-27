"""给开在地图上的操作台接入同帧卡片、命令行布局和输入遮挡判定。"""
import re
import sys
from pathlib import Path

root = Path(sys.argv[1]) / "age/of/civilizations2/jakowski/lukasz"
pkg = "Lage/of/civilizations2/jakowski/lukasz/"
sb = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def one(text, old, new):
    if text.count(old) != 1:
        raise ValueError("底栏补丁未唯一匹配 " + old[:160])
    return text.replace(old, new)


def edit(name, change):
    path = root / (name + ".smali")
    s = path.read_text(encoding="utf-8")
    path.write_text(change(s), encoding="utf-8")


def invoke(owner, method, regs="", range_form=False):
    op = "invoke-static/range" if range_form else "invoke-static"
    return "    " + op + " {" + regs + "}, " + pkg + owner + ";->" + method


def frame(s):
    begin = invoke("FormationDockUi", "beginFrame()V")
    draw = invoke("Army378", "draw(" + sb + ")V", "v6")
    desk = invoke("ArmyDesk", "draw(" + sb + ")V", "v6")
    s = one(s, begin, begin + "\n\n" + invoke("Army378", "beginFrame()V"))
    return one(one(s, draw + "\n\n", ""), desk, desk + "\n\n" + draw)


def desk(s):
    portrait = invoke("ArmySlotPortraits", "drawSlot(" + sb + "JIII)V", "p0 .. p5", True)
    s = one(s, portrait, portrait + "\n\n" + invoke("Army378", "deskCard(" + sb + "JIII)V", "p0 .. p5", True))
    buttons = "    :cond_295\n" + invoke("ArmyDesk", "buttons()I")
    return one(s, buttons, "    :cond_295\n" + invoke("Army378", "prepareDesk()V") + "\n\n" + invoke("ArmyDesk", "buttons()I"))


def filter_owner(s, name, new_name, arguments, returns, regs, local, branch):
    # 复用原生菜单类别、屏幕交叠和控件过滤；只有调用方显式传入的当前面板可以略过。
    old_sig = name + "(" + arguments + ")" + returns
    pattern = re.compile(r"^\.method [^\n]* " + re.escape(old_sig) + r"\n.*?^\.end method", re.S | re.M)
    matches = list(pattern.finditer(s))
    if len(matches) != 1:
        raise ValueError(old_sig)
    orig = matches[0].group()
    header, body = orig.split("\n", 1)
    count = 1 if name == "modalOnScreen" else 3
    new_sig = new_name + "(" + arguments + pkg + "SliderMenu;)" + returns
    call_regs = ", ".join(["p" + str(i) for i in range(count)] + ["v0"])
    wrapper = (header + "\n    .locals 1\n\n    const/4 v0, 0x0\n\n"
               + invoke("FormationDockUi", new_sig, call_regs) + "\n\n    move-result"
               + ("-object" if returns.startswith("L") else "") + " v0\n\n    return"
               + ("-object" if returns.startswith("L") else "") + " v0\n.end method")
    body = one(body, ".registers " + str(regs), ".registers " + str(regs + 1))
    body = re.sub(r"    \.annotation system Ldalvik/annotation/Signature;.*?    \.end annotation\n", "", body, flags=re.S)
    anchor = "    if-eqz " + local + ", " + branch
    body = one(body, anchor, "    if-eq " + local + ", p" + str(count) + ", " + branch + "\n\n" + anchor)
    return one(s, orig, wrapper + "\n\n.method static " + new_sig + "\n" + body)


def formation(s):
    anchor = "    sget-boolean v1, " + pkg + "FormationDockUi;->selectionRequested:Z"
    s = one(s, anchor, invoke("Army378", "mapBounds(" + pkg + "FormationDockUi$Placement;)V", "v0") + "\n\n" + anchor)
    s = filter_owner(s, "modalOnScreen", "modalExcept378", pkg + "MenuManager;", "Z", 7, "v1", ":cond_c")
    return filter_owner(s, "obstacles", "obstaclesExcept378", "IIZ", "Ljava/util/List;", 14, "v9", ":cond_12")


edit("AoCGame", frame)
edit("ArmyDesk", desk)
edit("FormationDockUi", formation)
edit("Touch", lambda s: one(s, invoke("Command376", "pinch()Z"), invoke("Army378", "pinch()Z")))
