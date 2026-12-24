import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def body(t,head):
    i=t.index(head); j=t.index('.end method',i); return i,j
# 字段
t=rd('Save_Provinces_GameData.smali'); t=t.replace('# instance fields\n','# instance fields\n.field music358:Ljava/util/ArrayList;\n\n',1); wr('Save_Provinces_GameData.smali',t)
t=rd('Scenario_GameData.smali'); t=t.replace('# instance fields\n','# instance fields\n.field music358:Ljava/util/Map;\n\n',1); wr('Scenario_GameData.smali',t)
# 剧本保存 / 读取
t=rd('HubSupply.smali')
for head,call in [('.method static capture(%sScenario_GameData;)V'%P,'capture'),('.method static restore(%sScenario_GameData;)V'%P,'restore')]:
    i,j=body(t,head); b=t[i:j]
    k=b.index('\n',b.index('.registers'))+1
    b=b[:k]+'    invoke-static/range {p0 .. p0}, %sMusic358;->%s(%sScenario_GameData;)V\n'%(P,call,P)+b[k:]
    t=t[:i]+b+t[j:]
wr('HubSupply.smali',t)
# 决议面板
f='Menu_InGame_FlagAction_Bot_Left.smali'; t=rd(f)
i,j=body(t,'.method protected constructor <init>()V'); b=t[i:j]
old='invoke-virtual/range {v4 .. v12}, %sSliderMenu;->initMenu(%sSliderMenuTitle;IIIILjava/util/List;ZZ)V'%(P,P)
assert b.count(old)==1
b=b.replace(old,'invoke-static {v10, v8, v9}, %sDecide358;->rows(Ljava/util/List;II)V\n\n    '%P+old+'\n\n    invoke-static/range {p0 .. p0}, %sDecide358;->attach(%sSliderMenu;)V'%(P,P))
t=t[:i]+b+t[j:]
i,j=body(t,'.method protected actionElement(I)V'); b=t[i:j]
k=b.index('\n',b.index('.registers'))+1
b=b[:k]+'''    invoke-static {p0, p1}, %sDecide358;->click(%sSliderMenu;I)Z

    move-result v0

    if-eqz v0, :decide358_no

    return-void

    :decide358_no
'''%(P,P)+b[k:]
t=t[:i]+b+t[j:]; wr(f,t)
t=rd('DecisionDesk.smali'); old='.method private static apply('; assert t.count(old)==1; t=t.replace(old,'.method static apply('); wr('DecisionDesk.smali',t)
# 燃油进度条
f='FuelHud$Top.smali'; t=rd(f)
i,j=body(t,'.method protected draw('); b=t[i:j]
head=b[:b.index('\n')+1]
t=t[:i]+head+'    .registers 6\n    invoke-static {p0, p1, p2, p3}, %sDecide358;->fuel(%sFuelHud$Top;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V\n    return-void\n'%(P,P)+t[j:]
wr(f,t)
# 音乐路径可自定义
f='PBMusic.smali'; t=rd(f); i,j=body(t,'.method protected static playForce('); b=t[i:j]
n=b.count('Lcom/badlogic/gdx/Files;->internal(Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;'); assert n==2,n
b=re.sub(r'invoke-interface \{v\d+, (\w+)\}, Lcom/badlogic/gdx/Files;->internal\(Ljava/lang/String;\)Lcom/badlogic/gdx/files/FileHandle;',
         lambda m:'invoke-static {%s}, %sMusic358;->handle(Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;'%(m.group(1),P),b)
t=t[:i]+b+t[j:]; wr(f,t)
print('ok decisions/fuel/music')
