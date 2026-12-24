#!/usr/bin/env python3
"""Build v399s33 terrain, battalion movement, pursuit and flat battle markers."""
from hashlib import sha256
from pathlib import Path
import shutil
from tempfile import TemporaryDirectory

import build_v399s32 as s32
from v399s10_startup import P, PKG

BUBBLE = P + 'DivisionMap$CombatBubble;'
BATCH = 'Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
TARGETS = {
    'WarfareNavalConfig399s14': 'd2dbf082bb54eaf4602f041ca5ba25c269388235bf0288dcdd9cf231b31f236d',
    'DivisionManeuver': s32.pursuit.PATCHED['DivisionManeuver'],
    'BattleArt397q': 'cbad81022822b3c52c59aa40ae8984efe449f75b3fe239cc7ed4e554bca54256',
    'Markers397r': 'd7944e904acb9dda0ea4bbe8339972cff824be5f2dd0a687a86ffd1388ce4ad9',
    'ObserverBattle399s26': '1eb2a97832f94d71086215e056027c7aea0f75228775469487ad087f5521f432',
    'MenuManager': 'a5ac132a170a0f896807eb7c1093cea751de3bb7e7fc2cfa39f7959d2b4c2786',
    'Map_TouchManager': '0411df3447a45bc779e9bed383e9038491a3be99dafc38ef44267f2d51de5dc8',
}
PATCHED = {
    'WarfareNavalConfig399s14': 'f7bd2a9bbebd301c2eb36d946157ac19bdc5cde8f5d8ce161585a2653794a3b8',
    'DivisionManeuver': 'acbcff26c0b12c942cae008f8a9fe89e7ec9025654f4a489921b7b8984c752d0',
    'BattleArt397q': '5bfc7c94efea24d5bd34aaee6935c43700b19f7206b0ffe0bdab2afa9e05d715',
    'MenuManager': '1e416ebb249b8aaebb7d8ef237cec307ef1825b31b4d478d7e321fe89418b30b',
    'ObserverBattle399s26': '05d69e58a61847a313f3f4b2083e02caa9b54f08318f92f0fb370211afb88384',
    'Map_TouchManager': 'd0bcf93baac066b553c6b03cde5b90a50adbed7c1bb03d2f8d40457b01810613',
    'Markers397r': '5a86dd24a4c4418c4677514ff5128bfdd1a9427cf62cde8094b68aea39bc8966',
}
GAMEPLAY = s32.s31.s29.SRC / 'v399s33-gameplay'
REPLACED = ('Rally399s32', 'MoveCost399s28')
ADDED = ('BattleLayer399s33',)
LAYER = P + 'BattleLayer399s33;'
BADGE = f'    invoke-static/range {{p0 .. p2}}, {P}Markers397r;->reportBadge({BATCH}F{BUBBLE})V'
RECENT = f'.method private static recent({BUBBLE})Z\n    .registers 6\n'
FIRST = {
    # This was the sole draw call. The method also registered the hit box.
    'BattleArt397q': (BADGE, '    # s33: no badge or hit box after combat'),
    # A battle can finish between the most recent draw and the tap. Continue
    # picking other nearby markers instead of opening an invisible report.
    'Markers397r': ('    :cond_d7\n    const/4 v15, 0x2', '    :cond_d7\n    goto :goto_115'),
    # Spectator rendering and taps both check recent(). v0 is scratch before
    # the original turn-age comparison. No extra locals or float branches.
    'ObserverBattle399s26': (RECENT, RECENT + f'''
    iget v0, p0, {BUBBLE}->days397k:I

    if-lez v0, :cond_1d

    iget-object v0, p0, {BUBBLE}->ongoing397k:Ljava/util/List;

    if-eqz v0, :cond_1d

    invoke-interface {{v0}}, Ljava/util/List;->isEmpty()Z

    move-result v0

    if-nez v0, :cond_1d
'''),
}


# Defer just the live badge. Planned orders, historical reports and HUDs
# retain their existing rendering and touch coordinate systems.
START = f"    :cond_16\n    iget v2, v1, {BUBBLE}->province:I"
ANCHOR = f"    :goto_71\n    invoke-static/range {{p2 .. p3}}, {P}BattleAssessment;->perspective"
END = f"    invoke-static {{p1}}, {P}TerrainMesh384;->finish({BATCH})V"
HIT = f"    sget-object v0, {P}ObserverBattle399s26;->drawing:{BUBBLE}"
POSITION = "    move/from16 v12, p0\n\n    move/from16 v13, p1"
TAP = f"    invoke-static {{p1, p2}}, {P}ObserverBattle399s26;->tap(II)Z"
DIV = P + 'DivisionModel$Division;'
COST = P + 'MoveCost399s28;'
PAY = f"""    invoke-static {{p0, v4, v5}}, {COST}->advance({DIV}D)D
    move-result-wide v4"""
DISPLAY = f"""    invoke-static {{p0, v1}}, {P}DivisionManeuver;->advanceCost({DIV}I)D

    move-result-wide v1"""
OLD_BASE = f"""    iget-object v0, p0, {P}DivisionModel$Division;->template:{P}DivisionModel$Template;

    const/4 v1, 0x3

    invoke-virtual {{v0, v1}}, {P}DivisionModel$Template;->share(I)D

    move-result-wide v0

    const-wide/high16 v2, 0x4010000000000000L    # 4.0

    mul-double v0, v0, v2

    add-double/2addr v0, v2

    const-wide/high16 v2, 0x4018000000000000L    # 6.0

    iget-object p0, p0, {P}DivisionModel$Division;->template:{P}DivisionModel$Template;

    const/4 v4, 0x4

    invoke-virtual {{p0, v4}}, {P}DivisionModel$Template;->share(I)D

    move-result-wide v5

    mul-double v5, v5, v2

    add-double/2addr v0, v5"""
WIDTH = f"    sput v3, {P}WarfareNavalConfig399s14;->terrainWidthMultiplier:F"
EDITS = {
    # Apply once after decoding the legacy scale on every config load.
    # v4 is free until the following pressure setting. Keep rounding in
    # LandWarfare so all terrain overrides and AI width queries agree.
    'WarfareNavalConfig399s14': ((WIDTH, """    const/high16 v4, 0x3f000000    # 0.5f
    mul-float/2addr v3, v4
""" + WIDTH),),
    # p1 holds the new streak. In status v3 is free after computing
    # the next streak and v1/v2 are about to be overwritten by its cost.
    'DivisionManeuver': (
        # Replace the two vehicle-share additions. The limiting battalion
        # already accounts for vehicles. v4 still caps the streak index.
        (OLD_BASE, f"""    invoke-static {{p0}}, {COST}->plain({DIV})D

    move-result-wide v0

    const/4 v4, 0x4"""),
        (PAY, PAY + f"""
    invoke-static {{v4, v5, p1}}, {COST}->pressure(DI)D
    move-result-wide v4"""),
        (DISPLAY, '    move v3, v1\n' + DISPLAY + f"""

    invoke-static {{v1, v2, v3}}, {COST}->pressure(DI)D

    move-result-wide v1""")),
    'BattleArt397q': (FIRST['BattleArt397q'],
        (START, START.replace('    iget v2', f"""    invoke-static/range {{p1 .. p3}}, {LAYER}->defer(F{BUBBLE}I)Z

    move-result v2

    if-eqz v2, :s33_flat

    return-void

    :s33_flat
    iget v2""")),
        # v3/v2 hold the interpolated X/Y. v8..v10 are dead at this point.
        (ANCHOR, ANCHOR.replace('    invoke-static/range', f"""    invoke-static {{v3, v2}}, {LAYER}->center(II)J

    move-result-wide v8

    long-to-int v2, v8

    const/16 v10, 0x20

    shr-long/2addr v8, v10

    long-to-int v3, v8

    invoke-static/range"""))),
    'MenuManager': ((END, END + f"\n\n    invoke-static {{p1}}, {LAYER}->draw({BATCH})V"),),
    'ObserverBattle399s26': (FIRST['ObserverBattle399s26'],
        (HIT, HIT + f"""

    if-nez v0, :cond_6

    sget-object v0, {LAYER}->observed:{BUBBLE}""")),
    # Tilt381.point already saved the original touch before terrain picking.
    # v3 and v4 are scratch in actionUp. The normal map coordinates survive.
    'Map_TouchManager': ((TAP, f"""    sget v3, {P}Tilt381;->screenX:I

    sget v4, {P}Tilt381;->screenY:I

    invoke-static {{v3, v4}}, {P}ObserverBattle399s26;->tap(II)Z"""),),
    'Markers397r': (FIRST['Markers397r'],
        (POSITION, POSITION + f"""

    if-nez v7, :s33_planned

    sget v12, {P}Tilt381;->screenX:I

    sget v13, {P}Tilt381;->screenY:I

    :s33_planned""")),
}


def digest(source):
    return sha256(source.encode()).hexdigest()


def convert(name, source, reverse=False):
    before, after = TARGETS[name], PATCHED[name]
    if reverse:
        before, after = after, before
    if digest(source) != before:
        raise ValueError(f'Unexpected s33 input for {name}')
    changed = source
    for old, new in EDITS[name]:
        if reverse:
            old, new = new, old
        if changed.count(old) != 1:
            raise ValueError(f'Unknown s33 anchor in {name}')
        changed = changed.replace(old, new, 1)
    if digest(changed) != after:
        raise ValueError(f'Unexpected s33 output for {name}')
    return changed


def patch_all(smali, reverse=False):
    staged = {}
    for name in TARGETS:
        path = smali / PKG / (name + '.smali')
        raw = path.read_bytes().decode()
        source = raw.replace('\r\n', '\n')
        if '\r' in source or '\r\n' in raw and '\n' in raw.replace('\r\n', ''):
            raise ValueError('Mixed line endings for ' + name)
        if not reverse and digest(source) == PATCHED[name]:
            convert(name, source, True)
            continue
        result = convert(name, source, reverse)
        if convert(name, result, not reverse) != source:
            raise ValueError('Irreversible edit in ' + name)
        staged[path] = result.replace('\n', '\r\n') if '\r\n' in raw else result
    if staged and len(staged) != len(TARGETS):
        raise ValueError('Partial s33 patch')
    for path, source in staged.items():
        path.write_bytes(source.encode())


def post_overlay(smali):
    def patched(name):
        path = smali / PKG / (name + '.smali')
        return digest(path.read_text(encoding='utf-8')) == PATCHED[name]

    if not any(map(patched, TARGETS)):
        s32.post_overlay(smali)
        patch_all(smali)
        return
    patch_all(smali)
    with TemporaryDirectory(prefix='s33-replay-') as temp:
        tree = Path(temp) / 'tree'
        shutil.copytree(smali, tree)
        patch_all(tree, True)
        s32.post_overlay(tree)
        patch_all(tree)
        for name in TARGETS:
            relative = Path(PKG) / (name + '.smali')
            if (tree / relative).read_bytes() != (smali / relative).read_bytes():
                raise ValueError('Non-idempotent s33 patch for ' + name)


def main():
    if {p.stem for p in GAMEPLAY.glob('*.java')} != set(ADDED + REPLACED):
        raise ValueError('Unexpected v399s33 sources')
    s31 = s32.s31
    sources = s31.s29.gameplay_sources()
    for build in (s31, s32):
        sources += [build.GAMEPLAY / (name + '.java') for name in build.ADDED]
    sources += [GAMEPLAY / (name + '.java') for name in ADDED]
    overrides = s31.source_overrides()
    for name in REPLACED:
        original, = [path for path in sources if path.stem == name]
        if original in overrides:
            raise ValueError('Unexpected prior override of ' + name)
        overrides[original] = GAMEPLAY / original.name
    s31.s29.base.main(version='v399s33', extra_sources=sources, source_overrides=overrides,
                      post_overlay=post_overlay, description=__doc__)


if __name__ == '__main__':
    main()
