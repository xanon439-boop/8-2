"""将框选从上方部门栏移到省份动作栏，原七个动作索引保持不变。"""
from patch388 import BATCH, P, cut, method, once

BOX = P + "ProvinceBox389;"
MENU = P + "SliderMenu;"


def host(s):
    def constructor(m):
        at = "    sget v0, " + P + "CFG;->GAME_HEIGHT:I"
        return once(m, at, "    new-instance v8, " + BOX + "\n\n    invoke-direct {v8}, " + BOX +
                    "-><init>()V\n\n    invoke-virtual {v7, v8}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z\n\n" + at)
    s = method(s, "<init>()V", constructor)
    for sig in ("setVisible(Z)V", "updateLanguage()V"):
        s = method(s, sig, lambda m: once(m, "invoke-virtual {p0, v0, v1}, " + MENU + "->updatedButtonsWidth(II)V",
                                          "invoke-static {p0, v0, v1}, " + BOX + "->layout(" + MENU + "II)V"))
    def action(m):
        m = once(m, "\n    :pswitch_6\n", "\n    :box389\n    invoke-static {}, " + BOX +
                 "->toggle()V\n\n    return-void\n\n    :pswitch_6\n")
        return once(m, "        :pswitch_6\n", "        :pswitch_6\n        :box389\n")
    s = method(s, "actionElement(I)V", action)
    return method(s, "draw(" + BATCH + "IIZ)V", lambda m: cut(m,
        "    invoke-virtual {p0}, " + MENU + "->getMenuElementsSize()I\n\n    move-result v0\n\n    sub-int/2addr v0, v2\n\n"
        "    invoke-virtual {p0, v0}, " + MENU + "->getMenuElement(I)" + P + "MenuElement;\n\n    move-result-object v0\n\n"
        "    invoke-virtual {v0}, " + P + "MenuElement;->getVisible()Z", "    :goto_b1\n",
        "    invoke-static {p0}, " + BOX + "->right(" + MENU + ")I\n\n    move-result v0\n\n"))


def obstacles(s):
    def obstacle(m):
        a = "    if-eqz v2, :cond_b5\n"
        b = "    add-int/2addr v2, v0\n\n    sget v0, " + P + "CFG;->PADDING:I"
        m = cut(m, a, b, a + "\n    invoke-virtual {v9}, " + MENU + "->getWidth()I\n\n    move-result v1\n\n"
                   "    invoke-static {v9}, " + BOX + "->right(" + MENU + ")I\n\n    move-result v2\n\n")
        return once(m, b, "    sget v0, " + P + "CFG;->PADDING:I")
    return method(s, "obstaclesExcept378(IIZ" + MENU + ")Ljava/util/List;", obstacle)


def rail(s):
    # 框选状态在原生按钮自身呈现，海军按钮不得再显示“退出框选”。
    s = method(s, "draw(" + BATCH + "IIZ)V", lambda m: cut(m, "    sget-boolean p4, " + P + "FieldTouch;->boxReady:Z",
              "    :goto_28\n", "    const/4 v0, -0x1\n\n"))
    def paint(m):
        start = "    const/4 v1, 0x7\n"
        return cut(m, start, "    :cond_28\n")
    s = method(s, "paint(" + BATCH + "III)V", paint)
    s = method(s, "apply(I)V", lambda m: cut(m, "    invoke-static {}, " + P + "FieldTouch;->reconcile()V", "    :cond_4b\n",
              "    invoke-static {}, " + BOX + "->toggle()V\n\n    return-void\n\n"))
    s = method(s, "hide()V", lambda m: once(m, "    .registers 2", "    .registers 2\n\n    invoke-static {}, " + BOX + "->hideFallback()V"))
    return method(s, "sync()V", lambda m: once(m, "    invoke-virtual {v0, v4}, " + P + "MapRail;->setVisible(Z)V",
             "    invoke-virtual {v0, v4}, " + P + "MapRail;->setVisible(Z)V\n\n    invoke-static {}, " + BOX + "->syncFallback()V"))


def scroll(s):
    # 省份栏可按当前领土及占领状态临时隐藏尾部动作，其它菜单沿用自身滚动范围。
    at = "    :cond_42\n"
    return method(s, "updateScrollable()V", lambda m: once(m, at, at +
        "    instance-of v2, p0, " + P + "Menu_InGame_ProvinceAction;\n\n    if-eqz v2, :scroll389\n\n"
        "    sget-object v2, " + P + "CFG;->game:" + P + "Game;\n\n    if-eqz v2, :scroll389\n\n"
        "    invoke-virtual {v2}, " + P + "Game;->getActiveProvinceID()I\n\n    move-result v2\n\n    if-ltz v2, :scroll389\n\n"
        "    invoke-virtual {p0}, " + MENU + "->getVisible()Z\n\n    move-result v2\n\n    if-eqz v2, :scroll389\n\n"
        "    invoke-virtual {p0, v1}, " + MENU + "->getMenuElement(I)" + P + "MenuElement;\n\n"
        "    move-result-object v2\n\n    invoke-virtual {v2}, " + P + "MenuElement;->getVisible()Z\n\n"
        "    move-result v2\n\n    if-eqz v2, :cond_7a\n\n    :scroll389\n"))


def patch(root):
    changes = {
        "Menu_InGame_ProvinceAction": host,
        "FormationDockUi": obstacles, "SliderMenu": scroll,
        "MapRail": rail,
        "Ops330": lambda s: method(method(s, "labels()[Ljava/lang/String;", lambda m: once(
            m, "filled-new-array/range {v0 .. v8}", "filled-new-array/range {v0 .. v7}")),
            "actions()[I", lambda m: once(once(m, "const/16 v0, 0x9", "const/16 v0, 0x8"),
                                         "        0x0\n    .end array-data", "    .end array-data")),
        "FieldTouch": lambda s: method(s, "onUI()V", lambda m: once(m, "    sput-boolean v0, " + P + "FieldTouch;->boxReady:Z",
            "    invoke-static {}, " + BOX + "->pressedHere()Z\n\n    move-result v1\n\n    if-nez v1, :keepBox389\n\n"
            "    sput-boolean v0, " + P + "FieldTouch;->boxReady:Z\n\n    :keepBox389")),
    }
    for name, change in changes.items():
        f = root / (name + ".smali")
        f.write_text(change(f.read_text(encoding="utf-8")), encoding="utf-8")
