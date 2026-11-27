"""从 v376 发布 DEX 和本目录的最终源码重建 v376a。需要 JDK、GNU patch、smali/baksmali 和 D8。"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile
import zlib


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def run(*args, cwd=None):
    subprocess.run([str(x) for x in args], cwd=cwd, check=True)


def validate_dex(path):
    data = path.read_bytes()
    if not (data[:8] == b"dex\n035\x00" and struct.unpack_from("<I", data, 32)[0] == len(data)
            and data[12:32] == hashlib.sha1(data[32:]).digest()
            and struct.unpack_from("<I", data, 8)[0] == zlib.adler32(data[12:])):
        raise ValueError("DEX 文件头校验失败")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--tools", type=Path, required=True, help="含 baksmali.jar、smali.jar 和 r8lib.jar 的目录")
    parser.add_argument("--jdk", type=Path, required=True, help="用于 D8 的 JDK")
    parser.add_argument("--java", default="java")
    parser.add_argument("--javac", default="javac")
    opt = parser.parse_args()
    project = Path(__file__).resolve().parent.parent
    base, out, tools, jdk = (x.resolve() for x in (opt.baseline, opt.output, opt.tools, opt.jdk))
    if base == out:
        raise ValueError("请单独指定新文件的输出路径")
    if digest(base) != "9eddae52b98a231aa9a848e1f23cb6dbacc7474a422ad7f49d5ccc17cc6f06b7":
        raise ValueError("输入 DEX 与原始 v376 版本不符")
    manifest = json.loads((project / "scripts/patch376a.json").read_text(encoding="utf-8"))
    java, javac = opt.java, opt.javac
    package = Path("age/of/civilizations2/jakowski/lukasz")
    out.parent.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory(prefix="aoc2-376a-", dir=out.parent) as temp:
        work = Path(temp)
        tree, classes, dex, overlay = (work / name for name in ("sm", "classes", "dex", "overlay"))
        run(java, "-jar", tools / "baksmali.jar", "d", base, "-j", "4", "-o", tree)
        delta = project / "scripts/patch376a.diff"
        for key, values in manifest.items():
            if digest(tree / key) != values["before"]:
                raise ValueError("smali 基线校验失败 " + key)
        for options in (["--dry-run"], []):
            run("patch", "--batch", "--forward", "--fuzz=0", *options, "-p1", "-i", delta, cwd=tree)
        for key, values in manifest.items():
            if digest(tree / key) != values["after"]:
                raise ValueError("smali 补丁校验失败 " + key)
        api = work / "api.jar"
        run(os.environ.get("PYTHON", "python3"), project / "scripts/gen_stubs.py", tree, api)
        classes.mkdir()
        dex.mkdir()
        sources = sorted(p for p in (project / "src/java" / package).glob("*.java") if p.stem != "Build374")
        run(javac, "--release", "8", "-Xlint:-options", "-encoding", "UTF-8", "-cp", api, "-d", classes, *sources)
        run(java, "-cp", tools / "r8lib.jar", "com.android.tools.r8.D8", "--release", "--min-api", "19",
            "--lib", jdk, "--classpath", api, "--output", dex, *sorted(classes.rglob("*.class")))
        run(java, "-jar", tools / "baksmali.jar", "d", dex / "classes.dex", "-o", overlay)
        for source in sources:
            directory = tree / package
            for previous in [directory / (source.stem + ".smali"), *directory.glob(source.stem + "$*.smali")]:
                if previous.exists():
                    previous.unlink()
        shutil.copytree(overlay, tree, dirs_exist_ok=True)
        generated = work / "classes.dex"
        run(java, "-jar", tools / "smali.jar", "a", tree, "-j", "4", "-o", generated)
        validate_dex(generated)
        os.replace(generated, out)
    print("v376a SHA-256", digest(out))


if __name__ == "__main__":
    main()
