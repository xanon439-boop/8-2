import sys,re,glob
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
# 1. Pick368：方法和字段对包内可见，act 先交给 Kr373
t=rd('Pick368.smali')
n1=t.count('.method private static'); t=t.replace('.method private static','.method static')
n2=t.count('.field private static'); t=t.replace('.field private static','.field static')
t=re.sub(r'(\.method static act\(II\)V\n    \.registers \d+\n)',lambda m:m.group(1)+'\n    invoke-static {p0, p1}, %sKr373;->act(II)Z\n\n    move-result v0\n\n    if-eqz v0, :kr373_go\n\n    return-void\n\n    :kr373_go\n'%P,t,count=1)
assert 'Kr373;->act' in t
wr('Pick368.smali',t)
# act 需要 v0：确认寄存器数
assert re.search(r'\.method static act\(II\)V\n    \.registers (\d+)',t)
# 2. 绘制钩子改到 Kr373
t=rd('AoCGame.smali')
t=one(t,'invoke-static {v6}, %sPick368;->draw('%P,'invoke-static {v6}, %sKr373;->draw('%P,'draw')
wr('AoCGame.smali',t)
# 3. MenuManager 字段包内可见
t=rd('MenuManager.smali')
for f in ['CREATE_NEW_GAME','CREATE_NEW_GAME_CIV_INFO','CREATE_NEW_GAME_CIV_INFO_DIPLOMACY','CREATE_NEW_GAME_CIV_INFO_PLAYERS','CREATE_NEW_GAME_CIV_INFO_SHOW_MENU','CREATE_NEW_GAME_CIV_INFO_STATS','CREATE_NEW_GAME_TOP','CREATE_NEW_GAME_TOP_VIEWS','menus']:
    t=re.sub(r'\.field private %s:'%f,'.field %s:'%f,t,count=1)
    assert re.search(r'\.field (protected )?%s:'%f,t),f
wr('MenuManager.smali',t)
# 4. 字库
chars=set()
for f in glob.glob('/home/claude/w/v373/java/age/of/civilizations2/jakowski/lukasz/*.java'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x2000<=o<=0x2BFF or 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF: chars.add(c)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(chars-old))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok pick368 open %d/%d, font +%d %s'%(n1,n2,len(extra),extra))
