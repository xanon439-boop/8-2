#!/usr/bin/env python3
"""静态核对 v399s6i DEX：确认新类存在、5 个钩子点就位、方法签名/寄存器/已有 .field 集合不变。"""

import re
import subprocess
import sys
from pathlib import Path
from tempfile import TemporaryDirectory

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"


def method_body(text, sig):
    pat = re.compile(rf"\.method [^\n]* {re.escape(sig)}\n(.*?)\n\.end method", re.S)
    matches = pat.findall(text)
    if len(matches) != 1:
        raise AssertionError(f"找不到唯一方法 {sig}（匹配 {len(matches)} 次）")
    return matches[0]


def fields(text):
    return set(re.findall(r"^\.field [^\n]+", text, re.M))


def main():
    if len(sys.argv) != 3:
        sys.exit("用法：check_dex.py 候选DEX 工具链目录")
    dex = Path(sys.argv[1])
    tools = Path(sys.argv[2])
    with TemporaryDirectory(prefix="check-v399s6i-") as tmp:
        out = Path(tmp) / "smali"
        subprocess.run(
            ["java", "-cp", str(tools / "jars/*"), "com.android.tools.smali.baksmali.Main",
             "disassemble", "--jobs", "4", str(dex), "-o", str(out)],
            check=True,
            stdout=subprocess.DEVNULL,
        )
        root = out / PKG
        for cls in ("FocusImportGuard400s6i.smali", "FocusRecovery400s6i.smali"):
            if not (root / cls).is_file():
                raise AssertionError(f"缺少新类 {cls}")

        imp = (root / "ScenarioStudioImport.smali").read_text(encoding="utf-8")
        if len(fields(imp)) != 7:
            raise AssertionError(f"ScenarioStudioImport .field 数量变化：{len(fields(imp))}")

        tp = method_body(imp, "targetParts(Ljava/util/Map;Ljava/lang/String;Ljava/lang/String;)Ljava/util/Map;")
        assert ".registers 8" in tp, "targetParts 寄存器数改变"
        assert f"{P}FocusImportGuard400s6i;->filterArchive(" in tp, "targetParts 缺少 filterArchive 钩子"

        ats = method_body(
            imp,
            "applyToStage(Ljava/io/File;Ljava/lang/String;Ljava/lang/String;"
            "Lcom/badlogic/gdx/utils/JsonValue;Ljava/util/Map;ZZZ)V",
        )
        assert ".registers 16" in ats, "applyToStage 寄存器数改变"
        assert f"{P}FocusImportGuard400s6i;->dropLegacyFocusIfScenarioHasOwn(" in ats, "applyToStage 缺少 dropLegacyFocus 钩子"

        cb = method_body(
            imp,
            "checkBaseline(Lcom/badlogic/gdx/utils/JsonValue;Ljava/lang/String;Ljava/lang/String;"
            "Ljava/io/File;Ljava/util/Map;Z)V",
        )
        assert ".registers 15" in cb, "checkBaseline 寄存器数改变"
        assert f"{P}FocusImportGuard400s6i;->isIgnoredBaselineEntry(" in cb, "checkBaseline 缺少 isIgnoredBaselineEntry 钩子"

        auth = (root / "ScenarioFocusAuthority.smali").read_text(encoding="utf-8")
        if len(fields(auth)) != 14:
            raise AssertionError(f"ScenarioFocusAuthority .field 数量变化：{len(fields(auth))}")

        ld = method_body(auth, "load()Z")
        assert ".registers 6" in ld, "ScenarioFocusAuthority.load 寄存器数改变"
        assert f"{P}FocusRecovery400s6i;->resolveReadFile(" in ld, "ScenarioFocusAuthority.load 缺少 resolveReadFile 钩子"

        rd = method_body(auth, "read()Ljava/lang/String;")
        assert ".registers 2" in rd, "ScenarioFocusAuthority.read 寄存器数改变"
        assert f"{P}FocusRecovery400s6i;->resolveReadFile(" in rd, "ScenarioFocusAuthority.read 缺少 resolveReadFile 钩子"

        print("PASS static DEX check: v399s6i classes, hooks, registers and fields verified")


if __name__ == "__main__":
    main()
