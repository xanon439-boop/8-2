#!/usr/bin/env python3
"""从 smali 目录生成仅含签名的 class 文件（编译用桩 API）。
不写 ConstantValue、去掉字段 final，避免 javac 把非 final 字段内联成常量。"""
import os, re, struct, sys, zipfile

FLAGS = {
    'public': 0x0001, 'private': 0x0002, 'protected': 0x0004, 'static': 0x0008,
    'final': 0x0010, 'synchronized': 0x0020, 'volatile': 0x0040, 'bridge': 0x0040,
    'transient': 0x0080, 'varargs': 0x0080, 'native': 0x0100, 'interface': 0x0200,
    'abstract': 0x0400, 'strictfp': 0x0800, 'synthetic': 0x1000, 'annotation': 0x2000,
    'enum': 0x4000,
}
CLASS_OK = 0x0001 | 0x0010 | 0x0200 | 0x0400 | 0x1000 | 0x2000 | 0x4000
FIELD_OK = 0x0001 | 0x0002 | 0x0004 | 0x0008 | 0x0040 | 0x0080 | 0x1000 | 0x4000
METHOD_OK = 0x0001 | 0x0002 | 0x0004 | 0x0008 | 0x0010 | 0x0020 | 0x0040 | 0x0080 | 0x0100 | 0x0400 | 0x0800 | 0x1000


def flags(words, ok):
    v = 0
    for w in words:
        v |= FLAGS.get(w, 0)
    return v & ok


class CP:
    def __init__(self):
        self.items, self.idx = [], {}

    def _add(self, key, data):
        if key in self.idx:
            return self.idx[key]
        self.items.append(data)
        self.idx[key] = len(self.items)
        return self.idx[key]

    def utf8(self, s):
        b = s.encode('utf-8')  # 名称均为 BMP 字符，标准 UTF-8 足够
        return self._add(('u', s), b'\x01' + struct.pack('>H', len(b)) + b)

    def cls(self, name):
        u = self.utf8(name)
        return self._add(('c', name), b'\x07' + struct.pack('>H', u))

    def data(self):
        return struct.pack('>H', len(self.items) + 1) + b''.join(self.items)


def parse(path, declared_exceptions=False):
    cls = None
    sup = 'java/lang/Object'
    ifs, fields, methods = [], [], []
    exceptions = None
    reading_exceptions = False
    with open(path, encoding='utf-8') as f:
        for line in f:
            if line.startswith('.class '):
                parts = line.split()
                cls = parts[-1][1:-1]
                cflags = flags(parts[1:-1], CLASS_OK)
            elif line.startswith('.super '):
                sup = line.split()[1][1:-1]
            elif line.startswith('.implements '):
                ifs.append(line.split()[1][1:-1])
            elif line.startswith('.field '):
                body = line[7:].split(' = ')[0].split()
                name, desc = body[-1].split(':', 1)
                fields.append((flags(body[:-1], FIELD_OK), name, desc))
            elif line.startswith('.method '):
                body = line[8:].split()
                sig = body[-1]
                name = sig[:sig.index('(')]
                desc = sig[sig.index('('):]
                exceptions = []
                methods.append((flags(body[:-1], METHOD_OK), name, desc, exceptions))
            elif declared_exceptions and exceptions is not None:
                directive = line.strip()
                if directive == '.annotation system Ldalvik/annotation/Throws;':
                    reading_exceptions = True
                elif directive == '.end annotation':
                    reading_exceptions = False
                elif directive == '.end method':
                    exceptions = None
                elif reading_exceptions:
                    exceptions.extend(re.findall(r'L([^;\s]+);', directive))
    return cls, cflags, sup, ifs, fields, methods


def build(cls, cflags, sup, ifs, fields, methods):
    cp = CP()
    this_i = cp.cls(cls)
    sup_i = cp.cls(sup) if cls != 'java/lang/Object' else 0
    if_i = [cp.cls(i) for i in ifs]
    fb = []
    for fl, n, d in fields:
        fb.append(struct.pack('>HHHH', fl, cp.utf8(n), cp.utf8(d), 0))
    mb = []
    for fl, n, d, exceptions in methods:
        data = struct.pack('>HHHH', fl, cp.utf8(n), cp.utf8(d), bool(exceptions))
        if exceptions:
            indexes = [cp.cls(exception) for exception in exceptions]
            data += struct.pack('>HIH', cp.utf8('Exceptions'), 2 + len(indexes) * 2, len(indexes))
            data += struct.pack('>' + 'H' * len(indexes), *indexes)
        mb.append(data)
    if not (cflags & 0x0200):
        cflags |= 0x0020  # ACC_SUPER
    out = b'\xca\xfe\xba\xbe' + struct.pack('>HH', 0, 52) + cp.data()
    out += struct.pack('>HHH', cflags, this_i, sup_i)
    out += struct.pack('>H', len(if_i)) + b''.join(struct.pack('>H', i) for i in if_i)
    out += struct.pack('>H', len(fb)) + b''.join(fb)
    out += struct.pack('>H', len(mb)) + b''.join(mb)
    out += struct.pack('>H', 0)
    return out


def main(src, dst, declared_exceptions=False):
    n = 0
    with zipfile.ZipFile(dst, 'w', zipfile.ZIP_DEFLATED) as z:
        for root, _, files in os.walk(src):
            for fn in files:
                if not fn.endswith('.smali'):
                    continue
                info = parse(os.path.join(root, fn), declared_exceptions)
                if info[0] is None or info[0].startswith('java/'):
                    continue
                z.writestr(info[0] + '.class', build(*info))
                n += 1
    print('stub classes:', n)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], '--declared-exceptions' in sys.argv[3:])
