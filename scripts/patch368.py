import sys,re,glob
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
def body(t,sig,fn):
    i=t.index(sig); j=t.index('.end method',i); return t[:i]+fn(t[i:j])+t[j:]
def after_regs(b,ins):
    k=b.index('\n',b.index('.registers'))+1
    return b[:k]+ins+b[k:]

# 1 绘制
t=rd('AoCGame.smali')
o='    invoke-static {v6}, %sFormationDockUi;->drawAfterMenus(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V\n'%P
t=one(t,o,o+'    invoke-static {v6}, %sPick368;->draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V\n'%P,'draw')
wr('AoCGame.smali',t)

# 2 触摸
t=rd('Touch.smali')
t=body(t,'.method protected final actionDown(III)V',lambda b:after_regs(b,
 '    invoke-static {p1, p2, p3}, %sPick368;->down(III)Z\n    move-result v0\n    if-eqz v0, :p368\n    return-void\n    :p368\n'%P))
t=body(t,'.method protected final actionUp(III)V',lambda b:after_regs(b,
 '    invoke-static {p1, p2, p3}, %sPick368;->up(III)Z\n    move-result v0\n    if-eqz v0, :p368\n    invoke-static {}, %sTouch;->resetAllModes()V\n    return-void\n    :p368\n'%(P,P)))
for sig in ('.method protected final actionMove(III)V','.method protected final actionMove(IIII)V'):
    t=body(t,sig,lambda b:after_regs(b,'    invoke-static {}, %sPick368;->move()Z\n    move-result v0\n    if-eqz v0, :p368\n    return-void\n    :p368\n'%P))
wr('Touch.smali',t)

# 3 原版新游戏底栏在新界面下不画
t=rd('Menu_CreateNewGame.smali')
t=body(t,'.method protected draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V',lambda b:after_regs(b,
 '    invoke-static {}, %sPick368;->hideClassic()Z\n    move-result v0\n    if-eqz v0, :p368\n    return-void\n    :p368\n'%P))
wr('Menu_CreateNewGame.smali',t)

# 4 字库补字
chars=set()
for f in glob.glob('/home/claude/w/v368/java/age/of/civilizations2/jakowski/lukasz/*.java')+glob.glob('/home/claude/w/v368/scenario/*.json'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x2000<=o<=0x2BFF or 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF: chars.add(c)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(chars-old))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok pick368 hooks, font +%d'%len(extra))
