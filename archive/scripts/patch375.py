import sys,re,glob,json
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='age/of/civilizations2/jakowski/lukasz/'
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def one(t,a,b,name=''):
    assert t.count(a)==1,(name,t.count(a)); return t.replace(a,b)
def method(t,sig):
    i=t.index('.method '+sig); j=t.index('.end method',i)+len('.end method'); return i,j
# 1. 存档字段
t=rd('DivisionModel$State.smali')
t=one(t,'.field armySlots:Ljava/util/Map;\n','.field armySlots:Ljava/util/Map;\n\n.field command375:Ljava/lang/Object;\n','field')
wr('DivisionModel$State.smali',t)
# 2. Generals：get / availableFor 时导入 KR 名单；combatMultiplier 外包一层
t=rd('Generals.smali')
for sig in ['static get(Ljava/lang/String;)','static availableFor(I)']:
    i,j=method(t,sig); body=t[i:j]
    a='invoke-static {}, L%sGenerals;->ensureLoaded()V\n'%P
    assert body.count(a)==1,sig
    body=body.replace(a,a+'\n    invoke-static {}, L%sCommand375;->inject()V\n'%P)
    t=t[:i]+body+t[j:]
D='%sDivisionModel$Division;'%P
old='.method static combatMultiplier(IL%sZ)D'%D
t=one(t,old,'.method static combatMultiplier0(IL%sZ)D'%D,'cm')
t+='''
.method static combatMultiplier(IL%(D)sZ)D
    .registers 7

    invoke-static {p0, p1, p2}, L%(P)sGenerals;->combatMultiplier0(IL%(D)sZ)D

    move-result-wide v0

    invoke-static {p0, p1, p2, v0, v1}, L%(P)sCommand375;->combat(IL%(D)sZD)D

    move-result-wide v0

    return-wide v0
.end method
'''%{'D':D,'P':P}
wr('Generals.smali',t)
# 3. 行军军需
t=rd('DivisionLogistics.smali')
i,j=method(t,'static march(Ljava/util/List;I)Z'); body=t[i:j]
k=body.index('.end annotation')+len('.end annotation\n')
body=body[:k]+'\n    invoke-static {p1}, L%sCommand375;->marchCiv(I)V\n'%P+body[k:]
n=body.count('L%sMobileReserve;->marchCost('%P); assert n==2,n
body=body.replace('L%sMobileReserve;->marchCost('%P,'L%sCommand375;->marchCost('%P)
t=t[:i]+body+t[j:]
wr('DivisionLogistics.smali',t)
# 4. 集团军卡片菜单加入口
t=rd('FormationDockUi.smali')
a='    invoke-static {p0, v1, p1, v4}, L%sOrderMenu;->show('%P
t=one(t,a,'    invoke-static {v1, v2}, L%sCommand375;->dock(Ljava/util/List;Ljava/util/List;)V\n\n'%P+a,'dock')
wr('FormationDockUi.smali',t)
# 5. 字库：新代码文字 + KR 将领名（含外文字母）
chars=set()
for f in glob.glob('/home/claude/w/v375/java/age/of/civilizations2/jakowski/lukasz/*.java'):
    for c in open(f,encoding='utf8').read():
        o=ord(c)
        if 0x3000<=o<=0x9FFF or 0xFF00<=o<=0xFFEF or c in '›‹·【】':chars.add(c)
J=json.load(open('/home/claude/kr/kaissreich_COMMANDERS.json',encoding='utf8'))
for v in J['traits'].values(): chars|=set(v[0])
for lst in J['countries'].values():
    for e in lst: chars|=set(c for c in e[1] if ord(c)>127)
t=rd('LanguageManager.smali')
m=re.search(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")',t)
old=set(re.sub(r'\\u([0-9a-fA-F]{4})',lambda x:chr(int(x.group(1),16)),m.group(2)))
extra=''.join(sorted(c for c in chars-old if c!='\ufffd'))
t=t[:m.start(2)]+m.group(2)+U(extra)+t[m.end(2):]
wr('LanguageManager.smali',t)
print('ok v375 command, font +%d %s'%(len(extra),extra))
