"""Run screened retreat and overrun fixtures against whole s31/s32 DEX exports."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s31_ai import fixture, no_river, map_sources, HERE, JAVA, JAVAC, PACKAGE


def run(version, jar, gdx):
    with TemporaryDirectory(prefix="pursuit-") as folder:
        root = Path(folder)
        files = map_sources(root)
        no_river(files[0])
        fixture(root, files[0], [('class Save_Civ_GameData {',
                                 'class Save_Civ_GameData { List lBonuses = new ArrayList();')])
        extra = []
        if version == 32:
            fixture(root, files[0], [
                ('class Province {', 'class Province { int getTerrainTypeID() { return 0; }'),
                ('class CFG {', '''class TerrainTypesManager {
    float modifier;
    String getName(int id) { return "Plains"; }
    int getTerrainTypesSize() { return 1; }
    float getMovementCost(int id) { return modifier; }
}
class CFG {''')])
            extra.append(HERE / 'v399s32/TimingProbe.java')
        files[-1] = fixture(root, files[-1], [('private static ' + k, 'static ' + k) for k in (
            'boolean candidate;', 'void path(', 'void reset(', 'Division unit(',
            'final Map<Integer, Integer> hits', 'final Map<Integer, Daily398t.Battle> battles')])
        cp = os.pathsep.join((str(jar), str(gdx)))
        subprocess.run([JAVAC, '--release', '8', '-encoding', 'UTF-8', '-cp', cp, '-d', root, *files, *extra,
                        HERE / 'v399s32/PursuitProbe.java'], check=True)
        result = subprocess.run([JAVA, '-ea', '-Xverify:all', '-cp', folder + os.pathsep + cp,
                                 PACKAGE + 'PursuitProbe', str(version)],
                                timeout=100, stdout=subprocess.PIPE, encoding='utf-8')
        if result.returncode:
            print('\n'.join(result.stdout.splitlines()[-3:]))
            result.check_returncode()
        if extra:
            subprocess.run([JAVA, '-ea', '-Xverify:all', '-cp', folder + os.pathsep + cp,
                            PACKAGE + 'TimingProbe'], timeout=80, check=True)
        return result.stdout.splitlines()


def compare(old, new, gdx, output):
    a = run(31, old, gdx)
    b = run(32, new, gdx)
    assert len(a) == len(b) == 65 and a[0] == b[0]
    output.write_bytes(('\n'.join(a + b[1:]) + '\n').encode())
    print('Two releases, 128 turns, split, cover, pursuit, interception and alternate exits PASS')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ('baseline-jar', 'jar', 'gdx', 'output'):
        parser.add_argument('--' + option, required=True, type=Path)
    args = parser.parse_args()
    compare(args.baseline_jar, args.jar, args.gdx, args.output)
