import json,re
d=json.load(open('chars.json')); T=json.load(open('traits.json'))
m={int(k):v for k,v in json.load(open('map_auto.json')).items()}
for k in (125,173,174,175,176): m.pop(k,None)
SUM=[l.rstrip('\n').split('\t') for l in open('sum.tsv',encoding='utf8')]
ZH=dict(l.rstrip('\n').split('|',1) for l in open('traits_zh.txt',encoding='utf8') if '|' in l)
def eff(tid):
    mo=T.get(tid,{}).get('mods',{})
    a=dfn=pl=sp=0.0
    for k,v in mo.items():
        kl=k.lower()
        if k=='attack_skill': a+=0.05*v
        elif k=='defense_skill': dfn+=0.05*v
        elif k=='planning_skill': pl+=0.075*v
        elif k=='logistics_skill': sp-=0.05*v
        elif k=='defence': dfn+=v
        elif k=='breakthrough_factor': a+=0.5*v
        elif k in ('planning_speed',): pl+=v
        elif k=='max_planning': pl+=0.5*v
        elif k=='supply_consumption_factor': sp+=v
        elif k=='out_of_supply_factor': sp+=0.3*v
        elif k=='max_dig_in_factor': dfn+=0.1*v
        elif k=='max_dig_in': dfn+=0.01*v
        elif k=='army_morale_factor': a+=0.25*v; dfn+=0.25*v
        elif k=='skill_bonus_factor': a+=0.2*v; dfn+=0.2*v
        elif '.attack' in kl: a+=0.25*v
        elif '.defence' in kl: dfn+=0.25*v
        elif 'attack_factor' in kl and kl.startswith(('army_','cavalry','motorized','mechanized','modifier_army')): a+=0.4*v
        elif 'defence_factor' in kl and kl.startswith(('army_','cavalry','motorized','mechanized','modifier_army')): dfn+=0.4*v
    return [round(a,4),round(dfn,4),round(pl,4),round(sp,4)]
traits={}
countries={}
used=set()
for idx,kr in sorted(m.items()):
    base=SUM[idx][1].split('_')[0]
    lst=[]
    seen=set()
    for cid,top in d['recruit'].get(kr,[]):
        if not top or cid in seen: continue
        ch=d['chars'].get(cid)
        if not ch: continue
        seen.add(cid)
        name=ch['name']
        if name==cid or re.match(r'^[A-Z]{3}_',name):
            name=' '.join(w.capitalize() for w in re.sub(r'^[A-Z0-9]{3}_','',cid).split('_'))
        name=re.sub(r'[§£$][^ ]*','',name).strip()
        for role,code in (('field_marshal','F'),('corps_commander','G'),('navy_leader','A')):
            r=ch['roles'].get(role)
            if not r or r['visible']: continue
            ts=[t for t in r['traits'] if t in ZH]
            used.update(ts)
            lst.append([cid,name,code,r['skill'],r['atk'],r['dfn'],r['a'],r['b'],','.join(ts)])
            break
    if lst: countries.setdefault(base,[]).extend(lst)
for t in used: traits[t]=[ZH[t]]+eff(t)
out=dict(schema=1,source='Kaiserreich d21f1c7',traits=traits,countries=countries)
json.dump(out,open('/home/claude/kr/kaissreich_COMMANDERS.json','w'),ensure_ascii=False,separators=(',',':'))
from collections import Counter
c=Counter(x[2] for v in countries.values() for x in v)
print(len(countries),c,len(traits))
print(countries['GER'][:6])
chars=set(''.join(x[1] for v in countries.values() for x in v))
print(''.join(sorted(c for c in chars if ord(c)>127)))
