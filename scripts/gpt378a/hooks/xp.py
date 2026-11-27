"""在真实陆战/海上压力成功后记录该师的参战，不在渲染线程轮询。"""
from pathlib import Path
import sys

PACKAGE = 'age/of/civilizations2/jakowski/lukasz'
P = 'L' + PACKAGE + '/'

def patch(root):
    base = Path(root) / PACKAGE
    def insert(file, old, new):
        f=base/(file+'.smali')
        s=f.read_text()
        if s.count(old)!=1: raise ValueError('目标指令不唯一 '+file)
        f.unlink()
        f.write_text(s.replace(old,new))
    d=P+'DivisionModel$Division;'
    pressure=f'invoke-static {{v0, v14, v15, v1}}, {P}FormationTraits;->battlePressure({d}DI)V'
    insert('DivisionCombat',pressure,pressure+f'\n\n    invoke-static {{v9, v1}}, {P}Gen378;->landCombat({P}DivisionCombat$Force;I)V')
    marker='    .catch Ljava/lang/RuntimeException; {:try_start_ca .. :try_end_cd} :catch_ce\n\n    goto :goto_d9'
    insert('NavalSettlement',marker,marker.replace('    goto',f'    invoke-static {{v11, v6, v0}}, {P}Gen378;->combat(I{d}I)V\n\n    goto'))

if __name__ == '__main__': patch(sys.argv[1])
