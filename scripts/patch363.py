import sys
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=W+'BattlePlans.smali'; t=open(f,encoding='utf8').read()
o='    invoke-static {p0}, %sAi318;->refit(I)I\n'%P
i=t.index('.method static aiCore(I)V'); j=t.index('.end method',i)
body=t[i:j]; assert body.count(o)==1
body=body.replace(o,'    invoke-static {p0}, %sSpread363;->run(I)V\n'%P+o)
t=t[:i]+body+t[j:]
open(f,'w',encoding='utf8').write(t); print('ok spread')
