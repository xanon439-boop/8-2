import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=D+'Menu_CreateScenario_Settings.smali'; t=open(f).read()
a='    invoke-static {v7}, %sScenarioSettingsLayout;->apply(Ljava/util/List;)V\n'%P
m='    invoke-static {v7}, %sMusicShortcut;->settings(Ljava/util/List;)V\n'%P
assert t.count(a)==1 and t.count(m)==1
t=t.replace(a,'    invoke-static {v7}, %sLayout358;->apply(Ljava/util/List;)V\n'%P).replace(m,'')
open(f,'w').write(t); print('ok layout')
