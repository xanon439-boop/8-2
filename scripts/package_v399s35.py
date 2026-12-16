#!/usr/bin/env python3
"""Build full and DEX-only phone patches against the verified s34 Earth assets."""
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile
from sys import argv
from build_v399s33 import BATCH, P
from package_v399s33 import GameplayDex
from v399s28_scenario import zip_bytes

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'release/v399s34/AoC2_v399s34_PATCH.zip'
BASE_SHA = '9f884553f5850525aed1404ecfe99f416409ce918e25f3fad1f8141f654aa8a2'

class EarthDex(GameplayDex):
    version = 'v399s35'

    @property
    def required_classes(self):
        return super().required_classes.union(('Game', 'EarthBorders399s35', 'EarthAlignment386', 'HubSupply'))

    def _load_classes(self):
        super()._load_classes()
        self.check_static_calls(('Game', 'drawActiveProvinceBorder', f'({BATCH})V'),
                                ('EarthBorders399s35', 'draw', f'({P}Game;{BATCH})V'), 1)
        self.check_static_calls(('EarthAlignment386', 'published', '(Ljava/lang/Object;)V'),
                                ('EarthBorders399s35', 'normalize', f'({P}Game;)V'), 1)
        self.check_static_calls(('HubSupply', 'radius', f'({P}Province;)I'),
                                ('HubSupply', 'effectiveRange', '(I)I'), 1)

def pack(dest, name, contents, version='v399s35'):
    target = dest / (f'AoC2_{version}_' + name + '.zip')
    target.write_bytes(zip_bytes(contents))
    with ZipFile(target) as z:
        if z.namelist() != list(contents) or any(z.read(k) != data for k, data in contents.items()):
            raise ValueError('zip check failed')
    print(target.name, len(contents), target.stat().st_size, flush=True)

def main(dex, dest, check=EarthDex):
    if sha256(BASE.read_bytes()).hexdigest() != BASE_SHA:
        raise ValueError('s34 patch hash')
    check(dex)
    dest.mkdir(exist_ok=True, parents=True)
    data = dex.read_bytes()
    (dest / 'classes.dex').write_bytes(data)
    pack(dest, 'DEX', {'classes.dex': data}, check.version)
    with ZipFile(BASE) as z:
        contents = {name:z.read(name) for name in z.namelist()}
        if len(contents) != len(z.namelist()) or contents['classes.dex'] == data:
            raise ValueError('invalid patch input')
    contents['classes.dex'] = data
    pack(dest, 'PATCH', contents, check.version)

if __name__ == '__main__':
    main(Path(argv[1]), Path(argv[2]))
