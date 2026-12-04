#!/usr/bin/env python3
"""把同版 DEX、可编辑配置和 Earth6596 剧本打包为内置覆盖包与独立本地剧本。"""
import argparse
import hashlib
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
TAG = "kaissreich"
SCENARIO_DIRECTORY = ROOT / "assets/map/Earth/scenarios" / TAG
SCENARIO = "kaissreich_6596_文件化完整剧本.zip"
PATCH = "AoC2_v399s3_剧本与配置文件优先.zip"


def write_zip(path, members, *, executable=()):
    with ZipFile(path, "w") as archive:
        for name, data in sorted(members.items()):
            entry = ZipInfo(name, (1980, 1, 1, 0, 0, 0))
            entry.create_system = 3
            mode = 0o100755 if name in executable else 0o100644
            entry.external_attr = mode << 16
            archive.writestr(entry, data, compress_type=ZIP_DEFLATED, compresslevel=9)
    with ZipFile(path) as archive:
        bad = archive.testzip()
        if bad:
            raise ValueError(f"{path.name} CRC 错误：{bad}")


def files_under(folder):
    return {f.relative_to(folder).as_posix(): f.read_bytes()
            for f in sorted(folder.rglob("*")) if f.is_file()}


def package(dex, output, scenario_directory):
    output.mkdir(parents=True, exist_ok=True)
    scenario_files = {TAG + "/" + name: data for name, data in files_under(scenario_directory).items()}
    write_zip(output / SCENARIO, scenario_files)
    subprocess.run([sys.executable, "-B", ROOT / "scripts/check_kr_scenario.py", output / SCENARIO], check=True)
    patch = {"classes.dex": dex.read_bytes()}
    patch.update({"assets/frontline/" + name: data for name, data in files_under(ROOT / "assets/frontline").items()})
    patch.update({"assets/map/Earth/scenarios/" + name: data for name, data in scenario_files.items()})
    write_zip(output / PATCH, patch)


def split_patch(path, size):
    if size <= 0:
        raise ValueError("分卷大小必须为正数")
    folder = path.parent / "分卷"
    folder.mkdir(exist_ok=True)
    parts = []
    with path.open("rb") as src:
        while piece := src.read(size):
            part = folder / (path.name + ".%03d" % (len(parts) + 1))
            part.write_bytes(piece)
            parts.append(part)
    verify = hashlib.sha256()
    for part in parts:
        verify.update(part.read_bytes())
    if verify.digest() != hashlib.sha256(path.read_bytes()).digest():
        raise ValueError("分卷还原校验不匹配")
    return parts


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--dex", type=Path, required=True)
    ap.add_argument("--output", type=Path, required=True)
    ap.add_argument("--scenario-directory", type=Path, default=SCENARIO_DIRECTORY,
                    help="要打包的 kaissreich 剧本目录，默认为仓库的 assets/map/Earth/scenarios/kaissreich")
    ap.add_argument("--part-size", type=int, default=5 * 1024 * 1024)
    args = ap.parse_args()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=args.output.parent) as temp:
        stage = Path(temp)
        package(args.dex, stage, args.scenario_directory)
        patch, scenario = stage / PATCH, stage / SCENARIO
        parts = split_patch(patch, args.part_size)
        files = [f.relative_to(stage) for f in [patch, scenario, *parts]]
        hashes = [hashlib.sha256((stage / name).read_bytes()).hexdigest() + "  " + name.as_posix() for name in files]
        manifest = Path("SHA256SUMS.txt")
        (stage / manifest).write_text("\n".join(hashes) + "\n", encoding="utf-8")
        old_parts = (args.output / "分卷").glob(PATCH + ".[0-9][0-9][0-9]")
        if any(part.relative_to(args.output) not in files for part in old_parts):
            raise ValueError("输出目录含另一版多余分卷，请换用新目录")
        (args.output / "分卷").mkdir(parents=True, exist_ok=True)
        for name in [*files, manifest]:
            (stage / name).replace(args.output / name)
    print(*hashes, sep="\n")


if __name__ == "__main__":
    main()
