#!/usr/bin/env python3
"""Require the live constructor hook and all sixteen hidden rows."""
from pathlib import Path
from sys import argv
from package_v399s40 import GroundDex,main

class MapMenuDex(GroundDex):
    version='v399s41'

    @property
    def required_classes(self):
        return super().required_classes.union(('Menu_InGame_MapModes','TechnologyRetirement'))

    def _load_classes(self):
        super()._load_classes()
        trim=('TechnologyRetirement','trimMap399s41','(Ljava/util/List;)V')
        self.check_static_calls(('Menu_InGame_MapModes','<init>','()V'),trim,1)
        self.check_static_calls(trim,('TechnologyRetirement','hideRow','(Ljava/util/List;I)V'),16)

if __name__=='__main__':
    main(Path(argv[1]),Path(argv[2]),MapMenuDex)
