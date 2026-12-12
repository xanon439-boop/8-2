"""v399s9c 保留原序列化结构，统一游戏和制作台的国家、核心人口口径。"""

P = 'Lage/of/civilizations2/jakowski/lukasz/'


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError("编辑器补丁入口不唯一 " + old)
    return text.replace(old, new)


def apply(root):
    path = root / 'ScenarioStudioNative.smali'
    text = path.read_text()
    start = text.index('.method private static population(')
    end = text.index('.end method', start)
    # initPopulations 为原生国家槽表，0 是中立槽，最高槽号等于国家数量。
    code = once(text[start:end], 'add-int/lit8 v4, p1, -0x1', 'move v4, p1')
    code = once(code, '    :cond_79\n', '    :cond_79\n    move p1, p2\n')
    code = once(code, r'\u5f00\u5c40\u4eba\u53e3\u7701\u4efd', '开局人口国家槽')
    path.write_text(text[:start] + code + text[end:])

    path = root / 'Menu_CreateScenario_Cores_SetUp.smali'
    text = path.read_text()
    # v0、v1、v5 保存人口表、省号和文明槽。在 getPercOfPop 覆盖 v0 前取得同一项的上限。
    call = '    invoke-virtual {v0, v1, v5}, ' + P + 'Province_Cores_GameData;->getPercOfPop(II)F'
    text = once(text, call, f'''    invoke-static {{v0, v1, v5}}, {P}ScenarioParts399b;->shareMax({P}Province_Cores_GameData;II)I
    move-result v19

''' + call)
    path.write_text(once(text, '    const/16 v19, 0x64\n', ''))

    path = root / 'Province_Cores_Provinces_GameData.smali'
    text = path.read_text()
    start = text.index('\n', text.index('.method protected final updateCorePercOfPopulation(II)V'))
    end = text.index('.end method', start)
    if 'rsub-int/lit8 v9, v9, 0x64' not in text[start:end]:
        raise ValueError("核心份额分配入口已变更")
    path.write_text(text[:start] + f'''
    .registers 3
    invoke-static {{p0, p1, p2}}, {P}ScenarioParts399b;->updateShare({P}Province_Cores_Provinces_GameData;II)V
    return-void
''' + text[end:])
