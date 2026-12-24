#!/usr/bin/env python3
"""在八项规则与触控修复版上构建 v399s3 的剧本、存档与回合修复。"""
import argparse
import hashlib
import importlib
import os
from pathlib import Path
import tempfile
from zipfile import ZipFile, is_zipfile

from build388 import assemble

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'release/v399s3-lowrisk/AoC2_v399s3_规则与触控八项修复.zip'
BASE_HASH = 'c2e5d7e67282a1ed4a8b098439e8acb4e3171debb9be071616de73e94a868f07'
MODULES = ('scenario', 'campaign', 'events', 'identity', 'transport', 'peace', 'tension')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tools', type=Path, default=Path(os.environ.get('AOC2_TOOLCHAIN', '/workspace/aoc2-toolchain')))
    parser.add_argument('--jdk', type=Path)
    parser.add_argument('--base', type=Path, default=BASE)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--modules', nargs='+', choices=MODULES, default=MODULES,
                        help='单独构建指定模块用于分批回归，默认构建完整发布版')
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            baseline = archive.read('classes.dex')
    else:
        baseline = args.base.read_bytes()
    if hashlib.sha256(baseline).hexdigest() != BASE_HASH:
        raise ValueError('需要 v399s3 八项修复版作为基线')
    selected = [name for name in MODULES if name in args.modules]
    sources = ROOT / 'src/v399s3-critical'
    java = sorted({p for name in selected for p in (sources / name).rglob('*.java')})
    if 'campaign' in selected and 'scenario' not in selected:
        java.append(sources / 'scenario/DirectorySync399s.java')

    def apply(tree):
        for name in selected:
            importlib.import_module('v399s3_critical.' + name).patch(tree)

    with tempfile.TemporaryDirectory(prefix='aoc2-v399s3-critical-') as tmp:
        assemble(args, Path(tmp), baseline, apply, java, [])


if __name__ == '__main__':
    main()
