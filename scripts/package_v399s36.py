#!/usr/bin/env python3
"""Require live hooks on the phone DEX before combining it with unchanged map assets."""
from pathlib import Path
from sys import argv
from build_v399s36 import DIV, PROV, P, NET, SB
from package_v399s35 import EarthDex, main

class LogisticsDex(EarthDex):
    version='v399s36'

    @property
    def required_classes(self):
        return super().required_classes.union(('RailWorks399s36','SupplyMap399s36','Logistics399s36',
            'IndustryRules','Rail361','SupplyReplenishment','Map_TouchManager','SupplyNetwork',
            'CampaignFix','BlankTap399s25','DivisionLogistics','DivisionCombat','SupplyView','DivisionCounters'))

    def _load_classes(self):
        super()._load_classes()
        works,ui,log='RailWorks399s36','SupplyMap399s36','Logistics399s36'
        hooks=[
            ('HubSupply','effectiveRange','(I)I',log,'radius','(I)I'),
            ('SupplyReplenishment','connectedRate',f'({NET}II)D',log,'replacement',f'({NET}II)D'),
            ('DivisionCombat','turnlogBody_strength','(Ljava/util/List;ZIZ)D',log,'factor',f'({DIV}IZ)D'),
            ('DivisionLogistics','maintain',f'({P}DivisionModel$State;{P}DivisionRuntime$World;)V',
                log,'maintain',f'({DIV}{P}DivisionRuntime$World;)V'),
            ('IndustryRules','work','(ILjava/util/List;)V',works,'reserve','(ID)D'),
            ('IndustryRules','work','(ILjava/util/List;)V',works,'finish','(I)V'),
            ('IndustryRules','labor',f'(I){P}IndustryRules$Labor;',works,'preview','(ID)D'),
            ('Rail361','compute','(I)[F',works,'flows','(I)[F'),
            ('Province','setCivID','(IZZ)V',works,'capture',f'({PROV}I)V'),
            ('Province','setCivID_Just','(I)V',works,'capture',f'({PROV}I)V'),
            ('MenuManager','draw',f'({SB})V',ui,'toolbar',f'({SB})V'),
            ('HubSupply','draw',f'({SB})V',ui,'hubs',f'({SB})V'),
            ('Map_TouchManager','actionUp_setActiveProvinceID','(II)V',ui,'tap','(II)Z'),
            ('BlankTap399s25','handled','(II)Z',ui,'tap','(II)Z'),
            ('Rail361','draw',f'({SB})V',ui,'edge','(III)V'),
            ('DivisionCounters','draw',f'({PROV}{SB}F)Z',ui,'warning',f'({SB}II{PROV})V'),
        ]
        for item in hooks:
            self.check_static_calls(item[:3],item[3:],1)

if __name__=='__main__':
    main(Path(argv[1]),Path(argv[2]),LogisticsDex)
