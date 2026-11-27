import sys,re,glob,json
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
SB='Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;'
t=rd('FormationDockUi.smali')
t=one(t,'.field private static shown:','.field static shown:','shown')
a='    invoke-static/range {v1 .. v6}, L%sArmyDesk;->drawSlot(%sJIII)V\n'%(P,SB)
t=one(t,a,a+'\n    invoke-static/range {v1 .. v6}, L%sCommand376;->decorate(%sJIII)V\n'%(P,SB),'decorate')
wr('FormationDockUi.smali',t)
t=rd('ArmySlotPortraits.smali')
t=one(t,'.method private static drawPortrait(','.method static drawPortrait(','portrait')
wr('ArmySlotPortraits.smali',t)
t=rd('AoCGame.smali')
a='    invoke-static {v6}, L%sFormationDockUi;->drawAfterMenus(%s)V\n'%(P,SB)
t=one(t,a,a+'\n    invoke-static {v6}, L%sCommand376;->draw(%s)V\n'%(P,SB),'draw')
wr('AoCGame.smali',t)
t=rd('Touch.smali')
for m in ['down','move','up']:
    t=one(t,'invoke-static {p1, p2, p3}, L%sPick368;->%s(III)Z'%(P,m),'invoke-static {p1, p2, p3}, L%sCommand376;->%s(III)Z'%(P,m),m)
wr('Touch.smali',t)
chars=set()
for f in glob.glob('/home/claude/w/v376/java/age/of/civilizations2/jakowski/lukasz/*.java'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF or c in '›‹·“”': chars.add(c)
J=json.load(open('/home/claude/kr/kaissreich_COMMANDERS.json',encoding='utf8'))
for lst in J['countries'].values():
    for e in lst: chars|=set(c for c in e[1] if ord(c)>127)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(c for c in chars-old if c!='�'))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok v376 bar, font +%d'%len(extra))
