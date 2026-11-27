"""历史 v378 原生挂接。可从 v377b 或 v376a 的 baksmali 目录重建。"""
import argparse
import hashlib
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from patch_files import PACKAGE, PatchFiles, glyphs, once

P = "L" + PACKAGE.as_posix() + "/"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
HISTORICAL = ("Army378", "Army378Detail", "Army378Ops", "Gen378", "Command375", "Command377")


BASES = {'e8746f6a667d1e121c521e78ee4a21256330604f849aae572a5dc88db0bc3569': 'v376a', 'b1fefa47352aed7e3a8858dccd22605859142ae71ec9db10cc68339344e0e14d': 'v377b'}


def patch(root, java):
    pkg = root / PACKAGE
    out = PatchFiles(pkg)
    sha = hashlib.sha256((pkg / "AoCGame.smali").read_bytes()).hexdigest()
    if sha not in BASES:
        raise ValueError("AoCGame 基线须为 v376a 或 v377b 的发布 DEX")
    old = BASES[sha] == "v376a"
    wanted = set()
    for name in HISTORICAL:
        for c in (java / PACKAGE / (name + ".java")).read_text(encoding="utf-8"):
            if 0x3000 <= ord(c) <= 0x9fff or 0xff00 <= ord(c) <= 0xffef or c in '›‹·“”':
                wanted.add(c)
    # 保留两个原始补丁已增加的字形（部分来自原源码注释）。
    wanted.update("帧铺")
    def replace(file, a, b):
        t = out.read(file)
        out.write(file, once(t, a, b, file))

    f = "AoCGame.smali"
    anchor = f"    invoke-static {{v6}}, {P}Command376;->draw({BATCH})V\n"
    tick = f"    invoke-static {{}}, {P}Command377;->tick()V\n\n"
    if old:
        replace(f, anchor, tick + anchor)
    elif out.read(f).count(tick + anchor) != 1:
        raise ValueError("v377b 的原有开局回调缺失")
    replace(f, anchor, anchor + f"\n    invoke-static {{v6}}, {P}Army378;->draw({BATCH})V\n")
    f = "DivisionTouch.smali"
    cond = (f"    invoke-static {{v3, v1}}, {P}DivisionModel;->emptyAt({P}DivisionModel$State;I)Z"
            "\n\n    move-result v3\n\n")
    if old:
        replace(f, cond + "    if-eqz v3, :cond_70\n", cond + "    goto :goto_98\n")
    elif out.read(f).count(cond + "    goto :goto_97\n") != 1:
        raise ValueError("v377b 的省份点击路由不符")
    replace("FormationDockUi$Placement.smali",
            "    invoke-static {v2, p8}, Ljava/lang/Math;->min(II)I\n\n    move-result p8\n",
            "    div-int/lit8 p8, p8, 0x2\n")
    card = f"    invoke-static/range {{v1 .. v6}}, {P}Command376;->drawCard({BATCH}JIII)V\n"
    replace("FormationDockUi.smali", card, card + f"\n    invoke-static/range {{v1 .. v6}}, {P}Army378;->card({BATCH}JIII)V\n")
    for name in ("down", "move", "up"):
        old_target = f"invoke-static {{p1, p2, p3}}, {P}Command376;->{name}(III)Z"
        replace("Touch.smali", old_target, old_target.replace("Command376", "Army378"))
    f = "ArmyDesk.smali"
    txt = out.read(f)
    start = txt.index(".method static toolY()I")
    end = txt.index(".end method", start)
    res = "    return v0\n"
    new = f"    invoke-static {{v0}}, {P}Army378;->toolY(I)I\n\n    move-result v0\n\n" + res
    out.write(f, txt[:start] + once(txt[start:end], res, new, "toolY") + txt[end:])
    f = "FieldTouch.smali"
    bar = f"    sput v0, {P}FieldTouch;->barTop:I\n"
    replace(f, bar, bar + f"\n    invoke-static {{}}, {P}Army378;->placeBar()V\n")
    txt = out.read(f)
    start = txt.index(".method static selectionBar(")
    end = txt.index(".end method", start)
    body = txt[start:end]
    def literal(s):
        return '"' + s.encode("unicode_escape").decode("ascii") + '"'
    for a, b, times in [("组建", "新建集团军", 2), ("分配师", "编入集团军", 1),
                        ("清除选择", "取消选择", 2), ("调动", "移动", 1)]:
        if body.count(literal(a)) != times:
            raise ValueError("选兵栏文字匹配数有误 " + a)
        body = body.replace(literal(a), literal(b))
    out.write(f, txt[:start] + body + txt[end:])
    f = "LanguageManager.smali"
    t, size = glyphs(out.read(f), wanted)
    out.write(f, t)
    out.commit()
    print(f"已从 {BASES[sha]} 应用 v378 挂接，补充 {size} 个字形")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("smali", type=Path)
    parser.add_argument("--java-root", type=Path, default=Path(__file__).resolve().parents[1] / "src/java",
                        help="历史发布源码包的 src/java 目录")
    opts = parser.parse_args()
    patch(opts.smali, opts.java_root)
