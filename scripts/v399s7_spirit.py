"""v399s7 补丁：民族精神界面改成钢铁雄心4（HOI4）风格，第一批（总览精神栏 + 图标 + 点按说明框）。

新增类（src/v399s7-spirit，状态只放静态变量，不新增任何存档字段，已有类不新增、不删除字段）：
  SpiritLayout400s7（布局计算）、SpiritIcons400s7（图标查找与缓存）、SpiritTile400s7（方块绘制）、SpiritHover400s7（说明框文案）。
整类覆盖（同名 Java 类取代 v399s6l 的 smali）：CountrySpirits 与 CountrySpirits$View（精神栏：栏头 + 多行方块 + 小屏回退；
anchor/belowStrip/listHeight/sync 与 stripHeight 签名保持不变，View 字段集合不变、不可序列化）。
smali 补丁（整方法换成一条静态调用，没有残留死代码）：
 1. AdaptiveUi$SpiritIcon.drawButtonBG -> SpiritTile400s7.bg（外框与内底）；
 2. AdaptiveUi$SpiritIcon.drawText -> SpiritTile400s7.face（图标/首字方块/回合数/未生效遮罩）；
 3. AdaptiveUi$SpiritIcon.buildElementHover -> SpiritHover400s7.build（分层着色说明框，仍交给 CFG_Zetvl.wrapLineColorElementHover）；
 4. SpiritMenu382.icon -> SpiritIcons400s7.icon（national_spirits 目录、uiIcon、找不到返回 null 而不是 default.png/goldenage）。
不改 SpiritRules.detail、MenuManager.showNationalSpirits/showNationalSpiritDetail、Civilization.removeNationalSpirit。
每个锚点必须恰好匹配 1 次，否则抛出 ValueError。
"""

import re

from patch388 import P, method
from v399s6c_army import edit

SOURCES = tuple("src/v399s7-spirit/" + name for name in (
    "SpiritLayout400s7.java",
    "SpiritIcons400s7.java",
    "SpiritTile400s7.java",
    "SpiritHover400s7.java",
    "CountrySpirits.java",
))

ICON = P + "AdaptiveUi$SpiritIcon;"
TILE = P + "SpiritTile400s7;->"
HOVER = P + "SpiritHover400s7;->"
ICONS = P + "SpiritIcons400s7;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"

BG_SIG = "drawButtonBG(" + BATCH + "IIZ)V"
TEXT_SIG = "drawText(" + BATCH + "IIZ)V"
HOVER_SIG = "buildElementHover()V"
ICON_SIG = "icon(" + P + "CivBonus_GameData;)" + P + "Image;"


def once(body, pattern, label):
    found = re.findall(pattern, body)
    if len(found) != 1:
        raise ValueError(label + " 中找不到唯一的锚点")


def replace_body(body, registers, lines):
    """保留方法头一行，换掉 .registers 以下的全部内容（含 .line 调试行）。"""
    head = body.split("\n", 1)[0]
    return head + f"\n    .registers {registers}\n\n" + "".join(f"    {line}\n\n" for line in lines) + ".end method"


def draw_button_bg(source):
    def change(body):
        once(body, r"invoke-static \{p0, p1, p2, p3, p4\}, " + re.escape(P + "AdaptiveUi$Theme;->card("),
             "AdaptiveUi$SpiritIcon.drawButtonBG")
        return replace_body(body, 5, [
            f"invoke-static {{p0, p1, p2, p3, p4}}, {TILE}bg({ICON}{BATCH}IIZ)V",
            "return-void",
        ])

    return method(source, BG_SIG, change)


def draw_text(source):
    def change(body):
        once(body, r"iget-object v3, p0, " + re.escape(ICON + "->image:" + P + "Image;"),
             "AdaptiveUi$SpiritIcon.drawText")
        return replace_body(body, 5, [
            f"invoke-static {{p0, p1, p2, p3, p4}}, {TILE}face({ICON}{BATCH}IIZ)V",
            "return-void",
        ])

    return method(source, TEXT_SIG, change)


def build_hover(source):
    def change(body):
        once(body, r"invoke-static \{v0, v1\}, " + re.escape(P + "CFG_Zetvl;->wrapLineColorElementHover("),
             "AdaptiveUi$SpiritIcon.buildElementHover")
        return replace_body(body, 1, [
            f"invoke-static {{p0}}, {HOVER}build({ICON})V",
            "return-void",
        ])

    return method(source, HOVER_SIG, change)


def spirit_icon(source):
    def change(body):
        once(body, r'const-string p0, "default\.png"', "SpiritMenu382.icon")
        return replace_body(body, 1, [
            f"invoke-static {{p0}}, {ICONS}icon({P}CivBonus_GameData;){P}Image;",
            "move-result-object p0",
            "return-object p0",
        ])

    return method(source, ICON_SIG, change)


def apply(tree, sources=None):
    root = tree / "age/of/civilizations2/jakowski/lukasz"
    edit(root, "AdaptiveUi$SpiritIcon", draw_button_bg)
    edit(root, "AdaptiveUi$SpiritIcon", draw_text)
    edit(root, "AdaptiveUi$SpiritIcon", build_hover)
    edit(root, "SpiritMenu382", spirit_icon)
