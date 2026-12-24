#!/usr/bin/env python3
"""Build the three-day supply, occupation and manual railway update."""
from pathlib import Path
import re
import build_v399s35 as old
from v399s10_startup import P, PKG

SRC=Path(__file__).resolve().parents[1]/'src/v399s36-gameplay'
DIV=P+'DivisionModel$Division;'
PROV=P+'Province;'
NET=P+'SupplyNetwork;'
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
COLOR='Lcom/badlogic/gdx/graphics/Color;'
LOG=P+'Logistics399s36;'
WORK=P+'RailWorks399s36;'
UI=P+'SupplyMap399s36;'
FIELDS={'Save_Provinces_GameData':['railReady36:I','hubReady36:I'],
        'IndustryRules$Country':['railJob36:[I'],
        'DivisionModel$Division':['logTurn36:I','logDays36:I','logLoss36:I','logRelief36:Z']}

def once(t,a,b):
    if t.count(a)!=1: raise ValueError((a,t.count(a)))
    return t.replace(a,b)

def prepare(smali):
    root=smali/PKG
    for name,fields in FIELDS.items():
        f=root/(name+'.smali')
        t=f.read_text()
        if 'serialVersionUID:J' not in t: raise ValueError(name)
        t=once(t,'# instance fields','# instance fields\n'+''.join('.field '+k+'\n' for k in fields))
        f.write_text(t)
    for n,a,b in [('Rail361','private static passable(','static passable('),
                  ('SupplyRules','.field private static supplied:[Z','.field static supplied:[Z'),
                  ('SupplyNetwork','.method private stationFor(','.method final stationFor(')]:
        f=root/(n+'.smali')
        t=once(f.read_text(),a,b)
        if n=='Rail361':
            for k in ('OTHER','CUT'):
                t=once(t,'.field private static final '+k+':','.field static final '+k+':')
        if n=='SupplyNetwork':
            t=re.sub(r'invoke-direct(.*?SupplyNetwork;->stationFor\()',r'invoke-virtual\1',t)
        f.write_text(t)

def compile_api(smali):
    # Keep the historical byte-for-byte checks on the s35 intermediate intact.
    paths=[smali/PKG/(n+'.smali') for n in (*FIELDS,'Rail361','SupplyRules','SupplyNetwork')]
    saved={p:p.read_bytes() for p in paths}
    prepare(smali)
    def restore():
        for path,data in saved.items(): path.write_bytes(data)
    return restore

def overlay(smali):
    old.post_overlay(smali)
    prepare(smali)
    root=smali/PKG
    def edit(name,method,fn):
        f=root/(name+'.smali')
        t=f.read_text()
        method+='(Ljava/util/List;ZIZ)D' if method=='turnlogBody_strength' else '('
        m,=re.finditer(r'^\.method [^\n]* '+re.escape(method)+r'[^\n]*\n',t,re.M)
        i=m.end();j=t.index('.end method',i)
        f.write_text(t[:i]+fn(t[i:j])+t[j:])
    def swap(n,m,a,b): edit(n,m,lambda s:once(s,a,b))
    def body(n,m,code): edit(n,m,lambda s:'    '+code.strip()+'\n')
    def hook(n,m,code):
        def insert(t):
            h,=re.findall(r'    .registers \d+\n',t)
            return once(t,h,h+code+'\n')
        edit(n,m,insert)
    # Country uses GetField rather than defaultReadObject. Preserve missing jobs in old saves.
    a='    const-string v1, "materialHalfCarry399s5"'
    swap('IndustryRules$Country','readObject',a,f'''    const-string v1, "railJob36"
    const/4 v2, 0x0
    invoke-virtual {{v0, v1, v2}}, Ljava/io/ObjectInputStream$GetField;->get(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v4
    check-cast v4, [I
    iput-object v4, p0, {P}IndustryRules$Country;->railJob36:[I

'''+a)
    body('HubSupply','effectiveRange',f'''.registers 2
    invoke-static {{p0}}, {LOG}->radius(I)I
    move-result v0
    if-lez v0, :range_done
    add-int/lit8 v0, v0, 0x2
    :range_done
    return v0''')
    body('SupplyReplenishment','connectedRate',f'''.registers 5
    invoke-static {{p0, p1, p2}}, {LOG}->replacement({NET}II)D
    move-result-wide v0
    return-wide v0''')
    swap('SupplyReplenishment','rate','const-wide v1, 0x3fd999999999999aL    # 0.4',f'invoke-static {{p0, p1}}, {LOG}->partial(II)D\n    move-result-wide v1')
    body('BreakthroughCombat399s12','sharedSupplyLoss',f'''.registers 2
    invoke-static {{p0}}, {LOG}->estimate(I)F
    move-result v0
    return v0''')
    # One directional supply factor replaces the old province times stock product.
    def directional(n,m,args,newargs,extra=''):
        a=f'invoke-static {{{args}}}, {P}DivisionBalance;->supply({DIV}I)D'
        swap(n,m,a,extra+f'invoke-static {{{newargs}}}, {LOG}->factor({DIV}IZ)D')
    directional('DivisionCombat','turnlogBody_strength','v10, v11','v10, v11, v0')
    directional('BattleAssessment','side','v5, v0','v5, v0, v1','move/from16 v1, p1\n    ')
    # The explicit defense preview uses the same defensive multiplier.
    directional('BattleAssessment','defensivePower','v0, v1','v0, v1, v6')
    a=f'    iput-wide v3, v2, {DIV}->stability:D'
    swap('DivisionLogistics','maintain',a,a+f'''
    invoke-static {{v2, v0}}, {LOG}->maintain({DIV}{P}DivisionRuntime$World;)V''')
    a=f'    invoke-static {{p0, v3, v4}}, {P}Rally399s32;->rate({DIV}D)D\n\n    move-result-wide v3'
    swap('DivisionManeuver','recover',a,a+f'''
    invoke-static {{p0, v3, v4}}, {LOG}->recovery({DIV}D)D
    move-result-wide v3''')
    # Let isolated resting units receive the reduced recovery, not reinforcement or entrenchment.
    swap('DivisionModel','replenish','    :cond_72\n    if-eqz v8, :cond_b4','    :cond_72')
    a='Recovery399s25;->normal(D)D\n\n    move-result-wide v6\n\n'
    swap('DivisionModel','replenish',a,a+f'''    invoke-static {{v0, v6, v7}}, {LOG}->recovery({DIV}D)D
    move-result-wide v6
''')
    swap('DivisionModel','replenish','    :cond_90\n','    :cond_90\n    if-eqz v8, :cond_b4\n')
    for m in ('setCivID','setCivID_Just'):
        f=root/'Province.smali'
        t=f.read_text()
        i=t.index('.method public final '+m+('(IZZ)V' if m=='setCivID' else '(I)V'))
        j=t.index('.end method',i)
        a='    invoke-static {}, '+P+'FuelStorage;->invalidateCapacity()V'
        t=t[:i]+once(t[i:j],a,f'    invoke-static {{p0, p1}}, {WORK}->capture({PROV}I)V\n'+a)+t[j:]
        f.write_text(t)
    hook('Save_Provinces_GameData','resetData','''    const/4 v0, 0x0
    iput v0, p0, '''+P+'''Save_Provinces_GameData;->railReady36:I
    iput v0, p0, '''+P+'Save_Provinces_GameData;->hubReady36:I')
    body('Rail361','compute',f'''.registers 2
    invoke-static {{p0}}, {WORK}->flows(I)[F
    move-result-object v0
    return-object v0''')
    a='    iput-wide p2, v0, '+P+'SupplyRules$Node;->production:J'
    swap('SupplyNetwork','addCenter',a,f'''    invoke-static {{p2, p3, p1}}, {WORK}->output(JI)J
    move-result-wide p2
'''+a)
    body('Rail398t','level',f'''.registers 3
    invoke-static {{p0, p1}}, {WORK}->transport(II)I
    move-result v0
    return v0''')
    for m,a,b in [('labor','sub-double/2addr v2, v6','preview'),('work','sub-double/2addr v2, v9','reserve')]:
        swap('IndustryRules',m,a,a+f'''
    invoke-static {{v0, v2, v3}}, {WORK}->{b}(ID)D
    move-result-wide v2''')
    a=f'    invoke-static {{v0, v2, v3}}, {WORK}->preview(ID)D'
    swap('IndustryRules','labor',a,'    move-wide/from16 v11, v2\n'+a)
    a='    invoke-static {v0}, '+P+'NativeConstruction;->demand(I)D'
    swap('IndustryRules','labor',a,'    sub-double/2addr v11, v2\n'+a)
    a='    sub-double v11, v2, v6'
    swap('IndustryRules','labor',a,f'''    add-double/2addr v11, v6
    iput-wide v11, v1, {P}IndustryRules$Labor;->nativeBuild:D
'''+a)
    swap('IndustryRules','work','    return-void',f'''    invoke-static/range {{p0 .. p0}}, {WORK}->finish(I)V
    return-void''')
    visuals(root,edit,swap,body,hook)

def visuals(root,edit,swap,body,hook):
    # Editing consumes short taps ahead of counters, after pinch/terrain guards.
    for n,m,xy,at,ret in (
            ('Map_TouchManager','actionUp_setActiveProvinceID','p1, p2',
             '    invoke-static {v0, v1, v2}, '+P+'Desk348;->tap(', 'return-void'),
            ('BlankTap399s25','handled','p0, p1',
             '    sget-object v3, '+P+'CFG;->game:'+P+'Game;', 'return v3')):
        swap(n,m,at,f'''    invoke-static {{{xy}}}, {UI}->tap(II)Z
    move-result v3
    if-eqz v3, :normal36
    sput-boolean v3, {P}DivisionTouch;->handledMapTap:Z
    {ret}
    :normal36
'''+at)
    swap('SupplyView','detail',f'invoke-static {{v1}}, {P}SupplyView;->label(I)Ljava/lang/String;',
         f'invoke-static {{v0, v1}}, {UI}->label({PROV}I)Ljava/lang/String;')
    body('SupplyView','legend','''.registers 1
    const-string v0, "绿 充足  黄 紧张  橙 短缺  红 断供  暗红 持续断供"
    return-object v0''')
    def detail(t):
        i=t.rindex('    invoke-static {v6, v1}',0,t.index('->describeCutoff('))
        j=t.index('    .line 23',i)
        return t[:i]+t[j:]
    edit('SupplyView','detail',detail)
    a='    invoke-static {v6, v1}, '+P+'HubSupply;->detail(Ljava/lang/StringBuilder;I)V'
    swap('SupplyView','detail',a,a+f'''
    invoke-static {{v6, v1}}, {UI}->detail(Ljava/lang/StringBuilder;I)V''')
    swap('SeaBattle','paint',NET+'->mapColor(',UI+'->color(')
    a=f'    invoke-static {{p1}}, {P}BattleLayer399s33;->draw({SB})V'
    f=root/'MenuManager.smali'
    f.write_text(once(f.read_text(),a,a+f'''
    invoke-static {{p1}}, {UI}->toolbar({SB})V'''))
    hook('Rail361','draw',f'    invoke-static {{}}, {UI}->beforeRails()V')
    a='    move-object/from16 v28, v0\n\n    int-to-float v1, v12'
    swap('Rail361','draw',a,f'''    move/from16 v1, v33
    invoke-static {{v1, v2, v5}}, {UI}->edge(III)V
'''+a)
    swap('Rail361','draw',P+'Map382;->railSegment(',UI+'->segment(')
    a=f'    invoke-static {{p0}}, {P}SupplyHubMarker;->draw({SB})V'
    swap('HubSupply','draw',a,a+f'''
    invoke-static {{p0}}, {UI}->hubs({SB})V''')
    a='    add-int v22, v22, v19\n\n    const/16 v43, 0x2'
    swap('DivisionCounters','draw',a,f'''    move-object/from16 v6, p0
    invoke-static {{v1, v2, v3, v6}}, {UI}->warning({SB}II{PROV})V
'''+a)

if __name__=='__main__':
    old.s34.build('v399s36',[old.SOURCE,*sorted(SRC.glob('*.java'))],overlay,__doc__,compile_api)
