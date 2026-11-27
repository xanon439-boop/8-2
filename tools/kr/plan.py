import json, sys, math, re
from collections import defaultdict
sys.path.insert(0, '/home/claude/terr')
from classify import latof, lonof, yof, cx
sys.path.insert(0, '/home/claude/kr/py')
import extract_ll

K = json.load(open('/home/claude/kr/kr.json'))
S = K['states']; C = K['countries']; PLL = K['prov_ll']
M = {int(k): v for k, v in json.load(open('/home/claude/kr/map_auto.json')).items()}
SKIP = {125, 173, 174, 175, 176}
for k in SKIP: M.pop(k, None)

rows = {int(l.split('\t')[0]): l.split('\t') for l in open('/home/claude/terr/dump2.tsv', encoding='utf8') if l.strip()}
ALL = {p: (latof(int(r[2])), lonof(int(r[1]))) for p, r in rows.items()}
G = {}; REG = {}
for l in open('/home/claude/kr/aoc_prov.tsv', encoding='utf8'):
    p = l.rstrip('\n').split('\t'); G[int(p[0])] = float(p[1]); REG[int(p[0])] = int(p[4])
OWN = {int(a): int(b) for a, b in (l.split() for l in open('/home/claude/kr/owners.tsv'))}
TECH = {}
for l in open('/home/claude/kr/tech.tsv'):
    p = l.rstrip('\n').split('\t'); TECH[int(p[0])] = {int(x.split(':')[0]): int(x.split(':')[1]) for x in p[1:]}
SUM = [l.rstrip('\n').split('\t') for l in open('/home/claude/kr/sum.tsv', encoding='utf8')]
DIVS = defaultdict(list)
for l in open('/home/claude/kr/divs.tsv', encoding='utf8'):
    i, j, t, p, men = l.rstrip('\n').split('\t'); DIVS[int(i)].append(t)
SITES = {}  # (idx, prov) -> slots, filled by java dump later (optional)

POLY = {}
for l in open('/home/claude/kr/poly.tsv'):
    p = l.rstrip('\n').split('\t')
    pts = [tuple(map(int, q.split(','))) for q in p[3].split()]
    if pts: POLY[int(p[0])] = (pts, min(a for a, b in pts), max(a for a, b in pts), min(b for a, b in pts), max(b for a, b in pts))


def inside(pt, poly):
    x, y = pt; n = len(poly); c = False
    for i in range(n):
        x1, y1 = poly[i]; x2, y2 = poly[(i + 1) % n]
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1 + 1e-12) + x1: c = not c
    return c


def locate(ll, cands):
    x = cx[0] * ll[1] + cx[1]; y = yof(ll[0])
    for p in cands:
        pl = POLY.get(p)
        if pl and pl[1] <= x <= pl[2] and pl[3] <= y <= pl[4] and inside((x, y), pl[0]): return p
    return min(cands, key=lambda p: km(ll, ALL[p])) if cands else None


HP = extract_ll.load_all()

provs_of = defaultdict(list)
for p, c in OWN.items():
    if c > 0 and p in ALL: provs_of[c].append(p)


def km(a, b):
    p = math.pi / 180; (la1, lo1), (la2, lo2) = a, b
    h = math.sin((la2 - la1) * p / 2) ** 2 + math.cos(la1 * p) * math.cos(la2 * p) * math.sin((lo2 - lo1) * p / 2) ** 2
    return 12742 * math.asin(math.sqrt(min(1, h)))


ECON = {'undisturbed_isolation': 0, 'isolation': 0, 'civilian_economy': 0, 'low_economic_mobilisation': 1,
        'partial_economic_mobilisation': 1, 'war_economy': 2, 'tot_economic_mobilisation': 3}
TRADE = {'export_focus': 0, 'free_trade': 1, 'uncontrolled_exports': 1, 'limited_exports': 2, 'closed_economy': 3}
CONS = {'disarmed_nation': 0, 'volunteer_only': 1, 'limited_conscription': 2, 'extensive_conscription': 3,
        'service_by_requirement': 4, 'all_adults_serve': 5, 'scraping_the_barrel': 6}
LAWS = set(ECON) | set(TRADE) | set(CONS)
BLOC = {'totalist': 'labor_front', 'syndicalist': 'labor_front', 'radical_socialist': 'labor_front',
        'social_democrat': 'civic_alliance', 'social_liberal': 'civic_alliance', 'market_liberal': 'civic_alliance',
        'social_conservative': 'civic_alliance', 'authoritarian_democrat': 'independent_union',
        'paternal_autocrat': 'independent_union', 'national_populist': 'national_bloc'}
SUFFIX = {'保': 'social_conservative', '社': 'social_democrat', '威': 'authoritarian_democrat', '家': 'paternal_autocrat',
          '自': 'social_liberal', '国': 'national_populist', '贸': 'market_liberal', '激': 'radical_socialist', '工': 'syndicalist'}
TECHMAP = {'rifle1': ['infantry_weapons1'], 'support1': ['tech_support'],
           'armor1': ['basic_light_tank_chassis', 'improved_light_tank_chassis', 'basic_light_tank'],
           'motor1': ['motorised_infantry'], 'dd1': ['basic_ship_hull_light'], 'cl1': ['basic_ship_hull_cruiser'],
           'bb1': ['basic_ship_hull_heavy'], 'ss1': ['basic_ship_hull_submarine'],
           'dock1': ['basic_ship_hull_heavy', 'basic_ship_hull_cruiser'], 'fleet1': ['basic_cruiser_armor_scheme'],
           'tabulator': ['electronic_mechanical_engineering'], 'industry1': ['basic_machine_tools'],
           'build1': ['construction1']}
SHIP = {'destroyer': 0, 'light_cruiser': 1, 'heavy_cruiser': 1, 'battleship': 2, 'battle_cruiser': 2, 'carrier': 2, 'submarine': 3}
MODZH = {'stability_factor': '稳定度', 'war_support_factor': '战争支持度', 'consumer_goods_factor': '消费品工厂',
         'political_power_gain': '每日政治点数', 'political_power_factor': '政治点数获取', 'conscription_factor': '可征兵人口',
         'conscription': '可征兵人口比例', 'production_speed_buildings_factor': '建造速度', 'industrial_capacity_factory': '工厂产出',
         'research_speed_factor': '科研速度', 'production_factory_max_efficiency_factor': '生产效率上限',
         'political_power_cost': '每日政治点数消耗', 'army_org_factor': '陆军组织度', 'army_org_Factor': '陆军组织度',
         'min_export': '资源出口', 'army_morale_factor': '陆军组织度恢复', 'production_factory_efficiency_gain_factor': '生产效率增长',
         'planning_speed': '计划速度', 'justify_war_goal_time': '战争借口所需时间', 'army_core_defence_factor': '核心领土防御',
         'stability_weekly': '每周稳定度', 'max_planning': '最大计划值', 'monthly_population': '人口月增长',
         'experience_gain_army_factor': '陆军经验获取', 'industrial_capacity_dockyard': '船坞产出', 'land_doctrine_cost_factor': '陆军学说研究花费',
         'command_power_gain_mult': '指挥点数获取', 'army_attack_factor': '陆军进攻', 'army_defence_factor': '陆军防御',
         'unit_limit_bonus': '部队上限', 'training_time_army_factor': '训练时间', 'enemy_justify_war_goal_time': '敌方借口时间',
         'surrender_limit': '投降界限', 'army_core_attack_factor': '核心领土进攻', 'local_resources_factor': '本地资源',
         'supply_node_range': '补给节点范围', 'production_speed_industrial_complex_factor': '民工建造速度',
         'trade_opinion_factor': '贸易好感', 'compliance_gain': '顺从度增长', 'equipment_capture': '装备缴获',
         'mobilization_laws_cost_factor': '征兵法案花费', 'production_speed_rail_way_factor': '铁路建造速度',
         'mobilization_speed': '动员速度', 'training_time_factor': '训练时间', 'army_org_regain': '组织度恢复',
         'experience_gain_factor': '经验获取', 'production_speed_arms_factory_factor': '军工建造速度',
         'war_stability_factor': '战争中稳定度', 'production_speed_infrastructure_factor': '基建建造速度',
         'supply_consumption_factor': '补给消耗', 'out_of_supply_factor': '断补减益', 'army_speed_factor': '陆军速度',
         'naval_speed_factor': '海军速度', 'navy_org_factor': '海军组织度', 'industrial_capacity_factor': '工厂产出',
         'production_speed_dockyard_factor': '船坞建造速度', 'drift_defence_factor': '意识形态漂移防御',
         'send_volunteer_size': '志愿军规模', 'experience_gain_navy_factor': '海军经验获取', 'recon_factor': '侦察',
         'cavalry_attack_factor': '骑兵进攻', 'cavalry_defence_factor': '骑兵防御', 'max_command_power_mult': '最大指挥点数',
         'promote_cost_factor': '晋升花费', 'max_planning_factor': '最大计划值', 'party_popularity_stability_factor': '执政党支持对稳定度影响',
         'syndicalist_drift': '工团主义漂移', 'national_populist_drift': '国家民粹主义漂移', 'radical_socialist_drift': '激进社会主义漂移',
         'totalist_drift': '总体主义漂移', 'experience_gain_army': '每日陆军经验'}
PCT_ABS = {'conscription', 'political_power_gain', 'political_power_cost', 'stability_weekly', 'monthly_population_abs',
           'max_planning', 'unit_limit_bonus', 'experience_gain_army', 'send_volunteer_size', 'min_export',
           'syndicalist_drift', 'national_populist_drift', 'radical_socialist_drift', 'totalist_drift'}
ZH = {}
for l in open('/home/claude/kr/spirit_zh.txt', encoding='utf8'):
    if '|' in l:
        k, v = l.rstrip('\n').split('|', 1); ZH[k] = v

out = []
report = defaultdict(list)


def nearest(ll, cands):
    return min(cands, key=lambda p: km(ll, ALL[p])) if cands else None


for idx in sorted(M):
    tag = M[idx]; c = C[tag]; civ = idx + 1
    mine = provs_of.get(civ, [])
    if not mine: continue
    lines = ['civ\t%d\t%s\t%s' % (idx, SUM[idx][1], tag)]
    stab = c['stability'] if c['stability'] is not None else 0.5
    ws = c['war_support'] if c['war_support'] is not None else 0.5
    lines.append('stab\t%d' % round(stab * 100))
    lines.append('war\t%.1f' % (ws * 100))
    e, t, s = c['laws']
    lines.append('laws\t%d\t%d\t%d' % (ECON[e], TRADE[t], CONS[s]))
    slots = int(c['research_slots'] or 2)
    tech = set(c['tech'])
    done = [k for k, v in TECHMAP.items() if tech & set(v)]
    lines.append('research\t%d\t%s' % (max(1, min(5, slots)), ','.join(done)))
    # parties
    pops = c['pops'] or {}
    tot = sum(pops.values())
    shares = defaultdict(float)
    if tot > 0:
        for k, v in pops.items():
            if k in BLOC: shares[BLOC[k]] += v / tot
    ruling = BLOC.get(c['ruling'], None)
    if not shares and ruling: shares[ruling] = 1.0
    if ruling and shares.get(ruling, 0) == 0: shares[ruling] = 0.01
    if shares:
        order = ['civic_alliance', 'labor_front', 'national_bloc', 'independent_union']
        pm = {k: int(round(shares.get(k, 0) * 1000)) for k in order if shares.get(k, 0) > 0}
        diff = 1000 - sum(pm.values())
        big = max(pm, key=pm.get); pm[big] += diff
        lines.append('party\t%s\t%s' % (ruling or big, ','.join('%s:%d' % (k, v) for k, v in pm.items())))
    sfx = SUM[idx][1].split('_')[-1] if '_' in SUM[idx][1] else ''
    if sfx in SUFFIX and c['ruling'] and SUFFIX[sfx] != c['ruling']:
        report['ideology'].append('%s(%s) 剧本意识形态=%s，KR执政党=%s' % (SUM[idx][1], tag, SUFFIX[sfx], c['ruling']))
    # population
    own_states = [st for st in S.values() if st['owner'] == tag]
    target = sum(st['manpower'] for st in own_states)
    tl = TECH.get(idx, {})
    est = sum(820700 * G[p] * 0.925 * (0.725 + 0.275 * tl.get(REG[p], 100) / 100.0) for p in mine)
    if target > 0 and est > 0:
        mult = max(0.02, min(25.0, target / est))
        lines.append('pop\t%.4f\t%d\t%d' % (mult, target, est))
    # navy
    nd = c['naval_data']
    ships = [0, 0, 0, 0]
    if nd:
        for k, v in nd['ships'].items():
            if k in SHIP: ships[SHIP[k]] += v
    dock = sum(st['dock'] for st in own_states)
    lines.append('navy\t%d\t%s' % (dock, '\t'.join(map(str, ships))))
    # divisions
    ob = c['oob_data']
    if ob and len(ob['units']) == len(DIVS.get(idx, [])) and [u['tpl'] for u in ob['units']] == DIVS[idx]:
        cache = {}
        for j, u in enumerate(ob['units']):
            ll = PLL.get(str(u['loc']))
            if not ll: continue
            key = (round(ll[0], 2), round(ll[1], 2))
            if key not in cache: cache[key] = locate(ll, mine)
            lines.append('div\t%d\t%d\t%.3f\t%.3f' % (j, cache[key], u['str'], u['xp']))
    # factories by state
    st_ll = [(st, st['ll']) for st in own_states if 'll' in st]
    assign = defaultdict(list)
    if st_ll:
        hp = [(HP[q], st['id']) for st in own_states for q in st['provinces'] if q in HP]
        for p in mine:
            la, lo = ALL[p]; cl = math.cos(math.radians(la))
            sid = min(hp, key=lambda z: (z[0][0] - la) ** 2 + ((z[0][1] - lo) * cl) ** 2)[1]
            assign[sid].append(p)
    cap = int(SUM[idx][2])
    used = defaultdict(int)
    def slots_of(p): return 12 if p == cap else 8
    fac = defaultdict(lambda: [0, 0])
    for st, sll in st_ll:
        need = [False] * st['ic'] + [True] * st['mil']
        if not need: continue
        cands = sorted(assign.get(st['id'], []), key=lambda p: -G[p])
        if not cands: cands = sorted(mine, key=lambda p: km(sll, ALL[p]))[:3]
        k = 0
        for mil in need:
            placed = False
            for tries in range(len(cands)):
                p = cands[(k + tries) % len(cands)]
                if used[p] < slots_of(p):
                    used[p] += 1; fac[p][1 if mil else 0] += 1; placed = True; k = (k + tries + 1) % len(cands); break
            if not placed:
                for p in sorted(mine, key=lambda p: km(sll, ALL[p])):
                    if used[p] < slots_of(p):
                        used[p] += 1; fac[p][1 if mil else 0] += 1; placed = True; break
            if not placed: report['factory_overflow'].append(tag)
    for p, (a, b) in sorted(fac.items()):
        lines.append('fac\t%d\t%d\t%d' % (p, a, b))
    # spirits
    for x in c['ideas']:
        if x in LAWS: continue
        idea = K['ideas'].get(x)
        if not idea: continue
        mods = idea['mods']
        name = ZH.get(x, x)
        desc = []
        for mk, mv in mods.items():
            if mk.startswith('cannot_') or mk.startswith('ai_') or 'intel' in mk: continue
            zh = MODZH.get(mk)
            if not zh: continue
            if mk in PCT_ABS and mk not in ('conscription', 'min_export', 'syndicalist_drift', 'national_populist_drift', 'radical_socialist_drift', 'totalist_drift'):
                desc.append('%s %+g' % (zh, mv))
            else:
                desc.append('%s %+g%%' % (zh, round(mv * 100, 1)))
        g = lambda k: mods.get(k, 0.0)
        f = dict(
            Research=g('research_speed_factor'),
            IncomeProduction=g('industrial_capacity_factory') + g('production_factory_max_efficiency_factor') * 0.5 + g('industrial_capacity_factor'),
            EconomyGrowth=g('production_speed_buildings_factor') * 0.5 + g('local_resources_factor') * 0.5,
            IncomeTaxation=-g('consumer_goods_factor'),
            AttackBonus=g('army_attack_factor') + 0.5 * g('army_core_attack_factor'),
            DefenseBonus=g('army_defence_factor') + 0.5 * g('army_core_defence_factor'),
            PopGrowth=g('monthly_population'),
            MovementPoints=g('army_speed_factor'),
            MilitaryUpkeep=g('supply_consumption_factor'))
        desc_s = 'KR 原效果：' + ('；'.join(desc) if desc else '（无可显示的直接数值效果）')
        lines.append('spirit\t%s\t%s\t%s\t%s' % (name.replace('\t', ' '), desc_s.replace('\t', ' '), x,
                                                ','.join('%s=%.4f' % (k, v) for k, v in f.items() if abs(v) > 1e-6)))
    out.append('\n'.join(lines))

open('/home/claude/kr/plan.txt', 'w', encoding='utf8').write('\n'.join(out) + '\n')
json.dump(report, open('/home/claude/kr/report.json', 'w'), ensure_ascii=False, indent=1)
print(len(out), {k: len(v) for k, v in report.items()})
