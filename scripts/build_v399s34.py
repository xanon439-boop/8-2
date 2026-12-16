#!/usr/bin/env python3
"""Build the expanded Earth loader and data-driven terrain combat modifiers."""
from pathlib import Path
import build_v399s33 as s33
from v399s10_startup import P, PKG

GAMEPLAY = Path(__file__).resolve().parents[1] / 'src/v399s34-gameplay'
RULES = P + 'TerrainRules399s34;'
FIELDS = ('frontlineAttack:F','frontlineAttrition:F','frontlineEnemyAir:F','frontlineFortLimit:I',
          'frontlineSickness:I','frontlineSupplyPenalty:F','frontlineTruckAttrition:F','frontlineTemperature:I')

def changes():
    width = '    const/high16 v4, 0x3f000000    # 0.5f\n    mul-float/2addr v3, v4\n' + s33.WIDTH
    start = '    const-class v0, '+P+'CombatWidth;\n\n    monitor-enter v0\n\n    .line 9\n    :try_start_3'
    power = f'    invoke-static {{p0, p1, v0, v1}}, {P}FormationTraits;->mountainPower({s33.DIV}ID)D\n\n    move-result-wide v0'
    wear = '    .line 85\n    :goto_47\n'
    field = '.field public frontlineCombatWidth:I'
    before = '    if-nez v6, :cond_77\n\n    const/4 v6, 0x2'
    atlas = f"""    if-nez v6, :cond_77

    invoke-static {{v2, v0}}, {P}EarthMasks399s34;->read(II)[B
    move-result-object v6
    if-eqz v6, :old_mask34
    invoke-static {{v1, v0, v3, v6}}, {P}EarthAlignment386;->matches({P}EarthAlignment386$Table;II[B)Z
    move-result v7
    if-eqz v7, :old_mask34
    invoke-static {{v6}}, {P}CIMUtils;->cimBytesToPixmap([B)Lcom/badlogic/gdx/graphics/Pixmap;
    move-result-object v6
    if-eqz v6, :old_mask34
    return-object v6

    :old_mask34
    const/4 v6, 0x2"""
    return {
        'StartupScenario399s10': [('0x19c4','0x2964',3)],
        'EarthAlignment386': [('0x19c4','0x2964',6),('Earth_6596.', 'Earth_10596.',2),(before,atlas,1)],
        'EarthAlignment386$Session': [('Earth_6596.','Earth_10596.',4)],
        'EarthAlignment386$Table': [('const/16 v0, 0x19c4','const/16 v0, 0x2964',1),('const/16 v6, 0x112d','const/16 v6, 0x2964',1)],
        'WarfareNavalConfig399s14': [(width,'    const/high16 v3, 0x3f800000    # 1.0f\n'+s33.WIDTH,1)],
        'Terrain_GameData3': [(field,field+''.join('\n\n.field public '+f for f in FIELDS),1)],
        'CombatWidth': [(start, f'''    iget v1, p1, {P}Terrain_GameData3;->frontlineAttack:F
    iget v2, p1, {P}Terrain_GameData3;->frontlineAttrition:F
    invoke-static {{p0, p2, v1, v2}}, {RULES}->loaded({P}TerrainTypesManager;IFF)V

'''+start,1)],
        'DivisionBalance': [(power, power+f'''

    invoke-static {{p1, p2, v0, v1}}, {RULES}->power(IZD)D
    move-result-wide v0''',1)],
        'CombatWear399s20': [(wear,wear+f'''    invoke-static {{p0, p1}}, {RULES}->wear(D)D
    move-result-wide p0

''',1)],
    }

def post_overlay(smali):
    root=smali/PKG
    already='Earth_10596.dat' in (root/'EarthAlignment386.smali').read_text()
    staged={}
    if not already:s33.post_overlay(smali)
    for name,edits in changes().items():
        path=root/(name+'.smali')
        text=path.read_text()
        for a,b,n in edits:
            if already:
                if text.count(b)!=n:
                    raise ValueError('partial s34 installation '+name)
                continue
            if text.count(a)!=n:raise ValueError((name,a,n,text.count(a)))
            text=text.replace(a,b)
        staged[path]=text
    if not already:
        for path,text in staged.items():path.write_text(text)

def build(version='v399s34', extra=(), overlay=post_overlay, description=__doc__, prepare_api=None):
    s32=s33.s32
    s31=s32.s31
    sources=s31.s29.gameplay_sources()
    for build in (s31,s32,s33):
        sources.extend(build.GAMEPLAY/(name+'.java') for name in build.ADDED)
    overrides=s31.source_overrides()
    for name in s33.REPLACED:
        original,=[p for p in sources if p.stem==name]
        overrides[original]=(GAMEPLAY if name=='MoveCost399s28' else s33.GAMEPLAY)/original.name
    sources.extend([GAMEPLAY/'TerrainRules399s34.java',GAMEPLAY/'EarthMasks399s34.java'])
    sources.extend(extra)
    s31.s29.base.main(version=version,extra_sources=sources,source_overrides=overrides,
                      post_overlay=overlay,description=description,prepare_api=prepare_api)

def main():
    build()

if __name__=='__main__':main()
