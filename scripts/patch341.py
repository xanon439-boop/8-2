import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return open(D+f).read()
def wr(f,t): open(D+f,'w').write(t)
f='ViewsManager.smali'; t=rd(f); old='    invoke-static {p0}, %sResourceMap;->install(%sViewsManager;)V\n'%(P,P)
assert t.count(old)==1; t=t.replace(old,old+'    invoke-static {p0}, %sOccMap340;->install(%sViewsManager;)V\n'%(P,P)); wr(f,t); print('ok install')
f='Menu_InGame_MapModes.smali'; t=rd(f); old='    invoke-static {v0, v1}, %sNavalPressureMap;->addMode(Ljava/util/List;I)V\n'%P
assert t.count(old)==1; t=t.replace(old,old+'    invoke-static {v0, v1}, %sOccMap340;->addMode(Ljava/util/List;I)V\n'%P); wr(f,t); print('ok mapmodes')
import re
def fields(f,decls):
    t=rd(f); k=t.index('# instance fields\n')+len('# instance fields\n')
    t=t[:k]+''.join('.field %s\n\n'%d for d in decls)+t[k:]; wr(f,t); print('ok fields',f)
fields('Save_Provinces_GameData.smali',['occGarrison341:I','occSabotage341:I','occHigh341:I'])
fields('IndustryRules$Country.smali',['occLaw341:I','tradeLaw341:I','tradeLawTurn341:I'])
def wrap(f, head, newname, body):
    t=rd(f); assert t.count(head)==1,(f,head)
    t=t.replace(head, head.replace(head.split('(')[0].split()[-1]+'(', newname+'(',1))
    t+= '\n'+head+'\n'+body+'\n.end method\n'; wr(f,t); print('ok wrap',f,newname)
C=P+'Civilization;'
wrap('ManpowerSupport.smali','.method static deployed(%s)J'%C,'deployed0','''    .registers 3
    invoke-static {p0}, %sManpowerSupport;->deployed0(%s)J
    move-result-wide v0
    invoke-static {p0, v0, v1}, %sVol340;->deployed(%sJ)J
    move-result-wide v0
    return-wide v0'''%(P,C,P,C))
wrap('ManpowerSupport.smali','.method static core(%s)J'%C,'core0','''    .registers 3
    invoke-static {p0}, %sManpowerSupport;->core0(%s)J
    move-result-wide v0
    invoke-static {p0, v0, v1}, %sOcc340;->core(%sJ)J
    move-result-wide v0
    return-wide v0'''%(P,C,P,C))
RS='I%sResearch$State;%sResearch$Project;'%(P,P)
wrap('Research.smali','.method static speed(%s)D'%RS,'speed0','''    .registers 6
    invoke-static {p0, p1, p2}, %sResearch;->speed0(%s)D
    move-result-wide v0
    invoke-static {p0, v0, v1}, %sLaw341;->researchSpeed(ID)D
    move-result-wide v0
    return-wide v0'''%(P,RS,P))
f='DivisionModel.smali'; t=rd(f); old='%sEquipment;->replenish(%sDivisionModel$Division;%sDivisionModel$Resources;)V'%(P,P,P)
assert t.count(old)==1; t=t.replace(old,old.replace('Equipment;','Vol340;')); wr(f,t); print('ok replenish')
f='CampaignTrade$Market.smali'; t=rd(f); old='%sTrade323;->capExport('%P
assert t.count(old)==1; t=t.replace(old,'%sTrade341;->capExport('%P); wr(f,t); print('ok cap')
