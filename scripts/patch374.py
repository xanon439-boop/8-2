import sys,re,glob
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
# 1. 生产页去掉两个施工按钮
t=rd('ProductionDesk.smali')
for s in ['全国自动施工设置 ›','建筑施工顺序 ›']:
    a='const-string v2, "%s"\n\n    invoke-virtual {p0, v2, v1}, %sIndustryUi$Panel;->button(Ljava/lang/String;Ljava/lang/Runnable;)V\n'%(U(s),P)
    t=one(t,a,'',s)
m=re.search(r'\.method static automaticConstruction\(.*?\.end method',t,re.S)
body=m.group(0); assert body.count(U('返回生产'))==1
t=t[:m.start()]+body.replace(U('返回生产'),U('返回建设'))+t[m.end():]
wr('ProductionDesk.smali',t)
# 2. 生产页底栏去掉“自动施工”“施工顺序”
t=rd('ProductionBoard.smali')
for s in ['自动施工','施工顺序']:
    m=re.search(r'(const-string v2, "%s"\n\n    move-object v1, p1\n\n    invoke-direct/range \{v1 \.\. v7\}, [^\n]*\n\n)    invoke-interface \{v9, p1\}, Ljava/util/List;->add\(Ljava/lang/Object;\)Z\n'%re.escape(U(s)),t)
    assert m,s
    t=t[:m.start()]+m.group(1)+t[m.end():]
wr('ProductionBoard.smali',t)
# 3. 建设页加入口
t=rd('ConstructionOverview.smali')
t=re.sub(r'(\.method static populate\(%sIndustryUi\$Panel;I\)V\n    \.registers \d+\n)'%re.escape(P),lambda m:m.group(1)+'\n    invoke-static {p0}, %sBuild374;->entries(%sIndustryUi$Panel;)V\n'%(P,P),t,count=1)
assert 'Build374' in t
wr('ConstructionOverview.smali',t)
# 4. 字库
chars=set()
for f in glob.glob('/home/claude/w/v374/java/age/of/civilizations2/jakowski/lukasz/*.java'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF or c in '›‹·': chars.add(c)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(chars-old))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok v374 auto-build moved, font +%d %s'%(len(extra),extra))
