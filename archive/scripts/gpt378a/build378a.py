"""从 v378 (7ed3132) 的正式 classes.dex 构建修复版。构建完成并校验后再替换输出。"""
import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parent))
from patch_files import PACKAGE, glyphs

BASE_SHA = "0979fe04e7c5ad7dff346f24018a7b33600f5e4a1c6ee85ac68683c467375aed"
PROJECT = Path(__file__).resolve().parents[1]
STRING = re.compile(r'"(?:[^"\\]|\\.)*"')


def run(*args):
    subprocess.run([str(a) for a in args], check=True)


def add_glyphs(tree, java_sources):
    # 从新代码的字符串常量提取界面文案，只追加原字库没有的字。
    wanted = set()
    for source in java_sources:
        for literal in STRING.findall(source.read_text(encoding="utf-8")):
            wanted.update(c for c in literal if 0x3000 <= ord(c) <= 0x9fff
                          or 0xff00 <= ord(c) <= 0xffef or c in '›‹·“”【】')
    target = tree / PACKAGE / "LanguageManager.smali"
    text = target.read_text(encoding="utf-8")
    result, count = glyphs(text, wanted)
    if count:
        target.write_text(result, encoding="utf-8")
    return count


def compile_inputs(sources, hooks):
    files = [PROJECT / "scripts/gen_stubs.py", PROJECT / "scripts/patch_files.py", *sources, *hooks]
    return {str(p.relative_to(PROJECT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in files}


def check_dex(path):
    data = path.read_bytes()
    if len(data) < 112 or data[:8] != b"dex\n035\x00":
        raise ValueError("DEX 头不正确")
    if struct.unpack_from("<I", data, 32)[0] != len(data):
        raise ValueError("DEX 长度不符")
    if hashlib.sha1(data[32:]).digest() != data[12:32]:
        raise ValueError("DEX 签名不符")
    if zlib.adler32(data[12:]) != struct.unpack_from("<I", data, 8)[0]:
        raise ValueError("DEX 校验和不符")


def build(options):
    base, out, jars, jdk = (p.resolve() for p in (options.base, options.out, options.tools, options.jdk))
    java = options.java or str(jdk / "bin/java")
    javac = options.javac or str(jdk / "bin/javac")
    if base == out:
        raise ValueError("请给修复版指定单独的输出路径")
    if hashlib.sha256(base.read_bytes()).hexdigest() != BASE_SHA:
        raise ValueError("输入须为 7ed3132 的原始发布 DEX")
    if options.jobs < 1:
        raise ValueError("jobs 须为正数")
    smali_jar = jars / "smali.jar"
    baksmali_jar = jars / "baksmali.jar"
    d8_jar = jars / "r8lib.jar"
    for jar in (smali_jar, baksmali_jar, d8_jar):
        if not jar.is_file():
            raise FileNotFoundError(jar)
    java_sources = sorted((PROJECT / "src/java" / PACKAGE).glob("*.java"))
    if not java_sources:
        raise ValueError("找不到 Java 源码")
    hook_names = ("input", "legacy_xp", "ops", "roster_ui", "stable", "xp")
    hooks = [PROJECT / "scripts/hooks" / (name + ".py") for name in hook_names]
    for hook in hooks:
        if not hook.is_file():
            raise FileNotFoundError(hook)
    snapshot = compile_inputs(java_sources, hooks)
    out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=out.parent, prefix=".build378a-") as tmp:
        temp = Path(tmp)
        tree = temp / "sm"
        count = str(options.jobs)
        run(java, "-jar", baksmali_jar, "d", base, "-j", count, "-o", tree)
        for hook in hooks:
            run(sys.executable, "-B", hook, tree)
        n = add_glyphs(tree, java_sources)
        print(f"执行 {len(hooks)} 个原生补丁，字库新增 {n} 个字符", flush=True)
        api = temp / "api.jar"
        run(sys.executable, "-B", PROJECT / "scripts/gen_stubs.py", tree, api)
        classes = temp / "classes"
        classes.mkdir()
        run(javac, "--release", "8", "-Xlint:-options", "-encoding", "UTF-8",
            "-cp", api, "-d", classes, *java_sources)
        dex = temp / "java-dex"
        dex.mkdir()
        run(java, "-cp", d8_jar, "com.android.tools.r8.D8", "--release", "--min-api", "19",
            "--lib", jdk, "--classpath", api, "--output", dex, *sorted(classes.rglob("*.class")))
        overlay = temp / "overlay"
        run(java, "-jar", baksmali_jar, "d", dex / "classes.dex", "-j", count, "-o", overlay)
        dest = tree / PACKAGE
        for src in java_sources:
            if not (overlay / PACKAGE / (src.stem + ".smali")).is_file():
                raise ValueError(f"Java 编译结果缺少 {src.stem}")
            for f in [dest / (src.stem + ".smali"), *dest.glob(src.stem + "$*.smali")]:
                if f.exists():
                    f.unlink()
        shutil.copytree(overlay, tree, dirs_exist_ok=True)
        generated = temp / "classes.dex"
        run(java, "-jar", smali_jar, "a", tree, "-j", count, "-o", generated)
        check_dex(generated)
        if compile_inputs(sorted((PROJECT / "src/java" / PACKAGE).glob("*.java")), hooks) != snapshot:
            raise ValueError("源码在构建中发生变更，请使用最新源码重新构建")
        os.replace(generated, out)
    print("输出 SHA-256", hashlib.sha256(out.read_bytes()).hexdigest())


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("base", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("--tools", type=Path, required=True, help="含 smali.jar、baksmali.jar、r8lib.jar 的目录")
    parser.add_argument("--jdk", type=Path, required=True, help="供 javac 和 D8 使用的完整 JDK")
    parser.add_argument("--java", help="覆盖 JDK 中的 java 路径")
    parser.add_argument("--javac", help="覆盖 JDK 中的 javac 路径")
    parser.add_argument("--jobs", type=int, default=4)
    build(parser.parse_args())
