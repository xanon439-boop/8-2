"""跟踪集团军成员绑定变更，兼容旧存档与原版 HashMap 序列化。"""
from pathlib import Path
import sys

P = 'Lage/of/civilizations2/jakowski/lukasz/CommandStrength376a$Members;'
f = Path(sys.argv[1]) / (P[1:-1] + '.smali')
s = f.read_text(encoding='utf-8')


def replace(old, new):
    global s
    if s.count(old) != 1:
        raise ValueError('军团成员缓存补丁定位失败 ' + old)
    s = s.replace(old, new)


replace('# instance fields\n', '# instance fields\n.field volatile transient revision378a:I\n\n')
bump = f'    iget v0, p0, {P}->revision378a:I\n    add-int/lit8 v0, v0, 0x1\n    iput v0, p0, {P}->revision378a:I\n\n'
needle = '    :cond_5\n    move-object v0, p1\n'
replace(needle, '    :cond_5\n' + bump + '    move-object v0, p1\n')
needle = f'    iget-object v0, p0, {P}->counts:Ljava/util/HashMap;\n\n    invoke-virtual {{v0}}, Ljava/util/HashMap;->clear()V'
replace(needle, bump + needle)
temp = f.with_suffix('.part')
temp.write_text(s, encoding='utf-8')
temp.replace(f)
