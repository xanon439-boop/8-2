"""开局精神与事件精神共用实际持有状态，并保留无镜像时的剧本虚拟初值。"""

from patch388 import P, cut, method


def apply(root):
    path = root / "Kr398g.smali"
    text = path.read_text(encoding="utf-8")
    replacement = f"""    invoke-virtual {{p1, v6}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v3
    if-eqz v3, :s9_value
    invoke-static {{p0, p2}}, {P}KrSpirit400s8;->holds(ILjava/lang/String;)Z
    move-result v3
    if-nez v3, :s9_present
    if-eqz v4, :cond_22c
    return-wide v1

    :s9_present
    return-wide v7

    :s9_value
    if-eqz v4, :cond_22c

"""
    text = method(text, "get(ILjava/lang/String;Ljava/lang/String;)D",
                  lambda body: cut(body, "    if-eqz v4, :cond_22c\n", "    :cond_227\n", replacement))
    path.write_text(text, encoding="utf-8")
