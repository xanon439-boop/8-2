import sys,glob,json,re,os
sys.path.insert(0,'/home/claude/kr/py'); import pdx
KR='/home/claude/kaiserreich/kaiserreich-hoi4'
loc=json.load(open('/home/claude/kr/loc_en.json'))
chars={}
for f in glob.glob(KR+'/common/characters/*.txt'):
    b=pdx.load(f)
    for k,op,v in b:
        if k!='characters' or not isinstance(v,list): continue
        for cid,_,d in v:
            if not cid or not isinstance(d,list): continue
            roles={}
            for role in ('field_marshal','corps_commander','navy_leader'):
                r=pdx.get(d,role)
                if isinstance(r,list):
                    tr=pdx.get(r,'traits',[])
                    roles[role]=dict(traits=[x[2] for x in tr if x[0] is None] if isinstance(tr,list) else [],
                        skill=int(float(pdx.get(r,'skill',1))), atk=int(float(pdx.get(r,'attack_skill',1))), dfn=int(float(pdx.get(r,'defense_skill',1))),
                        a=int(float(pdx.get(r,'planning_skill',pdx.get(r,'maneuvering_skill',1)))), b=int(float(pdx.get(r,'logistics_skill',pdx.get(r,'coordination_skill',1)))),
                        visible=pdx.get(r,'visible') is not None)
            if roles:
                nm=pdx.get(d,'name',cid)
                chars[cid]=dict(id=cid,name=loc.get(nm,loc.get(cid,nm)),roles=roles)
rec={}
for f in glob.glob(KR+'/history/countries/*.txt'):
    tag=os.path.basename(f)[:3]
    b=pdx.load(f)
    ids=[]
    def walk(bb,top):
        for k,op,v in bb:
            if k=='recruit_character' and isinstance(v,str): ids.append((v,top))
            elif k=='if' and isinstance(v,list): walk(v,False)
    walk(b,True)
    rec[tag]=ids
json.dump(dict(chars=chars,recruit=rec),open('/home/claude/kr/chars.json','w'),ensure_ascii=False)
m=json.load(open('/home/claude/kr/map_auto.json'))
tags=set(m.values())
n=0;roles={'field_marshal':0,'corps_commander':0,'navy_leader':0}
for t in tags:
    for cid,top in rec.get(t,[]):
        c=chars.get(cid)
        if c:
            n+=1
            for r in c['roles']: roles[r]+=1
print(len(chars),n,roles)
print([ (c['name']) for cid,top in rec['GER'] for c in [chars.get(cid)] if c][:20])
