"""通用 Java 序列化流读取器（只读）：把对象图转成 Python 结构。"""
import struct


class Obj:
    __slots__ = ('cls', 'fields', 'extra')

    def __init__(self, cls):
        self.cls = cls
        self.fields = {}
        self.extra = []

    def __repr__(self):
        return '<%s %s>' % (self.cls.split('.')[-1], list(self.fields)[:6])


class ClassDesc:
    def __init__(self, name, suid, flags, fields, sup):
        self.name, self.suid, self.flags, self.fields, self.sup = name, suid, flags, fields, sup


class Reader:
    def __init__(self, data):
        self.b = data
        self.o = 0
        self.handles = []
        assert self.u2() == 0xaced and self.u2() == 5

    def u1(self):
        v = self.b[self.o]; self.o += 1; return v

    def u2(self):
        v = struct.unpack_from('>H', self.b, self.o)[0]; self.o += 2; return v

    def i4(self):
        v = struct.unpack_from('>i', self.b, self.o)[0]; self.o += 4; return v

    def utf(self):
        n = self.u2(); s = self.b[self.o:self.o + n]; self.o += n
        return s.decode('utf-8', 'replace')

    def newh(self, v):
        self.handles.append(v); return len(self.handles) - 1

    def prim(self, t):
        f = {'B': ('>b', 1), 'C': ('>H', 2), 'D': ('>d', 8), 'F': ('>f', 4), 'I': ('>i', 4),
             'J': ('>q', 8), 'S': ('>h', 2), 'Z': ('>?', 1)}[t]
        v = struct.unpack_from(f[0], self.b, self.o)[0]; self.o += f[1]
        return chr(v) if t == 'C' else v

    def classdesc(self):
        tc = self.u1()
        if tc == 0x70: return None
        if tc == 0x71: return self.handles[self.i4() - 0x7e0000]
        if tc == 0x72:
            name = self.utf(); suid = struct.unpack_from('>q', self.b, self.o)[0]; self.o += 8
            cd = ClassDesc(name, suid, 0, [], None)
            self.newh(cd)
            cd.flags = self.u1()
            n = self.u2()
            for _ in range(n):
                t = chr(self.u1()); fn = self.utf()
                if t in 'L[':
                    self.content()  # 类型名字符串
                cd.fields.append((t, fn))
            self.annotation()
            cd.sup = self.classdesc()
            return cd
        raise ValueError('classdesc tc %x at %d' % (tc, self.o))

    def annotation(self):
        out = []
        while True:
            if self.b[self.o] == 0x78:
                self.o += 1; return out
            out.append(self.content())

    def content(self):
        tc = self.u1()
        if tc == 0x70: return None
        if tc == 0x71: return self.handles[self.i4() - 0x7e0000]
        if tc == 0x74:
            s = self.utf(); self.newh(s); return s
        if tc == 0x7c:
            n = struct.unpack_from('>q', self.b, self.o)[0]; self.o += 8
            s = self.b[self.o:self.o + n].decode('utf-8', 'replace'); self.o += n; self.newh(s); return s
        if tc == 0x77:
            n = self.u1(); d = self.b[self.o:self.o + n]; self.o += n; return ('block', d)
        if tc == 0x7a:
            n = self.i4(); d = self.b[self.o:self.o + n]; self.o += n; return ('block', d)
        if tc == 0x75:
            self.o -= 1; self.o += 1
            cd = self.classdesc(); h = self.newh(None)
            n = self.i4(); et = cd.name[1]
            if et in 'L[':
                arr = [self.content() for _ in range(n)]
            else:
                arr = [self.prim(et) for _ in range(n)]
            self.handles[h] = arr
            return arr
        if tc == 0x7e:
            cd = self.classdesc(); h = self.newh(None); c = self.content()
            v = ('enum', cd.name, c); self.handles[h] = v; return v
        if tc == 0x76:
            cd = self.classdesc(); self.newh(cd); return cd
        if tc == 0x72:
            self.o -= 1; return self.classdesc()
        if tc == 0x73:
            cd = self.classdesc()
            o = Obj(cd.name); self.newh(o)
            chain = []
            c = cd
            while c: chain.append(c); c = c.sup
            for c in reversed(chain):
                if c.flags & 0x04:  # externalizable
                    o.extra += self.annotation(); continue
                for t, fn in c.fields:
                    o.fields[fn] = self.content() if t in 'L[' else self.prim(t)
                if c.flags & 0x01:  # write method
                    o.extra.append((c.name, self.annotation()))
            return self.wrap(o)
        raise ValueError('content tc %x at %d' % (tc, self.o))

    def wrap(self, o):
        n = o.cls
        try:
            if n in ('java.util.ArrayList', 'java.util.LinkedList', 'java.util.Vector', 'java.util.concurrent.CopyOnWriteArrayList'):
                items = [x for x in o.extra[0][1] if not (isinstance(x, tuple) and x and x[0] == 'block')] if o.extra else []
                o.fields['_list'] = items
            elif n in ('java.util.HashMap', 'java.util.LinkedHashMap', 'java.util.TreeMap', 'java.util.Hashtable'):
                for cname, ann in o.extra:
                    if cname.endswith('HashMap') or cname.endswith('TreeMap') or cname.endswith('Hashtable'):
                        items = [x for x in ann if not (isinstance(x, tuple) and x and x[0] == 'block')]
                        o.fields['_map'] = list(zip(items[0::2], items[1::2]))
            elif n in ('java.util.HashSet', 'java.util.LinkedHashSet'):
                items = [x for x in o.extra[0][1] if not (isinstance(x, tuple) and x and x[0] == 'block')]
                o.fields['_list'] = items
        except Exception:
            pass
        return o

    def read(self):
        return self.content()


def val(x):
    """把 Integer/Long/Float 等包装对象还原为数值。"""
    if isinstance(x, Obj) and x.cls.startswith('java.lang.') and 'value' in x.fields:
        return x.fields['value']
    return x


def load(path):
    with open(path, 'rb') as f:
        return Reader(f.read()).read()
