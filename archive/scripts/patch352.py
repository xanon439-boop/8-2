import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def body(t,head):
    i=t.index(head); j=t.index('.end method',i)+len('.end method'); return i,j
# 1. 显示用需要人数 = 实际补充口径
for f in ['Occ340.smali','GarrisonFix.smali']:
    t=rd(f)
    head='.method static need(%sProvince;I)I'%P if f=='Occ340.smali' else '.method static actualNeed(%sProvince;I)I'%P
    i,j=body(t,head)
    t=t[:i]+head+'\n    .registers 2\n    invoke-static {p0, p1}, %sFix352;->need(%sProvince;I)I\n    move-result p0\n    return p0\n.end method'%(P,P)+t[j:]
    wr(f,t); print('ok need',f)
# 2. 删除 Garrison348 里没人调用的旧逻辑
t=rd('Garrison348.smali')
for name in ['kit(I)','needed(II)','reconcile(','suppression(ID)','take(II[D)']:
    m=re.search(r'^\.method static %s.*?^\.end method\n'%re.escape(name),t,re.S|re.M)
    t=t[:m.start()]+t[m.end():]
wr('Garrison348.smali',t); print('ok dead')
# 3. 资源写入先做越界保护
t=rd('ResourceDeposits.smali')
old='    aget v3, v2, p2\n'
assert t.count(old)==1
t=t.replace(old,'    invoke-static {v2, p2}, %sResourceDeposits;->at([II)I\n\n    move-result v3\n'%P)
wr('ResourceDeposits.smali',t); print('ok deposits')
# 4. 师信息只读
t=rd('DivisionUi.smali')
old='invoke-static {p0, p1}, %sRifles350;->detail(I%sDivisionModel$Division;)Ljava/lang/String;'%(P,P)
assert t.count(old)==1
t=t.replace(old,'invoke-static {p0, p1}, %sFix352;->detail(I%sDivisionModel$Division;)Ljava/lang/String;'%(P,P))
wr('DivisionUi.smali',t); print('ok detail')
# 5. 提醒统一放进原版消息栏（Alert352）
t=rd('Button_Message.smali')
for f in ['iBGImageID','iFromCivID','iImageID']:
    old='.field private %s:I'%f; assert t.count(old)==1; t=t.replace(old,'.field %s:I'%f)
wr('Button_Message.smali',t)
t=rd('FuelHud.smali')
t=t.replace('.method private static details()V','.method static details()V').replace('.method private static read(Z)','.method static read(Z)')
wr('FuelHud.smali',t)
t=rd('DeskNotice.smali'); t=t.replace('.method private static research(I)I','.method static research(I)I'); wr('DeskNotice.smali',t)
t=rd('Menu_InGame_Messages.smali')
reps=[('invoke-static {v6, v0}, %sDeskNotice;->add(Ljava/util/List;I)V'%P,'invoke-static {v6, v0}, %sAlert352;->add(Ljava/util/List;I)V'%P),
      ('    invoke-static {v6, v0}, %sFuelHud;->addNotice(Ljava/util/List;I)V\n'%P,''),
      ('invoke-static/range {p0 .. p0}, %sFuelHud;->updateNotice(%sSliderMenu;)V'%(P,P),'invoke-static/range {p0 .. p0}, %sAlert352;->update(%sSliderMenu;)V'%(P,P)),
      ('    invoke-static/range {p0 .. p0}, %sDeskNotice;->update(%sSliderMenu;)V\n'%(P,P),''),
      ('invoke-static {p0, p1}, %sDeskNotice;->click(%sSliderMenu;I)Z'%(P,P),'invoke-static {p0, p1}, %sAlert352;->click(%sSliderMenu;I)Z'%(P,P))]
for a,b in reps:
    assert t.count(a)==1,a; t=t.replace(a,b)
wr('Menu_InGame_Messages.smali',t)
# 旧的右下角文字提醒条不再显示（条目已并入消息栏）
t=rd('Hoi4Hud.smali')
head='.method private static syncAlertBar(%sMenuManager;I)V\n    .registers 18\n'%P
assert t.count(head)==1
t=t.replace(head,head+'''
    sget-object v0, %sHoi4Hud;->alertBar:%sHoi4Hud$AlertBar;

    if-eqz v0, :alert352_none

    const/4 v1, 0x0

    invoke-virtual {v0, v1}, %sHoi4Hud$AlertBar;->setVisible(Z)V

    :alert352_none
    return-void
'''%(P,P,P))
wr('Hoi4Hud.smali',t); print('ok alerts')
# 6. 第二轮修复
t=rd('Hoi4Hud.smali'); old='.field private static volatile alertsDirty:Z'; assert t.count(old)==1
t=t.replace(old,'.field static volatile alertsDirty:Z'); wr('Hoi4Hud.smali',t)
# 驻军 A→B 和平移交退还
t=rd('GarrisonFix.smali')
old='invoke-static/range {v0 .. v5}, %sRifles350;->province(%sGame;ILjava/util/Map;Ljava/util/Map;Ljava/util/Map;I)V'%(P,P)
assert t.count(old)==1
t=t.replace(old,old.replace('Rifles350;->province','Fix352;->province')); wr('GarrisonFix.smali',t)
# 删除不再使用的旧提醒类与燃油消息栏代码
import os
os.remove(D+'DeskNotice.smali')
os.remove(D+'FuelHud$Notice.smali')
t=rd('FuelHud.smali')
for name in ['addNotice(','updateNotice(']:
    m=re.search(r'^\.method static %s.*?^\.end method\n'%re.escape(name),t,re.S|re.M); t=t[:m.start()]+t[m.end():]
m=re.search(r'\n\s*instance-of p1, p0, %sFuelHud\$Notice;\n\s*if-nez p1, (:cond_\w+)\n'%re.escape(P),t)
assert m
t=t[:m.start()]+'\n'+t[m.end():]
wr('FuelHud.smali',t); print('ok round2')
t=rd('FuelHud.smali')
old='        %sFuelHud$Top;,\n        %sFuelHud$Notice;\n'%(P,P); assert t.count(old)==1
t=t.replace(old,'        %sFuelHud$Top;\n'%P); wr('FuelHud.smali',t); print('ok annotation')
