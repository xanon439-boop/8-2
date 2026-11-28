#!/usr/bin/env python3
"""把 v388 的编组、名册与底栏入口接入已发布的 v387 smali。"""
from pathlib import Path
import re
import sys

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
UI = P + "Army382;->"
UNDO = P + "Army382Undo;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
GROUP = P + "DivisionMap$Group;"
STATE = P + "DivisionModel$State;"


def once(source, old, new):
    if source.count(old) != 1:
        raise ValueError("v387 基线与预期不同，无法定位 " + old[:120])
    return source.replace(old, new, 1)


def method(source, signature, change):
    pattern = r"^\.method (?:[^\n]+ )?" + re.escape(signature) + r"\n.*?^\.end method"
    found = list(re.finditer(pattern, source, re.M | re.S))
    if len(found) != 1:
        raise ValueError("v387 缺少唯一的方法 " + signature)
    m = found[0]
    return source[:m.start()] + change(m.group()) + source[m.end():]


def public_in_package(source, names):
    for name in names:
        pattern = r"^(\.(?:field|method)) private (static (?:final )?" + re.escape(name) + r"(?=[:(]))"
        source, count = re.subn(pattern, r"\1 \2", source, flags=re.M)
        if count != 1:
            raise ValueError("缺少预期的私有成员 " + name)
    return source


def cut(source, start, end, replacement=""):
    if source.count(start) != 1 or source.count(end) != 1:
        raise ValueError("v387 方法边界不同 " + start.strip()[:80])
    i = source.index(start)
    j = source.index(end, i)
    return source[:i] + replacement + source[j:]


def edit_roles(source):
    note = "    invoke-static {v1, p1, p2, v2, p0}, " + UI + "transferNote(" + STATE + "JII)V"
    message = ("    invoke-interface {v5}, Ljava/util/Set;->size()I\n\n"
               "    move-result v2\n\n" + note + "\n\n")
    # v1 为名册、p1/p2 为编入目标、v5 为实际编入集合、p0 为因计划被锁定的数目。
    source = method(source, "commit(" + P + "Army378Ops$Selection;J)I", lambda s: cut(
        s, "    cmp-long v2, p1, v3\n\n    if-nez v2, :cond_17e",
        "    invoke-interface {v5}, Ljava/util/Set;->size()I\n\n    move-result p0\n\n    monitor-exit v0",
        message))
    # 保留详情页“移出集团军（转为空闲）”，编入另一集团军统一走卡片。
    return method(source, "divisionMenu(" + STATE + "J" + P + "DivisionModel$Division;)V",
                  lambda s: cut(s, "    invoke-static {p0}, " + P + "Command375;->armies(",
                                "    :cond_b0\n"))


def edit_counters(source):
    selected = "    invoke-static {v5, v11}, " + P + "ArmyDesk;->countSelected(" + GROUP + P + "DivisionModel$Division;)V"
    source = once(source, selected, selected + "\n\n" + selected.replace(P + "ArmyDesk;->countSelected", UI + "markCounter"))
    # 阴影画完、叠层之前，此处 x、y、占用宽度、高度均为真实地图绘制坐标。
    anchor = "    nop\n\n    :goto_1ff\n"
    edge = ("    move/from16 v2, v38\n\n    move v3, v0\n\n"
            "    move/from16 v4, v28\n\n    move-object v6, v10\n\n"
            "    invoke-static/range {v1 .. v6}, " + UI + "drawCounterFrame(" + BATCH + "IIII" + GROUP + ")V\n\n")
    return once(source, anchor, edge + "    :goto_1ff\n")


def edit_members(source):
    changed = UNDO + "memberChanged(Ljava/util/Map;Ljava/lang/Object;)V"

    def put(s):
        s = once(s, ".registers 4", ".registers 5")
        op = "    invoke-virtual {v0, p1, p2}, Ljava/util/HashMap;->put"
        s = once(s, op, "    move-object v1, p1\n\n" + op)
        return once(s, "    :try_end_15\n", "    invoke-static {p0, v1}, " + changed + "\n    :try_end_15\n")

    def remove(s):
        s = once(s, ".registers 3", ".registers 4")
        op = "    invoke-virtual {v0, p1}, Ljava/util/HashMap;->remove"
        s = once(s, op, "    move-object v1, p1\n\n" + op)
        return once(s, "    :try_end_b\n", "    if-eqz p1, :unchanged388\n\n"
                    "    invoke-static {p0, v1}, " + changed + "\n\n    :unchanged388\n    :try_end_b\n")

    source = method(source, "put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", put)
    source = method(source, "remove(Ljava/lang/Object;)Ljava/lang/Object;", remove)
    source = method(source, "retain(Ljava/util/Collection;Z)Z", lambda s: once(
        s, "    if-nez v3, :cond_c\n", "    if-nez v3, :cond_c\n\n"
        "    invoke-interface {v2}, Ljava/util/Map$Entry;->getKey()Ljava/lang/Object;\n\n"
        "    move-result-object v3\n\n    invoke-static {p0, v3}, " + changed + "\n"))
    op = "    invoke-virtual {v0}, Ljava/util/HashMap;->clear()V"
    return method(source, "clear()V", lambda s: once(s, op + "\n\n    iget",
                  op + "\n\n    invoke-static {p0}, " + UNDO + "membersCleared(Ljava/util/Map;)V\n\n    iget"))


def edit_strip(source):
    source = public_in_package(source, "laid frame layoutFrame layoutState cardsFrame barFrame splitFrame splitShown sx sy sw sh".split())
    anchor = "    :goto_b0\n    const/16 v4, 0x20"
    hook = ("    :goto_b0\n    sget v7, " + P + "Army379;->cardW:I\n\n"
            "    sget v8, " + P + "Army379;->cardH:I\n\n"
            "    invoke-static {v9, v10, v7, v8}, " + UI + "reserveRoom(JII)J\n\n"
            "    move-result-wide v9\n\n    const/16 v4, 0x20")
    return method(source, "layout()Z", lambda s: once(s, anchor, hook))


def patch(tree):
    root = Path(tree) / PKG
    for name in ("Army382", "EarthAlignment386", "MarchSupply386", "NavalAlerts386"):
        if not (root / (name + ".smali")).is_file():
            raise ValueError("需要含 Earth6596e 的发布版 v387，缺少 " + name)
    transforms = {
        "Army378Ops": edit_roles,
        "DivisionCounters": edit_counters,
        "DivisionMap$Group": lambda s: once(s, ".field badge202:I", ".field armyChosen388:Z\n\n.field badge202:I"),
        "CommandStrength376a$Members": edit_members,
        "Army379": edit_strip,
        "Army378": lambda s: public_in_package(s, "block bn bx by bw bh".split()),
        "Army378Detail": lambda s: public_in_package(s, "px py pw ph".split()),
    }
    files = {}
    for name, transform in transforms.items():
        path = root / (name + ".smali")
        files[path] = transform(path.read_text(encoding="utf-8"))
    # 全部方法和寄存器锚点校验通过后，才写入构建用的临时目录。
    for path, data in files.items():
        path.write_text(data, encoding="utf-8")


if __name__ == "__main__":
    patch(sys.argv[1])
