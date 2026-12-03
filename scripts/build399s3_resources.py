#!/usr/bin/env python3
"""从 v399s3 七项修复版构建省级资源签名迁移。"""

import argparse
from hashlib import sha256
import os
from pathlib import Path
import re
import sys
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import assemble
from patch388 import P, PKG, method, once, public_in_package

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'release/v399s3-critical/AoC2_v399s3_P0与P1七项修复.zip'
BASE_HASH = '131c1f80b8dedd011d3eaa405567603329ef5ccf82dfceb1835148cbd0356d1c'
LEGACY = ROOT / 'release/kaissreich/kaissreich'
EXPANDED = ROOT / 'release/kaissreich-6596/kaissreich_6596_完整剧本.zip'
LEGACY_HASH = '6b097c0a4da5204da8037867d8cbaa69c69e7052e2f008d38177384f67b81b94'
EXPANDED_HASH = '6780776715467eb9b5230e80a5cb62c9de239142c4cfef5213616de1de495f3c'
RESOURCE = P + 'ResourceDeposits;->'
MIGRATION = P + 'ResourceMigration399s;->'
GAME = P + 'Game;'
MAP = 'Ljava/util/Map;'


def patch(tree):
    path = tree / PKG / 'ResourceDeposits.smali'
    source = public_in_package(path.read_text(encoding='utf-8'), ('applyOverrides', 'survey', 'previewRevision'))
    restore = f'    invoke-static {{p0}}, {MIGRATION}restore({GAME})Z\n\n    move-result v0\n\n'

    def finish_restore(body):
        body = once(body, '    if-nez v0, :cond_126\n\n',
                    '    if-eqz v0, :resource_first_review\n\n' + restore
                    + '    return v0\n\n    :resource_first_review\n')
        body = once(body, '    :cond_6\n', '    :cond_6\n'
                    f'    invoke-static {{p0}}, {MIGRATION}ready({GAME})Z\n\n'
                    '    move-result v0\n\n    if-eqz v0, :resource_map_loading\n\n')
        body = once(body, '    :cond_126\n', '    :resource_map_loading\n'
                    '    const/4 v2, 0x0\n\n    :cond_126\n')
        body = once(body, '    :cond_15\n', '    :cond_15\n'
                    f'    invoke-static {{p0}}, {MIGRATION}hasReviewNotes({GAME})Z\n\n'
                    '    move-result v0\n\n    if-nez v0, :cond_11d\n\n')
        body = once(body, RESOURCE + f'savedShapes(Ljava/lang/String;){MAP}',
                    MIGRATION + f'savedShapes(Ljava/lang/String;){MAP}')
        body = once(body, '    :goto_11d\n', '    :goto_11d\n' + restore
                    + '    if-eqz v0, :resource_review_pending\n\n    return v1\n\n    :resource_review_pending\n')
        log = body[body.index('    const-string p0,', body.index(':resource_review_pending\n')):].split('\n', 1)[0]
        return once(body, log, f'    invoke-static {{p0}}, {MIGRATION}reviewMessage({GAME})Ljava/lang/String;\n\n'
                    '    move-result-object p0')

    source = method(source, f'finishRestore({GAME})Z', finish_restore)
    flag = f'    iget-boolean v1, p0, {GAME}->resourceReviewRequired:Z'
    source = method(source, f'legacyPending({GAME})Z',
                    lambda body: once(body, flag + '\n\n    if-nez v1, :cond_18\n\n', ''))
    native_preview = f'    invoke-static {{v0, v1}}, {RESOURCE}applyOverrides({MAP}{MAP}){MAP}\n\n    move-result-object v0\n'
    def preview(body):
        body = once(body, '    if-eqz v0, :cond_36\n\n', '    if-eqz v0, :cond_36\n\n'
                    f'    invoke-static {{p0}}, {MIGRATION}ready({GAME})Z\n\n'
                    '    move-result v0\n\n    if-nez v0, :resource_map_ready\n\n'
                    f'    invoke-static {{}}, Ljava/util/Collections;->emptyMap(){MAP}\n\n'
                    '    move-result-object v0\n\n    return-object v0\n\n    :resource_map_ready\n')
        return once(body, native_preview, native_preview
                    + f'\n    invoke-static {{p0, v0}}, {MIGRATION}preview({GAME}{MAP}){MAP}\n\n'
                    '    move-result-object v0\n')

    source = method(source, f'data({GAME}){MAP}', preview)
    source = method(source, 'invalidateGeometry()V',
                    lambda body: once(body, '    .registers 2\n',
                                      f'    .registers 2\n\n    invoke-static {{}}, {MIGRATION}invalidate()V\n'))
    path.write_text(source, encoding='utf-8')

    path = tree / PKG / 'ResourceDeposits$LegacyReview.smali'
    source = path.read_text(encoding='utf-8')
    # 明确指定的目标与旧的手工导入继续优先；建议仍走原生可用性、取消和确认。
    source = method(source, f'<init>({GAME}{MAP}{MAP}Ljava/lang/String;ILjava/lang/Runnable;)V',
                    lambda body: once(body, '    :cond_20f\n', '    :cond_20f\n'
                                      f'    invoke-static {{p1, p5, p4}}, {MIGRATION}suggested({GAME}II)Z\n\n'
                                      '    move-result p6\n\n    if-nez p6, :goto_25b\n\n'))
    source = method(source, 'pair(II)V', lambda body: once(
        body, '    return-void\n',
        f'    invoke-static {{}}, {MIGRATION}reviewChanged()V\n\n    return-void\n'))
    path.write_text(source, encoding='utf-8')


def author_rows(raw, digest, signature):
    sys.path.insert(0, str(ROOT / 'tools'))
    from jser import Reader, val

    if sha256(raw).hexdigest() != digest:
        raise ValueError('作者剧本主档 SHA-256 与已核实版本不符')
    data = Reader(raw).read().fields
    prefix, rows = data['depositsMapKey'].split('|', 1)
    if prefix != signature:
        raise ValueError('作者资源表地图指纹不符')
    shapes = {}
    for line in rows.rstrip(',').split(','):
        name, shape = line.split(':')
        province = int(name)
        if province in shapes or not 0 <= province < 4397 or not re.fullmatch('[0-9a-f]{1,16}', shape):
            raise ValueError('作者资源表地块签名有误')
        shapes[province] = shape
    values = {val(key): tuple(value) for key, value in data['resourceDeposits'].fields['_map']}
    if len(shapes) != 406 or values.keys() != shapes.keys():
        raise ValueError('作者资源表的签名与地块不一一对应')
    return shapes, values


def evidence(path):
    old, old_values = author_rows(LEGACY.read_bytes(), LEGACY_HASH, 'Earth:4397:shape-334f2fdc239896c8')
    with ZipFile(EXPANDED) as archive:
        new, new_values = author_rows(archive.read('kaissreich/kaissreich'), EXPANDED_HASH,
                                      'Earth:6596:shape-afe27708bf02fd6')
    if old_values != new_values:
        raise ValueError('作者两份资源表的地块归属未完全对应')
    changed = [i for i in sorted(old) if old[i] != new[i]]
    if len(changed) != 196:
        raise ValueError('作者两份资源表的地块形状差异与已核实数量不符')
    fields = (
        ('int', 'IDS', [str(i) for i in changed], 12),
        ('String', 'LEGACY', [f'"{old[i]}"' for i in changed], 4),
        ('String', 'EXPANDED', [f'"{new[i]}"' for i in changed], 4),
    )
    lines = [f'package {PKG.replace("/", ".")};', '', 'final class EarthResourcePairs399s {']
    for field_type, name, items, wrap in fields:
        lines.append(f'    static final {field_type}[] {name} = {{')
        lines.extend('        ' + ', '.join(items[i:i + wrap]) + ',' for i in range(0, len(items), wrap))
        lines.append('    };')
    lines.extend(('    private EarthResourcePairs399s() {}', '}', ''))
    path.write_text('\n'.join(lines), encoding='utf-8')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tools', type=Path, default=Path(os.environ.get('AOC2_TOOLCHAIN', '/workspace/aoc2-toolchain')))
    parser.add_argument('--jdk', type=Path)
    parser.add_argument('--base', type=Path, default=BASE)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            source = archive.read('classes.dex')
    else:
        source = args.base.read_bytes()
    if sha256(source).hexdigest() != BASE_HASH:
        raise ValueError('需要 v399s3 P0 与 P1 七项修复版作为基线')
    with TemporaryDirectory(prefix='aoc2-v399s3-resources-') as tmp:
        work = Path(tmp)
        pairs = work / 'EarthResourcePairs399s.java'
        evidence(pairs)
        assemble(args, work, source, patch,
                 [ROOT / 'src/v399s3-resources/ResourceMigration399s.java', pairs], [])


if __name__ == '__main__':
    main()
