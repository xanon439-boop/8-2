"""v399s6c：手机实测三个问题的 smali 补丁（只改界面与交互，不改规则、数值和存档字段）。

1. 左下小地图左半边发黑：Margin358 把视口右移了 clipLeft，Map_BG.drawMinimapTexture_Generate 回读帧缓冲时
   x 仍固定为 0。两处 ScreenUtils.getFrameBufferPixmap 都改调 Touch399s6b.minimap(y, w, h)，由它按视口的
   screenX / screenY 取点（缩放比不为 1 时按比例读再缩回）；不占用任何新寄存器；
2. 命令菜单（OrderMenu）打开时，HudInput399s.route 把触控全交给 MenuManager，标题栏的部门页签条（Dept397y）
   永远收不到事件：命令菜单打开时先问 Touch399s6b.tabs；
3. 顶部 HUD“外交”页签（Dept314.diplomacy）直接打开外交整屏面板 DipDesk400.openTab，放不下时回落旧的三行菜单
   Vol340.diplomacy（Vol340.diplomacy 本身不动，仍是回落路径和 Vol340$6/$7 的回调目标）。
面板文案、总览按钮和布局在 src/v399s6b-dip/ 里。
"""

from patch388 import P, method, once

TOUCH = P + "Touch399s6b;"
HUD = P + "HudInput399s;"
PIXMAP = "Lcom/badlogic/gdx/graphics/Pixmap;"
FRAME = f"Lcom/badlogic/gdx/utils/ScreenUtils;->getFrameBufferPixmap(IIII){PIXMAP}"


def edit(root, name, transform):
    path = root / f"{name}.smali"
    path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")


def map_bg(source):
    """drawMinimapTexture_Generate 的两处回读：{v10, y, w, h} 改为 {y, w, h}，v10 不再参与（无新寄存器）。"""
    def change(body):
        body = once(body, f"    invoke-static {{v10, v3, v4, v5}}, {FRAME}\n",
                    f"    invoke-static {{v3, v4, v5}}, {TOUCH}->minimap(III){PIXMAP}\n")
        return once(body, f"    invoke-static {{v10, v4, v5, v6}}, {FRAME}\n",
                    f"    invoke-static {{v4, v5, v6}}, {TOUCH}->minimap(III){PIXMAP}\n")
    return method(source, "drawMinimapTexture_Generate(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V", change)


def hud_input(source):
    """route：Touch399s6b.gate 之后、读取 CFG.menuManager 之前，命令菜单打开时先让页签条接手。"""
    anchor = f"    :gate_old399s6b\n    sget-object v0, {P}CFG;->menuManager:{P}MenuManager;\n"
    block = f"""    :gate_old399s6b
    sget-object v0, {P}CFG;->menuManager:{P}MenuManager;

    if-eqz v0, :tabs_skip399s6c

    invoke-static {{v0}}, {HUD}->order({P}MenuManager;)Z

    move-result v0

    if-eqz v0, :tabs_skip399s6c

    invoke-static {{p0, p1, p2, p3}}, {TOUCH}->tabs(IIII)Z

    move-result v0

    if-eqz v0, :tabs_skip399s6c

    return v0

    :tabs_skip399s6c
    sget-object v0, {P}CFG;->menuManager:{P}MenuManager;
"""
    return method(source, "route(IIII)Z", lambda body: once(body, anchor, block))


def dept314(source):
    """diplomacy(I)V：先试外交面板，打不开再走旧菜单。"""
    old = f"    invoke-static {{p0}}, {P}Vol340;->diplomacy(I)V\n"
    return method(source, "diplomacy(I)V", lambda body: once(
        once(body, "    .registers 1\n", "    .registers 2\n"),
        old, f"""    invoke-static {{p0}}, {P}DipDesk400;->openTab(I)Z

    move-result v0

    if-nez v0, :tab_done399s6c

""" + old + "\n    :tab_done399s6c\n"))


def apply(tree):
    root = tree / "age/of/civilizations2/jakowski/lukasz"
    edit(root, "Map_BG", map_bg)
    edit(root, "HudInput399s", hud_input)
    edit(root, "Dept314", dept314)
