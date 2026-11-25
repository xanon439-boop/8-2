import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
f='CampaignTrade.smali'; t=rd(f)
old='%sTrade323;->main(%sCampaignTrade$Desk;)V'%(P,P)
i=t.index('.method static open(%sIndustryUi$Panel;)V'%P); j=t.index('.end method',i); b=t[i:j]
assert b.count(old)==1; b=b.replace(old,'%sTrade339;->main(%sCampaignTrade$Desk;)V'%(P,P)); t=t[:i]+b+t[j:]; wr(f,t); print('ok open')
f='CampaignTrade$Market.smali'; t=rd(f)
old='%sTrade323;->control(II)I'%P
assert t.count(old)==1; t=t.replace(old,'%sTrade339;->control(II)I'%P)
old='''    invoke-direct {p0, v6, v7}, %sCampaignTrade$Market;->contracts(IZ)V

    goto :goto_ac'''%P
if t.count(old)!=1:
    import re
    m=re.search(r'    invoke-direct \{p0, v6, v7\}, %sCampaignTrade\$Market;->contracts\(IZ\)V\n(\s*\.line \d+\n|\s*\n)*\s*goto :goto_ac'%re.escape(P),t)
    assert m; old=m.group(0)
t=t.replace(old,'''    invoke-direct {p0, v6, v7}, %sCampaignTrade$Market;->contracts(IZ)V

    invoke-static {v6, v4}, %sTrade339;->alsoAuto(II)Z

    move-result v7

    if-eqz v7, :cond_ac

    invoke-direct {p0, v6}, %sCampaignTrade$Market;->auto(I)V

    goto :goto_ac'''%(P,P,P))
wr(f,t); print('ok allocate')
