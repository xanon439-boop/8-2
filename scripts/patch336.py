import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
f='NavalRules.smali'; t=rd(f)
i=t.index('.method static aiManage('); j=t.index('.end method',i); b=t[i:j]
old='    invoke-static {p0, p1}, %sMaritimePlans;->defend(I%sNavalRules$SavedState;)Z\n'%(P,P)
assert b.count(old)==1
b=b.replace(old,'    invoke-static {p0, p1}, %sNavy336;->support(I%sNavalRules$SavedState;)V\n\n'%(P,P)+old)
t=t[:i]+b+t[j:]; wr(f,t); print('ok support hook')
f='CampaignFix.smali'; t=rd(f)
H='.method static allocate([I[I)V'
i=t.index(H); j=t.index('.end method',i)
t=t[:i]+H+'''
    .registers 2
    invoke-static {p0, p1}, %sNavy336;->allocate([I[I)V
    return-void
'''%P+t[j:]
wr(f,t); print('ok allocate')
