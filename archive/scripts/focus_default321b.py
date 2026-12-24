import sys,re
p=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/FocusTrees.smali'
s=open(p,encoding='utf-8').read()
a='\\"prereq\\":[\\"kr_generic_infrastructure_effort\\"],\\"statEffects\\":[\\"factories.civilian add 2\\"]}'
b='\\"prereq\\":[\\"kr_generic_infrastructure_effort\\"],\\"effects\\":{\\"civilFactories\\":2}}'
assert s.count(a)==3, s.count(a); s=s.replace(a,b)
# shift cols >=8 by -4 only within kr_generic objects of DEFAULT_JSON
n=0
def f(m):
    global n
    o=m.group(0)
    def g(k):
        global n
        c=int(k.group(1))
        if c>=8: n+=1; return '\\"col\\":%d'%(c-4)
        return k.group(0)
    return re.sub(r'\\"col\\":(\d+)',g,o)
s=re.sub(r'\{\\"id\\":\\"kr_generic_[^{}]*(\{[^{}]*\}[^{}]*)?\}',f,s)
assert n==87, n
open(p,'w',encoding='utf-8').write(s); print('FocusTrees default patched, cols',n)
