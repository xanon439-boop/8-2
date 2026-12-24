import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
# 1 OrderMenu.show 开头处理高亮标记
f='OrderMenu.smali'; t=rd(f); H='.method static show(Ljava/lang/String;Ljava/util/List;%sOrderMenu$Pick;Ljava/lang/Runnable;)V'%P
i=t.index(H); k=t.index('\n',t.index('.registers',i))+1
t=t[:k]+'    invoke-static/range {p1 .. p1}, %sHi341;->prepare(Ljava/util/List;)Ljava/util/List;\n    move-result-object v0\n    move-object/16 p1, v0\n'%P+t[k:]; wr(f,t); print('ok show')
# 2 行背景
f='EventEditorUi$Row.smali'; t=rd(f)
old='    invoke-static {p0, p1, p2, p3}, %sAdmiralCatalog;->drawPortrait('%P
assert t.count(old)==1
t=t.replace(old,'    invoke-static {p0, p1, p2, p3}, %sHi341;->draw(%sEventEditorUi$Row;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V\n'%(P,P)+old); wr(f,t); print('ok row')
# 3 人力悬浮
f='UiCopy.smali'; t=rd(f); i=t.index('.method static manpowerHover('); j=t.index('.end method',i); b=t[i:j]
old='    :cond_101\n'; assert b.count(old)==1
b=b.replace(old,old+'    invoke-static {v1}, %sHi341;->manpower(Ljava/lang/String;)Ljava/lang/String;\n    move-result-object v1\n'%P)
t=t[:i]+b+t[j:]; wr(f,t); print('ok manpower')
# 4 科研速度说明
f='ResearchUi.smali'; t=rd(f); H='.method static speedSummary()Ljava/lang/String;'
assert t.count(H)==1; t=t.replace(H,'.method static speedSummary0()Ljava/lang/String;')
t+='''
%s
    .registers 1
    invoke-static {}, %sResearchUi;->speedSummary0()Ljava/lang/String;
    move-result-object v0
    invoke-static {v0}, %sHi341;->research(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method
'''%(H,P,P); wr(f,t); print('ok research')
# 5 人力：占领区折算人口只加到可动员 / 目标人力（v342b，取代 v341 对 core 的包装）
C=P+'Civilization;'
def wrap(f, head, newname, body):
    t=rd(f); assert t.count(head)==1,(f,head)
    t=t.replace(head, head.replace(head.split('(')[0].split()[-1]+'(', newname+'(',1))
    t+= '\n'+head+'\n'+body+'\n.end method\n'; wr(f,t); print('ok wrap',f,newname)
for name in ['mobilized','total']:
    body = ('    .registers 2\n'
            '    invoke-static {p0}, %sManpowerSupport;->%s0(%s)I\n'
            '    move-result v0\n'
            '    invoke-static {p0, v0}, %sOcc340;->%s(%sI)I\n'
            '    move-result v0\n'
            '    return v0') % (P, name, C, P, name, C)
    wrap('ManpowerSupport.smali', '.method static %s(%s)I' % (name, C), name + '0', body)
# 6 占领法线性过渡（v342c）
t=rd('IndustryRules$Country.smali'); k=t.index('# instance fields\n')+len('# instance fields\n')
t=t[:k]+'.field occLawPrev341:I\n\n.field occLawTurn341:I\n\n'+t[k:]; wr('IndustryRules$Country.smali',t); print('ok fields occ ramp')
# 7 每回合入口（v342e）：LandMarch.advance 在整个游戏里没有调用者，World340.tick 从未执行。
#   改挂在回合号 +1 之后的 ManpowerSupport.advanceAll() 后面（三种游戏模式各一处），tick 自带“每回合一次”保护。
old='    invoke-static {}, %sManpowerSupport;->advanceAll()V\n'%P
for f in ['Game_Action.smali','Game_Action_CR.smali','Game_Action_ProChina.smali']:
    t=rd(f); n=t.count(old); assert n==1,(f,n)
    t=t.replace(old, old+'    invoke-static {}, %sWorld340;->tick()V\n'%P); wr(f,t); print('ok tick hook',f)
