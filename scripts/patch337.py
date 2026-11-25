import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=D+'SeaBattle.smali'; t=open(f).read()
i=t.index('.method static round('); j=t.index('.end method',i); b=t[i:j]
old='    invoke-static {v0, v2}, %sNavalEngagement;->begin(%sNavalRules$SeaZone;Ljava/util/Map;)V\n'%(P,P)
assert b.count(old)==1
b=b.replace(old,'    invoke-static {v0, v1, v2}, %sBattle337;->resolve(%sNavalRules$SeaZone;Ljava/util/List;Ljava/util/Map;)V\n\n    return-void\n'%(P,P))
open(f,'w').write(t[:i]+b+t[j:]); print('ok round')
