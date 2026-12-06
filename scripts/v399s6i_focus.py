"""v399s6i 补丁：修复制作台修改包导入后剧本国策被全局共享表覆盖，并为已损坏本地副本提供只读自动恢复。

1. ScenarioStudioImport.targetParts：
   - 方法开头调用 FocusImportGuard400s6i.filterArchive(p0, p1, p2) 过滤掉会被覆盖/重复的共享表与 focuses.json 镜像；
2. ScenarioStudioImport.applyToStage：
   - 判空通过后、checkBaseline 之前调用 FocusImportGuard400s6i.dropLegacyFocusIfScenarioHasOwn(p0, p2, p4)，
     若暂存目录已有自己的 <tag>_FOCUSES.json（或 focuses.json），静默忽略包内共享表；
3. ScenarioStudioImport.checkBaseline：
   - 若 baseline.files 中的条目对应被静默忽略的共享表或 focuses.json 镜像，跳过而不报校验失败；
4. ScenarioFocusAuthority.load 与 ScenarioFocusAuthority.read：
   - 读取前调用 FocusRecovery400s6i.resolveReadFile(...)，当本地 <tag>_FOCUSES.json 与内置共享表相同且内置剧本国策存在时，
     只读改读内置剧本国策并写日志，不删除或改写本地文件。

每个锚点必须恰好匹配 1 次，否则抛出 ValueError。方法签名、.registers 与已有 .field 集合不变。
"""

import re

from patch388 import P, method
from v399s6c_army import edit

SOURCES = (
    "src/v399s6i-focus/FocusImportGuard400s6i.java",
    "src/v399s6i-focus/FocusRecovery400s6i.java",
)

IMPORT_GUARD = P + "FocusImportGuard400s6i;->"
RECOVERY = P + "FocusRecovery400s6i;->"

TARGET_PARTS_SIG = "targetParts(Ljava/util/Map;Ljava/lang/String;Ljava/lang/String;)Ljava/util/Map;"
APPLY_TO_STAGE_SIG = (
    "applyToStage(Ljava/io/File;Ljava/lang/String;Ljava/lang/String;"
    "Lcom/badlogic/gdx/utils/JsonValue;Ljava/util/Map;ZZZ)V"
)
CHECK_BASELINE_SIG = (
    "checkBaseline(Lcom/badlogic/gdx/utils/JsonValue;Ljava/lang/String;Ljava/lang/String;"
    "Ljava/io/File;Ljava/util/Map;Z)V"
)
LOAD_SIG = "load()Z"
READ_SIG = "read()Ljava/lang/String;"


def studio_import_target_parts(source):
    anchor = re.compile(r"(    \.line 112\n    new-instance v0, Ljava/util/LinkedHashMap;\n)")

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("ScenarioStudioImport.targetParts 中找不到唯一的 LinkedHashMap 初始化锚点")
        hook = (
            f"    invoke-static {{p0, p1, p2}}, {IMPORT_GUARD}"
            f"filterArchive(Ljava/util/Map;Ljava/lang/String;Ljava/lang/String;)Ljava/util/Map;\n\n"
            f"    move-result-object p0\n\n"
        )
        return anchor.sub(lambda m: hook + m.group(1), body, count=1)

    return method(source, TARGET_PARTS_SIG, change)


def studio_import_apply_to_stage(source):
    anchor = re.compile(r"(    :cond_17\n    if-eqz p3, :cond_24\n)")

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("ScenarioStudioImport.applyToStage 中找不到唯一的 :cond_17 / checkBaseline 锚点")
        hook = (
            f"    :cond_17\n"
            f"    invoke-static {{p0, p2, p4}}, {IMPORT_GUARD}"
            f"dropLegacyFocusIfScenarioHasOwn(Ljava/io/File;Ljava/lang/String;Ljava/util/Map;)V\n\n"
            f"    if-eqz p3, :cond_24\n"
        )
        return anchor.sub(lambda m: hook, body, count=1)

    return method(source, APPLY_TO_STAGE_SIG, change)


def studio_import_check_baseline(source):
    anchor = re.compile(
        r"(    check-cast v2, "
        + re.escape(P + "ScenarioStudioImport$Part;")
        + r"\n\n    if-eqz v2, (:cond_[0-9a-f]+)\n)"
    )

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("ScenarioStudioImport.checkBaseline 中找不到唯一的 Part 判空锚点")

        def repl(m):
            err_label = m.group(2)
            return (
                f"    check-cast v2, {P}ScenarioStudioImport$Part;\n\n"
                f"    if-nez v2, :s6i_has_part\n\n"
                f"    iget-object v3, v1, Lcom/badlogic/gdx/utils/JsonValue;->name:Ljava/lang/String;\n\n"
                f"    invoke-static {{v3, p2}}, {IMPORT_GUARD}"
                f"isIgnoredBaselineEntry(Ljava/lang/String;Ljava/lang/String;)Z\n\n"
                f"    move-result v3\n\n"
                f"    if-eqz v3, {err_label}\n\n"
                f"    iget-object v1, v1, Lcom/badlogic/gdx/utils/JsonValue;->next:Lcom/badlogic/gdx/utils/JsonValue;\n\n"
                f"    goto :goto_91\n\n"
                f"    :s6i_has_part\n"
            )

        return anchor.sub(repl, body, count=1)

    return method(source, CHECK_BASELINE_SIG, change)


def focus_authority_load(source):
    anchor = re.compile(
        r"(    :try_start_3b\n    const-string v0, \"UTF-8\"\n\n"
        r"    invoke-virtual \{v1, v0\}, Lcom/badlogic/gdx/files/FileHandle;->readString\(Ljava/lang/String;\)Ljava/lang/String;\n)"
    )

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("ScenarioFocusAuthority.load 中找不到唯一的 readString 锚点")
        hook = (
            f"    :try_start_3b\n"
            f"    invoke-static {{v1}}, {RECOVERY}"
            f"resolveReadFile(Lcom/badlogic/gdx/files/FileHandle;)Lcom/badlogic/gdx/files/FileHandle;\n\n"
            f"    move-result-object v1\n\n"
            f"    const-string v0, \"UTF-8\"\n\n"
            f"    invoke-virtual {{v1, v0}}, Lcom/badlogic/gdx/files/FileHandle;->readString(Ljava/lang/String;)Ljava/lang/String;\n"
        )
        return anchor.sub(lambda m: hook, body, count=1)

    return method(source, LOAD_SIG, change)


def focus_authority_read(source):
    anchor = re.compile(
        r"(    :cond_f\n    const-string v1, \"UTF-8\"\n\n"
        r"    invoke-virtual \{v0, v1\}, Lcom/badlogic/gdx/files/FileHandle;->readString\(Ljava/lang/String;\)Ljava/lang/String;\n)"
    )

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("ScenarioFocusAuthority.read 中找不到唯一的 readString 锚点")
        hook = (
            f"    :cond_f\n"
            f"    invoke-static {{v0}}, {RECOVERY}"
            f"resolveReadFile(Lcom/badlogic/gdx/files/FileHandle;)Lcom/badlogic/gdx/files/FileHandle;\n\n"
            f"    move-result-object v0\n\n"
            f"    const-string v1, \"UTF-8\"\n\n"
            f"    invoke-virtual {{v0, v1}}, Lcom/badlogic/gdx/files/FileHandle;->readString(Ljava/lang/String;)Ljava/lang/String;\n"
        )
        return anchor.sub(lambda m: hook, body, count=1)

    return method(source, READ_SIG, change)


def apply(tree, sources=None):
    root = tree / "age/of/civilizations2/jakowski/lukasz"
    edit(root, "ScenarioStudioImport", studio_import_target_parts)
    edit(root, "ScenarioStudioImport", studio_import_apply_to_stage)
    edit(root, "ScenarioStudioImport", studio_import_check_baseline)
    edit(root, "ScenarioFocusAuthority", focus_authority_load)
    edit(root, "ScenarioFocusAuthority", focus_authority_read)
