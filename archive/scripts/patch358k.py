import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def one(t,a,b):
    assert t.count(a)==1,(a[:80],t.count(a)); return t.replace(a,b)
def body(t,head):
    i=t.index(head); j=t.index('.end method',i); return i,j
LM='Lage/of/civilizations2/jakowski/lukasz/LanguageManager;->get(Ljava/lang/String;)Ljava/lang/String;'
# 1. 幸福度标签（原来和“稳定度”同名）
t=rd('Menu_InGame_FlagAction_Stats.smali')
t=one(t,'    const-string v1, "Happiness"\n\n    invoke-virtual {v0, v1}, %s\n\n    move-result-object v0\n'%LM,'    const-string v0, "%s"\n'%U('幸福度'))
# 2. 投降进度加 %
i=t.index('const-string v1, "CapitulationPoints"'); k=t.index('->append(F)Ljava/lang/StringBuilder;',i); e=t.index('\n',k)+1
assert 'invoke-virtual {v1, v0}' in t[t.rfind('\n',0,k):k]
t=t[:e]+'\n    const-string v3, "%"\n\n    invoke-virtual {v1, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;\n'+t[e:]
wr('Menu_InGame_FlagAction_Stats.smali',t)
f='Menu_InGame_FlagAction_Stats$12.smali'; t=rd(f)
t=one(t,'    const-string v4, "Happiness"\n\n    invoke-virtual {v3, v4}, %s\n\n    move-result-object v3\n'%LM,'    const-string v3, "%s"\n'%U('幸福度'))
wr(f,t)
# 3. 顶行指令输入框显示国家概况
f='Menu_InGame_FlagAction.smali'; t=rd(f); i,j=body(t,'.method protected constructor <init>()V'); b=t[i:j]
a='    invoke-virtual/range {v0 .. v8}, %sSliderMenu;->initMenu(%sSliderMenuTitle;IIIILjava/util/List;ZZ)V'%(P,P)
b=one(b,a,'    invoke-static {v6}, %sFix358k;->chat(Ljava/util/List;)V\n\n'%P+a); t=t[:i]+b+t[j:]; wr(f,t)
# 4. 停靠面板避开紧张度仪表
f='AdaptiveUi$Dock.smali'; t=rd(f)
t=one(t,'.method box(I)[I','.method box0(I)[I')
t=t.replace('# virtual methods\n','''# virtual methods
.method box(I)[I
    .registers 3
    invoke-virtual {p0, p1}, %sAdaptiveUi$Dock;->box0(I)[I
    move-result-object v0
    invoke-static {v0}, %sFix358k;->dock([I)[I
    move-result-object v0
    return-object v0
.end method

'''%(P,P),1); wr(f,t)
# 5. 消息条角标
f='Alert352.smali'; t=rd(f); i,j=body(t,'.method protected drawText('); 
t=t[:i]+'''.method protected drawText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V
    .registers 7
    invoke-super {p0, p1, p2, p3, p4}, %sButton_Message;->drawText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V
    iget-object v0, p0, %sAlert352;->badge:Ljava/lang/String;
    invoke-static {p0, v0, p1, p2, p3}, %sFix358k;->badge(%sAlert352;Ljava/lang/String;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V
    return-void
'''%(P,P,P,P)+t[j:]; wr(f,t)
# 6. 图表最高值 / 平均值数字加底色
f='Graph_Vertical.smali'; t=rd(f)
a='invoke-static {v15, v0, v1, v3, v5}, %sCFG;->drawText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;Ljava/lang/String;IILcom/badlogic/gdx/graphics/Color;)V'%P
assert t.count(a)==2
t=t.replace(a,'invoke-static {v15, v0, v1, v3, v5}, %sFix358k;->boxText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;Ljava/lang/String;IILcom/badlogic/gdx/graphics/Color;)V'%P); wr(f,t)
# 7. 图表页签：字更亮、更大
f='Button_FlagAction_GraphModes.smali'; t=rd(f)
i,j=body(t,'.method protected getColor(Z)'); b=t[i:j]
b=one(b,'sget-object p1, %sCFG;->COLOR_BUTTON_GAME_TEXT:Lcom/badlogic/gdx/graphics/Color;'%P,'sget-object p1, %sFix358k;->TAB:Lcom/badlogic/gdx/graphics/Color;'%P); t=t[:i]+b+t[j:]
i,j=body(t,'.method protected drawText('); b=t[i:j]; b=b.replace('const v1, 0x3f19999a    # 0.6f','const v1, 0x3f400000    # 0.75f'); t=t[:i]+b+t[j:]
wr(f,t)
# 8. 顶栏右侧“外交”“地图模式”字号与其他一致
for f in ['Menu_InGame$5.smali','Menu_InGame$6.smali']:
    t=rd(f); i,j=body(t,'.method protected draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZZ)V'); b=t[i:j]
    b=one(b,'const v0, 0x3f19999a    # 0.6f','const v0, 0x3f4ccccd    # 0.8f'); t=t[:i]+b+t[j:]; wr(f,t)
# 9. 燃油条文字阴影
f='Decide358.smali'; t=rd(f); i,j=body(t,'.method static fuel('); b=t[i:j]
b=one(b,'%sUiLayout;->text(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;Ljava/lang/String;IIIILcom/badlogic/gdx/graphics/Color;Z)V'%P,'%sFix358k;->shadowText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;Ljava/lang/String;IIIILcom/badlogic/gdx/graphics/Color;Z)V'%P)
t=t[:i]+b+t[j:]; wr(f,t)
# 10. 选音乐文件先列出 music/ 下的文件
for f in ['Music358$3$1.smali','Music358$2.smali']:
    t=rd(f); t=one(t,'%sEditorKeyboard;->open(ILjava/lang/String;%sEditorKeyboard$Saved;Z)V'%(P,P),'%sFix358k;->musicFile(ILjava/lang/String;%sEditorKeyboard$Saved;Z)V'%(P,P)); wr(f,t)
print('ok ui fixes')
