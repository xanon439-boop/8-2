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
