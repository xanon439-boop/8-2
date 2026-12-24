import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=D+'MapRail.smali'; t=open(f).read()
old='    invoke-static {}, %sFleetDesk;->open()V\n'%P
assert t.count(old)==1
t=t.replace(old,'    invoke-static {}, %sNaval338;->open()V\n'%P)
open(f,'w').write(t); print('ok navy tab')
