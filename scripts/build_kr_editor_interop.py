#!/usr/bin/env python3
"""在 c85 本地归属恢复版上构建编辑器和工作台互操作更新。"""

import argparse
import hashlib
import importlib
import importlib.util
import os
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import ROOT, assemble
from patch388 import P, PKG, method, once

BASE = ROOT / "release/v399s3-local-owner-recovery/AoC2_v399s3_本地4397归属恢复.zip"
BASE_SHA = "c85ce454cda184b1ceb3a45ce5c904da5053afde2f05ffaec30308f8120832c3"
MODULES = ("opening", "exchange", "exchange_ui", "media")
ANDROID_MODULES = {"exchange_ui", "media"}
JAVA = ROOT / "src/v399s3-editor-interop"
TRANSACTION = JAVA / "transaction/ScenarioGeneration399s.java"
GAME = P + "Game;"
CFG = P + "CFG;"
TX = P + "ScenarioGeneration399s;"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"


def edit(path, signature, change):
    source = path.read_text(encoding="utf-8")
    path.write_text(method(source, signature, change), encoding="utf-8")


def patch_transaction(root):
    tag = f"    sput-object p1, {CFG}->CREATE_SCENARIO_GAME_DATA_TAG:Ljava/lang/String;"
    edit(root / "Game_Scenarios.smali", "editScenario(I)V", lambda body: once(body, tag, tag + f"""

    sget-object p1, {CFG}->game:{GAME}

    invoke-static {{p1}}, {TX}->rememberEditorSource({GAME})V"""))

    def buff_source(body):
        start = body.index("    .line 122\n    :cond_30\n")
        finish = body.index(".end method", start)
        return body[:start] + f"""    .line 122
    :cond_30
    invoke-static {{p0}}, {TX}->selectedBuffSource(Ljava/lang/String;){FILE}

    move-result-object p0

    return-object p0
""" + body[finish:]

    edit(root / "CampaignIdentity399s.smali", f"provinceBuffFile(Ljava/lang/String;){FILE}", buff_source)
    active = f"    sput-boolean v0, {P}PBManager;->bEditorActive:Z"
    edit(root / "PBBridge.smali", "openBuffEditor()V", lambda body: once(body, active, active + f"""

    invoke-static {{}}, {P}PBManager;->loadScenarioBuffs()V"""))


def android_jar(explicit):
    if explicit:
        return explicit
    configured = os.getenv("ANDROID_JAR")
    if configured:
        return Path(configured)
    sdk = os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT")
    if not sdk:
        return None
    jars = []
    for path in (Path(sdk) / "platforms").glob("android-*/android.jar"):
        api = re.fullmatch(r"android-(\d+)", path.parent.name)
        if api:
            jars.append((int(api[1]), path))
    return max(jars)[1] if jars else None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True, help="编译输出的 classes.dex")
    parser.add_argument("--base", type=Path, default=BASE, help="固定 c85 DEX 或该版恢复覆盖 ZIP")
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--android-jar", type=Path, help="Android SDK android.jar（也可设置 ANDROID_JAR 或 ANDROID_HOME）")
    parser.add_argument("--modules", nargs="*", choices=MODULES, default=MODULES,
                        help="默认启用全部模块；指定名称仅启用所选模块，单独传入 --modules 仅构建事务修复")
    args = parser.parse_args()
    selected = [name for name in MODULES if name in args.modules]
    needs_android = bool(ANDROID_MODULES.intersection(selected) or args.android_jar)
    platform = android_jar(args.android_jar) if needs_android else None
    if needs_android and (platform is None or not platform.is_file()):
        parser.error("工作台交换构建需要 --android-jar 或相应 SDK 环境变量")
    args.compile_only = (platform,) if platform else ()

    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            baseline = archive.read("classes.dex")
    else:
        baseline = args.base.read_bytes()
    if hashlib.sha256(baseline).hexdigest() != BASE_SHA:
        raise ValueError("基础 DEX 与固定的 c85 本地归属恢复版不同")

    sources = [TRANSACTION]
    patches = []
    for name in selected:
        java = sorted((JAVA / name.replace("_", "-")).rglob("*.java"))
        sources.extend(java)
        module = "kr_editor_interop." + name
        if importlib.util.find_spec(module):
            patches.append(importlib.import_module(module).apply)
        elif not java:
            parser.error(f"未找到已实现的模块 {name}")

    def patch(tree):
        package = tree / PKG
        patch_transaction(package)
        for apply in patches:
            apply(package)

    with TemporaryDirectory(prefix="aoc2-kr-editor-interop-") as work:
        assemble(args, Path(work), baseline, patch, sources, [])


if __name__ == "__main__":
    main()
