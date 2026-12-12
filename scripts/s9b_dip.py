"""v399s9a -> s9b 志愿军、宣称及政党入口一致性。仅替换已核对的方法片段。"""
import re

P = 'Lage/of/civilizations2/jakowski/lukasz/'


def apply(pkg):
    def edit(cls, method, *pairs):
        f = pkg / (cls + '.smali')
        text = f.read_text()
        matches = list(re.finditer(r'^\.method [^\n]* ' + re.escape(method) + r'[^\n]*\n[\s\S]*?^\.end method', text, re.M))
        if len(matches) != 1:
            raise ValueError((cls, method, len(matches)))
        match = matches[0]
        body = match.group()
        for old, new in pairs:
            old, new = old.replace('@', P), new.replace('@', P)
            if body.count(old) != 1:
                raise ValueError((cls, method, old, body.count(old)))
            body = body.replace(old, new)
        f.write_text(text[:match.start()] + body + text[match.end():])

    def after(anchor, code):
        return anchor, anchor + '\n' + code

    # D1：玩家在候选列表、进入数量页、提交动作时分别复核，AI 不读取玩家视野。
    edit('Vol340', 'candidates(', after('    :cond_11', '''    invoke-static {p0, v2}, @Diplomacy399s9b;->contacted(II)Z
    move-result v3
    if-eqz v3, :cond_39
'''))
    edit('Vol340', 'eligibleTarget(', after('    :cond_18', '''    invoke-static {p0, p1}, @Diplomacy399s9b;->contacted(II)Z
    move-result v2
    if-eqz v2, :cond_3d
'''))
    edit('Vol340', 'pickCount(IIL', after('    .registers 13', '''    invoke-static {p0, p1}, @DiplomaticIntel;->known(II)Z
    move-result v0
    if-nez v0, :contacted
    const-string v0, "尚未与该国建立联系"
    invoke-static {v0}, @FieldTouch;->note(Ljava/lang/String;)V
    return-void
    :contacted'''))
    edit('DipData400', 'volunteerWhy(', after('    .registers 5', '''    invoke-static {p0, p1}, @DiplomaticIntel;->known(II)Z
    move-result v0
    if-nez v0, :contacted
    const-string v0, "尚未与该国建立联系"
    return-object v0
    :contacted'''))

    # 窄屏旧栏不读取未接触目标的战况和接收名额，后半段驻外召回仍可用。
    edit('Dip345', 'volunteers(', after('    .line 507', '''    invoke-static {v0, v1}, @DiplomaticIntel;->known(II)Z
    move-result v3
    if-nez v3, :contacted
    const/4 v4, 0x1
    const/4 v5, 0x0
    const-string v2, "尚未与该国建立联系"
    goto :goto_10
    :contacted'''))

    # D2：两个匿名类没有其他使用者，两处构造调用使用同签名的一次性确认。
    for cls, method, old, args in [('Vol340', 'diplomacy(', 'Vol340$7', 'I[I'), ('Dip345', 'volunteers(', 'Dip345$3', 'II')]:
        edit(cls, method, ('new-instance ' + ('v6' if cls == 'Vol340' else 'v2') + ', @' + old + ';',
                           'new-instance ' + ('v6' if cls == 'Vol340' else 'v2') + ', @VolunteerRecall399s9b;'),
             ('@' + old + ';-><init>(' + args + ')V', '@VolunteerRecall399s9b;-><init>(' + args + ')V'))
        (pkg / (old + '.smali')).unlink()

    # D3：返程计时不可被第二次派兵覆盖。D4：保留结算和自动回国，派遣仅经 Ai355。
    edit('Vol340', 'send(', after('    iget v8, v7, @DivisionModel$Division;->volunteerFrom340:I\n\n    if-gtz v8, :cond_8a',
                                  '''    iget v8, v7, @DivisionModel$Division;->volunteerTransit343:I
    if-gtz v8, :cond_8a'''))
    vol = (pkg / 'Vol340.smali').read_text()
    start = vol.index('    :cond_b1\n    invoke-static {}, ' + P + 'WorldTension;->get()F')
    edit('Vol340', 'advance(', (vol[start:vol.index('.end method', start)], '    :cond_b1\n    return-void\n'),
         ('    :try_start_5\n', ''), ('    :try_end_33\n    .catch Ljava/lang/RuntimeException; {:try_start_5 .. :try_end_33} :catch_37\n', ''),
         ('    :catch_37\n', ''))

    # D5：暂时失地者跳过推进，已有的有效期继续按日历结算。灭亡者不得持久化。
    war = 'WarDiplomacyRules'
    edit(war, 'advanceTurn(', after('    :cond_ad', '''    invoke-static {v1}, @Diplomacy399s9b;->extinct(@WarDiplomacyRules$ClaimState;)Z
    move-result v2
    if-nez v2, :cond_150'''),
         after('    if-gez v2, :cond_141', '''    invoke-static {v1}, @Diplomacy399s9b;->active(@WarDiplomacyRules$ClaimState;)Z
    move-result v2
    if-eqz v2, :cond_20'''))
    edit(war, 'claimThreatsOn(', after('    if-ne v3, p0, :cond_1d', '''    invoke-static {v2}, @Diplomacy399s9b;->active(@WarDiplomacyRules$ClaimState;)Z
    move-result v3
    if-eqz v3, :cond_1d'''))
    edit(war, 'syncPersistence(', after('    :cond_114', '''    invoke-static {v1}, @Diplomacy399s9b;->extinct(@WarDiplomacyRules$ClaimState;)Z
    move-result v3
    if-nez v3, :goto_19'''))

    # D6：禁战年份仍有最高提示优先级，强制宣战不经玩家操作入口。
    edit(war, 'declareWarButtonText(', after('    :cond_26', '''    invoke-static {p0}, @Diplomacy399s9b;->restriction(I)Ljava/lang/String;
    move-result-object v0
    if-eqz v0, :policy_allowed
    invoke-virtual {p2, v0}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    return-object v0
    :policy_allowed'''))
    edit(war, 'onPlayerDeclareWarClick(', after('    :cond_22', '''    invoke-static {p0}, @Diplomacy399s9b;->restriction(I)Ljava/lang/String;
    move-result-object v0
    if-eqz v0, :policy_allowed
    invoke-static {v0}, @WarDiplomacyRules;->toast(Ljava/lang/String;)V
    return v1
    :policy_allowed'''))

    # P01/P02：在读归属表、写出压缩内容或导入交换包之前做同一项预检。
    check = '@PartyOpening399s9b;->validate(@Scenario_GameData;)V'
    edit('ScenarioMapFiles', 'loadSelected(@Game;@Game_Scenarios;Z'.replace('@', P),
         after('    check-cast v7, @Scenario_GameData;', '    invoke-static {v7}, ' + check))
    edit('ScenarioStudioNative', 'validateOpening(', after('    .end annotation', '    invoke-static {p0}, ' + check))
    edit('ScenarioStudioExport', 'write(', after('    :cond_b1', '''    invoke-static {p3, p2}, @ScenarioStudioExport;->entry([Lcom/badlogic/gdx/files/FileHandle;Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;
    move-result-object v4
    const-class v5, @Scenario_GameData;
    invoke-static {v4, v5}, @ScenarioStudioData;->decode(Lcom/badlogic/gdx/files/FileHandle;Ljava/lang/Class;)Ljava/lang/Object;
    move-result-object v4
    check-cast v4, @Scenario_GameData;
    invoke-static {v4}, ''' + check))
    # 直接从内存应用开局配置的入口不一定经过文件预检。
    edit('PartyModels399s6', 'applyOpening(', after('    :cond_15', '''    invoke-virtual {p1}, @Civilization;->getCivTag()Ljava/lang/String;
    move-result-object v1
    invoke-static {p0, v1}, @PartyOpening399s9b;->check(@PartyPolitics$State;Ljava/lang/String;)V'''))

    # P03：每次展开只计算一次估算值。支持条件和支持动作仍基于真实值。
    display = '@PartyChart;->displayShares(I@PartyPolitics$State;)[I'
    edit('DipData400', 'party(', after('    :cond_99', '    move/from16 v2, p2\n    invoke-static {v2, v1}, ' + display + '\n    move-result-object p0'),
         ('    iget-object v5, v1, @PartyPolitics$State;->shares:[I', '    move-object/from16 v5, p0'))
    edit('Dip345', 'pickParty(', ('    .registers 14', '    .registers 15'),
         after('    :cond_2b', '    invoke-static {p1, v6}, ' + display + '\n    move-result-object v12'),
         ('    iget-object v5, v6, @PartyPolitics$State;->shares:[I\n\n    aget v5, v5, v4\n\n    invoke-static {v5}, @PartyPolitics;->percent', '    aget v5, v12, v4\n\n    invoke-static {v5}, @PartyPolitics;->percent'))
    edit('Dip345', 'overview(', ('    iget-object v5, p0, @PartyPolitics$State;->shares:[I',
                                  '    invoke-static {v0, p0}, ' + display + '\n    move-result-object v5'))

    # P04：按已有 ID 比较顺序准确描述，不改变选举结果。
    def escaped(label):
        return label.encode('unicode_escape').decode('ascii')
    edit('PartyElections', 'standing(', (escaped('按当前政党列表顺序'), escaped('按政党 ID 字典序')))
    edit('PartyElections', 'schedule(', (escaped('其余按政党列表顺序'), escaped('其余按政党 ID 字典序')))
