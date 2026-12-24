#!/usr/bin/env python3
"""从 v399s3 P0-01 构建只针对凯撒帝国开局归属的 DEX。"""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import tempfile
from zipfile import ZipFile, is_zipfile

from build388 import assemble
from install_kaissreich_owners import owner_source, zip_members
from patch388 import PKG


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/v399s3-kr-owners"
BASE = ROOT / "release/v399s3-p0-01/AoC2_v399s3_P0-01_剧本索引修复.zip"
BASE_SHA256 = "054c805d3228a959afc81eaf536f5d43270e32ed285ab7df83a76c39776cafb4"
AUTHOR_ZIP = ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
AUTHOR_MAIN_SHA256 = "6780776715467eb9b5230e80a5cb62c9de239142c4cfef5213616de1de495f3c"
AUTHOR_PD_SHA256 = "77974e04f05e1e2f44834ab3615b313962e028e2b03d8f17e4328e2b05762440"
OWNER_OFFSET = 256

PACKAGE = f"L{PKG}"
HELPER = PACKAGE + "/KrScenarioOwners;"
FILL_DATA = PACKAGE + "/KrScenarioOwners$FillData;"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"
MAIN = PACKAGE + "/Scenario_GameData;"
OWNERS = PACKAGE + "/Scenario_GameData_Province2;"
LIST = "Ljava/util/List;"


def replace_once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"无法定位唯一的 DEX 修改点 {old.splitlines()[0]!r}")
    return text.replace(old, new, 1)


def replace_method(text, signature, transform):
    pattern = re.compile(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(text))
    if len(matches) != 1:
        raise ValueError(f"无法定位唯一的 DEX 方法 {signature}")
    target = matches[0]
    return text[:target.start()] + transform(target[0]) + text[target.end():]


def patch_load(method):
    before = f"""    invoke-virtual {{v7}}, {FILE}->readBytes()[B

    move-result-object v3

    invoke-static {{v3}}, {PACKAGE}/CFG;->deserialize([B)Ljava/lang/Object;

    move-result-object v3

    check-cast v3, {OWNERS}

    invoke-virtual {{v3}}, {OWNERS}->getProvinceOwners(){LIST}

    move-result-object v5"""
    replacement = f"""    invoke-static {{v7, v6}}, {HELPER}->readOwners({FILE}{MAIN}){LIST}

    move-result-object v3"""
    head, begin, rest = method.partition("\n    :cond_4d0\n")
    read, end, tail = rest.partition("\n    :catch_505\n")
    if not begin or not end:
        raise ValueError("无法定位读取剧本归属的代码段")
    read = replace_once(read, before, replacement)
    read = replace_once(read, "    if-eqz v5, :cond_505\n", "    if-eqz v3, :cond_505\n")
    for register, access in (("v5", f"}}, {LIST}->size()I"),
                             ("v8", f", v6}}, {LIST}->get(I)Ljava/lang/Object;")):
        getter = (f"    invoke-virtual {{v3}}, {OWNERS}->getProvinceOwners(){LIST}\n\n"
                  f"    move-result-object {register}\n\n"
                  f"    invoke-interface {{{register}" + access)
        read = replace_once(read, getter, "    invoke-interface {v3" + access)
    return head + begin + read + end + tail


def patch_fill(method):
    clear_loop = "    move v1, v0\n\n    :goto_2"
    source_start = "    :cond_17\n    sget-object v1, Lcom/badlogic/gdx/Gdx;->files:Lcom/badlogic/gdx/Files;"
    source_end = f"    check-cast v1, {MAIN}\n\n"
    pair = (f"    :try_start_a8\n"
            f"    invoke-static {{p0}}, {HELPER}->readFill({PACKAGE}/Game_Scenarios;){FILL_DATA}\n\n"
            f"    move-result-object v7\n\n")
    method = replace_once(method, clear_loop, pair + clear_loop)
    start, separator, source = method.partition(source_start)
    old, end, tail = source.partition(source_end)
    if not separator or not end or source_end in tail or old.count("Files;->internal") != 2:
        raise ValueError("无法定位恢复填满地图的内置文件读取")
    method = start + f"    :cond_17\n    iget-object v1, v7, {FILL_DATA}->main:{MAIN}\n\n" + tail
    owners = f"""    :cond_ca
    invoke-virtual {{v2}}, {FILE}->readBytes()[B

    move-result-object v1

    invoke-static {{v1}}, {PACKAGE}/CFG;->deserialize([B)Ljava/lang/Object;

    move-result-object v1

    check-cast v1, {OWNERS}

    invoke-virtual {{v1}}, {OWNERS}->getProvinceOwners(){LIST}

    move-result-object v2

    if-eqz v2, :cond_116

    invoke-virtual {{v1}}, {OWNERS}->getProvinceOwners(){LIST}

    move-result-object v2"""
    method = replace_once(method, owners, f"""    :cond_ca
    iget-object v1, v7, {FILL_DATA}->owners:{LIST}

    if-eqz v1, :cond_116""")
    method = replace_once(method, f"    invoke-interface {{v2}}, {LIST}->size()I",
                          f"    invoke-interface {{v1}}, {LIST}->size()I")
    getter = (f"    invoke-virtual {{v1}}, {OWNERS}->getProvinceOwners(){LIST}\n\n"
              f"    move-result-object v6\n\n"
              f"    invoke-interface {{v6, v4}}, {LIST}->get(I)Ljava/lang/Object;")
    if method.count(getter) != 2:
        raise ValueError("无法定位恢复填满地图的两处归属读取")
    return method.replace(getter, f"    invoke-interface {{v1, v4}}, {LIST}->get(I)Ljava/lang/Object;")


def patch_methods(tree):
    package = tree / PKG
    path = package / "Game_Scenarios.smali"
    source = path.read_text(encoding="utf-8")
    source = replace_method(source, "loadCivilizations(Z)Ljava/util/List;", patch_load)
    source = replace_method(source, "enableFillTheMap()V", patch_fill)
    path.write_text(source, encoding="utf-8")

    path = package / "Scenario_GameData_Province2.smali"
    source = path.read_text(encoding="utf-8")
    source = replace_once(source, "# instance fields\n", "# instance fields\n.field krOwnersEdited:Z\n\n")
    path.write_text(source, encoding="utf-8")

    path = package / "Game.smali"
    source = path.read_text(encoding="utf-8")
    source = replace_method(source, "saveScenarioFiles399s()V", patch_save)
    path.write_text(source, encoding="utf-8")


def patch_save(method):
    head, start, rest = method.partition(f"    new-instance v6, {OWNERS}\n")
    part, end, tail = rest.partition("\n    :try_end_251\n")
    if not start or not end:
        raise ValueError("无法定位剧本编辑器写入归属的代码段")
    serialize = f"    invoke-static {{v6}}, {PACKAGE}/CFG;->serialize(Ljava/lang/Object;)[B"
    mark = f"    invoke-static {{v7, v6}}, {HELPER}->markEdited({FILE}{OWNERS})V\n\n"
    return head + start + replace_once(part, serialize, mark + serialize) + end + tail


def author_java(work):
    with ZipFile(AUTHOR_ZIP) as archive:
        tags, owners, raw = owner_source(archive, zip_members(archive))
        main = archive.read("kaissreich/kaissreich")
    if (hashlib.sha256(raw).hexdigest() != AUTHOR_PD_SHA256
            or hashlib.sha256(main).hexdigest() != AUTHOR_MAIN_SHA256 or tags[0] != "GER_保"):
        raise ValueError("作者归属表或德国标签与已验证的成品剧本不符")
    appended = owners[4397:]
    civs = sorted(set(appended) | {owners[1822]})
    slots = {owner: index for index, owner in enumerate(civs)}
    packed = "".join(chr(OWNER_OFFSET + slots[owner]) for owner in appended)
    # 标签下标 0 是德国；OWNERS 对应 4397–6595 的原作者归属。
    tag_source = ",\n        ".join(json.dumps(tags[owner - 1], ensure_ascii=False) for owner in civs)
    path = work / "KrOwnerAuthorData.java"
    path.write_text(f"""package {str(PKG).replace('/', '.')};

final class KrOwnerAuthorData {{
    static final String[] TAGS = {{
        {tag_source}
    }};
    static final String OWNERS = {json.dumps(packed, ensure_ascii=False)};

    private KrOwnerAuthorData() {{}}
}}
""", encoding="utf-8")
    return path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=BASE, help="v399s3 P0-01 发布 ZIP 或 classes.dex")
    parser.add_argument("--tools", type=Path, default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path, help="JDK 21 目录")
    parser.add_argument("--output", type=Path, required=True, help="候选 DEX 输出路径")
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            data = archive.read("classes.dex")
    else:
        data = args.base.read_bytes()
    if hashlib.sha256(data).hexdigest() != BASE_SHA256:
        raise ValueError("基础 DEX 必须为已发布的 v399s3 P0-01")
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s3-kr-owners-") as temp:
        work = Path(temp)
        helpers = [SOURCE / "java" / PKG / "KrScenarioOwners.java", author_java(work)]
        assemble(args, work, data, patch_methods, helpers, [])


if __name__ == "__main__":
    main()
