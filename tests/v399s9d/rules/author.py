"""在同一份 KR 的内存副本上验证目录和前置校验，原件保持不动。"""
from copy import deepcopy
from pathlib import Path
import sys

repo = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(repo / 'scripts'))
from check_kr_scenario import (Report, check_focus_rules, check_focus_decisions,
                               check_focus_file, json_data, serial_data, items)

base = repo / 'assets/map/Earth/scenarios/kaissreich'
data = json_data((base / 'kaissreich_FOCUSES.json').read_bytes(), True)
research = json_data((base / 'kaissreich_RESEARCH.json').read_bytes(), True)
rules = json_data((base / 'kaissreich_RULES.json').read_bytes())
tags = items(serial_data((base / 'kaissreich').read_bytes()).fields['lCivsTags'])
events = items(serial_data((base / 'events/kaissreich_E').read_bytes()).fields['lEvents'])


def test(name, change, expected=None, size=1, severity='Error'):
    doc, projects = deepcopy(data), deepcopy(research)
    trees = doc['trees']
    node = next(row for row in trees['ger'] if row['id'] == 'GER_army_reform_stuff')
    change(trees, node, projects['projects'])
    report = Report()
    check_focus_file(report, doc, 'focus')
    check_focus_rules(report, doc, projects, rules, 'focus')
    check_focus_decisions(report, trees, rules, events, tags, 'focus')
    failures = report.findings
    if expected:
        assert len(failures) == size and all(level.startswith(severity) and expected in str((key, text))
                                             for level, key, text in failures), (name, len(failures), failures[:2])
    else:
        assert not failures, (name, failures[:2])
    print('PASS', name, 'expected diagnostics',len(failures))


def rename(trees, node, projects):
    for p in projects:
        if p['categoryId'] == 'plan1':
            p['categoryId'] = 'doctrine'
        if p['id'] == 'plan1':
            p['id'] = 'doctrineA'
        p['prereq'] = ['doctrineA' if k == 'plan1' else k for k in p['prereq']]


test('original', lambda t,n,p: None)
test('duplicate', lambda t,n,p: t.update({' GER ': [n]}), "重复 ID 'ger' 与 ' GER '")
test('gate', lambda t,n,p: n.update(krGate=['done','nonexistent']), '不存在的国策')
test('native typo', lambda t,n,p: n.update(krGate=['decision','kr_ger_lvp_negotiaton_0']), '拼写', severity='Warning')
test('custom decision', lambda t,n,p: n.update(krGate=['decision','author_option_0']))
test('renamed category', rename, 'research.boost_plan1', 266)
test('wrong key', lambda t,n,p: n.update(statEffects=['research.boost_X add 1']), '没有该属性')
test('readonly', lambda t,n,p: n.update(statEffects=['studying.plan1 set 0']), '只读')
test('invalid slots', lambda t,n,p: n.update(statEffects=['research.slots set 0']), '范围')
test('invalid duration', lambda t,n,p: n.update(krDays=21.5), 'krDays')
test('instant', lambda t,n,p: n.update(krDays=0))
