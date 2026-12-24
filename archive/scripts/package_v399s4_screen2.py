#!/usr/bin/env python3
"""打包 v399s4-screen-2 游戏覆盖和同签名制作台 1.15 APK。"""

import argparse
import base64
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from check_v399s4_dex import check, strings
from package_kr_file_authority import files_under
from package_kr_studio_editors import full_code, verify_apk
from package_v399s4_screen import HD_MANIFEST, ROOT, git_paths, publish, sha256, split_patch, write_zip

VERSION = "v399s4-screen-2"
BASE_COMMIT = "db46d67029178c8bd0322001b271d0b91a11a501"
GAME_BASE_SHA256 = "955465dd8aecaef9b5b8068dc4e4dbab4a675f0749de3e46adc9ce219d348915"
STUDIO_BASE = ROOT / "release/v399s4-studio-1.14/KR-Studio-1.14.apk"
GUIDE = f"release/{VERSION}/安装与验收.md"
APK = "KR-Studio-1.15.apk"
GAME = VERSION + "-Game.zip"
SOURCE = VERSION + "-Source.zip"
SCENARIO = "kaissreich.zip"
SCENARIO_ROOT = ROOT / "assets/map/Earth/scenarios/kaissreich"
SUMS = "SHA256SUMS.txt"


def output(*command):
    return subprocess.check_output(command, text=True)


def certificate(apk, java, build_tools):
    result = output(java, "-jar", build_tools / "lib/apksigner.jar", "verify", "--verbose", "--print-certs", apk)
    certificates = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]{64})$", result, re.M)
    if "Verified using v2 scheme (APK Signature Scheme v2): true" not in result or len(certificates) != 1:
        raise ValueError("APK 须通过 v2 签名验证并只有一份签名证书")
    return certificates[0]


def verify_studio(apk, html, java, build_tools):
    verify_apk(apk)
    cert = certificate(apk, java, build_tools)
    if cert != certificate(STUDIO_BASE, java, build_tools):
        raise ValueError("制作台签名证书与正式 1.14 不符")
    info = output(build_tools / "aapt2", "dump", "badging", apk)
    if "package: name='studio.scenario.krstudio' versionCode='17' versionName='1.15'" not in info:
        raise ValueError("制作台 APK 包名或版本不符")
    with ZipFile(apk) as archive:
        asset = archive.read("assets/studio.html")
        if asset != html.read_bytes():
            raise ValueError("制作台 APK 的网页资产与已验收的构建页面不符")
        if not {"studio.html", "addJavascriptInterface"} <= set(strings(archive.read("classes.dex"))):
            raise ValueError("制作台 APK 缺少原生入口或网页桥接")
        events = re.search(rb'<script id="page-events" type="application/octet-stream">([^<]+)</script>', asset)
        if not events:
            raise ValueError("制作台 APK 缺少项目导入所在的事件编辑页")
        frame = base64.b64decode(events[1], validate=True)
        if (b"const options=studioDiscoverScenarioProjects(archiveEntries);" not in frame
                or b"function studioDiscoverScenarioProjects(entries)" not in frame):
            raise ValueError("制作台 APK 的项目导入入口未接入原生剧本识别")
    return cert


def write_native_scenario(path):
    members = files_under(SCENARIO_ROOT)
    if not {"kaissreich", "kaissreich_PD", "events/kaissreich_E", "preview.png"} <= members.keys():
        raise ValueError("原生 KR 剧本缺少主档、归属、事件或预览文件")
    if any(Path(name).name in {"studio-base.json", "studio-project.json"} for name in members):
        raise ValueError("原生 KR 剧本目录包含制作台清单")
    write_zip(path, {"kaissreich/" + name: data for name, data in members.items()})


def source_files():
    scopes = ("assets", "notes", "scripts", "src", "tests", "tools")
    paths = git_paths("diff", "--name-only", "--no-renames", "-z", BASE_COMMIT, "--", *scopes)
    paths |= git_paths("ls-files", "--others", "--exclude-standard", "-z", "--", *scopes)
    paths |= {HD_MANIFEST, GUIDE, "tools/jser.py"}
    required = {
        "scripts/build_v399s4_screen2.py", "scripts/package_v399s4_screen2.py",
        "tests/studio-parity/test_native_scenario_zip.py", "tools/jser.py",
        "tools/studio-parity/AndroidManifest.xml", "tools/studio-parity/build.py",
        "tools/studio-parity/package.py", HD_MANIFEST, GUIDE,
    }
    members, code, executable, deleted = {}, {}, set(), []
    for name in sorted(paths):
        path = ROOT / name
        if path.is_symlink() or not path.resolve().is_relative_to(ROOT):
            raise ValueError("源码包不接受符号链接或仓库外路径 · " + name)
        if not path.exists():
            deleted.append(name)
            continue
        member = "repo/" + name
        members[member] = path.read_bytes()
        if path.stat().st_mode & 0o111:
            executable.add(member)
        if name.startswith(("scripts/", "src/", "tests/", "tools/")) and path.suffix in (
            ".py", ".js", ".java", ".html", ".css", ".xml", ".md", ".sh", ".smali"
        ):
            code[name] = members[member]
    missing = sorted(name for name in required if "repo/" + name not in members)
    if missing:
        raise ValueError("源码包缺少 · " + "、".join(missing))
    return members, code, executable, deleted


def build_guide(dex_hash, apk_hash, html_hash, cert, deleted):
    text = f"""# 构建与复验

仓库基线为 `{BASE_COMMIT}`。游戏构建读取其中 screen-1 的 `classes.dex`，SHA-256 为 `{GAME_BASE_SHA256}`。本次成品 DEX SHA-256 为 `{dex_hash}`。制作台仍从固定的 1.11 基础 APK 生成独立应用，升级目标为正式 1.14。1.15 成品 APK SHA-256 为 `{apk_hash}`，内嵌 `assets/studio.html` SHA-256 为 `{html_hash}`，签名证书 SHA-256 为 `{cert}`。

```bash
git checkout {BASE_COMMIT}
cp -a /path/to/unpacked-source/repo/. .
```

按仓库路径复制完整改动。源码 ZIP 保存 Unix 可执行位。若解压器未还原权限，可用 `bash 路径/测试脚本.sh` 运行 shell 测试。复建旧发行请在其提交下使用原构建脚本；本版不会修改旧发行物。

需要 Python 3.11 或更新版、JDK 21、含圆角 API 的 Android SDK 34 平台、Build Tools 34 与原构建工具链。设置下列命令中的 `AOC2_TOOLCHAIN`、`JAVA_HOME`、`ANDROID_JAR`、`ANDROID_BUILD_TOOLS`、`STUDIO_KEYSTORE` 和 `STUDIO_PASSWORD_FILE`。口令文件只能由当前用户读取。正式覆盖安装必须使用原发布证书签名。

```bash
mkdir -p build/{VERSION}
python3 -B scripts/build_v399s4_screen2.py --tools "$AOC2_TOOLCHAIN" --jdk "$JAVA_HOME" --android-jar "$ANDROID_JAR" --output build/{VERSION}/classes.dex
python3 -B scripts/check_v399s4_dex.py build/{VERSION}/classes.dex
python3 -B tools/studio-parity/build.py --output build/{VERSION}/studio.html
python3 -B tools/studio-parity/package.py --html build/{VERSION}/studio.html --build-tools "$ANDROID_BUILD_TOOLS" --android-jar "$ANDROID_JAR" --smali-jars "$AOC2_TOOLCHAIN/jars" --java "$JAVA_HOME/bin/java" --keystore "$STUDIO_KEYSTORE" --password-file "$STUDIO_PASSWORD_FILE" --output build/{VERSION}/{APK}
python3 -B scripts/package_v399s4_screen2.py --dex build/{VERSION}/classes.dex --apk build/{VERSION}/{APK} --studio-html build/{VERSION}/studio.html --java "$JAVA_HOME/bin/java" --build-tools "$ANDROID_BUILD_TOOLS" --output build/{VERSION}/download
(cd build/{VERSION}/download && sha256sum -c {SUMS})
```

发布 ZIP 的成员按路径排序，时间戳设为 1980-01-01，覆盖包分卷大小为 3 MiB。证书验证、安装和功能复核见 [《安装与验收》](repo/{GUIDE})。源码 ZIP 同时提供原始目录树和完整代码块。

屏幕回归需要提取的 Android ART 运行时（含 `enter-art.sh`）、D8 或 R8 JAR，以及从同版游戏 DEX 转换的类库 JAR。设置可选的 `SCREEN_ADB_SERIAL` 可在 Android 12 或更新设备上追加系统安全区和触控检查。将成品反汇编到 `/path/to/smali` 以核对 DEX 调用。

```bash
export ART_RUNTIME=/path/to/extracted-art-runtime
export D8_JAR=/path/to/r8.jar
SCREEN_PATCH_LEVEL=2 bash tests/v399s4-screen/run-art.sh /path/to/game-classes.jar "$ANDROID_JAR" release/v399s4-screen-1/classes.dex build/{VERSION}/classes.dex
python3 -B tests/v399s4-screen/check-wiring.py --screen2 /path/to/smali
```

制作台测试从已签名 APK 读取实际网页资产，再在 Chromium 打开。需要 Python Playwright、Chromium 和作者 Earth 原始资源。将 Earth 分卷合并为一个 ZIP 作为测试来源。

```bash
export STUDIO_GLOBAL_EARTH=/path/to/author-earth/combined.zip
export STUDIO_NATIVE_TEST_APK=build/{VERSION}/{APK}
export STUDIO_NATIVE_RELEASE_KR=build/{VERSION}/download/{SCENARIO}
python3 -B -m unittest discover -s tests/studio-parity -p test_native_scenario_zip.py
```
"""
    if deleted:
        text += "\n从基线覆盖后删除下列文件。\n\n"
        text += "".join(f"- `{name}`\n" for name in deleted)
    return text.encode("utf-8")


def package(args, stage):
    dex = args.dex.read_bytes()
    digest = sha256(dex)
    if not dex.startswith(b"dex\n") or digest == GAME_BASE_SHA256:
        raise ValueError("请提供 screen-2 成品 classes.dex")
    if args.expect_sha256 and digest != args.expect_sha256.lower():
        raise ValueError("screen-2 DEX 与预期 SHA-256 不符")
    check(args.dex)
    cert = verify_studio(args.apk, args.studio_html, args.java, args.build_tools)
    apk = args.apk.read_bytes()
    members, code, executable, deleted = source_files()
    (stage / "classes.dex").write_bytes(dex)
    (stage / APK).write_bytes(apk)
    (stage / Path(GUIDE).name).write_bytes(members["repo/" + GUIDE])
    write_zip(stage / GAME, {"classes.dex": dex, HD_MANIFEST: members["repo/" + HD_MANIFEST]})
    write_native_scenario(stage / SCENARIO)
    members["构建与复验.md"] = build_guide(digest, sha256(apk), sha256(args.studio_html.read_bytes()), cert, deleted)
    members["完整改动代码.md"] = full_code(code)
    write_zip(stage / SOURCE, members, executable=executable)
    split_patch(stage / GAME, 3 * 1024 * 1024)
    files = {path.relative_to(stage): path for path in sorted(stage.rglob("*")) if path.is_file()}
    hashes = "".join(f"{sha256(path.read_bytes())}  {name.as_posix()}\n" for name, path in files.items())
    files[Path(SUMS)] = stage / SUMS
    (stage / SUMS).write_text(hashes, encoding="utf-8")
    return files, hashes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dex", required=True, type=Path)
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--studio-html", required=True, type=Path)
    parser.add_argument("--build-tools", required=True, type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--expect-sha256")
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--mirror", type=Path)
    args = parser.parse_args()
    with TemporaryDirectory(prefix=VERSION + "-release-") as folder:
        files, hashes = package(args, Path(folder))
        publish(files, [args.output] + ([args.mirror] if args.mirror else []))
    print(hashes, end="")


if __name__ == "__main__":
    main()
