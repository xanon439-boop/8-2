"""v399s9b 剧本读入、编辑器核心与占比。仅修改非序列化载入对象与调用入口。"""
import re

P = 'Lage/of/civilizations2/jakowski/lukasz/'
PARTS = P + 'ScenarioParts399b;'
FILL = P + 'ScenarioMapFiles$FillData;'
SCENARIOS = P + 'Game_Scenarios;'
CFG = P + 'CFG;'
TYPE = P + 'Province_CoreType;'
DATA = P + 'Province_Cores_GameData;'


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError('剧本编辑器补丁入口不唯一 ' + old[:100])
    return text.replace(old, new)


def body(text, signature, code):
    start = text.index('\n', text.index('.method protected final ' + signature)) + 1
    end = text.index('.end method', start)
    return text[:start] + code.strip('\n') + '\n' + text[end:]


def apply(pkg):
    files = {}

    def load(name):
        path = pkg / (name + '.smali')
        files[path] = path.read_text(encoding='utf-8')
        return path

    # 与主档、归属共用原有 I/O 边界。附表解析失败仍由 loadSelected 回报并撤销选择。
    field = 'editorParts399b:' + PARTS
    f = load('ScenarioMapFiles$FillData')
    files[f] = once(files[f], '# instance fields', '# instance fields\n.field ' + field + '\n')
    f = load('ScenarioMapFiles')
    text = files[f]
    method = text.index(' loadSelected(' + P + 'Game;' + SCENARIOS + 'Z)')
    start = text.index('    if-eqz p1, :cond_8e', method)
    text = text[:start] + '    move v8, p1\n\n' + text[start:]
    call = '    invoke-direct {p1, v7, p0}, ' + FILL + '-><init>(' + P + 'Scenario_GameData;Ljava/util/List;)V'
    files[f] = once(text, call, call + f"""

    invoke-interface {{p0}}, Ljava/util/List;->size()I
    move-result v0
    invoke-virtual {{v7}}, {P}Scenario_GameData;->getCivSize()I
    move-result v4
    move-object v5, v1
    move-object v2, v1
    const/4 v6, 0x0
    new-instance v7, {PARTS}
    invoke-direct {{v7, v1, v8, v0, v4}}, {PARTS}-><init>(Ljava/lang/String;ZII)V
    iput-object v7, p1, {FILL}->{field}""")
    f = load('Game')
    files[f] = once(files[f], '    invoke-virtual {v2, p1}, ' + SCENARIOS + '->loadProvincesData(Z)V',
                    '    iget-object v3, p2, ' + FILL + '->' + field +
                    '\n\n    invoke-virtual {v3, v2, p1}, ' + PARTS + '->apply(' + SCENARIOS + 'Z)V')

    f = load('Game_Scenarios')
    text = files[f]
    # 原来的 true 路径在生成中途才解码 _C。现在由已验证的载入对象一次性供应。
    start = text.index('    sget-object v3, ' + CFG + '->game:', text.index('    if-eqz p1, :cond_143'))
    stop = text.index('    move v3, v2', start)
    if '->loadCoresData()V' not in text[start:stop]:
        raise ValueError('核心表读取入口已变更')
    text = text[:start] + text[stop:]
    text = body(text, 'loadProvincesData(Z)V', f"""
    .registers 2
    invoke-static {{p0, p1}}, {PARTS}->load({SCENARIOS}Z)V
    return-void""")
    for name, flag in [('loadCoresData', 0), ('loadCoresData_Editor', 1)]:
        text = body(text, name + '()V', f"""
    .registers 2
    const/4 v0, 0x{flag}
    invoke-static {{p0, v0}}, {PARTS}->loadCores({SCENARIOS}Z)V
    return-void""")
    # 编辑模式已在 apply 中处理同源覆盖，无需再从另一目录读取一遍。
    start = text.index('.method protected final editScenario(I)V')
    end = text.index('.end method', start)
    edit = text[start:end]
    old = edit.index('    :cond_11')
    tag = edit.index('    iget-object p1, p0, ' + SCENARIOS + '->lScenarios_TagsList:', old)
    edit = edit[:old] + '    :cond_11\n' + edit[tag:edit.index('    :try_start_83')] + '    return-void\n'
    files[f] = text[:start] + edit + text[end:]

    # 仍沿用 editScenario(I)V。该方法只在 tryLoadScenario 成功后提交非空剧本标签。
    # 在此之前不重置玩家、历史、军队和菜单。失败时恢复上个标签和回合。
    f = load('Menu_Editor_Scenarios')
    text = files[f]
    first = text.index('    sput-object v1, ' + CFG + '->chosen_AlphabetCharachter:')
    last = text.index('    invoke-virtual {v0, p1}, ' + SCENARIOS + '->editScenario(I)V', first)
    start = text.rindex('    sget-object v0, ' + CFG + '->game:', first, last)
    end = text.index('\n', last)
    tag = CFG + '->CREATE_SCENARIO_GAME_DATA_TAG:Ljava/lang/String;'
    turn = P + 'Game_Calendar;->TURN_ID:I'
    files[f] = text[:first] + f"""    sget-object v4, {tag}
    sget v5, {turn}
    sput-object v1, {tag}
""" + text[start:end] + f"""
    sget-object v0, {tag}
    if-nez v0, :editor_loaded_399b
    sput-object v4, {tag}
    sput v5, {turn}
    return-void

    :editor_loaded_399b
    const/4 v0, -0x1
""" + text[first:start] + text[end:]

    f = load('CoreBatch400')
    text = files[f]
    # 旧 _C 只有人口。读入已有属主时继承其类型，其他无类型项沿用原版 addNewCore(II)。
    start = text.index('    if-gez v0,', text.index('.method static loadCore('))
    text = text[:start] + f"""    if-nez p3, :explicit_type_399b
    if-gez v0, :keep_legacy_399b
    invoke-virtual {{p0, p1, p2}}, {P}Province_Core;->addNewCore(II)V
    :keep_legacy_399b
    return-void

    :explicit_type_399b
""" + text[start:]
    # 没有匹配的人口记录时，由 Save_Scenarios_Zetvl.buildData 保存类型。
    # 仅对原来完全隐式的单属主记录显式化 100%。
    start = text.index('.method static setType(')
    end = text.index('.end method', start)
    edit = text[start:end]
    edit = once(edit, '    if-eqz p1, :cond_33', f"""    if-nez p1, :row_found_399b
    invoke-virtual {{v0}}, {P}Province_Core;->getCivsSize()I
    move-result v0
    const/4 v2, 0x1
    if-ne v0, v2, :type_saved_399b
    sget-object v0, {CFG}->game:{P}Game;
    invoke-virtual {{v0, p0}}, {P}Game;->getProvince(I){P}Province;
    move-result-object v0
    invoke-virtual {{v0}}, {P}Province;->getCivID()I
    move-result v0
    if-eq v0, v1, :cond_33
    :type_saved_399b
    return-void
    :row_found_399b""")
    edit = once(edit, '    if-eqz v0, :cond_33', '    if-eqz v0, :type_saved_399b')
    files[f] = text[:start] + edit + text[end:]

    f = load('Menu_CreateScenario_Cores_SetUp')
    text = files[f]
    text = once(text, 'invoke-virtual {v4, v6, v1, p1, v0}, ' + DATA + '->updatePercOfPopulation(III' + TYPE + ')V',
                'invoke-static {v4, v6, v1, p1, v0}, ' + PARTS + '->editShare(' + DATA + 'III' + TYPE + ')V')
    # 仅替换读取核心人口后转百分比的四处，不改几何尺寸的取整。
    positions = list(re.finditer(r'->getPercOfPop\(II\)F', text))
    if len(positions) != 4:
        raise ValueError('核心占比读取路径变化')
    for pos in reversed(positions):
        item = re.search(r'    float-to-int ([vp]\d+), ([vp]\d+)', text[pos.end():])
        if not item or item.start() > 1100:
            raise ValueError('核心占比显示转换路径变化')
        text = text[:pos.end() + item.start()] + ('    invoke-static {' + item[2] +
                '}, Ljava/lang/Math;->round(F)I\n    move-result ' + item[1]) + text[pos.end() + item.end():]
    files[f] = text
    for path, value in files.items():
        path.write_text(value, encoding='utf-8')
