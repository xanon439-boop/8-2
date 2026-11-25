import os,re,sys
R=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz'; P='Lage/of/civilizations2/jakowski/lukasz/'
methods={}
for f in os.listdir(R):
    s=open(os.path.join(R,f),encoding='utf-8').read()
    cls=re.search(r'^\.class[^\n]* (L[^;]+;)',s,re.M).group(1); sup=re.search(r'^\.super (L[^;]+;)',s,re.M).group(1)
    ifs=re.findall(r'^\.implements (L[^;]+;)',s,re.M)
    methods[cls]=(sup,ifs,set(m.split()[-1] for m in re.findall(r'^\.method [^\n]+',s,re.M)))
def has(k,name,seen=()):
    if k not in methods: return not k.startswith(P)
    sup,ifs,ms=methods[k]
    if name in ms: return True
    return any(has(x,name) for x in [sup]+ifs)
bad=0;n=0
for c in sys.argv[2:]:
    p=os.path.join(R,c+'.smali')
    if not os.path.exists(p): continue
    for cl,name in re.findall(r'invoke-\w+(?:/range)? \{[^}]*\}, (L[^;]+;)->([^\s]+)',open(p,encoding='utf-8').read()):
        if not cl.startswith(P): continue
        n+=1
        if not has(cl,name): bad+=1; print('MISSING',c,cl,name)
print('checked',n,'missing',bad)
