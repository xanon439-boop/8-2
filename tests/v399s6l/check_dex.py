#!/usr/bin/env python3
"""v399s6l 静态核对：反汇编候选 DEX 与 v399s6k 基线 DEX，确认
1. 类集合只多出一个新类 AssetAlias400s6l；
2. 所有已有类的 .field 与基线完全相同（不新增、不删除、不改任何字段，含存档相关类）；
3. 除 DefaultAndroidFiles 外，所有已有类的 smali 与基线逐字相同（方法、字段、指令全不变）；
4. DefaultAndroidFiles 的方法集合不变，只有 internal(String) 与 getFileHandle(String, FileType) 两个方法体不同，
   且挂钩位置正确：
   - 每个方法恰有一次 AssetAlias400s6l.map 调用，参数为 p1（路径），结果写回 p1，位于方法内第一条 new-instance AndroidFileHandle 之前，
     也就是先于 AndroidFileHandle 构造与 APK 扩展包 getZipFileHandleIfExists；
   - getFileHandle 的改写受 “p2 == FileType.Internal” 保护（Local/Absolute/External/Classpath 不改写）；
   - 两个方法的 .registers 与基线相同；
5. AssetAlias400s6l 只有 static 字段（无实例字段、不实现 Serializable），且除 DefaultAndroidFiles 外没有任何类引用它；
6. DEX 中的别名表解码后与 data/apk_dedupe_v1.tsv 逐项相同，无链式别名；
7. 清单文件名不出现在候选 DEX 的任何 const-string 之外的路径（CFG_Zetvl.loadBG 未改，仍请求 UI/menumain.png，由别名表改写到 UI/bg/load_1.png）。
用法：check_dex.py 候选DEX 基线DEX(v399s6k) 工具包目录"""

import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
sys.path.insert(0, str(REPO / "scripts"))
import apk_dedupe_check as D  # noqa: E402
import apk_trim_check as T  # noqa: E402

FIELD = re.compile(r"^\.field [^\n]*$", re.M)
METHOD = re.compile(r"^\.method [^\n]*?([^\s(]+\([^)\n]*\)\S+)$", re.M)
ALIAS = "Lage/of/civilizations2/jakowski/lukasz/AssetAlias400s6l;"
ALIAS_CALL = ALIAS + "->map(Ljava/lang/String;)Ljava/lang/String;"
FILES = "com/badlogic/gdx/backends/android/DefaultAndroidFiles.smali"
INTERNAL = "internal(Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;"
GET = "getFileHandle(Ljava/lang/String;Lcom/badlogic/gdx/Files$FileType;)Lcom/badlogic/gdx/files/FileHandle;"


def disassemble(dex, out, tools):
    java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if os.environ.get("JAVA_HOME") else "java"
    subprocess.run([java, "-cp", str(tools / "jars/*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                    "--jobs", "4", str(dex), "-o", str(out)], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def load(out):
    return {str(p.relative_to(out)): p.read_text(encoding="utf-8", errors="replace") for p in out.rglob("*.smali")}


def methods(text):
    """{签名: 方法全文}"""
    found = {}
    for m in re.finditer(r"^\.method [^\n]*?([^\s(]+\([^)\n]*\)\S+)\n.*?^\.end method", text, re.M | re.S):
        found[METHOD.search(m.group().split("\n", 1)[0]).group(1)] = m.group()
    return found


def main():
    dex, base, tools = (Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve(), Path(sys.argv[3]))
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s6l-") as tmp:
        a, b = Path(tmp) / "base", Path(tmp) / "new"
        disassemble(base, a, tools)
        disassemble(dex, b, tools)
        old, new = load(a), load(b)

    extra = sorted(set(new) - set(old))
    assert extra == ["age/of/civilizations2/jakowski/lukasz/AssetAlias400s6l.smali"], "新增类应只有 AssetAlias400s6l：" + str(extra)
    assert not (set(old) - set(new)), "不应删除任何类：" + str(sorted(set(old) - set(new))[:5])
    print(f"类集合核对通过：基线 {len(old)} 个类，候选 {len(new)} 个类，只多 AssetAlias400s6l")

    for name in old:
        assert FIELD.findall(old[name]) == FIELD.findall(new[name]), f"{name} 的 .field 与基线不同"
    print(f".field 核对通过：{len(old)} 个已有类的字段与基线完全相同")

    changed = sorted(name for name in old if old[name] != new[name])
    assert changed == [FILES], "除 DefaultAndroidFiles 外不应有任何已有类变化：" + str(changed)
    print("已有类逐字核对通过：只有 DefaultAndroidFiles 变化，其余类 smali 与基线逐字相同")

    mo, mn = methods(old[FILES]), methods(new[FILES])
    assert set(mo) == set(mn), "DefaultAndroidFiles 方法集合不同"
    diff = sorted(sig for sig in mo if mo[sig] != mn[sig])
    assert diff == sorted([INTERNAL, GET]), "DefaultAndroidFiles 变化的方法应只有 internal 与 getFileHandle：" + str(diff)
    for sig in (INTERNAL, GET):
        body, before = mn[sig], mo[sig]
        assert body.count(ALIAS_CALL) == 1, f"{sig} 应恰有一次别名调用"
        regs_new = re.search(r"^\s*\.registers (\d+)$", body, re.M).group(1)
        regs_old = re.search(r"^\s*\.registers (\d+)$", before, re.M).group(1)
        assert regs_new == regs_old, f"{sig} 的 .registers 改变：{regs_old} -> {regs_new}"
        call = body.index("invoke-static {p1}, " + ALIAS_CALL)
        first_new = body.index("new-instance v0, Lcom/badlogic/gdx/backends/android/AndroidFileHandle;")
        zip_call = body.find("getZipFileHandleIfExists")
        assert call < first_new and (zip_call < 0 or call < zip_call), f"{sig} 的别名调用应在 AndroidFileHandle 构造与扩展包查找之前"
        tail = body[call:].split("\n", 4)
        assert tail[2].strip() == "move-result-object p1", f"{sig} 应以 p1 为参数并写回 p1"
        # 去掉挂钩后的方法体必须与基线完全相同（标签编号除外）
        stripped = re.sub(r"\n    invoke-static \{p1\}, " + re.escape(ALIAS_CALL) + r"\n\n    move-result-object p1\n", "\n", body)
        if sig == GET:
            stripped = re.sub(r"\n    sget-object v0, Lcom/badlogic/gdx/Files\$FileType;->Internal:[^\n]*\n\n    if-ne p2, v0, :cond_\w+\n\n\n    :cond_\w+\n",
                              "\n", stripped)

        def norm(text):
            text = re.sub(r"\n{2,}", "\n", text)
            labels = {}
            for lab in re.findall(r"(?:cond|goto)_\w+", text):
                labels.setdefault(lab, f"L{len(labels)}")
            return re.sub(r"(?:cond|goto)_\w+", lambda m: labels[m.group()], text)

        assert norm(stripped) == norm(before), f"{sig} 去掉挂钩后与基线不同"
    guard = mn[GET]
    g = guard.index("sget-object v0, Lcom/badlogic/gdx/Files$FileType;->Internal:Lcom/badlogic/gdx/Files$FileType;")
    assert re.search(r"if-ne p2, v0, :(cond_\w+)\n\n    invoke-static \{p1\}, " + re.escape(ALIAS_CALL), guard[g:]), "getFileHandle 的改写应受 Internal 类型保护"
    print("DefaultAndroidFiles 核对通过：方法集合不变，只有 internal 与 getFileHandle 开头各多一次别名调用（getFileHandle 仅 Internal），去掉挂钩后与基线相同")

    alias = new["age/of/civilizations2/jakowski/lukasz/AssetAlias400s6l.smali"]
    assert all(" static " in line for line in FIELD.findall(alias)), "AssetAlias400s6l 只能有 static 字段（不得有实例字段）"
    assert "Ljava/io/Serializable;" not in alias, "AssetAlias400s6l 不应可序列化"
    users = sorted(n for n, t in new.items() if ALIAS in t and n != "age/of/civilizations2/jakowski/lukasz/AssetAlias400s6l.smali")
    assert users == [FILES], "只有 DefaultAndroidFiles 可以引用别名类：" + str(users)
    print("AssetAlias400s6l 核对通过：只有 static 字段、不可序列化，只被 DefaultAndroidFiles 引用")

    table = D.dex_alias_table(dex.read_bytes())
    pairs = D.read_tsv(REPO / "data/apk_dedupe_v1.tsv")
    want = {x[len(D.A):]: y[len(D.A):] for x, y in pairs}
    assert table == want, f"DEX 别名表与清单不同：DEX {len(table)} 项，清单 {len(want)} 项"
    assert not (set(table.values()) & set(table)), "别名表里存在链式别名"
    print(f"别名表核对通过：{len(table)} 项与 data/apk_dedupe_v1.tsv 逐项相同，无链式别名")

    loadbg = new["age/of/civilizations2/jakowski/lukasz/CFG_Zetvl.smali"]
    assert 'const-string v1, "UI/menumain.png"' in loadbg, "CFG_Zetvl.loadBG 应保持请求 UI/menumain.png（由别名表改写）"
    print("CFG_Zetvl.loadBG 未改（B3 走别名表：UI/menumain.png -> UI/bg/load_1.png）")


if __name__ == "__main__":
    main()
