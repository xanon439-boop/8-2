import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def prologue(f, head, code):
    t=rd(f); assert t.count(head)==1,(f,head); i=t.index(head); k=t.index('\n',t.index('.registers',i))+1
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
