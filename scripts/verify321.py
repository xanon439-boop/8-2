#!/usr/bin/env python3
"""v321 独立验收：包差异、配置保留、KR 国策图、DEX 文件头和严格回编一致性。"""
import collections,hashlib,itertools,json,re,struct,sys,zipfile,zlib
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
from verify320 import canonical,read_smali

def config(raw):return json.loads(re.sub(r'(?m)^\s*//[^\n]*','',raw.decode()))
def method(s,sig):
    a=re.findall(r'^\.method [^\n]*'+re.escape(sig)+r'\n.*?^\.end method',s,re.M|re.S)
    assert len(a)==1,(sig,len(a));return a[0]
def main():
    old,new,build,output,baseline=sys.argv[1:]
    with zipfile.ZipFile(old) as a,zipfile.ZipFile(new) as b:
        assert a.namelist()==b.namelist() and b.testzip() is None
        changed={n for n in a.namelist() if a.read(n)!=b.read(n)}
        assert changed=={'classes.dex','assets/frontline/growth_rules.json','assets/frontline/research.json','assets/frontline/focuses.json'},changed
        growth=config(b.read('assets/frontline/growth_rules.json')); prev=config(a.read('assets/frontline/growth_rules.json'))
        assert growth.pop('navalCost')==[800,1900,5300,530] and growth==prev
        before=config(a.read('assets/frontline/research.json'))['projects'];after=config(b.read('assets/frontline/research.json'))['projects'];old_by={x['id']:x for x in before};new_by={x['id']:x for x in after}
        assert len(new_by)==len(after)
        assert all(new_by[x['id']]==x for x in before if x['id'] not in ('plot','escorts','liaison'))
        assert not {'plot','escorts','liaison'}&new_by.keys()
        added=set(new_by)-set(old_by);assert added=={k+str(i) for k in ['dd','cl','bb','ss'] for i in range(1,5 if k=='ss' else 4)}
        turns={1936:23,1939:29,1940:22,1942:34,1944:32}
        for kind,row,years,bonuses in [('dd',0,[1936,1940,1944],[10,15,20]),('cl',2,[1936,1940,1944],[10,15,20]),('bb',4,[1936,1940,1944],[10,15,20]),('ss',6,[1936,1939,1942,1944],[10,15,15,20])]:
            for i,(year,bonus) in enumerate(zip(years,bonuses)):
                n=new_by[kind+str(i+1)];assert (n['year'],n['bonus'],n['effect'],n['col'],n['row'],n['turns'])==(year,bonus,'ship_'+kind,4+2*i,row,turns[year])
                assert n.get('prereq',[])==([kind+str(i)] if i else []) and n['categoryId']=='dock1'
        f0=config(a.read('assets/frontline/focuses.json'))['trees'];f1=config(b.read('assets/frontline/focuses.json'))['trees'];assert set(f0)==set(f1)
        assert all(v==f1[k] for k,v in f0.items() if k!='any')
        nodes={n['id']:n for n in f1['any']};assert len(nodes)==46 and all(n['turns']==12 for n in nodes.values())
        assert len({(n['col'],n['row']) for n in nodes.values()})==46
        for n in nodes.values():
            assert set(n.get('prereq',[]))<=nodes.keys() and set(n.get('mutuallyExclusive',[]))<=nodes.keys()
            assert all(g and set(g)<=nodes.keys() for g in n.get('prereqAny',[]))
        pairs={tuple(sorted((k,m))) for k,n in nodes.items() for m in n.get('mutuallyExclusive',[])};reachable=set()
        for choice in itertools.product((0,1),repeat=len(pairs)):
            blocked={p[c] for p,c in zip(sorted(pairs),choice)};done=set()
            while True:
                grow={k for k,n in nodes.items() if k not in blocked and set(n.get('prereq',[]))<=done and all(set(g)&done for g in n.get('prereqAny',[]))}
                if grow<=done:break
                done|=grow
            reachable|=done
        assert reachable==nodes.keys()
        dex=b.read('classes.dex');assert dex[:8]==b'dex\n035\0'
        assert struct.unpack_from('<I',dex,32)[0]==len(dex)
        assert dex[12:32]==hashlib.sha1(dex[32:]).digest()
        assert struct.unpack_from('<I',dex,8)[0]==zlib.adler32(dex[12:])&0xffffffff
        total=len(a.namelist())
    source,result,previous=read_smali(build),read_smali(output),read_smali(baseline)
    assert source.keys()==result.keys()
    bad=[n for n in source if canonical(source[n])!=canonical(result[n])];assert not bad,bad
    prefix='age/of/civilizations2/jakowski/lukasz/'
    expected={'IndustryRules$Country','FocusTrees$Node','ScenarioSetup','ManpowerSupport','DivisionModel','Equipment','DivisionRuntime','NavalRules','NavalIndustry','Research','FocusTrees','FocusStatus','FocusTrees$Panel','GenericFocusRules','ResearchDefaults','GrowthRules292','PopExport320'}
    altered=[n for n in previous if canonical(previous[n])!=canonical(result[n])]
    assert set(altered)<={prefix+n+'.smali' for n in expected},altered
    assert not previous.keys()-result.keys()
    newclasses={prefix+n+'.smali' for n in ['Manpower321','Navy321','Research321','Focus321','FocusLegacy321','GrowthRules292$$ExternalSyntheticBackport2']}
    assert result.keys()-previous.keys()==newclasses,result.keys()-previous.keys()
    for label in ['IndustryRules$Country','Research$State','DivisionModel$Division','DivisionModel$Template']:
        pat=r'^\.field [^\n]*serialVersionUID[^\n]*'
        assert re.findall(pat,result[prefix+label+'.smali'],re.M)==re.findall(pat,previous[prefix+label+'.smali'],re.M)
    country=result[prefix+'IndustryRules$Country.smali'];assert all(' '+key+':' in country for key in ['openingFree321','openingPrepaid321','focusMigrated321'])
    avail=method(result[prefix+'ManpowerSupport.smali'],'available('+ 'L'+prefix+'Civilization;)I')
    assert 'Manpower321;->occupied(' in avail and avail.index('move-object v6, p0')<avail.index('iget-object p0, p0')
    equip=method(result[prefix+'Equipment.smali'],'replenish(L'+prefix+'DivisionModel$Division;L'+prefix+'DivisionModel$Resources;)V')
    assert 'Manpower321;->refillAvailable(' in equip and 'Manpower321;->refillCharge(' in equip
    assert 'Manpower321;->opening(' in method(result[prefix+'ScenarioSetup.smali'],'apply(L'+prefix+'Scenario_GameData;IL'+prefix+'Civilization;)V')
    research=result[prefix+'Research.smali'];assert 'Research321;->effects(' in research and 'Research321;->labels(' in research and 'Research321;->prior(' in research and 'Research321;->hidden(' in research
    for cls in ['FocusTrees','FocusStatus']:assert 'Focus321;->meets(' in result[prefix+cls+'.smali']
    assert 'Focus321;->links(' in result[prefix+'FocusTrees$Panel.smali']
    assert 'Navy321;->power(II)D' in result[prefix+'NavalRules.smali']
    assert 'Navy321;->status(' in result[prefix+'NavalIndustry.smali']
    print('通过 完整包 %d 项：仅替换指定4项，其余%d项逐字节不变。'%(total,total-4))
    print('通过 原有增长配置不变；13项新舰种科技；旧非海军科技及保留节点数值不变。')
    print('通过 仅替换any；46项国策图、3对互斥、8种分支选择；每项存在至少一条合法图路径。')
    print('通过 DEX magic、长度、SHA-1、Adler32；%d类严格回编一致，只忽略标签名。'%len(result))
    print('通过 UID保留、国家对象寄存器、开局登记、补员抵扣、OR判断、材料显示及舰种加成挂接。')
    print('改变的原有类：'+','.join(Path(n).stem for n in altered))
    print('新增类：'+','.join(Path(n).stem for n in sorted(newclasses)))
    print('DEX SHA-256：'+hashlib.sha256(dex).hexdigest())
if __name__=='__main__':main()
