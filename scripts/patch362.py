import sys,os
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
f=W+'Rail361.smali'; t=open(f,encoding='utf8').read()
P='Lage/of/civilizations2/jakowski/lukasz/'
for a in ('x','y'):
    o='invoke-static {v3, v9}, %sSeaMap;->%s(%sProvince;F)I'%(P,a,P)
    assert t.count(o)==1,a
    t=t.replace(o,o.replace('SeaMap;','RailPos362;'))
open(f,'w',encoding='utf8').write(t); print('ok railpos')
