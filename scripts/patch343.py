import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def slots(head):
    sig=head[head.index('(')+1:head.index(')')]; n=0; i=0
    while i<len(sig):
        c=sig[i]
        if c=='L':
            i=sig.index(';',i)+1; n+=1
        elif c=='[':
            while sig[i]=='[': i+=1
            if sig[i]=='L': i=sig.index(';',i)+1
            else: i+=1
            n+=1
        else:
            n+=2 if c in 'JD' else 1; i+=1
    return n + (0 if ' static ' in head else 1)
def prologue(f, head, code):
    t=rd(f); assert t.count(head)==1,(f,head); i=t.index(head); r=t.index('.registers',i); e=t.index('\n',r)
    regs=int(t[r:e].split()[1]); need=slots(head)
    if regs<=need:  # 没有空闲的局部寄存器：加一个（参数用 p 记号，整体后移不受影响）
        t=t[:r]+'.registers %d'%(regs+1)+t[e:]; e=t.index('\n',r)
    k=e+1
    t=t[:k]+code+t[k:]; wr(f,t); print('ok prologue',f,head[:60])
# 1 字段
t=rd('DivisionModel$Division.smali'); k=t.index('# instance fields\n')+len('# instance fields\n')
t=t[:k]+'.field volunteerSelf343:Z\n\n'+t[k:]; wr('DivisionModel$Division.smali',t); print('ok field')
# 2 FieldTouch 里的“本国”改为指挥模式下的受援国
f='FieldTouch.smali'; t=rd(f); old='%sFrontRoster;->country()I'%P; n=t.count(old); assert n==13,n
t=t.replace(old,'%sVol343;->fieldCiv()I'%P); wr(f,t); print('ok fieldCiv x',n)
# 3 选择集合换成带过滤的集合
for f,field,cls in [('FieldTouch.smali','units','Vol343$Units'),('FieldTouch.smali','fleets','Vol343$Fleets'),('ArmyDesk.smali','picks','Vol343$Units')]:
    t=rd(f); i=t.index('.method static constructor <clinit>()V'); j=t.index('.end method',i); b=t[i:j]
    pat=re.compile(r'new-instance (v\d+), Ljava/util/LinkedHashSet;\n((?:\s*\n|\s*\.line \d+\n)*)(\s*)invoke-direct \{\1\}, Ljava/util/LinkedHashSet;-><init>\(\)V\n((?:\s*\n|\s*\.line \d+\n)*\s*)sput-object \1, %s%s;->%s:Ljava/util/Set;'%(re.escape(P),f[:-6],field))
    m=pat.search(b); assert m,(f,field)
    rep=m.group(0).replace('Ljava/util/LinkedHashSet;','L%s%s;'%(P,cls))
    b=b[:m.start()]+rep+b[m.end():]; t=t[:i]+b+t[j:]; wr(f,t); print('ok set',f,field)
# 4 指挥模式下的点省菜单
prologue('FieldTouch.smali','.method static command()V','''    invoke-static {}, %sVol343;->command()Z
    move-result v0
    if-eqz v0, :vol343_go
    return-void
    :vol343_go
'''%P)
# 5 指挥模式下不能建军团、画战线
prologue('FieldTouch.smali','.method static createSelectedArmy(I)V','''    invoke-static {}, %sVol343;->active()Z
    move-result v0
    if-eqz v0, :vol343_go
    return-void
    :vol343_go
'''%P)
prologue('LineDrag.smali','.method static down(II)V','''    invoke-static {}, %sVol343;->active()Z
    move-result v0
    if-eqz v0, :vol343_go
    return-void
    :vol343_go
'''%P)
# 6 受援国电脑调兵时看不到由派遣国指挥的志愿师
f='BattlePlans.smali'; t=rd(f); H='.method static ai(I)V'; assert t.count(H)==1
t=t.replace(H,'.method static ai0(I)V')
t+='''
.method static ai(I)V
    .registers 1
    invoke-static {p0}, %sVol343;->ai(I)V
    return-void
.end method
'''%P; wr(f,t); print('ok ai wrap')
# 7 战争迷雾：本国志愿军所在及相邻省份可见
f='FrontlineRules.smali'; t=rd(f); H='.method static visible(I)Z'; assert t.count(H)==1
t=t.replace(H,'.method static visible0(I)Z')
t+='''
.method static visible(I)Z
    .registers 2
    invoke-static {p0}, %sFrontlineRules;->visible0(I)Z
    move-result v0
    if-nez v0, :yes
    invoke-static {p0}, %sVol343;->sees(I)Z
    move-result v0
    :yes
    return v0
.end method
'''%(P,P); wr(f,t); print('ok visible wrap')
# 8 v343b：指挥模式下屏蔽会动到受援国其他东西的入口
GUARD_Z='''    invoke-static {}, %sVol343;->active()Z
    move-result v0
    if-eqz v0, :vol343_go
    const/4 v0, 0x0
    return v0
    :vol343_go
'''%P
GUARD_V='''    invoke-static {}, %sVol343;->active()Z
    move-result v0
    if-eqz v0, :vol343_go
    return-void
    :vol343_go
'''%P
prologue('Touch304.smali','.method static tapOrder()Z',GUARD_Z)            # 点地图上的命令箭头（会取消受援国的命令）
prologue('LandPlanTouch273.smali','.method static tapSpecialPlan(II)Z',GUARD_Z)  # 登陆 / 特殊计划
prologue('FieldTouch.smali','.method static frontTap(II)Z',GUARD_Z)           # 点受援国的战线
prologue('FieldTouch.smali','.method static roster()V',GUARD_V)              # 名单菜单（含解散）
prologue('ArmyAllocation.smali','.method static mapTap(II)Z',GUARD_Z)
prologue('ArmyAllocation.smali','.method static toggle()V',GUARD_V)
for h in ['.method static synthetic lambda$0(%sDivisionStackPopup$Session;)V'%P,'.method static synthetic lambda$2(%sDivisionStackPopup$Session;)V'%P,
          '.method static synthetic lambda$1(%sDivisionDisband275$Request;Ljava/util/Set;)V'%P]:
    prologue('DivisionDisband275.smali',h,GUARD_V)                          # 兵力堆弹窗里的“解散”
# 兵力堆弹窗按指挥模式的国家列出
f='DivisionStackPopup$Session.smali'; t=rd(f); old='%sFrontRoster;->country()I'%P; n=t.count(old); assert n==2,n
t=t.replace(old,'%sVol343;->fieldCiv()I'%P); wr(f,t); print('ok popup civ')
# 模式中点军团栏不生效（军团栏是本国的）
f='FormationDockUi.smali'; t=rd(f); old='    if-eqz v0, :outline340\n    return v0\n    :outline340\n'; assert t.count(old)==1
t=t.replace(old,old+'    invoke-static {}, %sVol343;->active()Z\n    move-result v0\n    if-eqz v0, :vol343_dock\n    const/4 v0, 0x0\n    return v0\n    :vol343_dock\n'%P); wr(f,t); print('ok dock guard')
# 电脑登陆计划也看不到由派遣国指挥的志愿师
f='ArmyAutomation.smali'; t=rd(f); H='.method private static landingTurn(II)V'; assert t.count(H)==1
t=t.replace(H,'.method static landingTurn0(II)V')
t=t.replace('%sArmyAutomation;->landingTurn(II)V'%P,'%sArmyAutomation;->landingTurnW(II)V'%P)
t+='''
.method static landingTurnW(II)V
    .registers 2
    invoke-static {p0, p1}, %sVol343;->landing(II)V
    return-void
.end method
'''%P; wr(f,t); print('ok landing wrap')
