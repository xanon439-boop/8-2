"""保留科研存档显式零值，阻止国策树同名覆盖。"""
import re

from patch388 import P, method, once
from v399s6c_army import edit


def research_state(source):
    # defaultReadObject 无法区分缺失的原始类型和显式 0。按原签名读取所有持久字段。
    fields = re.findall(r'^\.field (\w+):([^\s]+)$', source, re.M)
    if len(fields) != 25 or ('speed', 'D') not in fields:
        raise ValueError('科研状态的序列化字段已改变')
    reader = 'Ljava/io/ObjectInputStream$GetField;'
    code = [f'    invoke-virtual {{p1}}, Ljava/io/ObjectInputStream;->readFields(){reader}',
            '    move-result-object v0']
    for name, kind in fields:
        code.append(f'    const-string v1, "{name}"')
        if kind.startswith(('L', '[')):
            code.extend(['    const/4 v2, 0x0',
                         f'    invoke-virtual {{v0, v1, v2}}, {reader}->get(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Object;',
                         '    move-result-object v2', f'    check-cast v2, {kind}'])
            mode = '-object'
        elif kind == 'D':
            code.extend(['    const-wide/high16 v2, 0x4059000000000000L' if name == 'speed' else '    const-wide/16 v2, 0x0',
                         f'    invoke-virtual {{v0, v1, v2, v3}}, {reader}->get(Ljava/lang/String;D)D',
                         '    move-result-wide v2'])
            mode = '-wide'
        else:
            mode = {'Z': '-boolean', 'I': ''}[kind]
            code.extend(['    const/4 v2, 0x0',
                         f'    invoke-virtual {{v0, v1, v2}}, {reader}->get(Ljava/lang/String;{kind}){kind}',
                         '    move-result v2'])
        code.append(f'    iput{mode} v2, p0, {P}Research$State;->{name}:{kind}')

    def read(body):
        body = once(body, '    invoke-virtual {p1}, Ljava/io/ObjectInputStream;->defaultReadObject()V', '\n'.join(code))
        return body[:body.index('    iget-wide v0, p0, ')] + body[body.index('    :cond_16'):]
    return method(source, 'readObject(Ljava/io/ObjectInputStream;)V', read)


def unique_tree(body):
    key = '    invoke-interface {v2, v3, v4}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;'
    return once(body, key, '''    invoke-interface {v2, v3}, Ljava/util/Map;->containsKey(Ljava/lang/Object;)Z
    move-result v5
    if-eqz v5, :unique_tree9d
    const-string v5, "重复的国策树标识 "
    invoke-virtual {v5, v3}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v5
    new-instance v6, Ljava/lang/IllegalArgumentException;
    invoke-direct {v6, v5}, Ljava/lang/IllegalArgumentException;-><init>(Ljava/lang/String;)V
    throw v6

    :unique_tree9d
''' + key)


def apply(pkg):
    edit(pkg, 'Research$State', research_state)
    edit(pkg, 'FocusTrees', lambda s: method(s, 'build399s(Ljava/util/Map;Ljava/util/Map;)V', unique_tree))
