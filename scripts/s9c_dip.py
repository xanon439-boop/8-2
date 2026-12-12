"""v399s9b 的宣称、退港、外交目标、占领政策、征召和顾问修复。"""
import re

P = 'Lage/of/civilizations2/jakowski/lukasz/'


def apply(root):
    def edit(cls, method, *pairs):
        f = root / (cls + '.smali')
        text = f.read_text()
        matches = list(re.finditer(r'^\.method(?: [^\n]*)? ' + re.escape(method) +
                                   r'[^\n]*\n[\s\S]*?^\.end method', text, re.M))
        if len(matches) != 1:
            raise ValueError((cls, method, len(matches)))
        match = matches[0]
        body = match.group()
        for old, new in pairs:
            if isinstance(old, tuple):
                start, stop = old
                left = body.index(start)
                old = body[left:body.index(stop, left + len(start))]
            else:
                old = old.replace('@', P)
            new = new.replace('@', P)
            if body.count(old) != 1:
                raise ValueError((cls, method, old, body.count(old)))
            body = body.replace(old, new)
        f.write_text(text[:match.start()] + body + text[match.end():])

    def after(anchor, code):
        return anchor, anchor + '\n' + code

    # D01。advanceTurn、syncPersistence、claimThreatsOn 都已走 s9b 的共享入口。
    # 普通宣称双方须有实际领土。剧情强制宣战不调用 ClaimState.ready。
    war = 'WarDiplomacyRules'
    claim = '@WarDiplomacyRules$ClaimState;'
    edit(war, 'canStartClaim(', after('    .registers 4', '''    invoke-static {p0, p1}, @Diplomacy399s9b;->active(II)Z
    move-result v0
    if-nez v0, :both_active
    return v0
    :both_active'''))
    edit(war + '$ClaimState', 'ready(', after('    if-gt p1, v0, :cond_a', f'''    invoke-static {{p0}}, @Diplomacy399s9b;->active({claim})Z
    move-result v0
    if-eqz v0, :cond_a'''))
    for method, skip in [('activeFabrications(', ':cond_f'), ('claimsFrom(', ':cond_12')]:
        edit(war, method, after('    if-ne v3, p0, ' + skip, f'''    invoke-static {{v2}}, @Diplomacy399s9b;->extinct({claim})Z
    move-result v3
    if-nez v3, {skip}'''))
    edit(war, 'getClaim(', after('    if-eqz v0, :cond_2c', f'''    invoke-static {{v0}}, @Diplomacy399s9b;->extinct({claim})Z
    move-result v1
    if-nez v1, :drop_claim'''),
         after('    .line 207', '    :drop_claim'))

    # D02。撤退目标从 beginRetreat 一直保留到退港收尾，不能只查当回合船位。
    edit('BattlePlans', 'isBusy399c(', after('    .registers 6', '''    iget v0, p0, @DivisionModel$Division;->retreatPort:I
    if-nez v0, :cond_19'''))

    # D03。旧选择必须属于当前局和操作者。二级面板、旧控件和实际提交也复核接触。
    select = '@Diplomacy399s9b;->selectable(II)Z'
    desk = 'DipDesk400'
    edit(desk, 'openTab(', ('    sget v1, @DipDesk400;->last400:I',
                            '''    invoke-static {p0}, @Diplomacy399s9b;->remembered(I)I
    move-result v1'''))
    edit(desk, 'select(', ('    sput p0, @DipDesk400;->last400:I', f'''    sget v0, @DipDesk400;->me:I
    invoke-static {{v0, p0}}, {select}
    move-result v0
    if-nez v0, :known
    invoke-static {{}}, @DipDesk400;->close()V
    return-void
    :known
    sget v0, @DipDesk400;->me:I
    invoke-static {{v0, p0}}, @Diplomacy399s9b;->remember(II)V'''))
    edit(desk, 'show(', ('''    if-eq p0, v2, :cond_75

    invoke-static {p0}, @Dip400;->live(I)Z''', f'''    if-eq p0, v2, :cond_75

    invoke-static {{v2, p0}}, {select}'''))
    edit(desk, 'stillValid()', (('    sget v0, '+ P +'DipDesk400;->me:I', '    :cond_20'), f'''    sget v0, @DipDesk400;->me:I
    sget v1, @DipDesk400;->target:I
    invoke-static {{v0, v1}}, {select}
    move-result v0
    if-eqz v0, :cond_20
    return v0
'''))
    for method in ('blockEmbargo(', 'blockParty('):
        edit('Dip400', method, ('@Dip400;->valid(II)Z', select))
    edit('Dip345', 'support(', after('    if-eq p0, p1, :cond_90', f'''    invoke-static {{p0, p1}}, {select}
    move-result v1
    if-eqz v1, :cond_90'''))
    edit('Dip345', 'pickParty(', after('    .registers 15', f'''    invoke-static {{p0, p1}}, {select}
    move-result v0
    if-nez v0, :known
    invoke-static {{}}, @Dip400;->stale()Ljava/lang/String;
    move-result-object v0
    invoke-static {{v0}}, @FieldTouch;->note(Ljava/lang/String;)V
    return-void
    :known'''))
    edit('Dip345', 'partyRow(', after('    .registers 12', f'''    invoke-static {{p1, p2}}, {select}
    move-result v0
    if-nez v0, :known
    return-void
    :known'''))
    edit('Dip345', 'embargoRow(', after('    if-nez v0, :cond_1c', f'''    invoke-static {{p1, p2}}, {select}
    move-result v1
    if-nez v1, :known
    return-void
    :known'''))

    # D04。只改变费用旁的说明。可支持选项与结算以真实票率为准。
    def label(s):
        return s.encode('unicode_escape').decode('ascii').replace(r'\x', r'\u00')

    edit('DipData400', 'party(',
         (label('支持率 +3% · 非执政党关系 −5'), '最多增 3 个百分点，上限 100% · 非执政党关系 −5'),
         (label('"支持率 "'), '"估计支持率 "'),
         (label('+3% · 关系不变'), '最多增 3 个百分点，上限 100% · 关系不变'),
         (label('+3% · 关系 −5'), '最多增 3 个百分点，上限 100% · 关系 −5'))
    edit('Dip345', 'partyRow(', (label('支持率 +3%。'), '支持率最多增加 3 个百分点，上限 100%。'))
    edit('Dip345', 'pickParty(', (label(' · 支持率 '), ' · 估计支持率 '))

    # D05。长按循环只算一次向量。主卡和详情也按同一估算向量取数，避免再次取整。
    display = '@PartyChart;->displayShares(I@PartyPolitics$State;)[I'
    edit('PartyChart', 'hoverText(', ('    .registers 15', '    .registers 16'),
         after('    :cond_ba', f'''    invoke-static {{p0, v2}}, {display}
    move-result-object v14'''),
         ('    iget-object v10, v2, @PartyPolitics$State;->shares:[I\n\n    aget v10, v10, v4',
          '    aget v10, v14, v4'))
    for method, country, state, dest in [('draw(', 'v14', 'v15', 'v5'), ('lambda$0(', 'p1', 'v0', 'v3')]:
        edit('PartyChart', method,
             (f'    iget-object {dest}, {state}, @PartyPolitics$State;->shares:[I',
              f'    invoke-static {{{country}, {state}}}, {display}\n    move-result-object {dest}'))
    edit('PartyChart', 'share(', (('    .registers', '.end method'), '''    .registers 4
    invoke-static {p1}, @PartyPolitics;->percent(I)Ljava/lang/String;
    move-result-object v0
    invoke-static {}, @FrontRoster;->country()I
    move-result v1
    if-eq p0, v1, :exact
    const-string v1, "约 "
    invoke-virtual {v1, v0}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    :exact
    return-object v0
'''))

    # P01。旧档无快照时仍从原法案曲线起步，半途改法则在更新 ID 前取五项真实效果。
    country = root / 'IndustryRules$Country.smali'
    text = country.read_text()
    turn = '.field occLawTurn341:I'
    if text.count(turn) != 1 or '.field private static final serialVersionUID:J = 0x1L' not in text:
        raise ValueError('IndustryRules.Country 字段或序列号与基线不同')
    country.write_text(text.replace(turn, turn + '\n\n.field occStart399s9c:[D'))
    edit('IndustryRules$Country', 'readObject(',
         after('    iput v4, p0, @IndustryRules$Country;->occLawTurn341:I', '''    const-string v1, "occStart399s9c"
    const/4 v2, 0x0
    invoke-virtual {v0, v1, v2}, Ljava/io/ObjectInputStream$GetField;->get(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v4
    check-cast v4, [D
    invoke-static {v4}, @Policy399s9c;->validate([D)V
    iput-object v4, p0, @IndustryRules$Country;->occStart399s9c:[D'''))
    edit('Law341', 'setOcc(', (('    .line 134', '    .line 135'), '''    :cond_14
    invoke-static {p0}, @Policy399s9c;->snapshot(I)[D
    move-result-object v1
    iput-object v1, v0, @IndustryRules$Country;->occStart399s9c:[D
    invoke-static {p0}, @Law341;->occ(I)I
    move-result p0
'''))
    edit('Law341', 'eff(', (('eff([DI)D', '.end method'), '''eff([DII)D
    .registers 9
    invoke-static {p1}, @Law341;->progress(I)D
    move-result-wide v0
    invoke-static {p1}, @Dip345;->peek(I)@IndustryRules$Country;
    move-result-object v2
    if-eqz v2, :previous_law
    iget-object v2, v2, @IndustryRules$Country;->occStart399s9c:[D
    if-eqz v2, :previous_law
    aget-wide v2, v2, p2
    goto :interpolate
    :previous_law
    invoke-static {p1}, @Law341;->occPrev(I)I
    move-result v2
    aget-wide v2, p0, v2
    :interpolate
    invoke-static {p1}, @Law341;->occ(I)I
    move-result v4
    aget-wide v4, p0, v4
    sub-double/2addr v4, v2
    mul-double/2addr v4, v0
    add-double/2addr v2, v4
    return-wide v2
'''))
    for index, name in enumerate(('Comply', 'Garrison', 'Manpower', 'Output', 'Resist')):
        edit('Law341', 'occ' + name + '(',
             ('    invoke-static {v0, p0}, @Law341;->eff([DI)D',
              f'    const/4 v1, {index}\n    invoke-static {{v0, p0, v1}}, @Law341;->eff([DII)D'))

    # 同步说明、过渡来源和二次确认。只要记录了快照，前一项就是上次选择，不再是完整法案起点。
    edit('LawData400', 'hint(',
         (label('过渡中再换法会重新计时；进度未过半时，以上一部法为起点。'),
          '中途换法会保留此刻的实际效果，重新过渡 10 回合。'))
    edit('LawData400', 'info(', (label(' · 正在从'), ' · 上一选择：'),
         (label('"过渡 "'), '" · 过渡 "'))
    edit('Law341', 'occMenu(', (label('"正在从"'), '"上次选择"'), (label('"过渡到"'), '"，改为"'))
    edit('LawData400', 'occ(',
         (('    .line 267', '    .line 268'), '''    const-string v5, "从当前实际效果开始，重新过渡 10 回合"
    goto :goto_100
'''),
         after('    if-ne v13, v3, :cond_a4', '''    invoke-static/range {p1 .. p1}, @Dip345;->peek(I)@IndustryRules$Country;
    move-result-object v5
    iget-object v5, v5, @IndustryRules$Country;->occStart399s9c:[D
    if-eqz v5, :whole_law
    const-string v5, "上次选择"
    goto :goto_a6
    :whole_law'''))

    # P02。与玩家 MILITIA 要求一致，必须在 adoptDecision 扣点和写入冷却前判断。
    edit('DecisionsUi', 'ai(', after('    if-nez v12, :cond_15b', '''    iget-object v12, v1, @Civilization;->civGameData:@Save_Civ_GameData;
    iget-wide v12, v12, @Save_Civ_GameData;->mpCommitted:J
    const-wide/16 v14, 0x0
    cmp-long v12, v12, v14
    if-lez v12, :cond_15b'''))

    # P03。仅替换显示，保留效果字段、贡献顺序与两个汇总指标的取值方式。
    edit('Advisors', 'effectsText(', (('    .registers', '.end method'), '''    .registers 1
    invoke-static {p0}, @Policy399s9c;->effects(@Advisors$Advisor;)Ljava/lang/String;
    move-result-object p0
    return-object p0
'''))
    edit('Advisors$Panel', 'rebuild(', (('    .line 341', '    .line 336\n    invoke-virtual'),
        '    invoke-static {v1, v4}, @Policy399s9c;->metrics(I[Ljava/lang/String;)V\n'))
