"""A1/A2 改编权限及员额，N1 舰队撤销，G1–G3 已聘将领和跨军调动。"""
import re

P = 'Lage/of/civilizations2/jakowski/lukasz/'
STATE = P + 'DivisionModel$State;'
DIV = P + 'DivisionModel$Division;'
WORLD = P + 'DivisionModel$Resources;'
COUNTRY = P + 'IndustryRules$Country;'
RULES = P + 'ArmyRules399s9c;'
LINE = P + 'LineTransfer;'
PLAN = P + 'BattlePlans$Plan;'
NAVY = P + 'NavalHome300;'
HIRES = STATE + '->hiredGenerals399s9c:Ljava/util/Set;'


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError('v399s9c army 锚点数量异常 ' + old)
    return text.replace(old, new)


def replace_span(text, first, last, new):
    left = text.index(first)
    right = text.index(last, left) + len(last)
    return once(text, text[left:right], new)


def edit(root, cls, name, change):
    path = root / (cls + '.smali')
    text = path.read_text(encoding='utf-8')
    match, = re.finditer(r'^\.method[^\n]* ' + re.escape(name) + r'\([^\n]*\n(.*?)^\.end method',
                         text, re.MULTILINE | re.DOTALL)
    start, end = match.span(1)
    path.write_text(text[:start] + change(text[start:end]) + text[end:], encoding='utf-8')


def own(d, tmp, skip):
    return f'''    invoke-static {{{d}}}, {RULES}->own({DIV})Z
    move-result {tmp}
    if-eqz {tmp}, :{skip}'''


def convert(body):
    gate = '    if-eqz v2, :cond_56'
    return once(body, gate, gate + f'''
    invoke-static {{v2}}, {RULES}->own({DIV})Z
    move-result v3
    if-nez v3, :own_division
    new-instance v2, Ljava/lang/IllegalArgumentException;
    const-string v3, "志愿军须由派遣国召回后才能改编"
    invoke-direct {{v2, v3}}, Ljava/lang/IllegalArgumentException;-><init>(Ljava/lang/String;)V
    throw v2
    :own_division''')


def unit(body):
    panel = P + 'DivisionUi$Panel;'
    button = f'    invoke-virtual {{p0, v2, v1}}, {panel}->button(Ljava/lang/String;Ljava/lang/Runnable;)V'
    first = r'    const-string v2, "\u6539\u7f16\u4e3a\uff1a"'
    body = once(body, first, own('v0', 'v2', 'visitor') + '\n' + first)
    last = r'    const-string v2, "\u5207\u6362\u6539\u7f16\u76ee\u6807"'
    index = body.index(button, body.index(last))
    return body[:index] + button + f'''
    goto :after_refit
    :visitor
    const-string v1, "志愿军须由派遣国召回后才能改编"
    invoke-virtual {{p0, v1}}, {panel}->text(Ljava/lang/String;)V
    :after_refit''' + body[index + len(button):]


def transfer(body):
    # 单师改编和批量换装在这里提交。预检失败不改变装备、编制和人力。
    sync = f'    invoke-static/range {{p0 .. p0}}, {P}Equipment;->sync({DIV})V'
    body = once(body, sync, f'''    invoke-static {{v0}}, {RULES}->own({DIV})Z
    move-result v3
    if-nez v3, :begin_refit
    return v3
    :begin_refit
''' + sync)
    body = replace_span(body, '    neg-int v3, v3', f'    invoke-interface {{v1, v3, v4}}, {WORLD}->manpower(J)V',
                        f'''    move/from16 v23, v4
    :try_start_c5
    invoke-static {{v0, v1, v2, v3}}, {RULES}->release({DIV}{WORLD}{COUNTRY}I)V''')
    stamp = f'    iput v1, v0, {DIV}->refillTurn:I'
    return once(body, stamp, stamp + f'''
    move-object/from16 v1, p2
    move-object/from16 v2, p3
    invoke-static {{v0, v1, v2}}, {RULES}->settle({DIV}{WORLD}{COUNTRY})V''')


def refits(root):
    edit(root, 'DivisionUi$Panel', 'unit', unit)
    edit(root, 'DivisionModel', 'convertUnit201', convert)
    edit(root, 'RefitTransfer', 'apply', transfer)
    for cls, name, d, tmp, skip, gate in (
        ('TemplateWorkbench', 'canConvert', 'p0', 'v0', 'cond_2e', '    .registers 3'),
        ('TemplateWorkbench', 'review', 'v3', 'v4', 'goto_16', f'    check-cast v3, {DIV}'),
        ('DivisionUi$Panel', 'saveTemplate', 'v6', 'v7', 'goto_80', f'    check-cast v6, {DIV}'),
        ('Ai318', 'candidate', 'p0', 'v0', 'cond_3f', '    if-eqz p0, :cond_3f'),
        ('FormationRefit', 'preview', 'p0', 'p1', 'cond_2f', '    if-lez p1, :cond_2f'),
        ('FormationRefit', 'validReview', 'p4', 'v0', 'cond_5c', '    if-lez v0, :cond_5c'),
        ('FormationRefit', 'beginReviewed', 'p4', 'p5', 'cond_d8', '    if-lez p5, :cond_d8'),
        ('FormationRefit', 'settle', 'v4', 'v6', 'cond_94', '    if-lez v6, :cond_94'),
    ):
        edit(root, cls, name, lambda b: once(b, gate, gate + '\n' + own(d, tmp, skip)))


def hires(root):
    cls = 'DivisionModel$State'
    path = root / (cls + '.smali')
    text = path.read_text(encoding='utf-8')
    if '.field private static final serialVersionUID:J = 0x1L' not in text:
        raise ValueError('师状态序列化版本不匹配')
    fields = '.field armySlots:Ljava/util/Map;'
    path.write_text(once(text, fields, '.field hiredGenerals399s9c:Ljava/util/Set;\n\n' + fields), encoding='utf-8')
    edit(root, cls, '<init>', lambda b: once(b, '    return-void', f'''    new-instance v0, Ljava/util/HashSet;
    invoke-direct {{v0}}, Ljava/util/HashSet;-><init>()V
    iput-object v0, p0, {HIRES}
    return-void'''))
    edit(root, cls, 'readObject', lambda b: once(b, '    return-void', f'''    iget-object p1, p0, {HIRES}
    invoke-static {{p0, p1}}, {RULES}->restoreHires({STATE}Ljava/util/Set;)Ljava/util/Set;
    move-result-object p1
    iput-object p1, p0, {HIRES}
    return-void'''))
    # 读取及收费写入都取当前国家的状态。原有战线在任判断保留。
    first = f'    sget-object v0, {P}Generals;->HIRED:Ljava/util/Map;'
    edit(root, 'Generals', 'assignOriginal', lambda b: replace_span(b, first, '    :cond_4c',
         f'''    invoke-static {{p0}}, {P}DivisionRuntime;->state(I){STATE}
    move-result-object v0
    iget-object v0, v0, {HIRES}'''))

    def is_hired(body):
        body = replace_span(body, first, '    :cond_19', '    const/4 v1, 0x1')
        # 载入后 UI 可能早于 DivisionRuntime.running 开始询价，报价不能创建新的师状态。
        body = replace_span(body, f'    invoke-static {{p0}}, {P}DivisionRuntime;->active(I)Z',
                            '    move-result-object p0', f"""    invoke-static {{p0}}, {P}FrontlineRules;->valid(I)Z
    move-result v0
    if-eqz v0, :cond_49
    sget-object v0, {P}CFG;->game:{P}Game;
    invoke-virtual {{v0, p0}}, {P}Game;->getCiv(I){P}Civilization;
    move-result-object p0
    iget-object p0, p0, {P}Civilization;->civGameData:{P}Save_Civ_GameData;
    iget-object p0, p0, {P}Save_Civ_GameData;->divisionState:{STATE}
    if-eqz p0, :cond_49""")
        anchor = f'    iget-object p0, p0, {STATE}->battlePlans:Ljava/util/List;'

        return once(body, anchor, f'''    iget-object v0, p0, {HIRES}
    invoke-interface {{v0, p1}}, Ljava/util/Set;->contains(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :check_plan
    return v1
    :check_plan
''' + anchor)
    edit(root, 'Generals', 'isHired', is_hired)


def lines(root):
    # eligible 同时用于名单、快速分兵和最终确认。战线的玩家由 valid 复核。
    gate = '    if-eqz p1, :cond_1e'
    edit(root, 'LineTransfer', 'eligible', lambda b: replace_span(b, gate, '    if-lez v0, :cond_1e', gate + f'''
    iget v0, p0, {LINE}->c:I
    invoke-static {{p1, v0, v0}}, {P}Army378Ops;->fieldUnit({DIV}II)Z
    move-result v0
    if-eqz v0, :cond_1e'''))
    for name, src in (('sources', 'v3'), ('commit', 'p1')):
        first = f'    invoke-static {{{src}}}, {P}Assignments;->locked({PLAN})Z'
        last = f'    invoke-static {{{src}}}, {P}Marshal389Ui;->managed({PLAN})Z' if name == 'sources' else first
        edit(root, 'LineTransfer', name, lambda b: replace_span(b, first, last,
             f'    invoke-static {{p0, {src}}}, {RULES}->locked({LINE}{PLAN})Z'))


def navy(root):
    clear = f'    sput-object v1, {P}NavalRules;->cachedGame:Ljava/lang/Object;'
    edit(root, 'NavalRules', 'reset', lambda b: once(b, clear, clear + f'''
    sput-object v1, {NAVY}->undo:Ljava/util/List;
    sput-object v1, {NAVY}->undoGame:{P}Game;'''))
    # 入口只读同一个快照引用，切档并发清理时不重新取全局列表。
    def available(body):
        body = once(body, '    .registers 2', '    .registers 3')
        body = once(body, '    sget-object v0, ' + NAVY + '->undo:', '    sget-object v1, ' + NAVY + '->undo:')
        body = once(body, '    if-eqz v0, :cond_18', '    if-eqz v1, :cond_18')
        return once(body, '    const/4 p0, 0x1', f"""    sget p0, {NAVY}->undoCiv:I
    invoke-static {{p0, v1}}, {P}FormationUndo9b;->valid(ILjava/util/List;)Z
    move-result p0""")
    edit(root, 'NavalHome300', 'undoAvailable', available)
    # 直接提交也必须通过整批身份校验，且校验和恢复共用海军锁。
    edit(root, 'NavalHome300', 'undoLast', lambda b: replace_span(
        b, f'    sget-object v0, {NAVY}->undo:Ljava/util/List;', '    :try_start_d', f'''    const-class v2, {P}NavalRules;
    monitor-enter v2
    :try_start_d
    const/4 v4, 0x0
    sget v1, {NAVY}->undoCiv:I
    invoke-static {{v1}}, {NAVY}->undoAvailable(I)Z
    move-result v3
    sget-object v0, {NAVY}->undo:Ljava/util/List;
    const/4 v5, 0x0
    sput-object v5, {NAVY}->undo:Ljava/util/List;
    if-eqz v3, :cond_9f'''))


def apply(root):
    refits(root)
    hires(root)
    lines(root)
    navy(root)
