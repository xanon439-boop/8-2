#!/usr/bin/env python3
import argparse
import collections
import functools
import hashlib
import pathlib
import re
import struct

DESC = r'\[*(?:L[^;\s,(){}=:"]+;|[VZBSCIJFD])'
OWNER = r'(?:\[+)?L[^;\s,(){}=:"]+;|\[+[ZBSCIJFD]'
MEMBER = re.compile(r'(?P<owner>' + OWNER + r')->(?P<name>[^\s(:=,{}"]+)(?P<signature>\((?:' + DESC + r')*\)' + DESC + r'|:' + DESC + r')')
TYPES = re.compile(r'L[^;\s,(){}=:"]+;')
STRINGS = re.compile(r'"(?:[^"\\]|\\.)*"')
GAME = 'Lage/of/civilizations2/jakowski/lukasz/'
OBJECT = 'Ljava/lang/Object;'
ARRAY = '<array>'
KNOWN_OBJECT_METHODS = {
    '<init>()V': 'public', 'clone()Ljava/lang/Object;': 'protected',
    'equals(Ljava/lang/Object;)Z': 'public', 'finalize()V': 'protected',
    'getClass()Ljava/lang/Class;': 'public final', 'hashCode()I': 'public',
    'notify()V': 'public final', 'notifyAll()V': 'public final',
    'toString()Ljava/lang/String;': 'public', 'wait()V': 'public final',
    'wait(J)V': 'public final', 'wait(JI)V': 'public final',
}

class Class:
    def __init__(self, flags=()):
        self.flags = set(flags)
        self.super = None
        self.interfaces = []
        self.fields = {}
        self.methods = {}

    def interface(self):
        return 'interface' in self.flags

def declaration(line):
    words = line.strip().split(' = ', 1)[0].split()
    return words[-1], set(words[1:-1])

def opcode(line):
    if not line.startswith('    ') or line.startswith('     '):
        return ''
    op = line.strip().split()
    if op and op[0][0].isalpha():
        first = op[0].split('/')[0]
        if first.startswith(('invoke-', 'sget', 'sput', 'iget', 'iput')):
            return first
        return ''
    return ''

def classify(owner):
    if owner.startswith(GAME):
        return 'game namespace'
    if owner.startswith(('Landroid/', 'Ldalvik/')):
        return 'Android API'
    if owner.startswith(('Ljava/', 'Ljavax/', 'Lorg/xml/', 'Lorg/w3c/',
                         'Lorg/json/', 'Llibcore/', 'Lsun/', 'Ljdk/')):
        return 'runtime API'
    if owner.startswith(('Lcom/android/', 'Landroidx/')):
        return 'Android or app dependency'
    return 'other dependency'

def count_dex(path):
    data = path.read_bytes()
    table_offsets = dict(
        strings=0x38, types=0x40, protos=0x48, fields=0x50, methods=0x58, classes=0x60
    )
    tables = {name: struct.unpack_from('<II', data, position)
              for name, position in table_offsets.items()}

    def table(name, fmt):
        count, offset = tables[name]
        size = struct.calcsize(fmt)
        return (struct.unpack_from(fmt, data, offset + size * i) for i in range(count))

    def dex_string(offset):
        while data[offset] & 128:
            offset += 1
        offset += 1
        raw = data[offset:data.index(0, offset)].replace(b'\xc0\x80', b'\x00')
        return raw.decode('utf-8', 'surrogatepass').encode('utf-16-le', 'surrogatepass').decode('utf-16-le', 'surrogatepass')

    strings = [dex_string(offset) for offset, in table('strings', '<I')]
    types = [strings[index] for index, in table('types', '<I')]
    protos = []
    for _, ret, offset in table('protos', '<III'):
        if offset:
            count, = struct.unpack_from('<I', data, offset)
            params = struct.unpack_from('<' + 'H' * count, data, offset + 4)
        else:
            params = []
        protos.append('(' + ''.join(types[index] for index in params) + ')' + types[ret])
    fields = {(types[owner], strings[name] + ':' + types[kind]) for owner, kind, name in table('fields', '<HHI')}
    methods = {(types[owner], strings[name] + protos[proto]) for owner, proto, name in table('methods', '<HHI')}
    return hashlib.sha256(data).hexdigest(), {name: count for name, (count, _) in tables.items()}, types, fields, methods


def main(root, dex, results):
    if dex:
        digest, components, dex_types, dex_fields, dex_methods = count_dex(dex)
        print('DEX SHA-256', digest)
        print('DEX tables', components)
    paths = sorted(root.rglob('*.smali'))
    classes = {}
    body = {}
    duplicate = []
    for path in paths:
        source = path.read_text().splitlines()
        name, flags = declaration(source[0])
        if name in classes:
            duplicate.append(name)
        instance = classes[name] = Class(flags)
        body[name] = (path.relative_to(root), source)
        for line in source:
            if line.startswith('.super '):
                instance.super = line[7:]
            elif line.startswith('.implements '):
                instance.interfaces.append(line[12:])
            elif line.startswith(('.method ', '.field ')):
                sig, flags = declaration(line)
                dest = instance.methods if line.startswith('.method ') else instance.fields
                if sig in dest:
                    duplicate.append(name + '->' + sig)
                dest[sig] = flags

    dex_names = frozenset(classes)
    print('Smali files and definitions', len(paths), len(classes))
    print('Method and field definitions', sum(len(c.methods) for c in classes.values()),
          sum(len(c.fields) for c in classes.values()))
    print('Duplicate definitions', duplicate)
    if dex and components['classes'] != len(classes):
        raise SystemExit('Class coverage mismatch')
    obj = classes.setdefault(OBJECT, Class(['public']))
    for sig, flags in KNOWN_OBJECT_METHODS.items():
        obj.methods.setdefault(sig, set(flags.split()))

    @functools.lru_cache(None)
    def supers(owner):
        nodes = []
        seen = set()
        while owner:
            if owner in seen:
                return tuple(nodes), owner
            seen.add(owner)
            nodes.append(owner)
            node = classes.get(owner)
            if node is None or node.interface():
                break
            owner = node.super
        return tuple(nodes), None

    def walk_interfaces(initial):
        seen = set()
        next_nodes = collections.deque(initial)
        while next_nodes:
            owner = next_nodes.popleft()
            if owner in seen:
                continue
            seen.add(owner)
            yield owner
            node = classes.get(owner)
            if node is not None:
                next_nodes.extend(node.interfaces)

    @functools.lru_cache(None)
    def parents(owner):
        seen = set()
        stack = [owner]
        while stack:
            target = stack.pop()
            if target in seen:
                continue
            seen.add(target)
            if target in classes:
                node = classes[target]
                stack.extend(node.interfaces)
                if node.super:
                    stack.append(node.super)
        return seen

    @functools.lru_cache(None)
    def resolve(owner, key, category):
        unknown = set()
        node = classes.get(owner)
        if owner.startswith('['):
            if category == 'method' and key == 'clone()Ljava/lang/Object;':
                return ARRAY, frozenset(['public']), frozenset()
            owner = OBJECT
            node = classes[OBJECT]
        if node is None:
            return None, frozenset(), frozenset([owner])
        if key in (node.methods if category == 'method' else node.fields):
            flags = (node.methods if category == 'method' else node.fields)[key]
            return owner, frozenset(flags), frozenset()
        if category == 'method' and key.startswith(('<init>(', '<clinit>(')):
            return None, frozenset(), frozenset()
        if category == 'method' and node.interface():
            obj_flags = classes[OBJECT].methods.get(key)
            if obj_flags and 'public' in obj_flags and 'static' not in obj_flags:
                return OBJECT, frozenset(obj_flags), frozenset()
            for interface in walk_interfaces(node.interfaces):
                parent = classes.get(interface)
                if parent is None:
                    unknown.add(interface)
                    continue
                flags = parent.methods.get(key)
                if flags is not None and not flags.intersection(('private', 'static')):
                    return interface, frozenset(flags), frozenset(unknown)
            return None, frozenset(), frozenset(unknown)
        if category == 'method':
            chain, cycle = supers(owner)
            interfaces = []
            for target in chain[1:]:
                parent = classes.get(target)
                if parent is None:
                    unknown.add(target)
                    break
                flags = parent.methods.get(key)
                if flags is not None:
                    return target, frozenset(flags), frozenset(unknown)
            for target in chain:
                if target in classes:
                    interfaces.extend(classes[target].interfaces)
            for interface in walk_interfaces(interfaces):
                parent = classes.get(interface)
                if parent is None:
                    unknown.add(interface)
                    continue
                flags = parent.methods.get(key)
                if flags is not None and not flags.intersection(('private', 'static')):
                    return interface, frozenset(flags), frozenset(unknown)
            return None, frozenset(), frozenset(unknown)
        seen = set()
        stack = [owner]
        while stack:
            target = stack.pop()
            if target in seen:
                continue
            seen.add(target)
            parent = classes.get(target)
            if parent is None:
                unknown.add(target)
                continue
            flags = parent.fields.get(key)
            if flags is not None:
                return target, frozenset(flags), frozenset(unknown)
            if parent.super:
                stack.append(parent.super)
            stack.extend(reversed(parent.interfaces))
        return None, frozenset(), frozenset(unknown)

    def inspect(caller, owner, key, op, category):
        node = classes.get(owner)
        defining, flags, boundary = resolve(owner, key, category)
        statuses = []
        if defining is None:
            if owner not in classes and not owner.startswith('['):
                statuses.append('external owner' if not owner.startswith(GAME) else 'absent game owner')
            elif boundary:
                statuses.append('external ancestor')
            else:
                statuses.append('unresolved internal')
        elif defining == owner:
            statuses.append('direct resolution')
        else:
            statuses.append('inherited resolution')
        if owner in classes and category == 'method':
            if op == 'invoke-interface' and not node.interface():
                statuses.append('interface opcode on class')
            if op == 'invoke-virtual' and node.interface():
                statuses.append('virtual opcode on interface')
            if op == 'invoke-super' and owner == caller:
                statuses.append('super owner is caller')
            if op == 'invoke-super' and owner not in parents(caller) and owner != OBJECT:
                ancestor_chain, _ = supers(caller)
                if all(item in classes for item in ancestor_chain):
                    statuses.append('super owner outside caller ancestry')
        if defining is None or boundary:
            return statuses, boundary, defining
        if category == 'method':
            if op.startswith('invoke-') and ('static' in flags) != (op == 'invoke-static'):
                statuses.append('method static mismatch')
            if op == 'invoke-direct' and ('static' in flags or defining != owner or
                                          ('private' not in flags and not key.startswith('<init>('))):
                statuses.append('direct opcode mismatch')
            if op in ('invoke-virtual', 'invoke-interface', 'invoke-super') and (
                    key.startswith(('<init>(', '<clinit>(')) or 'private' in flags):
                statuses.append('nonvirtual method dispatch')
            if op == 'invoke-super':
                direct = classes[caller].super
                if direct and not (node and node.interface()):
                    actual, actual_flags, uncertain = resolve(direct, key, 'method')
                    if actual is None and not uncertain:
                        statuses.append('super dispatch target missing')
                    elif actual and 'abstract' in actual_flags:
                        statuses.append('super dispatch abstract')
                elif node and node.interface() and owner not in parents(caller):
                    statuses.append('super interface outside caller ancestry')
        else:
            if op.startswith(('sget', 'sput', 'iget', 'iput')) and (
                    ('static' in flags) != op.startswith(('sget', 'sput'))):
                statuses.append('field static mismatch')
        if defining not in (caller, ARRAY):
            package = lambda target: target.rsplit('/', 1)[0]
            same_package = package(caller) == package(defining)
            if 'private' in flags and op:
                statuses.append('cross-class private access')
            if not flags.intersection(('public', 'private', 'protected')) and not same_package and op:
                statuses.append('cross-package package access')
            if 'protected' in flags and not same_package and defining != OBJECT and defining not in parents(caller) and op:
                statuses.append('protected access outside subclass')
        return statuses, boundary, defining

    totals = collections.Counter()
    unique = collections.defaultdict(set)
    executable_totals = collections.Counter()
    executable_unique = collections.defaultdict(set)
    unknown_targets = collections.Counter()
    type_external = collections.defaultdict(set)
    type_uses = collections.Counter()
    hierarchy_issues = []
    external_parents = collections.Counter()
    fields_by_op = collections.Counter()
    records = collections.defaultdict(list)
    inheritance = collections.Counter()
    abstract_checks = collections.Counter()
    abstract_candidates = []
    final_override_candidates = []
    distinct_references = collections.defaultdict(set)
    direct_external_instructions = collections.defaultdict(set)
    def register_number(ref, first_parameter):
        if ref.startswith('p'):
            return int(ref[1:]) + first_parameter
        return int(ref[1:])

    def field_variant(op, signature):
        base, _, suffix = op.partition('-')
        if not base.startswith(('sget', 'sput', 'iget', 'iput')):
            return True
        expected = {'J': 'wide', 'D': 'wide', 'L': 'object', '[': 'object',
                    'Z': 'boolean', 'B': 'byte', 'C': 'char', 'S': 'short'}
        return expected.get(signature[1], '') == suffix

    def argument_words(sig, has_receiver):
        params = re.findall(DESC, sig[sig.index('(') + 1:sig.index(')')])
        return has_receiver + sum(2 if param in ('J', 'D') else 1 for param in params)
    for name, (path, lines) in body.items():
        instance = classes[name]
        chain, cycle = supers(name)
        if cycle:
            hierarchy_issues.append((str(path), 'superclass cycle', cycle))
        if name in parents(instance.super) and name != OBJECT:
            hierarchy_issues.append((str(path), 'graph cycle via superclass', instance.super))
        for target in instance.interfaces:
            if name in parents(target):
                hierarchy_issues.append((str(path), 'graph cycle via interface', target))
        for kind, target in [('super', instance.super), *[('interface', p) for p in instance.interfaces]]:
            if target is None:
                continue
            inheritance[kind] += 1
            if target not in classes:
                external_parents[(kind, target)] += 1
                continue
            parent = classes[target]
            if kind == 'super' and ('final' in parent.flags or parent.interface()):
                hierarchy_issues.append((str(path), 'illegal superclass', target))
            if kind == 'interface' and not parent.interface():
                hierarchy_issues.append((str(path), '.implements noninterface', target))
        if not instance.interface():
            hierarchy, _ = supers(name)
            seen_external = any(target not in classes for target in hierarchy)
            lineage = parents(name)
            if 'abstract' not in instance.flags:
                requirements = {}
                for ancestor in lineage:
                    if ancestor not in classes:
                        continue
                    for signature, flags in classes[ancestor].methods.items():
                        if 'abstract' in flags:
                            requirements.setdefault(signature, set()).add(ancestor)
                for signature, required_by in requirements.items():
                    abstract_checks['known obligation of concrete class'] += 1
                    abstract_flags = None
                    for ancestor in hierarchy:
                        node = classes.get(ancestor)
                        if node is None:
                            break
                        flags = node.methods.get(signature)
                        if flags is not None and not flags.intersection(('static', 'private')):
                            abstract_flags = flags
                            break
                    candidates = {
                        owner for owner in lineage if owner in classes and classes[owner].interface()
                        and signature in classes[owner].methods
                        and not classes[owner].methods[signature].intersection(('static', 'private'))
                    }
                    most_specific = {
                        owner for owner in candidates
                        if all(owner == other or owner not in parents(other) for other in candidates)
                    }
                    defaults = {
                        owner for owner in most_specific
                        if 'abstract' not in classes[owner].methods[signature]
                    }
                    if abstract_flags is not None and 'abstract' not in abstract_flags:
                        abstract_checks['class implementation found'] += 1
                    elif abstract_flags is None and seen_external:
                        abstract_checks['implementation may come from external superclass'] += 1
                        abstract_candidates.append(('EXTERNAL_OBLIGATION', path, signature, ','.join(sorted(required_by))))
                    elif abstract_flags is None and len(defaults) == 1:
                        abstract_checks['interface default implementation found'] += 1
                    else:
                        abstract_checks['internal implementation candidate missing or ambiguous'] += 1
                        abstract_candidates.append(('ABSTRACT_CANDIDATE', path, signature,
                                                    ','.join(sorted(required_by)), ','.join(sorted(defaults)) or '-'))
            for signature, flags in instance.methods.items():
                if signature.startswith(('<init>(', '<clinit>(')) or flags.intersection(('static', 'private')):
                    continue
                for ancestor in hierarchy[1:]:
                    if ancestor not in classes:
                        break
                    inherited_flags = classes[ancestor].methods.get(signature)
                    if inherited_flags is None or inherited_flags.intersection(('private', 'static')):
                        continue
                    if not inherited_flags.intersection(('public', 'protected')) and not name.rpartition('/')[0] == ancestor.rpartition('/')[0]:
                        continue
                    if 'final' in inherited_flags:
                        final_override_candidates.append(('FINAL_OVERRIDE_CANDIDATE', path, signature, ancestor))
                    break
        method = '-'
        register_count = 0
        first_parameter = 0
        for lineno, line in enumerate(lines, 1):
            if line.startswith('.method '):
                method = declaration(line)[0]
            elif line.startswith('    .registers '):
                register_count = int(line.split()[1])
                first_parameter = register_count - argument_words(method, 'static' not in instance.methods[method])
            elif line == '.end method':
                method = '-'
                register_count = 0
                first_parameter = 0
            clean = STRINGS.sub('""', line).split('#', 1)[0]
            op = opcode(clean)
            for sym in TYPES.findall(clean):
                type_uses[sym] += 1
                if sym not in dex_names:
                    type_external[classify(sym)].add(sym)
                    if sym.startswith(GAME):
                        records['absent game type'].append((path, lineno, name, method, op, sym, '', '', line.strip()))
            for match in MEMBER.finditer(clean):
                owner, member, signature = match.group('owner', 'name', 'signature')
                category = 'method' if signature[0] == '(' else 'field'
                key = member + signature
                distinct_references[category].add((owner, key))
                if op and owner not in classes and not owner.startswith('['):
                    direct_external_instructions[category].add((owner, key))
                fields_by_op[(category, op or 'noninstruction')] += 1
                statuses, boundary, defining = inspect(name, owner, key, op, category)
                if category == 'method' and op.startswith('invoke-'):
                    invocation = clean.split()[0]
                    encoded = clean[clean.index('{') + 1:clean.index('}')].strip()
                    refs = re.findall(r'[vp]\d+', encoded)
                    refs = [register_number(ref, first_parameter) for ref in refs]
                    if invocation.endswith('/range'):
                        if refs and len(refs) != 2:
                            statuses.append('invoke range malformed')
                        elif len(refs) == 2:
                            refs = list(range(refs[0], refs[1] + 1))
                    if op not in ('invoke-custom', 'invoke-polymorphic') and len(refs) != argument_words(
                            signature, op != 'invoke-static'):
                        statuses.append('invoke argument word count mismatch')
                    if any(reg < 0 or reg >= register_count for reg in refs):
                        statuses.append('invoke register out of bounds')
                elif category == 'field' and op and not field_variant(op, signature):
                    statuses.append('field opcode type mismatch')
                for outcome in statuses:
                    totals[(category, outcome)] += 1
                    unique[(category, outcome)].add((owner, key))
                    if op:
                        executable_totals[(category, outcome)] += 1
                        executable_unique[(category, outcome)].add((owner, key))
                    if outcome not in ('direct resolution', 'inherited resolution', 'external owner', 'external ancestor') or outcome == 'external ancestor':
                        records[outcome].append((path, lineno, name, method, op, owner, key,
                                                 defining or ','.join(sorted(boundary)), line.strip()))
                if boundary:
                    for target in boundary:
                        unknown_targets[(statuses[0], classify(target), target)] += 1
    if dex:
        print('Absent object type IDs', len({item.lstrip('[') for item in dex_types if item.lstrip('[').startswith('L') and item.lstrip('[') not in dex_names}))
        for category, ids, attribute in [('field', dex_fields, 'fields'), ('method', dex_methods, 'methods')]:
            seen = set(distinct_references[category])
            for owner in dex_names:
                seen.update((owner, key) for key in getattr(classes[owner], attribute))
            print('DEX member ID coverage', category, 'matched', len(seen & ids), 'ids', len(ids),
                  'unseen', len(ids - seen), 'not in DEX', len(seen - ids))
            for owner, key in sorted(ids - seen):
                records['DEX ID without rendered member'].append(('-', 0, '-', '-', '', owner, key, '', category))
            for owner, key in sorted(seen - ids):
                records['rendered member without DEX ID'].append(('-', 0, '-', '-', '', owner, key, '', category))
    print('Hierarchy edges', dict(inheritance))
    print('External hierarchy targets and edges', len(external_parents), sum(external_parents.values()))
    print('Internal hierarchy violations', len(hierarchy_issues))
    print('Abstract implementation checks', dict(abstract_checks))
    print('Final method override candidates', len(final_override_candidates))
    for key, count in sorted(fields_by_op.items()):
        print('Occurrence', *key, count)
    print('Reference counts (occurrences, distinct owner+signature)')
    for key, count in sorted(totals.items()):
        print(*key, count, len(unique[key]))
    print('Executable reference counts (occurrences, distinct owner+signature)')
    for category in ('method', 'field'):
        print('Instructions', category, sum(count for (kind, op), count in fields_by_op.items()
                                           if category == kind and op != 'noninstruction'))
    for key, count in sorted(executable_totals.items()):
        print(*key, count, len(executable_unique[key]))
    normal = {'direct resolution', 'inherited resolution', 'external owner', 'external ancestor'}
    print('Executable occurrences flagged', sum(count for (_, label), count in executable_totals.items()
                                                 if label not in normal))
    print('Type descriptor occurrences and distinct', sum(type_uses.values()), len(type_uses))
    for group, types in sorted(type_external.items()):
        print('External type descriptors', group, len(types), sum(type_uses[t] for t in types))
    for category, seen in sorted(direct_external_instructions.items()):
        owner_groups = collections.Counter(classify(owner) for owner, key in seen)
        print('External owner executable symbols', category, dict(sorted(owner_groups.items())))
    if results:
        with results.open('w') as out:
            def emit(*values):
                print(*map(str, values), sep='\t', file=out)
            for row in abstract_candidates + final_override_candidates:
                emit(*row)
            for row in hierarchy_issues:
                emit('HIERARCHY', *row)
            for label, rows in sorted(records.items()):
                for row in sorted(rows):
                    emit(label, *row)
            for (kind, owner), count in sorted(external_parents.items()):
                emit('EXTERNAL_HIERARCHY', kind, owner, count)
            for (status, group, owner), count in sorted(unknown_targets.items()):
                emit('EXTERNAL_BOUNDARY', status, group, owner, count)
            for group, ge in sorted(type_external.items()):
                for actual in sorted(ge):
                    emit('EXTERNAL_TYPE', group, actual, type_uses[actual])

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('smali_directory', type=pathlib.Path)
    parser.add_argument('--dex', type=pathlib.Path)
    parser.add_argument('--detail', type=pathlib.Path)
    args = parser.parse_args()
    main(args.smali_directory, args.dex, args.detail)
