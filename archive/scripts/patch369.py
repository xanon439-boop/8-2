import sys,re,glob
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
t=rd('Outline340.smali')
o='    const-string v2, "%s"\n\n    invoke-static {v2, v5, v0, v1}, %sOrderMenu;->show('%(U('大纲'),P)
t=one(t,o,'    invoke-static {v5}, %sUi369;->outline(Ljava/util/List;)V\n\n'%P+o,'outline')
wr('Outline340.smali',t)
chars=set()
for f in glob.glob('/home/claude/w/v369/java/age/of/civilizations2/jakowski/lukasz/*.java'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x2000<=o<=0x2BFF or 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF: chars.add(c)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(chars-old))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok outline two-line, font +%d'%len(extra))
