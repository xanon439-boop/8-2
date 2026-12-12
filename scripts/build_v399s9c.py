#!/usr/bin/env python3
"""用 v399s9b 发行版为输入，按顺序打入八个模块的修复。"""
import argparse
import hashlib
import importlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
MODULES = ('load', 'peace', 'editor', 'rules', 'army', 'trade', 'dip', 'touch')
DIGEST = '3d77f141f870edb9c879670bae06f6f920f0c3e59930d161389e5ed19504ace4'
PACKAGE = 'age/of/civilizations2/jakowski/lukasz'


def build(args, work):
    jars = args.tools / 'jars'
    base = args.base.resolve()
    if hashlib.sha256(base.read_bytes()).hexdigest() != DIGEST:
        raise ValueError("需要 v399s9b 发行版的 classes.dex")
    java = args.jdk / 'bin/java'
    javac = args.jdk / 'bin/javac'
    threads = str(args.jobs)

    def command(*argv):
        subprocess.run(argv, check=True)

    def smali(mode, *argv):
        command(java, '-Xmx1450m', '-cp', jars / '*', 'com.android.tools.smali.' + mode + '.Main', *argv)

    def jar(dex, output):
        command(java, '-Xmx1350m', '-cp', args.dex2jar_lib / '*',
                'com.googlecode.dex2jar.tools.Dex2jarCmd', '-f', '-o', output, dex)

    tree = work / 'smali'
    if args.cache:
        shutil.copytree(args.cache / 'checksmali', tree)
        game = args.cache / 'game.jar'
    else:
        smali('baksmali', 'disassemble', '-j', threads, base, '-o', tree)
        game = work / 'game.jar'
        jar(base, game)
    files = sorted(p for m in args.modules for p in (ROOT / 'src/v399s9c' / m).rglob('*.java'))
    if files:
        if "trade" in args.modules:
            game = importlib.import_module("s9c_trade").trade_classpath(game, work / "trade-api.jar")
        classes = work / 'obj'
        classes.mkdir()
        command(javac, '--release', '8', '-g:none', '-Xlint:-options', '-encoding', 'UTF-8',
                '-cp', os.pathsep.join(map(str, (game, args.android_jar))), '-d', classes, *files)
        command(java, '-Xmx1100m', '-cp', jars / 'r8-8.5.35.jar', 'com.android.tools.r8.D8',
                '--release', '--min-api', '21', '--classpath', game, '--lib', args.android_jar,
                '--output', work, *sorted(classes.rglob('*.class')))
        overlay = work / 'overlay'
        smali('baksmali', 'disassemble', '-j', threads, work / 'classes.dex', '-o', overlay)
        for source in sorted(overlay.rglob('*.smali')):
            name = source.relative_to(overlay)
            if name.parent.as_posix() != PACKAGE:
                raise ValueError('游戏目录外出现编译产物 ' + str(name))
            shutil.copyfile(source, tree / name)
    for module in args.modules:
        print('apply', module, flush=True)
        importlib.import_module('s9c_' + module).apply(tree / PACKAGE)
    if args.out_tree:
        if args.out_tree.exists():
            raise ValueError('反汇编输出目录已存在 ' + str(args.out_tree))
        shutil.move(tree, args.out_tree)
        tree = args.out_tree
    dex = work / 'patched.dex'
    smali('smali', 'assemble', '-j', threads, '-a', '21', tree, '-o', dex)
    if not dex.is_file() or dex.stat().st_size < 12000000:
        raise ValueError('未生成完整 DEX')
    args.output.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(dex, args.output)
    if args.out_jar:
        jar(dex, args.out_jar)
    print(hashlib.sha256(dex.read_bytes()).hexdigest(), args.output)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', type=Path, default=ROOT / 'release/v399s9b/classes.dex')
    parser.add_argument('--tools', type=Path, default=Path(os.getenv('AOC2_TOOLCHAIN','/workspace/aoc2-toolchain')))
    parser.add_argument('--jdk', type=Path)
    parser.add_argument('--android-jar', type=Path, required=True)
    parser.add_argument('--dex2jar-lib', type=Path, required=True)
    parser.add_argument('--modules', nargs='+', choices=MODULES, default=MODULES)
    parser.add_argument('--cache', type=Path, help='指定同版调试缓存目录，发布重建时省略')
    parser.add_argument('--jobs', type=int, default=4)
    parser.add_argument('--out-tree', type=Path)
    parser.add_argument('--out-jar', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    opt = parser.parse_args()
    if not opt.jdk:
        opt.jdk = opt.tools / 'temurin-21.0.11+10'
    with tempfile.TemporaryDirectory(prefix='aoc2-v399s9c-') as tmp:
        build(opt, Path(tmp))
