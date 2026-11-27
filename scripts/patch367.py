import sys,re
W=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
P='Lage/of/civilizations2/jakowski/lukasz/'
def rd(f): return re.sub(r'\n    \.line \d+\n','\n',open(W+f,encoding='utf8').read())
def wr(f,t): open(W+f,'w',encoding='utf8').write(t)
def body(t,sig,fn):
    i=t.index(sig); j=t.index('.end method',i); return t[:i]+fn(t[i:j])+t[j:]
def after_regs(b,ins):
    k=b.index('\n',b.index('.registers'))+1
    return b[:k]+ins+b[k:]
t=rd('Industry318.smali')
t=body(t,'.method static build(%sGraph_Vertical_Data;)Z'%P,lambda b:after_regs(b,
 '    invoke-static {p0}, %sForces367;->build(%sGraph_Vertical_Data;)Z\n    move-result v0\n    if-eqz v0, :f367\n    return v0\n    :f367\n'%(P,P)))
t=body(t,'.method static legend(Ljava/util/List;Ljava/util/List;)Z',lambda b:after_regs(b,
 '    invoke-static {p0, p1}, %sForces367;->legend(Ljava/util/List;Ljava/util/List;)Z\n    move-result v0\n    if-eqz v0, :f367\n    return v0\n    :f367\n'%P))
t=body(t,'.method static open(I)Z',lambda b:after_regs(b,
 '    invoke-static {p0}, %sForces367;->open(I)Z\n    move-result v0\n    if-eqz v0, :f367\n    const/4 v0, 0x0\n    sput-boolean v0, %sIndustry318;->active:Z\n    const/4 v0, 0x1\n    return v0\n    :f367\n'%(P,P)))
def tab(b):
    k=b.rindex('    return-void')
    return b[:k]+'    invoke-static {p0}, %sForces367;->tab(Ljava/util/ArrayList;)V\n'%P+b[k:]
t=body(t,'.method static tab(Ljava/util/ArrayList;)V',tab)
wr('Industry318.smali',t); print('ok charts')
