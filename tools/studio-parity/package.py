#!/usr/bin/env python3
"""签署可与 1.22 并装的创作版 APK。"""

import argparse
import hashlib
import importlib.util
from pathlib import Path
import re
import os
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from build import BASE, BASE_SHA, edit


HERE = Path(__file__).resolve().parent
MANIFEST = HERE / "AndroidManifest.xml"
PACKAGE = "studio.scenario.krstudio.creator"
LABEL = "剧本制作台·创作版"
MAP_HELP_URL = "http://www.ageofcivilizationsgame.com/map_editor.html"
STANDALONE = HERE.parent / "studio-interop/standalone/package.py"
SPEC = importlib.util.spec_from_file_location("studio_standalone_packager", STANDALONE)
standalone = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(standalone)


def patch_bridge(source):
    description = "Ljava/lang/String;Ljava/lang/String;I"
    bridge = "Lstudio/scenario/files/Studio$Bridge;"
    source = edit(source, f""".method public declared-synchronized begin({description})Z
    .registers 10
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation
""", f""".method public begin({description})Z
    .locals 1
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation

    const v0, 0x8000000

    if-eqz p2, :open

    const-string v0, "-global-unsigned.apk"

    invoke-virtual {{p2, v0}}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v0

    if-nez v0, :legacy_rebuild

    const-string v0, "-global-resources.zip"

    invoke-virtual {{p2, v0}}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v0

    if-nez v0, :legacy_rebuild

    const v0, 0x8000000

    goto :open

    :legacy_rebuild
    const v0, 0x7fffffff

    :open
    invoke-direct {{p0, p1, p2, p3, v0}}, {bridge}->beginFile({description}I)Z

    move-result v0

    return v0
.end method

.method public exportLimit(I)I
    .locals 1
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation

    const/4 v0, 0x1

    if-ne p1, v0, :global

    const v0, 0xa000000

    return v0

    :global
    const/4 v0, 0x2

    if-eq p1, v0, :large

    const/4 v0, 0x3

    if-eq p1, v0, :large

    const/4 v0, 0x4

    if-ne p1, v0, :unknown

    const v0, 0x8000000

    return v0

    :unknown
    const/4 v0, 0x0

    return v0

    :large
    const v0, 0x7fffffff

    return v0
.end method

.method public beginExport({description}I)Z
    .locals 1
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation

    invoke-virtual {{p0, p4}}, {bridge}->exportLimit(I)I

    move-result v0

    invoke-direct {{p0, p1, p2, p3, v0}}, {bridge}->beginFile({description}I)Z

    move-result v0

    return v0
.end method

.method private declared-synchronized beginFile({description}I)Z
    .registers 11
""")
    source = edit(source, """    int-to-long v2, p3

    const-wide/32 v4, 0x8000000

    cmp-long v2, v2, v4

    if-lez v2, :cond_40

    goto :goto_74""", """    if-gt p3, p4, :goto_74""")
    return edit(source, """    sget-object v1, Ljava/util/Locale;->ROOT:Ljava/util/Locale;

    invoke-virtual {p1, v1}, Ljava/lang/String;->toLowerCase(Ljava/util/Locale;)Ljava/lang/String;

    move-result-object v1

    const-string v2, ".json"

    invoke-virtual {v1, v2}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v1

    if-eqz v1, :cond_1e

    const-string v1, "application/json"

    goto :goto_20

    :cond_1e
    const-string v1, "application/octet-stream"
""", """    invoke-static {p1}, Lstudio/scenario/files/Studio$Bridge;->saveMime(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v1
""") + """
.method private static saveMime(Ljava/lang/String;)Ljava/lang/String;
    .registers 3

    sget-object v0, Ljava/util/Locale;->ROOT:Ljava/util/Locale;

    invoke-virtual {p0, v0}, Ljava/lang/String;->toLowerCase(Ljava/util/Locale;)Ljava/lang/String;

    move-result-object p0

    const-string v0, ".apk"

    invoke-virtual {p0, v0}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v1

    if-eqz v1, :zip

    const-string v0, "application/vnd.android.package-archive"

    return-object v0

    :zip
    const-string v0, ".zip"

    invoke-virtual {p0, v0}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v1

    if-eqz v1, :png

    const-string v0, "application/zip"

    return-object v0

    :png
    const-string v0, ".png"

    invoke-virtual {p0, v0}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v1

    if-eqz v1, :json

    const-string v0, "image/png"

    return-object v0

    :json
    const-string v0, ".json"

    invoke-virtual {p0, v0}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v1

    if-eqz v1, :binary

    const-string v0, "application/json"

    return-object v0

    :binary
    const-string v0, "application/octet-stream"

    return-object v0
.end method

.method public openMapEditorHelp()V
    .registers 3
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation

    iget-object v0, p0, Lstudio/scenario/files/Studio$Bridge;->this$0:Lstudio/scenario/files/Studio;

    new-instance v1, Lstudio/scenario/files/MapEditorHelp;

    invoke-direct {v1, v0}, Lstudio/scenario/files/MapEditorHelp;-><init>(Lstudio/scenario/files/Studio;)V

    invoke-virtual {v0, v1}, Lstudio/scenario/files/Studio;->runOnUiThread(Ljava/lang/Runnable;)V

    return-void
.end method
"""


def studio_dex(args, work):
    original = work / "original.dex"
    assembled = work / "classes.dex"
    smali = work / "smali"
    with ZipFile(args.original_apk) as apk:
        original.write_bytes(apk.read("classes.dex"))
    jars = sorted(args.smali_jars.resolve().glob("*.jar"))
    if not any(path.name.startswith("smali-baksmali-") for path in jars):
        raise ValueError("smali 目录缺少 baksmali 及依赖 JAR")
    java = (args.java, "-cp", os.pathsep.join(map(str, jars)))
    standalone.run(*java, "com.android.tools.smali.baksmali.Main", "disassemble", original, "-o", smali)
    bridge = smali / "studio/scenario/files/Studio$Bridge.smali"
    bridge.write_text(patch_bridge(bridge.read_text(encoding="utf-8")), encoding="utf-8")
    bridge.with_name("MapEditorHelp.smali").write_text(map_help_class(), encoding="utf-8")
    standalone.run(*java, "com.android.tools.smali.smali.Main", "assemble", "--api", "24",
                   smali, "-o", assembled)
    return assembled.read_bytes()


def map_help_class():
    return """.class final Lstudio/scenario/files/MapEditorHelp;
.super Ljava/lang/Object;
.implements Ljava/lang/Runnable;

.field private final activity:Lstudio/scenario/files/Studio;

.method constructor <init>(Lstudio/scenario/files/Studio;)V
    .registers 2

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    iput-object p1, p0, Lstudio/scenario/files/MapEditorHelp;->activity:Lstudio/scenario/files/Studio;

    return-void
.end method

.method public run()V
    .registers 4

    iget-object v0, p0, Lstudio/scenario/files/MapEditorHelp;->activity:Lstudio/scenario/files/Studio;

    invoke-virtual {v0}, Lstudio/scenario/files/Studio;->isFinishing()Z

    move-result v1

    if-nez v1, :return

    :try_start_launch
    const-string v1, "MAP_EDITOR_HELP_URL"

    invoke-static {v1}, Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;

    move-result-object v1

    new-instance v2, Landroid/content/Intent;

    const-string p0, "android.intent.action.VIEW"

    invoke-direct {v2, p0, v1}, Landroid/content/Intent;-><init>(Ljava/lang/String;Landroid/net/Uri;)V

    invoke-virtual {v0, v2}, Lstudio/scenario/files/Studio;->startActivity(Landroid/content/Intent;)V
    :try_end_launch
    .catch Landroid/content/ActivityNotFoundException; {:try_start_launch .. :try_end_launch} :browser_missing
    .catch Ljava/lang/SecurityException; {:try_start_launch .. :try_end_launch} :browser_missing

    :return
    return-void

    :browser_missing
    move-exception v1

    const-string v1, "无法打开浏览器，可复制原地图制作地址。"

    const/4 v2, 0x1

    invoke-static {v0, v1, v2}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;

    move-result-object v0

    invoke-virtual {v0}, Landroid/widget/Toast;->show()V

    return-void
.end method
""".replace("MAP_EDITOR_HELP_URL", MAP_HELP_URL)


def check_manifest(tools, apk, env):
    aapt = standalone.executable(tools, "aapt2")
    badging = standalone.run(aapt, "dump", "badging", apk, env=env, capture=True)
    for marker in (f"package: name='{PACKAGE}' versionCode='26' versionName='1.24'",
                   f"launchable-activity: name='{standalone.ACTIVITY}'",
                   f"application: label='{LABEL}'", "targetSdkVersion:'34'"):
        if marker not in badging:
            raise ValueError(f"APK 清单未通过检查 · {marker}")
    if not re.search(r"^(?:minSdkVersion|sdkVersion):'24'$", badging, re.MULTILINE):
        raise ValueError("APK 清单最低 SDK 不是 24")
    if re.search(r"^uses-permission", badging, re.MULTILINE):
        raise ValueError("APK 清单出现额外权限")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--original-apk", type=Path, default=BASE)
    parser.add_argument("--html", type=Path, required=True)
    parser.add_argument("--build-tools", type=Path, required=True)
    parser.add_argument("--android-jar", type=Path, required=True)
    parser.add_argument("--smali-jars", type=Path, required=True)
    parser.add_argument("--java", default="java")
    parser.add_argument("--keystore", type=Path, required=True)
    parser.add_argument("--alias", default="krstudio-release")
    parser.add_argument("--password-file", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if not args.android_jar.is_file():
        parser.error("需要含框架资源的 SDK android.jar")
    if not args.password_file.is_file() or os.name == "posix" and args.password_file.stat().st_mode & 0o077:
        parser.error("签名口令应保存在只有当前用户可读的文件")
    if args.output.exists():
        parser.error("输出文件已存在，请使用新路径")
    if hashlib.sha256(args.original_apk.read_bytes()).hexdigest() != BASE_SHA:
        raise ValueError("原工作台 APK 的 SHA-256 与发布的 1.11 模组版不同")
    html = args.html.read_bytes()
    if not html.strip():
        raise ValueError("studio.html 为空")
    html.decode("utf-8")
    tools = args.build_tools.resolve()
    env = standalone.directory_tools_env(tools)
    signer = tools / "lib/apksigner.jar"
    if not signer.is_file():
        raise ValueError("build-tools 缺少 lib/apksigner.jar")
    password = "file:" + str(args.password_file.resolve())
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".studio-package-", dir=args.output.parent) as directory:
        work = Path(directory)
        dex = studio_dex(args, work)
        linked, raw, aligned, signed = (work / name for name in ("linked.apk", "raw.apk", "aligned.apk", "signed.apk"))
        standalone.run(standalone.executable(tools, "aapt2"), "link", "-I", args.android_jar,
                       "--manifest", MANIFEST, "-o", linked, env=env)
        standalone.add_payload(linked, raw, dex, html)
        zipalign = standalone.executable(tools, "zipalign")
        standalone.run(zipalign, "-f", "4", raw, aligned, env=env)
        base_signer = (args.java, "-jar", signer)
        standalone.run(*base_signer, "sign", "--ks", args.keystore.resolve(), "--ks-key-alias", args.alias,
                       "--ks-pass", password, "--v1-signing-enabled", "false",
                       "--v2-signing-enabled", "true", "--v3-signing-enabled", "false",
                       "--v4-signing-enabled", "false", "--out", signed, aligned)
        signature = standalone.run(*base_signer, "verify", "--verbose", signed, capture=True)
        if "Verified using v2 scheme (APK Signature Scheme v2): true" not in signature:
            raise ValueError("APK 未通过 v2 签名校验")
        standalone.run(zipalign, "-c", "4", signed, env=env)
        check_manifest(tools, signed, env)
        with ZipFile(signed) as output:
            allowed = {"AndroidManifest.xml", "resources.arsc", "classes.dex", "assets/studio.html"}
            if (len(output.namelist()) != len(allowed) or set(output.namelist()) != allowed
                    or output.testzip() is not None or output.read("classes.dex") != dex
                    or output.read("assets/studio.html") != html):
                raise ValueError("APK 分片、字节或 ZIP CRC 校验失败")
        os.link(signed, args.output)
    print(hashlib.sha256(args.output.read_bytes()).hexdigest(), args.output)


if __name__ == "__main__":
    main()
