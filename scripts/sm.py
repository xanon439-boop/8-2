import sys,re
# 用法: sm.py 文件 [方法名正则]  —— 精简 smali 便于阅读
f=sys.argv[1]; pat=re.compile(sys.argv[2]) if len(sys.argv)>2 else None
P='Lage/of/civilizations2/jakowski/lukasz/'
inm=False; show=False; skip=False
for line in open(f,encoding='utf-8'):
    l=line.rstrip()
    s=l.strip()
    if s.startswith('.method'):
        inm=True; show = pat is None or bool(pat.search(s))
    if pat is not None and not show and not s.startswith('.field'): 
        if s.startswith('.end method'): inm=False
        continue
    if s.startswith('.annotation'): skip=True
    if skip:
        if s.startswith('.end annotation'): skip=False
        continue
    if not s or s.startswith(('.line','.local','.end local','.param','.end param','.prologue','.registers','.restart','.source')): continue
    if s.startswith('.field') and pat is not None: continue
    s=s.replace(P,'').replace('Ljava/lang/','').replace('Ljava/util/','')
    s=re.sub(r'\\u([0-9a-f]{4})',lambda m:chr(int(m.group(1),16)),s)
    s=re.sub(r'(0x[0-9a-fA-F]+L?)\s+#\s*(\S+)',r'\2',s)
    print(('  ' if inm and not s.startswith(('.method','.end method')) else '')+s)
    if s.startswith('.end method'): inm=False
