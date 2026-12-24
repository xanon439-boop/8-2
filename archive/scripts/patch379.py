import sys,re,glob
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
# 1) Army379.draw 挂在 Army378.draw 后
t=rd('AoCGame.smali')
a='    invoke-static {v6}, L%sArmy378;->draw(%s)V\n'%(P,SB)
t=one(t,a,a+'\n    invoke-static {v6}, L%sArmy379;->draw(%s)V\n'%(P,SB),'draw379')
wr('AoCGame.smali',t)
# 2) 集团军栏照 HOI4 以屏幕中线居中（左右避开小地图和资源栏后，尽量对准屏幕正中）
t=rd('FormationDockUi$Placement.smali')
a='    div-int/lit8 p8, p8, 0x2\n'
b='''    sget v2, Lage/of/civilizations2/jakowski/lukasz/CFG;->GAME_WIDTH:I

    sub-int/2addr v2, v1

    div-int/lit8 v2, v2, 0x2

    sub-int/2addr v2, p1

    invoke-static {v2, p8}, Ljava/lang/Math;->min(II)I

    move-result p8

    invoke-static {v0, p8}, Ljava/lang/Math;->max(II)I

    move-result p8
'''
t=one(t,a,b,'center')
wr('FormationDockUi$Placement.smali',t)
# 3) 原地图底栏让位给常驻集团军栏（仍调用 ArmyDesk.dock() 保留它的刷新）
t=rd('FormationDockUi.smali')
i=t.index('.method private static placement0()'); j=t.index('.end method',i)
body=t[i:j]
a="""    invoke-static {}, L%sArmyDesk;->dock()Z

    move-result v0

    if-nez v0, :cond_12
"""%P
b="""    invoke-static {}, L%sArmyDesk;->dock()Z

    move-result v0

    if-eqz v0, :n379

    invoke-static {}, L%sArmy379;->hideDock()Z

    move-result v0

    if-eqz v0, :cond_12

    :n379
"""%(P,P)
assert body.count(a)==1
body=body.replace(a,b)
t=t[:i]+body+t[j:]
wr('FormationDockUi.smali',t)
# 4) 打开集团军操作台后，操作台自己的卡片行让位给常驻集团军栏
t=rd('ArmyDesk.smali')
i=t.index('.method static draw(Lcom'); j=t.index('.end method',i)
body=t[i:j]
a="""    invoke-static {}, L%sArmyDesk;->drawing()Z

    move-result v1

    if-nez v1, :cond_295
"""%P
assert body.count(a)==1
body=body.replace(a,a+"""
    invoke-static {}, L%sArmy379;->hideDeskCards()Z

    move-result v1

    if-nez v1, :cond_295
"""%P)
t=t[:i]+body+t[j:]
wr('ArmyDesk.smali',t)
chars=set()
for f in glob.glob('/home/claude/w/v379/java/age/of/civilizations2/jakowski/lukasz/*.java'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF or c in '›‹·“”': chars.add(c)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(c for c in chars-old if c!='�'))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok v379, font +%d %s'%(len(extra),extra))
