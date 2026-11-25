import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def span(t,head):
    i=t.index(head); j=t.index('.end method',i)+len('.end method'); return i,j
# 1 部门栏
f='CommandHud326.smali'; t=rd(f)
a=t.index('    const-string v6, "\\u519b\\u961f"')
b=t.index('CommandHud326;->ACTIONS:[I',a); b=t.index('\n',b)+1
t=t[:a]+'''    invoke-static {}, %sOps330;->labels()[Ljava/lang/String;
    move-result-object v0
    sput-object v0, %sCommandHud326;->LABELS:[Ljava/lang/String;
    invoke-static {}, %sOps330;->actions()[I
    move-result-object v0
    sput-object v0, %sCommandHud326;->ACTIONS:[I
'''%(P,P,P,P)+t[b:]
# drop now-unused array data
a=t.index('    :array_98'); b=t.index('.end array-data',a)+len('.end array-data')
t=t[:a]+t[b:]
i,j=span(t,'.method private static icon(Ljava/lang/String;)I')
t=t[:i]+'''.method private static icon(Ljava/lang/String;)I
    .registers 1
    invoke-static {p0}, %sOps330;->icon(Ljava/lang/String;)I
    move-result p0
    return p0
.end method'''%P+t[j:]
wr(f,t); print('ok hud')
# 2 舰队名
f='SeaAreas.smali'; t=rd(f)
i,j=span(t,'.method static name(%sNavalRules$Fleet;)Ljava/lang/String;'%P)
t=t[:i]+'''.method static name(%sNavalRules$Fleet;)Ljava/lang/String;
    .registers 1
    invoke-static {p0}, %sOps330;->fleetName(%sNavalRules$Fleet;)Ljava/lang/String;
    move-result-object p0
    return-object p0
.end method'''%(P,P,P)+t[j:]
wr(f,t); print('ok name')
