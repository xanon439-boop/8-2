"""Compare DEX-derived schedules and two isolated JVM methods, not device timings."""
import argparse
import os
from collections import defaultdict
from pathlib import Path
import re
import subprocess
import tempfile
import shutil
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import v399s24_cities as cycles

PKG = 'age/of/civilizations2/jakowski/lukasz'
OLD = 'invoke-virtual {v1}, Game_NextTurnUpdate;->updateCities()V'
NEW = 'invoke-static {v1}, Cities399s24;->update(Game_NextTurnUpdate;)V'


def read(root, owner):
    raw = (root / PKG / (owner + '.smali')).read_text(encoding='utf8')
    return '\n'.join(line.strip() for line in raw.replace('L' + PKG + '/', '').splitlines()
                     if line.strip() and not line.strip().startswith('.line '))


def method(code, name):
    matches = re.findall(r'(?ms)^\.method [^\n]* ' + re.escape(name) + r'\(\)[VZ]\n(.*?)^\.end method', code)
    assert len(matches) == 1, name
    return matches[0]


def audit(root, city):
    turn = read(root, 'Turn_NewTurn')
    action = method(turn, 'doAction')
    occupied = 'checkOccupiedProvincesIfAreAtWar'
    calls = ['Turn_NewTurn;->' + occupied + '()V', 'Game_Action;->updateRelations()V',
             'SaveManager;->trySaveGame()V', city]
    assert all(action.count(call) == 1 for call in calls)
    positions = list(map(action.index, calls))
    assert positions == sorted(positions)
    assert '''sget v0, Game_Calendar;->TURN_ID:I
rem-int/lit8 v0, v0, 0xa
if-nez v0, :cond_1c8''' in method(turn, occupied)
    assert 'const/4 v8, 0x4\nif-ge v1, v2, :cond_883' in action
    assert not re.search(r'^\S+ v8\b', action[action.index('\n:cond_883'):positions[1]], re.M)
    assert '''sget v1, Game_Calendar;->TURN_ID:I
rem-int/2addr v1, v8
if-nez v1, :cond_e06
sget-object v1, CFG;->gameAction:Game_Action;
invoke-virtual {v1}, Game_Action;->updateRelations()V
:cond_e06''' in action
    assert '''sget v1, Game_Calendar;->TURN_ID:I
invoke-static {}, CFG;->isDesktop()Z
move-result v2
if-eqz v2, :cond_ff0
const/4 v2, 0x6
goto :goto_ff2
:cond_ff0
const/16 v2, 0xc
:goto_ff2
rem-int/2addr v1, v2
if-nez v1, :cond_1032
sget-object v1, CFG;->game_NextTurnUpdate:Game_NextTurnUpdate;
''' + city in action

    settings = method(read(root, 'SettingsManager'), '<init>')
    assert 'const/16 v4, 0x32\niput v4, p0, SettingsManager;->TURNS_BETWEEN_AUTOSAVE:I' in settings
    save = read(root, 'SaveManager')
    assert '''sget v0, SaveManager;->iTurnsSinceLastSave:I
const/4 v1, 0x1
add-int/2addr v0, v1
sput v0, SaveManager;->iTurnsSinceLastSave:I
invoke-static {}, SaveManager;->gameWillBeSavedInThisTurn()Z
move-result v0
if-eqz v0, :cond_12
sput-boolean v1, SaveManager;->forceShowNextPlayerTurnView:Z
invoke-static {}, SaveManager;->saveGame()V''' in method(save, 'trySaveGame')
    assert '''iget v0, v0, SettingsManager;->TURNS_BETWEEN_AUTOSAVE:I
if-lez v0, :cond_a
sget v1, SaveManager;->iTurnsSinceLastSave:I
if-le v0, v1, :cond_e
:cond_a
sget-boolean v0, SaveManager;->saveRequest:Z
if-eqz v0, :cond_10
:cond_e
const/4 v0, 0x1
goto :goto_11
:cond_10
const/4 v0, 0x0
:goto_11
return v0''' in method(save, 'gameWillBeSavedInThisTurn')
    store = method(read(root, 'SaveStore399s'), 'save')
    assert 'SaveStore399s;->save()V' in method(save, 'saveGame')
    assert 'SaveManager;->saveBody399s()V' in store
    for name, reg in [('newGame', 'v0'), ('saveBody399s', 'v2')]:
        assert f'const/4 {reg}, 0x0\nsput {reg}, SaveManager;->iTurnsSinceLastSave:I' in method(save, name)
    if city == NEW:
        assert cycles.occupation(True).replace('L' + PKG + '/', '').replace('\n\n    ', '\n') in method(turn, occupied)
    relation = method(read(root, 'Game_Action'), 'updateRelations')
    assert relation.count('Game;->getCivRelation_OfCivB(II)F') == (2 if city == NEW else 8)
    assert relation.count('Game;->getCivsAtWar(II)Z') == 2
    assert relation.count('Game;->setCivRelation_OfCivB(IIF)V') == 4
    return (action.replace(city, OLD), settings, store,
            save.replace('SaveBuffer399s24;->serialize(', 'CFG;->serialize('),
            read(root, 'Civilization'), read(root, 'Province'))


def model():
    print('Mobile schedule model, TURN_ID 1..300, counter starts at zero, '
          'successful automatic saves only. O=occupation R=relations S=save C=cities')
    groups = defaultdict(list)
    since = 0
    for turn in range(1, 301):
        since += 1
        events = [('O', turn % 10 == 0), ('R', turn % 4 == 0),
                  ('S', since >= 50), ('C', turn % 12 == 0)]
        if since >= 50:
            since = 0
        groups[''.join(k for k, due in events if due)].append(turn)
    assert {key: len(ts) for key, ts in groups.items()} == {
        '': 210, 'R': 40, 'O': 12, 'RC': 20, 'OR': 8, 'OS': 3, 'ORC': 4, 'ORS': 2, 'ORSC': 1}
    for key, ts in groups.items():
        print(key or 'none', len(ts), ts if len(key) >= 2 else '')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ('baseline', 'smali', 'baseline-jar', 'jar', 'gdx'):
        parser.add_argument('--' + arg, type=Path, required=True)
    args = parser.parse_args()
    if not __debug__:
        raise RuntimeError('Assertions required')
    assert audit(args.baseline, OLD) == audit(args.smali, NEW), 'unexpected schedule changes'
    model()
    asm = args.gdx.with_name('asm.jar')
    source = Path(__file__).parent / 'v399s24/CyclesProbe.java'
    with tempfile.TemporaryDirectory() as tmp:
        tree = Path(tmp) / 'tree'
        tree.mkdir()
        for owner, *_ in cycles.TARGETS:
            shutil.copy(args.baseline / PKG / (owner + '.smali'), tree)
        cycles.patch_all(tree)
        cycles.patch_all(tree)
        for file in tree.glob('*.smali'):
            assert file.read_bytes() == (args.smali / PKG / file.name).read_bytes(), file
        subprocess.run(['javac', '-proc:none', '-cp', asm, '-d', tmp, source], check=True)
        outputs = []
        for version, jar in enumerate((args.baseline_jar, args.jar)):
            cp = os.pathsep.join(map(str, [tmp, asm, args.gdx, jar]))
            output = subprocess.check_output(['java', '-Xverify:all', '-cp', cp,
                                              PKG.replace('/', '.') + '.CyclesProbe', jar, str(version)], text=True)
            print(jar, *output.splitlines()[:2], output.splitlines()[-1])
            outputs.append(output.splitlines()[1:])
        assert outputs[0] == outputs[1]


if __name__ == '__main__':
    main()
