import sys,re
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
L='L'+P
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
def meth(t,head):
    i=t.index(head); j=t.index('.end method',i); return i,j
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
M=L+'Map382;'
# 字段改包内可见（国界柔光要读边界线段）
t=rd('Province.smali')
t=one(t,'.field private iProvinceBordersLandByLandSize:I','.field iProvinceBordersLandByLandSize:I')
t=one(t,'.field private lProvinceBordersLandByLand:Ljava/util/List;','.field lProvinceBordersLandByLand:Ljava/util/List;')
# 3) 直立兵牌
a='    invoke-static {p0, p1, p2}, %sDivisionMap;->draw(%sProvince;%sF)Z\n'%(L,L,SB)
i,j=meth(t,'.method public final drawArmy(%sF)V'%SB)
body=t[i:j]; assert body.count(a)==1
body=body.replace(a,'    invoke-static {p0, p1, p2}, %s->army(%sProvince;%sF)Z\n'%(M,L,SB))
t=t[:i]+body+t[j:]
wr('Province.smali',t)
t=rd('Province_Border.smali')
t=one(t,'.field private final iProvinceBorderLineSize:I','.field final iProvinceBorderLineSize:I')
t=one(t,'.field private final provinceBorderLine:Ljava/util/List;','.field final provinceBorderLine:Ljava/util/List;')
wr('Province_Border.smali',t)
# 1+4) 画边界前：纸纹、国界柔光、省界淡出
t=rd('Game_Render_Province.smali')
for h in ['.method protected static drawProvincesBorder(%s)V'%SB,'.method protected static drawProvincesBorder_Only_CivilizationBorder_InGame(%s)V'%SB]:
    i,j=meth(t,h); body=t[i:j]
    body=body.replace('    .registers 5\n','    .registers 5\n\n    invoke-static {p0}, %s->borders(%s)V\n'%(M,SB),1)
    t=t[:i]+body+t[j:]
wr('Game_Render_Province.smali',t)
# 2) 远景雾：地图叠加层之前（屏幕坐标）
t=rd('Menu_InGame.smali')
a='    invoke-static/range {p1 .. p1}, %sTilt381;->on(%s)V\n'%(L,SB)
t=one(t,a,'    invoke-static/range {p1 .. p1}, %s->haze(%s)V\n\n'%(M,SB)+a,'haze')
wr('Menu_InGame.smali',t)
# 6) 国名：放大 1.2 倍、深色半透明
t=rd('Civilization_Region.smali')
for h in ['.method protected final drawCivilizationName(%sIIFFII)V'%SB,'.method protected final drawCivilizationName_SecondSideOfMap(%sIIFFII)V'%SB]:
    i,j=meth(t,h); body=t[i:j]
    a='    invoke-virtual {p3, p4}, Lcom/badlogic/gdx/graphics/g2d/BitmapFont$BitmapFontData;->setScale(F)V\n'
    assert body.count(a)==1,h
    body=body.replace(a,'    invoke-static {p4}, %s->nameScale(F)F\n\n    move-result p4\n\n'%M+a)
    a='    invoke-direct {v4, p5, p5, p5, p4}, Lcom/badlogic/gdx/graphics/Color;-><init>(FFFF)V\n'
    assert body.count(a)==1,h
    body=body.replace(a,a+'\n    invoke-static {v4}, %s->tintName(Lcom/badlogic/gdx/graphics/Color;)V\n'%M)
    t=t[:i]+body+t[j:]
wr('Civilization_Region.smali',t)
print('ok v382')
