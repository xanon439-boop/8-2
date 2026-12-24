import sys,re,glob
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
L='L'+P
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
def meth(t,head):
    i=t.index(head); j=t.index('.end method',i); return i,j
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
T=L+'Tilt381;'
# 1) 地图主体：小地图纹理生成（会重设投影）之后套上透视
t=rd('AoCMap.smali')
a='    invoke-virtual {v0, p1}, %sMap_BG;->drawMinimapTexture_Generate(%s)V\n'%(L,SB)
t=one(t,a,a+'\n    invoke-static {p1}, %s->map(%s)V\n'%(T,SB),'map')
wr('AoCMap.smali',t)
# 2) 兵牌（不缩放阶段）与地图细节阶段
t=rd('Game_Render.smali')
a='    invoke-interface {v0, p0}, %sGame_Render$Renderer;->drawWithoutScale(%s)V\n'%(L,SB)
t=one(t,a,'    invoke-static {p0}, %s->map(%s)V\n\n'%(T,SB)+a,'ws')
a='    invoke-interface {v0, p0}, %sGame_Render$Renderer;->drawMapDetails(%s)V\n'%(L,SB)
t=one(t,a,'    invoke-static {p0}, %s->map(%s)V\n\n'%(T,SB)+a,'md')
wr('Game_Render.smali',t)
# 3) 界面阶段里跟地图走的叠加层（Menu_InGame 开头那一组），HUD 之前恢复
t=rd('Menu_InGame.smali')
a='    invoke-static/range {p1 .. p1}, %sHubSupply;->draw(%s)V\n'%(L,SB)
t=one(t,a,'    invoke-static/range {p1 .. p1}, %s->on(%s)V\n\n'%(T,SB)+a,'on')
a='    invoke-static/range {p0 .. p3}, %sAdaptiveUi;->top('%L
t=one(t,a,'    invoke-static/range {p1 .. p1}, %s->off(%s)V\n\n'%(T,SB)+a,'off')
wr('Menu_InGame.smali',t)
# 4) FieldTouch.draw 里的界面件（选兵栏、长按进度、资源图 HUD）不跟着斜
t=rd('FieldTouch.smali')
i,j=meth(t,'.method static draw(%s)V'%SB)
body=t[i:j]
for name in ['%sFormationDockUi;->requestSelectionBar'%L,'%sFieldTouch;->holdMeter'%L,'%sResourceMap;->drawHud'%L]:
    a='    invoke-static/range {p0 .. p0}, %s(%s)V\n'%(name,SB)
    assert body.count(a)==1,name
    body=body.replace(a,'    invoke-static/range {p0 .. p0}, %s->off(%s)V\n\n'%(T,SB)+a+'\n    invoke-static/range {p0 .. p0}, %s->on(%s)V\n'%(T,SB))
t=t[:i]+body+t[j:]
# hitButton：选兵栏按钮画在屏幕坐标，点击从地图坐标换回屏幕坐标
i,j=meth(t,'.method static hitButton(II)I')
body=t[i:j]
a='    .registers 5\n'
assert body.count(a)==1
body=body.replace(a,a+'''
    invoke-static {p0, p1}, %s->sx(II)I

    move-result v0

    invoke-static {p0, p1}, %s->sy(II)I

    move-result p1

    move p0, v0
'''%(T,T))
t=t[:i]+body+t[j:]
wr('FieldTouch.smali',t)
# 5) 地图点击：屏幕坐标换成地图绘制用的坐标
t=rd('Map_TouchManager.smali')
for h,reg in [('.method protected final actionDown(II)V','    .registers 6\n'),('.method protected final actionMove(II)V','    .registers 5\n'),('.method protected final actionUp(II)V','    .registers 6\n')]:
    i,j=meth(t,h); body=t[i:j]
    assert body.startswith(h+'\n'+reg),h
    body=body.replace(reg,reg+'''
    invoke-static {p1, p2}, %s->mx(II)I

    move-result v0

    invoke-static {p1, p2}, %s->my(II)I

    move-result p2

    move p1, v0
'''%(T,T),1)
    t=t[:i]+body+t[j:]
wr('Map_TouchManager.smali',t)
print('ok v381')
