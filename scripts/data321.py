#!/usr/bin/env python3
"""从固定 KR 提交生成通用国策；其他树原文保留，未知效果逐项记入报告。"""
import csv, json, re, subprocess, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[4] / 'scenario_tools'))
# 独立交付时可把 scenario_tools 放在源码根目录。
try:
    from read_kr import parse, Node
except ImportError:
    sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scenario_tools'))
    from read_kr import parse, Node

def clean(s):
    return re.sub(r'(?m)^\s*//[^\n]*', lambda m: ' '*len(m[0]), s)

def replace_array(s, key, values):
    c=clean(s); m=re.search(r'"'+re.escape(key)+r'"\s*:\s*',c)
    assert m
    _,end=json.JSONDecoder().raw_decode(c,m.end())
    return s[:m.end()]+json.dumps(values,ensure_ascii=False,indent=2)+s[end:]

def generate(root, repo, out):
    out.mkdir(parents=True,exist_ok=True)
    commit=subprocess.check_output(['git','-C',str(repo),'rev-parse','HEAD'],text=True).strip()
    assert commit=='d21f1c7c091f080e9e0f7d39f7173a384ba0e0db'
    src=subprocess.check_output(['git','-C',str(repo),'show','HEAD:common/national_focus/00 Default focus.txt'],text=True)
    tree=parse(src).get('focus_tree'); assert tree.get('default')=='yes'
    nodes=tree.all('focus'); assert len(nodes)==46
    names='陆军建设|步兵装备改进|摩托化建设|陆军学说研究|步兵装备改进Ⅱ|机械化建设|陆军学说研究Ⅱ|步兵装备改进Ⅲ|装甲部队建设|特种部队建设|航空建设|战斗机发展|轰炸机发展|航空建设Ⅱ|近距支援机发展|火箭研究|海军航空兵发展|海军建设|灵活舰队|大舰队|潜艇发展|巡洋舰发展|驱逐舰发展|主力舰发展|工业建设|民用工业建设|军工生产建设|民用工业建设Ⅱ|军工生产建设Ⅱ|基础设施建设|军工生产建设Ⅲ|基础设施建设Ⅱ|民用工业建设Ⅲ|扩充科研机构|扩充科研机构Ⅱ|政治建设|集体主义精神|自由主义精神|军国主义|军事青年组织|意识形态狂热|人权保障|自由科研|社会福利|国家认同|技术共享'.split('|')
    assert len(names)==len(nodes)
    byid={n.get('id'):n for n in nodes}; coords={}
    def pos(key,seen=None):
        if key in coords:return coords[key]
        seen=set() if seen is None else seen
        assert key not in seen; seen.add(key); n=byid[key]; base=n.get('relative_position_id')
        x,y=pos(base,seen) if base else (0,0)
        coords[key]=(x+int(n.get('x',0)),y+int(n.get('y',0)));return coords[key]
    category={'industry':'industry','construction':'build','infantry_weapons':'rifle','artillery':'support','armor':'armor','motorized':'motor','motorized_equipment':'motor','land_doctrine':'plan','naval':'fleet','dd_tech':'dock','ca_tech':'dock','cl_tech':'dock','bb_tech':'dock','ss_tech':'dock'}
    # dock1 是本版所有海军科技实际所属的同一个分类。
    omitted=[]; result=[]
    for n,name in zip(nodes,names):
        ident=n.get('id'); x,y=pos(ident)
        v={'id':'kr_'+ident,'name':name,'turns':round(float(n.get('cost'))*7/6),'col':x,'row':y,'image':'focuses/'+('gen_navy.png' if any(t in ident for t in ('naval','navy','submarine','cruiser','destroyer','capital_ship')) else 'mil_1.png' if any(t in ident for t in ('army','equipment','motorization','mechanization','doctrine','armor','special_forces')) else 'ind_1.png' if any(t in ident for t in ('industrial','construction','production','infrastructure','tech_slot')) else 'pol_1.png')}
        ands=[]; ors=[]
        for g in n.all('prerequisite'):
            ids=['kr_'+t for t in g.all('focus')]
            if len(ids)==1:ands.extend(ids)
            else:ors.append(ids)
        if ands:v['prereq']=ands
        if ors:v['prereqAny']=ors
        mutex=['kr_'+t for g in n.all('mutually_exclusive') for t in g.all('focus')]
        if mutex:v['mutuallyExclusive']=mutex
        effects={}; stats=[]
        def skip(key,value,reason):omitted.append([ident,key,str(value),reason])
        for k,a in n.get('completion_reward',Node()):
            direct={'add_political_power':('pp',1),'add_stability':('happiness',100),'add_war_support':('warSupport',100),'add_tension':('tension',1)}
            if k=='log':continue
            if k in direct:
                dest,mul=direct[k]; effects[dest]=effects.get(dest,0)+(round(float(a)*mul) if mul==100 else float(a));continue
            factories={'add_one_random_civilian_factory':'civilFactories','add_one_random_military_factory':'militaryFactories','add_one_random_dockyard':'dockyards'}
            if k in factories:
                dest=factories[k];effects[dest]=effects.get(dest,0)+1;continue
            if k=='add_research_slot':stats.append('research.slots add '+str(int(a)));continue
            if k=='add_tech_bonus':
                if a.get('bonus') is None:skip(k,a,'只有超前年份减免，现有效果不能表达');continue
                keys=set()
                for c in a.all('category'):
                    if c not in category:skip('research.category',c,'无对应科研类别');continue
                    keys.add(category[c])
                for c in sorted(keys):stats.append('research.boost_'+c+'1 add '+str(round(float(a.get('bonus'))*100)))
                if a.get('uses') not in (None,'1'):skip('research.uses',a.get('uses'),'施工单仅映射 bonus，使用次数不叠加')
                continue
            if k=='add_ideas' and a=='generic_military_youth_focus':effects['manpowerPct']=0.01;continue
            skip(k,a,'不支持的效果或条件结构；未改成无条件奖励')
        if effects:v['effects']=effects
        if stats:v['statEffects']=stats
        result.append(v)
    p=root/'assets/frontline/focuses.json'; old=(root/'data_base/focuses_v320.json').read_text(); oldtree=json.loads(clean(old))['trees']['any']
    (out/'focuses_v320_any.json').write_text(json.dumps(oldtree,ensure_ascii=False,indent=2))
    p.write_text('// v321：KR 1.7.1，提交 d21f1c7。仅替换 any 通用树。\n// prereq 为全部满足；prereqAny 内层任选其一、外层全部满足。\n// 例如 "prereqAny": [["a", "b"], ["c", "d"]] 表示 (a 或 b) 且 (c 或 d)。\n'+replace_array(old,'any',result))
    with (out/'focus_effect_omissions.csv').open('w',newline='') as f:
        w=csv.writer(f);w.writerow(['kr_focus','effect','source_value','reason']);w.writerows(omitted)
    p=root/'assets/frontline/research.json'; research_base=(root/'data_base/research_v320.json').read_text(); d=json.loads(clean(research_base)); original=d['projects']; legacy=[v for v in original if v['id'] in ('plot','escorts','liaison')]
    (out/'research_v320_legacy.json').write_text(json.dumps(legacy,ensure_ascii=False,indent=2))
    projects=[v for v in original if v['id'] not in ('plot','escorts','liaison')]
    for row,(prefix,title,years,bonuses) in enumerate([('dd','驱逐舰',[1936,1940,1944],[10,15,20]),('cl','巡洋舰',[1936,1940,1944],[10,15,20]),('bb','主力舰',[1936,1940,1944],[10,15,20]),('ss','潜艇',[1936,1939,1942,1944],[10,15,15,20])]):
        for i,(year,bonus) in enumerate(zip(years,bonuses)):
            n={'id':prefix+str(i+1),'name':str(year)+' 年型'+title,'category':'海军','categoryId':'dock1','year':year,'turns':{1936:23,1939:29,1940:22,1942:34,1944:32}[year],'col':4+i*2,'row':row*2,'effect':'ship_'+prefix,'bonus':bonus,'image':'focuses/gen_navy.png'}
            if i:n['prereq']=[prefix+str(i)]
            projects.append(n)
    # 原有非海军项目的数据逐项保持一致。
    c=clean(research_base)
    m=re.search(r'"projects"\s*:\s*\[',c); cursor=m.end(); chunks=[]; decoder=json.JSONDecoder()
    while True:
        start=cursor
        while c[start].isspace():start+=1
        if c[start]==']':break
        obj,end=decoder.raw_decode(c,start)
        if obj['id'] not in ('plot','escorts','liaison'):chunks.append(research_base[cursor:end])
        nxt=end
        while c[nxt].isspace():nxt+=1
        if c[nxt]==']':break
        assert c[nxt]==',';cursor=nxt+1
    new_nodes=[v for v in projects if v.get('effect','').startswith('ship_')]
    appended='\n    // v321：各舰种同行向右进阶。\n'+',\n'.join('\n'.join('    '+line for line in json.dumps(v,ensure_ascii=False,indent=2).splitlines()) for v in new_nodes)
    p.write_text(research_base[:m.end()]+','.join(chunks)+','+appended+'\n  '+research_base[nxt:])
    (out/'kr_focus_source.txt').write_text(src)
    print('KR focuses:',len(result),'new ship technologies:',13,'omitted effect rows:',len(omitted))

if __name__=='__main__':generate(Path(sys.argv[1]),Path(sys.argv[2]),Path(sys.argv[3]))
