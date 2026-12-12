"""核对有来源的规则转换。只在显式传入 --write 时迁移 v399s9a 的原版文件。"""
import argparse
from collections import Counter
from pathlib import Path
import csv
import json
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[3]
sys.path[:0] = [str(ROOT / 'tools/kr'), str(ROOT / 'scripts')]
import pdx
from kr391_rules import rewards, theme

FOCUS = ROOT/'assets/map/Earth/scenarios/kaissreich/kaissreich_FOCUSES.json'
AIR = '航空科研按本国对应的政策效果结算。'
CUSTOM = 'GER_interfaction_committee'


def source_nodes(block):
    for key, _, value in block:
        if isinstance(value, list):
            if key in ('focus', 'shared_focus') and pdx.get(value, 'id'):
                yield pdx.get(value, 'id'), value
            else:
                yield from source_nodes(value)


def original():
    result = {}
    with ZipFile(ROOT/'release/v391/AoC2_v391_国策对照.zip') as archive:
        for name in archive.namelist():
            if '/national_focus/' in name and name.endswith('.txt'):
                result.update(source_nodes(pdx.parse(archive.read(name).decode('utf-8-sig'))))
    return result


def check(tags, expected):
    node = pdx.parse('id = test search_filters = { ' + ' '.join('FOCUS_FILTER_' + tag for tag in tags) + ' }')
    result = theme(node, '')
    assert result == expected, (tags, result, expected)


def run(write, audit):
    for key in ['AIR', 'AIR_XP', 'AIRFORCE_BONUS']:
        check([key], 'air')
    for key in ['INTERNAL_AFFAIRS', 'DOMESTIC_AFFAIRS', 'FOREIGN_AFFAIRS', 'REPAIRS']:
        check([key], 'political')
    check(['POLITICAL', 'INTERNAL_AFFAIRS'], 'political')
    check(['DOMESTIC_AFFAIRS', 'INDUSTRY'], 'industry')
    check(['ARMY_XP', 'AIRFORCE_BONUS'], 'air')
    check(['INTERNATIONAL_TRADE'], 'trade')
    src = original()
    lines = FOCUS.read_text(encoding='utf-8').splitlines(keepends=True)
    records = []
    kinds = Counter()
    for i, line in enumerate(lines):
        if not line.strip().startswith('{"id":') or '"krDays":' not in line:
            continue
        n = json.loads(line.strip().rstrip(','))
        key = n['id']
        raw = src[key]
        tags = [v for group in pdx.all_(raw,'search_filters') for k,_,v in group if k is None]
        if 'FOCUS_FILTER_INTERNAL_AFFAIRS' not in tags:
            continue
        eff, stats, description, kind, _ = rewards(raw, key, [], [])
        # 专用映射及黑色星期一卡牌原有独立结算，无须重做。
        if not description.endswith('按本国对应的政策效果结算'):
            continue
        assert kind != 'air', key
        if write:
            assert (key == CUSTOM or n.get('resultText') == AIR), key
            assert n.get('statEffects') in [['research.boost add 4'],['research.boost add 6']], key
            assert all(eff.get(k)==v for k,v in n.get('effects',{}).items()), key
            updated = {}
            for k,v in n.items():
                if k == 'effects':
                    continue
                if k == 'statEffects':
                    if eff: updated['effects'] = eff
                    if stats: updated['statEffects'] = stats
                elif k == 'resultText' and key != CUSTOM:
                    updated[k] = description + '。'
                else:
                    updated[k] = v
            body = json.dumps(updated, ensure_ascii=False, separators=(',',':'))
            lines[i] = line[:line.index('{')] + body + line[line.rindex('}')+1:]
            n = updated
        assert n.get('effects',{})==eff and n.get('statEffects',[])==stats, key
        if key == CUSTOM:
            assert n.get('onStart') and n.get('onComplete') and '自由人民党' in n['resultText']
        else:
            assert n['resultText']==description+'。', key
        records.append([key,n['name'],' '.join(tags),kind,n['resultText'],json.dumps(eff,ensure_ascii=False),' / '.join(stats)])
        kinds[kind]+=1
    assert len(records)==134 and sum(AIR in line for line in lines)==74, (kinds,len(records))
    if write: FOCUS.write_text(''.join(lines),encoding='utf-8')
    if audit:
        with audit.open('w',encoding='utf-8-sig',newline='') as f:
            writer=csv.writer(f)
            writer.writerow(['ID','名称','来源标签','修正后分类','结果文字','常规奖励','数值效果'])
            writer.writerows(records)
    print('PASS F1', len(records), dict(kinds), 'retained aviation descriptions=74')


if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('--write', action='store_true')
    parser.add_argument('--audit', type=Path)
    args=parser.parse_args()
    run(args.write,args.audit)
