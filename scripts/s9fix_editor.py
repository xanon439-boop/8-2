"""v399s9 剧本编辑器修复。overlay 完成后处理原版菜单入口。"""
import re

P = 'Lage/of/civilizations2/jakowski/lukasz/'
HISTORY = P + 'CFG;->lCreateScenario_UndoAssignProvincesCivID:Ljava/util/List;'
RESET = '    invoke-static {}, ' + P + 'AssignTools400;->resetHistory()V'
RESET_CORE = '    invoke-static {}, ' + P + 'CoreBatch400;->resetHistory()V'


def replace(text, old, new):
    if text.count(old) != 1:
        raise ValueError('编辑器补丁锚点不唯一 ' + old[:110])
    return text.replace(old, new)


def apply(root):
    files = {}

    def load(name):
        return (root / (name + '.smali')).read_text(encoding='utf-8')

    name = 'Menu_CreateScenario_Cores_SetUp'
    text = load(name)
    # 画刷 v1 为当前省号，v3 为该省核心列表下标。原逻辑最后读属主但没有写数据。
    start = text.index('    invoke-virtual {v2}, ' + P + 'Province;->getCore()' + P +
                       'Province_Core;\n\n    move-result-object v6\n\n    invoke-virtual {v6, v3, v4}, ' +
                       P + 'Province_Core;->setCoreType(')
    stop = text.index('    move-result v2\n', start) + len('    move-result v2\n')
    method = P + 'CoreBatch400;->setType(II' + P + 'Province_CoreType;)V'
    text = text[:start] + '    invoke-static {v1, v3, v4}, ' + method + '\n' + text[stop:]
    start = text.index('    invoke-virtual {v1, v0, v2}, ' + P + 'Province_Core;->setCoreType(')
    stop = text.index('    invoke-virtual {p0, p1}, ' + P + 'SliderMenu;->getMenuElement(', start)
    text = (text[:start] + '    sget-object v1, ' + P + 'CFG;->game:' + P + 'Game;\n\n'
            '    invoke-virtual {v1}, ' + P + 'Game;->getActiveProvinceID()I\n\n'
            '    move-result v1\n\n    invoke-static {v1, v0, v2}, ' + method + '\n\n' + text[stop:])
    # 手工改动后不得再用旧批量快照覆盖新内容。
    files[name], count = re.subn(r'(?m)^    invoke-virtual .*Province_Cores_GameData;->(?:removeCore|updatePercOfPopulation)\(.*$',
                                 lambda m: m[0] + '\n\n' + RESET_CORE, text)
    if count != 5:
        raise ValueError('核心编辑菜单写入路径有变化')

    # 新开局与编辑器都先预建属主核心。仅替换从 _C 取 Type 的三处，不改普通游戏新增核心。
    name = 'Game_Scenarios'
    text = load(name)
    files[name], count = re.subn(
        r'(Province_Cores_Civs_GameData;->Type:[^\n]+\n\n    )invoke-virtual (\{[^}]+\}, )' +
        re.escape(P + 'Province_Core;->addNewCore(II' + P + 'Province_CoreType;)V'),
        lambda m: m[1] + 'invoke-static ' + m[2] + P + 'CoreBatch400;->loadCore(' +
        P + 'Province_Core;II' + P + 'Province_CoreType;)V', text)
    if count != 3:
        raise ValueError('剧本核心类型读取路径有变化')

    name = 'Menu_CreateScenario_Assign'
    text = load(name)
    stop = text.index('    invoke-virtual {p1, v0}, ' + P + 'Province_Cores_GameData;->clearCoresData(I)V')
    start = text.rindex('    sget-object p1, ' + P + 'CFG;->province_Cores_GameData:', 0, stop)
    files[name] = text[:start] + text[text.index('\n\n', stop) + 2:]

    # 只移除 CFG 逐条裁剪逻辑，由 beforePaint 按整笔淘汰旧记录。
    name = 'CFG'
    text = load(name)
    start = text.index('    sget-object v0, ' + HISTORY, text.index(' addUndoAssignProvinces(II)V'))
    stop = text.index('    sget-object v0, ' + HISTORY + '\n\n    new-instance v1, ' +
                      P + 'Undo_AssignProvinceCiv;', start)
    if '0x1f3' not in text[start:stop] or 'List;->remove(I)' not in text[start:stop]:
        raise ValueError('原版撤销表上限逻辑有变化')
    files[name] = text[:start] + text[stop:]

    # 新建、加载、退出和删除文明统一清表。进入二级菜单不切换剧本，保留当前历史。
    init = '    sput-object v0, ' + HISTORY
    for name in ('Menu_GameEditor', 'Menu_Games', 'Menu_Editor_Scenarios'):
        files[name] = replace(load(name), init, init + '\n\n' + RESET)

    def clear(reg):
        return ('    sget-object ' + reg + ', ' + HISTORY + '\n\n    invoke-interface {' +
                reg + '}, Ljava/util/List;->clear()V')

    name = 'Menu_Editor_Scenarios'
    for reg in ('v0', 'p1'):
        files[name] = replace(files[name], clear(reg), RESET)
    name = 'Menu_Editor'
    text = load(name)
    start = text.index('    sget-object v0, ' + HISTORY)
    stop = text.index('    invoke-interface {v0}, Ljava/util/List;->clear()V', start)
    files[name] = text[:stop] + RESET + text[text.index('\n', stop):]
    name = 'Game'
    update = '    invoke-virtual {v0, p1}, ' + P + 'Province_Cores_GameData;->updateAfterRemove(I)V'
    files[name] = replace(load(name), update, RESET + '\n\n' + update)
    for name, reg in [('Hub347', 'v0'), ('Menu_CreateScenario_Settings_Top', 'v0'),
                      ('Menu_CreateScenario_Civilizations', 'p1')]:
        files[name] = replace(load(name), clear(reg) + '\n\n', '')
    name = 'Menu_CreateScenario_Colonization'
    files[name] = replace(load(name), '    new-instance v0, Ljava/util/ArrayList;\n\n'
                          '    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V\n\n' + init + '\n\n', '')

    name = 'EventEditorUi$Editor'
    files[name] = replace(load(name), 'tag:kr_RUS_popular_anger', 'tag:spirit_id')
    for name, text in files.items():
        (root / (name + '.smali')).write_text(text, encoding='utf-8')
