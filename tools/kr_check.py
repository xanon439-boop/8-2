import sys, collections, json; sys.path.insert(0,'/home/claude/w/tools'); import jser
V=jser.val; L=lambda o:o.fields['_list'] if isinstance(o,jser.Obj) and '_list' in o.fields else []
MEN=[1000,1000,500,1000,500]
def load(path):
    r=jser.load(path+'/kaissreich'); pd=jser.load(path+'/kaissreich_PD'); w=jser.load(path+'/kaissreich_W')
    owners=[V(x) for x in L(pd.fields['lProvinceOwners'])]
    waste=set(V(x) for x in L(w.fields['lWastelandProvincesIDs']))
    tags=[V(x) for x in L(r.fields['lCivsTags'])]
    out={}
    for i,s in enumerate(L(r.fields['initialCountrySetup'])):
        st=s.fields.get('divisions'); ind=s.fields.get('industry')
        divs=L(st.fields.get('divisions')) if isinstance(st,jser.Obj) else []
        civ=mil=0
        if isinstance(ind,jser.Obj) and isinstance(ind.fields.get('sites'),jser.Obj):
            for k,site in ind.fields['sites'].fields.get('_map',[]):
                for f in L(V(site).fields.get('factories')):
                    if V(V(f).fields.get('military')): mil+=1
                    else: civ+=1
        prov=collections.Counter(d.fields['province'] for d in divs)
        bad=[p for p in prov if p<0 or p>=len(owners) or owners[p]!=i+1 or p in waste]
        out[tags[i]]=dict(civ=i+1,divs=len(divs),prov=prov,bad=bad,factories=(civ,mil),
            happy=V(L(r.fields['lHappiness'])[i]),
            res=[V(x) for x in (dict((V(k),v) for k,v in r.fields['openingResources260'].fields['_map']).get(i+1) or [])],
            cap=V(L(r.fields['lCivsCapitals'])[i]), divobjs=divs, eq=[V(x) for x in (s.fields.get('initialEquipment') or [])])
    return out
