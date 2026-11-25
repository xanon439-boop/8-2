import sys, struct; sys.path.insert(0, 'tools'); import dex
d = dex.Dex('orig/classes.dex')
targets = sys.argv[1:]
mids = {}
for i in range(d.mids):
    c, n, p = d.method(i)
    key = c.split('/')[-1].rstrip(';') + '.' + n
    if key in targets: mids[i] = key + p
for (cls, n, p), off in d.methods.items():
    if not off: continue
    base, lst = d.insns(off)
    for pc, op, ln in lst:
        if isinstance(op, int) and (0x6e <= op <= 0x72 or 0x74 <= op <= 0x78):
            m = struct.unpack_from('<H', d.b, base + 2 * pc + 2)[0]
            if m in mids: print(mids[m], '<-', cls.split('/')[-1], n)
