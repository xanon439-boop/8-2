"""极简 DEX 解析与反汇编（只用于定位与原位修补）。"""
import struct, zlib, hashlib, sys

def uleb(b, o):
    r = s = 0
    while True:
        x = b[o]; o += 1
        r |= (x & 0x7f) << s; s += 7
        if x < 0x80: return r, o

SIZE = {}
def _s(lo, hi, n):
    for i in range(lo, hi + 1): SIZE[i] = n
_s(0, 0xff, 1)
for k, v in {0x02:2,0x03:3,0x05:2,0x06:3,0x08:2,0x09:3,0x13:2,0x14:3,0x15:2,0x16:2,0x17:3,0x18:5,0x19:2,
             0x1a:2,0x1b:3,0x1c:2,0x1f:2,0x20:2,0x22:2,0x23:2,0x24:3,0x25:3,0x26:3,0x29:2,0x2a:3,0x2b:3,0x2c:3,
             0xfa:4,0xfb:4,0xfc:3,0xfd:3,0xfe:2,0xff:2}.items(): SIZE[k] = v
_s(0x2d, 0x3d, 2); _s(0x44, 0x6d, 2); _s(0x6e, 0x72, 3); _s(0x74, 0x78, 3); _s(0x90, 0xaf, 2); _s(0xd0, 0xe2, 2)

NAMES = {0x0e:'return-void',0x0f:'return',0x10:'return-wide',0x11:'return-object',0x12:'const/4',0x13:'const/16',
         0x14:'const',0x1a:'const-string',0x1b:'const-string/jumbo',0x22:'new-instance',0x23:'new-array',
         0x24:'filled-new-array',0x28:'goto',0x29:'goto/16',0x2b:'packed-switch',0x2c:'sparse-switch',
         0x4d:'aput-object',0x0c:'move-result-object',0x0a:'move-result',0x38:'if-eqz',0x39:'if-nez',
         0x32:'if-eq',0x33:'if-ne',0x34:'if-lt',0x35:'if-ge',0x36:'if-gt',0x37:'if-le',0x3a:'if-ltz',0x3b:'if-gez',
         0x3c:'if-gtz',0x3d:'if-lez',0x6e:'invoke-virtual',0x6f:'invoke-super',0x70:'invoke-direct',
         0x71:'invoke-static',0x72:'invoke-interface',0x74:'invoke-virtual/range',0x76:'invoke-direct/range',
         0x77:'invoke-static/range',0x60:'sget',0x62:'sget-object',0x63:'sget-boolean',0x67:'sput',0x69:'sput-object',
         0x52:'iget',0x54:'iget-object',0x59:'iput',0x5b:'iput-object',0x21:'array-length',0x01:'move',0x07:'move-object',
         0xd8:'add-int/lit8',0x00:'nop'}

class Dex:
    def __init__(self, path):
        self.path = path
        self.b = bytearray(open(path, 'rb').read())
        b = self.b
        h = struct.unpack_from('<8s I 20s I I I I I I I I I I I I I I I I I I I I', b, 0)
        (self.sids, self.soff) = struct.unpack_from('<II', b, 0x38)
        (self.tids, self.toff) = struct.unpack_from('<II', b, 0x40)
        (self.pids, self.poff) = struct.unpack_from('<II', b, 0x48)
        (self.fids, self.foff) = struct.unpack_from('<II', b, 0x50)
        (self.mids, self.moff) = struct.unpack_from('<II', b, 0x58)
        (self.cds, self.coff) = struct.unpack_from('<II', b, 0x60)
        self._str = {}
        self.methods = {}   # (class, name, proto) -> code_off
        self._load_classes()

    def string(self, i):
        if i in self._str: return self._str[i]
        o = struct.unpack_from('<I', self.b, self.soff + 4 * i)[0]
        n, o = uleb(self.b, o)
        e = self.b.index(0, o)
        s = mutf8(bytes(self.b[o:e]))
        self._str[i] = s
        return s

    def type(self, i):
        return self.string(struct.unpack_from('<I', self.b, self.toff + 4 * i)[0])

    def proto(self, i):
        sh, ret, par = struct.unpack_from('<III', self.b, self.poff + 12 * i)
        ps = []
        if par:
            n = struct.unpack_from('<I', self.b, par)[0]
            ps = [self.type(struct.unpack_from('<H', self.b, par + 4 + 2 * k)[0]) for k in range(n)]
        return '(' + ''.join(ps) + ')' + self.type(ret)

    def method(self, i):
        c, p, n = struct.unpack_from('<HHI', self.b, self.moff + 8 * i)
        return self.type(c), self.string(n), self.proto(p)

    def field(self, i):
        c, t, n = struct.unpack_from('<HHI', self.b, self.foff + 8 * i)
        return self.type(c), self.string(n), self.type(t)

    def find_string(self, s):
        lo, hi = 0, self.sids - 1
        # 字符串表按 UTF-16 码点排序；直接线性查找更稳妥
        for i in range(self.sids):
            if self.string(i) == s: return i
        return -1

    def _load_classes(self):
        b = self.b
        for k in range(self.cds):
            (cls, af, sup, itf, src, ann, cdata, sv) = struct.unpack_from('<8I', b, self.coff + 32 * k)
            if not cdata: continue
            name = self.type(cls)
            o = cdata
            sf, o = uleb(b, o); inf, o = uleb(b, o); dm, o = uleb(b, o); vm, o = uleb(b, o)
            for _ in range(sf + inf):
                _, o = uleb(b, o); _, o = uleb(b, o)
            for cnt in (dm, vm):
                idx = 0
                for _ in range(cnt):
                    d, o = uleb(b, o); idx += d
                    _, o = uleb(b, o)
                    code, o = uleb(b, o)
                    c, n, p = self.method(idx)
                    self.methods[(name, n, p)] = code

    def find(self, cls, name, proto=None):
        r = [(k, v) for k, v in self.methods.items() if k[0] == cls and k[1] == name and (proto is None or k[2] == proto)]
        return r

    def code(self, off):
        regs, ins, outs, tries, dbg, n = struct.unpack_from('<HHHHII', self.b, off)
        return dict(regs=regs, ins=ins, outs=outs, tries=tries, insns=off + 16, n=n)

    def insns(self, off):
        c = self.code(off)
        base = c['insns']; n = c['n']; pc = 0; out = []
        while pc < n:
            u = struct.unpack_from('<H', self.b, base + 2 * pc)[0]
            op = u & 0xff
            if op == 0 and u != 0:
                ident = u
                if ident == 0x100:
                    sz = struct.unpack_from('<H', self.b, base + 2 * pc + 2)[0]; ln = 4 + sz * 2
                elif ident == 0x200:
                    sz = struct.unpack_from('<H', self.b, base + 2 * pc + 2)[0]; ln = 2 + sz * 4
                elif ident == 0x300:
                    w = struct.unpack_from('<H', self.b, base + 2 * pc + 2)[0]
                    sz = struct.unpack_from('<I', self.b, base + 2 * pc + 4)[0]; ln = 4 + (sz * w + 1) // 2
                else:
                    ln = 1
                out.append((pc, 'payload%x' % ident, ln)); pc += ln; continue
            ln = SIZE[op]
            out.append((pc, op, ln)); pc += ln
        return base, out

    def dis(self, off):
        base, lst = self.insns(off)
        b = self.b; lines = []
        for pc, op, ln in lst:
            a = base + 2 * pc
            raw = ' '.join('%04x' % struct.unpack_from('<H', b, a + 2 * k)[0] for k in range(min(ln, 5)))
            txt = ''
            if isinstance(op, int):
                nm = NAMES.get(op, 'op%02x' % op)
                if op in (0x1a,):
                    txt = '%s v%d, %r' % (nm, b[a + 1], self.string(struct.unpack_from('<H', b, a + 2)[0]))
                elif op in (0x6e, 0x6f, 0x70, 0x71, 0x72, 0x74, 0x75, 0x76, 0x77, 0x78):
                    m = self.method(struct.unpack_from('<H', b, a + 2)[0])
                    txt = '%s %s->%s%s' % (nm, m[0].split('/')[-1], m[1], m[2])
                elif 0x52 <= op <= 0x6d:
                    f = self.field(struct.unpack_from('<H', b, a + 2)[0])
                    txt = '%s v%d %s.%s' % (nm, b[a + 1], f[0].split('/')[-1], f[1])
                elif op in (0x22, 0x23, 0x1c, 0x1f, 0x20):
                    txt = '%s %s' % (nm, self.type(struct.unpack_from('<H', b, a + 2)[0]))
                elif op == 0x12:
                    v = b[a + 1]; lit = v >> 4; lit = lit - 16 if lit > 7 else lit
                    txt = 'const/4 v%d, %d' % (v & 15, lit)
                elif op == 0x13:
                    txt = 'const/16 v%d, %d' % (b[a + 1], struct.unpack_from('<h', b, a + 2)[0])
                elif op in (0x32,0x33,0x34,0x35,0x36,0x37,0x38,0x39,0x3a,0x3b,0x3c,0x3d,0x28,0x29):
                    if op == 0x28: t = struct.unpack_from('<b', b, a + 1)[0]
                    else: t = struct.unpack_from('<h', b, a + 2)[0]
                    txt = '%s -> %d' % (nm, pc + t)
                else:
                    txt = nm
            else:
                txt = op
            lines.append('%5d  %-24s %s' % (pc, raw, txt))
        return '\n'.join(lines)

    def fix_header(self):
        b = self.b
        sha = hashlib.sha1(bytes(b[32:])).digest()
        b[12:32] = sha
        ad = zlib.adler32(bytes(b[12:])) & 0xffffffff
        struct.pack_into('<I', b, 8, ad)

    def save(self, path):
        self.fix_header()
        open(path, 'wb').write(bytes(self.b))


def mutf8(bs):
    out = []; i = 0
    while i < len(bs):
        c = bs[i]
        if c < 0x80: out.append(c); i += 1
        elif c & 0xe0 == 0xc0: out.append(((c & 0x1f) << 6) | (bs[i + 1] & 0x3f)); i += 2
        else: out.append(((c & 0x0f) << 12) | ((bs[i + 1] & 0x3f) << 6) | (bs[i + 2] & 0x3f)); i += 3
    s = []; k = 0
    while k < len(out):
        u = out[k]
        if 0xd800 <= u < 0xdc00 and k + 1 < len(out):
            s.append(chr(0x10000 + ((u - 0xd800) << 10) + (out[k + 1] - 0xdc00))); k += 2
        else:
            s.append(chr(u)); k += 1
    return ''.join(s)

def check_header(path):
    b = open(path, 'rb').read()
    ok_sha = hashlib.sha1(b[32:]).digest() == b[12:32]
    ok_ad = (zlib.adler32(b[12:]) & 0xffffffff) == struct.unpack_from('<I', b, 8)[0]
    ok_sz = struct.unpack_from('<I', b, 32)[0] == len(b)
    return ok_sha, ok_ad, ok_sz
