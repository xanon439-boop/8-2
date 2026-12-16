#!/usr/bin/env python3
"""Trim the in-game map menu while preserving native view IDs and external callers."""
from pathlib import Path
from tempfile import TemporaryDirectory
import re
import build_v399s40 as old
from build_v399s40 import P,PKG,once

HIDDEN="""Diseases DistanceFromCapital GrowthRate ImperialView ProvinceValue Continents
Regions WatchTowers Income Economy Development Happiness Unrest Governments
RecruitablePopulation Balance""".split()
OWNER=P+'TechnologyRetirement;'
LIST='(Ljava/util/List;)V'

def overlay(smali):
    old.overlay(smali)
    root=smali/PKG
    menu=root/'Menu_InGame_MapModes.smali'
    text=menu.read_text()
    # Original slot zero stays political. ResourceMap inserts its own slot at 1.
    keys=re.findall(r'const-string v[0-9]+, "([A-Za-z]+)"',text)
    assert keys.pop(0)=='MapModes' and len(keys)==len(set(keys))==29
    assert keys[3]=='Technology' and keys[0]=='Political'
    slots=sorted(keys.index(key)+1 for key in HIDDEN)
    assert len(set(slots))==16 and min(slots)>1 and 4 not in slots
    anchor=f'    invoke-static {{v0, v3}}, {OWNER}->hideRow(Ljava/util/List;I)V'
    menu.write_text(once(text,anchor,anchor+f'\n    invoke-static {{v0}}, {OWNER}->trimMap399s41{LIST}'))
    # Keep the list intact for original(), updateLanguage(), and modeAction().
    # The existing reorderMapModesElements packs visible rows after this step.
    path=root/'TechnologyRetirement.smali'
    code=f'\n.method static trimMap399s41{LIST}\n    .registers 2\n'
    for slot in slots:
        code+=f'    const/16 v0, {slot}\n    invoke-static {{p0, v0}}, {OWNER}->hideRow(Ljava/util/List;I)V\n'
    path.write_text(path.read_text()+code+'    return-void\n.end method\n')

if __name__=='__main__':
    with TemporaryDirectory(prefix='modes41-') as d:
        prev=old.prev
        prev.old.prev.prev.old.s34.build('v399s41',list(prev.sources(Path(d))),overlay,__doc__,prev.old.prev.api)
