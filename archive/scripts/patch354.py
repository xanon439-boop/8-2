import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
U=lambda s:''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
# 1. 进攻预测：命令菜单“向此省调动”行
t=rd('FieldTouch.smali')
i=t.index('const-string v6, "%s"'%U('向此省调动 '))
add='invoke-interface {v1, v3}, Ljava/util/List;->add(Ljava/lang/Object;)Z'
j=t.index(add,i)
t=t[:j]+'invoke-static {v3, v0}, %sDanger354;->predict(Ljava/lang/String;I)Ljava/lang/String;\n\n    move-result-object v3\n\n    '%P+t[j:]
# 2. 地图危险标记
old='invoke-static/range {p0 .. p0}, %sCampaignOps;->drawSupply(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V'%P
assert t.count(old)==1
t=t.replace(old,old+'\n\n    invoke-static/range {p0 .. p0}, %sDanger354;->draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V'%P)
wr('FieldTouch.smali',t); print('ok predict/draw')
# 3. 外交态势地图模式
t=rd('ViewsManager.smali')
old='invoke-static {p0}, %sOccMap340;->install(%sViewsManager;)V'%(P,P); assert t.count(old)==1
t=t.replace(old,old+'\n\n    invoke-static {p0}, %sStance354;->install(%sViewsManager;)V'%(P,P)); wr('ViewsManager.smali',t)
t=rd('Menu_InGame_MapModes.smali')
old='invoke-static {v2, v0, v1}, %sDesk348;->rows(%sMenu_InGame_MapModes;Ljava/util/List;I)V'%(P,P); assert t.count(old)==1
t=t.replace(old,old+'\n\n    invoke-static {v2, v0, v1}, %sStance354;->rows(%sSliderMenu;Ljava/util/List;I)V'%(P,P))
old='invoke-static {p0, p1}, %sDesk348;->modeAction(%sSliderMenu;I)Z'%(P,P); assert t.count(old)==1
t=t.replace(old,'''invoke-static {p0, p1}, %sStance354;->modeAction(%sSliderMenu;I)Z

    move-result v0

    if-eqz v0, :stance354_no

    return-void

    :stance354_no
    '''%(P,P)+old)
wr('Menu_InGame_MapModes.smali',t); print('ok stance')
