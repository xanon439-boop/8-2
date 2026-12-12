"""v399s9 外交旧入口与电脑保障。Java 规则覆盖后执行。"""
from pathlib import Path

P = 'Lage/of/civilizations2/jakowski/lukasz/'
CTX = P + 'DiplomaticActions$Context;'


def apply(root: Path):
    # 旧确认回调已核对对象、回合和原期限，提交时也要检查满期、余额和写回值。
    path = root / 'DiplomacyTransition.smali'
    text = path.read_text(encoding='utf-8')
    start = text.index('    .line 88\n', text.index(f'.method private static commitGuarantee({CTX}I)V'))
    end = text.index('    .line 92\n', start)
    if text[start:end].count('->setGuarantee(III)Z') != 1:
        raise ValueError('旧保障流程已变化')
    text = text[:start] + f'''    iget v0, p0, {CTX}->player:I
    iget v1, p0, {CTX}->target:I
    invoke-static {{v0, v1}}, {P}Dip400;->doGuarantee(II)Ljava/lang/String;
    move-result-object v0
    if-eqz v0, :guarantee_written
    invoke-static {{v0}}, {P}FieldTouch;->note(Ljava/lang/String;)V
    return-void

    :guarantee_written
''' + text[end:]
    path.write_text(text, encoding='utf-8')

    # 电脑只在读回实际保障期正确后扣点。setter 返回值只表示是否撤销了保障。
    path = root / 'Ai355.smali'
    text = path.read_text(encoding='utf-8')
    start = text.index('\n', text.index(f'invoke-virtual {{v0, p0, v5, v2}}, {P}Game;->setGuarantee(III)Z'))
    end = text.index('    invoke-virtual {v0, p0, v5}, ', start)
    if text[start:end].strip() != 'move-result v2\n\n    if-eqz v2, :cond_100':
        raise ValueError('电脑保障流程已变化')
    readback = f'    invoke-virtual {{v0, p0, v5}}, {P}Game;->getGuarantee(II)I\n\n    move-result p0\n\n    if-gtz p0, :cond_f7'
    if not text.startswith(readback, end):
        raise ValueError('电脑保障读回流程已变化')
    text = text[:start] + '\n\n' + readback.replace('if-gtz p0,', 'if-eq p0, v2,') + text[end + len(readback):]
    path.write_text(text, encoding='utf-8')

    # 保留原确认和库存快照检查，复用面板的实交结算与余量回写。
    path = root / 'DiplomaticActions.smali'
    text = path.read_text(encoding='utf-8')
    callback = text.index(f'.method static synthetic lambda$9({CTX}Ljava/util/Map;I)V')
    start = text.index('    :cond_27\n', callback)
    end = text.index('    .line 174\n    :cond_8f', start)
    if text[start:end].count('->lendLease(IIID)D') != 1 or end > text.index('.end method', callback):
        raise ValueError('旧租借流程已变化')
    text = text[:start] + f'''    :cond_27
    iget v0, p0, {CTX}->player:I
    iget v1, p0, {CTX}->target:I
    iget-object v2, p0, {CTX}->equipmentOrder:Ljava/util/Map;
    invoke-static {{v0, v1, p1, v2}}, {P}Dip400;->lendLegacy(IILjava/util/Map;Ljava/util/Map;)V
    return-void

''' + text[end:]
    path.write_text(text, encoding='utf-8')
