"""原生编辑器按新建、载入和删国三种实际操作维护开局数据。"""

P = 'Lage/of/civilizations2/jakowski/lukasz/'


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError("编辑器补丁入口不唯一 " + old)
    return text.replace(old, new)


def apply(pkg):
    path = pkg / 'Menu_Editor_Scenarios.smali'
    field = f'    sput-object p1, {P}CFG;->province_Cores_GameData:{P}Province_Cores_GameData;'
    path.write_text(once(path.read_text(), field, field + f"""
    new-instance p1, {P}Save_Scenarios_Zetvl;
    invoke-direct {{p1}}, {P}Save_Scenarios_Zetvl;-><init>()V
    sput-object p1, {P}CFG;->scenarioZetvl:{P}Save_Scenarios_Zetvl;"""))

    # 保持私有字段和序列化签名不变，原生 removeCore 同时维护类型、起始回合和历史回合。
    path = pkg / 'Province_Core.smali'
    path.write_text(path.read_text() + f"""
.method final removeCountryEditor399d(I)V
    .registers 3
    invoke-virtual {{p0, p1}}, {P}Province_Core;->removeCore(I)V
    iget-object v0, p0, {P}Province_Core;->lCivs:Ljava/util/List;
    invoke-static {{v0, p1}}, {P}EditorSlots399d;->shift(Ljava/util/List;I)V
    iget-object v0, p0, {P}Province_Core;->lOwnership_Civs:Ljava/util/List;
    invoke-static {{v0, p1}}, {P}EditorSlots399d;->shift(Ljava/util/List;I)V
    return-void
.end method
""")
    path = pkg / 'Save_Scenarios_Zetvl.smali'
    path.write_text(path.read_text() + f"""
.method final removeCountryEditor399d(I)V
    .registers 3
    invoke-static {{p0, p1}}, {P}EditorSlots399d;->removePopulation({P}Save_Scenarios_Zetvl;I)F
    move-result v0
    iput v0, p0, {P}Save_Scenarios_Zetvl;->maxInitPop:F
    return-void
.end method
""")

    path = pkg / 'Game.smali'
    text = path.read_text()
    start = text.index('.method public final createScenarioClearCivilizations()V')
    end = text.index('.end method', start)
    clear = f'    invoke-virtual {{v2, v0}}, {P}Province;->setCivID_LoadScenario(I)V'
    text = text[:start] + once(text[start:end], clear, clear + f"""
    invoke-virtual {{v2}}, {P}Province;->resetCore()V""") + text[end:]

    # 不在循环内先降号再按 ID 删除。原 3 槽先降为 2 会和待删 2 槽碰撞。
    start = text.index('.method public final createScenarioRemoveCivilization(I)V')
    end = text.index('.end method', start)
    method = text[start:end]
    first = method.index('    :goto_214\n')
    last = method.index('    :cond_310\n', first)
    if method[first:last].count('Province_Core;->setCivID_Editor(II)V') != 2:
        raise ValueError("内置删国的核心重排入口已变化")
    method = method[:first] + f"""    :goto_214
    iget v3, p0, {P}Game;->iProvincesSize:I
    if-ge v0, v3, :cond_310
    invoke-virtual {{p0, v0}}, {P}Game;->getProvince(I){P}Province;
    move-result-object v3
    invoke-virtual {{v3}}, {P}Province;->getCivID()I
    move-result v4
    if-lt v4, p1, :editor_cores
    if-eq v4, p1, :editor_neutral
    sub-int/2addr v4, v2
    invoke-virtual {{v3, v4}}, {P}Province;->setCivID_Just(I)V
    goto :editor_cores
    :editor_neutral
    invoke-virtual {{v3, v1}}, {P}Province;->setCivID_Just(I)V
    invoke-virtual {{v3}}, {P}Province;->updateProvinceBorder()V
    :editor_cores
    invoke-virtual {{v3}}, {P}Province;->getCore(){P}Province_Core;
    move-result-object v3
    if-eqz v3, :editor_next
    invoke-virtual {{v3, p1}}, {P}Province_Core;->removeCountryEditor399d(I)V
    :editor_next
    add-int/lit8 v0, v0, 0x1
    goto :goto_214
""" + method[last:]
    method = once(method, '    :cond_310\n', f"""    :cond_310
    sget-object v0, {P}CFG;->scenarioZetvl:{P}Save_Scenarios_Zetvl;
    invoke-virtual {{v0, p1}}, {P}Save_Scenarios_Zetvl;->removeCountryEditor399d(I)V
""")
    path.write_text(text[:start] + method + text[end:])

    # 中立地块也可以有独立的民族份额。与其他省份一样，仅在重排后没有份额时移除整行。
    path = pkg / 'Province_Cores_GameData.smali'
    text = path.read_text()
    start = text.index('.method protected final updateAfterRemove(I)V')
    end = text.index('.end method', start)
    method = text[start:end]
    first = method.index(f'    sget-object v1, {P}CFG;->game:')
    last = method.index('    :cond_29\n', first)
    method = method[:first] + '    const/4 v2, 0x1\n' + method[last:]
    method = once(method, '    goto :goto_27', '    move v0, v3')
    path.write_text(text[:start] + method + text[end:])
