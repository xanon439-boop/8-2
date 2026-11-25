import sys, json, collections; sys.path.insert(0,'/home/claude/w/tools'); import jser
V=jser.val
r=jser.load('kaissreich'); pd=jser.load('kaissreich_PD')
L=lambda o: o.fields['_list'] if isinstance(o,jser.Obj) and '_list' in o.fields else (o or [])
tags=[V(x) for x in L(r.fields['lCivsTags'])]
happy=[V(x) for x in L(r.fields['lHappiness'])]
tech=[V(x) for x in L(r.fields['lTechnologyLevels'])]
owners=[V(x) for x in L(pd.fields['lProvinceOwners'])]
prov=collections.Counter(owners)
res={V(k):[V(i) for i in v] for k,v in r.fields['openingResources260'].fields['_map']}
setup=L(r.fields['initialCountrySetup'])
rows=[]
for i,t in enumerate(tags):
    civ=i+1
    s=setup[i] if i<len(setup) else None
    civil=mil=slots=0; divs=men=0; tmpl=collections.Counter(); eq=None; stock=0; arty=0
    if isinstance(s,jser.Obj):
        ind=s.fields.get('industry')
        if isinstance(ind,jser.Obj):
            stock=V(ind.fields.get('stock')) or 0
            sites=ind.fields.get('sites')
            if isinstance(sites,jser.Obj):
                for k,site in sites.fields.get('_map',[]):
                    site=V(site)
                    slots+=V(site.fields.get('slots')) or 0
                    for f in L(site.fields.get('factories')):
                        f=V(f)
                        if V(f.fields.get('military')): mil+=1
                        else: civil+=1
        eq=[round(V(x)) for x in (s.fields.get('initialEquipment') or [])]
        st=s.fields.get('divisions')
        if isinstance(st,jser.Obj):
            for d in L(st.fields.get('divisions')):
                d=V(d); divs+=1; men+=V(d.fields.get('men')) or 0
                tp=V(d.fields.get('template'))
                line=[V(x) for x in (tp.fields.get('line') or [])] if isinstance(tp,jser.Obj) else []
                kinds=tuple(sorted(collections.Counter(x for x in line if x>=0).items()))
                tmpl[kinds]+=1
    rows.append(dict(civ=civ,tag=t,prov=prov.get(civ,0),civil=civil,mil=mil,slots=slots,divs=divs,men=men,
                     templates={str(k):v for k,v in tmpl.items()},eq=eq,stock=stock,happy=happy[i] if i<len(happy) else None,
                     tech=round(tech[i],2) if i<len(tech) else None,res=res.get(civ),spread=res.get(-civ)))
json.dump(rows,open('/home/claude/w/scen/kr_rows.json','w'),ensure_ascii=False,indent=0)
act=[x for x in rows if x['prov']>0]
print('有领土国家',len(act),'总省',sum(prov.values()), '0号', prov.get(0))
act.sort(key=lambda x:-(x['civil']+x['mil']))
print('tag prov civ/mil slots divs men(k) happy tech res stock eq')
for x in act[:45]:
    print(x['tag'],x['prov'],'%d/%d'%(x['civil'],x['mil']),x['slots'],x['divs'],x['men']//1000,x['happy'],x['tech'],x['res'],round(x['stock']),x['eq'])
