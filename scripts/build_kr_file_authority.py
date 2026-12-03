#!/usr/bin/env python3
"""从 d9e1ad1 发布 DEX 重建剧本文件优先版本。"""
import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from build388 import assemble
from patch388 import PKG

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "release/v399s3-trade-arrival/AoC2_v399s3_贸易到货说明补丁.zip"
BASE_SHA256 = "4aaeb7d0a7084b5560d257af348d0de20792b44f45fb04662d0a0826fdf80155"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    with ZipFile(BASE) as source:
        dex = source.read("classes.dex")
    if hashlib.sha256(dex).hexdigest() != BASE_SHA256:
        raise ValueError("基础 DEX 与已核验的 d9e1ad1 发布版不同")
    from kr_file_authority import catalogs, events, focus, formations, mapdata, opening, politics

    def patch(tree):
        for module in (mapdata, opening, events, focus, catalogs, formations, politics):
            module.apply(tree / PKG)

    java = sorted((ROOT / "src/v399s3-file-authority").rglob("*.java"))
    with TemporaryDirectory(prefix="aoc2-file-authority-build-") as temp:
        work = Path(temp)
        source = ROOT / "src/v399s3-trade/TradeDeskData400.java"
        # 此构建复用已有贸易面板。gen_stubs 以 JVM 二进制名公开该面板的嵌套类型。
        original = source.read_text(encoding="utf-8")
        nested = "TradePanels399s.Figures"
        if original.count(nested) != 2:
            raise ValueError("需核对贸易面板 Figures 的类型引用")
        trade = work / source.name
        trade.write_text(original.replace(nested, "TradePanels399s$Figures"), encoding="utf-8")
        assemble(args, work, dex, patch, java + [trade], [])


if __name__ == "__main__":
    main()
