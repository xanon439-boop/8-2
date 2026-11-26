import sys,os
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
f=W+'Rail361.smali'; t=open(f,encoding='utf8').read()
P='Lage/of/civilizations2/jakowski/lukasz/'
for a in ('x','y'):
    o='invoke-static {v3, v9}, %sSeaMap;->%s(%sProvince;F)I'%(P,a,P)
    assert t.count(o)==1,a
    t=t.replace(o,o.replace('SeaMap;','RailPos362;'))
open(f,'w',encoding='utf8').write(t); print('ok railpos')
import re
# v362b：所有叠加层的省份横向位置统一修正
f=W+'SeaMap.smali'; t=open(f,encoding='utf8').read()
i=t.index('.method static x('+P+'Province;F)I'); j=t.index('.end method',i)
t=t[:i]+'''.method static x(%sProvince;F)I
    .registers 2
    invoke-static {p0, p1}, %sRailPos362;->x(%sProvince;F)I
    move-result p0
    return p0
'''%(P,P,P)+t[j:]
open(f,'w',encoding='utf8').write(t)
n=0
for c in ['ResourceMarkers279','FrontlineRules','BattlePlans','DivisionCounters','DivisionMap','ArmyDesk$BorderPaint',
          'NavalPressureMap','NavalRules','SeaAreas','SeaFill348','CampaignFixes']:
    f=W+c+'.smali'; t=open(f,encoding='utf8').read()
    t,k=re.subn(r'invoke-virtual(/range)? \{([^}]*)\}, '+re.escape(P)+r'Province;->getTranslateProvincePosX\(\)I',
                lambda m:'invoke-static%s {%s}, %sRailPos362;->tx(%sProvince;)I'%(m.group(1) or '',m.group(2),P,P),t)
    assert k>0,c; n+=k
    open(f,'w',encoding='utf8').write(t)
print('ok overlays',n)
