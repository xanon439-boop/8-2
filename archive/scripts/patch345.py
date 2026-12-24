import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
def span(t,head):
    i=t.index(head); j=t.index('.end method',i)+len('.end method'); return i,j
# 1 字段：禁运 / 武官 / 政党冷却
t=rd('IndustryRules$Country.smali'); k=t.index('# instance fields\n')+len('# instance fields\n')
t=t[:k]+'.field embargo345:Ljava/util/HashSet;\n\n.field attache345:Ljava/util/HashSet;\n\n.field partyTurn345:Ljava/util/HashMap;\n\n'+t[k:]
wr('IndustryRules$Country.smali',t); print('ok fields')
# 2 左侧“行动”列表：原版行动之后接上新行动
f='Menu_InGame_CivInfo_Stats_Actions.smali'; t=rd(f); i,j=span(t,'.method protected constructor <init>()V'); b=t[i:j]
old='    invoke-virtual/range {v7 .. v15}, %sSliderMenu;->initMenu('%P; assert b.count(old)==1
b=b.replace(old,'    invoke-static {v13}, %sDip345;->extend(Ljava/util/List;)V\n'%P+old); t=t[:i]+b+t[j:]; wr(f,t); print('ok extend')
# 3 原“外交行动 ›”按钮改为“外交关系总览 ›”
f='DiplomaticIntel.smali'; t=rd(f)
old='"\\u5916\\u4ea4\\u884c\\u52a8 \\u203a"'; assert t.count(old)==1,t.count(old)
t=t.replace(old,'"'+''.join('\\u%04x'%ord(c) for c in '外交关系总览 ›')+'"')
old='    invoke-static {p0}, %sDiplomaticActions;->open(%sSliderMenu;)V\n'%(P,P); assert t.count(old)==1
t=t.replace(old,'    invoke-static {p0}, %sDip345;->overview(%sSliderMenu;)V\n'%(P,P))
# 4 武官：精确情报
H='.method private static exact(II)Z'; assert t.count(H)==1
t=t.replace(H,'.method private static exact0(II)Z')
t=t.replace('%sDiplomaticIntel;->exact(II)Z'%P,'%sDiplomaticIntel;->exact(II)Z'%P)
t+='''
.method private static exact(II)Z
    .registers 3
    invoke-static {p0, p1}, %sDiplomaticIntel;->exact0(II)Z
    move-result v0
    if-nez v0, :yes
    invoke-static {p0, p1}, %sDip345;->exact(II)Z
    move-result v0
    :yes
    return v0
.end method
'''%(P,P); wr(f,t); print('ok intel')
# 5 禁运：市场卖家过滤
f='CampaignTrade$Market.smali'; t=rd(f); H='.method private sellers(IIZ)Ljava/util/List;'; assert t.count(H)==1
t=t.replace(H,'.method private sellers0(IIZ)Ljava/util/List;')
t=t.replace('%sCampaignTrade$Market;->sellers(IIZ)Ljava/util/List;'%P,'%sCampaignTrade$Market;->sellers(IIZ)Ljava/util/List;'%P)
t+='''
.method private sellers(IIZ)Ljava/util/List;
    .registers 5
    invoke-direct {p0, p1, p2, p3}, %sCampaignTrade$Market;->sellers0(IIZ)Ljava/util/List;
    move-result-object v0
    invoke-static {p1, v0}, %sDip345;->filter(ILjava/util/List;)Ljava/util/List;
    move-result-object v0
    return-object v0
.end method
'''%(P,P); wr(f,t); print('ok sellers')
# 6 v345b：禁运也拦住直接合同和已有合同（报价走 quote，不经过 sellers）
f='CampaignTrade$Market.smali'; t=rd(f); H='.method private quote(IIIII)%sCampaignTrade$Market$Shipment;'%P; assert t.count(H)==1
t=t.replace(H,'.method private quote0(IIIII)%sCampaignTrade$Market$Shipment;'%P)
t=t.replace('%sCampaignTrade$Market;->quote(IIIII)'%P,'%sCampaignTrade$Market;->quote(IIIII)'%P)
t+='''
.method private quote(IIIII)%sCampaignTrade$Market$Shipment;
    .registers 7
    invoke-static {p1, p2}, %sDip345;->blocked(II)Z
    move-result v0
    if-eqz v0, :go
    const/4 v0, 0x0
    return-object v0
    :go
    invoke-direct/range {p0 .. p5}, %sCampaignTrade$Market;->quote0(IIIII)%sCampaignTrade$Market$Shipment;
    move-result-object v0
    return-object v0
.end method
'''%(P,P,P,P); wr(f,t); print('ok quote')
