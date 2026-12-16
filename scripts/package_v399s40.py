#!/usr/bin/env python3
"""Verify route and supply entry in the actual patch."""
from pathlib import Path
from sys import argv
from build_v399s40 import SIG,SB
from package_v399s39 import RailInputDex,main

class GroundDex(RailInputDex):
    version='v399s40'

    @property
    def required_classes(self):
        return super().required_classes.union(('Map382','Stats398e','SupplyRules','MapSupplyOpt399s14'))

    def _load_classes(self):
        super()._load_classes()
        route=('SupplyMap399s36','route',f'({SB}[IFZ)V')
        quad=('Map382','railGround399s40',SIG)
        finished=('Map382','railSegment',SIG)
        self.check_static_calls(route,quad,1)
        self.check_static_calls(route,finished,0)
        self.check_static_calls(finished,quad,1)
        for owner,method,count in [('Stats398e','queueSupply',0),('SupplyRules','invalidate',1),
                                   ('SupplyRules','ensure',1),('MapSupplyOpt399s14','requestImmediateRefresh',1)]:
            self.check_static_calls(('SupplyView','enter','()V'),(owner,method,'()V'),count)

if __name__=='__main__':
    main(Path(argv[1]),Path(argv[2]),GroundDex)
