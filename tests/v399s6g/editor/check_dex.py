#!/usr/bin/env python3
"""v399s6g 剧本编辑器“省份归属”页涂色增强静态核对：
对比候选 DEX 与 release/v399s6f/classes.dex，确认：
1. Map_TouchManager$27.extraAction(II)V 开头为 intercept() 4 行 + 标签，addUndoAssignProvinces 前一条为 beforePaint()；
2. Menu_CreateScenario_Assign.actionElement(I)V 撤销分支开头为 undoStroke() 4 行 + 标签；
3. 上述方法除预期插入外，去 .line 与标签归一化后与基线完全一致；
4. 全部基线类 .field 集合与 release/v399s6f 一致；Board400 仍只有 static 字段；
5. AssignTools400 与 AssignBar400 存在且没有实例字段、不可序列化；
6. 新文案汉字全部在 LanguageManager 字库中。
"""

import os
import re
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
TOOLS = PKG + "AssignTools400;->"
GUARD = PKG + "ScenarioGuard400;->"
EXTRA_SIG = "extraAction(II)V"
ACTION_SIG = "actionElement(I)V"
ADD_UNDO = f"invoke-static {{p1, p2}}, {PKG}CFG;->addUndoAssignProvinces(II)V"
UNDO_LIST = f"sget-object p1, {PKG}CFG;->lCreateScenario_UndoAssignProvincesCivID:Ljava/util/List;"
SAVE_SCENARIO = f"sget-object p1, {PKG}Dialog;->SAVE_SCENARIO:{PKG}Dialog;"
SET_DIALOG = f"invoke-static {{p1}}, {PKG}CFG;->setDialogType({PKG}Dialog;)V"


def methods(text):
    pattern = r"^\.method (?:[^\s(]+ )*([\w$<>]+\([^\n]*)\n.*?^\.end method"
    return {m.group(1): m.group(0) for m in re.finditer(pattern, text, re.M | re.S)}


def fields(text):
    return Counter(
        re.sub(r"^\.field (?:(?:private|public|protected) )?", ".field ", m.group(0).strip())
        for m in re.finditer(r"^\.field [^\n]*", text, re.M)
    )


def decode(text):
    return re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), text)


def cjk(c):
    o = ord(c)
    return 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF


def norm_lines(text):
    lines = []
    for line in text.splitlines():
        s = line.strip()
        if not s or s.startswith((".line ", ".param ", ".end param")):
            continue
        lines.append(re.sub(r":(\w+?)_[0-9a-f]+\b", r":\1", s))
    return lines


def check_font(root, repo):
    lang = (root / "LanguageManager.smali").read_text(encoding="utf-8")
    found = re.findall(r'const-string v0, "(\\u4eba\\u529b\\u5de5\\u5382[^"]*)"', lang)
    assert len(found) == 1, "找不到字库字符串"
    have = set(decode(found[0]))
    need = {}
    for src in sorted((repo / "src/v399s6g-editor").glob("*.java")):
        for literal in re.findall(r'"(?:[^"\\\n]|\\.)*"', src.read_text(encoding="utf-8")):
            for c in literal:
                if cjk(c):
                    need.setdefault(c, src.name)
    missing = {c: s for c, s in need.items() if c not in have}
    assert not missing, "字库缺字：" + "，".join(f"{c}（{s}）" for c, s in sorted(missing.items()))
    print(f"字库核对通过：{len(need)} 个汉字和符号全部在字库中")


def main():
    if not __debug__:
        raise SystemExit("静态核对需要启用 Python 断言")
    dex = Path(sys.argv[1]).resolve()
    tools = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain"))
    jars = tools / "jars"
    repo = Path(__file__).resolve().parents[3]
    prev_dex = repo / "release/v399s6f/classes.dex"
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"

    with tempfile.TemporaryDirectory(prefix="aoc2-v399s6g-editor-check-") as work:
        out = {}
        for tag, path in (("new", dex), ("prev", prev_dex)):
            target = Path(work) / tag
            subprocess.run(
                [java, "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                 "--jobs", "4", str(path), "-o", str(target)],
                check=True,
                stdout=subprocess.DEVNULL,
            )
            out[tag] = target / "age/of/civilizations2/jakowski/lukasz"
        root, prev = out["new"], out["prev"]

        # 1. Map_TouchManager$27.extraAction(II)V
        mt_new = methods((root / "Map_TouchManager$27.smali").read_text(encoding="utf-8"))
        mt_prev = methods((prev / "Map_TouchManager$27.smali").read_text(encoding="utf-8"))
        assert EXTRA_SIG in mt_new and EXTRA_SIG in mt_prev, "找不到 Map_TouchManager$27.extraAction"
        ex_new = norm_lines(mt_new[EXTRA_SIG])
        ex_prev = norm_lines(mt_prev[EXTRA_SIG])

        reg_i = next(i for i, l in enumerate(ex_new) if l.startswith(".registers "))
        assert ex_new[reg_i + 1] == f"invoke-static {{}}, {TOOLS}intercept()Z", "extraAction 开头必须是 intercept()"
        assert ex_new[reg_i + 2] == "move-result v0", "extraAction intercept 后必须是 move-result v0"
        assert ex_new[reg_i + 3].startswith("if-eqz v0, :"), "extraAction 缺少 if-eqz v0 跳转"
        lbl = ex_new[reg_i + 3].split(", ")[-1]
        assert ex_new[reg_i + 4] == "return-void", "extraAction intercept 为真时必须 return-void"
        assert ex_new[reg_i + 5] == lbl, "extraAction 缺少跳转目标标签"

        # 去掉开头 5 行（4 条指令 + 标签）
        stripped_ex = ex_new[:reg_i + 1] + ex_new[reg_i + 6:]
        add_indices = [i for i, l in enumerate(stripped_ex) if l == ADD_UNDO]
        assert len(add_indices) == 1, f"extraAction 应有唯一一处 addUndoAssignProvinces，实际 {len(add_indices)}"
        ai = add_indices[0]
        assert ai > 0 and stripped_ex[ai - 1] == f"invoke-static {{}}, {TOOLS}beforePaint()V", \
            "addUndoAssignProvinces 前一条指令必须是 beforePaint()"
        stripped_ex = stripped_ex[:ai - 1] + stripped_ex[ai:]
        assert stripped_ex == ex_prev, "Map_TouchManager$27.extraAction 除预期两处插入外与基线不一致"

        # 2. Menu_CreateScenario_Assign.actionElement(I)V
        ma_new = methods((root / "Menu_CreateScenario_Assign.smali").read_text(encoding="utf-8"))
        ma_prev = methods((prev / "Menu_CreateScenario_Assign.smali").read_text(encoding="utf-8"))
        assert ACTION_SIG in ma_new and ACTION_SIG in ma_prev, "找不到 Menu_CreateScenario_Assign.actionElement"
        ac_new = norm_lines(ma_new[ACTION_SIG])
        ac_prev = norm_lines(ma_prev[ACTION_SIG])

        undo_hits = [
            i for i in range(len(ac_new) - 3)
            if ac_new[i] == UNDO_LIST
            and ac_new[i + 1] == "invoke-interface {p1}, Ljava/util/List;->size()I"
            and ac_new[i + 2] == "move-result p1"
            and ac_new[i + 3].startswith("if-lez p1, :")
        ]
        assert len(undo_hits) == 1, f"actionElement 应有唯一一处撤销分支，实际 {len(undo_hits)}"
        ui = undo_hits[0]
        assert ui >= 6, "actionElement 撤销分支前空间不足"
        assert ac_new[ui - 5] == f"invoke-static {{}}, {TOOLS}undoStroke()Z", "撤销分支开头必须是 undoStroke()"
        assert ac_new[ui - 4] == "move-result p1", "undoStroke 后必须是 move-result p1"
        assert ac_new[ui - 3].startswith("if-eqz p1, :"), "undoStroke 后必须是 if-eqz p1"
        ulbl = ac_new[ui - 3].split(", ")[-1]
        assert ac_new[ui - 2] == "return-void", "undoStroke 为真时必须 return-void"
        assert ac_new[ui - 1] == ulbl, "undoStroke 缺少跳转目标标签"
        assert ac_new[ui - 6].startswith(":"), "undoStroke 必须紧跟撤销分支标签"

        stripped_ac = ac_new[:ui - 5] + ac_new[ui:]
        assert stripped_ac == ac_prev, "Menu_CreateScenario_Assign.actionElement 除撤销钩子外与基线不一致"

        # 3. Menu_CreateScenario_Settings_Top.actionElement(I)V
        st_new = methods((root / "Menu_CreateScenario_Settings_Top.smali").read_text(encoding="utf-8"))
        st_prev = methods((prev / "Menu_CreateScenario_Settings_Top.smali").read_text(encoding="utf-8"))
        assert ACTION_SIG in st_new and ACTION_SIG in st_prev, "找不到 Menu_CreateScenario_Settings_Top.actionElement"
        sa_new = norm_lines(st_new[ACTION_SIG])
        sa_prev = norm_lines(st_prev[ACTION_SIG])

        save_hits = [
            i for i in range(len(sa_new) - 1)
            if sa_new[i] == SAVE_SCENARIO and sa_new[i + 1] == SET_DIALOG
        ]
        assert len(save_hits) == 1, f"Settings_Top.actionElement 应有唯一一处 SAVE_SCENARIO 分支，实际 {len(save_hits)}"
        si = save_hits[0]
        assert si >= 5, "Settings_Top.actionElement SAVE_SCENARIO 前空间不足"
        assert sa_new[si - 5] == f"invoke-static {{}}, {GUARD}beforeSave()Z", "保存分支前必须是 ScenarioGuard400.beforeSave()"
        assert sa_new[si - 4] == "move-result v0", "beforeSave 后必须是 move-result v0"
        assert sa_new[si - 3].startswith("if-eqz v0, :"), "beforeSave 后必须是 if-eqz v0"
        slbl = sa_new[si - 3].split(", ")[-1]
        assert sa_new[si - 2] == "return-void", "beforeSave 为真时必须 return-void"
        assert sa_new[si - 1] == slbl, "beforeSave 缺少跳转目标标签"

        stripped_sa = sa_new[:si - 5] + sa_new[si:]
        assert stripped_sa == sa_prev, "Menu_CreateScenario_Settings_Top.actionElement 除体检钩子外与基线不一致"

        # 4. 新类没有实例字段且不可序列化；Board400 仍只有 static 字段
        for name in ("AssignTools400", "AssignBar400", "CoreBatch400", "ScenarioGuard400", "Board400"):
            path = root / f"{name}.smali"
            assert path.exists(), f"找不到 {name}.smali"
            text = path.read_text(encoding="utf-8")
            assert "Ljava/io/Serializable;" not in text, f"{name} 不应实现 Serializable"
            for m in re.finditer(r"^\.field ((?:\w+ )*)([\w$]+):", text, re.M):
                assert "static " in m.group(1), f"{name}.{m.group(2)} 不应是实例字段"

        # 4. 全部基线类 .field 集合与 release/v399s6f 一致
        compared = 0
        for path in sorted(prev.glob("*.smali")):
            now = root / path.name
            assert now.exists(), f"基线类 {path.stem} 消失"
            a, b = fields(path.read_text(encoding="utf-8")), fields(now.read_text(encoding="utf-8"))
            assert a == b, f"{path.stem} 的 .field 集合与 v399s6f 不同：删 {dict(a - b)} 增 {dict(b - a)}"
            compared += 1
        print(f".field 集合核对通过：基线 {compared} 个类的字段与 v399s6f 完全一致")

        check_font(root, repo)

    print("PASS: v399s6g 剧本编辑器涂色增强静态核对通过")


if __name__ == "__main__":
    main()
