import sys
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=W+'BattlePlans.smali'; t=open(f,encoding='utf8').read()
i=t.index('.method static aiCore(I)V'); j=t.index('.end method',i); body=t[i:j]
o='    invoke-static {p0, v2, v3}, %sBorder353;->peace(ILjava/util/List;Ljava/util/Set;)Ljava/util/Set;\n\n    move-result-object v3\n'%P
assert body.count(o)==1, 'peace'
body=body.replace(o,o+'\n    invoke-static {p0, v2, v3}, %sDeploy365;->run(ILjava/util/List;Ljava/util/Set;)Ljava/util/Set;\n\n    move-result-object v3\n'%P)
t=t[:i]+body+t[j:]
open(f,'w',encoding='utf8').write(t); print('ok deploy')
