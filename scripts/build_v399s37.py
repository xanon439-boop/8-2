#!/usr/bin/env python3
"""Build the supply map access and construction ETA fixes."""
from pathlib import Path
import re
import build_v399s36 as prev
from build_v399s36 import P, PKG, UI, SB, WORK, once

SRC=prev.SRC.parent/'v399s37-gameplay'
DESK=P+'RailDesk399s37;'
PLAN=P+'Construction399s37;'
SNAP=P+'ConstructionOverview$Snapshot;'
LABOR=P+'IndustryRules$Labor;'
MENU='(Ljava/lang/String;Ljava/util/List;'+P+'OrderMenu$Pick;Ljava/lang/Runnable;'

def expose(root):
    labor=root/'IndustryRules$Labor.smali'
    labor.write_text(once(labor.read_text(),'# instance fields','# instance fields\n.field railPool37:D'))
    native=root/'NativeConstruction.smali'
    s=native.read_text()
    for method in ['remaining','workKey','rate','canAdvance','need']:
        s=once(s,'.method private static '+method+'(','.method static '+method+'(')
    native.write_text(s)
    docks=root/'NavalDockWorks.smali'
    s=docks.read_text()
    for method in ['crewLimit','legacyPortAvailable','order','paused','workLeft']:
        s=once(s,'.method private static '+method+'(','.method static '+method+'(')
    docks.write_text(s)

def api(smali):
    restore=prev.compile_api(smali)
    root=smali/PKG
    saved={p:p.read_bytes() for p in [root/'IndustryRules$Labor.smali',root/'NativeConstruction.smali',root/'NavalDockWorks.smali']}
    expose(root)
    def reset():
        for p,b in saved.items():p.write_bytes(b)
        restore()
    return reset

def overlay(smali):
    prev.overlay(smali)
    root=smali/PKG
    expose(root)
    def edit(name,marker,fn):
        f=root/(name+'.smali')
        t=f.read_text()
        m,=re.finditer(r'^\.method [^\n]* '+re.escape(marker)+r'[^\n]*\n',t,re.M)
        i=m.end();j=t.index('.end method',i)
        f.write_text(t[:i]+fn(t[i:j])+t[j:])
    def body(name,method,code):edit(name,method+'(',lambda s:'    '+code.strip()+'\n')
    def move(s):
        call=f'    invoke-static {{p1}}, {UI}->toolbar({SB})V'
        s=once(s,call,'')
        a='    sget-object v1, '+P+'CFG;->achievement_Data:'
        assert s.count(a)==2
        return s.replace(a,call+'\n'+a,1)
    edit('MenuManager',f'draw({SB})V',move)
    body('SupplyMap399s36','active',f'''.registers 1
    invoke-static {{}}, {DESK}->ready()Z
    move-result v0
    return v0''')
    body('SupplyMap399s36','confirm',f'''.registers 2
    invoke-static {{p0, p1}}, {DESK}->confirmJob([IZ)V
    return-void''')
    # Center the screen control below the upper HUD on narrow landscape devices.
    body('SupplyMap399s36','y',f'''.registers 2
    sget v0, {P}CFG;->GAME_HEIGHT:I
    div-int/lit8 v0, v0, 0x7
    invoke-static {{}}, {UI}->h()I
    move-result v1
    add-int/lit8 v1, v1, 0x8
    invoke-static {{v0, v1}}, Ljava/lang/Math;->max(II)I
    move-result v0
    return v0''')
    a=f'    invoke-static {{p1, p2}}, {P}FieldTouch;->up(II)Z'
    edit('Map_TouchManager','actionUp(II)V',lambda s:once(s,a,f'''    invoke-static {{p1, p2}}, {DESK}->first(II)Z
    move-result v0
    if-eqz v0, :field37
    return-void
    :field37
'''+a))
    a=f'    invoke-static {{v1, v0, v2, p0}}, {P}OrderMenu;->show{MENU})V'
    edit('CampaignFix','hub(',lambda s:once(s,a,
        f'    invoke-static {{v1, v0, v2, p0, p1}}, {DESK}->menu{MENU}I)V'))
    # Capture the exact unrounded budget after repair and before rail reservations.
    a=f'    invoke-static {{v0, v2, v3}}, {WORK}->preview(ID)D'
    edit('IndustryRules','labor(',lambda s:once(s,a,f'    iput-wide v2, v1, {LABOR}->railPool37:D\n'+a))
    def overview(s):
        # Keep the repair rows. Replace the independent standard-time calculation.
        a='    iget-wide v0, v2, '+LABOR+'->total:D'
        assert s.count(a)==1
        return s[:s.index(a)]+f'''    move/from16 v0, p0
    invoke-static {{v10, v0}}, {PLAN}->append({SNAP}I)V
    return-object v10
'''
    edit('ConstructionOverview','snapshot(',overview)
    dock=P+'DockTime399s37;'
    site=P+'ConstructionRows$Site;'
    saved=P+'NavalRules$SavedState;'
    def preview(s):
        s=once(s,'    const/16 v1, 0x18',f'    iget-object v1, p0, {P}DockyardConstruction$BuildButton;->location:{site}')
        return once(s,P+'ConstructionCalendar;->timing(I)',dock+'->preview('+site+')')
    for name in ['actionElement','buildElementHover']:
        edit('DockyardConstruction$BuildButton',name+'(',preview)
    edit('DockyardConstruction$BuildButton','actionElement(',lambda s:once(s,r'\u6807\u51c6\u5de5\u671f ',''))
    edit('NavalDockWorks','show(',lambda s:once(s,
         f'{P}NavalDockWorks;->jobStatus(I{saved}I)',f'{dock}->project(I{saved}I)'))
    # Nonzero fractional work should never be rounded down to "0 points".
    edit('AuditRules','workLeft(',lambda s:once(once(s,
        '    invoke-static {v0, v1}, Ljava/lang/Math;->round(D)J',
        '    invoke-static {v0, v1}, Ljava/lang/Math;->ceil(D)D'),'    move-result-wide v0\n\n    const-wide/16 v2, 0x0','    move-result-wide v0\n    double-to-long v0, v0\n\n    const-wide/16 v2, 0x0'))

if __name__=='__main__':
    prev.old.s34.build('v399s37',[prev.old.SOURCE,*sorted(prev.SRC.glob('*.java')),*sorted(SRC.glob('*.java'))],overlay,__doc__,api)
