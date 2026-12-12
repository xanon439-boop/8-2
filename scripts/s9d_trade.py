"""v399s9c -> s9d。工程配额、目标库存、竞购试算和燃油事件。"""
from s9b_trade import trade_classpath

PKG = 'Lage/of/civilizations2/jakowski/lukasz/'


def one(text, old, new):
    if text.count(old) != 1:
        raise ValueError('v399s9c 锚点不唯一 ' + old[:150])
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

    # I01 停工工单不参与均分，临近完工的工单只占用实际工时。
    start = '.method static assignAutomatic(I)V\n'
    edit('IndustryRules', lambda t: span(t, start, '.end method', start + '''    .registers 1
    invoke-static {p0}, §Industry9d;->assign(I)V
    return-void
'''))

    # I04 编辑器燃油事件与事件字段 stock.fuel 使用同一记账入口。
    equip = '    invoke-static {v0, v1, v4, v5}, §Equipment;->set(IID)V'
    edit('IndustryEvent', lambda t: one(t, equip, '''    const/4 v6, 0x5
    if-ne v1, v6, :nonFuel9d
    invoke-static {v0, v4, v5}, §FuelAccounts;->eventStock(ID)V
    goto/16 :goto_20

    :nonFuel9d
''' + equip))

    def market(t):
        # I02 保留原始工单生成和优先级分段。即期分批后再按可填补的目标量排序。
        t = one(t, '.implements §TradeCargo9b$Pricing;', '.implements §Trade9d$Engine;')
        anchor = '    .line 1165\n    new-instance v2, Ljava/util/LinkedHashMap;'
        t = one(t, anchor, '''    invoke-static {v9, v10, v1}, §TradeQuote9c;->rank(§CampaignTrade$Market;ILjava/util/List;)V

''' + anchor)
        start = t.index('.method private fillStockpile(IZ)V')
        t = t[:start] + span(t[start:], '    invoke-interface {v0}, Ljava/util/List;->iterator()', '    :cond_e7\n', '''    move/from16 v11, p2
    invoke-static {v12, v13, v11, v0}, §Trade9d;->stock(§CampaignTrade$Market;IZLjava/util/List;)V

''')
        t += '''
.method public final quote9d(III§TradeRoutes$Route;IIIILjava/util/Map;J)§CampaignTrade$Market$Shipment;
    .registers 12
    invoke-direct/range {p0 .. p11}, §CampaignTrade$Market;->quoteCargo(III§TradeRoutes$Route;IIIILjava/util/Map;J)§CampaignTrade$Market$Shipment;
    move-result-object v0
    return-object v0
.end method

.method public final commit9d(§CampaignTrade$Market$Shipment;)V
    .registers 2
    invoke-direct {p0, p1}, §CampaignTrade$Market;->commit(§CampaignTrade$Market$Shipment;)V
    return-void
.end method
'''
        # I03 只在预览市场保存清算开盘量，正式结算不保存，也不向存档增加字段。
        t = one(t, '.field manifest9c:', '.field opening9d:§CampaignTrade$Market;\n\n.field manifest9c:')
        t = one(t, '.method allocate()V\n    .registers 1', '''.method allocate()V
    .registers 2
    iget-boolean v0, p0, §CampaignTrade$Market;->recordShipping:Z
    if-nez v0, :allocate9d
    new-instance v0, §CampaignTrade$Market;
    invoke-direct {v0, p0}, §CampaignTrade$Market;-><init>(§CampaignTrade$Market;)V
    iput-object v0, p0, §CampaignTrade$Market;->opening9d:§CampaignTrade$Market;
    :allocate9d''')
        return t + copy_ctor(t, 'CampaignTrade$Market')

    # 只复制可变结算状态。世界拓扑与静态索引共用，工厂、船舶、港口、竞价结果独立。
    def copy_ctor(t, name):
        cls = '§' + name + ';'
        code = ['\n.method constructor <init>(' + cls + ')V', '    .registers 6',
                '    invoke-direct {p0}, Ljava/lang/Object;-><init>()V']
        for line in t.splitlines():
            if not line.startswith('.field ') or ' static ' in line:
                continue
            field = line.split()[-1]
            key, desc = field.split(':')
            if key in ('opening9d', 'influence399s', 'manifest9c', 'receiptZones', 'recordShipping'):
                continue
            op = {'I': '', 'Z': '-boolean'}.get(desc, '-object')
            spec = op + ' v0, p0, ' + cls + '->' + field
            if key in ('openOrders', 'changedSeller'):
                typ = 'Ljava/util/HashMap;' if key == 'openOrders' else 'Ljava/util/BitSet;'
                code.extend(['    new-instance v0, ' + typ, '    invoke-direct {v0}, ' + typ + '-><init>()V'])
            else:
                code.append('    iget' + spec.replace('p0, ', 'p1, '))
                if key in ('ships', 'factories', 'countries', 'results'):
                    code.extend(['    invoke-virtual {v0}, ' + desc + '->clone()Ljava/lang/Object;',
                                 '    move-result-object v0', '    check-cast v0, ' + desc])
                if key == 'results':
                    code.append('''    array-length v1, v0
    const/4 v2, 0x1
    :next9d
    if-ge v2, v1, :ready9d
    aget-object v3, v0, v2
    if-eqz v3, :skip9d
    invoke-static {v3}, §TradeInfluence399s;->access$000(§CampaignTrade$Result;)§CampaignTrade$Result;
    move-result-object v3
    aput-object v3, v0, v2
    :skip9d
    add-int/lit8 v2, v2, 0x1
    goto :next9d
    :ready9d''')
                if key in ('portRoom', 'berthRoutes', 'shortestBerthRoutes', 'forecastCharts', 'routeCache'):
                    code.append('''    new-instance v1, Ljava/util/HashMap;
    invoke-direct {v1, v0}, Ljava/util/HashMap;-><init>(Ljava/util/Map;)V
    move-object v0, v1''')
                if key == 'routes' and name == 'CampaignTrade$Market':
                    code.append('''    new-instance v1, §TradeRoutes;
    invoke-direct {v1, v0}, §TradeRoutes;-><init>(§TradeRoutes;)V
    move-object v0, v1''')
            code.append('    iput' + spec)
        return '\n'.join(code + ['    return-void', '.end method\n'])

    edit('TradeRoutes', lambda t: t + copy_ctor(t, 'TradeRoutes'))
    edit('CampaignTrade$Market', market)

    # 原本的建议批数保留。确认时重跑选定批数，计算新订单净到货，排除后续自动补单。
    estimate = '.method static estimate9c(§CampaignTrade$Desk;ILjava/lang/String;I)§TradeCargo9b;'
    edit('TradeCargo9b', lambda t: one(t, estimate, estimate + '''
    .registers 10
    invoke-static {p0, p1, p2, p3}, §TradeCargo9b;->local9d(§CampaignTrade$Desk;ILjava/lang/String;I)§TradeCargo9b;
    move-result-object v0
    iget-object v1, p0, §CampaignTrade$Desk;->market:§CampaignTrade$Market;
    iget-object v1, v1, §CampaignTrade$Market;->opening9d:§CampaignTrade$Market;
    if-eqz v1, :local9d
    iget v2, v0, §TradeCargo9b;->lots:I
    const/16 v3, 0x270f
    if-ne p3, v3, :quantity9d
    move p3, v2
    :quantity9d
    if-lez p3, :local9d
    new-instance v3, §CampaignTrade$Market;
    invoke-direct {v3, v1}, §CampaignTrade$Market;-><init>(§CampaignTrade$Market;)V
    iget v4, p0, §CampaignTrade$Desk;->civ:I
    invoke-static {v3, v4, p1, p2, p3}, §Trade9d;->replay(§CampaignTrade$Market;IILjava/lang/String;I)I
    move-result v3
    iget v4, v0, §TradeCargo9b;->gap:I
    new-instance v0, §TradeCargo9b;
    invoke-direct {v0, v2, v4, v3}, §TradeCargo9b;-><init>(III)V
    :local9d
    return-object v0
.end method

.method private static local9d(§CampaignTrade$Desk;ILjava/lang/String;I)§TradeCargo9b;'''))
