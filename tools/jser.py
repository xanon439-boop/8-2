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
        if self.u2() != 0xaced or self.u2() != 5:
            raise ValueError('不是 Java 5 序列化流')

    def u1(self):
        v = self.b[self.o]; self.o += 1; return v

    def u2(self):
        v = struct.unpack_from('>H', self.b, self.o)[0]; self.o += 2; return v

    def i4(self):
        v = struct.unpack_from('>i', self.b, self.o)[0]; self.o += 4; return v

    def take(self, size):
        end = self.o + size
        if size < 0 or end > len(self.b):
            raise ValueError('无效的数据长度 %d，偏移 %d' % (size, self.o))
        start = self.o
        self.o = end
        return self.b[start:end]

    def utf(self, size=None):
        raw = self.take(self.u2() if size is None else size)
        # ObjectOutputStream 的 modified UTF-8 使用 C0 80 表示 NUL，非 BMP 字符编码为一对代理项。
        if b'\0' in raw or any(c >= 0xf0 for c in raw):
            raise ValueError('Java modified UTF-8 字节无效')
        text = raw.replace(b'\xc0\x80', b'\0').decode('utf-8', 'surrogatepass')
        return text.encode('utf-16-le', 'surrogatepass').decode('utf-16-le', 'surrogatepass')

    def reference(self):
        index = self.i4() - 0x7e0000
        if not 0 <= index < len(self.handles):
            raise ValueError('无效的对象引用 %d，偏移 %d' % (index, self.o - 4))
        return self.handles[index]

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
        if tc == 0x71: return self.reference()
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
        if tc == 0x71: return self.reference()
        if tc == 0x74:
            s = self.utf(); self.newh(s); return s
        if tc == 0x7c:
            n = struct.unpack_from('>q', self.b, self.o)[0]; self.o += 8
            s = self.utf(n); self.newh(s); return s
        if tc == 0x77:
            return ('block', self.take(self.u1()))
        if tc == 0x7a:
            return ('block', self.take(self.i4()))
        if tc == 0x75:
            cd = self.classdesc()
            n = self.i4(); et = cd.name[1]
            if n < 0:
                raise ValueError('数组长度不能为负数')
            arr = []
            self.newh(arr)
            if et in 'L[':
                arr.extend(self.content() for _ in range(n))
            else:
                arr.extend(self.prim(et) for _ in range(n))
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
        if n == 'java.util.Vector':
            size = o.fields['elementCount']
            data = o.fields['elementData']
            if not 0 <= size <= len(data):
                raise ValueError('Vector 的元素数量无效')
            o.fields['_list'] = data[:size]
            return o
        list_types = ('java.util.ArrayList', 'java.util.LinkedList', 'java.util.concurrent.CopyOnWriteArrayList',
                      'java.util.HashSet', 'java.util.LinkedHashSet')
        map_types = ('java.util.HashMap', 'java.util.LinkedHashMap', 'java.util.TreeMap', 'java.util.Hashtable')
        if n in list_types + map_types:
            # LinkedHashMap 和 LinkedHashSet 的内容由父类 writeObject 写入。
            origin = {'java.util.LinkedHashMap': 'java.util.HashMap',
                      'java.util.LinkedHashSet': 'java.util.HashSet'}.get(n, n)
            ann = dict(o.extra)[origin]
            items = [x for x in ann if not (isinstance(x, tuple) and x and x[0] == 'block')]
            if n in map_types:
                if len(items) % 2:
                    raise ValueError('%s 缺少键对应的值' % n)
                o.fields['_map'] = list(zip(items[0::2], items[1::2]))
            else:
                if 'size' in o.fields and len(items) != o.fields['size']:
                    raise ValueError('%s 的长度与元素数量不一致' % n)
                o.fields['_list'] = items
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
