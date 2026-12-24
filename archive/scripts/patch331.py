import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
F=P+'FormationDockUi'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def one(t,old,new,tag):
    assert t.count(old)==1,(tag,t.count(old)); print('ok',tag); return t.replace(old,new)
# 1 将领槽固定
f='FormationDockUi.smali'; t=rd(f)
H='.method private static placement()%s$Placement;'%F
t=one(t,H,'''.method private static placement()%s$Placement;
    .registers 3
    sget-boolean v0, %s;->planChecked:Z
    if-eqz v0, :go331
    sget-object v0, %s;->planned:%s$Placement;
    return-object v0
    :go331
    sget-object v0, %sCFG;->menuManager:%sMenuManager;
    invoke-static {v0}, %s;->modalOnScreen(%sMenuManager;)Z
    move-result v0
    invoke-static {v0}, %sUi331;->clean(Z)Z
    move-result v0
    if-eqz v0, :dirty331
    invoke-static {}, %s;->placement0()%s$Placement;
    move-result-object v0
    invoke-static {v0}, %sUi331;->remember(Ljava/lang/Object;)V
    return-object v0
    :dirty331
    invoke-static {}, %sUi331;->cached()Ljava/lang/Object;
    move-result-object v0
    if-eqz v0, :fresh331
    check-cast v0, %s$Placement;
    const/4 v1, 0x1
    sput-boolean v1, %s;->planChecked:Z
    sput-object v0, %s;->planned:%s$Placement;
    return-object v0
    :fresh331
    invoke-static {}, %s;->placement0()%s$Placement;
    move-result-object v0
    return-object v0
.end method

.method private static placement0()%s$Placement;'''%(F,F,F,F,P,P,F,P,P,F,F,P,P,F,F,F,F,F,F,F),'placement')
# covered check after reading fields in drawAfterMenus
i=t.index('.method static drawAfterMenus('); j=t.index('.end method',i); body=t[i:j]
old='    iget v9, v0, %s$Placement;->total:I\n'%F
body=one(body,old,old+'''
    invoke-static/range {v3 .. v8}, %sUi331;->covered(IIIIII)Z
    move-result v1
    if-eqz v1, :show331
    invoke-static {}, %s;->hide()Z
    return-void
    :show331
'''%(P,F),'covered')
t=t[:i]+body+t[j:]
wr(f,t)

# 2 舰队条
f='FleetBadges.smali'; t=rd(f)
i=t.index('.method private static width(I)I'); j=t.index('.end method',i)
t=t[:i]+'''.method private static width(I)I
    .registers 2
    invoke-static {p0}, %sUi331;->panelW(I)I
    move-result v0
    add-int/2addr v0, p0
    add-int/lit8 v0, v0, 0x2
    invoke-static {p0}, %sFleetBadges;->statusSize(I)I
    move-result p0
    add-int/2addr v0, p0
    return v0
'''%(P,P)+t[j:]
i=t.index('.method private static draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIILjava/util/Set;IIDDIZ)V'); j=t.index('.end method',i); b=t[i:j]
b=one(b,'    const/16 v3, 0x9\n','    invoke-static/range {p3 .. p3}, %sUi331;->panelW(I)I\n    move-result v3\n'%P,'panel')
b=one(b,'    const/4 v14, 0x3\n','    invoke-static/range {p3 .. p3}, %sUi331;->barW(I)I\n    move-result v14\n'%P,'barw')
b=one(b,'    add-int/lit8 v12, v6, 0x6\n','    add-int/lit8 v12, v6, 0x3\n    add-int/2addr v12, v14\n','bar2')
b=one(b,'    add-int/lit8 v1, v6, 0xb\n','    invoke-static/range {p3 .. p3}, %sUi331;->panelW(I)I\n    move-result v1\n    add-int/2addr v1, v6\n    add-int/lit8 v1, v1, 0x2\n'%P,'status')
t=t[:i]+b+t[j:]
# 颜色：绿 0.36,0.78,0.39 → 0.25,0.95,0.35；黄 0.95,0.74,0.26 → 1.0,0.86,0.12
i=t.index('.method static constructor <clinit>()V'); j=t.index('.end method',i); b=t[i:j]
g=re.search(r'const v1, 0x3f47ae14[^\n]*\n(\s*\n|\s*\.line \d+\n)*\s*const v2, 0x3ec7ae14[^\n]*\n(\s*\n|\s*\.line \d+\n)*\s*const v3, 0x3eb851ec[^\n]*\n',b)
assert g; b=b[:g.start()]+'const v1, 0x3f733333    # 0.95f\n    const v2, 0x3eb33333    # 0.35f\n    const v3, 0x3e800000    # 0.25f\n'+b[g.end():]; print('ok green')
y=re.search(r'const v1, 0x3f3d70a4[^\n]*\n(\s*\n|\s*\.line \d+\n)*\s*const v2, 0x3e851eb8[^\n]*\n(\s*\n|\s*\.line \d+\n)*\s*const v3, 0x3f733333[^\n]*\n',b)
assert y; b=b[:y.start()]+'const v1, 0x3f5c28f6    # 0.86f\n    const v2, 0x3df5c28f    # 0.12f\n    const v3, 0x3f800000    # 1.0f\n'+b[y.end():]; print('ok yellow')
t=t[:i]+b+t[j:]
wr(f,t)
