#!/usr/bin/env python3
"""打包制作台 1.14、游戏导入补丁、示例、完整改动源码与 3 MiB 分卷。"""

import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from check_v399s4_dex import check, strings
from package_kr_file_authority import split_patch, write_zip
from package_kr_studio_editors import full_code, verify_apk, verify_dex


ROOT = Path(__file__).resolve().parents[1]
BASELINE_TAG = "v399s4-studio-1.13"
BASELINE_COMMIT = "29d52d495056e94ffe39db08e1e4065c505536af"
DOCS = ROOT / "release/v399s4-studio-1.14"
APK = "KR-Studio-1.14.apk"
IMPORT = "AoC2-v399s4-Studio114-Import.zip"
SOURCE = "Studio-1.14-Source.zip"
BUNDLE = "Studio-1.14-Full.zip"
GAME_EXAMPLE = "River-1440-Game.zip"
SCENARIO_EXAMPLE = "River-1440-Scenario.zip"
GUIDE = "安装与手机验证.md"
VERIFICATION = "修改与验收.md"
CHANGES = "修改文件清单.txt"
CODE = "完整改动代码.md"
CHECKSUMS = "SHA256SUMS.txt"


def digest(data):
    return hashlib.sha256(data).hexdigest()


def git(*args):
    return subprocess.check_output(["git", "-C", ROOT, *args])


def baseline():
    result = subprocess.run(
        ["git", "-C", ROOT, "rev-parse", "--verify", "--quiet", f"refs/tags/{BASELINE_TAG}^{{commit}}"],
        stdout=subprocess.PIPE, check=False,
    )
    if result.returncode == 0:
        return result.stdout.decode("ascii").strip()
    if result.returncode != 1:
        result.check_returncode()
    return git("rev-parse", "--verify", f"{BASELINE_COMMIT}^{{commit}}").decode("ascii").strip()


def changed_sources(commit):
    changes = git("diff", "--name-status", "--no-renames", "-z", commit, "--").decode("utf-8").split("\0")[:-1]
    recorded = dict(zip(changes[1::2], changes[::2], strict=True))
    for path in git("ls-files", "--others", "--exclude-standard", "-z").decode("utf-8").split("\0"):
        if path:
            recorded.setdefault(path, "A")

    required_docs = {f"{DOCS.relative_to(ROOT).as_posix()}/{name}" for name in (GUIDE, VERIFICATION)}
    included_roots = {"assets", "notes", "scripts", "src", "tests", "tools"}
    members, text, removed, executable = {}, {}, [], set()
    rows = [f"基线标签\t{BASELINE_TAG}", f"基线提交\t{commit}", "", "状态\tSHA-256\t仓库路径"]
    for name, status in sorted(recorded.items()):
        if name.split("/", 1)[0] not in included_roots and name not in required_docs:
            continue
        path = ROOT / name
        if path.is_symlink() or not path.resolve().is_relative_to(ROOT):
            raise ValueError("不接受超出仓库的路径或符号链接 · " + name)
        if status == "D":
            removed.append(name)
            rows.append(f"D\t-\t{name}")
            continue
        if status not in {"A", "M"} or not path.is_file():
            raise ValueError("无法读取改动文件 · " + name)
        data = path.read_bytes()
        member = "repo/" + name
        members[member] = data
        if path.stat().st_mode & 0o111:
            executable.add(member)
        rows.append(f"{status}\t{digest(data)}\t{name}")
        try:
            data.decode("utf-8")
        except UnicodeDecodeError:
            if name.split("/", 1)[0] in {"scripts", "src", "tests", "tools"}:
                raise ValueError("源文件须为 UTF-8 · " + name) from None
        else:
            if b"\0" not in data:
                text[name] = data

    essentials = required_docs | {
        "scripts/package_studio114.py", "scripts/build_studio114_exchange.py", "tools/studio-parity/build.py",
    }
    absent = sorted(name for name in essentials if "repo/" + name not in members)
    if absent:
        raise ValueError("源码增量缺少发行输入 · " + "、".join(absent))
    return members, text, removed, ("\n".join(rows) + "\n").encode("utf-8"), executable


def check_apk(path):
    verify_apk(path)
    with ZipFile(path) as archive:
        html = archive.read("assets/studio.html")
        for marker in (b"creatorChecks:studioCreatorChecks", b"id=\"creator-start\"", b"workbench.projects"):
            if marker not in html:
                raise ValueError("APK 缺少制作台 1.14 项目首页、草稿或统一检查")
        frames = {}
        for key in ("focus", "events"):
            found = re.search(rb'<script id="page-' + key.encode("ascii") + rb'" type="application/octet-stream">([^<]+)</script>', html)
            if not found:
                raise ValueError("APK 缺少编辑页 · " + key)
            frames[key] = base64.b64decode(found[1], validate=True)
        if b"focusHookDiagnostics" not in frames["focus"] or b"fullScenarioExport" not in frames["events"]:
            raise ValueError("APK 缺少 1.14 的原生事件检查或完整作品导出")


def zip_files(archive):
    names = archive.namelist()
    if len(names) != len(set(names)) or archive.testzip():
        raise ValueError("ZIP 有重复路径或 CRC 错误 · " + archive.filename)
    for entry in archive.infolist():
        name = entry.filename
        parts = name.removesuffix("/").split("/")
        if "\\" in name or any(part in {"", ".", ".."} for part in parts):
            raise ValueError("ZIP 有无效路径 · " + name)
    return {entry.filename for entry in archive.infolist() if not entry.is_dir()}


def example_manifest(archive, expected_name, other_name):
    files = zip_files(archive)
    if expected_name not in files or other_name in files:
        raise ValueError("示例 ZIP 根目录的交接清单不符 · " + expected_name)
    manifest = json.loads(archive.read(expected_name))
    if not isinstance(manifest, dict):
        raise ValueError("示例交接清单须为 JSON 对象 · " + expected_name)
    declared = manifest.get("files")
    if not isinstance(declared, dict) or set(declared) != files - {expected_name}:
        raise ValueError("示例交接清单与 ZIP 文件不一致 · " + expected_name)
    for name, expected in declared.items():
        if digest(archive.read(name)) != expected:
            raise ValueError("示例文件 SHA-256 不符 · " + name)
    return manifest


def verify_examples(folder):
    game_path, scenario_path = folder / GAME_EXAMPLE, folder / SCENARIO_EXAMPLE
    with ZipFile(game_path) as game, ZipFile(scenario_path) as scenario:
        base = example_manifest(game, "studio-base.json", "studio-project.json")
        handoff = example_manifest(scenario, "studio-project.json", "studio-base.json")
        metadata = base.get("scenario")
        tag = base.get("tag")
        if (base.get("version"), base.get("mode"), base.get("map"), base.get("sourceTag")) != (
            2, "new-edited", "Earth", "1440"
        ) or not isinstance(tag, str) or not re.fullmatch(r"[A-Za-z0-9_-]+", tag) or tag == "1440":
            raise ValueError("游戏示例须为根据 Earth 的 1440 剧本生成的一次导入包")
        if not isinstance(metadata, dict) or (metadata.get("year"), metadata.get("month"), metadata.get("day")) != (1440, 10, 10):
            raise ValueError("示例的开局日与原 1440 模板不符")
        template = metadata.get("template")
        if not isinstance(template, dict) or any(
            not isinstance(template.get(key), str) or not re.fullmatch(r"[0-9a-f]{64}", template[key])
            for key in ("main", "owners")
        ):
            raise ValueError("示例缺少原 1440 模板主档或归属表 SHA-256")

        if (handoff.get("format"), handoff.get("version"), handoff.get("map"), handoff.get("tag")) != (
            "aoc2-studio-project", 1, base["map"], tag
        ) or type(handoff["version"]) is not int:
            raise ValueError("作品示例的交接格式、版本、地图或标签不符")
        intent = handoff.get("intent")
        if not isinstance(intent, dict) or (intent.get("mode"), intent.get("sourceTag"), intent.get("scenario")) != (
            base["mode"], base["sourceTag"], metadata
        ):
            raise ValueError("作品示例未保留根据 1440 模板首次创建的来源信息")
        slots = intent.get("handoffSlots")
        if not isinstance(slots, list) or len(slots) != 1 or type(slots[0]) is not int or slots[0] not in {0, 1}:
            raise ValueError("作品示例的交接记录缺少有效的国家槽位")
        if "countrySlots" in base and base["countrySlots"] != slots:
            raise ValueError("两份示例的国家槽位不一致")

        prefix = f"assets/map/{base['map']}/scenarios/{tag}/"
        suffixes = ("", "_A", "_C", "_CONTENT.json", "_D", "_FOCUSES.json", "_HRE", "_INFO.json", "_PB", "_PD", "_W", "_Zetvl")
        expected = {prefix + tag + suffix for suffix in suffixes} | {f"{prefix}events/{tag}_E"}
        if set(base["files"]) != expected or set(handoff["files"]) != expected:
            raise ValueError("两份示例均须包含本次发行的 13 份剧本文件")
        for name in sorted(expected):
            if game.read(name) != scenario.read(name):
                raise ValueError("两份示例的剧本文件内容不同 · " + name)
    return [game_path, scenario_path]


def instructions(commit, apk_sha, dex_sha, removed):
    text = f"""# 构建与复验

源码以 `{BASELINE_TAG}` 对应的提交 `{commit}` 为基线。解压源码包后，`repo/` 按仓库路径保存本次新增或修改的完整文件，`{CODE}` 列出全文，也可单独下载。清单列明每个新增或修改文件的 SHA-256。

```bash
git checkout {commit}
cp -a /path/to/unpacked-source/repo/. .
chmod +x tests/studio114/run-art.sh
```
"""
    if removed:
        text += "\n覆盖后删除清单中标为 D 的基线文件。\n\n"
        text += "".join(f"- `{name}`\n" for name in removed)
    text += f"""
使用 Python 3.11 或更新版本、JDK 21、Android SDK 34、Build Tools 34、smali/baksmali 3.0.4 和 R8 8.5.35。设置 `JAVA_HOME`、`ANDROID_JAR`、`ANDROID_BUILD_TOOLS` 和 `AOC2_TOOLCHAIN`。制作台签名需要本地的 `STUDIO_KEYSTORE` 和 `STUDIO_PASSWORD_FILE`，口令文件应仅当前用户可读。正式制作台 APK 的 SHA-256 为 `{apk_sha}`。游戏 DEX 的 SHA-256 为 `{dex_sha}`。使用其他密钥签名会改变 APK 校验值。

```bash
mkdir -p build/studio114
python3 scripts/build_studio114_exchange.py --tools "$AOC2_TOOLCHAIN" --jdk "$JAVA_HOME" --output build/studio114/classes.dex
python3 scripts/check_v399s4_dex.py build/studio114/classes.dex
python3 tools/studio-parity/build.py --output build/studio114/studio.html
python3 tools/studio-parity/package.py --html build/studio114/studio.html --build-tools "$ANDROID_BUILD_TOOLS" --android-jar "$ANDROID_JAR" --smali-jars "$AOC2_TOOLCHAIN/jars" --java "$JAVA_HOME/bin/java" --keystore "$STUDIO_KEYSTORE" --password-file "$STUDIO_PASSWORD_FILE" --output build/studio114/{APK}
python3 scripts/package_studio114.py --apk build/studio114/{APK} --dex build/studio114/classes.dex --examples /path/to/studio114-examples --output build/studio114/download
(cd build/studio114/download && sha256sum -c {CHECKSUMS})
```

游戏构建默认从 1.13 发行的 `AoC2-v399s4-Game.zip` 读取 v399s4 DEX，制作台页面从仓库固定的 1.11 模组版 APK 构建。将两份示例 `{GAME_EXAMPLE}` 和 `{SCENARIO_EXAMPLE}` 放在 `--examples` 目录。可直接使用本次发行中的原始示例，也可在制作台从作者 Earth 的 1440 模板重做工作流，再按两种用途导出。从同一套输入打包时，ZIP 文件项顺序、时间戳和分卷大小固定。

## 复验环境

浏览器验收需要 Node.js、Chromium 和 Python Playwright。涉及实际游戏类、作者资源和 APK 往返的部分用例会在缺少相应输入时跳过。按下方示例填写实际路径，再从仓库根目录运行测试。

- `JAVA_HOME` 指向带 `bin/java` 和 `bin/javac` 的 JDK 21 目录。`STUDIO_ANDROID_JAR` 指向 Android SDK 34 的平台 `android.jar`。`STUDIO_GAME_JAR` 指向从 v399s4 游戏 DEX 用 dex2jar 转换的游戏类 JAR，供 Java 测试读回原生对象。
- `STUDIO_SPLIT_GAME_DIR` 放作者游戏资源的原始 `game.z01`、`game.z02`、`game.zip` 和合并后的 `combined.zip`。`STUDIO_GLOBAL_GAME` 指向该合并后的游戏资源 ZIP。
- `STUDIO_SPLIT_EARTH_DIR` 放作者 Earth 地图的原始 `Earth.z01`、`Earth.z02`、`Earth.z03`、`Earth.zip` 和合并后的 `combined.zip`。`STUDIO_EARTH_GAME` 指向该合并后的地图 ZIP。两套合并文件分别在对应分卷目录用 `zip -s 0 game.zip --out combined.zip` 和 `zip -s 0 Earth.zip --out combined.zip` 生成。
- `STUDIO_PROVINCE_SCENARIO` 指向从作者 Earth 资源解出的 `Earth/scenarios/kaissreich/`，用于实际 6,596 省剧本的读写测试。
- `AOC2_EARTH_FIXTURE` 可复用上述 Earth 分卷目录。`AOC2_EARTH_TARGET_APK` 指向包含匹配 Earth 版图资源的兼容游戏 APK，用于测试把地图修改包应用到游戏。

```bash
export JAVA_HOME=/path/to/jdk-21
export PATH="$JAVA_HOME/bin:$PATH"
export STUDIO_ANDROID_JAR=/path/to/android-sdk/platforms/android-34/android.jar
export STUDIO_GAME_JAR=/path/to/v399s4/game-classes.jar
export STUDIO_SPLIT_GAME_DIR=/path/to/author-assets/game
export STUDIO_GLOBAL_GAME="$STUDIO_SPLIT_GAME_DIR/combined.zip"
export STUDIO_SPLIT_EARTH_DIR=/path/to/author-assets/earth
export STUDIO_EARTH_GAME="$STUDIO_SPLIT_EARTH_DIR/combined.zip"
export STUDIO_PROVINCE_SCENARIO=/path/to/unpacked-earth/Earth/scenarios/kaissreich
export AOC2_EARTH_FIXTURE="$STUDIO_SPLIT_EARTH_DIR"
export AOC2_EARTH_TARGET_APK=/path/to/earth-compatible-game.apk

python3 -m unittest discover -s tests/studio-parity -p 'test_*.py'
"$JAVA_HOME/bin/java" -jar "$ANDROID_BUILD_TOOLS/lib/apksigner.jar" verify --verbose build/studio114/{APK}
"$ANDROID_BUILD_TOOLS/zipalign" -c 4 build/studio114/{APK}
```

制作台作者交接和 Android ART 原生导入的独立复现步骤见仓库的 `tests/studio114/README.md`（源码 ZIP 内的 `repo/tests/studio114/README.md`）。发行包的《修改与验收》注明实际复验范围。
"""
    return text.encode("utf-8")


def checksums(stage, files):
    return "".join(f"{digest(path.read_bytes())}  {path.relative_to(stage).as_posix()}\n"
                   for path in files).encode("utf-8")


def package(apk, dex, examples, stage):
    commit = baseline()
    members, text, removed, changes, executable = changed_sources(commit)
    check_apk(apk)
    dex_data = dex.read_bytes()
    verify_dex(dex_data)
    check(dex)
    if "new-edited" not in set(strings(dex_data)):
        raise ValueError("游戏 DEX 缺少已编辑空白剧本的一次导入协议")
    example_paths = verify_examples(examples)
    docs = {name: (DOCS / name).read_bytes() for name in (GUIDE, VERIFICATION)}

    shutil.copyfile(apk, stage / APK)
    write_zip(stage / IMPORT, {"classes.dex": dex_data})
    for example in example_paths:
        shutil.copyfile(example, stage / example.name)
    for name, data in {**docs, CHANGES: changes}.items():
        (stage / name).write_bytes(data)

    members[CHANGES] = changes
    members[CODE] = full_code(text)
    members["构建与复验.md"] = instructions(commit, digest(apk.read_bytes()), digest(dex_data), removed)
    write_zip(stage / SOURCE, members, executable=executable)
    code = stage / CODE
    code.write_bytes(members[CODE])

    files = [stage / name for name in (APK, IMPORT, SOURCE, GAME_EXAMPLE, SCENARIO_EXAMPLE, GUIDE, VERIFICATION, CHANGES)]
    contents = {path.name: path.read_bytes() for path in files}
    contents[CHECKSUMS] = checksums(stage, files)
    bundle = stage / BUNDLE
    write_zip(bundle, contents)
    parts = split_patch(bundle, 3 * 1024 * 1024)
    final_checksums = checksums(stage, [*files, code, bundle, *parts])
    (stage / CHECKSUMS).write_bytes(final_checksums)
    return final_checksums.decode("utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", required=True, type=Path, help="通过签名校验的制作台 1.14 APK")
    parser.add_argument("--dex", required=True, type=Path, help="基于原版 v399s4 构建的 1.14 游戏导入 DEX")
    parser.add_argument("--examples", required=True, type=Path, help="包含两份 River-1440 示例 ZIP 的目录")
    parser.add_argument("--output", required=True, type=Path, help="尚不存在的发行目录")
    args = parser.parse_args()
    if args.output.exists() or args.output.is_symlink():
        parser.error("输出目录已存在，请选择新目录")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".studio114-package-", dir=args.output.parent) as folder:
        stage = Path(folder) / "release"
        stage.mkdir()
        hashes = package(args.apk, args.dex, args.examples, stage)
        if args.output.exists() or args.output.is_symlink():
            parser.error("输出目录已存在，请选择新目录")
        os.rename(stage, args.output)
    print(hashes, end="")


if __name__ == "__main__":
    main()
