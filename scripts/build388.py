#!/usr/bin/env python3
"""从固定的 v387 DEX 生成可直接替换的 v388 classes.dex。"""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import tempfile
import zlib

from patch388 import PKG, patch

ROOT = Path(__file__).resolve().parents[1]
BASE = "59423bad0bef3b011d945870d316aa11f0a13f8a"
BASE_SHA256 = "7a5564a5f9c65b989258e97e4752053e6276ddb556ffae05015db3ef59a7a532"


def run(*args):
    subprocess.run([str(arg) for arg in args], check=True)


def build(args, work):
    if args.base:
        source = args.base.read_bytes()
    else:
        source = subprocess.check_output(["git", "-C", ROOT, "show", BASE + ":release/classes.dex"])
    if hashlib.sha256(source).hexdigest() != BASE_SHA256:
        raise ValueError("基础 DEX 的 SHA-256 不匹配，需要原始 v387（Earth6596e）")
    assemble(args, work, source, patch, ["Army382.java", "Army382Undo.java"], ["Army382$*.smali"])


def assemble(args, work, source, patch_source, java_files, obsolete):
    base = work / "base.dex"
    base.write_bytes(source)
    jars = args.tools / "jars/*"
    jdk = args.jdk or args.tools / "temurin-21.0.11+10"
    java = jdk / "bin/java"
    smali = work / "smali"
    api = work / "api.jar"
    classes = work / "classes"
    dex = work / "compiled"
    overlay = work / "overlay"
    classes.mkdir()
    dex.mkdir()
    baksmali = "com.android.tools.smali.baksmali.Main"
    run(java, "-cp", jars, baksmali, "disassemble", "--jobs", "4", base, "-o", smali)
    patch_source(smali)
    if java_files:
        stub_options = ("--declared-exceptions",) if getattr(args, "declared_exceptions", False) else ()
        run(sys.executable, "-B", ROOT / "scripts/gpt378a/gen_stubs.py", smali, api, *stub_options)
        src = ROOT / "src/java" / PKG
        compile_only = getattr(args, "compile_only", ())
        classpath = os.pathsep.join(str(path) for path in (api, *compile_only))
        run(jdk / "bin/javac", "--release", "8", "-Xlint:-options", "-encoding", "UTF-8", "-cp", classpath,
            "-d", classes, *(src / name for name in java_files))
        d8_classpath = [value for path in (api, *compile_only) for value in ("--classpath", path)]
        run(java, "-cp", args.tools / "jars/r8-8.5.35.jar", "com.android.tools.r8.D8", "--release",
            "--min-api", "19", "--lib", jdk, *d8_classpath, "--output", dex,
            *sorted(classes.rglob("*.class")))
        run(java, "-cp", jars, baksmali, "disassemble", "--jobs", "4", dex / "classes.dex", "-o", overlay)
    for pattern in obsolete:
        for old in (smali / PKG).glob(pattern):
            old.unlink()
    for new in (overlay / PKG).glob("*.smali"):
        shutil.copyfile(new, smali / PKG / new.name)
    # 可选钩子（v399s6j 起）：覆盖类都落到 smali 树之后、汇编之前，对整棵树做最后一步处理（如删除冗余类）。
    pre_assemble = getattr(args, "pre_assemble", None)
    if pre_assemble is not None:
        pre_assemble(smali)
    output = work / "classes.dex"
    # 单线程固定 DEX 类型列表的写入顺序，使同一份源码能重建出相同字节。
    run(java, "-cp", jars, "com.android.tools.smali.smali.Main", "assemble", "--jobs", "1", smali, "-o", output)
    data = output.read_bytes()
    if (data[:8] != source[:8] or struct.unpack_from("<I", data, 32)[0] != len(data)
            or data[12:32] != hashlib.sha1(data[32:]).digest()
            or struct.unpack_from("<I", data, 8)[0] != zlib.adler32(data[12:])):
        raise ValueError("生成的 DEX 校验失败")
    # 发布物只在完整构建和校验成功后替换。
    dest = args.output.resolve()
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=dest.parent, delete=False) as f:
        pending = Path(f.name)
    try:
        shutil.copyfile(output, pending)
        pending.chmod(0o644)
        os.replace(pending, dest)
    finally:
        pending.unlink(missing_ok=True)
    print(hashlib.sha256(data).hexdigest(), dest)


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--base", type=Path, help="原始 v387 的 classes.dex，默认读取固定 Git 提交")
    ap.add_argument("--tools", type=Path, default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    ap.add_argument("--jdk", type=Path, help="JDK 目录，默认使用工具包中的 Temurin 21")
    ap.add_argument("--output", type=Path, default=ROOT / "release/classes.dex")
    args = ap.parse_args()
    with tempfile.TemporaryDirectory(prefix="aoc2-v388-") as tmp:
        build(args, Path(tmp))
