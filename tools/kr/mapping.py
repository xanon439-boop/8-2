import json,sys,math
sys.path.insert(0,'/home/claude/terr'); from classify import latof,lonof
d=json.load(open('/home/claude/kr/kr.json'))
S=d['states']; C=d['countries']
rows={int(l.split('\t')[0]):l.split('\t') for l in open('/home/claude/terr/dump2.tsv',encoding='utf8') if l.strip()}
def aoc_ll(p): r=rows[p]; return latof(int(r[2])),lonof(int(r[1]))
def km(a,b):
    p=math.pi/180;(la1,lo1),(la2,lo2)=a,b
    h=math.sin((la2-la1)*p/2)**2+math.cos(la1*p)*math.cos(la2*p)*math.sin((lo2-lo1)*p/2)**2
    return 12742*math.asin(math.sqrt(min(1,h)))
kr={}
for t,c in C.items():
    own=[s for s in S.values() if s['owner']==t]
    if not own: continue
    cap=S.get(str(c['capital']))
    kr[t]=dict(civ=sum(s['ic'] for s in own),mil=sum(s['mil'] for s in own),div=len(c['oob_data']['units']) if c['oob_data'] else 0,
               stab=round((c['stability'] or 0.5)*100), ll=cap['ll'] if cap and 'll' in cap else own[0].get('ll'), nst=len(own))
aoc=[l.rstrip('\n').split('\t') for l in open('sum.tsv',encoding='utf8')]
res={}
for a in aoc:
    i=int(a[0]); tag=a[1]; cap=int(a[2]); div=int(a[6][3:]); civ=int(a[9][3:]); mil=int(a[10][3:]); h=int(a[3][1:])
    if cap<0: continue
    all_=aoc_ll(cap)
    base=tag.split('_')[0]
    cands=[]
    for t,k in kr.items():
        if not k['ll']: continue
        dist=km(all_,k['ll'])
        score=dist/300.0 + (0 if k['div']==div else 3) + (0 if (k['civ'],k['mil'])==(civ,mil) else 2) + (0 if k['stab']==h else 1) + (0 if t==base[:3] else 1.5)
        cands.append((score,t,dist,k))
    cands.sort()
    s,t,dist,k=cands[0]
    res[i]=dict(aoc=tag,kr=t,score=round(s,2),dist=round(dist),match=(k['div']==div,(k['civ'],k['mil'])==(civ,mil),k['stab']==h),alt=[c[1] for c in cands[1:4]])
for i,r in res.items(): print(i,r['aoc'],'->',r['kr'],r['score'],r['dist'],r['match'],r['alt'])
json.dump({str(i):r['kr'] for i,r in res.items()},open('/home/claude/kr/map_auto.json','w'))
