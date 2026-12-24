#!/usr/bin/env python3
"""Validate the dispatchers and shared ETA code in the packaged DEX."""
from pathlib import Path
from sys import argv
from build_v399s37 import P, SNAP, MENU
from package_v399s36 import LogisticsDex, main

class DeskDex(LogisticsDex):
    version='v399s37'

    @property
    def required_classes(self):
        return super().required_classes.union(('RailDesk399s37','Construction399s37','DockTime399s37',
            'ConstructionOverview','DockyardConstruction$BuildButton','NavalDockWorks'))

    def _load_classes(self):
        super()._load_classes()
        hooks=[
            ('SupplyMap399s36','active','()Z','RailDesk399s37','ready','()Z'),
            ('SupplyMap399s36','confirm','([IZ)V','RailDesk399s37','confirmJob','([IZ)V'),
            ('Map_TouchManager','actionUp','(II)V','RailDesk399s37','first','(II)Z'),
            ('CampaignFix','hub',f'({P}Game;I)V','RailDesk399s37','menu',MENU+'I)V'),
            ('ConstructionOverview','snapshot','(I)'+SNAP,'Construction399s37','append',f'({SNAP}I)V'),
            ('NavalDockWorks','show','(IILjava/lang/Runnable;)V','DockTime399s37','project',
             f'(I{P}NavalRules$SavedState;I)Ljava/lang/String;'),
        ]
        for name,sig in [('actionElement','(I)V'),('buildElementHover','()V')]:
            hooks.append(('DockyardConstruction$BuildButton',name,sig,'DockTime399s37','preview',
                          f'({P}ConstructionRows$Site;)Ljava/lang/String;'))
        for item in hooks:
            self.check_static_calls(item[:3],item[3:],1)

if __name__=='__main__':
    main(Path(argv[1]),Path(argv[2]),DeskDex)
