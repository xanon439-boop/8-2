"""v322 smali 补丁：资源扩到 6 种 + KR 坐标资源 + HOI4 装备资源配方。每处替换都断言命中次数。"""
import os, re, sys

ROOT = os.path.join(sys.argv[1], 'age/of/civilizations2/jakowski/lukasz')
P = 'Lage/of/civilizations2/jakowski/lukasz/'
log = []


def path(cls):
    return os.path.join(ROOT, cls + '.smali')


def read(cls):
    return open(path(cls), encoding='utf-8').read()


def write(cls, s):
    open(path(cls), 'w', encoding='utf-8').write(s)


def rep(cls, old, new, count=1):
    s = read(cls)
    n = s.count(old)
    assert n == count, (cls, n, old[:120])
    write(cls, s.replace(old, new))
    log.append('%s: %d x %s' % (cls, n, old.strip().splitlines()[0][:70]))


def method_span(s, head):
    i = s.index(head)
    j = s.index('.end method', i) + len('.end method')
    return i, j


def rep_in_method(cls, head, old, new, count=1):
    s = read(cls)
    i, j = method_span(s, head)
    body = s[i:j]
    n = body.count(old)
    assert n == count, (cls, head, n, old)
    write(cls, s[:i] + body.replace(old, new) + s[j:])
    log.append('%s.%s: %d x %s' % (cls, head.split()[-1][:30], n, old.strip()[:60]))


def replace_method(cls, head, new_body):
    s = read(cls)
    i, j = method_span(s, head)
    write(cls, s[:i] + new_body.strip('\n') + s[j:])
    log.append('%s: method replaced %s' % (cls, head))


# ---------- 1. MaterialAllocation：HOI4 配方（钢 油 胶 铝 钨 铬） ----------
RECIPES = [
    [2, 0, 0, 0, 0, 0],  # 0 步兵装备
    [2, 0, 0, 0, 1, 0],  # 1 火炮
    [1, 0, 1, 0, 0, 0],  # 2 运输车辆
    [2, 0, 0, 0, 0, 1],  # 3 装甲车辆
    [2, 0, 0, 1, 0, 0],  # 4 支援器材
    [0, 1, 0, 0, 0, 0],  # 5 燃油
    [2, 0, 0, 0, 0, 0],  # 6 船坞
]
lines = ['.method static constructor <clinit>()V', '    .registers 4',
         '    const/4 v0, 0x%x' % len(RECIPES), '    new-array v0, v0, [[I']
for r, row in enumerate(RECIPES):
    lines += ['    const/4 v1, 0x6', '    new-array v1, v1, [I']
    for c, v in enumerate(row):
        if v:
            lines += ['    const/4 v2, 0x%x' % c, '    const/4 v3, 0x%x' % v, '    aput v3, v1, v2']
    lines += ['    const/4 v2, 0x%x' % r, '    aput-object v1, v0, v2']
lines += ['    sput-object v0, %sMaterialAllocation;->RECIPES:[[I' % P,
          '    array-length v0, v0', '    add-int/lit8 v0, v0, -0x1',
          '    sput v0, %sMaterialAllocation;->DOCK:I' % P, '    return-void', '.end method']
replace_method('MaterialAllocation', '.method static constructor <clinit>()V', '\n'.join(lines))
rep('MaterialAllocation', '    const/4 v1, 0x3\n\n    new-array v1, v1, [D', '    const/4 v1, 0x6\n\n    new-array v1, v1, [D')

# ---------- 2. CampaignTrade：资源名称和用途 ----------
s = read('CampaignTrade')
i, j = method_span(s, '.method static constructor <clinit>()V')
body = s[i:j]
a = body.index('    const-string v0, "\\u77f3\\u6cb9"')
b = body.index('sput-object v0, %sCampaignTrade;->USES:[Ljava/lang/String;' % P) + len('sput-object v0, %sCampaignTrade;->USES:[Ljava/lang/String;' % P)


def strs(vals, field):
    out = ['    const/4 v0, 0x6', '    new-array v0, v0, [Ljava/lang/String;']
    for k, v in enumerate(vals):
        out += ['    const/4 v1, 0x%x' % k, '    const-string v2, "%s"' % v, '    aput-object v2, v0, v1']
    out.append('    sput-object v0, %sCampaignTrade;->%s:[Ljava/lang/String;' % (P, field))
    return '\n'.join(out)


def u(t):
    return ''.join('\\u%04x' % ord(ch) for ch in t)


names = [u(x) for x in ['钢铁', '石油', '橡胶', '铝', '钨', '铬']]
uses = [u(x) for x in ['步兵装备、火炮、车辆、支援器材和军舰', '燃油', '运输车辆', '支援器材', '火炮', '装甲车辆']]
body = body[:a] + strs(names, 'NAMES') + '\n' + strs(uses, 'USES') + body[b:]
write('CampaignTrade', s[:i] + body + s[j:])
log.append('CampaignTrade: NAMES/USES -> 6')

# ---------- 3. ResourceDeposits：资源维度 3 -> 6 ----------
for head in ['applyOverrides(', 'commitDraft(Lage/of/civilizations2/jakowski/lukasz/Game;ZLjava/util/Map;Ljava/util/Map;ILjava/util/Map;)Z',
             'conflicts(', 'copy(', 'copyOverrides(', 'restoreCells(', 'reviewLegacy(', 'set(']:
    s = read('ResourceDeposits')
    k = s.index('.method ', 0)
    # 找到包含 head 的 .method 行
    m = re.search(r'\.method[^\n]* ' + re.escape(head), s)
    assert m, head
    i = m.start()
    j = s.index('.end method', i)
    body = s[i:j]
    c3 = re.findall(r'const/4 [vp]\d+, 0x3\n', body)
    assert len(c3) == 1, (head, c3)
    body = re.sub(r'(const/4 [vp]\d+, )0x3\n', r'\g<1>0x6\n', body)
    write('ResourceDeposits', s[:i] + body + s[j:])
    log.append('ResourceDeposits.%s const 3 -> 6' % head)

# 校验处先补齐旧的 3 项数组
for reg_len, reg_arr, cst in [('v4', 'v2', 'v5'), ('v3', 'v1', 'v4'), ('v8', 'v7', 'v9')]:
    old = '    array-length %s, %s\n\n    const/4 %s, 0x6\n\n    if-eq %s, %s,' % (reg_len, reg_arr, cst, reg_len, cst)
    new = ('    invoke-static {%s}, %sRes322;->pad([I)[I\n\n    move-result-object %s\n\n' % (reg_arr, P, reg_arr)) + old
    rep('ResourceDeposits', old, new)

# ---------- 4. int[].clone() -> Res322.padClone ----------
for cls in ['ResourceDeposits', 'ResourceDeposits$PendingImport', 'ResourceYield', 'ResourceDeposits$LegacyReview',
            'ResourceEditor$Selection', 'RegionalResources279']:
    s = read(cls)
    n = len(re.findall(r'invoke-virtual \{([vp]\d+)\}, \[I->clone\(\)Ljava/lang/Object;', s))
    assert n > 0, cls
    s = re.sub(r'invoke-virtual \{([vp]\d+)\}, \[I->clone\(\)Ljava/lang/Object;',
               r'invoke-static {\1}, %sRes322;->padClone([I)Ljava/lang/Object;' % P, s)
    write(cls, s)
    log.append('%s: %d clone -> padClone' % (cls, n))

# ---------- 5. 读取省份资源 Map 时补齐 ----------
pat = re.compile(r'(    iget-object ([vp]\d+), [vp]\d+, %s(?:Game|Scenario_GameData|Save_GameData|Save_GameData_1);->(?:resourceDeposits|resourceEdits148):Ljava/util/Map;\n)' % re.escape(P))
total = 0
for fn in sorted(os.listdir(ROOT)):
    if not fn.endswith('.smali'):
        continue
    cls = fn[:-6]
    s = read(cls)
    n = len(pat.findall(s))
    if not n:
        continue
    s = pat.sub(lambda m: m.group(1) + '\n    invoke-static/range {%s .. %s}, %sRes322;->padMap(Ljava/util/Map;)V\n' % (m.group(2), m.group(2), P), s)
    write(cls, s)
    total += n
    log.append('%s: padMap x %d' % (cls, n))
assert total >= 20, total

# ---------- 6. ResourceUi：6 个图标，补给中心挪到 6 ----------
ui = ['.method static constructor <clinit>()V', '    .registers 8']
files = ['steel', 'oil', 'rubber', 'aluminium', 'tungsten', 'chromium']
ui += ['    const/4 v0, 0x7', '    new-array v0, v0, [Ljava/lang/String;']
for k, f in enumerate(files):
    ui += ['    const/4 v1, 0x%x' % k, '    const-string v2, "frontline/resources/%s.png"' % f, '    aput-object v2, v0, v1']
ui += ['    const/4 v1, 0x6', '    const-string v2, "frontline/supply/hub.png"', '    aput-object v2, v0, v1',
       '    sput-object v0, %sResourceUi;->FILES:[Ljava/lang/String;' % P,
       '    const/4 v0, 0x6', '    new-array v0, v0, [Ljava/lang/String;']
for k, t in enumerate(['钢', '油', '胶', '铝', '钨', '铬']):
    ui += ['    const/4 v1, 0x%x' % k, '    const-string v2, "%s"' % u(t), '    aput-object v2, v0, v1']
ui += ['    sput-object v0, %sResourceUi;->SHORT:[Ljava/lang/String;' % P,
       '    const/4 v0, 0x7', '    new-array v0, v0, [I', '    const/4 v1, -0x2',
       '    invoke-static {v0, v1}, Ljava/util/Arrays;->fill([II)V',
       '    sput-object v0, %sResourceUi;->images:[I' % P,
       '    const/4 v0, 0x7', '    new-array v0, v0, [J', '    sput-object v0, %sResourceUi;->nextLoad:[J' % P]
# ART 保持原样（仅对 64x64 旧图生效）
art = [[1, 14, 62, 49], [7, 6, 51, 58], [5, 5, 56, 58]]
ui += ['    const/4 v0, 0x3', '    new-array v0, v0, [[I']
for k, row in enumerate(art):
    ui += ['    const/4 v1, 0x4', '    new-array v1, v1, [I']
    for c, v in enumerate(row):
        ui += ['    const/4 v2, 0x%x' % c, '    const/16 v3, 0x%x' % v, '    aput v3, v1, v2']
    ui += ['    const/4 v2, 0x%x' % k, '    aput-object v1, v0, v2']
ui += ['    sput-object v0, %sResourceUi;->ART:[[I' % P]
tones = [(0.43, 0.71, 0.94), (0.96, 0.65, 0.28), (0.49, 0.78, 0.55), (0.78, 0.84, 0.92), (0.58, 0.60, 0.68), (0.55, 0.86, 0.90)]
ui += ['    const/4 v0, 0x6', '    new-array v0, v0, [Lcom/badlogic/gdx/graphics/Color;']
import struct


def fhex(x):
    return '0x%x' % struct.unpack('>I', struct.pack('>f', x))[0]


for k, (r, g, b) in enumerate(tones):
    ui += ['    new-instance v1, Lcom/badlogic/gdx/graphics/Color;',
           '    const v2, %s' % fhex(r), '    const v3, %s' % fhex(g), '    const v4, %s' % fhex(b), '    const/high16 v5, 0x3f800000',
           '    invoke-direct {v1, v2, v3, v4, v5}, Lcom/badlogic/gdx/graphics/Color;-><init>(FFFF)V',
           '    const/4 v2, 0x%x' % k, '    aput-object v1, v0, v2']
ui += ['    sput-object v0, %sResourceUi;->TONE:[Lcom/badlogic/gdx/graphics/Color;' % P,
       '    new-instance v0, Lcom/badlogic/gdx/graphics/Color;',
       '    const v1, %s' % fhex(0.77), '    const v2, %s' % fhex(0.68), '    const v3, %s' % fhex(0.44), '    const/high16 v4, 0x3f800000',
       '    invoke-direct {v0, v1, v2, v3, v4}, Lcom/badlogic/gdx/graphics/Color;-><init>(FFFF)V',
       '    sput-object v0, %sResourceUi;->HUB_TONE:Lcom/badlogic/gdx/graphics/Color;' % P,
       '    return-void', '.end method']
replace_method('ResourceUi', '.method static constructor <clinit>()V', '\n'.join(ui))
rep('ResourceUi', '.field private static final SUPPLY_HUB:I = 0x3', '.field private static final SUPPLY_HUB:I = 0x6')
rep_in_method('ResourceUi', '.method static draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIII)V', '    const/4 v2, 0x3\n', '    const/4 v2, 0x6\n')
rep_in_method('ResourceUi', '.method static drawHub(', '    const/4 v0, 0x3\n', '    const/4 v0, 0x6\n')

# ---------- 7. ResourceMap：分布图支持 6 种（全部模式） ----------
replace_method('ResourceMap', '.method static group([II)I', '''
.method static group([II)I
    .registers 3
    invoke-static {p0, p1}, %sRes322;->group([II)I
    move-result v0
    return v0
.end method''' % P)
replace_method('ResourceMap', '.method private static markerAmount([II)J', '''
.method private static markerAmount([II)J
    .registers 4
    invoke-static {p0, p1}, %sRes322;->markerAmount([II)J
    move-result-wide v0
    return-wide v0
.end method''' % P)
rep_in_method('ResourceMap', '.method private static colors()', '    const/4 v1, 0x4\n', '    const/4 v1, 0x7\n')
rep_in_method('ResourceMap', '.method private static colors()', '    const/4 v3, 0x3\n', '    const/4 v3, 0x6\n')
s = read('ResourceMap')
old = re.search(r'    const/4 v13, 0x3\n\n    if-ne v12, v13, (:cond_\w+)\n.*?    goto (:goto_\w+)\n', s, re.S)
assert old and 'aget v15, v10, v15' in old.group(0) and old.group(0).count('\n') < 40, 'renderLand'
new = ('    const/4 v13, 0x6\n\n    if-ne v12, v13, %s\n\n    invoke-static {v10}, %sRes322;->maxOf([I)I\n\n    move-result v13\n\n    goto %s\n'
       % (old.group(1), P, old.group(2)))
s = s[:old.start()] + new + s[old.end():]
write('ResourceMap', s)
log.append('ResourceMap.renderLand mixed -> 6')
rep_in_method('ResourceMap', '.method static drawHud(', '    if-gez v4, :cond_b4\n\n    move v6, v8\n', '    if-gez v4, :cond_b4\n\n    const/4 v6, 0x6\n')

# ---------- 8. ResourceMarkers279：标记按 6 种 ----------
rep_in_method('ResourceMarkers279', '.method add(', '    :goto_26\n    if-lt v0, v1, :cond_b3\n', '    :goto_26\n    const/4 v4, 0x6\n\n    if-lt v0, v4, :cond_b3\n')
rep_in_method('ResourceMarkers279', '.method draw(', '    :goto_ac\n    const/4 v2, 0x3\n', '    :goto_ac\n    const/4 v2, 0x6\n')

# ---------- 9. ProvinceResources279：省份面板 6 列 ----------
rep_in_method('ProvinceResources279', '.method static draw(', '    const/4 v7, 0x3\n\n    div-int/2addr v12, v7\n', '    const/4 v7, 0x6\n\n    div-int/2addr v12, v7\n')
s = read('ProvinceResources279')
m = re.search(r'    if-nez v5, (:cond_\w+)\n\n    sget-object v1, %sProvinceResources279;->sSteel:Ljava/lang/String;\n\n    goto (:goto_\w+)\n\n    \1\n    if-ne v5, v9, (:cond_\w+)\n\n    sget-object v1, %sProvinceResources279;->sOil:Ljava/lang/String;\n\n    goto \2\n\n    \3\n    sget-object v1, %sProvinceResources279;->sRubber:Ljava/lang/String;\n\n    \2\n' % ((re.escape(P),) * 3), s)
assert m, 'province text'
for lab in (m.group(1), m.group(3)):
    assert s.count(lab) == 2, lab
s = s[:m.start()] + ('    move/from16 v1, p4\n\n    invoke-static {v1, v5}, %sRes322;->provText(II)Ljava/lang/String;\n\n    move-result-object v1\n\n    %s\n' % (P, m.group(2))) + s[m.end():]
write('ProvinceResources279', s)
log.append('ProvinceResources279: text via Res322.provText')

# ---------- 10. KaissreichOpening：KR 坐标资源 ----------
rep('KaissreichOpening', '    invoke-static {v9, v15}, %sRegionalResources279;->apply(%sGame;Ljava/util/Map;)V\n' % (P, P),
    '    invoke-static {v9, v15}, %sRegionalResources279;->apply(%sGame;Ljava/util/Map;)V\n\n    invoke-static {v0, v15}, %sKr322;->deposits(%sScenario_GameData;Ljava/util/Map;)Ljava/util/Map;\n\n    move-result-object v15\n' % (P, P, P, P))

# ---------- 11. 旧存档补齐：Result/Country 反序列化后补到 6 项 ----------
for f in ['demand', 'domestic', 'exports', 'imports']:
    rep('CampaignTrade$Result', '.field final %s:[I' % f, '.field %s:[I' % f)
for cls in ['CampaignTrade$Result', 'IndustryRules$Country']:
    s = read(cls)
    assert 'readObject(' not in s, cls
    s = s.rstrip('\n') + '''

.method private readObject(Ljava/io/ObjectInputStream;)V
    .registers 2
    invoke-virtual {p1}, Ljava/io/ObjectInputStream;->defaultReadObject()V
    invoke-static {p0}, %sRes322;->fix(%s%s;)V
    return-void
.end method
''' % (P, P, cls)
    write(cls, s)
    log.append('%s: readObject pad' % cls)

print('\n'.join(log))

# ---------- 12. 科研超前惩罚按钢铁雄心4：每超前一年 +200% ----------
s = read('ResearchSettlement')
old = 'const-wide v5, 0x3fd999999999999aL    # 0.4'
old2 = 'const-wide v1, 0x3fd999999999999aL    # 0.4'
assert s.count(old) == 1 and s.count(old2) == 1
s = s.replace(old, 'const-wide/high16 v5, 0x4000000000000000L    # 2.0').replace(old2, 'const-wide/high16 v1, 0x4000000000000000L    # 2.0')
write('ResearchSettlement', s)
log.append('ResearchSettlement: ahead penalty 0.4 -> 2.0 per year')
print('\n'.join(log[-1:]))
rep('ResearchSettlement', '\\u6b64\\u9879\\u4f7f\\u7528\\u9ed8\\u8ba4 0.4"', '\\u6b64\\u9879\\u4f7f\\u7528\\u9ed8\\u8ba4 2"')
