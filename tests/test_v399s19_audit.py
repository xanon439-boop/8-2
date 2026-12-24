"""Run with python -B tests/test_v399s19_audit.py from any working directory."""
from pathlib import Path
from struct import pack
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from scripts import audit_v399s19 as audit

BASE = ROOT / 'release/v399s18/classes.dex'


def fixture(items):
    """Small in-memory code_items for testing diagnostics independently of DEX I/O."""
    index = audit.Index.__new__(audit.Index)
    index.b = bytearray(112)
    index.classes = {'LA;': (0, audit.OBJECT, ())}
    index.errors = []
    index.tids = 0
    index.offsets, index.methods, index.fields = {}, {}, {}
    index.m, index.f = [], []
    for i, (ops, debug, catches) in enumerate(items):
        while len(index.b) % 4:
            index.b.append(0)
        index.offsets[i] = len(index.b)
        index.b.extend(pack('<HHHHII', 3, 0, 3, int(bool(catches)), debug, len(ops)))
        index.b.extend(pack(f'<{len(ops)}H', *ops))
        if catches:
            index.b.extend(bytes(2 * (len(ops) % 2)))
            index.b.extend(pack('<IHH', 0, 1, 1) + catches)
        index.m.append(('LA;', 'm' + str(i), '()V'))
        index.methods[index.m[-1]] = audit.STATIC
    index.cds, index.mids, index.fids = 1, len(index.m), 0
    return index


class BytecodeTests(unittest.TestCase):
    def test_header_rejects_corruption(self):
        data = bytearray(BASE.read_bytes())
        data[-1] ^= 1
        with self.assertRaisesRegex(ValueError, 'sha1, adler32'):
            audit.header(data)
        with self.assertRaisesRegex(ValueError, '035/037'):
            audit.header(data[:50])

    def test_lookup(self):
        d = fixture([])
        d.classes.update({'LB;': (0, 'LA;', ('LI;',)),
                          'LI;': (audit.INTERFACE, audit.OBJECT, ()),
                          'LC;': (0, 'LExternal;', ())})
        d.methods = {('LA;', 'f', '(I)V'): audit.STATIC, ('LI;', 'g', '()V'): 0,
                     ('LI;', 'h', '()V'): audit.STATIC, ('LA;', '<init>', '()V'): 0}
        d.fields = {('LI;', 'q', 'I'): audit.STATIC}
        self.assertEqual(d.resolve(('LB;', 'f', '(I)V'), True), ('inherited', audit.STATIC))
        self.assertEqual(d.resolve(('LB;', 'g', '()V'), True), ('inherited', 0))
        self.assertEqual(d.resolve(('LB;', 'q', 'I'), False), ('inherited', audit.STATIC))
        for name in ('h', '<init>', 'f'):
            self.assertEqual(d.resolve(('LB;', name, '()V'), True)[0], 'missing')
        self.assertEqual(d.resolve(('LC;', 'f', '()V'), True)[0], 'external_ancestor')
        self.assertEqual(d.resolve(('LB;', 'hashCode', '()I'), True)[0], 'external_ancestor')
        self.assertEqual(d.resolve(('LX;', 'f', '()V'), True)[0], 'external')

    def test_missing_game_class_and_member_access(self):
        route = audit.GAME + 'jakowski/lukasz/AllyRelief399s19$Route;'
        d = fixture([([0x22, 0, 0x1070, 1, 0, 0x52, 0, 0x0e], 0, b'')])
        d.m.append((route, '<init>', '()V'))
        d.f.append((route, 'distance', 'I'))
        d.tids, d.mids, d.fids = 2, 2, 1
        d.type = [route, '[[' + route].__getitem__
        r = audit.scan(d, {})
        self.assertEqual(r['summary']['errors'], 4)
        self.assertEqual(r['errors'], [['missing_game_class', route], ['missing_type', 0, 0, route],
                                      ['missing_method', 0, 2, d.m[1]], ['missing_field', 0, 5, d.f[0]]])
        self.assertEqual(r['summary']['method_sites'], {'missing': 1})
        self.assertEqual(r['summary']['field_sites'], {'missing': 1})

    def test_synthetic_marker_only_allowed_as_placeholder(self):
        owner, marker = audit.GAME + 'Foo;', audit.GAME + 'Foo-IA;'
        d = fixture([([0x1c, 0, 0x0e], 0, b'')])
        d.tids = 1
        d.type = [marker].__getitem__
        d.classes[owner] = (0, audit.OBJECT, ())
        ctor = (owner, '<init>', '(I' + marker + ')V')
        d.m.append(ctor)
        d.methods[ctor] = 0x11000
        self.assertEqual(audit.scan(d, {})['errors'], [['missing_type', 0, 0, marker]])
        d.methods[ctor] = 0x10000
        self.assertEqual(list(audit.missing_game_classes(d)), [['missing_game_class', marker]])

    def test_register_formats(self):
        self.assertEqual(audit.argument_widths('(J[D[[JLjava/lang/Double;ID)V'), (2, 1, 1, 1, 1, 2))
        self.assertEqual(audit.invoke_regs(pack('<3H', 0x5471, 0, 0x3210), 0), (0, 1, 2, 3, 4))
        self.assertEqual(tuple(audit.invoke_regs(pack('<3H', 0x0377, 0, 300), 0)), (300, 301, 302))
        for op, a, b, expected in [(0x12, 0xf1, 0, 1), (0x04, 0x41, 0, 5),
                                   (0x06, 0, 257, 258), (0x45, 9, 3, 10),
                                   (0x31, 2, 0x0901, 10), (0xa3, 1, 0x0901, 9),
                                   (0xc3, 0x91, 0, 9), (0x89, 0x19, 0, 10)]:
            self.assertEqual(audit.highest_reg(pack('<BBHH', op, a, b, 0), 0, op), expected)

    def test_errors(self):
        d = fixture([([0x106e, 0, 0, 0x71, 1, 0, 0x2071, 2, 0x20, 0x0277, 2, 2,
                       0x60, 0, 0x60, 1, 0x0e], 0, b'')])
        d.m.extend([('LA;', 'm0', '(D)V'), ('LA;', 'wide', '(J)V')])
        d.methods[d.m[-1]] = audit.STATIC
        d.f = [('LA;', 'instance', 'I'), ('LA;', 'instance', 'Z')]
        d.fields[d.f[0]] = 0
        d.mids, d.fids = 3, 2
        errors = audit.scan(d, {})['errors']
        self.assertEqual([(e[0], e[2]) for e in errors],
                         [('method_static_mismatch', 0), ('missing_method', 3),
                          ('invoke_slots', 3), ('wide_pair', 6), ('register_bounds', 9),
                          ('field_static_mismatch', 12), ('missing_field', 14)])

    def test_debug_catches_and_shared_entries(self):
        # SLEB -1: one typed catch followed by a catch-all.
        catches = bytes([1, 127, 2, 1, 2])
        ops = [0x12] * 24 + [0x0e]
        d = fixture([(ops, 50, catches), (ops, 60, catches), (ops, 60, catches[:-1] + b'\x03'),
                     ([0x71, 0, 0, 0x71, 0, 0, 0x71, 1, 0, 0x0e], 0, b'')])
        r = audit.scan(d, {})
        self.assertEqual(r['errors'], [])
        self.assertEqual(r['exact'], [[0, 1]])
        self.assertEqual(r['similar'], [[0, 1, 2]])
        self.assertEqual(r['group_calls'], [[3, 0, [0, 3]], [3, 1, [6]]])
        self.assertEqual(r['repeated'], [[3, 0, [0, 3]]])
        self.assertEqual(r['adjacent'], [[3, 0, 0, 3]])
        self.assertEqual(r['shared'], [[3, [[0, [0, 3]], [1, [6]]]]])
        self.assertEqual(r['methods'][0][2], 2)

    def test_similarity_cutoff(self):
        a = b'aaa' * 20
        b = b'aaa' * 10 + b'bbb' * 2 + b'aaa' * 8
        c = b'aaa' * 7 + b'ccc' * 3 + b'aaa' * 10
        self.assertEqual(audit.local_matches({0: {a: 1, b: 2, c: 3}}), [[1, 2, 10, 8, 20]])


class ReleaseTests(unittest.TestCase):
    def test_s18_full_scan(self):
        r = audit.audit(BASE)
        self.assertEqual(r['sha256'], '517976a31226d6ca668e1857a8f4e739d7790ef0c7f56d3a80179a94eae3b806')
        self.assertTrue(all(r['header'].values()))
        self.assertEqual(r['errors'], [])
        s = r['summary']
        self.assertEqual((s['classes'], s['defined_methods'], s['defined_fields']), (9637, 57582, 32709))
        self.assertEqual((s['code_methods'], s['method_ids_free']), (56083, 4986))
        self.assertEqual(sum(s['method_sites'].values()), 556725)
        self.assertEqual(sum(s['field_sites'].values()), 363274)
        self.assertEqual(len(r['external_ancestor_sites']), 120)
        methods = r['methods']
        draw = next(g for g in r['exact'] if 'Capital_TowerFortArmoury(' in methods[g[0]][0])
        self.assertEqual([methods[i][1:] for i in draw], [[1236, 1], [1236, 2]])
        self.assertIn('Capital_TowerFort_Armoury(', methods[draw[1]][0])
        self.assertTrue(any('IndustrialPlan291;->plan(' in methods[i][0]
                            and 'AiFactoryWork;->assign(' in methods[j][0] and pcs == [209, 345]
                            for i, j, pcs in r['repeated']))


if __name__ == '__main__':
    unittest.main()
