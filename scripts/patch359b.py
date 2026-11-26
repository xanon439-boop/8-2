import sys
D=sys.argv[1]+'/age/of/civilizations2/jakowski/lukasz/'
f=D+'TensionBalance.smali'; t=open(f).read()
i=t.index('.method static advance()V'); j=t.index('.end method',i); b=t[i:j]
for a in ['    const v3, -0x42333333    # -0.1f\n','    const v3, -0x414ccccd    # -0.35f\n']:
    assert b.count(a)==1; b=b.replace(a,'    const/4 v3, 0x0\n')
t=t[:i]+b+t[j:]; open(f,'w').write(t); print('ok no decay')
