"""Replay AI selection and width ceilings with the same 45-point capacity test."""
import argparse
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import test_v399s28_ai as ai
from test_v399s31_ai import fixture


def compare(args):
    original = ai.sources

    def sources(root, version):
        files = original(root, version)
        # Preserve the old test's artificial 45-point ceiling. Its multiplier
        # used the old 210-point plains baseline as a hard-coded denominator.
        fixture(root, files[2], [('45f / (70 * 3)', '45f / CombatWidth.terrain(20)')])
        return files

    test = ai.FrontAI()
    with TemporaryDirectory() as tmp, patch.object(ai, 'ARGS', args), patch.object(ai, 'sources', sources):
        a, before = test.run_export(Path(tmp) / 's32', 28, args.baseline_jar)
        b, after = test.run_export(Path(tmp) / 's33', 28, args.jar)
    assert len(a) == len(b) == 140 and len(before) == len(after) == 11
    for x, y in zip(a, b):
        if x.startswith('low joint '):
            assert x.split(' target=')[1] == y.split(' target=')[1]
        else:
            assert x == y, (x, y)
    for x, y in zip(before, after):
        left, w = x.split(' widths=')
        right, v = y.split(' widths=')
        assert left == right
        w, s = w.split(' supply=')
        v, t = v.split(' supply=')
        assert s == t
        for old, new in zip(w.split('/'), v.split('/'), strict=True):
            # On the large map two allied 10-width columns share one
            # approach. Together they clear 10% of 105, but not 10% of 210.
            # Their approach now adds half a frontage, including rounding.
            extra = 105 if x.startswith('RESULT large ') else 0
            for prior, current in zip(old.strip(',').split(','), new.strip(',').split(','), strict=True):
                assert (int(prior) + extra + 1) // 2 == int(current), (prior, current)
    print('AI selection, supply, target assignments and capacity PASS')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('baseline-jar', 'jar', 'gdx'):
        parser.add_argument('--' + key, required=True, type=Path)
    compare(parser.parse_args())
