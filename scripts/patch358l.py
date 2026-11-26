import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=D+'AoCGame.smali'; t=open(f).read()
def one(t,a,b):
    assert t.count(a)==1,(a[:60],t.count(a)); return t.replace(a,b)
a='    sput v1, %sCFG;->GAME_WIDTH:I\n'%P
t=one(t,a,a+'\n    invoke-static {}, %sMargin358;->init()V\n'%P)
t=one(t,'invoke-static {v0, p1, p2}, %sMenuSurface;->resize('%P,'invoke-static {v0, p1, p2}, %sMargin358;->resize('%P)
a='    const/16 v6, 0x4100\n\n    invoke-interface {v4, v6}, Lcom/badlogic/gdx/graphics/GL20;->glClear(I)V\n'
t=one(t,a,a+'\n    invoke-static {}, %sMargin358;->clear()V\n'%P)
open(f,'w').write(t); print('ok margin')
