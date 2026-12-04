#!/usr/bin/env python3
"""生成可下载的 1.12.1 制作台、游戏互通补丁、源码及 3 MiB 分卷。"""

import argparse
import base64
import hashlib
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import zlib

from package_kr_file_authority import split_patch, write_zip


ROOT = Path(__file__).resolve().parents[1]
BASELINE = "0e9029ed148734ec076f543406bb7aa9be973e1f"
APK = "剧本制作台_1.12.1.apk"
PATCH = "AoC2_v399s3_编辑器互通补丁.zip"
SOURCE = "源码与验收.zip"
GUIDE = "手机安装与验证.md"
VERIFICATION = "功能与验收.md"
BUNDLE = "AoC2_编辑器互通_完整下载.zip"
CHECKSUMS = "SHA256SUMS.txt"
RELEASE = ROOT / "release/v399s3-studio-1.12.1"
SOURCE_ROOTS = (
    "scripts/build388.py",
    "scripts/build_kr_editor_interop.py",
    "scripts/kr_editor_interop/",
    "scripts/package_kr_studio_editors.py",
    "src/v399s3-editor-interop/",
    "tests/studio-parity/",
    "tests/v399s3-editor-interop/",
    "tools/studio-parity/",
    "tools/studio-interop/",
    "release/v399s3-studio-1.12.1/" + GUIDE,
)
SOURCE_SUFFIXES = {".css", ".html", ".java", ".js", ".json", ".md", ".mjs", ".py", ".sh", ".smali", ".xml"}
LANGUAGES = {".py": "python", ".js": "javascript", ".mjs": "javascript", ".sh": "bash", ".md": "markdown"}


def git(*args):
    return subprocess.run(
        ["git", "-C", ROOT, *args], check=True, stdout=subprocess.PIPE,
    ).stdout


def git_paths(*args):
    return {item.decode("utf-8") for item in git(*args).split(b"\0") if item}


def changed_sources():
    tracked = git_paths("diff", "--name-only", "--no-renames", "-z", BASELINE, "--")
    untracked = git_paths("ls-files", "--others", "--exclude-standard", "-z")
    allowed = lambda name: any(name.startswith(root) if root.endswith("/") else name == root for root in SOURCE_ROOTS)
    source = {}
    removed = []
    for name in sorted(tracked | untracked):
        if not allowed(name) or Path(name).suffix not in SOURCE_SUFFIXES:
            continue
        path = ROOT / name
        if path.is_symlink():
            raise ValueError("源码路径不能使用符号链接 · " + name)
        if path.is_file():
            if not path.resolve().is_relative_to(ROOT):
                raise ValueError("源码路径超出仓库 · " + name)
            data = path.read_bytes()
            data.decode("utf-8")
            source[name] = data
        elif name in tracked:
            removed.append(name)
    if not any(name.startswith("tools/studio-parity/") for name in source):
        raise ValueError("缺少完整编辑版工作台改动")
    return source, removed


def verify_dex(data):
    if not re.fullmatch(rb"dex\n[0-9]{3}\0", data[:8]) or len(data) < 112:
        raise ValueError("游戏补丁输入应为完整的 classes.dex")
    if struct.unpack_from("<I", data, 32)[0] != len(data):
        raise ValueError("游戏 DEX 的声明长度不符")
    if hashlib.sha1(data[32:]).digest() != data[12:32] or zlib.adler32(data[12:]) != struct.unpack_from("<I", data, 8)[0]:
        raise ValueError("游戏 DEX 的内部校验不符")


def verify_apk(path):
    with ZipFile(path) as archive:
        allowed = {"AndroidManifest.xml", "resources.arsc", "classes.dex", "assets/studio.html"}
        if not allowed.issubset(archive.namelist()) or len(set(archive.namelist())) != len(archive.namelist()) or archive.testzip():
            raise ValueError("制作台 APK 缺少必要文件或 CRC 不符")
        if any(name.startswith("assets/") and name != "assets/studio.html" for name in archive.namelist()):
            raise ValueError("制作台 APK 不应包含游戏资产")
        verify_dex(archive.read("classes.dex"))
        html = archive.read("assets/studio.html").decode("utf-8")
        frame = re.search(r'<script id="page-events" type="application/octet-stream">([^<]+)</script>', html)
        if not frame or "function blockHeaderInput(event)" not in html:
            raise ValueError("制作台 APK 缺少 1.12.1 编辑器页面或顶栏防重复打开修复")
        events = base64.b64decode(frame[1], validate=True)
        if b"globalMapTools" not in events or b"studioIndustryData" not in events:
            raise ValueError("制作台 APK 需要最终完整工作台页面")
    with path.open("rb") as reader:
        reader.seek(archive.start_dir - 16)
        if reader.read(16) != b"APK Sig Block 42":
            raise ValueError("制作台 APK 缺少签名块，请使用 package.py 生成已验签的版本")


def digest(data):
    return hashlib.sha256(data).hexdigest()


def build_instructions(dex_sha, apk_sha, removed):
    text = f"""# 源码、构建和验收

基线提交为 `{BASELINE}`（已发布的游戏编辑器与制作台互通版）。`repo/` 下按仓库路径存放所有本次改动的完整文件。

```sh
git checkout {BASELINE}
cp -a /path/to/unpacked-source/repo/. .
```

游戏 DEX 的 SHA-256 为 `{dex_sha}`。正式制作台 APK 的 SHA-256 为 `{apk_sha}`。

构建使用 Python 3.12、JDK 21、Android SDK 34 和 Build Tools 34，另需仓库构建器所用的 smali/baksmali、dexlib2、其依赖 JAR 及 R8。设置以下环境变量，其值由本机安装位置决定。

- `JAVA_HOME` 指向 JDK 21。
- `ANDROID_JAR` 指向 Android SDK 34 的 `android.jar`。
- `ANDROID_BUILD_TOOLS` 指向含 `aapt2`、`zipalign` 和 `lib/apksigner.jar` 的目录。
- `AOC2_TOOLCHAIN` 指向含构建器 JAR 目录 `jars` 的工具根目录。
- `STUDIO_KEYSTORE` 和 `STUDIO_PASSWORD_FILE` 指向本地签名密钥库和权限受限的口令文件。为新安装生成自己的签名密钥。同签名才能覆盖已有安装。

```sh
mkdir -p build/studio-editors
python3 scripts/build_kr_editor_interop.py --tools "$AOC2_TOOLCHAIN" --jdk "$JAVA_HOME" --android-jar "$ANDROID_JAR" --output build/studio-editors/classes.dex
python3 tools/studio-parity/build.py --output build/studio-editors/studio.html
python3 tools/studio-parity/package.py --html build/studio-editors/studio.html --build-tools "$ANDROID_BUILD_TOOLS" --android-jar "$ANDROID_JAR" --smali-jars "$AOC2_TOOLCHAIN/jars" --java "$JAVA_HOME/bin/java" --keystore "$STUDIO_KEYSTORE" --password-file "$STUDIO_PASSWORD_FILE" --output build/studio-editors/krstudio.apk
python3 scripts/package_kr_studio_editors.py --apk build/studio-editors/krstudio.apk --dex build/studio-editors/classes.dex --output build/studio-editors/release
```

默认构建从仓库已发布的本地归属恢复包提取固定 c85 DEX，并从仓库已发布的兼容版 1.11 APK 提取原工作台页面。源码包所列 APK 校验值对应正式签名的发行文件。使用自己的签名密钥会改变 APK 校验值。

## 复验

```sh
python3 -m unittest discover -s tests/studio-parity -p 'test_*.py'
"$JAVA_HOME/bin/java" -jar "$ANDROID_BUILD_TOOLS/lib/apksigner.jar" verify --verbose build/studio-editors/krstudio.apk
"$ANDROID_BUILD_TOOLS/zipalign" -c 4 build/studio-editors/krstudio.apk
(cd build/studio-editors/release && sha256sum -c SHA256SUMS.txt)
```

工作台验收需要 Node.js、Chromium 和 Python 的 Playwright。游戏 JVM 及 ART 测试的入口位于 `tests/v399s3-editor-interop/`。与发布文件一起提供的验收记录注明实际运行范围。
"""
    if removed:
        text += "\n覆盖完整文件后删除以下基线文件。\n\n" + "".join(f"- `{name}`\n" for name in removed)
    return text


def full_code(sources):
    chapters = ["# 完整改动代码\n"]
    for name, data in sorted(sources.items()):
        body = data.decode("utf-8")
        fence = "`" * max(3, 1 + max(map(len, re.findall(r"`+", body)), default=0))
        ending = "" if body.endswith("\n") else "\n"
        language = LANGUAGES.get(Path(name).suffix, Path(name).suffix[1:])
        chapters.append(f"## {name}\n\n{fence}{language}\n{body}{ending}{fence}\n")
    return "\n".join(chapters).encode("utf-8")


def package(apk, dex, stage, guide, verification):
    verify_apk(apk)
    data = dex.read_bytes()
    verify_dex(data)
    shutil.copyfile(apk, stage / APK)
    write_zip(stage / PATCH, {"classes.dex": data})
    source, removed = changed_sources()
    instructions = build_instructions(digest(data), digest(apk.read_bytes()), removed)
    record = {f"repo/{name}": value for name, value in source.items()}
    record["构建与复验.md"] = instructions.encode("utf-8")
    record["完整改动代码.md"] = full_code(source)
    names = [APK, PATCH, SOURCE, GUIDE]
    if verification:
        notes = verification.read_text(encoding="utf-8").encode("utf-8")
        record[VERIFICATION] = notes
        (stage / VERIFICATION).write_bytes(notes)
        names.append(VERIFICATION)
    write_zip(stage / SOURCE, record)
    guide_text = guide.read_text(encoding="utf-8")
    (stage / GUIDE).write_text(guide_text, encoding="utf-8")
    components = {name: (stage / name).read_bytes() for name in names}
    components[CHECKSUMS] = "".join(f"{digest(data)}  {name}\n" for name, data in components.items()).encode("utf-8")
    write_zip(stage / BUNDLE, components)
    parts = split_patch(stage / BUNDLE, 3 * 1024 * 1024)
    files = [stage / name for name in (*names, BUNDLE)] + parts
    hashes = "".join(f"{digest(path.read_bytes())}  {path.relative_to(stage).as_posix()}\n" for path in files)
    (stage / CHECKSUMS).write_text(hashes, encoding="utf-8")
    return hashes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", required=True, type=Path, help="已验签的 1.12.1 完整工作台 APK")
    parser.add_argument("--dex", required=True, type=Path, help="游戏互通版最终 classes.dex")
    parser.add_argument("--output", required=True, type=Path, help="新发行目录")
    parser.add_argument("--guide", default=RELEASE / GUIDE, type=Path)
    parser.add_argument("--verification", type=Path, help="可选的发行验收 Markdown")
    args = parser.parse_args()
    if args.output.exists():
        parser.error("输出目录已存在，请选择新目录")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".kr-studio-editors-", dir=args.output.parent) as temporary:
        stage = Path(temporary) / "release"
        stage.mkdir()
        hashes = package(args.apk, args.dex, stage, args.guide, args.verification)
        os.rename(stage, args.output)
    print(hashes, end="")


if __name__ == "__main__":
    main()
