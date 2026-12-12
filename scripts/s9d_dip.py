"""v399s9c 上修正宣称暴露、和会分配、跨局外交记忆与负向国策归类。"""
import re

P = 'Lage/of/civilizations2/jakowski/lukasz/'


def apply(pkg):
    def edit(cls, method, *pairs):
        path = pkg / (cls + '.smali')
        text = path.read_text()
        if method:
            match, = re.finditer(r'^\.method [^\n]* ' + re.escape(method) +
                                 r'[^\n]*\n[\s\S]*?^\.end method', text, re.M)
            start, end = match.span()
        else:
            start, end = 0, len(text)
        body = text[start:end]
        for old, new in pairs:
            if isinstance(old, tuple):
                left = body.index(old[0])
                old = body[left:body.index(old[1], left + len(old[0]))]
            else:
                old = old.replace('@', P)
            if body.count(old) != 1:
                raise ValueError((cls, method, old, body.count(old)))
            body = body.replace(old, new.replace('@', P))
        path.write_text(text[:start] + body + text[end:])

    # D01。到达阈值与真正触发是两件事。使用与推进相同的领土条件和本回合进度标记。
    war = 'WarDiplomacyRules'
    claim = '@WarDiplomacyRules$ClaimState;'
    edit(war + '$ClaimState', None,
         ('.field progressTurnPlusOne:I', '.field discovered399s9d:Z\n\n.field progressTurnPlusOne:I'))
    edit('Claim359', 'tick()',
         (('    .line 55', '    :try_end_45'), f'''    .line 55
    invoke-static {{v2}}, @Diplomacy399s9b;->active({claim})Z
    move-result v3
    if-eqz v3, :cond_2e
    iget-boolean v3, v2, {claim}->discovered399s9d:Z
    if-nez v3, :cond_2e
    iget v3, v2, {claim}->progressTurnPlusOne:I
    sget v4, @Game_Calendar;->TURN_ID:I
    add-int/lit8 v4, v4, 0x1
    if-eq v3, v4, :cond_2e
'''),
         (('    if-gtz v3, :cond_48', '    :try_start_48'), ''),
         (f'    invoke-static {{v2}}, @Claim359;->found({claim})V',
          f'''    const/4 v3, 0x1
    iput-boolean v3, v2, {claim}->discovered399s9d:Z
    invoke-static {{v2}}, @Claim359;->found({claim})V'''))
    # 前五个整数与 Tempo390.packClaim 一致。四位旧档仍由 readClaim 换算。
    edit(war, 'syncPersistence()',
         (f'''    iget v1, v1, {claim}->validUntilTurn:I

    invoke-static {{v5, v6, v7, v1}}, @Tempo390;->packClaim(IIII)[I''',
          f'''    iget v8, v1, {claim}->validUntilTurn:I
    const/4 v9, 0x3
    iget-boolean v10, v1, {claim}->discovered399s9d:Z
    filled-new-array/range {{v5 .. v10}}, [I'''))
    edit(war, 'restoreFromSave()',
         ('    .line 100', f'''    array-length v10, v8
    const/4 v11, 0x5
    if-le v10, v11, :legacy_claim
    aget v10, v8, v11
    if-eqz v10, :legacy_claim
    const/4 v10, 0x1
    iput-boolean v10, v9, {claim}->discovered399s9d:Z
    :legacy_claim
    .line 100'''))

    # D02。初始化和会已在 prepareProvinceData 后调用 onInitPeaceTreaty。
    edit(war, 'applyWarParticipationScores(',
         ('    .registers 16', '    .registers 4'),
         (('    :goto_1b', '    :cond_c2'), '''    :goto_1b
    invoke-static {p0, p1, v0}, @Conference399s9d;->allocate(Ljava/util/List;@War_GameData;@WarDiplomacyRules$WarLedger;)V
'''))
    call = '@WarDiplomacyRules;->applyWarParticipationScores(@PeaceTreaty_Data;@War_GameData;)V'
    edit(war, 'triggerForcedPeaceConference(',
         ('''    .line 757
    sget-object p0, @CFG;->peaceTreatyData:@PeaceTreaty_Data;

    invoke-static {p0, p1}, ''' + call, ''),
         ('    .line 766\n    invoke-static {v0, p1}, ' + call, ''))

    # D03。预检失败不会进入 beforeWorldChange。复用完整的外交桌清理入口。
    edit('CampaignSession', 'beforeWorldChange()',
         ('    invoke-static {}, @Tempo390;->newWorld()V', '''    invoke-static {}, @Tempo390;->newWorld()V
    invoke-static {}, @DipDesk400;->dispose()V'''))

    # D04。降温原样即时结算。先迁移旧账，再按实际变化量给国策和对应国家入账。
    snap = '@TensionBalance$Snapshot;'
    edit('Tension390', 'focusNode(',
         ('    invoke-static {p0, v0}, @Tension359;->add(IF)V', f'''    invoke-static {{v0}}, Ljava/lang/Float;->isInfinite(F)Z
    move-result v2
    if-nez v2, :cond_4c
    invoke-static {{v1}}, @Tension359;->entries({snap})Ljava/util/Map;
    invoke-static {{v1, v0}}, @TensionBalance;->apply({snap}F)F
    move-result v0
    iget v2, v1, {snap}->event:F
    add-float/2addr v2, v0
    iput v2, v1, {snap}->event:F
    invoke-static {{v1, p0, v0}}, @Tension359;->credit({snap}IF)V'''))
