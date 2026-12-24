#!/usr/bin/env python3
"""Verify both the province build row and map input in the shipped DEX."""
from pathlib import Path
from sys import argv
from build_v399s38 import P, SB
from package_v399s37 import DeskDex, main

class ProvinceRailDex(DeskDex):
    version='v399s38'

    @property
    def required_classes(self):
        return super().required_classes.union(('RailConstruction399s38','Menu_InGame_Build','RailWorks399s36'))

    def _load_classes(self):
        super()._load_classes()
        row='RailConstruction399s38'
        for a,b,c,d,e in [
            ('Menu_InGame_Build','<init>','()V','append','(Ljava/util/List;I)V'),
            ('SupplyMap399s36','toolbar',f'({SB})V','controls',f'({SB})V'),
            ('SupplyMap399s36','tap','(II)Z','point','(II)Z'),
            ('HubSupply','draw',f'({SB})V','ordinaryPreview',f'({SB})V'),
            ('Rail361','draw',f'({SB})V','showNetwork','()Z'),
            ('RailDesk399s37','ready','()Z','mapMode','()Z')]:
            self.check_static_calls((a,b,c),(row,d,e),1)
        self.check_static_calls((row,'actionElement','(I)V'),('RailWorks399s36','extend','(I[III)[I'),1)
        self.check_static_calls((row,'point','(II)Z'),('RailWorks399s36','extend','(I[III)[I'),1)

if __name__=='__main__':
    main(Path(argv[1]),Path(argv[2]),ProvinceRailDex)
