import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def one(t,a,b):
    assert t.count(a)==1,(a[:70],t.count(a)); return t.replace(a,b)
def body(t,head,new):
    i=t.index(head); j=t.index('.end method',i); return t[:i]+head+'\n'+new+t[j:]
S='%sTensionBalance$Snapshot;'%P
f='TensionBalance.smali'; t=rd(f)
# 包可见
for a in ['.method private static ledger()','.method private static apply(','.method private static applyScript(']:
    t=one(t,a,a.replace('private ',''))
t=body(t,'.method static add(F)V','    .registers 1\n    invoke-static {p0}, %sTension359;->add(F)V\n    return-void\n'%P)
t=body(t,'.method static activityDelta(F)F','    .registers 1\n    return p0\n')
t=body(t,'.method static war(II)V','    .registers 2\n    invoke-static {p0, p1}, %sTension359;->war(II)V\n    return-void\n'%P)
t=body(t,'.method static claim()V','    .registers 0\n    return-void\n')
t=body(t,'.method static peace()V','    .registers 0\n    invoke-static {}, %sTension359;->peace()V\n    return-void\n'%P)
t=body(t,'.method static industryEvent(%sIndustryEvent;)V'%P,'    .registers 1\n    return-void\n')
t=body(t,'.method static advance()V','    .registers 0\n    invoke-static {}, %sTension359;->advance()V\n    return-void\n'%P)
# 国策 / 事件的剧本目标：立即到位，不再每回合最多 2 点
i=t.index('.method static applyScript('); j=t.index('.end method',i); b=t[i:j]
b=one(b,'    const/high16 v2, 0x40000000    # 2.0f\n','    const/high16 v2, 0x447a0000    # 1000.0f\n'); t=t[:i]+b+t[j:]
t=one(t,U('\\n%s · 宣战 +%.1f · 宣称 +%.1f\\n动员 %+.1f · 和约 %.1f\\n自然回落 %.1f · 剧本 %+.1f'),U('\\n%s · 宣战 +%.1f · 宣称 +%.1f\\n吞并/其他 %+.1f · 和约 %.1f\\n逐条回落 %.1f · 国策事件 %+.1f'))
wr(f,t)
f='TensionBalance$Snapshot.smali'; t=rd(f)
t=one(t,'.field activity:F\n','.field activity:F\n\n.field gen359:Ljava/util/HashMap;\n'); wr(f,t)
f='WarDiplomacyRules.smali'; t=rd(f)
i=t.index('.method static onPeaceTreatySent('); j=t.index('.end method',i); b=t[i:j]
b=one(b,'    :cond_a\n','    :cond_a\n    invoke-static {p0}, %sTension359;->treaty(%sPeaceTreaty_GameData;)V\n'%(P,P)); t=t[:i]+b+t[j:]
wr(f,t); print('ok hoi4 tension')
