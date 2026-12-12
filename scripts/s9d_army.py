"""A01 至 A04 前线调动、志愿师指挥权与跨国撤退结算。"""
from s9c_army import P, STATE, DIV, PLAN, edit, once, replace_span

RULES = P + 'Roster399s9d;'
VOL = P + 'Vol340;'
LANDING = P + 'LandingCombat;'


def roster(body, state, target):
    # 地图行军等其他入口仍使用原来的 FieldTouch.locked，不改变正常行军权限。
    body = once(body, f'    invoke-static {{{target}}}, {P}Assignments;->locked({PLAN})Z',
                f'    invoke-static {{{state}, {target}}}, {RULES}->unavailable({STATE}{PLAN})Z')
    return once(body, f'    invoke-static {{{state}}}, {P}FieldTouch;->locked({STATE})Ljava/util/Set;',
                f'    invoke-static {{{state}, {target}}}, {RULES}->locked({STATE}{PLAN})Ljava/util/Set;')


def set_self(body):
    # 新旧指挥权转换中清除命令来源、编组和计划，取消旧的二次删除命令和吞异常逻辑。
    body = once(body, '    :try_start_3', '')
    body = replace_span(body, '    new-instance v1, Ljava/util/HashSet;',
                        '    invoke-direct {v1}, Ljava/util/HashSet;-><init>()V', '')
    clear = f'    invoke-static {{v3}}, {VOL}->clearMarch380v({DIV})V'
    body = once(body, clear, clear + f'''
    invoke-static {{v0, v3}}, {RULES}->detach({STATE}{DIV})V''')
    body = replace_span(body, f'    iget-wide v3, v3, {DIV}->id:J', '    :cond_80',
                        '''    goto :goto_12
    :cond_37''')
    return replace_span(body, '    :try_end_8c', '    :catch_8c', '')


def move(body):
    # 原计划可与目标国家的计划同号。只在原国家结算，不能带着撤退号、海运量或路线换国。
    anchor = f'    invoke-virtual {{v1}}, {STATE}->ensureLists()V'
    return once(body, anchor, anchor + f'''
    invoke-static {{p0}}, {VOL}->clearMarch380v({DIV})V
    invoke-static {{v0, p0}}, {RULES}->detach({STATE}{DIV})V
    invoke-static {{v0, p0}}, {LANDING}->finishRetreat({STATE}{DIV})V
    const-wide/16 v2, 0x0
    iput-wide v2, p0, {DIV}->retreatPacket180:J
    iput-wide v2, p0, {DIV}->retreatRoute162:J
    const/4 v2, 0x0
    iput v2, p0, {DIV}->retreatShipTurn:I
    iput v2, p0, {DIV}->retreatSettledTurn:I
    iput v2, p0, {DIV}->travelEnemy:I
    iput v2, p0, {DIV}->ferryCoast:I''')


def apply(pkg):
    edit(pkg, 'FieldTouch', 'frontRoster', lambda b: roster(b, 'v1', 'p0'))
    edit(pkg, 'FieldTouch', 'lambda$41', lambda b: roster(b, 'p0', 'p1'))
    # 重建编组时也排除旧档中已失去指挥权的师，避免已失效的战线把成员重新填回。
    gate = '    if-lez v3, :cond_2f'
    edit(pkg, 'ArmySlots', 'sync', lambda b: once(b, gate, gate + f'''
    iget v3, v2, {DIV}->volunteerTransit343:I
    if-gtz v3, :cond_2f
    invoke-static {{v2}}, {P}Vol343;->commanded({DIV})Z
    move-result v3
    if-nez v3, :cond_2f'''))
    edit(pkg, 'Vol340', 'setSelf', set_self)
    edit(pkg, 'Vol340', 'move', move)
    landing = pkg / 'LandingCombat.smali'
    sig = f'static finishRetreat({STATE}{DIV})V'
    landing.write_text(once(landing.read_text(encoding='utf-8'),
                            '.method private ' + sig, '.method ' + sig), encoding='utf-8')
