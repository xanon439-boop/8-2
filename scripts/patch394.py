import sys,re
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
L='L'+P
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
M=L+'Map394;'
t=rd('Game_Render_Province.smali')
a='    invoke-static {p0, v0}, %sMap382;->borders(%sZ)V\n'%(L,SB)
assert t.count(a)==2
t=t.replace(a,'    invoke-static {p0}, %s->sea(%s)V\n\n'%(M,SB)+a)
wr('Game_Render_Province.smali',t)
t=rd('Menu_InGame.smali')
a='    invoke-static/range {p1 .. p1}, %sMap382;->haze(%s)V\n'%(L,SB)
t=one(t,a,'    invoke-static/range {p1 .. p1}, %s->clouds(%s)V\n\n'%(M,SB)+a,'clouds')
a='    invoke-static/range {p1 .. p1}, %sTerrainMesh384;->menuOverlay(%s)V\n'%(L,SB)
t=one(t,a,a+'\n    invoke-static/range {p1 .. p1}, %s->capitals(%s)V\n'%(M,SB),'caps')
wr('Menu_InGame.smali',t)
print('ok v394')
