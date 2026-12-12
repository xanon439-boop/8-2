"""A1–A3 驻军处分与计划锁，E08 剧本编辑器按笔恢复驻军。"""
import re

P = 'Lage/of/civilizations2/jakowski/lukasz/'
STATE = P + 'DivisionModel$State;'
DIV = P + 'DivisionModel$Division;'
RES = P + 'DivisionModel$Resources;'
EDITS = P + 'ArmyEdits399s9b;'
STROKE = P + 'AssignStroke399s9b;'


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError('v399s9b army 锚点数量异常 ' + old)
    return text.replace(old, new)


def span(text, first, last, new):
    if text.count(first) != 1:
        raise ValueError('v399s9b army 找不到唯一片段 ' + first)
    left = text.index(first)
    right = text.index(last, left) + len(last)
    return text[:left] + new + text[right:]


def method(pkg, cls, name, edit):
    file = pkg / (cls + '.smali')
    text = file.read_text(encoding='utf-8')
    hits = list(re.finditer(r'^\.method [^\n]* ' + re.escape(name) + r'\([^\n]*\n(.*?)^\.end method',
                            text, re.MULTILINE | re.DOTALL))
    if len(hits) != 1:
        raise ValueError('v399s9b army 方法数量异常 ' + cls + '.' + name)
    start, end = hits[0].span(1)
    file.write_text(text[:start] + edit(text[start:end]) + text[end:], encoding='utf-8')


def can_disband(body):
    # 原有批量预览、提交和单师解散同时使用此判据。
    check = '    if-eqz p0, :cond_2e'
    return once(body, check, check + f'''

    iget v1, p0, {DIV}->volunteerFrom340:I
    if-gtz v1, :cond_2e
    iget v1, p0, {DIV}->volunteerTransit343:I
    if-gtz v1, :cond_2e''')


def dispose(body, merge):
    # 在权限、休整、容量等条件通过后再初始化人力台账。
    resource = 'p5' if merge else 'p3'
    init = '    invoke-static {' + resource + '}, ' + P + 'Manpower321;->before(' + RES + ')V'
    body = once(body, init, '')
    sync = '    invoke-static {p1}, ' + P + 'Equipment;->sync(' + DIV + ')V'
    body = once(body, sync, init + '\n\n' + sync)
    if not merge:
        call = '    invoke-static {p1, p3}, ' + P + 'DivisionModel;->canDisband275(' + DIV + RES + ')Z'
        return once(body, call, f'    invoke-static {{p1}}, {EDITS}->requireOwn({DIV})V\n\n' + call)
    check = '    if-eq p1, p2, :cond_107'
    body = once(body, check, check + f'\n\n    invoke-static {{p0, p1, p2}}, {EDITS}->checkMerge({STATE}{DIV}{DIV})V')
    # 只移除已被吸收师的关联记录。不能走解散返还人员及装备的路径。
    return span(body, '    iget-object p0, p0, ' + STATE + '->divisions:Ljava/util/List;',
                '    invoke-interface {p0, p2}, Ljava/util/List;->remove(Ljava/lang/Object;)Z',
                f'''    iget-object v0, p0, {STATE}->divisions:Ljava/util/List;
    invoke-interface {{v0, p2}}, Ljava/util/List;->remove(Ljava/lang/Object;)Z
    invoke-static {{p0, p2}}, {P}RefitCleanup279;->afterDisband({STATE}{DIV})V''')


def batch(body):
    check = '    :cond_7\n    new-instance v0, Ljava/util/LinkedHashSet;'
    req = P + 'DivisionDisband275$Request;'
    return once(body, check, f'''    :cond_7
    iget-object v0, p0, {req}->state:{STATE}
    iget-object v1, p0, {req}->world:{P}DivisionRuntime$World;
    invoke-static {{v0, v1, p1}}, {EDITS}->unchanged({STATE}{RES}Ljava/util/Map;)Z
    move-result v0
    if-nez v0, :army_batch_valid
    return-void

    :army_batch_valid
    new-instance v0, Ljava/util/LinkedHashSet;''')


def runtime(body):
    # 原版按省份人数分配额度，未纳入候选的师不消耗额度。
    return span(body, '    :try_start_2f', '    :catch_38\n    move-exception v2',
                f'''    invoke-static {{v2, v1}}, {P}DivisionModel;->canDisband275({DIV}{RES})Z
    move-result v4
    if-eqz v4, :cond_1b
    iget-wide v4, v2, {DIV}->id:J
    invoke-static {{v0, v4, v5, v1}}, {P}DivisionModel;->disband({STATE}J{RES})V
    sub-int/2addr p2, v3''')


def replay(redo):
    return f'''    .registers 1

    const/4 v0, {int(redo)}
    invoke-static {{v0}}, {STROKE}->replay(Z)I
    move-result v0
    if-ltz v0, :not_applied
    invoke-static {{v0}}, {P}AssignTools400;->finishStroke(I)V
    const/4 v0, 0x1
    return v0

    :not_applied
    const/4 v0, 0x0
    return v0
'''


def paint(body, fill):
    if fill:
        return span(body, '    invoke-virtual {v3}, ' + P + 'Province;->getCivID()I',
                    '    invoke-virtual {v3}, ' + P + 'Province;->uiEnsureCoreContainer()V',
                    f'    invoke-static {{v2, p1}}, {STROKE}->paint(II)V')
    return span(body, '    invoke-static {}, ' + P + 'AssignTools400;->beforePaint()V',
                '    invoke-virtual {p1}, ' + P + 'Province;->uiEnsureCoreContainer()V',
                f'''    sget p2, {P}CFG;->iCreateScenario_AssignProvinces_Civ:I
    invoke-static {{p1, p2}}, {STROKE}->paint(II)V''')


def feedback(body):
    # 不让冲突落回旧的逐省撤销，也不把它显示成空历史。
    for action in ('undoStroke', 'redo'):
        call = f'    invoke-static {{}}, {P}AssignTools400;->{action}()Z\n\n    move-result p0'
        body = once(body, call, call + f'''
    if-nez p0, :cond_36
    invoke-static {{}}, {STROKE}->showConflict()Z
    move-result p0''')
    return body


def apply(pkg):
    method(pkg, 'DivisionModel', 'canDisband275', can_disband)
    method(pkg, 'DivisionModel', 'disband', lambda b: dispose(b, False))
    method(pkg, 'DivisionModel', 'merge', lambda b: dispose(b, True))
    method(pkg, 'DivisionDisband275$Request', 'apply', batch)
    method(pkg, 'DivisionRuntime', 'disband', runtime)

    req = pkg / 'DivisionDisband275$Request.smali'
    text = req.read_text(encoding='utf-8')
    message = '请在有补给的安全地区停止移动并休整后解散'.encode('unicode_escape').decode()
    if text.count(message) != 2:
        raise ValueError('批量解散提示已变化')
    req.write_text(text.replace(message, '志愿军不能解散。本国师须在安全、有补给的地区停止移动并休整'), encoding='utf-8')

    method(pkg, 'AssignTools400', 'fill', lambda b: paint(b, True))
    method(pkg, 'Map_TouchManager$27', 'extraAction', lambda b: paint(b, False))
    method(pkg, 'AssignTools400', 'undoStroke', lambda _: replay(False))
    method(pkg, 'AssignTools400', 'redo', lambda _: replay(True))
    tools = pkg / 'AssignTools400.smali'
    text = once(tools.read_text(encoding='utf-8'), '"[I>;"', '"[' + STROKE + '>;"')
    tools.write_text(text, encoding='utf-8')
    method(pkg, 'AssignBar400', 'trigger', feedback)
    menu = pkg / 'Menu_CreateScenario_Assign.smali'
    call = f'    invoke-static {{}}, {P}AssignTools400;->undoStroke()Z\n\n    move-result p1'
    text = once(menu.read_text(encoding='utf-8'), call, call + f'''
    if-nez p1, :undo_ok
    invoke-static {{}}, {STROKE}->showConflict()Z
    move-result p1
    :undo_ok''')
    menu.write_text(text, encoding='utf-8')
