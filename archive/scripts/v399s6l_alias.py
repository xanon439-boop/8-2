"""v399s6l 补丁：资源路径别名（让内容相同、按不同路径读取的 APK 资源共用一份，B 类重复资源可从 APK 删除）。

新增类 AssetAlias400s6l（src/v399s6l-alias，由 scripts/gen_asset_alias.py 据 data/apk_dedupe_v1.tsv 生成，别名表只读、不可序列化），
并在 com.badlogic.gdx.backends.android.DefaultAndroidFiles 的两个读取入口最前面调用 AssetAlias400s6l.map(path)：
1. internal(String)：游戏所有 Gdx.files.internal / Texture(String) / AssetManager（InternalFileHandleResolver）/ 反射调用最终都走这里；
2. getFileHandle(String, FileType)：仅当类型为 Internal 时改写（其余类型原样）。
请求路径不在表里时 map 原样返回，其余逻辑（含 APK 扩展包 getZipFileHandleIfExists）使用改写后的路径，行为与未改写时一致。

不改任何已有类的字段，不改方法签名；DefaultAndroidFiles 两个方法的 .registers 不变（只借用开头尚未赋值的 v0 与参数寄存器 p1）。
每个锚点必须恰好匹配 1 次，否则抛出 ValueError。B3（UI/menumain.png -> UI/bg/load_1.png）也走别名表，不改 CFG_Zetvl.loadBG。
"""

import re

from patch388 import P, method
from v399s6c_army import edit

SOURCES = ("src/v399s6l-alias/AssetAlias400s6l.java",)

ALIAS = P + "AssetAlias400s6l;->map(Ljava/lang/String;)Ljava/lang/String;"
FILES = "Lcom/badlogic/gdx/backends/android/DefaultAndroidFiles;"
INTERNAL_SIG = "internal(Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;"
GET_SIG = "getFileHandle(Ljava/lang/String;Lcom/badlogic/gdx/Files$FileType;)Lcom/badlogic/gdx/files/FileHandle;"


def internal(source):
    anchor = re.compile(r"(    \.registers 5\n\n)(    new-instance v0, Lcom/badlogic/gdx/backends/android/AndroidFileHandle;\n)")

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("DefaultAndroidFiles.internal 开头锚点不唯一")
        hook = f"    invoke-static {{p1}}, {ALIAS}\n\n    move-result-object p1\n\n"
        return anchor.sub(lambda m: m.group(1) + hook + m.group(2), body, count=1)

    return method(source, INTERNAL_SIG, change)


def get_file_handle(source):
    anchor = re.compile(r"(    \.registers 6\n\n)(    new-instance v0, Lcom/badlogic/gdx/backends/android/AndroidFileHandle;\n)")

    def change(body):
        if len(anchor.findall(body)) != 1:
            raise ValueError("DefaultAndroidFiles.getFileHandle 开头锚点不唯一")
        hook = (f"    sget-object v0, Lcom/badlogic/gdx/Files$FileType;->Internal:Lcom/badlogic/gdx/Files$FileType;\n\n"
                f"    if-ne p2, v0, :alias_skip_400s6l\n\n"
                f"    invoke-static {{p1}}, {ALIAS}\n\n    move-result-object p1\n\n"
                f"    :alias_skip_400s6l\n")
        return anchor.sub(lambda m: m.group(1) + hook + m.group(2), body, count=1)

    return method(source, GET_SIG, change)


def apply(tree, sources=None):
    root = tree / "com/badlogic/gdx/backends/android"
    edit(root, "DefaultAndroidFiles", internal)
    edit(root, "DefaultAndroidFiles", get_file_handle)
