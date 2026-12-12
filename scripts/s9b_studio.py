"""游戏内省份设置和制作台开局配置共用同一总人口换算。"""
P = 'Lage/of/civilizations2/jakowski/lukasz/'


def apply(pkg):
    for name, province, amount in (('IndustryUi$Panel$53', 'v0', 'p1'),
                                   ('ScenarioStudioProvinceStats', 'p0', 'p2')):
        path = pkg / (name + '.smali')
        code = path.read_text()
        call = P + 'Province_Population;->setPopulationOfCivID(II)Z'
        assert code.count(call) == 1, name
        end = code.index(call) + len(call)
        start = code.rindex(f'    invoke-virtual {{{province}}}, {P}Province;->getPopulationData()', 0, end)
        assert code[start:end].count('double-to-int') == 1
        code = code[:start] + f'''    double-to-int {amount}, {amount}

    invoke-static {{{province}, {amount}}}, {P}ProvinceTotals399s9b;->set({P}Province;I)V''' + code[end:]
        path.write_text(code)
