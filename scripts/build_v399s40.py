#!/usr/bin/env python3
"""Keep construction rails in map space and enter supply without opening a report."""
from pathlib import Path
from tempfile import TemporaryDirectory
import build_v399s39 as prev
from build_v399s39 import P,PKG,once

SB=prev.old.SB
SIG=f'({SB}FFFFFLcom/badlogic/gdx/graphics/Color;)V'

def overlay(smali):
    prev.overlay(smali)
    root=smali/PKG
    # The preview pass already has Tilt381.on(batch). Reuse the native textured
    # quad without projecting its endpoints a second time. The earlier Rail361
    # pass still projects and clips finished track before submitting the quad.
    path=root/'Map382.smali'
    text=path.read_text()
    a=text.index('.method static railSegment'+SIG)
    b=text.index('.end method',a)
    segment=text[a:b]
    prefix,tail=segment.split('    :goto_5f\n')
    start=prefix.index('    :cond_57')
    args=prefix[start+len('    :cond_57\n'):]
    density=prefix[prefix.index('    invoke-static {}'):prefix.index('    .line 320')]
    assert 'railDensity()F' in density and 'move/from16 v4, p4' in args
    body=prefix[:start]+f'''    :goto_5f
    move/16 p1, v2
    move/16 p2, v1
    move/16 p3, v3
    move/16 p4, v4
    :cond_57
    invoke-static/range {{p0 .. p6}}, {P}Map382;->railGround399s40{SIG}
    return-void
.end method

.method static railGround399s40{SIG}
    .registers 23
'''+density+args+tail
    path.write_text(text[:a]+body+text[b:])
    path=root/'SupplyMap399s36.smali'
    text=path.read_text()
    a=text.index('.method static route(')
    b=text.index('.end method',a)
    path.write_text(text[:a]+once(text[a:b],'->railSegment'+SIG,'->railGround399s40'+SIG)+text[b:])
    path=root/'SupplyView.smali'
    text=path.read_text()
    a=text.index('.method static enter()V')
    b=text.index('.end method',a)
    method=text[a:b]
    i=method.index('    invoke-static {}, '+P+'SupplyView;->legend()')
    assert 'Stats398e;->queueSupply()V' in method[i:] and 'SupplyRules;->ensure()V' in method[:i]
    path.write_text(text[:a]+method[:i]+'    return-void\n'+text[b:])

if __name__=='__main__':
    with TemporaryDirectory(prefix='rail40-') as d:
        prev.old.prev.prev.old.s34.build('v399s40',list(prev.sources(Path(d))),overlay,__doc__,prev.old.prev.api)
