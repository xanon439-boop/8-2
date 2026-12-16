#!/usr/bin/env python3
"""Prioritize manual rail taps over unit actions, preserving menu, drag and pinch input."""
from pathlib import Path
from tempfile import TemporaryDirectory
import build_v399s38 as old
from build_v399s38 import P,PKG,once

SRC=old.SRC.parent/'v399s39-gameplay'
T=P+'RailTouch399s39;'

def sources(tmp):
    for src in old.sources(tmp):
        t=src.read_text()
        if src.stem=='SupplyMap399s36':
            t=once(t,'int x0=0,y0=0;', 'if(preview)RailTouch399s39.choices(sb,job,zoom);\n        int x0=0,y0=0;')
            t=once(t,'Math.max(36,CFG.TEXT_HEIGHT*2+8)','Math.max(CFG.GAME_HEIGHT/14,CFG.TEXT_HEIGHT*3+12)')
            t=once(t,'Math.max(116,CFG.TEXT_HEIGHT*8)','Math.max(CFG.GAME_WIDTH/9,CFG.TEXT_HEIGHT*9)')
        elif src.stem=='RailConstruction399s38':
            t=once(t,'!Tilt381.tap() || CFG.map.getMapScale().getScaleMode()', 'RailTouch399s39.blocked')
            t=once(t,'button(sb,2,hasEdge?"确认施工":"点相邻格",hasEdge);','button(sb,2,hasEdge?"确认施工":"点亮格",true);')
            t=once(t,'else confirm(draft,false);\n            }','''else confirm(draft,false);
            }else note("点青色标记所在的相邻省份，接通后即可确认施工");''')
            t=once(t,'起点已选 · 请逐格点相邻陆地','起点已选 · 请点青色标记所在的相邻省份')
            t=once(t,'else note("请点未经过的己方相邻陆地");','''else if(next==draft[draft.length-1])note("这里已是线路终点，请点相邻省份");
            else if(!own(builder,next))note("只能在己方陆地铺轨");
            else note("请点带青色标记的相邻省份");''')
        else:
            yield src
            continue
        out=tmp/src.name
        out.write_text(t)
        yield out
    yield from sorted(SRC.glob('*.java'))

def overlay(smali):
    old.overlay(smali)
    path=smali/PKG/'Touch.smali'
    t=path.read_text()
    def gate(method):
        return f"""    invoke-static {{p1, p2, p3}}, {T}->{method}(III)Z
    move-result v0
    if-eqz v0, :rail39_{method}
    return-void
    :rail39_{method}
"""
    for name,target in [('begin','Ui394;->down'),('move','UiControls397p;->motion')]:
        a=f'    invoke-static {{p1, p2, p3}}, {P}{target}'
        t=once(t,a,gate(name)+a)
    a=f'    invoke-static {{p1, p2, p3}}, {P}UiControls397p;->release'
    t=once(t,a,gate('up').replace('    return-void',f'    invoke-static {{}}, {P}Touch;->resetAllModes()V\n    return-void')+a)
    a='.method protected final actionMove(IIII)V\n    .registers 6'
    path.write_text(once(t,a,a+f'\n    invoke-static {{}}, {T}->cancel()V'))
    path=smali/PKG/'Map_TouchManager.smali'
    t=path.read_text()
    a=f'    invoke-static {{p1, p2}}, {P}Tilt381;->down(II)V'
    t=once(t,a,a+f'\n    invoke-static {{p1, p2}}, {T}->map(II)Z\n    move-result v2')
    a=f'    invoke-static {{p0, p1, p2}}, {P}FieldTouch;->down'
    path.write_text(once(t,a,'    if-nez v2, :cond_2c\n'+a))

if __name__=='__main__':
    with TemporaryDirectory(prefix='rail39-') as d:
        old.prev.prev.old.s34.build('v399s39',list(sources(Path(d))),overlay,__doc__,old.prev.api)
