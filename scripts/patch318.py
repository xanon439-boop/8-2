#!/usr/bin/env python3
"""v318 补丁：在 v317 的 smali（baksmali 反汇编 v317 classes.dex 所得）上原地修改。
用法：python3 -I patch318.py <smali 目录>
每处替换要求原文恰好出现一次，否则失败退出。"""
import os, sys

ROOT = sys.argv[1]
PKG = 'age/of/civilizations2/jakowski/lukasz/'
L = 'Lage/of/civilizations2/jakowski/lukasz/'
log = []


def path(cls):
    return os.path.join(ROOT, PKG + cls + '.smali')


def read(cls):
    with open(path(cls), encoding='utf-8') as f:
        return f.read()


def write(cls, text):
    with open(path(cls), 'w', encoding='utf-8') as f:
        f.write(text)


def replace(cls, old, new, what):
    t = read(cls)
    n = t.count(old)
    if n != 1:
        sys.exit('补丁失败：%s：%s（出现 %d 次）' % (cls, what, n))
    write(cls, t.replace(old, new))
    log.append('%s：%s' % (cls, what))


def method_span(text, header):
    i = text.find(header)
    if i < 0 or text.find(header, i + 1) >= 0:
        sys.exit('补丁失败：方法 %s 不唯一' % header)
    j = text.index('.end method', i)
    return i, j


def replace_in_method(cls, header, old, new, what):
    t = read(cls)
    i, j = method_span(t, header)
    body = t[i:j]
    n = body.count(old)
    if n != 1:
        sys.exit('补丁失败：%s.%s：%s（出现 %d 次）' % (cls, header, what, n))
    write(cls, t[:i] + body.replace(old, new) + t[j:])
    log.append('%s：%s' % (cls, what))


# ---------------------------------------------------------------- G1 统计图表“工业”页签
replace('Menu_InGame_GraphManager', '.method private static final updateGraph(' + L + 'MenuElement;)V',
        '.method static final updateGraph(' + L + 'MenuElement;)V', 'updateGraph 改为包内可见')
replace_in_method('Menu_InGame_GraphManager', '.method protected static final setActiveGraphID(I)V',
    '    .registers 27\n',
    '    .registers 27\n\n    invoke-static/range {p0 .. p0}, ' + L + 'Industry318;->open(I)Z\n\n    move-result v1\n\n'
    '    if-eqz v1, :cond_ind318\n\n    return-void\n\n    :cond_ind318\n', '工业页签入口')
replace('Graph_Vertical_Data', '.field private iCivID:I', '.field iCivID:I', 'iCivID 包内可见')
replace('Graph_Vertical_Data', '.field private lValues:Ljava/util/List;', '.field lValues:Ljava/util/List;', 'lValues 包内可见')
replace_in_method('Graph_Vertical_Data', '.method protected final buildConstructedBuildingsData()V',
    '    .registers 5\n',
    '    .registers 5\n\n    invoke-static {p0}, ' + L + 'Industry318;->build(' + L + 'Graph_Vertical_Data;)Z\n\n'
    '    move-result v0\n\n    if-eqz v0, :cond_ind318\n\n    return-void\n\n    :cond_ind318\n', '工业数据')
replace_in_method('Graph_Vertical', '.method protected final buildData()V',
    '    :cond_38e\n    sget-object v2, ' + L + 'CFG;->langManager:' + L + 'LanguageManager;\n\n'
    '    const-string v3, "ConstructedBuildings"\n',
    '    :cond_38e\n    invoke-static {v0, v1}, ' + L + 'Industry318;->legend(Ljava/util/List;Ljava/util/List;)Z\n\n'
    '    move-result v2\n\n    if-nez v2, :cond_ind318\n\n'
    '    sget-object v2, ' + L + 'CFG;->langManager:' + L + 'LanguageManager;\n\n'
    '    const-string v3, "ConstructedBuildings"\n', '工业图例')
replace_in_method('Graph_Vertical', '.method protected final buildData()V',
    '    invoke-interface {v1, v2}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n\n'
    '    new-instance v2, ' + L + 'Graph_Vertical_Info;\n\n    invoke-virtual {p0}, ' + L + 'MenuElement;->getWidth()I\n\n'
    '    move-result v3\n\n    sget v7, ' + L + 'CFG;->TEXT_HEIGHT:I\n\n    int-to-float v7, v7\n\n    mul-float/2addr v7, v4\n\n'
    '    float-to-int v7, v7\n\n    sget v8, ' + L + 'CFG;->PADDING:I\n\n    mul-int/lit8 v8, v8, 0x2\n\n    add-int/2addr v7, v8\n\n'
    '    sub-int/2addr v3, v7\n\n    invoke-direct {v2, v0, v1, v3, v6}, ' + L + 'Graph_Vertical_Info;-><init>(Ljava/util/List;Ljava/util/List;IZ)V\n\n'
    '    iput-object v2, p0, ' + L + 'Graph_Vertical;->verticalInfo:' + L + 'Graph_Vertical_Info;\n\n    goto/16 :goto_55c\n\n    :cond_3be\n',
    '    invoke-interface {v1, v2}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n\n    :cond_ind318\n'
    '    new-instance v2, ' + L + 'Graph_Vertical_Info;\n\n    invoke-virtual {p0}, ' + L + 'MenuElement;->getWidth()I\n\n'
    '    move-result v3\n\n    sget v7, ' + L + 'CFG;->TEXT_HEIGHT:I\n\n    int-to-float v7, v7\n\n    mul-float/2addr v7, v4\n\n'
    '    float-to-int v7, v7\n\n    sget v8, ' + L + 'CFG;->PADDING:I\n\n    mul-int/lit8 v8, v8, 0x2\n\n    add-int/2addr v7, v8\n\n'
    '    sub-int/2addr v3, v7\n\n    invoke-direct {v2, v0, v1, v3, v6}, ' + L + 'Graph_Vertical_Info;-><init>(Ljava/util/List;Ljava/util/List;IZ)V\n\n'
    '    iput-object v2, p0, ' + L + 'Graph_Vertical;->verticalInfo:' + L + 'Graph_Vertical_Info;\n\n    goto/16 :goto_55c\n\n    :cond_3be\n',
    '工业图例跳转点')
replace_in_method('Menu_InGame_FlagAction_GraphModes', '.method protected constructor <init>()V',
    '    new-instance v1, ' + L + 'Button_Transparent;\n',
    '    invoke-static {v13}, ' + L + 'Industry318;->tab(Ljava/util/ArrayList;)V\n\n    new-instance v1, ' + L + 'Button_Transparent;\n',
    '工业页签按钮')

# ---------------------------------------------------------------- A1 电脑陆军：主攻方向、胜算门槛、补给、包围圈、改编
replace_in_method('AiAssault288', '.method static attack(ILjava/util/List;)I',
    'invoke-static {v0, v3, v7, v9}, ' + L + 'BattlePlans;->issue(IIILjava/util/List;)Z',
    'invoke-static {v0, v3, v7, v9}, ' + L + 'Ai318;->issue(IIILjava/util/List;)Z', '进攻前核对胜算')
replace_in_method('AiAssault288$Target', '.method constructor <init>(II)V',
    '    iput-wide p1, p0, ' + L + 'AiAssault288$Target;->score:D\n',
    '    iget v0, p0, ' + L + 'AiAssault288$Target;->id:I\n\n    invoke-static {v0}, ' + L + 'Ai318;->bonus(I)D\n\n'
    '    move-result-wide v0\n\n    add-double/2addr p1, v0\n\n'
    '    iput-wide p1, p0, ' + L + 'AiAssault288$Target;->score:D\n', '主攻方向、包围圈加分')
replace_in_method('BattlePlans', '.method static aiCore(I)V',
    '    invoke-static {p0, v2}, ' + L + 'AiAssault288;->attack(ILjava/util/List;)I\n',
    '    invoke-static {p0, v2}, ' + L + 'Ai318;->prepare(ILjava/util/List;)V\n\n'
    '    invoke-static {p0, v2}, ' + L + 'AiAssault288;->attack(ILjava/util/List;)I\n', '挑选主攻方向')
replace_in_method('BattlePlans', '.method static aiCore(I)V',
    '    sget-object v0, ' + L + 'BattlePlans;->aiTurns:Ljava/util/Map;\n\n    invoke-static {p0}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;\n\n    move-result-object v1\n\n    sget v2,',
    '    invoke-static {p0}, ' + L + 'Ai318;->refit(I)I\n\n'
    '    sget-object v0, ' + L + 'BattlePlans;->aiTurns:Ljava/util/Map;\n\n    invoke-static {p0}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;\n\n    move-result-object v1\n\n    sget v2,',
    '纯步兵师改编')

print('\n'.join(log))
print('补丁项：%d' % len(log))
