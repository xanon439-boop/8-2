import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def one(t,a,b):
    assert t.count(a)==1,(a[:70],t.count(a)); return t.replace(a,b)
def meth(t,head):
    i=t.index(head); j=t.index('.end method',i); return i,j
def body(t,head,new):
    i,j=meth(t,head); return t[:i]+head+'\n'+new+t[j:]
# 1. 补给中心不会在战斗中被打掉（钢铁雄心4：占领后照常为占领方工作）
SET='invoke-virtual {v3, v0}, %sProvince;->setLevelOfSupply(I)V'%P
for f,heads in [('Game_Action.smali',['.method public destroyBuildingInBattle(I)V','.method public destroyBuildingInBattle2(I)V']),
                ('Game_Action_CR.smali',['.method public destroyBuildingInBattle(I)V']),
                ('Game_Action_ProChina.smali',['.method public destroyBuildingInBattle(I)V'])]:
    t=rd(f)
    for h in heads:
        i,j=meth(t,h); b=t[i:j]; b=one(b,SET,'nop'); t=t[:i]+b+t[j:]
    wr(f,t)
# 2. 补给中心供给量 ×2.5
f='SupplyNetwork.smali'; t=rd(f)
i,j=meth(t,'.method private static addCenter('); b=t[i:j]
b=one(b,'const-wide/32 v1, 0x30d40','const-wide/32 v1, 0x7a120'); t=t[:i]+b+t[j:]; wr(f,t)
# 3. 电脑不操作政党系统
f='PartyDrift.smali'; t=rd(f)
t=body(t,'.method static ai(%sGame;I%sPartyPolitics$State;)V'%(P,P),'    .registers 3\n    return-void\n'); wr(f,t)
f='Dip345.smali'; t=rd(f)
t=body(t,'.method private static aiParty(%sGame;I)Z'%P,'    .registers 3\n    const/4 v0, 0x0\n    return v0\n'); wr(f,t)
f='Politics356.smali'; t=rd(f)
t=body(t,'.method static alignPuppet(%sGame;III)V'%P,'    .registers 4\n    return-void\n'); wr(f,t)
f='PartyElections.smali'; t=rd(f)
h='.method static allowed(%sCivilization;)Z'%P
i,j=meth(t,h); b=t[i:j]
b=one(b,'    .registers 1\n','    .registers 2\n    invoke-static {p0}, %sParty360;->elections(%sCivilization;)Z\n    move-result v0\n    if-nez v0, :cond_ok360\n    const/4 v0, 0x0\n    return v0\n    :cond_ok360\n'%(P,P))
t=t[:i]+b+t[j:]; wr(f,t)
# 4. 改支持度的决议花费 ×2
f='PartyDecisions$Action.smali'; t=rd(f)
i,j=meth(t,'.method basePrice(%sCivilization;)I'%P); b=t[i:j]
b=one(b,'    mul-int/lit8 p1, p1, 0xa\n','    mul-int/lit8 p1, p1, 0xa\n    invoke-static {p0, p1}, %sParty360;->price(%sPartyDecisions$Action;I)I\n    move-result p1\n'%(P,P))
t=t[:i]+b+t[j:]; wr(f,t)
# 5. 不再定期选举（只能主动提前换届）
f='PartyElections.smali'; t=rd(f)
i,j=meth(t,'.method private static advanceCountry(%sGame;II)V'%P); b=t[i:j]
a='    invoke-static {v3}, %sPartyElections;->allowed(%sCivilization;)Z\n\n    move-result v10\n\n    const/4 v11, 0x2\n'%(P,P)
b=one(b,a,a.replace('%sPartyElections;->allowed('%P,'%sParty360;->scheduled('%P))
t=t[:i]+b+t[j:]; wr(f,t)
print('ok v360b')
