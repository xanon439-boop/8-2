import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def span(t,head):
    i=t.index(head); j=t.index('.end method',i)+len('.end method'); return i,j
# 1 字段：志愿军在途
t=rd('DivisionModel$Division.smali'); k=t.index('# instance fields\n')+len('# instance fields\n')
t=t[:k]+'.field volunteerTransit343:I\n\n'+t[k:]; wr('DivisionModel$Division.smali',t); print('ok field transit')
# 2 FrontStatus.move 改为包内可见（进入志愿军指挥时清掉）
f='FrontStatus.smali'; t=rd(f); old='.field private static move:%sFrontStatus$MoveReturn;'%P; assert t.count(old)==1
t=t.replace(old,'.field static move:%sFrontStatus$MoveReturn;'%P); wr(f,t); print('ok FrontStatus.move')
# 3 电脑改编看不到志愿师
f='Ai318.smali'; t=rd(f); H='.method static refit(I)I'; assert t.count(H)==1
t=t.replace(H,'.method static refit0(I)I')
t+='''
.method static refit(I)I
    .registers 1
    invoke-static {p0}, %sVol343;->refit(I)I
    move-result p0
    return p0
.end method
'''%P; wr(f,t); print('ok refit wrap')
# 4 招兵判断 / 电脑囤装备：已部署人数不含外国志愿军
DEP='%sDivisionModel;->deployed(%sDivisionModel$State;)J'%(P,P)
OWN='%sVol343;->deployedOwn(%sDivisionModel$State;)J'%(P,P)
for f,head in [('RecruitLedger.smali','.method static recruit('),('DivisionUi$Panel.smali','.method recruitProblem('),
               ('DivisionUi$Panel$6$1.smali','.method public set(D)V'),('DivisionAi.smali','.method static desiredStock(I)D')]:
    t=rd(f); i,j=span(t,head); b=t[i:j]; n=b.count(DEP); assert n>=1,(f,n)
    t=t[:i]+b.replace(DEP,OWN)+t[j:]; wr(f,t); print('ok deployedOwn',f,n)
# 5 ArmyStrategy.adjust：算了不用的 attackPower 去掉
f='ArmyStrategy.smali'; t=rd(f); i,j=span(t,'.method static adjust(IIII)I'); b=t[i:j]
m=re.search(r'    invoke-static \{v3, v0, v1, v2\}, %sDivisionAi;->attackPower\(IIII\)D\n((?:\s*\n|\s*\.line \d+\n)*)\s*move-result-wide v13\n'%re.escape(P),b)
assert m; b=b[:m.start()]+'    const-wide/16 v13, 0x0\n'+b[m.end():]; t=t[:i]+b+t[j:]; wr(f,t); print('ok attackPower removed')
# 6 删除没有任何调用者的旧函数（已核对：无调用、无反射字符串）
DEAD=[('CampaignTrade.smali','settledFuel('),('ConstructionRules.smali','turns('),('CountryControl.smali','ai('),
      ('DiplomacyManager.smali','runRelationsOutDated('),('LandMarch.smali','advance('),('MaritimePlans.smali','advance('),
      ('NavalIndustry.smali','settleAi('),('NavalIndustry.smali','settleFleet('),('NavalRules.smali','advanceTurn('),
      ('PBManager.smali','runtimeSlot('),('VicotryManager.smali','turnsLimit_TurnsLeft('),('WarDiplomacyRules.smali','aiClaimChance(')]
for f,name in DEAD:
    t=rd(f); hs=[m.start() for m in re.finditer(r'^\.method [^\n]* '+re.escape(name),t,re.M)]; assert len(hs)==1,(f,name,len(hs))
    i=hs[0]; j=t.index('.end method',i)+len('.end method\n'); t=t[:i]+t[j:]; wr(f,t); print('ok removed',f,name)
