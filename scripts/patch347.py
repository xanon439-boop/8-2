import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
# 剧本编辑中心入口：国家编辑页（初始国家数值 · 地图点选）最后一行之后
f='WarBaseMapEditor$MapPage.smali'; t=rd(f)
i=t.index('.method rebuild()V'); j=t.index('.end method',i); b=t[i:j]
title=''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in '初始国家数值 · 地图点选')
k=b.index(title); m=b.index('invoke-virtual/range {v0 .. v8}, %sWarBaseMapEditor$MapPage;->initMenu('%P,k)
ls=b.rindex('\n',0,m)+1
b=b[:ls]+'    invoke-static {p0}, %sHub347;->extend(%sWarBaseMapEditor$MapPage;)V\n'%(P,P)+b[ls:]
t=t[:i]+b+t[j:]; wr(f,t); print('ok hub entry')
