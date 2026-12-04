#!/usr/bin/env python3
"""打包 v399s5 的政党资料，保留正式版本和 KR 原稿。"""
import argparse
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from check_kr_scenario import Report, catalog_document, check_party_links
from package_v399s4_screen import HD_MANIFEST, ROOT, publish, sha256, split_patch, write_zip

BASE = ROOT / "release/v399s5"
RELEASE = ROOT / "release/v399s5-party"
BASE_GAME = "AoC2-v399s5-Game.zip"
BASE_KR = "kaissreich.zip"
PATCH = "AoC2-v399s5-Party-Assets.zip"
EXTERNAL = "AoC2-v399s5-Party-External.zip"
STUDIO_KR = "kaissreich-Party-Studio.zip"
GAME = "AoC2-v399s5-Party-Game.zip"
GUIDE = "安装与作者说明.md"
SUMS = "SHA256SUMS.txt"
PART_SIZE = 3 * 1024 * 1024
BASE_HASHES = {
    BASE_GAME: "6772b202f66994284bd76b9200b42ed57a39214a8c5522f1421aa74178174f89",
    BASE_KR: "558dd4fbc92c00f0bed3568fbfe0b2646ddcd7adcfdef102c759d8becbc14b9b",
}
PARTY_PATHS = ("assets/frontline/parties.json", "assets/frontline/political_rules.json")
GAME_PATHS = {
    "classes.dex", HD_MANIFEST, "assets/game/languages/Bundle.properties",
    "assets/game/languages/civilizations/Bundle.properties",
}


def checked_bytes(path, expected):
    data = path.read_bytes()
    if sha256(data) != expected:
        raise ValueError("发布基底校验不匹配 · " + str(path))
    return data


def members(path):
    with ZipFile(path) as archive:
        names = archive.namelist()
        if len(names) != len(set(names)) or archive.testzip() is not None:
            raise ValueError("ZIP 重名或 CRC 错误 · " + str(path))
        return {name: archive.read(name) for name in names}


def read_catalog(path):
    data = path.read_bytes()
    try:
        catalog_document(data, path.stem)
    except ValueError as error:
        raise ValueError(f"政党资料格式错误 · {path}: {error}") from error
    return data


def package(stage):
    for name, digest in BASE_HASHES.items():
        checked_bytes(BASE / name, digest)
    game = members(BASE / BASE_GAME)
    scenario = members(BASE / BASE_KR)
    if set(game) != GAME_PATHS:
        raise ValueError("游戏基底的四个成员不匹配")
    if len(scenario) != 27 or any(not path.startswith("kaissreich/") for path in scenario):
        raise ValueError("KR 基底的 27 个剧本成员不匹配")
    catalogs = {path: read_catalog(ROOT / path) for path in PARTY_PATHS}
    report = Report()
    parties, politics = (catalog_document(catalogs[name], Path(name).stem) for name in PARTY_PATHS)
    check_party_links(report, parties, politics, "assets/frontline")
    if report.findings:
        raise ValueError("政党资料引用无效 · " + "\n".join("\t".join(row) for row in report.findings))
    contents = {
        PATCH: catalogs,
        EXTERNAL: {"AoC2_Frontline/" + Path(path).name: data for path, data in catalogs.items()},
        STUDIO_KR: {**scenario, **catalogs},
        GAME: {**game, **catalogs},
    }
    for name, payload in contents.items():
        path = stage / name
        write_zip(path, payload)
        if members(path) != payload:
            raise ValueError("ZIP 打包后字节不一致 · " + name)
    split_patch(stage / GAME, PART_SIZE)
    (stage / GUIDE).write_bytes((RELEASE / GUIDE).read_bytes())
    files = {path.relative_to(stage): path for path in sorted(stage.rglob("*")) if path.is_file()}
    hashes = "".join(f"{sha256(path.read_bytes())}  {name.as_posix()}\n" for name, path in files.items())
    files[Path(SUMS)] = stage / SUMS
    (stage / SUMS).write_text(hashes, encoding="utf-8")
    return files, hashes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=RELEASE)
    args = parser.parse_args()
    if args.output.resolve().is_relative_to(BASE):
        parser.error("输出目录不能位于正式 v399s5 基底内")
    with TemporaryDirectory(prefix="v399s5-party-") as work:
        files, hashes = package(Path(work))
        publish(files, [args.output])
    print(hashes, end="")


if __name__ == "__main__":
    main()
