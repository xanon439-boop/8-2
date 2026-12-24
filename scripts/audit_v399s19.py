"""Reproducible, read-only audit of the game's standalone DEX 035/037.

python -B scripts/audit_v399s19.py release/v399s18/classes.dex --output s18.json

This is a bytecode index, not an ART verifier or execution trace. No reflection,
JNI, dynamic dispatch, access checks, register type inference or path feasibility.
Counts are instruction sites naming a method ID, including unreachable branches.
Two textual calls can be mutually exclusive. Equal register numbers don't imply
equal values. Missing definitions beyond an external ancestor are indeterminate.
Identical code can use different receiver types or be required by overrides.
The shape comparison ignores literals, register assignment and branch targets
and can miss similar code with edits in multiple regions or changed references.
"""
import argparse
from collections import Counter, defaultdict
from hashlib import sha1, sha256
import json
from pathlib import Path
import re
from struct import unpack_from
import sys
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools.dex import Dex, uleb

GAME = 'Lage/of/civilizations2/'
MIN_UNITS = 24
STATIC, INTERFACE = 8, 0x200
OBJECT = 'Ljava/lang/Object;'
OBJECT_METHODS = {
    ('equals', '(Ljava/lang/Object;)Z'), ('hashCode', '()I'),
    ('toString', '()Ljava/lang/String;'), ('getClass', '()Ljava/lang/Class;'),
    ('clone', '()Ljava/lang/Object;'), ('finalize', '()V'),
    ('notify', '()V'), ('notifyAll', '()V'), ('wait', '()V'),
    ('wait', '(J)V'), ('wait', '(JI)V'),
}
INVOKES = {*range(0x6e, 0x73), *range(0x74, 0x79)}
PARAM = re.compile(r'\[*(?:L[^;]+;|[ZBCSIFJD])')


def header(data):
    if len(data) < 112 or data[:8] not in (b'dex\n035\0', b'dex\n037\0'):
        raise ValueError('Expected standalone DEX 035/037')
    size, hsize, endian = unpack_from('<3I', data, 32)
    data_size, data_off = unpack_from('<2I', data, 104)
    checks = {
        'file_size': size == len(data), 'header_size': hsize == 112,
        'little_endian': endian == 0x12345678,
        'data_extent': data_off + data_size == size,
        'sha1': sha1(data[32:]).digest() == data[12:32],
        'adler32': zlib.adler32(data[12:]) == unpack_from('<I', data, 8)[0],
    }
    for i, (table, width) in enumerate(zip(
            ('strings', 'types', 'protos', 'fields', 'methods', 'classes'),
            (4, 4, 12, 8, 8, 32))):
        count, start = unpack_from('<2I', data, 56 + 8 * i)
        checks[table] = ((count == start == 0) or
                         (count > 0 and start % 4 == 0 and 112 <= start
                          and start + width * count <= size))
    if not all(checks.values()):
        raise ValueError('Invalid DEX header: ' + ', '.join(k for k in checks if not checks[k]))
    return checks


def try_end(data, end, count):
    """Include try_items and complete encoded_catch_handler_list in body equality."""
    if not count:
        return end
    pos = ((end + 3) & ~3) + 8 * count
    handlers, pos = uleb(data, pos)
    for _ in range(handlers):
        start = pos
        pairs, pos = uleb(data, pos)
        if data[pos - 1] & 0x40:  # signed LEB128
            pairs -= 1 << (7 * (pos - start))
        for _ in range(2 * abs(pairs) + (pairs <= 0)):
            _, pos = uleb(data, pos)
    return pos


def argument_widths(proto):
    return tuple(2 if t in ('D', 'J') else 1 for t in PARAM.findall(proto[1:proto.index(')')]))


def invoke_regs(data, at):
    """35c and 3rc formats, including filled-new-array."""
    arg = data[at + 1]
    start = unpack_from('<H', data, at + 4)[0]
    if data[at] in (0x25, *range(0x74, 0x79)):
        return range(start, start + arg)
    if arg >> 4 > 5:
        raise ValueError('Invalid 35c register count')
    return (start & 15, start >> 4 & 15, start >> 8 & 15, start >> 12, arg & 15)[:arg >> 4]


def highest_reg(data, at, op):
    """Highest register word touched, including the second half of wide operands."""
    a = data[at + 1]
    if op in (0, 0x0e, 0x28, 0x29, 0x2a):
        return -1
    if op == 0x12:
        return a & 15
    if op in (2, 5, 8):
        return max(a, unpack_from('<H', data, at + 2)[0]) + (op == 5)
    if op in (3, 6, 9):
        return max(unpack_from('<HH', data, at + 2)) + (op == 6)
    if (op in (1, 4, 7, 0x20, 0x21, 0x23) or 0x32 <= op <= 0x37
            or 0x52 <= op <= 0x5f or 0x7b <= op <= 0x8f or 0xb0 <= op <= 0xd7):
        dest, source = a & 15, a >> 4
        wide_dest = (op in (4, 0x53, 0x5a, 0x7d, 0x7e, 0x80, 0x81, 0x83, 0x86, 0x88, 0x89, 0x8b)
                     or 0xbb <= op <= 0xc5 or 0xcb <= op <= 0xcf)
        wide_source = (op in (4, 0x7d, 0x7e, 0x80, 0x84, 0x85, 0x86, 0x8a, 0x8b, 0x8c)
                       or 0xbb <= op <= 0xc2 or 0xcb <= op <= 0xcf)
        return max(dest + wide_dest, source + wide_source)
    if 0x2d <= op <= 0x31 or 0x44 <= op <= 0x51 or 0x90 <= op <= 0xaf:
        b, c = data[at + 2], data[at + 3]
        wide = 0x9b <= op <= 0xa5 or 0xab <= op <= 0xaf
        compare = 0x2f <= op <= 0x31
        return max(a + (wide or op in (0x45, 0x4c)), b + (wide or compare),
                   c + (compare or (wide and not 0xa3 <= op <= 0xa5)))
    if 0xd8 <= op <= 0xe2:
        return max(a, data[at + 2])
    return a + (op in (0x0b, 0x10, 0x61, 0x68) or 0x16 <= op <= 0x19)


class Index(Dex):
    """Read class_data once, retaining flags and hierarchy omitted by tools.dex."""

    def __init__(self, data):
        # Use the same immutable input for checksum validation and all reads.
        self.b = data
        self._str = {}
        (self.sids, self.soff, self.tids, self.toff, self.pids, self.poff,
         self.fids, self.foff, self.mids, self.moff, self.cds, self.coff) = unpack_from('<12I', data, 56)
        self._load_classes()

    def _load_classes(self):
        self.m = [self.method(i) for i in range(self.mids)]
        self.f = [self.field(i) for i in range(self.fids)]
        self.classes, self.methods, self.fields, self.offsets = {}, {}, {}, {}
        self.errors = []
        for i in range(self.cds):
            cls, flags, parent, itfs, _, _, pos, _ = unpack_from('<8I', self.b, self.coff + 32 * i)
            owner = self.type(cls)
            interfaces = ()
            if itfs:
                count = unpack_from('<I', self.b, itfs)[0]
                interfaces = tuple(map(self.type, unpack_from(f'<{count}H', self.b, itfs + 4)))
            if owner in self.classes:
                self.errors.append(['duplicate_class', owner])
            self.classes[owner] = (flags, None if parent == 0xffffffff else self.type(parent), interfaces)
            if not pos:
                continue
            counts = []
            for _ in range(4):
                n, pos = uleb(self.b, pos)
                counts.append(n)
            for kind, n in enumerate(counts):
                idx = 0
                definitions, refs = ((self.fields, self.f) if kind < 2 else (self.methods, self.m))
                for _ in range(n):
                    delta, pos = uleb(self.b, pos)
                    idx += delta
                    access, pos = uleb(self.b, pos)
                    key = refs[idx]
                    if key in definitions or key[0] != owner:
                        self.errors.append(['duplicate_or_wrong_owner', owner, key])
                    definitions[key] = access
                    if kind < 2:
                        if bool(access & STATIC) != (kind == 0):
                            self.errors.append(['field_list_static', key])
                    else:
                        off, pos = uleb(self.b, pos)
                        if bool(off) == bool(access & (0x100 | 0x400)):
                            self.errors.append(['native_abstract_code', key])
                        if off:
                            self.offsets[idx] = off

    def resolve(self, key, method):
        owner, name, desc = key
        definitions = self.methods if method else self.fields
        if owner not in self.classes:
            return ('missing' if owner.startswith(GAME) else 'external'), None
        if key in definitions:
            return 'declared', definitions[key]
        if method and name in ('<init>', '<clinit>'):
            return 'missing', None
        # Class methods precede interface defaults. For fields search interfaces first.
        queue, seen = [owner], set()
        while queue:
            cls = queue.pop()
            if not cls or cls in seen:
                continue
            seen.add(cls)
            if cls not in self.classes:
                if cls.startswith(GAME):
                    return 'missing', None
                if cls == OBJECT and (not method or (name, desc) not in OBJECT_METHODS):
                    continue
                return 'external_ancestor', None
            flags, parent, interfaces = self.classes[cls]
            access = definitions.get((cls, name, desc))
            if access is not None:
                if not (method and flags & INTERFACE and access & STATIC):
                    return 'inherited', access
            if method:
                queue.extend(reversed(interfaces))
                queue.append(parent)
            else:
                queue.append(parent)
                queue.extend(reversed(interfaces))
        return 'missing', None


def missing_game_classes(dex):
    """The standalone game must define its own referenced classes.

    D8 may add an undefined Foo-IA as the final, dummy parameter of Foo's
    synthetic constructor. Permit that specific signature use only. Check
    executable type operands and member accesses separately at each PC.
    """
    types = {dex.type(i).lstrip('[') for i in range(dex.tids)}
    absent = {t for t in types if t.startswith(GAME) and t not in dex.classes}
    for t in sorted(absent):
        if t.endswith('-IA;'):
            owner = t[:-4] + ';'
            uses = [key for key in dex.m if t in key[2]]
            if (uses and all(k[:2] == (owner, '<init>') and dex.methods.get(k, 0) & 0x1000
                             and k[2].endswith(t + ')V') and k[2].count(t) == 1
                             and '[' + t not in k[2] for k in uses)
                    and not any(t == cls or t in desc for cls, _, desc in dex.f)
                    and not any(t == parent or t in interfaces
                                for _, parent, interfaces in dex.classes.values())):
                continue
        yield ['missing_game_class', t]


def grouped(buckets):
    return sorted((g for g in buckets.values() if len(g) > 1), key=lambda g: g[0])


def local_matches(local_shapes):
    """At least 90% common prefix + suffix, allowing one changed interval.

    Three bytes per token, including one token per payload. Bound comparisons
    by length. Work per same-class, same-prototype bucket stays small here.
    """
    pairs = []
    for members in local_shapes.values():
        entries = sorted(members.items(), key=lambda x: len(x[0]))
        for pos, (a, i) in enumerate(entries):
            for b, j in entries[pos + 1:]:
                if 10 * len(a) < 9 * len(b):
                    break
                start, end = 0, 0
                while start < len(a) and a[start:start + 3] == b[start:start + 3]:
                    start += 3
                while end + start < len(a) and a[-end - 3:len(a) - end] == b[-end - 3:len(b) - end]:
                    end += 3
                if 10 * (start + end) >= 9 * len(b):
                    pairs.append([i, j, start // 3, end // 3, len(b) // 3])
    return sorted(pairs)


def audit(path):
    data = Path(path).read_bytes()
    checks = header(data)
    return scan(Index(data), checks)


def scan(dex, checks):
    data = dex.b
    errors = dex.errors + list(missing_game_classes(dex))
    if max(dex.mids, dex.fids) > 65536:
        errors.append(['index_overflow', dex.mids, dex.fids])
    mlookup = [dex.resolve(key, True) for key in dex.m]
    flookup = [dex.resolve(key, False) for key in dex.f]
    widths = [argument_widths(key[2]) for key in dex.m]
    slots = [sum(w) for w in widths]
    sizes = {i: dex.code(off)['n'] for i, off in dex.offsets.items()}
    nontrivial = {i for i, n in sizes.items() if n >= MIN_UNITS}
    exact, shapes = defaultdict(list), defaultdict(list)
    references, method_sites, field_sites = Counter(), Counter(), Counter()
    repeated, adjacent, unresolved = [], [], []
    local_shapes = defaultdict(dict)
    incoming = defaultdict(dict)
    insns = tries = 0

    for i, off in sorted(dex.offsets.items()):
        code = dex.code(off)
        static = bool(dex.methods[dex.m[i]] & STATIC)
        if slots[i] + (not static) != code['ins'] or code['ins'] > code['regs']:
            errors.append(['incoming_slots', i, slots[i] + (not static), code['ins'], code['regs']])
        base, instructions = dex.insns(off)
        shape = bytearray()
        last = None
        calls = defaultdict(list)
        for pc, op, length in instructions:
            if pc + length > code['n']:
                raise ValueError(f'Instruction overrun in method {i} at {pc}')
            at = base + 2 * pc
            if isinstance(op, str):
                if op not in ('payload100', 'payload200', 'payload300'):
                    raise ValueError(f'Unknown payload in method {i} at {pc}')
                shape.extend(data[at:at + 2])
                shape.append(0)
                continue
            if 0x3e <= op <= 0x43 or op in (0x73, 0x79, 0x7a) or op > 0xe2:
                raise ValueError(f'Reserved opcode in method {i} at {pc}')
            insns += 1
            shape.append(op)
            if op in INVOKES or 0x52 <= op <= 0x6d:
                shape.extend(data[at + 2:at + 4])
            else:
                shape.extend(b'\x00\x00')
            if op in INVOKES or op in (0x24, 0x25):
                args = tuple(invoke_regs(data, at))
                highest = max(args, default=-1)
            else:
                highest = highest_reg(data, at, op)
            if highest >= code['regs']:
                errors.append(['register_bounds', i, pc, highest, code['regs']])
            if op in (0x1c, 0x1f, 0x20, 0x22, 0x23, 0x24, 0x25):
                type_id = unpack_from('<H', data, at + 2)[0]
                if type_id >= dex.tids:
                    errors.append(['bad_type_id', i, pc, type_id])
                else:
                    cls = dex.type(type_id).lstrip('[')
                    if cls.startswith(GAME) and cls not in dex.classes:
                        errors.append(['missing_type', i, pc, cls])
            if op not in INVOKES and not 0x52 <= op <= 0x6d:
                continue

            idx = unpack_from('<H', data, at + 2)[0]
            method = op in INVOKES
            refs, lookup, sites = ((dex.m, mlookup, method_sites) if method
                                   else (dex.f, flookup, field_sites))
            kind = 'method' if method else 'field'
            if idx >= len(refs):
                errors.append(['bad_' + kind + '_id', i, pc, idx])
                continue
            target = refs[idx]
            status, flags = lookup[idx]
            sites[status] += 1
            is_static = op in (0x71, 0x77) if method else op >= 0x60
            if status == 'missing':
                errors.append(['missing_' + kind, i, pc, target])
            elif status == 'external_ancestor':
                unresolved.append([i, pc, kind, target])
            elif flags is not None and bool(flags & STATIC) != is_static:
                errors.append([kind + '_static_mismatch', i, pc, target])
            if not method:
                continue
            references[idx] += 1
            owner = target[0]
            if owner in dex.classes and op in (0x6e, 0x72, 0x74, 0x78):
                if bool(dex.classes[owner][0] & INTERFACE) != (op in (0x72, 0x78)):
                    errors.append(['interface_dispatch', i, pc, target])
            expected = slots[idx] + (not is_static)
            if len(args) != expected or len(args) > code['outs']:
                errors.append(['invoke_slots', i, pc, target, len(args), expected, code['outs']])
            elif 2 in widths[idx]:
                pos = int(not is_static)
                for width in widths[idx]:
                    if width == 2 and args[pos] + 1 != args[pos + 1]:
                        errors.append(['wide_pair', i, pc, target, pos])
                    pos += width
            if idx in nontrivial:
                calls[idx].append(pc)
                if last == (pc, op, idx, args):
                    adjacent.append([i, idx, pc - 3, pc])
                last = (pc + length, op, idx, args)

        for idx, pcs in calls.items():
            incoming[idx][i] = pcs
            if len(pcs) >= 2:
                repeated.append([i, idx, pcs])
        if code['tries']:
            tries += 1
        if i in nontrivial:
            end = try_end(data, base + 2 * code['n'], code['tries'])
            if end > len(data):
                raise ValueError(f'Truncated code for method {i}')
            # Same prototype, staticness and code_item except debug_info_off.
            body = data[off:off + 8] + data[off + 12:end]
            proto = (dex.m[i][2], static)
            exact[proto, sha256(body).digest()].append(i)
            token_bytes = bytes(shape)
            shapes[proto, sha256(token_bytes).digest()].append(i)
            local_shapes[dex.m[i][0], proto].setdefault(token_bytes, i)

    near = local_matches(local_shapes)
    equal = grouped(exact)
    representative = {i: group[0] for group in equal for i in group}
    similar = [g for g in grouped(shapes) if len({representative.get(i, i) for i in g}) > 1]
    shared = []
    for group in grouped(shapes):
        by_caller = defaultdict(list)
        for i in group:
            for caller, pcs in incoming[i].items():
                by_caller[caller].append([i, pcs])
        shared.extend([caller, targets] for caller, targets in by_caller.items() if len(targets) > 1)

    ids = {i for group in equal + similar for i in group}
    group_calls = [[caller, target, pcs] for target in sorted(ids)
                   for caller, pcs in incoming[target].items()]
    ids.update(caller for caller, _, _ in group_calls)
    for caller, target, _ in repeated:
        ids.update((caller, target))
    ids.update(caller for caller, _ in shared)
    ids.update(caller for caller, *_ in unresolved)
    for first, second, *_ in near:
        ids.update((first, second))
    ids.update(row[1] for row in errors if isinstance(row[1], int) and row[1] < dex.mids)
    summary = {
        'classes': dex.cds, 'method_ids': dex.mids, 'method_ids_free': 65536 - dex.mids,
        'field_ids': dex.fids, 'defined_methods': len(dex.methods), 'defined_fields': len(dex.fields),
        'code_methods': len(sizes), 'with_try': tries, 'instructions': insns,
        'method_sites': dict(method_sites), 'field_sites': dict(field_sites),
        'nontrivial_methods': len(nontrivial), 'exact_groups': len(equal),
        'near_pairs': len(near), 'similar_groups': len(similar), 'repeated_pairs': len(repeated),
        'adjacent_pairs': len(adjacent), 'shared_entries': len(shared), 'errors': len(errors),
    }
    return {
        'sha256': sha256(data).hexdigest(), 'dex_version': data[4:7].decode(),
        'header': checks, 'summary': summary, 'errors': errors,
        'external_ancestor_sites': unresolved, 'near': near, 'group_calls': group_calls,
        'legend': {
            'minimum_code_units': MIN_UNITS,
            'methods': 'DEX method ID to [signature, code units, explicit invoke sites]',
            'pc': 'code units from first instruction',
            'exact': 'ID groups with equal prototype/staticness and raw code_item including registers and catches, excluding debug_info_off',
            'similar': 'ID groups with equal prototype/staticness, opcodes and method/field IDs, excluding exact-only groups. Other operands, payload contents and catch tables ignored',
            'near': '[first ID, second ID, matching prefix tokens, matching suffix tokens, longer length]. Same class/prototype/staticness, different shapes, >=90% combined non-overlapping prefix and suffix. Lowest ID represents each local shape',
            'external_ancestor_sites': '[caller, PC, member kind, symbolic reference] requiring an external ancestor',
            'group_calls': '[caller, target, PCs] for every explicit call to an exact or similar group member',
            'repeated': '[caller, target, PCs] for multiple references to a nontrivial definition',
            'adjacent': '[caller, target, PC1, PC2] for consecutive invokes with same opcode and register list',
            'shared': '[caller, [[target, PCs], ...]] for multiple targets of one exact or similar shape',
            'limits': 'Review candidates only. No path, type, reflection, JNI or virtual target analysis. External ancestors may provide unresolved members.',
        },
        'methods': {i: ['%s->%s%s' % dex.m[i], sizes.get(i, 0), references[i]] for i in sorted(ids)},
        'exact': equal, 'similar': similar, 'repeated': repeated, 'adjacent': adjacent, 'shared': shared,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('dex', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists() and args.output.samefile(args.dex):
        parser.error('Output would overwrite the input')
    try:
        result = audit(args.dex)
    except (ValueError, OSError) as e:
        parser.error(str(e))
    args.output.write_bytes((json.dumps(result, separators=(',', ':')) + '\n').encode())
    print(json.dumps(result['summary']))
    return int(bool(result['errors']))


if __name__ == '__main__':
    sys.exit(main())
