import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def span(t,head):
    i=t.index(head); j=t.index('.end method',i)+len('.end method'); return i,j
def fields(f,decls):
    t=rd(f); k=t.index('# instance fields\n')+len('# instance fields\n')
    t=t[:k]+''.join('.field %s\n\n'%d for d in decls)+t[k:]; wr(f,t); print('ok fields',f)
fields('Save_Provinces_GameData.smali',['occResist340:F','occComply340:F','occOwner340:I','occTurn340:I'])
fields('IndustryRules$Country.smali',['refinery340:I','refineryQueue340:I','refineryProgress340:I'])
fields('DivisionModel$Division.smali',['volunteerFrom340:I'])
# 1 资源产出
Y='ResourceYield;->perTurn(%sGame;)Ljava/util/Map;'%P
for f,head in [('CampaignTrade$Market.smali','.method private readDeposits()V'),('CampaignTrade.smali','.method private static productionEstimate(I)')]:
    t=rd(f); i,j=span(t,head); b=t[i:j]; assert b.count(Y)==1,(f,b.count(Y))
    b=b.replace(Y,'Res340;->yield(%sGame;)Ljava/util/Map;'%P); wr(f,t[:i]+b+t[j:]); print('ok yield',f)
# 2 民工
f='IndustryRules.smali'; t=rd(f); i,j=span(t,'.method static labor(I)'); b=t[i:j]
m=re.search(r'(    invoke-static \{v0, v2, v3\}, %sCampaignTrade;->labor\(ID\)D\n(?:\s*\n|\s*\.line \d+\n)*\s*move-result-wide v2\n)'%re.escape(P),b)
assert m; b=b[:m.end()]+'\n    invoke-static {v0, v2, v3}, %sRes340;->labor(ID)D\n\n    move-result-wide v2\n'%P+b[m.end():]
t=t[:i]+b+t[j:]
# 3 占领区工厂
H='.method static occupation(%sIndustryRules$Site;I)D'%P
i,j=span(t,H)
t=t[:i]+H+'''
    .registers 3
    invoke-static {p0, p1}, %sOcc340;->factory(%sIndustryRules$Site;I)D
    move-result-wide v0
    return-wide v0
.end method'''%(P,P)+t[j:]
wr(f,t); print('ok labor+occupation')
# 4 每回合
f='LandMarch.smali'; t=rd(f); H='.method static advance()V'; i=t.index(H); k=t.index('\n',t.index('.registers',i))+1
t=t[:k]+'    invoke-static {}, %sWorld340;->tick()V\n'%P+t[k:]; wr(f,t); print('ok tick')
# 5 外交页
f='Dept314.smali'; t=rd(f); H='.method static diplomacy(I)V'; i,j=span(t,H)
t=t[:i]+H+'''
    .registers 1
    invoke-static {p0}, %sVol340;->diplomacy(I)V
    return-void
.end method'''%P+t[j:]; wr(f,t); print('ok diplomacy')
# 6 大纲
f='FormationDockUi.smali'; t=rd(f)
H='.method static press(II)Z'; i=t.index(H); k=t.index('\n',t.index('.registers',i))+1
t=t[:k]+'''    invoke-static {p0, p1}, %sOutline340;->press(II)Z
    move-result v0
    if-eqz v0, :outline340
    return v0
    :outline340
'''%P+t[k:]
old='    invoke-static {p0}, %sMapRail;->drawPopup(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V\n'%P
i,j=span(t,'.method static drawAfterMenus('); b=t[i:j]; assert b.count(old)==1
b=b.replace(old,old+'    invoke-static {p0}, %sOutline340;->draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V\n'%P)
wr(f,t[:i]+b+t[j:]); print('ok outline hooks')
