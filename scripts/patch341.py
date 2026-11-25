import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
f='ViewsManager.smali'; t=rd(f); old='    invoke-static {p0}, %sResourceMap;->install(%sViewsManager;)V\n'%(P,P)
assert t.count(old)==1; t=t.replace(old,old+'    invoke-static {p0}, %sOccMap340;->install(%sViewsManager;)V\n'%(P,P)); wr(f,t); print('ok install')
f='Menu_InGame_MapModes.smali'; t=rd(f); old='    invoke-static {v0, v1}, %sNavalPressureMap;->addMode(Ljava/util/List;I)V\n'%P
assert t.count(old)==1; t=t.replace(old,old+'    invoke-static {v0, v1}, %sOccMap340;->addMode(Ljava/util/List;I)V\n'%P); wr(f,t); print('ok mapmodes')
