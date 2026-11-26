import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
# 1. 和平时期边境部署：BattlePlans.aiCore 中驻防/前线准备之后接管部分部队
t=rd('BattlePlans.smali')
i=t.index('.method static aiCore(I)V'); j=t.index('.end method',i); b=t[i:j]
old='invoke-static {p0, v2, v3}, %sFrontlineAi;->prepare(I%s;Ljava/util/Set;)V'%(P,'Ljava/util/List')
assert b.count(old)==1, 'aiCore hook'
b=b.replace(old, old+'\n\n    invoke-static {p0, v2, v3}, %sBorder353;->peace(ILjava/util/List;Ljava/util/Set;)Ljava/util/Set;\n\n    move-result-object v3'%P)
t=t[:i]+b+t[j:]; wr('BattlePlans.smali',t); print('ok border')
# 2. 世界紧张度移到右上角
t=rd('HudPlacement.smali')
i=t.index('.method static placeBadge([[II)V'); j=t.index('.end method',i)+len('.end method')
t=t[:i]+'.method static placeBadge([[II)V\n    .registers 2\n    invoke-static {p0, p1}, %sTop353;->place([[II)V\n    return-void\n.end method'%P+t[j:]
wr('HudPlacement.smali',t); print('ok tension')
