"""Check for an achievable order respecting prerequisite groups and bilateral exclusions. No runtime gates."""
import json,sys
from pathlib import Path
trees=json.loads(''.join(l for l in Path(sys.argv[1]).read_text(encoding='utf-8').splitlines(True) if not l.lstrip().startswith('//')))['trees']
for k,v in trees.items():
    nodes={n['id']:n for n in v}
    groups={i: [frozenset([p]) for p in n.get('prereq',[])]+[frozenset(a) for a in n.get('prereqAny',[])] for i,n in nodes.items()}
    mutex={i:set() for i in nodes}
    for i,n in nodes.items():
        for x in n.get('mutuallyExclusive',[]): mutex[i].add(x);mutex[x].add(i)
    def feasible(wanted, chosen, blocked):
        while wanted:
            group=min(wanted,key=len)
            wanted.remove(group)
            if not group.isdisjoint(chosen):continue
            possible=group-blocked
            if not possible:return False
            if len(possible)>1:
                return any(feasible(wanted+groups[p],chosen|{p},blocked|mutex[p]) for p in sorted(possible))
            p=next(iter(possible)); chosen.add(p); blocked.update(mutex[p]);wanted.extend(groups[p])
        order=set()
        for _ in range(len(chosen)):
            for i in chosen-order:
                if all(not a.isdisjoint(order) for a in groups[i]):order.add(i)
            if len(order)==len(chosen):return True
        return False
    locked=[i for i in nodes if not feasible([frozenset([i])],set(),set())]
    print(k, 'total',len(nodes),'unreachable',len(locked),locked)
