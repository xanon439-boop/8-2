#!/usr/bin/env python3
"""v292 smali 补丁：从 v291 原版 smali 复制到构建目录后逐项修改。
每一处替换都要求原文恰好出现一次，否则立即失败，不会静默跳过。"""
import os
import re
import shutil
import sys

SRC = sys.argv[1]      # v291 原版 smali 根目录
V290 = sys.argv[2]     # v290 原版 smali 根目录（恢复建筑按钮绘制）
OUT = sys.argv[3]      # 构建目录
PKG = 'age/of/civilizations2/jakowski/lukasz/'
L = 'Lage/of/civilizations2/jakowski/lukasz/'

if os.path.exists(OUT):
    shutil.rmtree(OUT)
shutil.copytree(SRC, OUT)

log = []


def path(name, root=OUT):
    return os.path.join(root, PKG + name + '.smali')


def read(name, root=OUT):
    with open(path(name, root), encoding='utf-8') as f:
        return f.read()


def write(name, text):
    with open(path(name), 'w', encoding='utf-8') as f:
        f.write(text)


def replace_once(name, old, new, note):
    text = read(name)
    n = text.count(old)
    if n != 1:
        raise SystemExit('补丁失败（%s）：%s 中匹配 %d 次' % (note, name, n))
    write(name, text.replace(old, new))
    log.append('%s: %s' % (name, note))


def method_span(text, header):
    start = text.find(header)
    if start < 0 or text.count(header) != 1:
        raise SystemExit('找不到唯一方法：' + header)
    end = text.index('.end method', start) + len('.end method')
    return start, end


def replace_method(name, header, body, note):
    text = read(name)
    s, e = method_span(text, header)
    write(name, text[:s] + body.rstrip('\n') + text[e:])
    log.append('%s: %s' % (name, note))


# ---------------------------------------------------------------- 删除 v291 辅助类（由 Java 重写）
for fn in os.listdir(os.path.join(OUT, PKG)):
    if fn == 'NoMoney291.smali' or fn.startswith('IndustrialPlan291'):
        os.remove(os.path.join(OUT, PKG, fn))
        log.append('删除旧辅助类 %s' % fn)

# ---------------------------------------------------------------- P1 AI 施工结算：修复后继续原生建筑、工厂、船坞
replace_once('IndustryRules',
    'invoke-static/range {v22 .. v28}, ' + L + 'AiFactoryRepair;->apply(ILjava/util/List;DD' + L + 'IndustryRules$Country;)V\n\n    return-void\n',
    'invoke-static/range {v22 .. v28}, ' + L + 'AiFactoryRepair;->apply(ILjava/util/List;DD' + L + 'IndustryRules$Country;)V\n\n'
    '    # v292：AI 只做了维修就 return，原生建筑、工厂、船坞从不推进。改为算出剩余维修额度后退出维修循环，继续后续施工。\n'
    '    iget-wide v12, v1, ' + L + 'IndustryRules$Country;->lastRepair:D\n\n'
    '    sub-double v12, v9, v12\n\n'
    '    const-wide/16 v6, 0x0\n\n'
    '    invoke-static {v6, v7, v12, v13}, Ljava/lang/Math;->max(DD)D\n\n'
    '    move-result-wide v12\n\n'
    '    const/4 v11, 0x2\n\n'
    '    const-wide/16 v7, 0x0\n\n'
    '    goto/16 :goto_34\n',
    'AI 施工结算不再在维修后提前返回')

# 确认 :goto_34 就是维修循环入口
t = read('IndustryRules')
s, e = method_span(t, '.method static work(ILjava/util/List;)V')
m = t[s:e]
i = m.index(':goto_34')
head = m[i:i + 200]
if 'const/4 v14, 0x2' not in head or 'move-wide v15, v7' not in head:
    raise SystemExit('work 方法结构与预期不符：:goto_34 不是维修循环入口')

# ---------------------------------------------------------------- P9 工业面板状态：AI 国家显示本回合规划
replace_once('IndustryRules',
    '.method static autoStatus(I)Ljava/lang/String;\n    .registers 6\n',
    '.method static autoStatus(I)Ljava/lang/String;\n    .registers 6\n\n'
    '    invoke-static {p0}, ' + L + 'IndustrialPlan291;->statusFor(I)Ljava/lang/String;\n\n'
    '    move-result-object v0\n\n'
    '    if-eqz v0, :status292_native\n\n'
    '    return-object v0\n\n'
    '    :status292_native\n',
    'autoStatus 先显示 AI 规划状态')

# ---------------------------------------------------------------- P2 部落 AI 不再按旧赤字记录弃省
replace_once('AI_Style',
    '.method protected final checkBalanceOfProvinces_Tribal(I)V\n    .registers 10\n',
    '.method protected final checkBalanceOfProvinces_Tribal(I)V\n    .registers 10\n\n'
    '    # v292：金钱已移除，旧的连续赤字记录不再作为弃省、释放附庸依据\n'
    '    return-void\n',
    '停用按赤字弃省')

# ---------------------------------------------------------------- P3 建筑按钮：恢复 v290 绘制（行动点、科技、施工时间、勾选），去掉金币分支
v290 = read('Button_Build', V290)
s, e = method_span(v290, '.method protected drawText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V')
draw = v290[s:e]
old = ('iget-object v0, p0, ' + L + 'Button_Build;->sCost:Ljava/lang/String;\n\n'
       '    invoke-virtual {v0}, Ljava/lang/String;->length()I\n\n'
       '    move-result v0\n\n'
       '    if-lez v0, :cond_365\n')
if draw.count(old) != 1:
    raise SystemExit('v290 drawText 中金币分支判断不唯一')
draw = draw.replace(old,
    '# v292：金钱已移除，不再进入“金币 + 行动点”分支，直接走行动点 / 勾选分支\n'
    '    goto/16 :cond_365\n')
replace_method('Button_Build', '.method protected drawText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V', draw,
               '恢复 v290 自定义绘制并去掉金币分支')

# ---------------------------------------------------------------- P4 长按说明：构造时过滤金币行
replace_once('MenuElement_Hover_v2',
    '            ">;)V"\n        }\n    .end annotation\n\n    invoke-direct {p0}, Ljava/lang/Object;-><init>()V\n',
    '            ">;)V"\n        }\n    .end annotation\n\n'
    '    invoke-static {p1}, ' + L + 'NoMoney291;->hover(Ljava/util/List;)Ljava/util/List;\n\n'
    '    move-result-object p1\n\n'
    '    invoke-direct {p0}, Ljava/lang/Object;-><init>()V\n',
    '悬浮说明过滤金币')

# ---------------------------------------------------------------- P5 让辅助类能读取悬浮说明元素（私有 → 包内）
for name, field in [('MenuElement_Hover_v2_Element2', 'lElements:Ljava/util/List;'),
                    ('MenuElement_Hover_v2_Element2', 'bImage:Z'),
                    ('MenuElement_Hover_v2_Element_Type_Image', 'iImageID:I'),
                    ('MenuElement_Hover_v2_Element_Type_Text', 'sText:Ljava/lang/String;')]:
    replace_once(name, '.field private ' + field, '.field ' + field, '字段改为包内可见 ' + field)

# ---------------------------------------------------------------- P6 League 等级改用工业实力
replace_method('Game_NextTurnUpdate', '.method protected final updateInflationPeakValue()V',
    '.method protected final updateInflationPeakValue()V\n'
    '    .registers 2\n\n'
    '    # v292：旧收入、行政成本不再每回合准备，League 改按工业实力计算；通胀提示随金钱一起退役\n'
    '    const-wide/16 v0, 0x1\n\n'
    '    sput-wide v0, ' + L + 'Game_NextTurnUpdate;->INFLATION_PEAK_VALUE:J\n\n'
    '    const/high16 v0, 0x3f800000    # 1.0f\n\n'
    '    sput v0, ' + L + 'Game_NextTurnUpdate;->LEAGUE_BUDGET:F\n\n'
    '    invoke-static {}, ' + L + 'NoMoney291;->league()V\n\n'
    '    return-void\n'
    '.end method\n',
    'League 改按工业实力')

# ---------------------------------------------------------------- P7 旧金钱条件按工业实力折算判定（参考钢铁雄心4以工厂衡量经济）
for name, negate, label in [
        ('Event_Conditions_Treasury', False, '\\u5de5\\u4e1a\\u5b9e\\u529b\\u6298\\u7b97 \\u2265 '),
        ('Event_Conditions_Treasury_Low', True, '\\u5de5\\u4e1a\\u5b9e\\u529b\\u6298\\u7b97 < ')]:
    replace_once(name,
        '.method protected outCondition()Z\n    .registers 3\n\n    const/4 v0, 0x1\n\n    return v0\n.end method',
        '.method protected outCondition()Z\n    .registers 3\n\n'
        '    # v292：旧金钱门槛改按工业实力折算（1 座工厂约 1000，1 人力约 4）\n'
        '    iget v0, p0, ' + L + name + ';->iCivID:I\n\n'
        '    iget v1, p0, ' + L + name + ';->iValue:I\n\n'
        '    invoke-static {v0, v1}, ' + L + 'NoMoney291;->treasuryAtLeast(II)Z\n\n'
        '    move-result v0\n\n'
        + ('    xor-int/lit8 v0, v0, 0x1\n\n' if negate else '') +
        '    return v0\n.end method',
        '旧金钱条件按工业实力折算')
    replace_method(name, '.method protected getConditionText()Ljava/lang/String;',
        '.method protected getConditionText()Ljava/lang/String;\n'
        '    .registers 3\n\n'
        '    new-instance v0, Ljava/lang/StringBuilder;\n\n'
        '    const-string v1, "' + label + '"\n\n'
        '    invoke-direct {v0, v1}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V\n\n'
        '    iget v1, p0, ' + L + name + ';->iValue:I\n\n'
        '    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;\n\n'
        '    const-string v1, "\\uff08\\u65e7\\u8d44\\u91d1\\u6761\\u4ef6\\uff1a1 \\u5ea7\\u5de5\\u5382\\u2248 1000\\uff09"\n\n'
        '    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;\n\n'
        '    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;\n\n'
        '    move-result-object v0\n\n'
        '    return-object v0\n'
        '.end method\n',
        '旧金钱条件说明文字')

# JSON 事件的 money 读数同样改为工业实力折算
replace_once('EventData',
    '    invoke-virtual {v0}, ' + L + 'Civilization;->getMoney()J\n',
    '    invoke-static {v0}, ' + L + 'NoMoney291;->aiCapacity(' + L + 'Civilization;)J\n',
    'JSON money 读数改为工业实力折算')

# ---------------------------------------------------------------- P10 人口、经济按剧本固定增速（不再由商品、投资预算决定）
for getter, helper in [('getSpendings_Goods', 'population'), ('getSpendings_Investments', 'economy')]:
    replace_method('Civilization', '.method public final ' + getter + '()F',
        '.method public final ' + getter + '()F\n'
        '    .registers 2\n\n'
        '    # v292：金钱移除后增速固定，由 assets/frontline/growth_rules.json 配置\n'
        '    invoke-static {p0}, ' + L + 'GrowthRules292;->' + helper + '(' + L + 'Civilization;)F\n\n'
        '    move-result v0\n\n'
        '    return v0\n'
        '.end method\n',
        getter + ' 改为固定增速')

# ---------------------------------------------------------------- P11 税率固定为默认 10%（税率滑条已移除，旧档里 AI 或玩家调高的税率不再增加叛乱风险）
replace_method('Civilization', '.method public final getTaxationLevel()F',
    '.method public final getTaxationLevel()F\n'
    '    .registers 2\n\n'
    '    # v293：金钱移除后税率没有收益，固定为默认 0.1\n'
    '    const v0, 0x3dcccccd    # 0.1f\n\n'
    '    return v0\n'
    '.end method\n',
    '税率固定为默认值')

# ---------------------------------------------------------------- P12 工业槽位按省份发展度（参考钢铁雄心4州类别）
replace_method('IndustryRules', '.method static defaultSlots(II)I',
    '.method static defaultSlots(II)I\n'
    '    .registers 2\n\n'
    '    # v294：槽位由省份发展度决定，首都另加\n'
    '    invoke-static {p0, p1}, ' + L + 'SlotRules292;->defaultSlots(II)I\n\n'
    '    move-result p0\n\n'
    '    return p0\n'
    '.end method\n',
    '默认槽位按发展度')
replace_once('IndustryRules$Site', '.field slots:I', '.field slots:I\n\n.field slotBase292:I', 'Site 新增发展度槽位基准字段')

# ---------------------------------------------------------------- P13 和谈点数改称“战争贡献”（点数本来就按战争参与度分配，不是钢铁雄心4的胜利点）
replace_once('Button_PeaceTreaty_VicPoints',
    '    sget-object v0, ' + L + 'CFG;->langManager:' + L + 'LanguageManager;\n\n'
    '    const-string v1, "VictoryPoints"\n\n'
    '    invoke-virtual {v0, v1}, ' + L + 'LanguageManager;->get(Ljava/lang/String;)Ljava/lang/String;\n\n'
    '    move-result-object v0\n',
    '    const-string v0, "\\u6218\\u4e89\\u8d21\\u732e"\n',
    '和谈点数标签改为战争贡献')

# ---------------------------------------------------------------- P14 将领经验与升级
replace_once('IndustryRules$Country', '.field industrialPlan291:', '.field generalXp292:Ljava/util/HashMap;\n\n.field industrialPlan291:', 'Country 新增将领经验字段')
replace_once('DivisionCombat',
    L + 'Generals;->combatMultiplier(I' + L + 'DivisionModel$Division;Z)D',
    L + 'GeneralXp292;->combat(I' + L + 'DivisionModel$Division;Z)D',
    '战斗结算计入将领经验与等级加成')
t = read('BattlePlans')
old = L + 'Generals;->summary(' + L + 'BattlePlans$Plan;)Ljava/lang/String;'
if t.count(old) != 2:
    raise SystemExit('BattlePlans 中将领摘要调用不是 2 处')
write('BattlePlans', t.replace(old, L + 'GeneralXp292;->summary(' + L + 'BattlePlans$Plan;)Ljava/lang/String;'))
log.append('BattlePlans: 将领摘要显示等级、经验和特质')

# ---------------------------------------------------------------- P15 附庸自治度：停用原版随机独立倾向，改由 Autonomy292 每回合计算
t = read('AI_Style')
hdr = '.method protected final updateLiberityDesire(I)V\n'
i = t.index(hdr)
j = t.index('\n', t.index('.registers', i)) + 1
write('AI_Style', t[:j] + '\n    # v296：自治度改由 Autonomy292 统一计算\n    return-void\n' + t[j:])
log.append('AI_Style: 停用原版随机独立倾向')

# ---------------------------------------------------------------- P16 工厂施工倍率可配置（v289 的 4 过快，v298 默认 1.5）
replace_method('ConstructionCalendar', '.method private static industrialRate(D)D',
    '.method private static industrialRate(D)D\n'
    '    .registers 4\n\n'
    '    # v298：倍率读取 growth_rules.json 的 factoryBuildRate，默认 1.5\n'
    '    invoke-static {}, ' + L + 'GrowthRules292;->factoryBuildRate()D\n\n'
    '    move-result-wide v0\n\n'
    '    mul-double/2addr p0, v0\n\n'
    '    return-wide p0\n'
    '.end method\n',
    '施工倍率改为可配置')

# ---------------------------------------------------------------- P8 兼容过滤不再删除金钱条件（字面判定代替删除）
text = read('LegacyEventRepair')
hdr = '.method private static retired(' + L + 'Event_Conditions;)Z'
s, e = method_span(text, hdr)
body = text[s:e]
old = ('    invoke-static {p0}, ' + L + 'NoMoney291;->moneyCondition(' + L + 'Event_Conditions;)Z\n\n'
       '    move-result v0\n\n'
       '    if-eqz v0, :cond_8\n\n'
       '    const/4 v0, 0x1\n\n'
       '    return v0\n\n'
       '    :cond_8\n')
if body.count(old) != 1:
    # 带调试信息的版本可能有 .line，改用正则
    pat = re.compile(r'(\.registers \d+\n)(.*?)(\n    :cond_8\n)', re.S)
    mm = pat.search(body)
    if not mm or 'moneyCondition' not in mm.group(2):
        raise SystemExit('LegacyEventRepair.retired 结构与预期不符')
    body = body[:mm.start(2)] + '\n    # v292：金钱条件不再删除，按工业实力折算判定\n' + body[mm.end(2):]
else:
    body = body.replace(old, '    # v292：金钱条件不再删除，按工业实力折算判定\n    :cond_8\n')
write('LegacyEventRepair', text[:s] + body + text[e:])
log.append('LegacyEventRepair: 金钱条件不再从触发组中删除')


# ================================================================ v300
# ---------------------------------------------------------------- T1 贸易：陆路每批固定 1 民工（原为按跨境次数 1~3）
replace_method('CampaignTrade$Market', '.method private labor(IILage/of/civilizations2/jakowski/lukasz/TradeRoutes$Route;)I',
    '.method private labor(IILage/of/civilizations2/jakowski/lukasz/TradeRoutes$Route;)I\n'
    '    .registers 4\n\n'
    '    # v300：参照钢铁雄心4，每批（8 单位）原料固定花费 1 民工，陆路不再按距离加价；\n'
    '    # 原来远距离陆路最多 3 倍，比海运还贵，而自动路线又优先陆路。\n'
    '    const/4 v0, 0x1\n\n'
    '    return v0\n'
    '.end method', '陆路贸易每批固定 1 民工')

# ---------------------------------------------------------------- L1 陆战：取消“从首都出发进攻”的攻击加成
replace_once('Game_Action',
    '    const v2, 0x3ee66666    # 0.45f\n\n    add-float/2addr v0, v2\n',
    '    # v300：取消从首都省份出发进攻 +45% 的原版加成（钢铁雄心4没有此规则）\n',
    '取消首都出发进攻 +45%')
replace_once('Game_Action',
    '    const v3, 0x3f8ccccd    # 1.1f\n\n    mul-float/2addr v0, v3\n\n    :goto_a9\n',
    '    # v300：取消从首都省份出发进攻 ×1.1 的原版加成\n\n    :goto_a9\n',
    '取消首都出发进攻 ×1.1')

# ---------------------------------------------------------------- L2 AI 战前估算计入将领等级（不加经验）
for name in ('ArmyAutomation', 'BattleLineRepair'):
    replace_once(name, L + 'Generals;->combatMultiplier(I' + L + 'DivisionModel$Division;Z)D',
                 L + 'GeneralXp292;->estimate(I' + L + 'DivisionModel$Division;Z)D',
                 'AI 估算计入将领等级')

# ---------------------------------------------------------------- N1 海战：命中目标按掩护率加权
replace_once('SeaBattle',
    '    sget-object v8, ' + L + 'SeaBattle;->dice:Ljava/util/Random;\n\n'
    '    invoke-virtual/range {p0 .. p0}, ' + L + 'NavalRules$Fleet;->total()I\n\n'
    '    move-result v9\n\n'
    '    invoke-virtual {v8, v9}, Ljava/util/Random;->nextInt(I)I\n\n'
    '    move-result v8\n',
    '    # v300：命中目标按舰种加权，驱逐/巡洋掩护战列舰，潜艇较难命中\n'
    '    iget-object v8, v0, ' + L + 'NavalRules$Fleet;->ships:[I\n\n'
    '    sget-object v9, ' + L + 'SeaBattle;->dice:Ljava/util/Random;\n\n'
    '    invoke-static {v8, v9}, ' + L + 'NavalFire300;->pick([ILjava/util/Random;)I\n\n'
    '    move-result v8\n',
    '海战命中按掩护加权')

# ---------------------------------------------------------------- I1 玩家同时自动民工、军工时按两阶段排单
replace_once('IndustryRules',
    '    iget v5, v0, ' + L + 'IndustryRules$Country;->autoNext:I\n\n    and-int/2addr v5, v3\n',
    '    # v300：不再严格轮流，按 AI 相同的两阶段规则选择\n'
    '    invoke-static {p0}, ' + L + 'IndustrialPlan291;->playerNext(I)I\n\n'
    '    move-result v5\n',
    '玩家自动建造按两阶段规则')


# ---------------------------------------------------------------- N2 海军母港：被打退保留任务，整修后自动返回
F = L + 'NavalRules$Fleet;'
SS = L + 'NavalRules$SavedState;'
replace_method('SeaBattle', '.method static retreat(II' + F + ')Z',
    '.method static retreat(II' + F + ')Z\n'
    '    .registers 4\n\n'
    '    # v300：撤回母港时保留区域任务（NavalHome300）\n'
    '    invoke-static {p0, p1, p2}, ' + L + 'NavalHome300;->retreat(II' + F + ')Z\n\n'
    '    move-result v0\n\n'
    '    return v0\n'
    '.end method', '撤退保留任务')
replace_method('NavalOperations', '.method static arrived(I' + SS + F + ')V',
    '.method static arrived(I' + SS + F + ')V\n'
    '    .registers 3\n\n'
    '    # v300：任务保留的舰队返港后只写说明，不再记成“警戒撤离”\n'
    '    invoke-static {p0, p1, p2}, ' + L + 'NavalHome300;->arrived(I' + SS + F + ')V\n\n'
    '    return-void\n'
    '.end method', '返港保留任务')
replace_once('SeaAreas',
    '    invoke-static {p0, p1, v1}, ' + L + 'NavalOperations;->unavailable(I' + SS + F + ')V\n',
    '    invoke-static {p0, p1, v1}, ' + L + 'NavalHome300;->unavailable(I' + SS + F + ')V\n',
    '港内整修后自动出港')
replace_once('SeaAreas',
    '.method static step(I' + SS + ')V\n    .registers 10\n',
    '.method static step(I' + SS + ')V\n    .registers 10\n\n'
    '    # v300：玩家新造舰船自动编入母港舰队\n'
    '    invoke-static {p0, p1}, ' + L + 'NavalHome300;->turn(I' + SS + ')V\n',
    '新舰自动编入')
replace_method('SeaAreas', '.method static describe(' + F + ')Ljava/lang/String;',
    '.method static describe(' + F + ')Ljava/lang/String;\n'
    '    .registers 2\n\n'
    '    # v300：所有任务类型显示原因与港内整修进度\n'
    '    invoke-static {p0}, ' + L + 'NavalHome300;->describe(' + F + ')Ljava/lang/String;\n\n'
    '    move-result-object v0\n\n'
    '    return-object v0\n'
    '.end method', '舰队状态说明')

# ---------------------------------------------------------------- N3 区域任务：选完任务类型直接开始
D = L + 'SeaAreas$Draft;'
replace_once('SeaAreas',
    '    :cond_f5\n    invoke-static {v0, v6}, ' + L + 'SeaAreas;->review(' + D + 'Z)V\n',
    '    :cond_f5\n    # v300：直接开始，失败时再打开核对页\n'
    '    invoke-static {v0}, ' + L + 'NavalHome300;->quickStart(' + D + ')V\n',
    '“核对并开始”直接开始')
replace_once('SeaAreas',
    '    iput p1, p0, ' + L + 'SeaAreas$Draft;->job:I\n\n'
    '    invoke-static {v0}, ' + L + 'CFG;->setRender_3(Z)V\n\n'
    '    :cond_19\n',
    '    iput p1, p0, ' + L + 'SeaAreas$Draft;->job:I\n\n'
    '    invoke-static {v0}, ' + L + 'CFG;->setRender_3(Z)V\n\n'
    '    # v300：选定任务类型后直接开始\n'
    '    invoke-static {p0}, ' + L + 'NavalHome300;->quickStart(' + D + ')V\n\n'
    '    :cond_19\n',
    '选任务后直接开始')

# ---------------------------------------------------------------- N4 地图舰队标记：点击范围至少 44dp
replace_once('FleetOverlay',
    '.method static box(IIIIII)V\n    .registers 9\n',
    '.method static box(IIIIII)V\n    .registers 9\n\n'
    '    # v300：标记太小时向四周扩大点击范围，至少约 44dp（与舰队指挥地图的容差相同）\n'
    '    invoke-static {}, ' + L + 'FrontRoster;->activity()Landroid/app/Activity;\n\n'
    '    move-result-object v0\n\n'
    '    if-eqz v0, :pad300_done\n\n'
    '    invoke-static {v0}, ' + L + 'FrontRoster;->touchSize(Landroid/app/Activity;)I\n\n'
    '    move-result v0\n\n'
    '    invoke-static {p4, p5}, Ljava/lang/Math;->min(II)I\n\n'
    '    move-result v1\n\n'
    '    sub-int/2addr v0, v1\n\n'
    '    add-int/lit8 v0, v0, 0x1\n\n'
    '    div-int/lit8 v0, v0, 0x2\n\n'
    '    if-lez v0, :pad300_done\n\n'
    '    sub-int/2addr p2, v0\n\n'
    '    sub-int/2addr p3, v0\n\n'
    '    add-int/2addr p4, v0\n\n'
    '    add-int/2addr p4, v0\n\n'
    '    add-int/2addr p5, v0\n\n'
    '    add-int/2addr p5, v0\n\n'
    '    :pad300_done\n',
    '舰队标记点击范围扩大')


# ================================================================ v302 陆军
PLAN = L + 'BattlePlans$Plan;'
# ---------------------------------------------------------------- A1 画前线：单点敌国领土 = 预览与该国的整段边境（钢铁雄心4画法）
replace_once('ArmyDesk',
    '    :cond_114\n'
    '    invoke-static {v0}, ' + L + 'ArmyDesk;->traceBorder(I)V\n',
    '    :cond_114\n'
    '    invoke-static {v0}, ' + L + 'ArmyDesk;->traceBorder(I)V\n\n'
    '    # v303：第一下点在敌国领土上时，直接预览与该国的整段边境；继续拖动则只取拖过的一段\n'
    '    invoke-static {v1}, ' + L + 'LandFront300;->tapEnemy(I)V\n',
    '点敌国预览整段边境')
# ---------------------------------------------------------------- A2 拿下目标线后转为守备新边境，不再停用
replace_once('BattlePlans',
    '    if-eqz v1, :cond_ad\n\n'
    '    .line 319\n'
    '    iget-boolean v1, v7, ' + PLAN + '->enabled:Z\n',
    '    if-eqz v1, :cond_ad\n\n'
    '    # v302：拿下目标线后转为守备，前线移到新边境\n'
    '    invoke-static {v0, v7}, ' + L + 'LandFront300;->reached(I' + PLAN + ')Z\n\n'
    '    move-result v1\n\n'
    '    if-eqz v1, :lf302_orig\n\n'
    '    return-void\n\n'
    '    :lf302_orig\n'
    '    .line 319\n'
    '    iget-boolean v1, v7, ' + PLAN + '->enabled:Z\n',
    '目标线达成转守备')


# ---------------------------------------------------------------- A3 点目的地直接移动（进攻仍需确认），可用“撤销”撤回
replace_once('LandMarch',
    '    const/4 v0, 0x0\n\n'
    '    invoke-static {v13, v12, v11, v0}, ' + L + 'OrderMenu;->show(Ljava/lang/String;Ljava/util/List;' + L + 'OrderMenu$Pick;Ljava/lang/Runnable;)V\n',
    '    const/4 v0, 0x0\n\n'
    '    # v302：目的地不是敌方省份时直接下令（相当于点“确认移动”）；进攻仍弹出确认与胜算提示\n'
    '    if-gtz v15, :lm302_confirm\n\n'
    '    const/4 v0, 0x1\n\n'
    '    invoke-interface {v11, v0}, ' + L + 'OrderMenu$Pick;->choose(I)V\n\n'
    '    return-void\n\n'
    '    :lm302_confirm\n'
    '    invoke-static {v13, v12, v11, v0}, ' + L + 'OrderMenu;->show(Ljava/lang/String;Ljava/util/List;' + L + 'OrderMenu$Pick;Ljava/lang/Runnable;)V\n',
    '点目的地直接移动')


# ================================================================ v304 手感
def replace_in_method(name, header, old, new, count, note):
    text = read(name)
    st, en = method_span(text, header)
    body = text[st:en]
    n = body.count(old)
    if n != count:
        raise SystemExit('补丁失败（%s）：%s 方法内匹配 %d 次，预期 %d' % (note, name, n, count))
    write(name, text[:st] + body.replace(old, new) + text[en:])
    log.append('%s: %s' % (name, note))

# ---------------------------------------------------------------- H1 画线草稿：剔除失效地块、刷新回合，不再整条作废
replace_once('ArmyDesk',
    '.method private static commit(Z)V\n    .registers 12\n',
    '.method private static commit(Z)V\n    .registers 12\n\n'
    '    # v304：草稿跨回合或部分地块失效时，剔除失效部分后继续保存\n'
    '    invoke-static {}, ' + L + 'Touch304;->repairDraft()V\n',
    '画线草稿自动修复')

# ---------------------------------------------------------------- H2 框选后点一下下令；非进攻不再确认
replace_once('FieldTouch',
    '    :cond_161\n    new-instance v6, Ljava/util/LinkedHashSet;\n',
    '    :cond_161\n'
    '    # v304：已选陆军时点一下目的地即下令（点本国师团所在省仍为改选）\n'
    '    invoke-static {}, ' + L + 'Touch304;->tapOrder()Z\n\n'
    '    move-result v0\n\n'
    '    if-eqz v0, :tap304_no\n\n'
    '    return v2\n\n'
    '    :tap304_no\n'
    '    new-instance v6, Ljava/util/LinkedHashSet;\n',
    '框选后点一下下令')
replace_once('FieldTouch',
    '    const-string v1, " \\u5e08 \\u00b7 \\u957f\\u6309\\u76ee\\u7684\\u5730\\u4e0b\\u4ee4\\uff0c\\u62d6\\u52a8\\u5e73\\u79fb"\n',
    '    const-string v1, " \\u5e08 \\u00b7 \\u70b9\\u4e24\\u4e0b\\u76ee\\u7684\\u5730\\u4e0b\\u4ee4\\uff0c\\u62d6\\u52a8\\u5e73\\u79fb"\n',
    '提示改为点目的地下令')
replace_once('FieldTouch',
    '    const-string p1, " \\u00b7 \\u957f\\u6309\\u76ee\\u7684\\u5730\\u4e0b\\u4ee4"\n',
    '    const-string p1, " \\u00b7 \\u70b9\\u76ee\\u7684\\u5730\\u4e0b\\u4ee4"\n',
    '提示改为点目的地下令')
replace_once('LandMarch',
    '    invoke-static {}, ' + L + 'FrontStatus;->moveBack()Ljava/lang/Runnable;\n\n'
    '    move-result-object p0\n\n'
    '    invoke-static {v10, v9, v11, p0}, ' + L + 'OrderMenu;->show(',
    '    # v304：目的地不是敌方省份时直接下令；进攻仍确认\n'
    '    if-gtz v6, :lmc304_confirm\n\n'
    '    const/4 p0, 0x1\n\n'
    '    invoke-interface {v11, p0}, ' + L + 'OrderMenu$Pick;->choose(I)V\n\n'
    '    return-void\n\n'
    '    :lmc304_confirm\n'
    '    invoke-static {}, ' + L + 'FrontStatus;->moveBack()Ljava/lang/Runnable;\n\n'
    '    move-result-object p0\n\n'
    '    invoke-static {v10, v9, v11, p0}, ' + L + 'OrderMenu;->show(',
    '地图点选移动不再确认')

# ---------------------------------------------------------------- H3 提醒栏：闲置师团、舰队待命、预备舰船
replace_once('Hoi4Hud',
    '    :goto_15f\n    return-object v0\n',
    '    :goto_15f\n'
    '    invoke-static {v0}, ' + L + 'Touch304;->extra(Ljava/util/List;)V\n\n'
    '    return-object v0\n',
    '提醒栏追加闲置项')

# ---------------------------------------------------------------- H4 海军：左下按钮“撤销任务”
TASK = L + 'SeaAreas$Task;'
WD = '    invoke-static {v0}, ' + L + 'SeaAreas;->withdrawn(' + SS + ')' + TASK + '\n'
replace_in_method('SeaAreas', '.method static draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V',
    WD, WD.replace(L + 'SeaAreas;->withdrawn(', L + 'NavalHome300;->slot0('), 2, '撤销任务按钮显示')
WDP = '    invoke-static {p0}, ' + L + 'SeaAreas;->withdrawn(' + SS + ')' + TASK + '\n'
replace_in_method('SeaAreas', '.method static button(II)I',
    WDP, WDP.replace(L + 'SeaAreas;->withdrawn(', L + 'NavalHome300;->slot0('), 1, '撤销任务按钮可点')
replace_in_method('SeaAreas', '.method static action(I)V',
    '    invoke-static {}, ' + L + 'SeaAreas;->redeploy()V\n',
    '    invoke-static {}, ' + L + 'NavalHome300;->slot0Action()V\n', 1, '撤销任务动作')
replace_method('SeaAreas', '.method static recoveryLabel(' + TASK + ')Ljava/lang/String;',
    '.method static recoveryLabel(' + TASK + ')Ljava/lang/String;\n'
    '    .registers 2\n\n'
    '    invoke-static {p0}, ' + L + 'NavalHome300;->recoveryLabel(' + TASK + ')Ljava/lang/String;\n\n'
    '    move-result-object v0\n\n'
    '    return-object v0\n'
    '.end method', '撤销任务标签')

# ---------------------------------------------------------------- H5 按钮文字统一：全军执行 → 全军进攻
replace_once('ArmyDesk',
    '    const-string p0, "\\u5168\\u519b\\u6267\\u884c"\n',
    '    const-string p0, "\\u5168\\u519b\\u8fdb\\u653b"\n',
    '全军执行改称全军进攻')


# ---------------------------------------------------------------- H6 国家统计页左侧空白：工业与军备概览
replace_in_method('SliderMenu', '.method protected final drawMenuElements(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V',
    '    :cond_47\n    return-void\n',
    '    :cond_47\n'
    '    # v304：预算面板空白处绘制工业与军备概览\n'
    '    invoke-static {p0, p1, p2, p3}, ' + L + 'Panel304;->draw(' + L + 'SliderMenu;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V\n\n'
    '    return-void\n', 1, '统计页工业概览')

# ---------------------------------------------------------------- H7 施工倍率可按国家设置
JOB = L + 'IndustryRules$Job;'
replace_method('ConstructionCalendar', '.method static industrialOutput(IDD)D',
    '.method static industrialOutput(IDD)D\n'
    '    .registers 7\n\n'
    '    # v304：倍率按国家读取（growth_rules.json 的 countries.*.factoryBuildRate，缺省为全局值）\n'
    '    invoke-static {p0, p1, p2, p3, p4}, ' + L + 'ConstructionCalendar;->output(IDD)D\n\n'
    '    move-result-wide v0\n\n'
    '    invoke-static {p0}, ' + L + 'GrowthRules292;->factoryBuildRate(I)D\n\n'
    '    move-result-wide v2\n\n'
    '    mul-double/2addr v0, v2\n\n'
    '    return-wide v0\n'
    '.end method', '施工倍率按国家（产出）')
replace_method('ConstructionCalendar', '.method static adjustFactoryOutput(D' + JOB + ')D',
    '.method static adjustFactoryOutput(D' + JOB + ')D\n'
    '    .registers 7\n\n'
    '    iget v0, p2, ' + JOB + '->kind:I\n\n'
    '    const/4 v1, 0x2\n\n'
    '    if-ge v0, v1, :cond_a304\n\n'
    '    iget v0, p2, ' + JOB + '->controller:I\n\n'
    '    invoke-static {v0}, ' + L + 'GrowthRules292;->factoryBuildRate(I)D\n\n'
    '    move-result-wide v0\n\n'
    '    mul-double/2addr p0, v0\n\n'
    '    :cond_a304\n'
    '    return-wide p0\n'
    '.end method', '施工倍率按国家（工程）')


# ---------------------------------------------------------------- C1 v306 建厂按钢铁雄心4：工程量、消费品、征兵惩罚、每项人数
replace_in_method('ConstructionCalendar', '.method static factoryWork()[D',
    '0x4074000000000000L    # 320.0', '0x406e000000000000L    # 240.0', 1,
    '军工工程量 320→240（钢铁雄心4 民工 10800 : 军工 7200）')
replace_in_method('NavalDockWorks', '.method private static fractionLeft(' + L + 'NavalRules$SavedState;I)D',
    'const-wide/high16 v0, 0x4074000000000000L    # 320.0', 'const-wide v0, 0x406aa00000000000L    # 213.0', 1,
    '船坞进度分母 213')
replace_in_method('NavalDockWorks', '.method static start(II)Ljava/lang/String;',
    'const-wide/high16 v9, 0x4074000000000000L    # 320.0', 'const-wide v9, 0x406aa00000000000L    # 213.0', 1,
    '船坞工程量 320→213（钢铁雄心4 船坞 6400）')
replace_in_method('IndustryRules', '.method static constructor <clinit>()V',
    '        0x3fd999999999999aL    # 0.4\n        0x3fd3333333333333L    # 0.3\n',
    '        0x3fd6666666666666L    # 0.35\n        0x3fd0000000000000L    # 0.25\n', 1,
    '消费品比例按钢铁雄心4：35/25/20/10%')
replace_in_method('ConscriptionRules', '.method static constructor <clinit>()V',
    '        0x3ca3d70a    # 0.02f\n        0x3d4ccccd    # 0.05f\n        0x3dcccccd    # 0.1f\n'
    '        0x3e19999a    # 0.15f\n        0x3e800000    # 0.25f\n        0x3eb33333    # 0.35f\n',
    '        0x0\n        0x0\n        0x0\n'
    '        0x3dcccccd    # 0.1f\n        0x3e99999a    # 0.3f\n        0x3ecccccd    # 0.4f\n', 1,
    '征兵施工/产出惩罚按钢铁雄心4：按需服役10%、全员30%、榨干40%')
replace_in_method('AiFactoryWork', '.method static assign(ILjava/util/List;)Z',
    'const-wide/high16 v11, 0x4024000000000000L    # 10.0', 'const-wide/high16 v11, 0x402e000000000000L    # 15.0', 1,
    'AI 每项工程最多 15 民工')


# ---------------------------------------------------------------- H8 v307 统计页加入内阁、决议卡片（点击转交 Panel307）
for _m in ('Menu_InGame_FlagAction_Bot_Left', 'Menu_InGame_FlagAction_Budget'):
    replace_in_method(_m, '.method protected actionElement(I)V',
        '    .registers 13\n\n    const/4 v0, 0x3\n',
        '    .registers 13\n\n'
        '    # v307：内阁、决议卡片\n'
        '    invoke-static {p0, p1}, ' + L + 'Panel307;->action(' + L + 'SliderMenu;I)Z\n\n'
        '    move-result v0\n\n'
        '    if-eqz v0, :p307_no\n\n'
        '    return-void\n\n'
        '    :p307_no\n'
        '    const/4 v0, 0x3\n', 1, '统计页卡片点击')


# ---------------------------------------------------------------- D1 v308 编制数值参照钢铁雄心4（炮兵、摩托化、装甲）
replace_in_method('DivisionModel', '.method static constructor <clinit>()V',
    '        0x400ae147ae147ae1L    # 3.36\n        0x3ff51eb851eb851fL    # 1.32\n        0x4010666666666666L    # 4.1\n',
    '        0x401c000000000000L    # 7.0\n        0x3ff199999999999aL    # 1.1\n        0x4012666666666666L    # 4.6\n', 1,
    '进攻：炮兵 3.36→7.0、摩托化 1.32→1.1、装甲 4.1→4.6')
replace_in_method('DivisionModel', '.method static constructor <clinit>()V',
    '        0x3fe3d70a3d70a3d7L    # 0.62\n        0x3ff428f5c28f5c29L    # 1.26\n',
    '        0x3ff3333333333333L    # 1.2\n        0x3ff6666666666666L    # 1.4\n', 1,
    '防御：炮兵 0.62→1.2、摩托化 1.26→1.4')
replace_in_method('DivisionModel', '.method static constructor <clinit>()V',
    '"\\u9632\\u7ebf\\u6740\\u4f24\\u706b\\u529b\\uff1b\\u9632\\u5fa1\\u5bf9\\u6b65\\u9a91\\u4eba\\u5458\\u6740\\u4f24\\u6781\\u9ad8\\uff0c\\u4f46\\u5bf9\\u88c5\\u7532\\u6536\\u6548\\u751a\\u5fae\\uff0c\\u9700\\u63a9\\u62a4"', '"\\u8fdb\\u653b\\u4e3b\\u706b\\u529b\\uff1b\\u5927\\u5e45\\u63d0\\u9ad8\\u8fdb\\u653b\\u4e0e\\u6740\\u4f24\\uff0c\\u9632\\u5fa1\\u5f31\\uff0c\\u9700\\u6b65\\u5175\\u63a9\\u62a4"', 1, '炮兵说明')
replace_in_method('CombatWidth', '.method static constructor <clinit>()V',
    'filled-new-array {v0, v0, v1, v0, v1}, [I', 'filled-new-array {v0, v0, v1, v0, v0}, [I', 1,
    '装甲营战宽 3→2（钢铁雄心4）')


# ---------------------------------------------------------------- D2 v308 编制编辑器：放入空格后自动选下一个空格
_P = L + 'DivisionUi$Panel;'
_T = L + 'DivisionModel$Template;'
replace_in_method('TemplateSlotUi', '.method static synthetic lambda$0(' + _P + _T + 'ZIIZ)V',
    'invoke-virtual {p1, p3, v0}, ' + _T + '->setSupport(II)V',
    'invoke-static {p0, p1, p3, v0}, ' + L + 'TemplateFill308;->support(' + _P + _T + 'II)V', 1, '支援连连续填格')
replace_in_method('TemplateSlotUi', '.method static synthetic lambda$0(' + _P + _T + 'ZIIZ)V',
    'invoke-static {p1, p3, p4}, ' + L + 'TemplateSpecialties;->setLine(' + _T + 'II)V',
    'invoke-static {p0, p1, p3, p4}, ' + L + 'TemplateFill308;->line(' + _P + _T + 'II)V', 1, '主战营连续填格')


# ---------------------------------------------------------------- P1 v309 生产页：全投/清零、最缺标记、分配报告
_PB = L + 'ProductionBoard'
_IP = L + 'IndustryUi$Panel;'
_DP = L + 'DivisionUi$Panel;'
replace_in_method('ProductionBoard', '.method private static row(',
    '    :cond_1de\n',
    '    :cond_1de\n'
    '    move-object v6, v0\n\n'
    '    move-object/from16 v7, p11\n\n'
    '    move/from16 v8, p5\n\n'
    '    move/from16 v9, p7\n\n'
    '    move/from16 v10, p8\n\n'
    '    move v11, v12\n\n'
    '    invoke-static/range {v6 .. v11}, ' + L + 'Prod309;->quick(' + _IP + _PB + '$Allocation;IIZI)V\n\n', 1, '生产线全投/清零按钮')
replace_in_method('ProductionBoard', '.method private static row(',
    '    sub-int v7, v1, v18\n',
    '    sub-int v7, v1, v18\n\n'
    '    invoke-static {}, ' + L + 'Prod309;->reserve()I\n\n'
    '    move-result v1\n\n'
    '    sub-int/2addr v7, v1\n', 1, '“已分配”行让出按钮位置')
replace_in_method('ProductionBoard', '.method static land(',
    '    aget-object v1, v1, v4\n',
    '    aget-object v1, v1, v4\n\n'
    '    move-object/from16 v6, p3\n\n'
    '    invoke-static {v1, v6, v4}, ' + L + 'Prod309;->title(Ljava/lang/String;[[DI)Ljava/lang/String;\n\n'
    '    move-result-object v1\n', 1, '最缺生产线标记')
replace_method('ProductionLines$3', '.method public run()V',
    '.method public run()V\n'
    '    .registers 3\n\n'
    '    iget-object v0, p0, ' + L + 'ProductionLines$3;->val$p:' + _IP + '\n\n'
    '    iget-object v1, p0, ' + L + 'ProductionLines$3;->val$country:' + L + 'IndustryRules$Country;\n\n'
    '    invoke-static {v0, v1}, ' + L + 'Prod309;->autoOnce(' + _IP + L + 'IndustryRules$Country;)V\n\n'
    '    return-void\n'
    '.end method', '一键分配后报告各线增减')


# ---------------------------------------------------------------- A4 v310 电脑编制：和平时进攻防御各半、补支援连
_TM = L + 'DivisionModel$Template;'
replace_in_method('DivisionAi', '.method static template(II)' + _TM,
    '    const-wide v24, 0x3fe3333333333333L    # 0.6\n\n'
    '    const/4 v1, 0x0\n\n'
    '    invoke-virtual {v0, v1}, ' + _TM + '->modifier(Z)D\n\n'
    '    move-result-wide v26\n\n'
    '    mul-double v26, v26, v24\n\n'
    '    const-wide v24, 0x3fd999999999999aL    # 0.4\n\n'
    '    add-double v24, v26, v24\n',
    '    const/4 v1, 0x0\n\n'
    '    invoke-static {v0}, ' + L + 'Ai310;->peace(' + _TM + ')D\n\n'
    '    move-result-wide v24\n', 1, '和平时编制评分进攻防御各半')
replace_in_method('DivisionAi', '.method static prepare(I)V',
    'DivisionAi;->add(' + L + 'DivisionModel$State;Ljava/lang/String;[I)V\n\n    return-void\n',
    'DivisionAi;->add(' + L + 'DivisionModel$State;Ljava/lang/String;[I)V\n\n'
    '    invoke-static {p0}, ' + L + 'Ai310;->upgrade(' + L + 'DivisionModel$State;)V\n\n    return-void\n', 1, '电脑编制补支援连')


# ---------------------------------------------------------------- A5 v311 电脑：进攻点数、炮兵科研权重
replace_in_method('ArmyStrategy', '.method static build(I)' + L + 'ArmyStrategy$Plan;',
    '    iput v5, v1, ' + L + 'ArmyStrategy$Plan;->budget:I\n',
    '    invoke-static {v0, v5}, ' + L + 'Ai311;->budget(II)I\n\n'
    '    move-result v5\n\n'
    '    iput v5, v1, ' + L + 'ArmyStrategy$Plan;->budget:I\n', 1, '电脑进攻点数随师数与战线增加')
replace_in_method('Research', '.method static ai(',
    '    :cond_90\n    iget v11, v10, ' + L + 'Research$Project;->kind:I\n\n    if-nez v11, :cond_9a\n',
    '    :cond_90\n    iget v11, v10, ' + L + 'Research$Project;->kind:I\n\n    const/4 v12, 0x1\n\n    if-gt v11, v12, :cond_9a\n', 1,
    '电脑科研：炮兵科技与步兵同权重')


# ---------------------------------------------------------------- S1 v312 补给不再看省份经济
replace_in_method('SupplyNetwork', '.method private static footprints(',
    '    invoke-virtual {v3}, ' + L + 'Province;->getEconomy()I\n\n'
    '    move-result v5\n\n'
    '    int-to-double v5, v5\n\n'
    '    invoke-virtual {v3}, ' + L + 'Province;->getDevelopmentLevel()F\n\n'
    '    move-result v7\n\n'
    '    float-to-double v7, v7\n\n'
    '    mul-double/2addr v5, v7\n',
    '    invoke-static {v3}, ' + L + 'Supply312;->local(' + L + 'Province;)D\n\n'
    '    move-result-wide v5\n', 1, '各省本地补给取世界平均，不看经济')


# ---------------------------------------------------------------- W1 v313 禁战期内事件、国策仍可发动战争
_BAN = '    invoke-static {}, ' + L + 'WarDiplomacyRules;->isWarBannedByYear()Z\n'
_OK = '    invoke-static {p0, p1}, ' + L + 'War313;->banned(II)Z\n'
for _h in ('.method static onAiDeclareWar(II)Z', '.method static onPlayerDeclareWarClick(II)Z',
           '.method static declareWarButtonText(IILjava/lang/String;)Ljava/lang/String;'):
    replace_in_method('WarDiplomacyRules', _h, _BAN, _OK, 1, '已有宣战理由时禁战期也可宣战：' + _h.split('(')[0].split()[-1])
_N = L + 'FocusTrees$Node;'
replace_in_method('FocusRewards', '.method static synthetic lambda$11(' + _N + L + 'Game;I)V',
    '    iget-object v1, p0, ' + _N + '->claimTag:Ljava/lang/String;\n\n'
    '    invoke-virtual {p1, v0}, ' + L + 'Game;->getCiv(I)' + L + 'Civilization;\n',
    '    iget-object v1, p0, ' + _N + '->claimTag:Ljava/lang/String;\n\n'
    '    invoke-static {v1}, ' + L + 'War313;->tagOf(Ljava/lang/String;)Ljava/lang/String;\n\n'
    '    move-result-object v1\n\n'
    '    invoke-virtual {p1, v0}, ' + L + 'Game;->getCiv(I)' + L + 'Civilization;\n', 1, '国策 claimTag 支持 war: 前缀')
replace_in_method('FocusRewards', '.method static synthetic lambda$11(' + _N + L + 'Game;I)V',
    '    invoke-static {p2, v0}, ' + L + 'WarDiplomacyRules;->grantReadyClaim(II)V\n',
    '    invoke-static {p2, v0, p0}, ' + L + 'War313;->fromFocus(II' + _N + ')V\n', 1, '国策 war: 完成即宣战')


# ---------------------------------------------------------------- U1 v314/v315 政治页：国策、内阁、决议、经济法案、征兵法案
replace_in_method('DomesticDesk', '.method static constructor <clinit>()V',
    'filled-new-array {v2, v3, v4, v0, v1}, [Ljava/lang/String;',
    'const-string v0, "\\u56fd\\u7b56\\u6811"\n\n    const-string v1, "\\u51b3\\u8bae"\n\n    filled-new-array {v0, v2, v1, v3, v4}, [Ljava/lang/String;', 1, '政治页选项')
replace_in_method('DomesticDesk', '.method static synthetic lambda$0(',
    '    .packed-switch 0x0\n        :pswitch_73\n        :pswitch_66\n        :pswitch_59\n        :pswitch_50\n        :pswitch_46\n',
    '    .packed-switch 0x0\n        :pswitch_f315\n        :pswitch_73\n        :pswitch_d315\n        :pswitch_66\n        :pswitch_59\n', 1, '政治页序号')
replace_in_method('DomesticDesk', '.method static synthetic lambda$0(',
    '    :pswitch_46\n',
    '    :pswitch_f315\n    invoke-static {}, Lage/of/civilizations2/jakowski/lukasz/FocusTrees;->open()V\n\n    goto :goto_7c\n\n'
    '    :pswitch_d315\n    invoke-static {}, Lage/of/civilizations2/jakowski/lukasz/DecisionsUi;->open()V\n\n    goto :goto_7c\n\n    :pswitch_46\n', 1, '政治页：国策、决议')
replace_in_method('DomesticDesk', '.method static open()V',
    'const-string v0, "\\u5185\\u653f"', 'const-string v0, "\\u653f\\u6cbb"', 1, '标题改为政治')
replace_in_method('DiplomaticIntel', '.method static rows(',
    'const-string v17, "\\u5185\\u653f"', 'const-string v17, "\\u653f\\u6cbb"', 1, '本国卡片按钮改为政治')
replace_in_method('DiplomaticIntel', '.method static rows(',
    '    move-result v16\n\n    .line 220\n',
    '    move-result v16\n\n    const/16 v16, 0x0\n\n    .line 220\n', 1, '本国外交卡片：决议按钮宽度 0')
replace_in_method('DiplomaticIntel', '.method static rows(',
    '    invoke-virtual {v9, v13}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z\n',
    '', 1, '本国外交卡片：去掉决议按钮，内政占满')


# ---------------------------------------------------------------- U2 v315 左侧部门栏（参照钢铁雄心4顶栏）
replace_method('MapRail', '.method static constructor <clinit>()V',
    '.method static constructor <clinit>()V\n    .registers 1\n\n'
    '    invoke-static {}, Lage/of/civilizations2/jakowski/lukasz/Dept314;->labels()[Ljava/lang/String;\n\n    move-result-object v0\n\n'
    '    sput-object v0, Lage/of/civilizations2/jakowski/lukasz/MapRail;->LABELS:[Ljava/lang/String;\n\n    return-void\n.end method\n', '部门栏标签')
replace_in_method('MapRail', '.method private apply(I)V',
    '    .registers 5\n',
    '    .registers 5\n\n    invoke-static {p1}, Lage/of/civilizations2/jakowski/lukasz/Dept314;->code(I)I\n\n    move-result p1\n', 1, '部门栏序号映射')
replace_in_method('MapRail', '.method private apply(I)V',
    '    :cond_68\n',
    '    :cond_68\n    invoke-static {p1}, Lage/of/civilizations2/jakowski/lukasz/Dept314;->open(I)V\n\n', 1, '部门栏新按钮')
replace_in_method('MapRail', '.method protected draw(',
    '    goto :goto_27\n\n    :cond_1c\n',
    '    const/4 v0, 0x3\n\n    goto :goto_27\n\n    :cond_1c\n', 1, '框选高亮位置')
replace_in_method('MapRail', '.method protected draw(',
    '    const/4 v0, 0x2\n', '    const/4 v0, -0x1\n', 1, '舰队不在部门栏，不高亮（v317）')
replace_in_method('MapRail', '.method private paint(',
    '    if-nez v0, :cond_27\n\n    if-nez p4, :cond_27\n',
    '    const/4 v1, 0x3\n\n    if-ne v0, v1, :cond_27\n\n    if-ne p4, v1, :cond_27\n', 1, '退出框选标签位置')
replace_in_method('MapRail', '.method private paint(', '\\u5730\\u56fe\\u5de5\\u5177 \\u203a', '\\u90e8\\u95e8 \\u203a', 1, '折叠按钮改名')
replace_in_method('MapRail', '.method private place(', '\\u5730\\u56fe\\u5de5\\u5177 \\u203a', '\\u90e8\\u95e8 \\u203a', 1, '折叠按钮宽度')
replace_in_method('MapRail', '.method protected actionElement(I)V', '\\u5730\\u56fe\\u5de5\\u5177"', '\\u90e8\\u95e8"', 1, '折叠菜单标题')

# ---------------------------------------------------------------- U3 v315 提醒：直接列出最紧急的两条、宣称就绪直达宣战、提示分色、目的地标记
replace_in_method('Hoi4Hud', '.method static collectAlerts(I)Ljava/util/List;',
    'invoke-static {v0}, Lage/of/civilizations2/jakowski/lukasz/Touch304;->extra(Ljava/util/List;)V',
    'invoke-static {v0}, Lage/of/civilizations2/jakowski/lukasz/Touch304;->extra(Ljava/util/List;)V\n\n    invoke-static {v0}, Lage/of/civilizations2/jakowski/lukasz/Dept314;->alerts(Ljava/util/List;)V', 1, '决议、顾问提醒')

_t = read('Hoi4Hud'); _n = _t.count('invoke-static {v2}, Lage/of/civilizations2/jakowski/lukasz/HudAlerts;->summary(Ljava/util/List;)Ljava/util/List;')
assert _n == 1, _n
write('Hoi4Hud', _t.replace('invoke-static {v2}, Lage/of/civilizations2/jakowski/lukasz/HudAlerts;->summary(Ljava/util/List;)Ljava/util/List;', 'invoke-static {v2}, Lage/of/civilizations2/jakowski/lukasz/Dept314;->summary(Ljava/util/List;)Ljava/util/List;'))
log.append('Hoi4Hud: 提醒栏直接列出前两条')
replace_method('Hoi4Hud$7', '.method public run()V',
    '.method public run()V\n    .registers 1\n\n    invoke-static {}, Lage/of/civilizations2/jakowski/lukasz/Dept314;->claims()V\n\n    return-void\n.end method\n', '宣称就绪直达宣战')
replace_in_method('PBEditSafety', '.method protected static toast(Ljava/lang/String;)V',
    'sget-object v1, Lage/of/civilizations2/jakowski/lukasz/CFG;->COLOR_TEXT_MODIFIER_NEGATIVE:Lcom/badlogic/gdx/graphics/Color;',
    'invoke-static {p0}, Lage/of/civilizations2/jakowski/lukasz/Dept314;->tone(Ljava/lang/String;)Lcom/badlogic/gdx/graphics/Color;\n\n    move-result-object v1', 1, '提示按内容分色')
replace_in_method('FieldTouch', '.method static drawOrders(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V',
    '    .registers 19\n', '    .registers 19\n\n    invoke-static/range {p0 .. p0}, Lage/of/civilizations2/jakowski/lukasz/Touch304;->drawPending(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V\n', 1, '待确认目的地标记')


# ---------------------------------------------------------------- U4 v316 去掉重复入口：顶部“指挥”抽屉、本国卡片“政治”按钮、“本国事务”
replace_method('Hoi4Hud', '.method private static syncTopDock(Lage/of/civilizations2/jakowski/lukasz/MenuManager;I)V',
    '.method private static syncTopDock(Lage/of/civilizations2/jakowski/lukasz/MenuManager;I)V\n    .registers 2\n\n    return-void\n.end method\n',
    '不再创建“指挥”抽屉（舰队、军政总控已在部门栏）')
replace_in_method('DiplomaticIntel', '.method static rows(',
    '    invoke-direct/range {v16 .. v24}, Lage/of/civilizations2/jakowski/lukasz/CampaignWindow$PageButton;-><init>(Ljava/lang/String;IIIIZZLjava/lang/Runnable;)V\n\n    .line 221\n    invoke-virtual {v9, v0}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z\n',
    '    invoke-direct/range {v16 .. v24}, Lage/of/civilizations2/jakowski/lukasz/CampaignWindow$PageButton;-><init>(Ljava/lang/String;IIIIZZLjava/lang/Runnable;)V\n', 1,
    '本国卡片去掉“政治”按钮')
replace_method('FieldTouch', '.method static appendNational(Ljava/util/List;I)V',
    '.method static appendNational(Ljava/util/List;I)V\n    .registers 2\n\n    return-void\n.end method\n', '去掉“本国事务”')

print('\n'.join(log))
print('补丁项：%d' % len(log))
