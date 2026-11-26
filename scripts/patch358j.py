import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
f=D+'Decide358.smali'; t=open(f).read()
h='.method private static build(I)Ljava/util/List;'
i=t.index(h); j=t.index('.end method',i); b=t[i:j]
n=b.count('    return-object v2\n'); assert n==3,n
b=b.replace('    return-object v2\n','    invoke-static {v2}, %sSec358;->mark(Ljava/util/List;)V\n\n    return-object v2\n'%P)
t=t[:i]+b+t[j:]; open(f,'w').write(t); print('ok sections')
