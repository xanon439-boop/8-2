import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
# 意识形态影响电脑外交判断：这几个方法里的关系值改用 Politics356.relation
t=rd('AI_Style.smali')
names=['respondToMessages','diplomacyActions_FriendCiv','diplomacyActions_FriendlyCiv_Score','diplomacyActions_RivalCiv']
total=0
for m in re.finditer(r'^\.method[^\n]*? (\w+)\([^\n]*\n.*?^\.end method',t,re.S|re.M):
    pass
out=[];pos=0
for m in re.finditer(r'^\.method[^\n]*? (\w+)\([^\n]*\n.*?^\.end method',t,re.S|re.M):
    name=m.group(1); b=m.group(0)
    if name in names:
        b2,n=re.subn(r'invoke-virtual \{(\w+), (\w+), (\w+)\}, %sGame;->getCivRelation_OfCivB\(II\)F'%re.escape(P),
                     lambda x:'invoke-static {%s, %s, %s}, %sPolitics356;->relation(%sGame;II)F'%(x.group(1),x.group(2),x.group(3),P,P),b)
        b2,n2=re.subn(r'invoke-virtual/range \{(\w+) \.\. (\w+)\}, %sGame;->getCivRelation_OfCivB\(II\)F'%re.escape(P),
                     lambda x:'invoke-static/range {%s .. %s}, %sPolitics356;->relation(%sGame;II)F'%(x.group(1),x.group(2),P,P),b2)
        total+=n+n2
        out.append(t[pos:m.start()]); out.append(b2); pos=m.end()
out.append(t[pos:]); t=''.join(out)
assert total>=15, total
wr('AI_Style.smali',t); print('ok ideology relation x%d'%total)
