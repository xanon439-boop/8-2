import sys,re
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
t=rd('Occ340.smali')
i=t.index('.method static province('); j=t.index('.end method',i); b=t[i:j]
old='const/high16 v5, 0x42960000    # 75.0f'; assert b.count(old)==1
b=b.replace(old,'const/high16 v5, 0x42480000    # 50.0f')
m=re.search(r'(invoke-static \{v10\}, %sLaw341;->occComply\(I\)D\s+move-result-wide v21\s+mul-double v7, v7, v21\n)'%re.escape(P),b)
assert m
b=b[:m.end()]+'\n    invoke-static {v7, v8, v15}, %sOcc357;->rate(DZ)D\n\n    move-result-wide v7\n'%P+b[m.end():]
t=t[:i]+b+t[j:]; wr('Occ340.smali',t); print('ok coring speed')
# 不再因顺从度自动造核心（改由 Core357 决议）
t=rd('Occ340.smali')
i=t.index('.method static province('); j=t.index('.end method',i); b=t[i:j]
old='const/high16 v2, 0x42a00000    # 80.0f'; assert b.count(old)==1
b=b.replace(old,'const v2, 0x47c35000    # 100000.0f')
t=t[:i]+b+t[j:]; wr('Occ340.smali',t)
t=rd('Save_Provinces_GameData.smali')
t=t.replace('# instance fields\n','# instance fields\n.field coreEnd357:I\n\n',1); wr('Save_Provinces_GameData.smali',t); print('ok core decision')
def U(s): return ''.join(c if ord(c)<128 else '\\u%04x'%ord(c) for c in s)
for f,a,b in [('Outline340.smali',' 人 · 满员时抵抗 −40；顺从 ≥ 80 的非核心领土获得核心',' 人 · 满员时抵抗 −40；顺从 ≥ 80 的非核心领土可用决议整合为核心'),
              ('OccMap340.smali','非核心领土 · 顺从达到 80% 时获得核心','非核心领土 · 顺从达到 80% 后可在消息栏“可整合领土”花 25 PP 整合（180 天）')]:
    t=rd(f); assert t.count('"%s"'%U(a))==1,(f,a); t=t.replace('"%s"'%U(a),'"%s"'%U(b)); wr(f,t)
print('ok texts')
