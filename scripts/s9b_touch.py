"""在行高仍按完整列表计算时复位惯性，并让初始选中项进入视口。"""


def apply(pkg):
    prefix = 'Lage/of/civilizations2/jakowski/lukasz/'
    signature = f'positionList({prefix}SliderMenu;I)V'
    guard = (pkg / 'ModalGuard399s9.smali').read_text(encoding='utf-8')
    if signature not in guard:
        raise ValueError('缺少 v399s9b 的 ModalGuard399s9.positionList')
    for name in ('SpiritPanel399s9', 'PartyPanel399s9'):
        path = pkg / (name + '.smali')
        text = path.read_text(encoding='utf-8')
        owner = prefix + name + ';'
        start = text.index('.method private bind(')
        end = text.index('.end method', start)
        bind = text[start:end]
        anchor = (f'    invoke-virtual/range {{v0 .. v8}}, {owner}->initMenu('
                  f'{prefix}SliderMenuTitle;IIIILjava/util/List;ZZ)V\n')
        finish = f'    iput-boolean v0, v9, {owner}->measuringRows:Z'
        if bind.count(anchor) != 1 or bind.count(finish) != 2:
            raise ValueError(f'{name}.bind 的行测量结构已变化')
        if not bind.index(finish) < bind.index(anchor) < bind.rindex(finish):
            raise ValueError(f'{name}.initMenu 不在行测量阶段')
        # v9 是面板本身。原指令随后用 const/4 重写 v0，复用此寄存器。
        hook = (f'\n    iget v0, v9, {owner}->selected:I\n\n'
                f'    invoke-static {{v9, v0}}, {prefix}ModalGuard399s9;->{signature}\n')
        if anchor + hook in bind:
            continue
        if not bind.split(anchor)[1].lstrip().startswith('const/4 v0, 0x0'):
            raise ValueError(f'{name}.bind 初始定位点 v0 不可复用')
        bind = bind.replace(anchor, anchor + hook)
        path.write_text(text[:start] + bind + text[end:], encoding='utf-8')
