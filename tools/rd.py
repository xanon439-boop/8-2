#!/usr/bin/env python3
"""Compact smali reader: rd.py CLASS [method-substring]  (reads from v328/work)"""
import sys,re,os
R='/home/claude/w/v329/work/age/of/civilizations2/jakowski/lukasz/'
def dec(s): return re.sub(r'\\u([0-9a-f]{4})',lambda m:chr(int(m.group(1),16)),s)
c=sys.argv[1]; m=sys.argv[2] if len(sys.argv)>2 else None
L=open(R+c+'.smali').read().split('\n')
out=[];on=m is None
for l in L:
    s=l.strip()
    if s.startswith('.method'): on = m is None or m in s
    if not on: continue
    if not s or s.startswith(('.line','.local','.end local','.prologue','.param','.end param','.restart')): continue
    s=s.replace('Lage/of/civilizations2/jakowski/lukasz/','').replace('Ljava/lang/','').replace('Ljava/util/','')
    out.append(dec(l[:4]+s if l.startswith('    ') else s))
    if s.startswith('.end method') and m is not None: on=False
print('\n'.join(out))
