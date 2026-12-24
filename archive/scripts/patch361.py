import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def one(t,a,b):
    assert t.count(a)==1,(a[:70],t.count(a)); return t.replace(a,b)
def meth(t,head):
    i=t.index(head); j=t.index('.end method',i); return i,j
# 存档字段
f='Save_Provinces_GameData.smali'; t=rd(f); t=t.replace('# instance fields\n','# instance fields\n.field rail361:[I\n\n',1); wr(f,t)
# 新开局读铁路
f='HubSupply.smali'; t=rd(f)
i,j=meth(t,'.method static restore(%sScenario_GameData;)V'%P); b=t[i:j]
b=one(b,'    invoke-static {p0}, %sResourceDeposits;->restoreScenario(%sScenario_GameData;)V\n'%(P,P),
      '    invoke-static {p0}, %sResourceDeposits;->restoreScenario(%sScenario_GameData;)V\n\n    invoke-static {p0}, %sRail361;->scenario(%sScenario_GameData;)V\n'%(P,P,P,P))
t=t[:i]+b+t[j:]
# 补给中心说明
i,j=meth(t,'.method static detail(Ljava/lang/StringBuilder;I)V'); b=t[i:j]
n=b.count('    return-void\n'); assert n>=1
b=b.replace('    return-void\n','    invoke-static {p0, p1}, %sRail361;->detail(Ljava/lang/StringBuilder;I)V\n\n    return-void\n'%P)
t=t[:i]+b+t[j:]; wr(f,t)
# 补给中心产量 × 铁路系数
f='SupplyNetwork.smali'; t=rd(f)
i,j=meth(t,'.method private static addCenter('); b=t[i:j]
b=one(b,'    mul-long/2addr p2, v1\n','    mul-long/2addr p2, v1\n\n    invoke-static {p2, p3, p1, p4}, %sRail361;->scale(JI%sCivilization;)J\n\n    move-result-wide p2\n'%(P,P))
t=t[:i]+b+t[j:]; wr(f,t)
# 地图上画铁路
f='FieldTouch.smali'; t=rd(f)
a='    invoke-static/range {p0 .. p0}, %sDanger354;->draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V\n'%P
t=one(t,a,'    invoke-static/range {p0 .. p0}, %sRail361;->draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V\n'%P+a); wr(f,t)
print('ok rail')
# 选举：所有国家（含电脑）都按 game/Governments.json 的 ALLOW_ELECTIONS 判断是否民选
f='Party360.smali'; t=rd(f)
h='.method static scheduled(%sCivilization;)Z'%P
i,j=meth(t,h)
t=t[:i]+h+'\n    .registers 2\n    invoke-static {p0}, %sPartyElections;->allowed(%sCivilization;)Z\n    move-result v0\n    return v0\n'%(P,P)+t[j:]
h='.method static elections(%sCivilization;)Z'%P
i,j=meth(t,h)
t=t[:i]+h+'\n    .registers 2\n    if-eqz p0, :cond_no\n    const/4 v0, 0x1\n    return v0\n    :cond_no\n    const/4 v0, 0x0\n    return v0\n'+t[j:]
wr(f,t); print('ok elections')
# 省份补给说明加铁路经过情况
f='CampaignOps.smali'; t=rd(f)
SIG='(Ljava/lang/String;I)Ljava/lang/String;'
t=one(t,'.method static supplyDetail'+SIG,'.method static supplyDetail0'+SIG)
t=t.replace('# direct methods\n','''# direct methods
.method static supplyDetail%s
    .registers 3
    invoke-static {p0, p1}, %sCampaignOps;->supplyDetail0%s
    move-result-object v0
    invoke-static {v0, p1}, %sRail361;->provinceDetail%s
    move-result-object v0
    return-object v0
.end method

'''%(SIG,P,SIG,P,SIG),1)
wr(f,t); print('ok rail detail')
