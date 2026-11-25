#!/usr/bin/env python3
"""v319 验收：包内差异、DEX 文件头、回编 smali、原有类保留。
用法：verify319.py <v318完整包> <v319完整包> <构建smali> <输出DEX反汇编目录> <上传DEX反汇编目录>
"""
import hashlib
import json
from pathlib import Path
import re
import struct
import sys
import zipfile
import zlib


def canonical(text):
    # 同一方法内按标签第一次出现的顺序编号，只忽略标签名差异。
    def normalize(match):
        names = {}

        def label(m):
            name = m.group()
            if name.startswith('"'):
                return name
            if name not in names:
                names[name] = ':label_%d' % len(names)
            return names[name]

        return re.sub(r'"(?:\\.|[^"\\])*"|(?<![^\s{]):[A-Za-z_][A-Za-z_0-9]*', label, match.group())

    return re.sub(r'^\.method .*?^\.end method', normalize, text, flags=re.M | re.S)


def smali(directory):
    root = Path(directory)
    return {str(p.relative_to(root)): p.read_text(encoding='utf-8') for p in root.rglob('*.smali')}


def main():
    template, package, build, output, baseline = sys.argv[1:]
    with zipfile.ZipFile(template) as a, zipfile.ZipFile(package) as b:
        assert a.testzip() is None and b.testzip() is None, '压缩包校验失败'
        assert a.namelist() == b.namelist(), '包内目录或文件顺序变化'
        changed = [n for n in a.namelist() if a.read(n) != b.read(n)]
        assert set(changed) == {'classes.dex', 'assets/frontline/growth_rules.json'}, changed
        dex = b.read('classes.dex')
        text = b.read('assets/frontline/growth_rules.json').decode('utf-8')
        # 本配置只用整行 // 注释，没有包含 // 的字符串。
        config = json.loads(re.sub(r'^\s*//.*$', '', text, flags=re.M))
        original = json.loads(re.sub(r'^\s*//.*$', '', a.read('assets/frontline/growth_rules.json').decode('utf-8'), flags=re.M))
        assert config.pop('landAi') == {
            'mainRatio': 1.0, 'secondaryRatio': 1.6, 'pocketRatio': 0.7,
            'poorSupplyRatio': 2.0, 'divisionsPerAxis': 10, 'maxAxes': 5, 'refit': True,
        }
        assert config == original, '原有配置键变化'
        entries = len(a.namelist())
    assert dex[:8] == b'dex\n035\0', 'DEX magic 错误'
    assert struct.unpack_from('<I', dex, 32)[0] == len(dex), 'DEX 文件长度错误'
    assert dex[12:32] == hashlib.sha1(dex[32:]).digest(), 'DEX SHA-1 错误'
    assert struct.unpack_from('<I', dex, 8)[0] == zlib.adler32(dex[12:]) & 0xffffffff, 'DEX Adler32 错误'
    source, result, previous = smali(build), smali(output), smali(baseline)
    assert source.keys() == result.keys(), '回编类集合变化'
    differences = [n for n in source if canonical(source[n]) != canonical(result[n])]
    assert not differences, differences
    prefix = 'age/of/civilizations2/jakowski/lukasz/'
    allowed = {prefix + n + '.smali' for n in ['Ai318', 'Ai318$1', 'Ai318$Plan', 'GrowthRules292']}
    altered = [n for n in previous if canonical(previous[n]) != canonical(result[n])]
    assert set(altered) <= allowed, altered
    added = {prefix + 'Ai318$Log.smali', prefix + 'GrowthRules292$$ExternalSyntheticBackport0.smali'}
    assert set(result) - set(previous) == added, '新增类超出范围'
    assert not set(previous) - set(result), '丢失原有类'
    print('包内条目：%d；仅替换 2 个文件；其余 %d 项逐字节不变。' % (entries, entries - 2))
    print('原有 JSON 键完全一致；landAi 默认值正确。')
    print('DEX magic、文件长度、SHA-1、Adler32 全部通过。')
    print('构建 smali 与回编反汇编：%d 个类一致（只忽略标签名）。' % len(result))
    print('相对本次上传 DEX，改变的原有类：' + '、'.join(altered))
    print('新增类：Ai318$Log、D8 自动生成的 String.join 兼容辅助类；其余原有类保持一致。')
    print('DEX SHA-256：' + hashlib.sha256(dex).hexdigest())


if __name__ == '__main__':
    main()
