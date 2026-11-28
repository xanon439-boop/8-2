import sys,re
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
L='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
t=rd('Game_Render_Province.smali')
a='    invoke-static {p0, v0}, %sMap382;->borders(%sZ)V\n'%(L,SB)
assert t.count(a)==2
t=t.replace(a,'    invoke-static {p0}, %sRivers395;->draw(%s)V\n\n'%(L,SB)+a)
wr('Game_Render_Province.smali',t)
a='    invoke-static {p0, v0}, %sMap382;->paintCountries(%s%sGame_Render_Province$DrawProvinces;)V\n'%(L,SB,L)
assert t.count(a)==1
t=t.replace(a,'    invoke-static {p0}, %sRivers395;->under(%s)V\n\n'%(L,SB)+a)
wr('Game_Render_Province.smali',t)
t=rd('Game_Render.smali')
a='    invoke-static {p0}, %sMap394;->capitals(%s)V\n'%(L,SB)
assert t.count(a)==1
t=t.replace(a,'    invoke-static {p0}, %sLight397;->draw(%s)V\n\n'%(L,SB)+a)
wr('Game_Render.smali',t)
t=rd('Menu_InGame.smali')
a='    invoke-static/range {p1 .. p1}, %sMap382;->haze(%s)V\n'%(L,SB)
assert t.count(a)==1
t=t.replace(a,'    invoke-static/range {p1 .. p1}, %sLight397;->vignette(%s)V\n\n'%(L,SB)+a)
wr('Menu_InGame.smali',t)
print('ok v397')
