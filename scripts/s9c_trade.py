"""v399s9b -> s9c。工单、结算顺序和市场预览；不改变地图或剧本。"""
from s9b_trade import trade_classpath

PKG = 'Lage/of/civilizations2/jakowski/lukasz/'


def one(text, old, new):
    if text.count(old) != 1:
        raise ValueError('v399s9b 锚点不唯一 ' + old[:150])
    return text.replace(old, new, 1)


def span(text, start, stop, replacement):
    i = text.index(start)
    j = text.index(stop, i)
    return one(text, text[i:j], replacement)


def apply(pkg):
    def edit(name, patch):
        path = pkg / (name + '.smali')
        original = path.read_text(encoding='utf-8')
        if '§' in original:
            raise ValueError('类内包含保留符 ' + name)
        path.write_text(patch(original.replace(PKG, '§')).replace('§', PKG), encoding='utf-8')

    # I1 先按原材料结算时的同一批产线生产，再维修和完工。历史凭证仍走原来的回放分支。
    anchor = '    invoke-static {v0, v5}, §IndustrialPlan291;->beforeWork(ILjava/util/List;)V'
    edit('IndustrySettlement', lambda t: one(t, anchor, '''    if-nez v3, :build9c
    iget v9, v1, §IndustryRules$Country;->industryWorkMask:I
    and-int/lit8 v9, v9, 0x4
    if-nez v9, :build9c
    invoke-static {v0, v1, v5}, §IndustrySettlement;->produce(I§IndustryRules$Country;Ljava/util/List;)V

    :build9c
''' + anchor))

    # I2 增厂或数量不变时不再清空整个省份的工程。
    def counts(t):
        t = span(t, '''    iget-object v0, p0, §IndustryRules$Site;->job:§IndustryRules$Job;

    if-eqz v0, :cond_f
''', '    invoke-static {p0, p1}, §IndustryUi;->count(', '')
        anchor = '    invoke-interface {v2, v1}, Ljava/util/List;->remove(I)Ljava/lang/Object;'
        return one(t, anchor, '''    invoke-static {p0, v1}, §Industry9c;->beforeRemove(§IndustryRules$Site;I)V
''' + anchor)
    edit('IndustryUi', counts)

    # I3 工单独立保存真实损伤。原版只有完整工厂能开工，旧档缺字段时损伤自然为 0。
    # 已在旧版被事件写为非零完整度的改造厂，沿用其真实值。
    def job(t):
        t = one(t, '.field convertIndex:I', '.field convertIndex:I\n\n.field conversionDamage9c:D')
        return t + '''
.method final retained9c(§IndustryRules$Factory;)D
    .registers 6
    iget-wide v0, p1, §IndustryRules$Factory;->health:D
    const-wide/16 v2, 0x0
    cmpl-double v2, v0, v2
    if-gtz v2, :done9c
    const-wide/high16 v0, 0x3ff0000000000000L
    iget-wide v2, p0, §IndustryRules$Job;->conversionDamage9c:D
    sub-double/2addr v0, v2
    :done9c
    return-wide v0
.end method
'''
    edit('IndustryRules$Job', job)

    def event(t):
        begin = t.index('.method protected outcomeAction()V')
        end = t.index('.end method', begin)
        method = t[begin:end]
        out = one(method, '.registers 13', '.registers 14')
        out = one(out, '    :goto_20\n', '''    :goto_20
    invoke-static {}, §CampaignTrade;->invalidatePreview()V
''')
        out = one(out, '    :cond_e0\n', '''    :cond_e0
    move-object v12, v0
''')
        out = one(out, '    iget-wide v3, v0, §IndustryRules$Factory;->health:D', '''    invoke-static {v12, v0}, §IndustryRules;->converting(§IndustryRules$Site;§IndustryRules$Factory;)Z
    move-result v9
    if-eqz v9, :regular9c
    iget-object v9, v12, §IndustryRules$Site;->job:§IndustryRules$Job;
    invoke-virtual {v9, v0}, §IndustryRules$Job;->retained9c(§IndustryRules$Factory;)D
    move-result-wide v3
    goto :effect9c
    :regular9c
    iget-wide v3, v0, §IndustryRules$Factory;->health:D
    :effect9c''')
        out = one(out, '    iput-wide v4, v0, §IndustryRules$Factory;->health:D', '''    invoke-static {v12, v0}, §IndustryRules;->converting(§IndustryRules$Site;§IndustryRules$Factory;)Z
    move-result v9
    if-eqz v9, :store9c
    iget-object v9, v12, §IndustryRules$Site;->job:§IndustryRules$Job;
    const-wide/high16 v6, 0x3ff0000000000000L
    sub-double/2addr v6, v4
    iput-wide v6, v9, §IndustryRules$Job;->conversionDamage9c:D
    const-wide/16 v4, 0x0
    :store9c
    iput-wide v4, v0, §IndustryRules$Factory;->health:D''')
        return one(t, method, out)
    edit('IndustryEvent', event)

    def restore(t):
        t = one(t, '''    iget v0, v0, §IndustryRules$Job;->convertIndex:I

    invoke-interface {p0, v0}, Ljava/util/List;->get(I)Ljava/lang/Object;''', '''    iget v2, v0, §IndustryRules$Job;->convertIndex:I
    invoke-interface {p0, v2}, Ljava/util/List;->get(I)Ljava/lang/Object;''')
        return one(t, '''    const-wide/high16 v0, 0x3ff0000000000000L    # 1.0

    iput-wide v0, p0, §IndustryRules$Factory;->health:D''', '''    invoke-virtual {v0, p0}, §IndustryRules$Job;->retained9c(§IndustryRules$Factory;)D
    move-result-wide v0
    iput-wide v0, p0, §IndustryRules$Factory;->health:D''')
    edit('CampaignFix', restore)

    def rules(t):
        t = one(t, '    iput-wide v3, v1, §IndustryRules$Factory;->health:D', '''    invoke-virtual {v0, v1}, §IndustryRules$Job;->retained9c(§IndustryRules$Factory;)D
    move-result-wide v6
    iput-wide v6, v1, §IndustryRules$Factory;->health:D''')
        t = one(t, '''    const-wide/high16 v11, 0x3ff0000000000000L    # 1.0

    iput-wide v11, v6, §IndustryRules$Factory;->health:D''', '''    invoke-virtual {v11, v6}, §IndustryRules$Job;->retained9c(§IndustryRules$Factory;)D
    move-result-wide v11
    iput-wide v11, v6, §IndustryRules$Factory;->health:D''')
        # I4 缩槽后保留工单，在劳动力预览与实际扣工两处同时跳过。
        t = one(t, '    if-ne v7, v0, :cond_79\n', '''    if-ne v7, v0, :cond_79
    invoke-static {v6}, §Industry9c;->blocked(§IndustryRules$Site;)Z
    move-result v7
    if-nez v7, :cond_79
''')
        t = one(t, '    if-ne v12, v0, :cond_5c\n', '''    if-ne v12, v0, :cond_5c
    invoke-static {v2}, §Industry9c;->blocked(§IndustryRules$Site;)Z
    move-result v12
    if-nez v12, :cond_5c
''')
        # I5 变更工单后立即作废市场与产能缓存。
        for reg in ('v0, v6', 'v0, p0', 'v6, v2'):
            anchor = '    iput-object ' + reg + ', §IndustryRules$Site;->job:§IndustryRules$Job;'
            t = one(t, anchor, anchor + '\n    invoke-static {}, §CampaignTrade;->invalidatePreview()V')
        return t
    edit('IndustryRules', rules)

    # I6 工期沿用施工的配额、速度与剩余工作量，按三日回合显示。
    def button(t):
        return span(t, '''    iget v1, p0, §FactoryConstruction$BuildButton;->kind:I

    if-nez v1, :cond_58''', '    move-result-object v1\n', '''    iget-object v1, p0, §FactoryConstruction$BuildButton;->location:§ConstructionRows$Site;
    iget v2, p0, §FactoryConstruction$BuildButton;->kind:I
    invoke-static {v1, v2}, §Industry9c;->timing(§ConstructionRows$Site;I)Ljava/lang/String;
''')
    edit('FactoryConstruction$BuildButton', button)

    def panel(t):
        return span(t, '    :goto_321\n    const-string v1, "5', '    invoke-virtual {v0, v1}, §IndustryUi$Panel;->info(', '''    :goto_321
    iget-object v1, v12, §IndustryRules$Site;->job:§IndustryRules$Job;
    if-eqz v1, :idle9c
    iget v1, v1, §IndustryRules$Job;->kind:I
    invoke-static {v12, v1}, §Industry9c;->timing(§IndustryRules$Site;I)Ljava/lang/String;
    move-result-object v1
    goto :note9c
    :idle9c
    const-string v1, "按实际民工及施工速度估算工期，每回合推进 3 天。"
    :note9c
''')
    edit('IndustryUi$Panel', panel)

    def market(t):
        # M1 发生竞争时，每批重新比较卖家与线路，勿在第一批后直接扩到上限。
        anchor = '''    iget v3, v3, §CampaignTrade$Market$ManualOrder;->left:I

    invoke-direct {v9, v1, v2, v12, v3}, §CampaignTrade$Market;->usefulBulk'''
        t = one(t, anchor, '''    invoke-static {v11, v3}, §TradeQuote9c;->competing(Ljava/util/List;§CampaignTrade$Market$ManualOrder;)Z
    move-result v4
    if-nez v4, :cond_10f
''' + anchor)
        anchor = '    new-instance p1, §CampaignTrade$Market$$ExternalSyntheticLambda19;'
        t = one(t, anchor, '''    invoke-static {p0, p1, v0}, §TradeQuote9c;->rank(§CampaignTrade$Market;ILjava/util/List;)V
''' + anchor)
        t = one(t, '# instance fields\n', '# instance fields\n.field manifest9c:Ljava/util/List;\n')
        return t + '''
.method final loads9c()Ljava/util/List;
    .registers 2
    iget-object v0, p0, §CampaignTrade$Market;->manifest9c:Ljava/util/List;
    if-nez v0, :ready9c
    new-instance v0, Ljava/util/ArrayList;
    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V
    iput-object v0, p0, §CampaignTrade$Market;->manifest9c:Ljava/util/List;
    :ready9c
    return-object v0
.end method
'''
    edit('CampaignTrade$Market', market)

    # M2 仅记录清算成功的玩家装载，不计影响力探测。重订预览仍由原算法计算航线、船数和损耗。
    anchor = '''    :cond_28
    const/4 v2, 0x1

    .line 134
    iput-boolean v2, p0, §TradeInfluence399s$Clearing;->shipped:Z'''
    edit('TradeInfluence399s', lambda t: one(t, anchor, '''    :cond_28
    iget v2, p1, §CampaignTrade$Market$Shipment;->buyer:I
    invoke-static {v2}, §CountryControl;->player(I)I
    move-result v2
    if-ltz v2, :auto9c
    iget-object v2, p0, §TradeInfluence399s$Clearing;->market:§CampaignTrade$Market;
    invoke-virtual {v2}, §CampaignTrade$Market;->loads9c()Ljava/util/List;
    move-result-object v2
    invoke-interface {v2, p1}, Ljava/util/List;->add(Ljava/lang/Object;)Z
    :auto9c
    const/4 v2, 0x1
    iput-boolean v2, p0, §TradeInfluence399s$Clearing;->shipped:Z'''))

    def suggest(t):
        t = span(t, '    invoke-static/range {p0 .. p2}, §TradeLimit400s6f;->gap(', '    :cond_21\n', '''    const/4 v11, 0x0
    if-lez v10, :cond_1ed
    invoke-virtual {v8}, §CampaignTrade$Market;->loads9c()Ljava/util/List;
    move-result-object v6
    new-instance v5, §TradeQuote9c;
    invoke-direct {v5, v0, v7, v10, v6}, §TradeQuote9c;-><init>(§CampaignTrade$Desk;IILjava/util/List;)V
    iget v11, v5, §TradeQuote9c;->gap:I
    if-eqz v11, :cond_1ed
''')
        return span(t, '    :cond_2f\n    invoke-virtual {v8, v10, v7}, §CampaignTrade$Market;->surplus(',
                    '    :cond_102\n', '''    :cond_2f
    iget v1, v5, §TradeQuote9c;->supply:I
    iget v2, v5, §TradeQuote9c;->ships:I
    iget v3, v5, §TradeQuote9c;->funds:I
    iget-boolean v14, v5, §TradeQuote9c;->subject:Z
    iget-object v15, v5, §TradeQuote9c;->room:Ljava/util/Map;
''')
    edit('TradeCargo9b', suggest)

    # M3 两条估算路径都从同一订单源填充原油状态。
    anchor = '''.method static seed(§CampaignTrade$Result;§IndustryRules$Country;)V
    .registers 3'''
    edit('Economy399s5', lambda t: one(t, anchor, anchor + '''
    invoke-static {p0, p1}, §TradeQuote9c;->oilOrders(§CampaignTrade$Result;§IndustryRules$Country;)V'''))
    edit('CampaignTrade', lambda t: span(t, '''    .line 411
    iget-object v7, v4, §IndustryRules$Country;->materialOrders:Ljava/util/Map;''', '    .line 419\n', ''))

    # M4 概览与主卡同样显示半单位原油，不改变出口取整。
    edit('CampaignTrade$Desk', lambda t: one(t, '''    iget-object v5, v1, §CampaignTrade$Result;->domestic:[I

    aget v5, v5, v3

    invoke-virtual {v4, v5}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;''', '''    invoke-static {v1, v3}, §TradeQuote9c;->gross(§CampaignTrade$Result;I)Ljava/lang/String;
    move-result-object v5
    invoke-virtual {v4, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;'''))

    # 旧版存档若在改造中被事件写入非零完整度，计产仍以改造工单为准。
    anchor = '    iget-wide v0, p0, §IndustryRules$Factory;->health:D'
    edit('IndustryRules', lambda t: one(t, anchor, '''    invoke-static {p1, p0}, §IndustryRules;->converting(§IndustryRules$Site;§IndustryRules$Factory;)Z
    move-result v0
    if-eqz v0, :working9c
    const-wide/16 v0, 0x0
    return-wide v0
    :working9c
''' + anchor))
    anchor = '    :cond_35\n    if-nez v7, :cond_41'
    edit('IndustryWork370', lambda t: one(t, anchor, '''    :cond_35
    invoke-static {v5, v10}, §IndustryRules;->converting(§IndustryRules$Site;§IndustryRules$Factory;)Z
    move-result v11
    if-nez v11, :goto_22
    if-nez v7, :cond_41'''))

    # 卖家列表给出已成交后的剩余运力，数量面板给出重订手单的结果。
    def labels(t):
        t = one(t, r'const-string v8, " \u00b7 \u6700\u591a\u53ef\u8fd0\u5230 "',
                'const-string v8, " · 余力可增运 "')
        t = one(t, r'const-string v8, "\n\u6309\u5f53\u524d\u7f3a\u53e3\u53ef\u4e70 "',
                r'const-string v8, "\n剩余缺口可增购 "')
        return span(t, r'    const-string v0, " \u8258\u8239\n\u6309\u5355\u72ec', '\n',
                    r'    const-string v0, " 艘船\n当前分配后余量不可相加 · 重订时手单优先于自动单"')
    edit('CampaignTrade$Desk', labels)

    # M2 自定义数量和主界面加批也须释放自动单。保留原建议入口，按用户选择的批数限制实际装货。
    def estimate(t):
        t = one(t, '.field private final arrived:I', '.field final arrived:I')
        anchor = '.method static suggest(§CampaignTrade$Desk;ILjava/lang/String;)§TradeCargo9b;'
        t = one(t, anchor + '\n    .registers 30', anchor + '''
    .registers 4
    const v0, 0x270f
    invoke-static {p0, p1, p2, v0}, §TradeCargo9b;->estimate9c(§CampaignTrade$Desk;ILjava/lang/String;I)§TradeCargo9b;
    move-result-object v0
    return-object v0
.end method

.method static estimate9c(§CampaignTrade$Desk;ILjava/lang/String;I)§TradeCargo9b;
    .registers 31''')
        t = one(t, '    const/16 v0, 0x270f', '    move/from16 v0, p3')
        return one(t, '    rsub-int v1, v9, 0x270f', '''    move/from16 v1, p3
    sub-int/2addr v1, v9''')
    edit('TradeCargo9b', estimate)

    def confirm(t):
        t = span(t, '''    if-lez v4, :cond_84

''', '    .line 2181\n', '''    if-lez v4, :cond_84
    invoke-static {p0, p1, p2, p4}, §TradeCargo9b;->estimate9c(§CampaignTrade$Desk;ILjava/lang/String;I)§TradeCargo9b;
    move-result-object v1
    iget v1, v1, §TradeCargo9b;->arrived:I
    mul-int/lit8 v2, p4, 0x8
''')
        t = span(t, r'    const-string v0, "\n\u5df2\u8ba1\u5165\u5176\u4ed6\u5de5\u5355', '\n',
                 r'    const-string v0, "\n重订后总额度 "')
        return one(t, r'"\uff0c\u5f53\u524d\u6700\u591a\u9884\u8ba1\u5230\u8d27 "', '"，按缺口预计到货 "')
    edit('CampaignTrade$Desk', confirm)

    def quick(t):
        t = span(t, '''    if-lez v2, :cond_98

    .line 746
    iget v5, v1, §CampaignTrade$Desk;->civ:I''', '    if-ge v2, v4, :cond_98', '''    if-lez v2, :cond_98
    invoke-static {v1, v3, v11, v0}, §TradeCargo9b;->estimate9c(§CampaignTrade$Desk;ILjava/lang/String;I)§TradeCargo9b;
    move-result-object v2
    iget v2, v2, §TradeCargo9b;->arrived:I
    mul-int/lit8 v4, v0, 0x8
''')
        t = one(t, r'" \u00b7 \u65b0\u589e\u989d\u5ea6 "', '" · 重订后总额度 "')
        return one(t, r'"\uff0c\u5f53\u524d\u6700\u591a\u9884\u8ba1\u5230\u8d27 "', '"，按缺口预计到货 "')
    edit('TradeDesk400', quick)
