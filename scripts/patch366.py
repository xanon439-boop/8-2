import sys,re,glob
from pathlib import Path
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a),a[:80]); return t.replace(a,b)
def cs(reg,s): return 'const-string %s, "%s"'%(reg,U(s))

# 1 字体：把模组里用到的字全部加进字库
chars=set()
def harvest(s):
    for c in s:
        o=ord(c)
        if 0x2000<=o<=0x2BFF or 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF: chars.add(c)
for f in glob.glob(W+'*.smali'):
    for m in re.finditer(r'const-string(?:/jumbo)? [vp]\d+, "((?:[^"\\]|\\.)*)"', open(f,encoding='utf8').read()):
        harvest(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(1)))
root = Path(__file__).resolve().parent.parent
java_dirs = [root / part / 'age/of/civilizations2/jakowski/lukasz' for part in ('src/java', 'java')]
sources = sorted(f for directory in java_dirs for f in directory.glob('*.java'))
if not sources:
    raise SystemExit('未找到字库扫描所需的 Java 源码目录')
for f in sources + [Path(__file__)]:
    harvest(open(f,encoding='utf8').read())
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
assert m
old=re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2))
extra=''.join(sorted(chars-set(old)))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t); print('ok font +%d chars'%len(extra))

# 2 大纲
t=rd('Outline340.smali')
i=t.index('.method static open()V'); j=t.index('.end method',i); b=t[i:j]
for a,c in [('陆军 · ','陆军　'),(' · 可用人力 ',' · 人力 '),(' › 征兵与编制',''),
            ('海军 · 舰队 ','海军　舰队 '),(' 艘 ›',' 艘'),('生产 · 军工生产线 ›','生产　军工生产线'),
            ('建设 · ','建设　'),('建设 · 工厂与船坞 ›','建设　工厂与船坞'),('科研 · ','科研　'),('科研 ›','科研'),
            ('贸易 · ','贸易　'),('贸易 ›','贸易'),('占领区 · ','占领区　'),('占领区 · 无 · 占领法：','占领区　无 · 占领法：'),
            ('（可提前设定）›',''),('志愿军 · 在外 ','志愿军　在外 ')]:
    b=one(b,'"%s"'%U(a),'"%s"'%U(c),a)
b=one(b,'const-string v3, " \\u203a"','const-string v3, ""','arrow')
o='    invoke-static {v4}, %sIndustrialPlan291;->statusFor(I)Ljava/lang/String;\n\n    move-result-object v7\n'%P
b=one(b,o,'    invoke-static {v4}, %sUi366;->build(I)Ljava/lang/String;\n\n    move-result-object v7\n'%P,'build')
b=one(b,'    aget-object v7, v7, v9\n','    aget-object v7, v7, v9\n\n    invoke-static {v7}, %sUi366;->clean(Ljava/lang/String;)Ljava/lang/String;\n\n    move-result-object v7\n'%P,'clean')
b=one(b,'    const-string v7, "%s"\n'%U('国策 ›'),'    invoke-static {v4}, %sUi366;->focus(I)Ljava/lang/String;\n\n    move-result-object v7\n'%P,'focus')
t=t[:i]+b+t[j:]; wr('Outline340.smali',t); print('ok outline')

# 3 贸易返回
t=rd('Trade339.smali')
i=t.index('.method static main('); j=t.index('.end method',i); b=t[i:j]
o='    const/4 v1, 0x0\n\n    invoke-static {v0, v4, v5, v1}, %sTrade339;->show('%P
b=one(b,o,'    invoke-static {p0}, %sUi366;->tradeBack(%sCampaignTrade$Desk;)Ljava/lang/Runnable;\n\n    move-result-object v1\n\n    invoke-static {v0, v4, v5, v1}, %sTrade339;->show('%(P,P,P),'tradeback')
t=t[:i]+b+t[j:]; wr('Trade339.smali',t); print('ok trade back')

# 4 生产界面去掉重复的“资源交易”按钮
t=rd('ProductionBoard.smali')
o='    invoke-direct/range {v1 .. v7}, %sEventEditorUi$Row;-><init>(Ljava/lang/String;IIIILjava/lang/Runnable;)V\n\n    invoke-interface {v9, v10}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n'%P
t=one(t,o,'    invoke-direct/range {v1 .. v7}, %sEventEditorUi$Row;-><init>(Ljava/lang/String;IIIILjava/lang/Runnable;)V\n'%P,'prodtrade')
wr('ProductionBoard.smali',t); print('ok production trade removed')

# 5 外交第三行：选择国家
t=rd('Vol340.smali')
o='    const-string p0, "%s"\n\n    invoke-interface {v1, p0}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n\n    invoke-interface {v2, v3}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n'%U('对某国的外交行动：在地图上点该国领土')
t=one(t,o,'    invoke-static {p0}, %sUi366;->countryPicker(I)Ljava/lang/Runnable;\n\n    move-result-object v4\n\n    const-string p0, "%s"\n\n    invoke-interface {v1, p0}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n\n    invoke-interface {v2, v4}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n'%(P,U('选择国家 · 外交行动（也可以在地图上点该国领土）')),'diplo')
t=t.replace('"%s"'%U(' ›"'[:-1]),'""') if False else t
wr('Vol340.smali',t); print('ok diplo picker')

# 6 删掉无用的申请贷款 / 偿还贷款按钮
t=rd('Menu_InGame_CivInfo_Stats_Decisions.smali')
for k in ('11','12'):
    o='    invoke-direct/range {v7 .. v16}, %sMenu_InGame_CivInfo_Stats_Decisions$%s;-><init>(%sMenu_InGame_CivInfo_Stats_Decisions;ILjava/lang/String;IIIIIZ)V\n\n    invoke-virtual {v6, v3}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z\n'%(P,k,P)
    t=one(t,o,'    invoke-direct/range {v7 .. v16}, %sMenu_InGame_CivInfo_Stats_Decisions$%s;-><init>(%sMenu_InGame_CivInfo_Stats_Decisions;ILjava/lang/String;IIIIIZ)V\n'%(P,k,P),'loan'+k)
wr('Menu_InGame_CivInfo_Stats_Decisions.smali',t); print('ok loans removed')

# 7 建设页说明
t=rd('IndustryRules.smali')
for a,c in [('民工：剩余 ','民用工厂（民工）：空闲 '),(' / 有效 ',' / 可用 '),('\\n军工：有效 ','\\n军用工厂（军工）：可用 '),
            ('\\n消费品：','\\n消费品：'),(' 民工\\n施工：',' 民工\\n正在施工：'),(' · 修复：',' 项 · 正在修复：')]:
    pa='"%s'%U(a).replace('\\\\n','\\n') if False else None
    sa=U(a.replace('\\n','\n')).replace('\n','\\n'); sc=U(c.replace('\\n','\n')).replace('\n','\\n')
    if sa==sc: continue
    t=one(t,'"%s'%sa if a.startswith(' ') or a.startswith('\\n') else '"%s'%sa,'"%s'%sc,a)
o=U('%\n占领区产能：40%').replace('\n','\\n')
expl='%\n占领区产能：40%\n—— 这一页在说什么 ——\n民工：扣掉消费品占用后“空闲”的民用工厂，负责盖新工厂、修复被破坏的建筑；空闲越多，建得越快。\n军工：生产装备，在“生产”里安排生产线。\n船坞：造军舰和运输船。\n消费品：维持民生要占用一部分民工，经济法案越偏战时占用越少。\n要盖什么，点上面的“建造列表”。'
t=one(t,'"%s"'%o,'"%s"'%U(expl).replace('\n','\\n'),'expl')
wr('IndustryRules.smali',t); print('ok industry text')

# 8 主菜单（钢铁雄心4式）
t=rd('Menu_Main.smali')
i=t.index('.method protected constructor <init>()V'); j=t.index('.end method',i); b=t[i:j]
n=b.count('sput-boolean v0, %sMenu_Main;->RATE_THE_GAME:Z'%P); assert n==1,n
b=b.replace('sput-boolean v0, %sMenu_Main;->RATE_THE_GAME:Z'%P,'sput-boolean v10, %sMenu_Main;->RATE_THE_GAME:Z'%P)
o='    invoke-virtual/range {p0 .. p0}, %sMenu_Main;->updateLanguage()V\n'%P
b=one(b,o,'    invoke-static/range {p0 .. p0}, %sMain366;->layout(%sMenu_Main;)V\n\n'%(P,P)+o,'mainlayout')
t=t[:i]+b+t[j:]
i=t.index('.method protected final updateLanguage()V'); j=t.index('.end method',i); b=t[i:j]
k=b.rindex('    return-void')
b=b[:k]+'    invoke-static {p0}, %sMain366;->labels(%sMenu_Main;)V\n\n'%(P,P)+b[k:]
t=t[:i]+b+t[j:]
wr('Menu_Main.smali',t); print('ok main menu')
