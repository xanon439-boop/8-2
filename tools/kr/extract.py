import os, re, json, glob, math, sys
sys.path.insert(0, os.path.dirname(__file__))
import pdx

KR = '/home/claude/kaiserreich/kaiserreich-hoi4'
H = KR + '/history'

# ---------- province geography ----------
P = {}
for l in open('/home/claude/kr/hoi_prov.tsv'):
    p = l.rstrip('\n').split('\t')
    P[int(p[0])] = (float(p[1]), float(p[2]), int(p[3]), p[4])
proj = json.load(open('/home/claude/kr/hoiproj.json'))
ctrl = [l.rstrip('\n').split('\t') for l in open('/home/claude/kr/ctrl.tsv')]


def feats(x, y, deg=3):
    X = x / 5632; Y = y / 2048
    return [X ** i * Y ** j for i in range(deg + 1) for j in range(deg + 1 - i)]


def raw_ll(x, y):
    f = feats(x, y)
    return (sum(a * b for a, b in zip(f, proj['la'])), sum(a * b for a, b in zip(f, proj['lo'])))


RES = []
for c in ctrl:
    la, lo, x, y = map(float, c[1:5])
    rla, rlo = raw_ll(x, y)
    e = math.hypot(rla - la, (rlo - lo) * math.cos(math.radians(la)))
    if e < 3.0:
        RES.append((x, y, la - rla, lo - rlo))


def ll(x, y):
    la, lo = raw_ll(x, y)
    ds = sorted(((x - a) ** 2 + (y - b) ** 2, dla, dlo) for a, b, dla, dlo in RES)[:5]
    w = [1 / (d + 400.0) for d, _, _ in ds]
    s = sum(w)
    return la + sum(wi * d[1] for wi, d in zip(w, ds)) / s, lo + sum(wi * d[2] for wi, d in zip(w, ds)) / s


def prov_ll(pid):
    x, y, _, _ = P[pid]
    return ll(x, y)


# ---------- states ----------
states = {}
prov_state = {}
for f in glob.glob(H + '/states/*.txt'):
    b = pdx.load(f)
    s = pdx.get(b, 'state')
    if not s: continue
    sid = int(pdx.get(s, 'id'))
    hist = pdx.get(s, 'history', [])
    bld = pdx.get(hist, 'buildings', [])
    def bi(k):
        v = pdx.get(bld, k)
        return int(float(v)) if v else 0
    provs = [int(v) for _, _, v in pdx.get(s, 'provinces', [])]
    dock = bi('dockyard')
    for k, op, v in bld:
        if k and k.isdigit() and isinstance(v, list):
            nb = pdx.get(v, 'naval_base')
    st = dict(id=sid, manpower=int(float(pdx.get(s, 'manpower', 0))), cat=pdx.get(s, 'state_category'),
              owner=pdx.get(hist, 'owner'), cores=pdx.all_(hist, 'add_core_of'),
              ic=bi('industrial_complex'), mil=bi('arms_factory'), dock=dock, infra=bi('infrastructure'),
              provinces=provs)
    land = [p for p in provs if p in P]
    if land:
        tw = sum(P[p][2] for p in land)
        cx = sum(P[p][0] * P[p][2] for p in land) / tw
        cy = sum(P[p][1] * P[p][2] for p in land) / tw
        st['ll'] = ll(cx, cy)
    vps = pdx.all_(hist, 'victory_points')
    st['vp'] = [[int(v[0][2]), float(v[1][2])] for v in vps if isinstance(v, list) and len(v) >= 2]
    states[sid] = st
    for p in provs: prov_state[p] = sid

# ---------- ideas ----------
IDEA = {}
LAWCAT = {}
for f in glob.glob(KR + '/common/ideas/*.txt'):
    b = pdx.load(f)
    ideas = pdx.get(b, 'ideas', [])
    for cat, op, block in ideas:
        if not isinstance(block, list): continue
        for name, op2, d in block:
            if not name or not isinstance(d, list): continue
            mods = {}
            for k in ('modifier', 'research_bonus', 'equipment_bonus'):
                m = pdx.get(d, k)
                if isinstance(m, list):
                    for mk, _, mv in m:
                        if mk and isinstance(mv, str):
                            try: mods[mk] = float(mv)
                            except ValueError: pass
            IDEA[name] = dict(cat=cat, mods=mods, pic=pdx.get(d, 'picture'), law=pdx.get(d, 'law') == 'yes' or cat in ('economy', 'trade_laws', 'mobilization_laws'))
            LAWCAT[name] = cat

ECON = {'undisturbed_isolation': 0, 'isolation': 0, 'civilian_economy': 0, 'low_economic_mobilisation': 1,
        'partial_economic_mobilisation': 1, 'war_economy': 2, 'tot_economic_mobilisation': 3}
TRADE = {'export_focus': 0, 'free_trade': 1, 'uncontrolled_exports': 1, 'limited_exports': 2, 'closed_economy': 3}
CONS = {'disarmed_nation': 0, 'volunteer_only': 1, 'limited_conscription': 2, 'extensive_conscription': 3,
        'service_by_requirement': 4, 'all_adults_serve': 5, 'scraping_the_barrel': 6}


# ---------- countries ----------
def dlc_cond(limit):
    """returns True/False for has_dlc-only limits, None otherwise"""
    if not isinstance(limit, list) or not limit: return None
    val = True
    for k, op, v in limit:
        if k == 'has_dlc': val = val and True
        elif k == 'NOT' and isinstance(v, list) and all(kk == 'has_dlc' for kk, _, _ in v): val = False
        elif k and k.startswith('has_dlc_') and v in ('yes', 'no'): val = val and (v == 'yes')
        else: return None
    return val


def flatten(b):
    out = []
    i = 0
    while i < len(b):
        k, op, v = b[i]
        if k == 'if' and isinstance(v, list):
            c = dlc_cond(pdx.get(v, 'limit'))
            chain = [(c, v)]
            j = i + 1
            while j < len(b) and b[j][0] in ('else_if', 'else'):
                vv = b[j][2]
                chain.append((dlc_cond(pdx.get(vv, 'limit')) if b[j][0] == 'else_if' else True, vv))
                j += 1
            for cc, vv in chain:
                if cc:
                    out.extend(flatten([x for x in vv if x[0] != 'limit']))
                    break
            i = j
            continue
        out.append((k, op, v))
        i += 1
    return out


countries = {}
for f in glob.glob(H + '/countries/*.txt'):
    tag = os.path.basename(f)[:3]
    if not re.fullmatch(r'[A-Z0-9]{3}', tag) or tag == 'AAA': continue
    b = flatten(pdx.load(f))
    c = dict(tag=tag, file=os.path.basename(f))
    def num(k, d=None):
        v = pdx.get(b, k)
        try: return float(v)
        except (TypeError, ValueError): return d
    c['capital'] = int(num('capital', -1))
    c['stability'] = num('set_stability')
    c['war_support'] = num('set_war_support')
    c['research_slots'] = num('set_research_slots')
    c['convoys'] = num('set_convoys')
    c['oob'] = pdx.get(b, 'oob')
    c['naval_oob'] = pdx.get(b, 'set_naval_oob')
    ideas = []
    for v in pdx.all_(b, 'add_ideas'):
        if isinstance(v, list): ideas += [x[2] for x in v if x[0] is None]
        else: ideas.append(v)
    c['ideas'] = ideas
    econ, trade, cons = 'civilian_economy', 'export_focus', 'volunteer_only'
    for i in ideas:
        if i in ECON: econ = i
        if i in TRADE: trade = i
        if i in CONS: cons = i
    c['laws'] = [econ, trade, cons]
    pol = pdx.get(b, 'set_politics', [])
    c['ruling'] = pdx.get(pol, 'ruling_party')
    c['elections'] = pdx.get(pol, 'elections_allowed')
    pops = {}
    for v in pdx.all_(b, 'set_popularities'):
        for k, op, x in v:
            try: pops[k] = float(x)
            except (TypeError, ValueError): pass
    c['pops'] = pops
    tech = []
    for v in pdx.all_(b, 'set_technology'):
        tech += [k for k, op, x in v if k and x == '1']
    c['tech'] = tech
    c['chars'] = pdx.all_(b, 'recruit_character')
    countries[tag] = c

# ---------- OOB ----------
REG = {'infantry': 0, 'mountaineers': 0, 'marine': 0, 'paratrooper': 0, 'irregular_infantry': 0, 'militia': 0,
       'bicycle_battalion': 0, 'penal_battalion': 0, 'jungle_infantry': 0, 'guards': 0,
       'cavalry': 1, 'camelry': 1, 'mounted_infantry': 1,
       'artillery_brigade': 2, 'anti_tank_brigade': 2, 'anti_air_brigade': 2, 'rocket_artillery_brigade': 2,
       'motorized': 3, 'mechanized': 3, 'amphibious_mechanized': 3, 'mot_artillery_brigade': 2,
       'light_armor': 4, 'medium_armor': 4, 'heavy_armor': 4, 'armored_car': 4, 'super_heavy_armor': 4, 'modern_armor': 4}
SUP = {'engineer': 0, 'recon': 1, 'mot_recon': 1, 'light_tank_recon': 1, 'armored_car_recon': 1, 'cavalry_recon': 1,
       'artillery': 2, 'anti_tank': 2, 'anti_air': 2, 'rocket_artillery': 2, 'mot_artillery': 2,
       'field_hospital': 3, 'logistics_company': 4}
unknown_reg = {}


def reg_type(k):
    if k in REG: return REG[k]
    for key, v in (('armor', 4), ('tank', 4), ('artillery', 2), ('anti_', 2), ('mot', 3), ('mech', 3), ('cav', 1), ('camel', 1), ('horse', 1)):
        if key in k: return v
    unknown_reg[k] = unknown_reg.get(k, 0) + 1
    return 0


def load_oob(name):
    f = H + '/units/' + name + '.txt'
    if not os.path.exists(f): return None
    b = flatten(pdx.load(f))
    tpl = {}
    for t in pdx.all_(b, 'division_template'):
        nm = pdx.get(t, 'name')
        regs = []
        for k, op, v in pdx.get(t, 'regiments', []):
            if not k: continue
            x = int(pdx.get(v, 'x', 0)); y = int(pdx.get(v, 'y', 0))
            regs.append((x, y, reg_type(k), k))
        regs.sort()
        sup = []
        for k, op, v in pdx.get(t, 'support', []):
            if k: sup.append(k)
        tpl[nm] = dict(regs=[r[2] for r in regs], regnames=[r[3] for r in regs], sup=sup)
    units = []
    for u in pdx.all_(b, 'units'):
        for k, op, v in u:
            if k == 'division':
                units.append(dict(tpl=pdx.get(v, 'division_template'), loc=int(pdx.get(v, 'location', -1)),
                                  xp=float(pdx.get(v, 'start_experience_factor', 0) or 0),
                                  str=float(pdx.get(v, 'start_equipment_factor', 1) or 1),
                                  name=pdx.get(v, 'name')))
    prod = []
    for ie in pdx.all_(b, 'instant_effect'):
        for k, op, v in ie:
            if k == 'add_equipment_production':
                eq = pdx.get(v, 'equipment', [])
                prod.append(dict(type=pdx.get(eq, 'type'), factories=float(pdx.get(v, 'requested_factories', 0) or 0)))
    return dict(templates=tpl, units=units, production=prod)


def load_naval(name):
    f = H + '/units/' + name + '.txt'
    if not os.path.exists(f): return None
    txt = open(f, encoding='utf-8-sig', errors='replace').read()
    cnt = {}
    for d in re.findall(r'definition\s*=\s*([a-z_]+)', txt):
        cnt[d] = cnt.get(d, 0) + 1
    bases = [int(x) for x in re.findall(r'naval_base\s*=\s*(\d+)', txt)]
    convoys = re.findall(r'add_convoy|convoy', txt)
    return dict(ships=cnt, bases=bases)


for tag, c in countries.items():
    c['oob_data'] = load_oob(c['oob']) if c['oob'] else None
    c['naval_data'] = load_naval(c['naval_oob']) if c['naval_oob'] else None

# provinces lat/lon for everything referenced
need = set()
for c in countries.values():
    if c['oob_data']:
        for u in c['oob_data']['units']:
            if u['loc'] in P: need.add(u['loc'])
    if c['naval_data']:
        for p in c['naval_data']['bases']:
            if p in P: need.add(p)
for s in states.values():
    for p, _ in s['vp']:
        if p in P: need.add(p)
pll = {p: prov_ll(p) for p in need}

json.dump(dict(states=states, countries=countries, ideas=IDEA, prov_ll=pll, prov_state=prov_state,
               unknown_reg=unknown_reg), open('/home/claude/kr/kr.json', 'w'), ensure_ascii=False)
print(len(states), len(countries), len(IDEA), 'unknown regs', unknown_reg)
