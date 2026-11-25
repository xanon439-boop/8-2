"""v317 原位补丁：部门栏只留 政治、科研、生产、框选师；统计页去掉“工业与军备概览”。"""
import sys, struct; sys.path.insert(0, 'tools'); import dex
src, dst = sys.argv[1], sys.argv[2]
d = dex.Dex(src)
L = 'Lage/of/civilizations2/jakowski/lukasz/'
log = []

def one(cls, name, proto=None):
    r = d.find(L + cls + ';', name, proto)
    assert len(r) == 1, (cls, name, r)
    return d.code(r[0][1])['insns']

def put(base, pc, old, new, what):
    a = base + 2 * pc
    cur = list(struct.unpack_from('<%dH' % len(old), d.b, a))
    assert cur == old, (what, ['%04x' % x for x in cur])
    struct.pack_into('<%dH' % len(new), d.b, a, *new)
    log.append(what)

S = lambda s: d.find_string(s)
sp, sk = S('生产'), S('框选师')
assert sp >= 0 and sk >= 0 and sp < 65536 and sk < 65536

# 1. 部门栏标签：{政治, 科研, 生产, 框选师}
b = one('Dept314', 'labels')
put(b, 8, [0x021a, S('外交')], [0x021a, sp], '第 3 个按钮改为“生产”')
put(b, 10, [0x031a, S('建设')], [0x031a, sk], '第 4 个按钮改为“框选师”')
put(b, 16, [0x0825], [0x0425], '按钮数 8 → 4')

# 2. 显示序号 → 原编号：0 政治(10) 1 科研(11) 2 生产(1) 3 框选(0)，其余 -1
b = one('Dept314', 'code')
put(b, 26, [0x0100, 8, 0, 0], [0x0100, 8, 0, 0], '分支表头')
old = [23, 20, 17, 14, 12, 9, 7, 5]; new = [23, 20, 12, 5, 3, 3, 3, 3]
put(b, 30, sum([[t & 0xffff, t >> 16] for t in old], []), sum([[t & 0xffff, t >> 16] for t in new], []), '序号映射')

# 3. 高亮位置：框选 7 → 3；舰队按钮已不在部门栏，不再高亮
b = one('MapRail', 'draw')
put(b, 27, [0x7012], [0x3012], '框选高亮位置 3')
put(b, 39, [0x6012], [0xf012], '舰队不再高亮')
b = one('MapRail', 'paint')
put(b, 32, [0x7112], [0x3112], '“退出框选”标签位置 3')

# 4. 统计页左侧：保留 Panel307.sync（内阁、决议卡片），之后直接返回，不再画工业概览
b = one('Panel304', 'draw')
put(b, 16, [0x0177, 0x70bc, 0x0010], [0x0177, 0x70bc, 0x0010], '保留卡片同步')
put(b, 19, [0x0262, 0x4ddb], [0x0029, 391 - 19], '跳过工业与军备概览')
put(b, 391, [0x000e], [0x000e], '返回点')

d.save(dst)
print('\n'.join(log)); print('补丁项：%d' % len(log))
