import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=D+'Hoi4Hud.smali'; t=open(f).read()
head='.method static drawTensionInTop(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIII)V'
i=t.index(head); j=t.index('.end method',i)
t=t[:i]+head+'\n    .registers 5\n    invoke-static/range {p0 .. p4}, %sTension358;->draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIII)V\n    return-void\n'%P+t[j:]
open(f,'w').write(t); print('ok tension')
