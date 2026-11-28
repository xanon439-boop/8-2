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
U=L+'Ui394;'
C='Lcom/badlogic/gdx/graphics/Color;'
# 3) 计划线
t=rd('BattlePlans.smali')
t=one(t,'.method static segment(%sIIIII%s)V'%(SB,C),'.method static segment0(%sIIIII%s)V'%(SB,C),'seg')
t+='\n.method static segment(%sIIIII%s)V\n    .registers 7\n\n    invoke-static/range {p0 .. p6}, %s->segment(%sIIIII%s)V\n\n    return-void\n.end method\n'%(SB,C,U,SB,C)
wr('BattlePlans.smali',t)
# 6) 兵牌外框
t=rd('UprightCounters.smali')
t=one(t,'.field private static final screenBoxes:Ljava/util/BitSet;','.field static final screenBoxes:Ljava/util/BitSet;')
wr('UprightCounters.smali',t)
t=rd('Menu_InGame.smali')
a='    invoke-static/range {p1 .. p1}, %s->capitals(%s)V\n'%(M,SB)
t=one(t,a,a+'\n    invoke-static/range {p1 .. p1}, %s->counters(%s)V\n'%(U,SB),'ctr')
wr('Menu_InGame.smali',t)
# 5) 界面皮肤
t=rd('ArmyDesk.smali')
i=t.index('.method static box(%sIIII%sLjava/lang/String;)V'%(SB,C)); j=t.index('.end method',i)
body=t[i:j]; assert body.count('    return-void\n')==1
body=body.replace('    return-void\n','    invoke-static {p0, p1, p2, p3, p4}, %s->bevel(%sIIII)V\n\n    return-void\n'%(U,SB))
t=t[:i]+body+t[j:]
wr('ArmyDesk.smali',t)
# 7) 通知栏
t=rd('FieldTouch.smali')
i=t.index('.method static note(Ljava/lang/String;)V'); j=t.index('.end method',i)
body=t[i:j].replace('    .registers 1\n','    .registers 1\n\n    invoke-static {p0}, %s->push(Ljava/lang/String;)V\n'%U,1)
t=t[:i]+body+t[j:]
wr('FieldTouch.smali',t)
t=rd('Touch.smali')
for m in ['down','move','up']:
    t=one(t,'invoke-static {p1, p2, p3}, %sArmy382;->%s(III)Z'%(L,m),'invoke-static {p1, p2, p3}, %s->%s(III)Z'%(U,m),m)
wr('Touch.smali',t)
t=rd('AoCGame.smali')
a='    invoke-static {v6}, %sArmy382;->draw(%s)V\n'%(L,SB)
t=one(t,a,a+'\n    invoke-static {}, %s->skin()V\n\n    invoke-static {v6}, %s->drawFeed(%s)V\n\n    invoke-static {v6}, %s->mainMenu(%s)V\n'%(U,U,SB,U,SB),'feed')
wr('AoCGame.smali',t)
print('ok v394b')
