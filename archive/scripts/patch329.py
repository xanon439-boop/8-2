import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def edit(f,old,new,count=1):
    t=rd(f); n=t.count(old); assert n==count,(f,n,old[:80]); wr(f,t.replace(old,new)); print('ok',f,old.strip()[:60])
def pat(old):
    lines=[l.strip() for l in old.strip('\n').split('\n') if l.strip()]
    return re.compile(r'[ \t]*'+r'\s*(?:\.line \d+\s*)*'.join(re.escape(l) for l in lines)+(r'\n' if old.endswith('\n') else ''))
def medit(f,head,old,new):
    t=rd(f); i=t.index(head); j=t.index('.end method',i); body=t[i:j]
    r=pat(old); m=r.findall(body)
    assert len(m)==1,(f,head,len(m),old[:60]); wr(f,t[:i]+r.sub(lambda _:new,body)+t[j:]); print('ok',f,head[:40],old.strip()[:50])

# 1 海军舰种分配：删除原来的“驱逐+潜艇”分配，改调 Ai329.naval
def naval():
    f='NavalRules.smali'; t=rd(f); i=t.index('.method static aiManage('); j=t.index('.end method',i); body=t[i:j]
    a=body.index('CampaignFix;->aiBuild(')
    a=body.index('\n',a)+1
    b=body.index('\n    :cond_58\n',a)+1
    seg=body[a:b]
    assert 'dockyards:I' in seg and 'lines:[I' in seg and seg.count('lines:[I')==2, seg
    body=body[:a]+'    invoke-static {p0, p1}, %sAi329;->naval(I%sNavalRules$SavedState;)V\n\n    '%(P,P)+body[b:]
    assert body.count(':cond_58')==1, body.count(':cond_58')
    wr(f,t[:i]+body+t[j:]); print('ok naval block removed', len(seg))
naval()

# 2 宣战
edit('WarDiplomacyRules.smali','.method private static countryStrength(I)I','.method static countryStrength(I)I')
H='.method private static runAiTensionClaims(I)V'
medit('WarDiplomacyRules.smali',H,
'''    invoke-static {v15}, %sWarDiplomacyRules;->countryStrength(I)I'''%P,
'''    invoke-static {v15}, %sAi329;->coalition(I)I'''%P)
medit('WarDiplomacyRules.smali',H,'const-wide v18, 0x3fe6666666666666L    # 0.7','const-wide v18, 0x3ff4cccccccccccdL    # 1.3')
medit('WarDiplomacyRules.smali',H,
'''    invoke-static {v7}, %sWarDiplomacyRules;->countryStrength(I)I'''%P,
'''    invoke-static {v7}, %sAi329;->coalition(I)I'''%P)
medit('WarDiplomacyRules.smali',H,'const-wide v24, 0x3fe999999999999aL    # 0.8','const-wide v24, 0x3ff8000000000000L    # 1.5')
medit('WarDiplomacyRules.smali',H,'const-wide v0, 0x3f947ae147ae147bL    # 0.02\n','const-wide v0, 0x3f789374bc6a7efaL    # 0.006\n')
medit('WarDiplomacyRules.smali',H,'const-wide v0, 0x3fa999999999999aL    # 0.05','const-wide v0, 0x3f947ae147ae147bL    # 0.02')
medit('WarDiplomacyRules.smali','.method static onAiDeclareWar(II)Z',
'''    invoke-static {p0, p1}, %sWarDiplomacyRules;->hasValidClaim(II)Z
    move-result v0
    if-eqz v0, :cond_17
    return v2'''%P,
'''    invoke-static {p0, p1}, %sWarDiplomacyRules;->hasValidClaim(II)Z
    move-result v0
    if-eqz v0, :cond_17
    invoke-static {p0, p1}, %sAi329;->strongEnough(II)Z
    move-result v0
    return v0'''%(P,P))

# 3 装甲师上限：1/3、1/4 → 1/7、1/10
medit('DivisionAi.smali','.method static armorLimit(II)I','    const/4 p0, 0x3\n','    const/16 p0, 0x7\n')
medit('DivisionAi.smali','.method static armorLimit(II)I','    const/4 p0, 0x4\n','    const/16 p0, 0xa\n')

# 4 征兵留补员人力
medit('DivisionAi.smali','.method static count(II','invoke-virtual {v3}, %sDivisionRuntime$World;->manpower()J'%P,'invoke-static {v0}, %sAi329;->manpower(I)J'%P)
