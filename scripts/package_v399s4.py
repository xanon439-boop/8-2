#!/usr/bin/env python3
"""打包游戏覆盖文件、独立可导入剧本、制作台、完整修改源文件与分卷。"""
import argparse
import base64
import re
import hashlib
from pathlib import Path
import shutil
import subprocess
import sys
from zipfile import ZipFile

from check_v399s4_dex import check
from package_kr_file_authority import files_under, split_patch, write_zip
from package_kr_studio_editors import full_code, verify_apk

ROOT = Path(__file__).resolve().parents[1]
PREVIOUS = "e2f45fbd9fba709dbc08134bacb753fc236b2ff9"
TAG = "kaissreich"
DOCS = ROOT / "release/v399s4-studio-1.13"
PATCH = "AoC2-v399s4-Game.zip"
SCENARIO = "Kaiserreich-6596-Scenario.zip"
STUDIO = "KR-Studio-1.13.apk"
SOURCE = "v399s4-Source.zip"
BUNDLE = "AoC2-v399s4-Full.zip"


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def changed():
    tracked = subprocess.check_output(["git", "-C", ROOT, "diff", "--name-only", "-z", PREVIOUS, "--"])
    added = subprocess.check_output(["git", "-C", ROOT, "ls-files", "--others", "--exclude-standard", "-z"])
    return sorted({s.decode("utf8") for s in tracked.split(b"\0") + added.split(b"\0") if s})


def package(dex, apk, output):
    output.mkdir(parents=True, exist_ok=False)
    check(dex)
    verify_apk(apk)
    with ZipFile(apk) as installed:
        frame = re.search(rb'<script id="page-events" type="application/octet-stream">([^<]+)</script>',
                          installed.read("assets/studio.html"))
        page = base64.b64decode(frame[1], validate=True)
        if b"globalMapMigrationContext" not in page or b"_COMPAT.json" not in page:
            raise ValueError("制作台页面缺少地图迁移或剧本旁档")
    shutil.copyfile(apk, output / STUDIO)
    local = ROOT / "assets/map/Earth/scenarios" / TAG
    scenario = files_under(local)
    write_zip(output / SCENARIO, {TAG + "/" + name: data for name, data in scenario.items()})
    members = {"classes.dex": dex.read_bytes()}
    # Include externalized game defaults and recovery data along with the scenario.
    for folder in ("assets/frontline", "assets/map"):
        for name, data in files_under(ROOT / folder).items():
            members[folder + "/" + name] = data
    write_zip(output / PATCH, members)
    for package in (PATCH, SCENARIO):
        subprocess.run([sys.executable, "-B", ROOT / "scripts/check_kr_scenario.py", output / package], check=True)
    manifest = (DOCS / "修复与验收.md").read_bytes()
    guide = (DOCS / "安装与手机验证.md").read_bytes()
    paths = changed()
    sources = {name:(ROOT / name).read_bytes() for name in paths
               if name.split("/")[0] in {"scripts","src","tools","tests"} and (ROOT / name).is_file()}
    complete = full_code(sources)
    changes = ("\n".join(name for name in paths if not name.startswith("release/")) + "\n").encode("utf8")
    write_zip(output / SOURCE, {**{"repo/" + name: data for name,data in sources.items()},
                                "完整改动代码.md": complete, "修改文件清单.txt":changes,
                                "修复与验收.md":manifest, "安装与手机验证.md":guide,
                                **{"repo/" + name:data for name,data in members.items() if name.startswith("assets/")}})
    parts = [output / STUDIO, output / PATCH, output / SCENARIO, output / SOURCE]
    extras = {"修复与验收.md": manifest,"安装与手机验证.md": guide,"修改文件清单.txt":changes}
    for name,data in extras.items(): (output / name).write_bytes(data)
    package_hashes = "".join(f"{digest(file)}  {file.name}\n" for file in parts)
    write_zip(output / BUNDLE, {**{p.name:p.read_bytes() for p in parts}, **extras, "SHA256SUMS.txt": package_hashes.encode()})
    parts += [output / BUNDLE, *split_patch(output / BUNDLE, 3 * 1024 * 1024)]
    hashes = "".join(f"{digest(p)}  {p.relative_to(output).as_posix()}\n" for p in parts)
    (output / "SHA256SUMS.txt").write_text(hashes)
    print(hashes, end="")


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    for name in ("dex", "apk", "output"): ap.add_argument("--" + name, required=True, type=Path)
    a = ap.parse_args()
    package(a.dex, a.apk, a.output)
