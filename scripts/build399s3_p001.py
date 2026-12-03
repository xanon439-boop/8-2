#!/usr/bin/env python3
"""从用户提供的 v399s3 原始 DEX 构建 P0-01 剧本索引补丁。"""
import argparse
import hashlib
import os
from pathlib import Path
import re
import tempfile
from zipfile import ZipFile, is_zipfile

from build388 import assemble
from patch388 import PKG


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/v399s3-p0-01"
ORIGINAL = ROOT / "release/v399s3/AoC2_v399s3_陆军行军与燃油效率调整.zip"
BASE_SHA256 = "60f819aeda36504ac6b12dc71d0cdbe16a5bc068ab9f2955ca0faa96def3e591"
METHODS = {
    "Game": ["setScenarioID(I)V"],
    "Game_Scenarios": ["loadGame_Scenarios(Z)V"],
    "ScenarioEvents399s": ["updateIndex()V"],
}


def patch_methods(tree):
    for owner, signatures in METHODS.items():
        path = tree / PKG / (owner + ".smali")
        text = path.read_text(encoding="utf-8")
        for signature in signatures:
            name = signature.split("(", 1)[0]
            method = (SOURCE / "smali" / f"{owner}.{name}.smali").read_text(encoding="utf-8").rstrip()
            pattern = re.compile(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
            matches = list(pattern.finditer(text))
            if len(matches) != 1 or not pattern.fullmatch(method):
                raise ValueError(f"找不到完整、唯一的对应方法 {owner}.{signature}")
            old = matches[0]
            if old[0].splitlines()[0] != method.splitlines()[0]:
                raise ValueError(f"方法访问标志或签名不符 {owner}.{signature}")
            text = text[:old.start()] + method + text[old.end():]
        path.write_text(text, encoding="utf-8")


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--base", type=Path, default=ORIGINAL, help="原始 v399s3 ZIP 或 classes.dex")
    cli.add_argument("--tools", type=Path, default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    cli.add_argument("--jdk", type=Path, help="JDK 21 目录")
    cli.add_argument("--output", type=Path, default=ROOT / "release/classes.dex")
    args = cli.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            base = archive.read("classes.dex")
    else:
        base = args.base.read_bytes()
    if hashlib.sha256(base).hexdigest() != BASE_SHA256:
        raise ValueError("底包与用户提供的 v399s3 不一致，请使用原始 ZIP 或其中的 classes.dex")
    helper = SOURCE / "java" / PKG / "ScenarioIndex399s.java"
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s3-p001-") as temporary:
        assemble(args, Path(temporary), base, patch_methods, [helper], [])


if __name__ == "__main__":
    main()
