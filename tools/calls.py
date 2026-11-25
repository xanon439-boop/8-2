import sys, struct, collections; sys.path.insert(0, 'tools'); import dex
d = dex.Dex('orig/classes.dex'); L='Lage/of/civilizations2/jakowski/lukasz/'
for spec in sys.argv[1:]:
    c, n = spec.split('.')
    for (cls, nm, p), off in d.methods.items():
        if cls != L + c + ';' or nm != n or not off: continue
        base, lst = d.insns(off); seen = collections.OrderedDict()
        for pc, op, ln in lst:
            if isinstance(op, int) and (0x6e <= op <= 0x72 or 0x74 <= op <= 0x78):
                m = d.method(struct.unpack_from('<H', d.b, base + 2*pc + 2)[0])
                k = m[0].split('/')[-1].rstrip(';') + '.' + m[1]
                if not k.startswith(('ArrayList','List','Integer','Math','StringBuilder','Iterator','HashMap','Map','Set','HashSet','Collections','Object')): seen[k]=1
            elif isinstance(op,int) and op==0x1a:
                seen['"%s"' % d.string(struct.unpack_from('<H', d.b, base+2*pc+2)[0])]=1
            elif isinstance(op,int) and op in (0x14,0x13):
                pass
        print('==', spec, p); print('  ' + ' | '.join(seen))
