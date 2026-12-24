import sys,os
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def edit(f,old,new):
    p=D+f; t=open(p).read(); assert t.count(old)==1,(f,t.count(old)); open(p,'w').write(t.replace(old,new)); print('ok',f)
SIG='(%sNavalRules$SavedState;%sNavalRules$Fleet;II)Z'%(P,P)
# 1. rename original availableForMission -> availableForMission0 and add wrapper
edit('NavalFormations.smali','.method static availableForMission'+SIG,
'''.method static availableForMission%s
    .registers 6
    invoke-static {p0, p1, p2, p3}, %sNavalFormations;->availableForMission0%s
    move-result v0
    if-nez v0, :yes328
    invoke-static {p0, p1, p2, p3}, %sNaval328;->extra%s
    move-result v0
    :yes328
    return v0
.end method

.method static availableForMission0%s'''%(SIG,P,SIG,P,SIG,SIG))
# 2. readiness reason text
edit('SeaAreas.smali','''    const-string p0, "\\u5f53\\u524d\\u65e0\\u6cd5\\u63a5\\u4ee4"''',
'''    iget v0, p0, %sSeaAreas$Draft;->civ:I
    invoke-static {v0, p1, v2}, %sNaval328;->why(I%sNavalRules$Fleet;I)Ljava/lang/String;
    move-result-object p0'''%(P,P,P))
