import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def one(t,old,new,tag):
    assert t.count(old)==1,(tag,t.count(old)); print('ok',tag); return t.replace(old,new)
f='FleetBadges.smali'; t=rd(f)
t=one(t,'.method private static inside(IIII)Z','.method static inside(IIII)Z','inside')
t=one(t,'.method private static primaryFlag(JLjava/util/Set;)I','.method static primaryFlag(JLjava/util/Set;)I','primary')
t=one(t,'.method private static icon(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIII)V','.method static icon(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIII)V','icon')
t=one(t,'.field private static final VOYAGE_STATUS:','.field static final VOYAGE_STATUS:','vs')
H='.method static normal(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;FLjava/util/Map;)V'
i=t.index(H); j=t.index('.end method',i)+len('.end method')
t=t[:i]+H+'''
    .registers 3
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "(",
            "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;",
            "F",
            "Ljava/util/Map<",
            "Ljava/lang/Integer;",
            "[I>;)V"
        }
    .end annotation
    invoke-static {p0, p1, p2}, %sNavy332;->normal(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;FLjava/util/Map;)V
    return-void
.end method'''%P+t[j:]
wr(f,t); print('ok normal')
