"""让原生集团军菜单从当前国家的存档读取将领特质和技能。"""
import sys
from pathlib import Path


package = "age/of/civilizations2/jakowski/lukasz"
path = Path(sys.argv[1]) / package / "ArmyDesk.smali"
text = path.read_text(encoding="utf-8")
signature = ".method static slotMenu()V\n"
if text.count(signature) != 1:
    raise ValueError("无法唯一定位 ArmyDesk.slotMenu")
start = text.index(signature)
end = text.index(".end method", start)
body = text[start:end]
old = f"invoke-static {{v0, v1}}, L{package}/ArmyDesk;->general(J)L{package}/Generals$General;"
if body.count(old) != 1:
    raise ValueError("集团军菜单的将领读取入口已变更")
new = old.replace("/ArmyDesk;->general", "/Command375Ui;->slotGeneral")
path.write_text(text[:start] + body.replace(old, new) + text[end:], encoding="utf-8")
