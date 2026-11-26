import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def span(t,head):
    i=t.index(head); j=t.index('.end method',i)+len('.end method'); return i,j
# 1 租借法案按钢铁雄心4放宽：任何没有交战的国家
f='Equipment.smali'; t=rd(f); H='.method static canLendLease(II)Z'; assert t.count(H)==1
t=t.replace(H,'.method static canLendLease0(II)Z')
t+='''
.method static canLendLease(II)Z
    .registers 2
    invoke-static {p0, p1}, %sDip345;->lend(II)Z
    move-result p0
    return p0
.end method
'''%P; wr(f,t); print('ok lend-lease')
# 2 政党不再给任何加成：执政路线的国家精神、科研 / 建造 / 训练修正清零（已有的执政精神在下次结算时移除）
f='PartyGovernment$Platform.smali'; t=rd(f); i,j=span(t,'.method constructor <init>('); b=t[i:j]
k=b.rindex('    return-void')
b=b[:k]+'''    const-wide/16 v0, 0x0
    iput-wide v0, p0, %sPartyGovernment$Platform;->research:D
    iput-wide v0, p0, %sPartyGovernment$Platform;->factorySpeed:D
    iput-wide v0, p0, %sPartyGovernment$Platform;->training:D
    const-string v0, ""
    iput-object v0, p0, %sPartyGovernment$Platform;->spirit:Ljava/lang/String;
'''%(P,P,P,P)+b[k:]
t=t[:i]+b+t[j:]; wr(f,t); print('ok platform zero')
# 3 执政党支持率带来的稳定度加成去掉
f='PartyGovernment.smali'; t=rd(f); H='.method private static stabilityBonus(%sPartyPolitics$State;)F'%P; i,j=span(t,H)
t=t[:i]+H+'''
    .registers 1
    const/4 p0, 0x0
    return p0
.end method'''+t[j:]; wr(f,t); print('ok stability bonus 0')
