#!/usr/bin/env python3
"""v321 精确补丁：所有匹配先验证唯一，全部通过后再写入。"""
from pathlib import Path
import json,re,sys
L='Lage/of/civilizations2/jakowski/lukasz/'
root=Path(sys.argv[1])/'age/of/civilizations2/jakowski/lukasz'
files={}; changes=[]
def text(fn):
    if fn not in files:files[fn]=(root/(fn+'.smali')).read_text()
    return files[fn]
def one(s,old,new,label):
    count=s.count(old)
    if count!=1:raise SystemExit(f'{label}: 原文匹配 {count} 次，停止')
    changes.append(label);return s.replace(old,new,1)
def edit(fn,sig,func):
    s=text(fn); matches=list(re.finditer(r'^\.method [^\n]*'+re.escape(sig)+r'\n[\s\S]*?^\.end method',s,re.M))
    if len(matches)!=1:raise SystemExit(f'{fn}.{sig}: 方法匹配 {len(matches)} 次')
    m=matches[0]; new=func(m[0]);files[fn]=s[:m.start()]+new+s[m.end():]
def rep(fn,sig,old,new,label):edit(fn,sig,lambda s:one(s,old,new,label))
def head(fn,sig,code,label):
    def f(s):
        m=re.search(r'^    \.registers \d+\n',s,re.M);assert m
        return one(s,m[0],m[0]+'\n'+code+'\n',label)
    edit(fn,sig,f)
def field(fn,name,typ):
    s=text(fn);marker='# instance fields\n'
    block='.field '+name+':'+typ+'\n'
    if fn=='IndustryRules$Country' and typ=='Ljava/util/Map;':
        block+='    .annotation system Ldalvik/annotation/Signature;\n        value = {\n            \"Ljava/util/Map<\",\n            \"Ljava/lang/Long;\",\n            \"Ljava/lang/Integer;\",\n            \">;\"\n        }\n    .end annotation\n.end field\n'
    files[fn]=one(s,marker,marker+block+'\n',fn+'.'+name)
for n,t in [('openingFree321','Ljava/util/Map;'),('openingPrepaid321','Ljava/util/Map;'),('focusMigrated321','Z')]:field('IndustryRules$Country',n,t)
field('FocusTrees$Node','prereqAny321','Ljava/util/List;')
rep('ScenarioSetup','apply('+L+'Scenario_GameData;I'+L+'Civilization;)V',
    f'    invoke-static {{p0, p2}}, {L}IndustryRules;->apply({L}ScenarioSetup$Data;{L}Civilization;)V',
    f'    invoke-static {{p0, p2}}, {L}IndustryRules;->apply({L}ScenarioSetup$Data;{L}Civilization;)V\n\n    invoke-static {{p2}}, {L}Manpower321;->opening({L}Civilization;)V','新开局登记免扣')
def available(s):
    s=one(s,'    .registers 9','    .registers 11','available 增加 v8/v9；v6 保留国家')
    s=one(s,'    :cond_32\n','    :cond_32\n    move-object v6, p0\n','在 p0 被覆盖前保存国家')
    old='    move-result-wide v2\n\n    sub-long/2addr v0, v2'
    new=f'    move-result-wide v2\n\n    invoke-static {{v6, v2, v3}}, {L}Manpower321;->occupied({L}Civilization;J)J\n\n    move-result-wide v2\n\n    sub-long/2addr v0, v2'
    return one(s,old,new,'从占用中减免扣')
edit('ManpowerSupport','available('+L+'Civilization;)I',available)
head('ManpowerSupport','change('+L+'Civilization;J)V',f'    invoke-static {{p0}}, {L}Manpower321;->observe({L}Civilization;)V','招募收费前同步')
head('DivisionModel','disband('+L+'DivisionModel$State;J'+L+'DivisionModel$Resources;)V',f'    invoke-static {{p3}}, {L}Manpower321;->before({L}DivisionModel$Resources;)V','解散前同步')
old=f'''    iget p0, p1, {L}DivisionModel$Division;->men:I

    neg-int p0, p0

    int-to-long v0, p0

    invoke-interface {{p3, v0, v1}}, {L}DivisionModel$Resources;->manpower(J)V'''
rep('DivisionModel','disband('+L+'DivisionModel$State;J'+L+'DivisionModel$Resources;)V',old,f'    invoke-static {{p3, p1}}, {L}Manpower321;->disband({L}DivisionModel$Resources;{L}DivisionModel$Division;)V','解散仅退款已付人力')
head('DivisionModel','merge('+L+'DivisionModel$State;JJ'+L+'DivisionModel$Resources;)V',f'    invoke-static {{p5}}, {L}Manpower321;->before({L}DivisionModel$Resources;)V','合并前同步')
rep('DivisionModel','merge('+L+'DivisionModel$State;JJ'+L+'DivisionModel$Resources;)V',f'    iget-object p0, p0, {L}DivisionModel$State;->divisions:Ljava/util/List;',f'    invoke-static {{p5, p1, p2}}, {L}Manpower321;->merged({L}DivisionModel$Resources;{L}DivisionModel$Division;{L}DivisionModel$Division;)V\n\n    iget-object p0, p0, {L}DivisionModel$State;->divisions:Ljava/util/List;','成功合并转移记录')
head('DivisionModel','convertUnit201('+L+'DivisionModel$Division;'+L+'DivisionModel$Template;'+L+'DivisionModel$Resources;)V',f'    invoke-static/range {{p2 .. p2}}, {L}Manpower321;->before({L}DivisionModel$Resources;)V','改编前同步')
rep('Equipment','replenish('+L+'DivisionModel$Division;'+L+'DivisionModel$Resources;)V',f'    invoke-interface {{v1}}, {L}DivisionModel$Resources;->manpower()J',f'    invoke-static {{v1, v0}}, {L}Manpower321;->refillAvailable({L}DivisionModel$Resources;{L}DivisionModel$Division;)J','补员数量包含预扣额度')
rep('Equipment','replenish('+L+'DivisionModel$Division;'+L+'DivisionModel$Resources;)V',f'    invoke-interface {{v1, v5, v6}}, {L}DivisionModel$Resources;->manpower(J)V',f'    invoke-static {{v1, v0, v5, v6}}, {L}Manpower321;->refillCharge({L}DivisionModel$Resources;{L}DivisionModel$Division;J)V','补员抵扣预扣额度')
rep('DivisionRuntime','advance()V',f'    invoke-static {{}}, {L}PhaseSettlement;->advance()V',f'    invoke-static {{}}, {L}PhaseSettlement;->advance()V\n\n    invoke-static {{}}, {L}Manpower321;->cleanup()V','每回合清理')
head('NavalRules','ensureZones()V',f'    invoke-static {{}}, {L}Navy321;->applyCosts()V','统一应用造价')
def power(s):
    s=one(s,'    .registers 14','    .registers 16\n\n    move v12, p0','舰队战力 v12 保留国家')
    old=f'    sget-object v9, {L}NavalRules;->SHIP_POWER:[D\n\n    aget-wide v10, v9, v0'
    return one(s,old,f'    invoke-static {{v12, v0}}, {L}Navy321;->power(II)D\n\n    move-result-wide v10','唯一基础舰种战力读取点')
edit('NavalRules','fleetCombatPowerBeforeFuel230(I'+L+'NavalRules$Fleet;)D',power)
sig='dockStatus(I'+L+'NavalRules$SavedState;ZI)Ljava/lang/String;'
edit('NavalIndustry',sig,lambda s:one(s,sig,sig.replace('dockStatus','dockStatusBefore321'),'保留原船坞状态方法'))
files['NavalIndustry']+='\n'+f'''.method static {sig}
    .registers 5
    invoke-static {{p0, p1, p2, p3}}, {L}NavalIndustry;->dockStatusBefore321(I{L}NavalRules$SavedState;ZI)Ljava/lang/String;
    move-result-object v0
    invoke-static {{p0, v0}}, {L}Navy321;->status(ILjava/lang/String;)Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method
'''
for name in ['effects','labels']:
    rep('Research','<clinit>()V',f'    sput-object v0, {L}Research;->{name}:[Ljava/lang/String;',f'    invoke-static {{v0}}, {L}Research321;->{name}([Ljava/lang/String;)[Ljava/lang/String;\n\n    move-result-object v0\n\n    sput-object v0, {L}Research;->{name}:[Ljava/lang/String;', '扩展科研 '+name)
rep('Research','install(Ljava/util/List;)V','    .line 56\n    return-void',f'    .line 56\n    invoke-static {{}}, {L}Research321;->legacy()V\n\n    return-void','安装隐藏旧科技')
head('Research','eligible('+L+'Research$State;'+L+'Research$Project;)Z',f'''    invoke-static {{p1}}, {L}Research321;->hidden({L}Research$Project;)Z
    move-result v0
    if-eqz v0, :cond_visible321
    const/4 v0, 0x0
    return v0
    :cond_visible321''','拒绝新开隐藏科研')
def prior(s):
    pat=rf'    iget-object v4, v4, {re.escape(L)}Research\$Project;->n:{re.escape(L)}FocusTrees\$Node;\s+iget v4, v4, {re.escape(L)}FocusTrees\$Node;->row:I\s+iget-object v5, v2, {re.escape(L)}Research\$Project;->n:{re.escape(L)}FocusTrees\$Node;\s+iget v5, v5, {re.escape(L)}FocusTrees\$Node;->row:I\s+if-ge v4, v5, :cond_275'
    ms=list(re.finditer(pat,s));assert len(ms)==1,('科研前置',len(ms))
    return one(s,ms[0][0],f'    invoke-static {{v4, v2}}, {L}Research321;->prior({L}Research$Project;{L}Research$Project;)Z\n\n    move-result v4\n\n    if-eqz v4, :cond_275','舰种同行横向前置校验')
edit('Research','install(Ljava/util/List;)V',prior)
rep('Research','ai('+L+'Research$State;'+L+'Civilization;I)'+L+'Research$Project;',f'    const/16 v12, 0xb\n\n    if-ne v11, v12, :cond_7a',f'    const/16 v12, 0xd\n\n    if-ge v11, v12, :cond_79\n\n    const/16 v12, 0xb\n\n    if-ne v11, v12, :cond_7a','无港口电脑跳过新增海军科研')
rep('FocusTrees','loadFromJson(Ljava/lang/String;)V',f'    invoke-static {{v6, v5}}, {L}FocusResultText;->read({L}FocusTrees$Node;Ljava/util/Map;)V',f'    invoke-static {{v6, v5}}, {L}FocusResultText;->read({L}FocusTrees$Node;Ljava/util/Map;)V\n\n    invoke-static {{v6, v5}}, {L}Focus321;->read({L}FocusTrees$Node;Ljava/util/Map;)V','解析 OR 前置')
def canstart(s):
    start=s.index('    :cond_4d\n');end=s.index('    .line 317\n    :cond_6a',start)
    old=s[start:end]
    return one(s,old,f'''    :cond_4d
    iget-object p0, v1, {L}FocusTrees$CountryState;->completed:Ljava/util/Set;
    invoke-static {{p0, p1}}, {L}Focus321;->meets(Ljava/util/Set;{L}FocusTrees$Node;)Z
    move-result p0
    return p0

''','玩家与 AI 开始国策统一前置判断')
edit('FocusTrees','canStart(I'+L+'FocusTrees$Node;)Z',canstart)
# 进行中项目的校验，以及状态文字。
s=text('FocusTrees');old=f'    iget-object v7, v3, {L}FocusTrees$Node;->prereq:Ljava/util/List;\n\n    invoke-interface {{v6, v7}}, Ljava/util/Set;->containsAll(Ljava/util/Collection;)Z'
files['FocusTrees']=one(s,old,f'    invoke-static {{v6, v3}}, {L}Focus321;->meets(Ljava/util/Set;{L}FocusTrees$Node;)Z','进行中国策校验 OR 前置')
rep('FocusStatus','prefix(I'+L+'FocusTrees$Node;'+L+'FocusTrees$CountryState;)Ljava/lang/String;',f'    iget-object v1, p1, {L}FocusTrees$Node;->prereq:Ljava/util/List;\n\n    invoke-interface {{v0, v1}}, Ljava/util/Set;->containsAll(Ljava/util/Collection;)Z',f'    invoke-static {{v0, p1}}, {L}Focus321;->meets(Ljava/util/Set;{L}FocusTrees$Node;)Z','状态文字统一前置判断')
s=text('FocusTrees$Panel');old=f'    iget-object v2, v15, {L}FocusTrees$Node;->prereq:Ljava/util/List;';files['FocusTrees$Panel']=one(s,old,f'    invoke-static {{v15}}, {L}Focus321;->links({L}FocusTrees$Node;)Ljava/util/List;\n\n    move-result-object v2','绘制全部 OR 候选连线')
for sig in ['barycenter('+L+'FocusTrees$Node;Ljava/util/Map;)D','computeDepth('+L+'FocusTrees$Node;Ljava/util/Map;Ljava/util/Map;Ljava/util/Set;)I']:
    def layout(s):
        for reg in ['v0','p0']:
            old=f'    iget-object {reg}, p0, {L}FocusTrees$Node;->prereq:Ljava/util/List;'
            if old in s:s=one(s,old,f'    invoke-static {{p0}}, {L}Focus321;->links({L}FocusTrees$Node;)Ljava/util/List;\n\n    move-result-object {reg}','布局候选边 '+sig+' '+reg)
        return s
    edit('FocusTrees',sig,layout)
rep('GenericFocusRules','generic(ILjava/util/List;)Ljava/util/List;','    .line 102\n    if-eqz p1, :cond_82',f'''    .line 102
    invoke-static {{p0, p1}}, {L}Focus321;->generic(ILjava/util/List;)Ljava/util/List;
    move-result-object v0
    if-eqz v0, :cond_original321
    return-object v0
    :cond_original321
    if-eqz p1, :cond_82
''','旧清理前迁移 KR 通用树')
# 同步当前版本的内置回退；旧版树和非海军科技保持原数值。
assets=Path(__file__).resolve().parents[1]/'assets/frontline'
def config(name):
    return json.loads(re.sub(r'(?m)^\s*//[^\n]*','',(assets/name).read_text()))
new_focus=config('focuses.json')['trees']['any']
new_ship=[n for n in config('research.json')['projects'] if n.get('effect','').startswith('ship_')]
for fn in ['FocusTrees','ResearchDefaults','Research']:
    s=text(fn)
    for line in list(s.splitlines()):
        if len(line)<1000:continue
        quote=line.find('"')
        if quote<0:continue
        try:decoded=json.loads(line[quote:]); obj=json.loads(decoded)
        except (ValueError,TypeError):continue
        if fn=='FocusTrees' and 'trees' in obj and 'any' in obj['trees']:
            obj['trees']['any']=new_focus
        elif fn!='FocusTrees' and 'projects' in obj:
            obj['projects']=[n for n in obj['projects'] if n.get('id') not in ('plot','escorts','liaison')]+new_ship
        else:continue
        replacement=line[:quote]+json.dumps(json.dumps(obj,ensure_ascii=False,separators=(',',':')),ensure_ascii=True)
        s=one(s,line,replacement,'同步内置回退 '+fn+' '+line[:quote].strip())
    files[fn]=s
for fn,s in files.items():(root/(fn+'.smali')).write_text(s)
print(json.dumps({'patches':len(changes),'files':len(files),'changes':changes},ensure_ascii=False,indent=2))
