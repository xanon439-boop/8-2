import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def one(t,a,b,n=1):
    assert t.count(a)==n,(a[:70],t.count(a)); return t.replace(a,b)
# 紧张度存档：察觉惩罚
f='TensionBalance$Snapshot.smali'; t=rd(f)
t=one(t,'.field gen359:Ljava/util/HashMap;\n','.field gen359:Ljava/util/HashMap;\n\n.field rel359:Ljava/util/HashMap;\n'); wr(f,t)
# 国策 / 事件结算记到执行国名下
f='TensionBalance.smali'; t=rd(f)
t=one(t,'invoke-static {v0}, %sTensionBalance;->applyScript(%sTensionBalance$Snapshot;)V'%(P,P),'invoke-static {v0}, %sTension359;->script(%sTensionBalance$Snapshot;)V'%(P,P)); wr(f,t)
# 起义宣战按内战计
f='Game_Action.smali'; t=rd(f)
for a in ['invoke-virtual {v0, v9, v2, v1}, %sGame;->declareWar(IIZ)V'%P,'invoke-virtual {p3, p2, p1, v0}, %sGame;->declareWar(IIZ)V'%P]:
    i=t.index(a); m=t.rfind('.method',0,i); assert 'spawnRevolution' in t[m:m+80]
    t=t[:i]+a.replace('invoke-virtual','invoke-static').replace('%sGame;->declareWar(IIZ)V'%P,'%sTension359;->civilDeclare(%sGame;IIZ)V'%(P,P))+t[i+len(a):]
wr(f,t)
# 国家视图打开时刷新顶行概况
f='Menu_InGame_FlagAction.smali'; t=rd(f)
a='    invoke-super {p0, p1}, %sSliderMenu;->setVisible(Z)V\n'%P
t=one(t,a,a+'\n    invoke-static {p0, p1}, %sFix358k;->refreshChat(%sSliderMenu;Z)V\n'%(P,P)); wr(f,t)
# 投降进度用模组实际进度
for f,r in [('Menu_InGame_FlagAction_Stats.smali','v0'),('Menu_InGame_FlagAction_Stats$10.smali','v3')]:
    t=rd(f); t=one(t,'invoke-virtual {%s}, %sCivilization;->getCapitulationPoints()F'%(r,P),'invoke-static {%s}, %sFix359;->capit(%sCivilization;)F'%(r,P,P)); wr(f,t)
# 文字放不下就缩小
for f in ['Menu_InGame$5.smali','Menu_InGame$6.smali']:
    t=rd(f); t=one(t,'    const v0, 0x3f4ccccd    # 0.8f\n','    invoke-static {p0}, %sFix359;->topScale(%sText;)F\n    move-result v0\n'%(P,P)); wr(f,t)
f='Button_FlagAction_GraphModes.smali'; t=rd(f)
t=one(t,'    const v1, 0x3f400000    # 0.75f\n','    invoke-static {p0}, %sFix359;->tabScale(%sButton;)F\n    move-result v1\n'%(P,P)); wr(f,t)
print('ok v359d')
