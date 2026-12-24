import sys,re
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
L='L'+P
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
pending = {}
def wr(f,t): pending[f] = t

# v382 也有本补丁的陆军入口，须先确认 Earth6596e 的三个功能及调用都在。
for feature, caller, hook in (
    ('EarthAlignment386', 'StartupLoad', 'published'),
    ('MarchSupply386', 'SupplyRules', 'apply'),
    ('NavalAlerts386', 'RTS', 'pauseClock'),
):
    try:
        present = ('.class ' in rd(feature+'.smali')
                   and L+feature+';->'+hook+'(' in rd(caller+'.smali'))
    except FileNotFoundError:
        present = False
    if not present:
        raise SystemExit('需要 GPT Earth6596e 基线，缺少 '+feature+' 的调用')

def one(t,a,b,name=''):
    if t.count(a)!=1:
        raise ValueError((name,t.count(a)))
    return t.replace(a,b)
def meth(t,head):
    i=t.index(head); j=t.index('.end method',i); return i,j
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
A=L+'Army382;'
# 1) 撤销：卡片编入走 Army382.assign；撤销按钮的点击排在最前，绘制在 Army379 之后
t=rd('Army379.smali')
t=one(t,'invoke-static {p3, p1, p2}, %sArmy378Ops;->assignFromMap(%sArmy378Ops$Selection;J)I'%(L,L),
        'invoke-static {p3, p1, p2}, %s->assign(%sArmy378Ops$Selection;J)I'%(A,L),'assign')
# 3) 超编：卡片不再写“名额不足”，改提示“编入后超编”
i,j=meth(t,'.method private static transferLabel(JII)Ljava/lang/String;')
body=t[i:j]; a='const-string p2, "%s"'%U('名额不足')
body=one(body,a,'const-string p2, "%s"'%U('编入后超编'),'transferLabel')
t=t[:i]+body+t[j:]
wr('Army379.smali',t)
t=rd('Touch.smali')
for m in ['down','move','up']:
    t=one(t,'invoke-static {p1, p2, p3}, %sArmy378;->%s(III)Z'%(L,m),'invoke-static {p1, p2, p3}, %s->%s(III)Z'%(A,m),m)
wr('Touch.smali',t)
t=rd('AoCGame.smali')
a='    invoke-static {v6}, %sArmy379;->draw(%s)V\n'%(L,SB)
t=one(t,a,a+'\n    invoke-static {v6}, %s->draw(%s)V\n'%(A,SB),'draw')
wr('AoCGame.smali',t)
# 3) 超编：编入不再因超过 24 师整批拒绝（超编由原有规则削减将领加成）
t=rd('Army378Ops.smali')
i,j=meth(t,'.method private static commit(%sArmy378Ops$Selection;J)I'%L)
body=t[i:j]
a='    if-le v2, v7, :cond_b4\n'
body=one(body,a,'    goto :cond_b4\n','commit')
t=t[:i]+body+t[j:]
# 2) 只留一个编入入口：详情面板不再显示“编入已选”
i,j=meth(t,'.method static selectedCount(%sDivisionModel$State;J)I'%L)
t=t[:i]+'''.method static selectedCount(%sDivisionModel$State;J)I
    .registers 4

    const/4 v0, 0x0

    return v0
'''%L+t[j:]
wr('Army378Ops.smali',t)
# 2) 选兵栏去掉“编入集团军”（编入一律点底部卡片），保留“新建集团军”
t=rd('FieldTouch.smali')
a='    sput v9, %sFieldTouch;->assignWidth:I\n'%L
t=one(t,a,'    const/4 v9, 0x0\n\n'+a,'assignW')
wr('FieldTouch.smali',t)
for f,t in pending.items():
    with open(W+f,'w',encoding='utf8') as out:
        out.write(t)
print('ok v387')
