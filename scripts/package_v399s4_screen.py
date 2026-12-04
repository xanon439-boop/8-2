#!/usr/bin/env python3
"""按固定目录和时间戳打包已构建的 v399s4-screen-1 游戏 DEX。"""

import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory

from build_v399s4_screen import DIGEST
from check_v399s4_dex import check
from package_kr_file_authority import split_patch, write_zip

ROOT = Path(__file__).resolve().parents[1]
BASE_COMMIT = "1a5f9bbac304c721f82e5b7be9b9f8d8ad9ecf08"
VERSION = "v399s4-screen-1"
RELEASE = ROOT / "release" / VERSION
HD_MANIFEST = "assets/map/backgrounds/AoC2_HD.assets.tsv"
GUIDE = "安装与手机验收.md"
GAME = VERSION + "-Game.zip"
SOURCE = VERSION + "-Source.zip"
SUMS = "SHA256SUMS.txt"


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def git_paths(*args):
    result = subprocess.check_output(["git", "-C", ROOT, *args])
    return {os.fsdecode(name) for name in result.split(b"\0") if name}


def source_files():
    paths = ("assets", "notes", "scripts", "src", "tests", "tools")
    names = git_paths("diff", "--name-only", "--no-renames", "-z", BASE_COMMIT, "--", *paths)
    names.update(git_paths("ls-files", "--others", "--exclude-standard", "-z", "--", *paths))
    names.update({HD_MANIFEST, (RELEASE / GUIDE).relative_to(ROOT).as_posix()})
    members, executable, deleted = {}, set(), []
    for name in sorted(names):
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
    required = {
        "repo/scripts/build_v399s4_screen.py", "repo/scripts/package_v399s4_screen.py",
        "repo/src/v399s4-screen/Margin358.java", "repo/src/v399s4-screen/MenuSurface.java",
        "repo/tests/v399s4-screen/run-art.sh", "repo/tests/v399s4-screen/check-wiring.py",
        "repo/" + HD_MANIFEST, "repo/" + (RELEASE / GUIDE).relative_to(ROOT).as_posix(),
    }
    if missing := required.difference(members):
        raise ValueError("源码包缺少文件 · " + "、".join(sorted(missing)))
    return members, executable, deleted


def build_guide(dex_hash, deleted):
    text = f"""# 构建与复验

仓库基线为制作台 1.14 配套 DEX 独立发行后的提交 `{BASE_COMMIT}`。其 `release/v399s4-studio-1.14/classes.dex` SHA-256 为 `{DIGEST}`。本次补丁成品 DEX SHA-256 为 `{dex_hash}`。

从独立工作树检出基线，再按原目录覆盖完整改动文件。源码包中的 `repo/` 对应仓库根目录。若解压工具不还原 Unix 可执行权限，可从源码 ZIP 的 Unix 模式核对需要恢复的脚本。

```bash
git checkout {BASE_COMMIT}
cp -a /path/to/unpacked-source/repo/. .
chmod +x tests/v399s4-screen/run-art.sh
```

安装 JDK 21、Android SDK 34（含圆角 API）、Python 3.11 或更新版以及所用构建工具链（smali/baksmali 3.0.4、R8 8.5.35）。设置 `JAVA_HOME`、`AOC2_TOOLCHAIN` 和 `ANDROID_JAR`（例如 Android SDK 34 平台目录的 `android.jar`）。从仓库根目录运行。

```bash
mkdir -p build/{VERSION}
python3 -B scripts/build_v399s4_screen.py --tools "$AOC2_TOOLCHAIN" --jdk "$JAVA_HOME" --android-jar "$ANDROID_JAR" --output build/{VERSION}/classes.dex
python3 -B scripts/check_v399s4_dex.py build/{VERSION}/classes.dex
python3 -B scripts/package_v399s4_screen.py --dex build/{VERSION}/classes.dex --output build/{VERSION}/download
(cd build/{VERSION}/download && sha256sum -c {SUMS})
```

发行 ZIP 按路径排序，成员时间戳固定为 1980-01-01，3 MiB 分卷直接按字节切开。以相同补丁文件、源码和 Python/zlib 环境复跑可对照 SHA-256。手机操作见 [《安装与手机验收》](repo/release/{VERSION}/{GUIDE})。

原生屏幕几何回归需要提取的 Android ART 运行时（含 `enter-art.sh`）、R8 或 D8 JAR，以及从同版游戏 DEX 转成的类库 JAR。脚本会分别用基线和新 DEX 运行探针。用 baksmali 解出成品 DEX 后，可运行 `python3 -B tests/v399s4-screen/check-wiring.py /path/to/smali-root` 核对启动、绘制和触控调用。

```bash
export ART_RUNTIME=/path/to/extracted-art-runtime
export D8_JAR=/path/to/r8.jar
tests/v399s4-screen/run-art.sh /path/to/game-classes.jar "$ANDROID_JAR" \\
    release/v399s4-studio-1.14/classes.dex build/{VERSION}/classes.dex
```
"""
    if deleted:
        text += "\n覆盖后按构建基线删除以下文件。\n\n"
        text += "".join(f"- `{name}`\n" for name in deleted)
    return text.encode("utf-8")


def package(dex, stage, expected_sha256):
    dex_data = dex.read_bytes()
    if not dex_data.startswith(b"dex\n"):
        raise ValueError("请提供独立的 classes.dex")
    check(dex)
    dex_hash = sha256(dex_data)
    if dex_hash == DIGEST or (expected_sha256 and dex_hash != expected_sha256.lower()):
        raise ValueError("成品 DEX 与预期不符")
    members, executable, deleted = source_files()
    (stage / "classes.dex").write_bytes(dex_data)
    (stage / GUIDE).write_bytes(members["repo/" + (RELEASE / GUIDE).relative_to(ROOT).as_posix()])
    write_zip(stage / GAME, {"classes.dex": dex_data, HD_MANIFEST: members["repo/" + HD_MANIFEST]})
    members["构建与复验.md"] = build_guide(dex_hash, deleted)
    write_zip(stage / SOURCE, members, executable=executable)
    split_patch(stage / GAME, 3 * 1024 * 1024)
    files = {
        file.relative_to(stage): file
        for file in sorted(stage.rglob("*")) if file.is_file()
    }
    hashes = "".join(f"{sha256(file.read_bytes())}  {name.as_posix()}\n" for name, file in files.items())
    (stage / SUMS).write_text(hashes, encoding="utf-8")
    files[Path(SUMS)] = stage / SUMS
    return files, hashes


def publish(files, destinations):
    for output in destinations:
        for name, source in files.items():
            target = output / name
            if target.is_symlink() or (target.exists() and
                    (not target.is_file() or target.read_bytes() != source.read_bytes())):
                raise ValueError("目标已有不同文件 · " + str(target))
    for output in destinations:
        for name, source in files.items():
            target = output / name
            if target.exists():
                continue
            target.parent.mkdir(parents=True, exist_ok=True)
            with TemporaryDirectory(prefix=".screen-package-", dir=target.parent) as temp:
                staged = Path(temp) / name.name
                shutil.copyfile(source, staged)
                staged.replace(target)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dex", required=True, type=Path, help="已构建的屏幕补丁 classes.dex")
    parser.add_argument("--output", required=True, type=Path, help="发行目录")
    parser.add_argument("--mirror", type=Path, help="可选共享下载目录")
    parser.add_argument("--expect-sha256", help="验收后的成品 DEX SHA-256")
    args = parser.parse_args()
    with TemporaryDirectory(prefix="v399s4-screen-release-") as folder:
        files, hashes = package(args.dex, Path(folder), args.expect_sha256)
        publish(files, [args.output] + ([args.mirror] if args.mirror else []))
    print(hashes, end="")


if __name__ == "__main__":
    main()
