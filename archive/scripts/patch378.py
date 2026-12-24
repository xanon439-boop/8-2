import sys,re,glob,json
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
# 1) 开局自动编成：每帧画集团军栏前检查一次
t=rd('AoCGame.smali')
a='    invoke-static {v6}, L%sCommand376;->draw(%s)V\n'%(P,SB)
t=one(t,a,'    invoke-static {}, L%sCommand377;->tick()V\n\n'%P+a,'tick')
wr('AoCGame.smali',t)
# 2) 点有兵的省份和没兵的省份一样：不再弹师团面板（兵牌点击负责部队）
t=rd('DivisionTouch.smali')
a='''    invoke-static {v3, v1}, L%sDivisionModel;->emptyAt(L%sDivisionModel$State;I)Z

    move-result v3

    if-eqz v3, :cond_70
'''%(P,P)
t=one(t,a,a.replace('if-eqz v3, :cond_70','goto :goto_98'),'mapTapped')
wr('DivisionTouch.smali',t)
# 3) 集团军栏照 HOI4 放在屏幕底部正中（左右避开小地图和右下资源栏后的空档里居中），不再贴着小地图
t=rd('FormationDockUi$Placement.smali')
a='''    invoke-static {v2, p8}, Ljava/lang/Math;->min(II)I

    move-result p8
'''
t=one(t,a,'    div-int/lit8 p8, p8, 0x2\n','center')
wr('FormationDockUi$Placement.smali',t)
# 4) v378 HOI4 命令栏：记录卡片位置、卡片上方小按钮、原大按钮行移出屏幕、选择栏挪到底部正中
t=rd('FormationDockUi.smali')
a='    invoke-static/range {v1 .. v6}, L%sCommand376;->drawCard(%sJIII)V\n'%(P,SB)
t=one(t,a,a+'\n    invoke-static/range {v1 .. v6}, L%sArmy378;->card(%sJIII)V\n'%(P,SB),'card')
wr('FormationDockUi.smali',t)
t=rd('AoCGame.smali')
a='    invoke-static {v6}, L%sCommand376;->draw(%s)V\n'%(P,SB)
t=one(t,a,a+'\n    invoke-static {v6}, L%sArmy378;->draw(%s)V\n'%(P,SB),'draw378')
wr('AoCGame.smali',t)
t=rd('Touch.smali')
for m in ['down','move','up']:
    t=one(t,'invoke-static {p1, p2, p3}, L%sCommand376;->%s(III)Z'%(P,m),'invoke-static {p1, p2, p3}, L%sArmy378;->%s(III)Z'%(P,m),m)
wr('Touch.smali',t)
t=rd('ArmyDesk.smali')
i=t.index('.method static toolY()I'); j=t.index('.end method',i)
body=t[i:j]
assert body.count('    return v0\n')==1
body=body.replace('    return v0\n','    invoke-static {v0}, L%sArmy378;->toolY(I)I\n\n    move-result v0\n\n    return v0\n'%P)
t=t[:i]+body+t[j:]
wr('ArmyDesk.smali',t)
t=rd('FieldTouch.smali')
a='    sput v0, L%sFieldTouch;->barTop:I\n'%P
t=one(t,a,a+'\n    invoke-static {}, L%sArmy378;->placeBar()V\n'%P,'bar')
wr('FieldTouch.smali',t)
# 5) 选兵栏按钮改 HOI4 叫法（只改选择栏里的文字，宽度按文字自动算）
t=rd('FieldTouch.smali')
i=t.index('.method static selectionBar('); j=t.index('.end method',i)
body=t[i:j]
for a,b in [('组建','新建集团军'),('分配师','编入集团军'),('清除选择','取消选择'),('调动','移动')]:
    ua='"%s"'%U(a); assert ua in body,a
    body=body.replace(ua,'"%s"'%U(b))
t=t[:i]+body+t[j:]
wr('FieldTouch.smali',t)
chars=set()
for f in glob.glob('/home/claude/w/v378/java/age/of/civilizations2/jakowski/lukasz/*.java'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF or c in '›‹·“”': chars.add(c)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(c for c in chars-old if c!='�'))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok v378, font +%d %s'%(len(extra),extra))
