#!/usr/bin/env python3
"""v320 包内差异、DEX 完整性、回编一致性和修改范围验收。
用法：verify320.py <v319完整包> <v320完整包> <构建smali> <输出DEX反汇编> <v319反汇编>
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
    def normalize(m):
        labels = {}
        def token(t):
            s = t.group()
            if s.startswith('"'): return s
            if s not in labels: labels[s] = ':label_%d' % len(labels)
            return labels[s]
        return re.sub(r'"(?:\\.|[^"\\])*"|(?<![^\s{]):[A-Za-z_][A-Za-z_0-9]*', token, m.group())
    return re.sub(r'^\.method .*?^\.end method', normalize, text, flags=re.M | re.S)


def read_smali(directory):
    root = Path(directory)
    return {str(p.relative_to(root)): p.read_text() for p in root.rglob('*.smali')}


def main():
    template, package, build, output, baseline = sys.argv[1:]
    with zipfile.ZipFile(template) as a, zipfile.ZipFile(package) as b:
        assert a.testzip() is None and b.testzip() is None
        assert set(b.namelist()) - set(a.namelist()) == {'assets/frontline/opening_navy.json'}
        assert not set(a.namelist()) - set(b.namelist())
        changed = [n for n in a.namelist() if a.read(n) != b.read(n)]
        assert set(changed) == {'classes.dex', 'assets/frontline/growth_rules.json'}, changed
        strip = lambda raw: json.loads(re.sub(r'^\s*//.*$', '', raw.decode(), flags=re.M))
        old = strip(a.read('assets/frontline/growth_rules.json'))
        new = strip(b.read('assets/frontline/growth_rules.json'))
        assert new.pop('exportPopulation') is False and old == new
        navy = strip(b.read('assets/frontline/opening_navy.json'))['countries']
        assert len(navy) == 56 and all('lines' not in c for c in navy.values())
        dex = b.read('classes.dex')
    assert dex[:8] == b'dex\n035\0'
    assert struct.unpack_from('<I', dex, 32)[0] == len(dex)
    assert dex[12:32] == hashlib.sha1(dex[32:]).digest()
    assert struct.unpack_from('<I', dex, 8)[0] == zlib.adler32(dex[12:]) & 0xffffffff
    source, result, previous = read_smali(build), read_smali(output), read_smali(baseline)
    assert source.keys() == result.keys()
    assert not [n for n in source if canonical(source[n]) != canonical(result[n])]
    prefix = 'age/of/civilizations2/jakowski/lukasz/'
    allowed = {prefix + n + '.smali' for n in ['NavalRules', 'Panel307', 'Panel307$1', 'GrowthRules292']}
    changed_classes = [n for n in previous if canonical(previous[n]) != canonical(result[n])]
    assert set(changed_classes) <= allowed, changed_classes
    assert set(result) - set(previous) == {prefix + n + '.smali' for n in ['Navy320', 'PopExport320', 'GrowthRules292$$ExternalSyntheticBackport1']}
    old_bridge = prefix + 'GrowthRules292$$ExternalSyntheticBackport0.smali'
    new_bridge = prefix + 'GrowthRules292$$ExternalSyntheticBackport1.smali'
    assert result[new_bridge].replace('ExternalSyntheticBackport1', 'ExternalSyntheticBackport0') == previous[old_bridge]
    naval = result[prefix + 'NavalRules.smali']
    state = re.search(r'^\.method static state\(I\).*?^\.end method', naval, re.M | re.S).group()
    hook = 'Navy320;->opening('
    assert state.count(hook) == 1
    assert state.index('CampaignRepairs;->rekeyFleets') < state.index(hook)
    assert re.search(r'invoke-static \{p0, v1\}, [^\n]+Navy320;->opening[^\n]*\s+iput-object v1, v0, [^\n]+persistedNaval:', state)
    panel = result[prefix + 'Panel307.smali']
    sync = re.search(r'^\.method static sync\([^\n]+\n.*?^\.end method', panel, re.M | re.S).group()
    # D8 可以在调用前移动参数和装载字符串常量；第一条方法调用必须仍是导出。
    first_call = re.search(r'^\s*invoke-[^\n]+', sync, re.M).group()
    assert 'PopExport320;->maybe()V' in first_call
    print('通过 v320 ZIP：只替换DEX和growth_rules.json，新增opening_navy.json，原包其他108项逐字节不变。')
    print('通过 原有growth_rules全部键值不变，新增导出开关默认false；56国海军配置全部省略lines。')
    print('通过 DEX magic、长度、SHA-1、Adler32。')
    print('通过 %d个类回编反汇编一致（只忽略标签名）。' % len(result))
    print('改变的原有类：' + '、'.join(changed_classes))
    print('新增Navy320、PopExport320及D8自动生成的String.join兼容类；兼容实现与原版本逐字一致，仅类名编号不同。Ai318及其他原有类保持一致。')
    print('通过 已保存海军的返回分支在开局挂接前；统计页sync第一条调用人口导出。')
    print('DEX SHA-256：' + hashlib.sha256(dex).hexdigest())


if __name__ == '__main__':
    main()
