import json,math,heapq,sys,collections
sys.path.insert(0,'/home/claude/terr'); from classify import latof,lonof,yof,cx
rows={l.split('\t')[0]:l.rstrip('\n').split('\t') for l in open('/home/claude/terr/dump2.tsv',encoding='utf8') if l.strip()}
def ids(s): s=s.strip('[]'); return [x for x in s.split(',') if x]
seaset=set(x for r in rows.values() for x in ids(r[17]))
land={k for k,r in rows.items() if r[11] not in ('','null','荒芜之地') and k not in seaset}
LL={k:(latof(int(r[2])),lonof(int(r[1]))) for k,r in rows.items()}
def km(a,b):
    (la1,lo1),(la2,lo2)=a,b
    p=math.pi/180; d=math.sin((la2-la1)*p/2)**2+math.cos(la1*p)*math.cos(la2*p)*math.sin((lo2-lo1)*p/2)**2
    return 12742*math.asin(math.sqrt(min(1,d)))
COST={'山地':3.0,'丘陵':1.6,'森林':1.3,'沙漠':2.0}
nb={k:[n for n in ids(rows[k][16]) if n in land] for k in land}
# 城市 → 省
cities=[]
for l in open('cities.txt',encoding='utf8'):
    if l.startswith('#') or not l.strip(): continue
    n,la,lo,t=l.strip().split('|'); cities.append((n,float(la),float(lo),int(t)))
def province_of(la,lo):
    x=cx[0]*lo+cx[1]; y=yof(la)
    best=None
    for k in land:
        r=rows[k]; X,Y=int(r[1]),int(r[2])
        inb = int(r[3])<=x<=int(r[4]) and int(r[5])<=y<=int(r[6])
        d=(X-x)**2+(Y-y)**2 - (10**6 if inb else 0)
        if best is None or d<best[0]: best=(d,k)
    return best[1], math.sqrt(max(0,best[0]+(10**6 if best[0]<0 else 0)))
hubs={}
CITY_LL={n:(la,lo) for n,la,lo,t in cities}
for n,la,lo,t in cities:
    k,dist=province_of(la,lo)
    if k in hubs and hubs[k][1]<=t: continue
    hubs[k]=(n,t)
print('hubs',len(hubs),'cities',len(cities))
H=list(hubs)
def region_level(la,lo):
    if 36<=la<46 and 13<lo<=30: return 2            # 巴尔干（v363）
    if 24<=la<36 and -100<=lo<=-80: return 2         # 美国南部（v363）
    if la>45 and -100<=lo<-90: return 2              # 美加中北部草原（v363）
    if 49<=la<=61 and -11<=lo<=2: return 3          # 英国、爱尔兰
    if 42<=la<=56 and -5<=lo<=24: return 3           # 西欧中欧
    if 30<=la<=47 and 129<=lo<=146: return 3          # 日本
    if 25<=la<=50 and -98<=lo<=-66: return 3          # 美国东部
    if 42<=la<=50 and -84<=lo<=-60: return 3          # 加拿大东部
    if 35<=la<=72 and -12<=lo<=60: return 2          # 欧洲其余、苏联欧洲部分
    if 24<=la<=55 and -125<=lo<=-60: return 2         # 北美其余
    if 33<=la<=48 and 118<=lo<=131: return 2          # 朝鲜、满洲
    if 8<=la<=35 and 68<=lo<=92: return 2             # 印度
    if 21<=la<=41 and 108<=lo<=123: return 2          # 中国东部
    if -36<=la<=-22 and 16<=lo<=33: return 2          # 南非
    if -38<=la<=-20 and -66<=lo<=-43: return 2        # 阿根廷、巴西南部
    if -39<=la<=-26 and 138<=lo<=154: return 2        # 澳大利亚东南
    return 1
BIG={'London','Paris','Berlin','New York','Chicago','Tokyo','Osaka','Essen','Dusseldorf','Vienna','Moscow','Petrograd','St. Petersburg','Detroit','Philadelphia'}
def hub_level(n,t):
    la,lo=CITY_LL[n]
    if n in BIG: return 5
    return {3:(4,3),2:(3,2),1:(2,1)}[region_level(la,lo)][0 if t==1 else 1]
def path(a,b,limit):
    dist={a:0.0}; prev={}; pq=[(0.0,a)]
    while pq:
        d,u=heapq.heappop(pq)
        if u==b: break
        if d>dist.get(u,1e18) or d>limit: continue
        for v in nb[u]:
            w=km(LL[u],LL[v])*COST.get(rows[v][11],1.0)
            nd=d+w
            if nd<dist.get(v,1e18): dist[v]=nd; prev[v]=u; heapq.heappush(pq,(nd,v))
    if b not in dist: return None,None
    p=[b]
    while p[-1]!=a: p.append(prev[p[-1]])
    return p[::-1], dist[b]
def maxlen(a,b):
    la=(LL[a][0]+LL[b][0])/2; lo=(LL[a][1]+LL[b][1])/2
    if 35<=la<=72 and -12<=lo<=45: return 900
    if 25<=la<=50 and -100<=lo<=-60: return 1000
    if 30<=la<=47 and 128<=lo<=146: return 800
    return 1700
# RNG
D={}
for i,a in enumerate(H):
    for b in H[i+1:]:
        D[(a,b)]=D[(b,a)]=km(LL[a],LL[b])
edges=[]
for i,a in enumerate(H):
    for b in H[i+1:]:
        d=D[(a,b)]
        if d>maxlen(a,b): continue
        ok=True
        for c in H:
            if c==a or c==b: continue
            if max(D[(a,c)],D[(b,c)])<d: ok=False; break
        if ok: edges.append((a,b,d))
print('rng edges',len(edges))
lines=[]; seg=collections.defaultdict(int)
for a,b,d in edges:
    p,c=path(a,b,d*4.2)
    if not p or c>d*4.0: continue
    la=(LL[a][0]+LL[b][0])/2; lo=(LL[a][1]+LL[b][1])/2
    lv=region_level(la,lo)
    if hubs[a][1]==1 and hubs[b][1]==1: lv+=1
    lv=max(1,min(5,lv))
    lines.append({'l':lv,'from':hubs[a][0],'to':hubs[b][0],'path':[int(x) for x in p]})
    for u,v in zip(p,p[1:]):
        k=(min(u,v),max(u,v)); seg[k]=max(seg[k],lv)
deg=collections.Counter()
for l in lines: deg[l['from']]+=1; deg[l['to']]+=1
for a in H:
    if deg[hubs[a][0]]: continue
    near=sorted((D[(a,b)],b) for b in H if b!=a)[:4]
    for d,b in near:
        if d>maxlen(a,b)*1.3: break
        p,c=path(a,b,d*6)
        if p and c<=d*5.5:
            lv=max(1,region_level((LL[a][0]+LL[b][0])/2,(LL[a][1]+LL[b][1])/2)-1)
            lines.append({'l':lv,'from':hubs[a][0],'to':hubs[b][0],'path':[int(x) for x in p]})
            for u,v in zip(p,p[1:]):
                k=(min(u,v),max(u,v)); seg[k]=max(seg[k],lv)
            deg[hubs[a][0]]+=1; break
print('lines',len(lines),'segments',len(seg),'isolated',[hubs[a][0] for a in H if not deg[hubs[a][0]]])
out={'version':1,'note':'铁路与补给中心（参照钢铁雄心4）。hubs: p=省份编号 l=补给中心等级；rails: l=铁路等级(1-5) path=省份编号序列',
     'hubs':[{'p':int(k),'l':hub_level(n,t),'n':n} for k,(n,t) in sorted(hubs.items(),key=lambda x:int(x[0]))],
     'rails':lines}
json.dump(out,open('kaissreich_RAIL.json','w',encoding='utf8'),ensure_ascii=False,separators=(',',':'))
json.dump({'seg':[[int(a),int(b),l] for (a,b),l in seg.items()],'hubs':[[int(k),t] for k,(n,t) in hubs.items()]},open('preview.json','w'))
