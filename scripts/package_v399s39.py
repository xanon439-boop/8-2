#!/usr/bin/env python3
"""Verify the native dispatch hooks and preview markers in the phone patch."""
from pathlib import Path
from sys import argv
from package_v399s38 import ProvinceRailDex,main,SB

class RailInputDex(ProvinceRailDex):
    version='v399s39'

    @property
    def required_classes(self):
        return super().required_classes.union(('RailTouch399s39','Touch','Map_TouchManager'))

    def _load_classes(self):
        super()._load_classes()
        for owner,method,args,target,sig in [
                ('Touch','actionDown','(III)V','begin','(III)Z'),
                ('Touch','actionMove','(III)V','move','(III)Z'),
                ('Touch','actionMove','(IIII)V','cancel','()V'),
                ('Touch','actionUp399s6bBase','(III)V','up','(III)Z'),
                ('Map_TouchManager','actionDown','(II)V','map','(II)Z'),
                ('SupplyMap399s36','route',f'({SB}[IFZ)V','choices',f'({SB}[IF)V')]:
            self.check_static_calls((owner,method,args),('RailTouch399s39',target,sig),1)

if __name__=='__main__':
    main(Path(argv[1]),Path(argv[2]),RailInputDex)
