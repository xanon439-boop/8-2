"""v399s9b：贸易、燃油试算、编队撤销。基线为 v399s9a。"""
from struct import unpack_from
from zipfile import ZipFile

PACKAGE = 'age/of/civilizations2/jakowski/lukasz/'
P = 'L' + PACKAGE
M = P + 'CampaignTrade$Market;'
O = P + 'CampaignTrade$Market$ManualOrder;'
S = P + 'CampaignTrade$Market$Shipment;'
D = P + 'CampaignTrade$Desk;'
R = P + 'TradeRoutes$Route;'
C = P + 'TradeCargo9b;'
F = P + 'TradeForecast9b;'
U = P + 'FormationUndo9b;'
N = P + 'NavalHome300$Undo;'
V = P + 'NavalRules$Fleet;'
T = P + 'NavalRules$SavedState;'


def trade_classpath(game, out):
    """DEX 类本身包内可见。仅在 javac 临时类路径去掉 dex2jar 还原的私有内部类元数据。"""
    names = {PACKAGE + 'CampaignTrade$' + n for n in ('Desk', 'Market$ManualOrder', 'Market$Shipment')}
    def visible(content):
        buf = bytearray(content)
        def u2(i):
            return unpack_from('>H', buf, i)[0]
        pos, i = 10, 1
        pool = {}
        while i < u2(8):
            tag = buf[pos]
            pos += 1
            if tag == 1:
                size = u2(pos)
                pos += 2
                pool[i] = bytes(buf[pos:pos + size])
                pos += size
            else:
                if tag == 7:
                    pool[i] = u2(pos)
                pos += {3:4, 4:4, 5:8, 6:8, 7:2, 8:2, 9:4, 10:4, 11:4, 12:4,
                        15:3, 16:2, 17:4, 18:4, 19:2, 20:2}[tag]
                if tag in (5, 6):
                    i += 1
            i += 1
        pos += 8 + 2 * u2(pos + 6)
        for _ in range(2):
            count = u2(pos)
            pos += 2
            for _ in range(count):
                fields = u2(pos + 6)
                pos += 8
                for _ in range(fields):
                    pos += 6 + unpack_from('>I', buf, pos + 2)[0]
        for _ in range(u2(pos)):
            pos += 2
            if pool[u2(pos)] == b'InnerClasses':
                for index in range(u2(pos + 6)):
                    row = pos + 8 + 8 * index
                    if pool[pool[u2(row)]].decode('ascii') in names:
                        buf[row + 7] &= ~2
            pos += 4 + unpack_from('>I', buf, pos + 2)[0]
        return bytes(buf)
    with ZipFile(game) as src, ZipFile(out, 'w') as dst:
        for f in src.infolist():
            content = src.read(f)
            if f.filename.startswith(PACKAGE + 'CampaignTrade') and f.filename.endswith('.class'):
                content = visible(content)
            dst.writestr(f, content)
    return out


def one(text, old, new):
    if text.count(old) != 1:
        raise ValueError('v399s9a 锚点不唯一 ' + old[:150])
    return text.replace(old, new, 1)


def span(text, start, stop, replacement):
    i = text.index(start)
    j = text.index(stop, i)
    return one(text, text[i:j], replacement)


def apply(pkg):
    def edit(name, patch):
        path = pkg / (name + '.smali')
        path.write_text(patch(path.read_text(encoding='utf-8')), encoding='utf-8')

    # 全部暂停在自动分配和需求探测的共同入口生效，不触碰玩家的自动开关与手单。
    def market(text):
        text = one(text, '.source "CampaignTrade.java"', f'.source "CampaignTrade.java"\n.implements {P}TradeCargo9b$Pricing;')
        anchor = f'    invoke-static {{p0, v2}}, {P}SubjectTrade399s;->canBuy({M}I)Z'
        text = one(text, anchor, f'''    iget-object v3, p0, {M}->countries:[{P}IndustryRules$Country;
    aget-object v3, v3, v2
    iget-boolean v3, v3, {P}IndustryRules$Country;->materialPaused:Z
    if-nez v3, :cond_30

''' + anchor)
        # 两种生产成交路径、补仓成交路径都按原手单登记。先装已付余位，再按原规则购新批次。
        for order, load, temp, after in (
            ('v1', 'v2', 'v0', f'    .line 1197\n    iget v0, v1, {O}->left:I'),
            ('v2', 'v1', 'v4', f'    iget v1, v1, {S}->lots:I\n\n    sub-int/2addr v3, v1'),
            ('v13', 'v0', 'v1', f'    .line 1251\n    iget v1, v13, {O}->left:I')):
            text = one(text, after, f'''    iget-object {temp}, {order}, {O}->cargo9b:Ljava/util/List;
    invoke-interface {{{temp}, {load}}}, Ljava/util/List;->add(Ljava/lang/Object;)Z

''' + after)
        text = one(text, f'invoke-static {{p0, v7}}, {P}SubjectTrade399s;->canBuy({M}I)Z',
                   f'invoke-static {{p0, v7}}, {C}->canStock({M}I)Z')
        anchor = f'    iget v0, v10, {O}->left:I'
        text = one(text, anchor, f'''    iget v0, v10, {O}->raw:I
    invoke-static {{v15, v0, v9}}, {P}CampaignTrade$Result;->access$0({P}CampaignTrade$Result;II)I
    move-result v8
    if-lez v8, :cond_c5
    invoke-static {{v12, v13, v10, v8}}, {C}->topUp({M}I{O}I){S}
    move-result-object v0
    if-eqz v0, :stock_new9b
    invoke-direct {{v12, v0}}, {M}->commit({S})V
    iget-object v1, v10, {O}->cargo9b:Ljava/util/List;
    invoke-interface {{v1, v0}}, Ljava/util/List;->add(Ljava/lang/Object;)Z
    goto/16 :goto_4b

    :stock_new9b
''' + anchor)
        # 增加指令可能令原来的短跳转越界。
        text = one(text, '    move/from16 v13, p1\n\n    goto :goto_4b', '    move/from16 v13, p1\n\n    goto/16 :goto_4b')
        return text + f'''
.method public carried9b(III{R})J
    .registers 7
    invoke-direct {{p0, p1, p2, p3, p4}}, {M}->carried(III{R})J
    move-result-wide v0
    return-wide v0
.end method

.method public usable9b(III{R}ILjava/util/Map;){R}
    .registers 7
    invoke-direct/range {{p0 .. p6}}, {M}->usableRoute(III{R}ILjava/util/Map;){R}
    move-result-object p0
    return-object p0
.end method
'''

    def order(text):
        text = one(text, '.source "CampaignTrade.java"', f'.source "CampaignTrade.java"\n.implements {P}TradeCargo9b$Order;')
        text = one(text, '.field left:I', '.field final cargo9b:Ljava/util/List;\n.field left:I')
        text = one(text, '    .line 1135', f'''    new-instance p1, Ljava/util/ArrayList;
    invoke-direct {{p1}}, Ljava/util/ArrayList;-><init>()V
    iput-object p1, p0, {O}->cargo9b:Ljava/util/List;

    .line 1135''')
        return text + f'''
.method public loads9b()Ljava/util/List;
    .registers 1
    iget-object p0, p0, {O}->cargo9b:Ljava/util/List;
    return-object p0
.end method
'''

    def probe(text):
        text = one(text, '.method install()V\n    .registers 8', '.method install()V\n    .registers 9')
        anchor = f'    iget-boolean v2, v2, {O}->priority:Z'
        text = one(text, anchor, f'    iget-object v7, v2, {O}->cargo9b:Ljava/util/List;\n' + anchor)
        anchor = f'    invoke-direct {{v3, v4, v5, v6, v2}}, {O}-><init>(IIIZ)V'
        return one(text, anchor, anchor + f'''
    iget-object v2, v3, {O}->cargo9b:Ljava/util/List;
    invoke-interface {{v2, v7}}, Ljava/util/List;->addAll(Ljava/util/Collection;)Z''')

    def desk(text):
        # 数量菜单和高级面板共用相同的按航路估算与缺货提示。
        advice = f'    invoke-static/range {{p0 .. p2}}, {C}->suggest({D}ILjava/lang/String;){C}'
        text = one(text, '.method private quantity(ILjava/lang/String;Ljava/lang/Runnable;)V\n    .registers 23',
                   '.method private quantity(ILjava/lang/String;Ljava/lang/Runnable;)V\n    .registers 24')
        text = span(text, '    .line 2140\n', '    .line 2143\n', advice + f'''
    move-result-object v0
    move-object/16 v19, v0
    iget v14, v0, {C}->lots:I

''')
        text = span(text, '    new-instance v0, Ljava/lang/StringBuilder;\n\n    const-string v1, "\\u6309\\u7f3a\\u53e3\\u9884\\u8ba2 "',
                    '    .line 2155\n', f'''    move-object/from16 v0, v19
    const-string v1, "按缺口预订 "
    invoke-virtual {{v0, v1}}, {C}->label(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v10

''')
        return span(text, '    .line 2123\n', '    .line 2128\n', advice + f'''
    move-result-object v0
    iget v1, v0, {C}->lots:I
    if-lez v1, :cond_173
    const-string v1, "\\n按缺口建议 "
    invoke-virtual {{v0, v1}}, {C}->label(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    invoke-virtual {{v2, v0}}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2

''')

    def trade(text):
        text = span(text, f'    new-instance v0, {M}', '    .line 548\n', f'''    add-int/lit8 v1, p1, 0x1
    const/4 v0, 0x0
    invoke-static {{p0, v1, v0}}, {F}->market({P}Game;IZ){M}
    move-result-object v0

''')
        text = span(text, f'    new-instance v4, {M}', '    .line 304\n', f'''    invoke-static {{p0, p1, v1}}, {F}->market({P}Game;IZ){M}
    move-result-object v4

''')
        anchor = f'    sget-object v4, {P}CampaignTrade;->estimateGame:{P}Game;'
        return one(text, anchor, f'''    invoke-static {{v0}}, {F}->playerPreview(I)Z
    move-result v4
    if-eqz v4, :production_input9b
    invoke-static {{v1, v2}}, {P}CampaignTrade;->preview({P}Game;I){M}
    move-result-object v4
    iget-object v4, v4, {M}->results:[{P}CampaignTrade$Result;
    aget-object v4, v4, v0
    return-object v4

    :production_input9b
''' + anchor)

    def figures(text):
        return one(text, f'''    iget v0, p0, {P}TradePanels399s$Figures;->domestic:I

    invoke-static {{v0}}, Ljava/lang/String;->valueOf(I)Ljava/lang/String;''', f'''    iget-wide v0, p0, {P}TradePanels399s$Figures;->domesticExact399s5:D

    invoke-static {{v0, v1}}, {P}Economy399s5;->exactNumber(D)Ljava/lang/String;''')

    def navy(text):
        anchor = f'    iput-object v2, v3, {N}->fleet:{V}'
        text = one(text, anchor, anchor + f'''
    new-instance v4, {U}
    invoke-direct {{v4, v1, v2}}, {U}-><init>({T}{V})V
    iput-object v4, v3, {N}->formation9b:{U}''')
        anchor = '    .line 425\n    :cond_31'
        text = one(text, anchor, anchor + f'''
    iget-object v7, v5, {N}->formation9b:{U}
    invoke-virtual {{v7, v1, v6}}, {U}->restore({T}{V})Z
    move-result v7
    if-eqz v7, :goto_1a''')
        # 快照失败不得继续发令或假装撤回成功。
        text = span(text, '    :try_end_7e\n    .catch Ljava/lang/RuntimeException; {:try_start_5 .. :try_end_7e}', '    :cond_82\n', '    goto/16 :goto_11\n\n')
        text = span(text, '    :try_end_9c\n    .catch Ljava/lang/RuntimeException; {:try_start_96 .. :try_end_9c}', '    if-lez v4, :cond_b4', '')
        return text.replace('    goto :goto_1a\n', '    goto/16 :goto_1a\n')

    edit('CampaignTrade$Market', market)
    edit('CampaignTrade$Market$ManualOrder', order)
    edit('TradeInfluence399s$Probe', probe)
    edit('TradeInfluence399s$Clearing', lambda text: one(text, f'{P}SubjectTrade399s;->canBuy({M}I)Z', f'{C}->canStock({M}I)Z'))
    edit('CampaignTrade$Desk', desk)
    edit('CampaignTrade', trade)
    edit('TradeDeskView400', figures)
    edit('NavalHome300$Undo', lambda text: one(text, '# instance fields', f'# instance fields\n.field formation9b:{U}'))
    edit('NavalHome300', navy)
