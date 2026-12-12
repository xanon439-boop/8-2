"""v399s9b 的看板、地图模式手势及窗口读区修正。"""

P = 'Lage/of/civilizations2/jakowski/lukasz/'


def apply(root):
    def edit(name, method, *changes):
        file = root / (name + '.smali')
        src = file.read_text(encoding='utf-8')
        heading, = [s for s in src.splitlines() if s.startswith('.method ') and ' ' + method in s]
        start = src.index(heading) + len(heading) + 1
        end = src.index('.end method', start)
        body = src[start:end]
        for old, new in changes:
            old = old.replace('@', P) if old else body
            if body.count(old) != 1:
                raise ValueError(f'{name}.{method} 未唯一匹配 {old}')
            body = body.replace(old, new.replace('@', P))
        file.write_text(src[:start] + body + src[end:], encoding='utf-8')

    # U1 标题没有可点击元素。正文入场时恢复模态层置顶，关闭、缩放、标题和正文检索只查该层。
    guard = 'ModalGuard399s9'
    edit(guard, 'dispatchMenuTouch(',
         ('    sput-boolean v2, @ModalGuard399s9;->menuDown:Z', '''    sget-object v3, @ModalGuard399s9;->activePanel:@SliderMenu;
    invoke-virtual {v3}, @SliderMenu;->getPosY()I
    move-result v4
    if-ge p2, v4, :modal_body
    sget-object v3, @ModalGuard399s9;->SUPPRESSED_POINTERS:Ljava/util/HashSet;
    invoke-static {v1}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
    move-result-object v4
    invoke-virtual {v3, v4}, Ljava/util/HashSet;->add(Ljava/lang/Object;)Z
    return v2

    :modal_body
    invoke-virtual {v0}, @MenuManager;->getActiveMenu()Ljava/util/List;
    move-result-object v4
    invoke-interface {v4, v3}, Ljava/util/List;->indexOf(Ljava/lang/Object;)I
    move-result v4
    invoke-virtual {v0, v1}, @MenuManager;->getActiveOrder(I)I
    move-result v3
    if-eq v3, v4, :modal_ready
    invoke-virtual {v0, v4}, @MenuManager;->setOrderOfMenu(I)V
    :modal_ready
    sput-boolean v2, @ModalGuard399s9;->menuDown:Z'''))
    with (root / (guard + '.smali')).open('a', encoding='utf-8') as out:
        out.write('''
.method static pressCount(Ljava/util/List;)I
    .registers 2
    sget-boolean v0, @ModalGuard399s9;->menuDown:Z
    if-eqz v0, :normal
    const/4 v0, 0x1
    return v0
    :normal
    invoke-interface {p0}, Ljava/util/List;->size()I
    move-result v0
    return v0
.end method
'''.replace('@', P))
    for action in ('actionDown', 'actionDownClose', 'actionDownSliderMenuTitle', 'actionDownSliderMenuResize'):
        edit('MenuManager', action + '(',
             ('invoke-interface {v3}, Ljava/util/List;->size()I',
              'invoke-static {v3}, @ModalGuard399s9;->pressCount(Ljava/util/List;)I'))

    # U2–4 只调整对外估值和面板内的行文，保留真实选举和执政党。
    edit('PartyChart', 'displayShares(',
         ('invoke-static {v0}, @PartyPolitics;->normalize([I)[I',
          'invoke-static {v0, p1}, @PartyView399s9c;->estimate([I@PartyPolitics$State;)[I'))
    edit('PartyPanel399s9', 'bind(',
         ('''    invoke-static/range {p3 .. p3}, @PartyPolitics;->winner(@PartyPolitics$State;)I

    move-result v1

    iput v1, v9, @PartyPanel399s9;->leading:I''', ''),
         ('    invoke-static/range {p3 .. p3}, @PartyElections;->standing(@PartyPolitics$State;)Ljava/lang/String;',
          '''    iget-boolean v2, v9, @PartyPanel399s9;->own:Z
    invoke-static {v6, v1, v2}, @PartyView399s9c;->leading(@PartyPolitics$State;[IZ)I
    move-result v1
    iput v1, v9, @PartyPanel399s9;->leading:I
    invoke-static {v6, v1, v2}, @PartyView399s9c;->summary(@PartyPolitics$State;IZ)Ljava/lang/String;'''))
    edit('PartyPanel399s9', 'drawLeft(',
         ('    invoke-direct {v2}, Ljava/lang/StringBuilder;-><init>()V',
          '''    const-string v3, "执政 "
    invoke-direct {v2, v3}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V'''))

    # T1 由系统的全手势取消路径结束部门页签、军队、地图和面板的旧触点。
    edit('MenuSurface', 'resize(Lcom/badlogic/gdx/utils/viewport/Viewport;IIIIIIIIZ)',
         ('@HudInput399s;->cancel()V', '@Gesture379a;->systemCancel()V'))

    # 没有按下页签时只清残留指针位。窗口第一次变化可早于渲染器初始化，不应空刷页签。
    edit('Dept397y', 'cancelAllTouch(',
         ('    invoke-static {}, @Dept397y;->clear()V', """    sget v0, @Dept397y;->pressed:I
    if-ltz v0, :idle
    invoke-static {}, @Dept397y;->clear()V
    :idle"""))

    # T2 复用缩放器记录的指针归属。主指重新按下面板，不会重定向已在地图上的副指。
    with (root / 'MapPinch385.smali').open('a', encoding='utf-8') as out:
        out.write('''
.method static owns(I)Z
    .registers 2
    sget v0, @MapPinch385;->contacts:I
    ushr-int/2addr v0, p0
    and-int/lit8 v0, v0, 0x1
    return v0
.end method
'''.replace('@', P))
    edit('Touch399s6b', 'gate(',
         ('    :goto_2f', '''    :goto_2f
    if-eqz v4, :primary_gate
    if-eqz p3, :primary_gate
    if-eqz p0, :primary_gate
    invoke-static {p3}, @MapPinch385;->owns(I)Z
    move-result v5
    if-eqz v5, :primary_gate
    return v1
    :primary_gate'''))

    # T3 此处捕获位已在 UP 时释放。面板外待定拖动转给地图的路径在 gate 中更早返回。
    edit('HudInput399s', 'route(',
         ('    if-eqz v7, :cond_fe', '''    if-eqz v2, :normal_gesture
    invoke-static {v0, p0, p1, p2, v7}, @MapTouch399s9c;->finishDrag(@MenuManager;IIIZ)Z
    move-result v5
    if-nez v5, :cond_117
    :normal_gesture
    if-eqz v7, :cond_fe'''))

    # T4 Android 用两轴投影，保留原七参数等比接口，缩放及释放共用一条路径。
    for count in (3, 7):
        sig = 'minimap(' + 'I' * count + ')Lcom/badlogic/gdx/graphics/Pixmap;'
        edit('Touch399s6b', sig, (None, f'''    .registers {count}
    invoke-static/range {{p0 .. p{count - 1}}}, @MapTouch399s9c;->{sig}
    move-result-object p0
    return-object p0
'''))
