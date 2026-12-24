"""v323：钢铁雄心4式贸易界面 + 自动贸易（默认开）。在 patch322 之后运行。"""
import os, sys
ROOT = os.path.join(sys.argv[1], 'age/of/civilizations2/jakowski/lukasz')
P = 'Lage/of/civilizations2/jakowski/lukasz/'
def path(c): return os.path.join(ROOT, c + '.smali')
def rep(cls, old, new, count=1):
    s = open(path(cls), encoding='utf-8').read()
    n = s.count(old); assert n == count, (cls, n, old[:100])
    open(path(cls), 'w', encoding='utf-8').write(s.replace(old, new)); print('%s: %d x %s' % (cls, n, old.strip().splitlines()[0][:80]))

# 国家新增“手动贸易”开关；旧档和新档默认 false = 自动贸易开
rep('IndustryRules$Country', '.field tradeIdentity:Ljava/lang/String;', '.field tradeIdentity:Ljava/lang/String;\n\n.field tradeManual323:Z')

# 打开贸易时进入新界面
s = open(path('CampaignTrade'), encoding='utf-8').read()
head = '.method static open(%sIndustryUi$Panel;)V' % P
i = s.index(head); j = s.index('.end method', i)
body = s[i:j]
old = 'invoke-virtual {v0}, %sCampaignTrade$Desk;->overview()V' % P
assert body.count(old) == 1
body = body.replace(old, 'invoke-static {v0}, %sTrade323;->main(%sCampaignTrade$Desk;)V' % (P, P))
open(path('CampaignTrade'), 'w', encoding='utf-8').write(s[:i] + body + s[j:]); print('CampaignTrade.open(Panel) -> Trade323.main')

# 自动贸易：玩家国家按电脑方式自动购买
rep('CampaignTrade$Market',
    '    invoke-static {v6}, %sCountryControl;->player(I)I\n\n    move-result v7\n' % P,
    '    invoke-static {v6}, %sCountryControl;->player(I)I\n\n    move-result v7\n\n    invoke-static {v6, v7}, %sTrade323;->control(II)I\n\n    move-result v7\n' % (P, P))

# 给 Trade323 用的访问入口
s = open(path('CampaignTrade'), encoding='utf-8').read().rstrip('\n')
s += '''

.method static current323(I)%sCampaignTrade$Result;
    .registers 1
    invoke-static {p0}, %sCampaignTrade;->current(I)%sCampaignTrade$Result;
    move-result-object p0
    return-object p0
.end method
''' % (P, P, P)
open(path('CampaignTrade'), 'w', encoding='utf-8').write(s); print('CampaignTrade.current323 bridge')

# ================= v324 =================
rep('IndustryRules$Country', '.field tradeManual323:Z', '.field tradeManual323:Z\n\n.field tradeNoAuto324:I')

# Desk：给新界面调用的加减批数入口
s = open(path('CampaignTrade$Desk'), encoding='utf-8').read().rstrip('\n')
s += '''

.method setQuantity323(ILjava/lang/String;IILjava/lang/Runnable;)V
    .registers 6
    invoke-direct/range {p0 .. p5}, %sCampaignTrade$Desk;->setQuantity(ILjava/lang/String;IILjava/lang/Runnable;)V
    return-void
.end method
''' % P
open(path('CampaignTrade$Desk'), 'w', encoding='utf-8').write(s); print('Desk.setQuantity323 bridge')

# 自动购买按资源开关
rep('CampaignTrade$Market',
    '    invoke-direct {v8, v9, v0, v1}, %sCampaignTrade$Market;->sellers(IIZ)Ljava/util/List;\n\n    move-result-object v1\n' % P,
    '    invoke-direct {v8, v9, v0, v1}, %sCampaignTrade$Market;->sellers(IIZ)Ljava/util/List;\n\n    move-result-object v1\n\n    invoke-static {v9, v0, v1}, %sTrade323;->offers(IILjava/util/List;)Ljava/util/List;\n\n    move-result-object v1\n' % (P, P))

# 出口上限：surplus 外包一层
rep('CampaignTrade$Market', '.method surplus(II)I\n', '.method surplusRaw324(II)I\n')
s = open(path('CampaignTrade$Market'), encoding='utf-8').read().rstrip('\n')
s += '''

.method surplus(II)I
    .registers 5
    invoke-virtual {p0, p1, p2}, %sCampaignTrade$Market;->surplusRaw324(II)I
    move-result v0
    invoke-static {p0, p1, p2, v0}, %sTrade323;->capExport(%sCampaignTrade$Market;III)I
    move-result v0
    return v0
.end method
''' % (P, P, P)
open(path('CampaignTrade$Market'), 'w', encoding='utf-8').write(s); print('Market.surplus export cap')

# 顶栏人力简写
rep('ManpowerSupport$ManpowerTop', 'invoke-static {v1, v2}, %sManpowerSupport;->fmt(J)Ljava/lang/String;' % P,
    'invoke-static {v1, v2}, %sRes322;->compact(J)Ljava/lang/String;' % P)

# 科研槽上限 4 -> 5
s = open(path('PolicyFixes'), encoding='utf-8').read()
i = s.index('.method static researchSlots('); j = s.index('.end method', i); body = s[i:j]
assert body.count('const/4 v0, 0x4\n') == 1
open(path('PolicyFixes'), 'w', encoding='utf-8').write(s[:i] + body.replace('const/4 v0, 0x4\n', 'const/4 v0, 0x5\n') + s[j:]); print('PolicyFixes slots 5')
s = open(path('Research'), encoding='utf-8').read()
i = s.index('.method static write(Ljava/lang/String;ID)V'); j = s.index('.end method', i); body = s[i:j]
assert body.count('const/4 p0, 0x4\n') == 1
s = s[:i] + body.replace('const/4 p0, 0x4\n', 'const/4 p0, 0x5\n') + s[j:]
assert s.count('const-wide/high16 v4, 0x4010000000000000L    # 4.0') == 1
s = s.replace('const-wide/high16 v4, 0x4010000000000000L    # 4.0', 'const-wide/high16 v4, 0x4014000000000000L    # 5.0')
open(path('Research'), 'w', encoding='utf-8').write(s); print('Research slots 5')
for cls in ['Research', 'EventData', 'EventDataUi$Panel']:
    s = open(path(cls), encoding='utf-8').read()
    n = s.count('1\\u20134')
    assert n >= 1, cls
    open(path(cls), 'w', encoding='utf-8').write(s.replace('1\\u20134', '1\\u20135')); print(cls, 'label 1-5 x', n)

# 资源分布图：[全部][◀][当前资源][▶] 在 6 种资源间切换
rep('ResourceMap', '    sget-object v0, %sResourceMap;->FILTERS:[Ljava/lang/String;\n\n    aget-object v0, v0, v14\n\n    :goto_168\n' % P,
    '    sget-object v0, %sResourceMap;->FILTERS:[Ljava/lang/String;\n\n    aget-object v0, v0, v14\n\n    invoke-static {v14, v0}, %sRes322;->hudLabel(ILjava/lang/String;)Ljava/lang/String;\n\n    move-result-object v0\n\n    :goto_168\n' % (P, P))
rep('ResourceMap', '    sget v0, %sResourceMap;->filter:I\n\n    add-int/2addr v0, v6\n\n    if-ne v0, v14, :cond_173\n' % P,
    '    sget v0, %sResourceMap;->filter:I\n\n    invoke-static {v0, v14}, %sRes322;->hudSel(II)Z\n\n    move-result v0\n\n    if-eqz v0, :cond_173\n' % (P, P))
rep('ResourceMap', '    sub-int/2addr p0, v1\n\n    sub-int/2addr p0, v4\n\n    sput p0, %sResourceMap;->filter:I\n' % P,
    '    sget v0, %sResourceMap;->filter:I\n\n    invoke-static {p0, v0}, %sRes322;->hudFilter(II)I\n\n    move-result p0\n\n    sput p0, %sResourceMap;->filter:I\n' % (P, P, P))

# ================= v325：左侧部门按钮改为钢铁雄心4式的左上横排 =================
s = open(path('MapRail'), encoding='utf-8').read()
i = s.index('.method static sync()V'); j = s.index('.end method', i); body = s[i:j]
assert body.count('    if-gez v10, :cond_f0\n') == 1
body = body.replace('    if-gez v10, :cond_f0\n', '    nop\n')
open(path('MapRail'), 'w', encoding='utf-8').write(s[:i] + body + s[j:]); print('MapRail: always horizontal')

# v326 的右上角“新的回合”已撤销（v326d）：游戏卡住，且用户要求放回右下角。

# ================= v326c：左上部门按钮改成和日期框一致的样式 =================
s = open(path('MapRail'), encoding='utf-8').read()
i = s.index('.method private paint('); j = s.index('.end method', i); body = s[i:j]
old = '%sArmyDesk;->box(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIILcom/badlogic/gdx/graphics/Color;Ljava/lang/String;)V' % P
assert body.count(old) == 2
body = body.replace(old, '%sEndTurn325;->tab(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIILcom/badlogic/gdx/graphics/Color;Ljava/lang/String;)V' % P)
s = s[:i] + body + s[j:]
old = '    :cond_174\n    const/16 v21, 0x0\n\n    move v8, v4\n'
assert s.count(old) == 1
s = s.replace(old, '    :cond_174\n    const/16 v21, 0x0\n\n    invoke-static {}, %sEndTurn325;->railHeight()I\n\n    move-result v8\n' % P)
open(path('MapRail'), 'w', encoding='utf-8').write(s); print('MapRail: tab style + height')

# ================= v327：船坞不再按“港口数×4+4”截断运转数（KR 船坞全部可用） =================
s = open(path('NavalIndustry'), encoding='utf-8').read()
for reg in ('p2', 'p1'):
    old = '    mul-int/lit8 %s, %s, 0x4\n\n    add-int/lit8 %s, %s, 0x4\n' % (reg, reg, reg, reg)
    assert s.count(old) == 1, reg
    s = s.replace(old, '    const %s, 0x7fffffff\n' % reg)
open(path('NavalIndustry'), 'w', encoding='utf-8').write(s); print('NavalIndustry.operationalDocks: no port cap')
