"""Check exact inputs, reversible writes, whole-build replay and DEX packaging."""
import argparse
from hashlib import sha256
from pathlib import Path
import sys
from tempfile import TemporaryDirectory

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import build_v399s32 as build
import package_v399s32 as package


def check(old, new, dex):
    patch = build.pursuit
    def read(root, owner):
        return (root / build.PKG / (owner + '.smali')).read_text(encoding='utf-8')

    def files(root):
        return {p.relative_to(root): sha256(p.read_bytes()).digest() for p in root.rglob('*.smali')}

    before, after = files(old), files(new)
    added = {p.stem for p in after.keys() - before.keys()}
    assert added == set(build.ADDED) | {'Rally399s32$Leg', 'RetreatPaths399s32$Exit'}, added
    assert not before.keys() - after.keys()
    changed = {p.stem for p in before if before[p] != after[p]}
    assert changed == set(patch.TARGETS), changed
    with TemporaryDirectory() as temp:
        root = Path(temp)
        for owner in patch.TARGETS:
            a, b = read(old, owner), read(new, owner)
            assert patch.convert(owner, a) == b and patch.restore(owner, b) == a
            (root / (owner + '.smali')).write_bytes(a.encode())
        patch.patch_all(root)
        snapshot = files(root)
        patch.patch_all(root)
        assert files(root) == snapshot
        for owner in patch.TARGETS:
            path = root / (owner + '.smali')
            good = path.read_bytes()
            for bad in [read(old, owner).encode(), good + b'# drift\n']:
                path.write_bytes(bad)
                untouched = files(root)
                try:
                    patch.patch_all(root)
                except ValueError:
                    assert files(root) == untouched
                else:
                    raise AssertionError(owner + ' accepted invalid input')
            path.write_bytes(good)
    build.post_overlay(new)
    assert files(new) == after
    package.GameplayDex(dex)
    print('Three modified classes, five added, reversible and idempotent overlay, DEX PASS')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('baseline', 'smali', 'dex'):
        parser.add_argument('--' + key, type=Path, required=True)
    args = parser.parse_args()
    check(args.baseline, args.smali, args.dex)
