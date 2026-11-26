import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def one(t,a,b):
    assert t.count(a)==1,(a[:70],t.count(a)); return t.replace(a,b)
# 1. 宣称被察觉：每回合检查
f='WarDiplomacyRules.smali'; t=rd(f)
a='    invoke-static {}, %sWorldTension;->advanceTurn()V\n'%P
t=one(t,a,a+'\n    invoke-static {}, %sClaim359;->tick()V\n'%P); wr(f,t)
# 2. 贸易看关系：quoteCargo 包一层
f='CampaignTrade$Market.smali'; t=rd(f)
SIG='(IIILage/of/civilizations2/jakowski/lukasz/TradeRoutes$Route;IIIILjava/util/Map;J)Lage/of/civilizations2/jakowski/lukasz/CampaignTrade$Market$Shipment;'
t=one(t,'.method private quoteCargo'+SIG,'.method private quoteCargo0'+SIG)
t=t.replace('# virtual methods\n','''.method private quoteCargo%s
    .registers 14
    invoke-static {p1, p2}, %sDip345;->blocked(II)Z
    move-result v0
    if-nez v0, :cond_none359
    invoke-static {p1, p2, p7}, %sTrade359;->share(III)I
    move-result p7
    if-gtz p7, :cond_ok359
    :cond_none359
    const/4 v0, 0x0
    return-object v0
    :cond_ok359
    invoke-direct/range {p0 .. p11}, %sCampaignTrade$Market;->quoteCargo0%s
    move-result-object v0
    return-object v0
.end method

# virtual methods
'''%(SIG,P,P,P,SIG),1)
wr(f,t)
# 3. 卖家列表标出关系
f='Trade339.smali'; t=rd(f)
i=t.index('.method private static name('); j=t.index('.end method',i); b=t[i:j]
b=b.replace('    return-object p0\n','    invoke-static {p0, p1}, %sTrade359;->label(Ljava/lang/String;I)Ljava/lang/String;\n    move-result-object p0\n    return-object p0\n'%P)
assert b.count('Trade359')==2
t=t[:i]+b+t[j:]; wr(f,t)
f='Trade323.smali'; t=rd(f)
a='    :goto_184\n    new-instance v13, Ljava/lang/StringBuilder;\n'
t=one(t,a,'    :goto_184\n    aget v14, v2, v11\n    invoke-static {v12, v14}, %sTrade359;->label(Ljava/lang/String;I)Ljava/lang/String;\n    move-result-object v12\n    new-instance v13, Ljava/lang/StringBuilder;\n'%P)
wr(f,t); print('ok claims/trade')
