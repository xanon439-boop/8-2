import re,sys,os,collections
L=sys.argv[1]
files=sys.argv[2:]
for fn in files:
    lines=open(os.path.join(L,fn),encoding='utf-8').read().split('\n')
    meth=None; regs={}
    for i,l in enumerate(lines):
        s=l.strip()
        if s.startswith('.method'): meth=s.split()[-1][:60]; regs={}
        m=re.match(r'const(?:/4|/16)? (\w+), 0x3$',s)
        if m: regs[m.group(1)]=i; continue
        m=re.match(r'(?:const\S*|move\S*|\w+-\w+\S*|iget\S*|sget\S*|aget\S*|invoke\S*) (\w+),',s)
        if m and not s.startswith('invoke'):
            regs.pop(m.group(1),None)
        if s.startswith('move-result'):
            regs.pop(s.split()[-1],None)
        m=re.match(r'new-array (\w+), (\w+), (\[\S+)',s)
        if m and m.group(2) in regs: print(f'{fn}:{i+1}:{meth}: NEWARRAY {m.group(3)}')
        m=re.match(r'if-(ge|lt|gt|le|eq|ne) (\w+), (\w+),',s)
        if m and (m.group(2) in regs or m.group(3) in regs): print(f'{fn}:{i+1}:{meth}: CMP {s}')
        m=re.match(r'invoke-static \{([^}]*)\}, (\S+)',s)
        if m and any(r.strip() in regs for r in m.group(1).split(',')) and ('min' in s or 'max' in s): print(f'{fn}:{i+1}:{meth}: MINMAX {s[:90]}')
