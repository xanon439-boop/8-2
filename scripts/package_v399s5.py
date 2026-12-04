#!/usr/bin/env python3
"""打包 v399s5 游戏、同签名制作台与对应改动源码。"""
import argparse
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from build388 import ROOT
from check_v399s4_dex import check
from package_kr_studio_editors import full_code, verify_apk
from package_v399s4_screen import HD_MANIFEST, git_paths, publish, sha256, split_patch, write_zip
from package_v399s4_screen2 import certificate, output

BASE = "b9a78f5b8bdc7b16405dacc19e7733e1e5242dca"
OLD = ROOT / "release/v399s4-screen-2"
NOTES = Path("release/v399s5/安装与验收.md")
CODE = "完整改动代码.md"
SCENARIO = "kaissreich.zip"
SCENARIO_SHA256 = "558dd4fbc92c00f0bed3568fbfe0b2646ddcd7adcfdef102c759d8becbc14b9b"
LANGUAGES = ("assets/game/languages/Bundle.properties",
             "assets/game/languages/civilizations/Bundle.properties")
SOURCE_REQUIRED = {
    "scripts/build_v399s5.py", "scripts/package_v399s5.py",
    "scripts/v399s5_command.py", "scripts/v399s5_economy.py",
    "scripts/v399s5_scenario.py", "scripts/v399s5_screen.py",
    "tools/studio-parity/AndroidManifest.xml", "tools/studio-parity/build.py",
    "tools/studio-parity/package.py", NOTES.as_posix(), HD_MANIFEST, *LANGUAGES,
}
TEXT_SOURCES = {".py", ".js", ".java", ".xml", ".sh", ".css", ".html", ".smali",
                ".md", ".properties", ".tsv"}


def source_archive(path):
    scopes = ("assets", "scripts", "src", "tests", "tools")
    names = git_paths("diff", "--name-only", "--no-renames", "-z", BASE, "--", *scopes)
    names.update(git_paths("ls-files", "--others", "--exclude-standard", "-z", "--", *scopes))
    names.update((NOTES.as_posix(), HD_MANIFEST))
    if missing := SOURCE_REQUIRED - names:
        raise ValueError("源码包缺少文件 · " + "、".join(sorted(missing)))
    members, executable, code = {}, set(), {}
    for name in sorted(names):
        source = ROOT / name
        if source.is_symlink() or not source.resolve().is_relative_to(ROOT) or not source.is_file():
            raise ValueError("源码包成员无效 · " + name)
        key = "repo/" + name
        members[key] = source.read_bytes()
        if source.stat().st_mode & 0o111:
            executable.add(key)
        if name != NOTES.as_posix() and source.suffix in TEXT_SOURCES:
            code[name] = members[key]
    members[CODE] = full_code(code)
    members["构建与手机验收.md"] = members["repo/" + NOTES.as_posix()]
    write_zip(path, members, executable=executable)
    return members[CODE]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dex", required=True, type=Path)
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--studio-html", required=True, type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--build-tools", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--mirror", type=Path)
    args = parser.parse_args()
    check(args.dex)
    verify_apk(args.apk)
    actual = certificate(args.apk, args.java, args.build_tools)
    if actual != certificate(OLD / "KR-Studio-1.15.apk", args.java, args.build_tools):
        raise ValueError("制作台证书与正式 1.15 不同")
    badging = output(args.build_tools / "aapt2", "dump", "badging", args.apk)
    if "package: name='studio.scenario.krstudio' versionCode='18' versionName='1.16'" not in badging:
        raise ValueError("制作台版本或包名错误")
    with ZipFile(args.apk) as archive:
        if archive.read("assets/studio.html") != args.studio_html.read_bytes():
            raise ValueError("APK 内页与验收样本不同")
    game = args.dex.read_bytes()
    if game == (OLD / "classes.dex").read_bytes():
        raise ValueError("传入的是旧版游戏 DEX")
    scenario = (OLD / SCENARIO).read_bytes()
    if sha256(scenario) != SCENARIO_SHA256:
        raise ValueError("独立 KR 剧本与 screen-2 复验样本不一致")
    with TemporaryDirectory(prefix="aoc2-v399s5-package-") as work:
        stage = Path(work)
        (stage / "classes.dex").write_bytes(game)
        (stage / "KR-Studio-1.16.apk").write_bytes(args.apk.read_bytes())
        (stage / SCENARIO).write_bytes(scenario)
        (stage / NOTES.name).write_bytes((ROOT / NOTES).read_bytes())
        game_zip = stage / "AoC2-v399s5-Game.zip"
        resources = {n: (ROOT / n).read_bytes() for n in (*LANGUAGES, HD_MANIFEST)}
        write_zip(game_zip, {"classes.dex": game, **resources})
        split_patch(game_zip, 3 * 1024 * 1024)
        code = source_archive(stage / "AoC2-v399s5-Source.zip")
        (stage / CODE).write_bytes(code)
        files = {p.relative_to(stage): p for p in sorted(stage.rglob("*")) if p.is_file()}
        sums = stage / "SHA256SUMS.txt"
        sums.write_text("".join(f"{sha256(p.read_bytes())}  {n.as_posix()}\n" for n,p in files.items()), encoding="utf-8")
        files[Path(sums.name)] = sums
        publish(files, [args.output] + ([args.mirror] if args.mirror else []))
        print(sums.read_text(), end="")


if __name__ == "__main__":
    main()
