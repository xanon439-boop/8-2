import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=D+'BattlePlans.smali'; t=open(f).read()
old='    invoke-static {p0, v2}, %sAiLineCoverage290;->fill(ILjava/util/List;)Z\n'%P
assert t.count(old)==1
t=t.replace(old,'    invoke-static {p0, v2}, %sArmy333;->turn(ILjava/util/List;)V\n\n'%P+old)
open(f,'w').write(t); print('ok aiCore hook')
